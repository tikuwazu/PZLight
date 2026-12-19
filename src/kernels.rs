// Windows x64. Pointers are borrowed for one synchronous, bounded call only.
use std::arch::x86_64::*;
use std::slice;
#[no_mangle]
pub extern "C" fn pz_version()->i32 { if is_x86_feature_detected!("avx2"){1202}else{1201} }

// Four quads produce exactly three XMM stores. The relative topology has
// only sixteen possible patterns. SSE2 is part of the Windows x64 baseline.
const fn patterns()->[[u16;24];16]{
    let mut table=[[0u16;24];16];let mut i=0;
    while i<16{
        let mut k=0;
        while k<24{
            let quad=k/6;
            let corner=[0,1,2,0,2,3][k%6];
            table[i][k]=(quad*4+(corner+((i>>quad)&1))%4) as u16;k+=1;
        }
        i+=1;
    }
    table
}
static TOPOLOGY:[[u16;24];16]=patterns();
#[no_mangle]
pub unsafe extern "C" fn pz_indices(flags:*const u8,out:*mut u16,n:usize,base:u32)->i32 {
    if flags.is_null() || out.is_null() || n>16384 || base>65535 || (out as usize)&1!=0 {return 0}
    let f=slice::from_raw_parts(flags,n);
    let mut first=_mm_set1_epi16(base as i16);
    for (i,group) in f.chunks_exact(4).enumerate(){
        let a=u32::from_le_bytes([group[0],group[1],group[2],group[3]]);
        let mask=((a&0x01010101).wrapping_mul(0x01020408))>>24;
        let src=TOPOLOGY[mask as usize].as_ptr();
        for j in 0..3{
            let pattern=_mm_loadu_si128(src.add(j*8).cast());
            _mm_storeu_si128(out.add(i*24+j*8).cast(),_mm_add_epi16(first,pattern));
        }
        first=_mm_add_epi16(first,_mm_set1_epi16(16));
    }
    for (i,&flag) in f.iter().enumerate().skip(n/4*4){
        let a=(base as u16).wrapping_add((i*4) as u16);
        let b=a.wrapping_add(1);let c=a.wrapping_add(2);let d=a.wrapping_add(3);
        let data=if flag==0 {[a,b,c,a,c,d]}else{[b,c,d,b,d,a]};
        std::ptr::copy_nonoverlapping(data.as_ptr(),out.add(6*i),6);
    }
    1
}
fn closest(xy:&[f32],x:f32,y:f32,mut bound:f32)->i32 {
    let mut best=-1;
    for (i,p) in xy.chunks_exact(2).enumerate(){
        let dx=(p[0]-x) as f64;let dy=(p[1]-y) as f64;
        let dx2=dx*dx;
        if (dx2 as f32)>=bound {continue;}
        let dist=(dx2+dy*dy) as f32;
        if dist<bound {best=i as i32;bound=dist;}
    }
    best
}
#[target_feature(enable="avx2")]
unsafe fn nearest4(xy:&[f32],x:f32,y:f32,mut bound:f32)->i32{
    let pos=_mm256_setr_ps(x,y,x,y,x,y,x,y);
    let mut best=-1;
    for (i,q) in xy.chunks_exact(8).enumerate(){
        let d=_mm256_sub_ps(_mm256_loadu_ps(q.as_ptr()),pos);
        // A point must be inside the current radius along both axes.
        // Compare the rounded squared components, never approximate sqrt.
        let axes=_mm256_movemask_ps(_mm256_cmp_ps::<{_CMP_LT_OQ}>(_mm256_mul_ps(d,d),_mm256_set1_ps(bound)));
        if axes & (axes >> 1) & 0x55 == 0 {continue;}
        let lo=_mm256_cvtps_pd(_mm256_castps256_ps128(d));
        let hi=_mm256_cvtps_pd(_mm256_extractf128_ps::<1>(d));
        let sum=_mm256_hadd_pd(_mm256_mul_pd(lo,lo),_mm256_mul_pd(hi,hi));
        let r=_mm_shuffle_ps::<0xd8>(_mm256_cvtpd_ps(sum),_mm256_cvtpd_ps(sum));
        if _mm_movemask_ps(_mm_cmplt_ps(r,_mm_set1_ps(bound)))!=0 {
            let mut a=[0f32;4];_mm_storeu_ps(a.as_mut_ptr(),r);
            for j in 0..4 {if a[j]<bound {bound=a[j];best=(4*i+j) as i32;}}
        }
    }
    let k=xy.len()/8*8;
    let rest=closest(&xy[k..],x,y,bound);
    if rest<0 {best}else{rest+(k/2) as i32}
}
#[no_mangle]
pub unsafe extern "C" fn pz_nearest(p:*const f32,n:usize,x:f32,y:f32,bound:f32)->i32{
    if p.is_null() || n>16384 || (p as usize)&3!=0{return -2}
    let xy=slice::from_raw_parts(p,2*n);
    if is_x86_feature_detected!("avx2"){nearest4(xy,x,y,bound)}else{closest(xy,x,y,bound)}
}
fn scalar(p:&mut [u8]){
    for q in p.chunks_exact_mut(4) {
        let a=q[3] as u16;
        if a!=255 {for c in &mut q[..3]{*c=(*c as u16*a/255) as u8;}}
    }
}
#[target_feature(enable="avx2")]
unsafe fn rgba(p:&mut [u8]){
    let mask=_mm256_set1_epi32(0xff000000u32 as i32);
    let sel=_mm256_setr_epi8(3,3,3,3,7,7,7,7,11,11,11,11,15,15,15,15,3,3,3,3,7,7,7,7,11,11,11,11,15,15,15,15);
    let zero=_mm256_setzero_si256();
    for q in p.chunks_exact_mut(32){
        let x=_mm256_loadu_si256(q.as_ptr().cast());
        if _mm256_testc_si256(x,mask)!=0 {continue}
        let k=_mm256_or_si256(_mm256_shuffle_epi8(x,sel),mask);
        let mul=|a,b| {
            let z=_mm256_mullo_epi16(a,b);
            _mm256_srli_epi16::<8>(_mm256_add_epi16(_mm256_add_epi16(z,_mm256_set1_epi16(1)),_mm256_srli_epi16::<8>(z)))
        };
        let lo=mul(_mm256_unpacklo_epi8(x,zero),_mm256_unpacklo_epi8(k,zero));
        let hi=mul(_mm256_unpackhi_epi8(x,zero),_mm256_unpackhi_epi8(k,zero));
        _mm256_storeu_si256(q.as_mut_ptr().cast(),_mm256_packus_epi16(lo,hi));
    }
    let offset=p.len()/32*32;scalar(&mut p[offset..]);
}
#[no_mangle]
pub unsafe extern "C" fn pz_alpha(ptr:*mut u8,n:usize)->i32{
    if ptr.is_null() || n>16777216{return 0}
    let p=slice::from_raw_parts_mut(ptr,4*n);
    if is_x86_feature_detected!("avx2"){rgba(p)}else{scalar(p)}
    1
}
#[test]
fn portable_test(){
    let mut p=Vec::new();
    for a in 0..=255u8{for c in 0..=255u8{p.extend_from_slice(&[c,c,c,a]);}}
    let mut q=p.clone();
    scalar(&mut p);
    unsafe{assert_eq!(pz_alpha(q.as_mut_ptr(),q.len()/4),1);}
    assert_eq!(p,q);
    for (i,v) in p.chunks_exact(4).enumerate(){
        assert_eq!(v[0] as usize,(i%256)*(i/256)/255);
        assert_eq!(v[3] as usize,i/256);
    }
    let xy=[10.0,5.0,3.0,4.0,4.0,3.0,7.0,9.0,8.0,8.0];
    assert_eq!(closest(&xy,0.,0.,26.),1);
    assert_eq!(closest(&xy,0.,0.,25.),-1);
}
// Immutable rows from Bullet: id,x,height,y. Keep each f32 operation separate.
#[no_mangle]
pub unsafe extern "C" fn pz_world(src:*const f32,dst:*mut f32,n:usize,x:f32,y:f32)->i32{
    if src.is_null()||dst.is_null()||n>4096||((src as usize|dst as usize)&3)!=0{return 0}
    let input=slice::from_raw_parts(src,n*4);
    let output=slice::from_raw_parts_mut(dst,n*3);
    for (a,b) in input.chunks_exact(4).zip(output.chunks_exact_mut(3)){
        b[0]=(a[1]+x)+0.18f32;
        b[1]=a[3]+y;
        let h=(a[2]/3.0f32)/0.8164967f32;
        b[2]=if h<=0.0 {0.0} else {h};
    }
    1
}
// Native search driver with same-thread, synchronous Java graph callbacks.
// Each edge is queried once. A callback error terminates the search immediately.
#[no_mangle]
pub unsafe extern "C" fn pz_route(step:extern "C" fn(i32,i32,f64)->i32,cost:*const f64)->i32{
    if cost.is_null(){return -1}
    loop {
        match step(0,0,0.0){0=>return 0,1=>return 1,2=>(),_=>return -1}
        let mut i=0;
        loop {
            let state=step(1,i,0.0);
            match state {
                0=>break,
                1=>(),
                2|3=>{
                    let g=cost.read()+cost.add(1).read();
                    // Java dcmpl followed by iflt also accepts an unordered result.
                    if !(state==3 && g>=cost.add(2).read()) && step(2,i,g)!=0{return -1}
                }
                _=>return -1
            }
            i+=1;
        }
        if step(3,0,0.0)!=0{return -1}
    }
}
// Preserve JVM float->int conversion (truncation, NaN and saturation).
#[no_mangle]
pub extern "C" fn pz_pose(ax:f32,ay:f32,az:f32,au:f32,av:f32,bx:f32,by:f32,bz:f32,bu:f32,bv:f32)->i32 {
    ((ax-bx).abs()>0.01||(az-bz).abs()>0.01||ay as i32!=by as i32||
     (au-bu).abs()>0.001||(av-bv).abs()>0.001) as i32
}
#[link(name="kernel32")]
extern "system"{
    fn GetModuleHandleW(name:*const u16)->usize;
    fn LoadLibraryExW(name:*const u16,file:usize,flags:u32)->usize;
}
#[no_mangle]
pub unsafe extern "C" fn pz_zink(path:*const u16)->i32{
    if path.is_null(){return -1}
    let gl:Vec<u16>="opengl32.dll\0".encode_utf16().collect();
    if GetModuleHandleW(gl.as_ptr())!=0{return -2}
    let h=LoadLibraryExW(path,0,0x100|0x800);
    if h==0{return -3}
    if GetModuleHandleW(gl.as_ptr())!=h{return -4}
    1
}
