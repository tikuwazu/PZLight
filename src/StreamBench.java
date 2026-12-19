package pzlight;
import java.nio.*;
import java.nio.file.*;
import java.util.*;
import zombie.core.textures.TextureDraw;
public class StreamBench {
    static final int N=4096;
    static final TextureDraw[] data=new TextureDraw[N];
    static final FloatBuffer f=ByteBuffer.allocateDirect(N*144).order(ByteOrder.nativeOrder()).asFloatBuffer();
    static final ShortBuffer s=ByteBuffer.allocateDirect(N*12).order(ByteOrder.nativeOrder()).asShortBuffer();
    static long reference;
    static long time(boolean rust){
        Kernels.stream=rust;
        long start=System.nanoTime();
        for(int j=0;j<200;j++){
            f.clear();s.clear();GlStream.begin(s);
            for(int i=0;i<N;i++)IsoBatch.local.get().pack(data[i],f,s,i*4,true,(i&7)==0,(i&31)==0);
            GlStream.end(s);
        }
        long elapsed=System.nanoTime()-start;
        long hash=123;
        for(int i=0;i<s.position();i++)hash=hash*31+s.get(i);
        for(int i=0;i<f.position();i++)hash=hash*31+Float.floatToRawIntBits(f.get(i));
        if(reference==0)reference=hash;
        if(reference!=hash)throw new AssertionError();
        return elapsed;
    }
    public static void main(String[] args){
        Light.log=Path.of("native-test.txt").toAbsolutePath();
        Kernels.init(Light.log.getParent(),"compat",true);
        Random rng=new Random(120);
        for(int i=0;i<N;i++){
            var d=data[i]=new TextureDraw();d.col0=rng.nextInt();d.col2=rng.nextInt();d.singleCol=i%2==0;d.x0=rng.nextFloat();d.flipped=i%3==0;
        }
        long[][] t=new long[2][11];
        for(int i=-6;i<11;i++)for(int j=0;j<2;j++){
            int k=(i+j)&1;long dt=time(k!=0);if(i>=0)t[k][i]=dt;
        }
        if(!Kernels.active||!GlStream.uploaded)throw new AssertionError();
        for(int i=0;i<2;i++){Arrays.sort(t[i]);System.out.printf(Locale.ROOT,"%s %.3f ns/quad hash %d%n",i==0?"immediate":"deferred",t[i][5]/(N*200.0),reference);}
    }
}