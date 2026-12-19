package pzlight;
import java.util.*;
import java.nio.*;
import zombie.core.physics.Transform;
public class Check4 {
    public static void main(String[] args){
        var rng=new Random(842);
        for(int w:new int[]{127,128,256,513,1024})for(boolean preserve:new boolean[]{false,true}){
            int h=w+5;
            ByteBuffer s=ByteBuffer.allocateDirect(w*h*16),dst=ByteBuffer.allocateDirect(w*h*4);
            for(int i=0;i<s.capacity();i++)s.put(i,(byte)(rng.nextBoolean()?0:rng.nextInt(256)));
            Mip.compute(s,dst,w,h,preserve);
            for(int i=0;i<w*h;i++)for(int c=0;c<4;c++){
                int count=0,sum=0;for(int j=0;j<4;j++){
                    int pos=4*((2*(i/w)+(j>>1))*2*w+2*(i%w)+(j&1));
                    if((j==0&&preserve)||s.get(pos+3)!=0){sum+=s.get(pos+c)&255;count++;}
                }
                if((dst.get(i*4+c)&255)!=sum/Math.max(1,count))throw new AssertionError(i);
            }
        }
        System.out.println("mip pass");
        for(int width:new int[]{8,17,128,512}){
            int n=width*(width+7);
            var a=ByteBuffer.allocateDirect(n*16);var d=ByteBuffer.allocateDirect(n*4);
            for(int i=0;i<a.capacity();i++)a.put(i,(byte)rng.nextInt(256));
            Loading.box(a,d,width,width+7);
            for(int i=0;i<n;i++)for(int c=0;c<4;c++){
                int j=8*((i/width)*2*width+i%width)+c;
                int v=(a.get(j)&255)+(a.get(j+4)&255)+(a.get(j+8*width)&255)+(a.get(j+8*width+4)&255);
                if(v/4!=(d.get(i*4+c)&255))throw new AssertionError("average");
            }
        }
        var pixels=ByteBuffer.allocateDirect(65536*4);
        for(int i=0;i<65536;i++)for(int c=0;c<4;c++)pixels.put(i*4+c,(byte)(c==3?i>>8:i));
        Loading.alphaPixels(pixels,65536);
        for(int i=0;i<65536;i++)for(int c=0;c<4;c++){
            int expect=c==3?i>>8:(int)((i&255)*(i>>8)/255f);
            if((pixels.get(4*i+c)&255)!=expect)throw new AssertionError("alpha");
        }
        if(Loading.budget(4,8192,16384,8192)!=50L*1048576||Loading.budget(16,8192,32768,1536)!=50L*1048576)throw new AssertionError("memory");
        for(int a=0;a<256;a++)for(int b=0;b<256;b++)for(int c=0;c<256;c++){
            int p=a+b-c,x=Math.abs(p-a),y=Math.abs(p-b),z=Math.abs(p-c);
            int expected=x<=y&&x<=z?a:y<=z?b:c;
            if(Loading.predict(a,b,c)!=expected)throw new AssertionError("Paeth "+a+" "+b+" "+c);
        }
        for(int pass=0;pass<200;pass++){
            byte[] pal=new byte[768],alpha=new byte[256],line=new byte[1025],colors=new byte[3073];
            rng.nextBytes(pal);rng.nextBytes(alpha);rng.nextBytes(line);rng.nextBytes(colors);
            if(pass%2==0)alpha=null;
            var out=ByteBuffer.allocateDirect(4101);out.position(5);
            if(!Loading.indexed(out,line,pal,alpha)||out.position()!=4101)throw new AssertionError("index");
            for(int i=0;i<1024;i++)for(int j=0;j<4;j++){
                int k=line[i+1]&255;
                if(out.get(5+4*i+j)!=(j==3?alpha==null?-1:alpha[k]:pal[3*k+j]))throw new AssertionError("palette");
            }
            out.position(5);
            byte[] tr=pass%2==0?null:new byte[]{0,colors[1],0,colors[2],0,colors[3]};
            if(!Loading.color(out,colors,tr)||out.position()!=4101)throw new AssertionError("color");
            for(int i=0;i<1024;i++){
                int k=1+i*3;
                for(int j=0;j<3;j++)if(out.get(5+4*i+j)!=colors[k+j])throw new AssertionError("rgb");
                if(out.get(8+4*i)!=(tr!=null&&tr[1]==colors[k]&&tr[3]==colors[k+1]&&tr[5]==colors[k+2]?0:-1))throw new AssertionError("key");
            }
        }
        System.out.println("png pass");
        System.out.println("load pass");
        var a=new Transform();var b=new Transform();var tmp=new org.joml.Vector3f();
        for(int i=0;i<100000;i++){
            a.origin.set(rng.nextFloat(),rng.nextFloat(),rng.nextFloat());
            b.origin.set(a.origin).add(rng.nextFloat()*.015f,0,0);
            a.basis.rotationY(rng.nextFloat());b.basis.set(a.basis).rotateY(rng.nextFloat()*.002f);
            a.basis.getColumn(2,tmp);float x=tmp.x,z=tmp.z;b.basis.getColumn(2,tmp);
            boolean expected=Math.abs(a.origin.x-b.origin.x)>.01f||Math.abs(a.origin.z-b.origin.z)>.01f||(int)a.origin.y!=(int)b.origin.y||Math.abs(x-tmp.x)>.001f||Math.abs(z-tmp.z)>.001f;
            if(Physics.moved(a,b)!=expected)throw new AssertionError(i);
        }
        System.out.println("physics pass");
    }
}
