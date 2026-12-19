package pzlight;
import java.net.URI;
import java.nio.*;
import java.nio.file.*;
import java.util.*;
import java.awt.Rectangle;
public final class Release15Test {
    static void check(boolean ok){if(!ok)throw new AssertionError();}
    static void geometry(){
        var r=new Rectangle();var rng=new Random(642);
        for(int i=0;i<200000;i++){
            int x=rng.nextInt(),y=rng.nextInt(),w=rng.nextInt(),h=rng.nextInt();
            IsoBatch.bounds(r,x,y,w,h);
            check(r.x==x&&r.y==y&&r.width==w&&r.height==h);
            int px=switch(i%4){case 0->x;case 1->x+w;case 2->x+w-1;default->rng.nextInt();};
            int py=(i%5==0)?y:rng.nextInt();
            check(IsoBatch.inside(r,px,py)==r.contains(px,py));
        }
        var sub=new Rectangle(){public boolean contains(int x,int y){return true;}};
        check(IsoBatch.inside(sub,0,0));
    }
    static void indices(){
        var q=new IsoBatch();
        ShortBuffer b=ByteBuffer.allocateDirect(6*4096*2+8).order(ByteOrder.nativeOrder()).asShortBuffer();
        for(int n:new int[]{1,31,32,128,511,4096})for(int base:new int[]{0,4,5,65536-4*n,65532})for(boolean alt:new boolean[]{false,true}){
            q.target=b;b.position(2);b.put(1,(short)123);b.put(2+n*6,(short)456);
            for(int i=0;i<n;i++)check(GlStream.collect(q,b,2+i*6,base+4*i,alt&&i%3==0));
            GlStream.flush(q);
            check(b.position()==2&&b.get(1)==123&&b.get(2+n*6)==456&&q.pending==0);
            for(int i=0;i<n;i++){
                int p=2+i*6,a=base+4*i,d=alt&&i%3==0?1:0;
                int[] ref={d,d+1,d+2,d,d+2,d==1?0:3};
                for(int j=0;j<6;j++)check(b.get(p+j)==(short)(a+ref[j]));
            }
        }
        check(Profile.bulk.sum()>0);
    }
    static void files(){
        for(String b:List.of("file:///C:/mods/","file:///C:/mods/b/","file:///D:/")){
            URI base=URI.create(b);
            for(String s:List.of("file:///C:/mods/b/a.txt","file:///C:/mods/b/a.txt/","file:///C:/mods/B/../xyz","file:///C:/mods/b/a%20b","file:///C:/mods/b/%E3%81%82"))
                for(int i=0;i<2;i++){
                    URI p=URI.create(s);
                    check(Loading.relative(base,p).toString().equals(base.relativize(p).toString()));
                }
        }
        check(Profile.paths.sum()>0);
        String a="item Test { A=1, } ".repeat(60);
        var first=Loading.tokens(a);check(first!=null);first.clear();
        check(Loading.parse(a).equals(Loading.tokens(a))&&Profile.hits.sum()>0);
        for(int i=0;i<1200;i++){
            var s=a+i;
            check(Loading.tokens(s).equals(Loading.parse(s)));
        }
        check(Loading.cache.size()<=512&&Loading.chars<=1048576);
    }
    static void hooks()throws Exception{
        var loader=Release15Test.class.getClassLoader();
        var found=new HashSet<String>();
        Light.backend="auto";check(Light.streamJobs());
        for(String n:Engine.hashes.keySet()){
            if(!Light.enabled("cpu",n))continue;
            try(var in=loader.getResourceAsStream(n+".class")){
                byte[] bytes=Engine.patch(n,loader,in.readAllBytes());
                check(bytes!=null);
                for(var m:java.lang.classfile.ClassFile.of().parse(bytes).methods()){
                    if(m.code().isEmpty())continue;
                    for(var e:m.code().get().elementList())
                        if(e instanceof java.lang.classfile.instruction.InvokeInstruction c&&c.owner().asInternalName().startsWith("pzlight/"))
                            found.add(c.owner().asInternalName()+"."+c.name().stringValue());
                }
            }
        }
        for(String f:List.of("StreamRead.read","StreamRead.schedule","StreamRead.invalidate","IsoBatch.inside","IsoBatch.bounds","Profile.finish","Loading.relative","Rally.closest"))
            check(found.contains("pzlight/"+f));
        Light.backend="compat";check(!Light.streamJobs());
    }
    public static void main(String[] args)throws Exception{
        Light.log=Path.of("offline15.log").toAbsolutePath();
        hooks();geometry();indices();files();
        check(Rally.prefix(11)==0&&Rally.prefix(17)==4&&Rally.prefix(1000)==64);
        Profile.finish(System.nanoTime(),0);
        check(Profile.row(0).split(",").length==Profile.header().split(",").length);
        System.out.println("1.5 auto hooks, occlusion 200000, index ranges, path/script cache, AI prefix and profile pass");
    }
}
