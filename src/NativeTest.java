package pzlight;
import java.nio.*;
import java.nio.file.*;
import java.util.*;
import zombie.core.textures.TextureDraw;
public final class NativeTest {
    static void ok(boolean b){if(!b)throw new AssertionError();}
    public static void main(String[] args)throws Exception{
        Light.log=Path.of("native-test.txt").toAbsolutePath();
        Kernels.init(Light.log.getParent(),"compat",true);
        if(args.length!=0){ok(!Kernels.active);System.out.println("fallback OK");return;}
        ok(Kernels.active);
        Random r=new Random(17);
        for(int n:new int[]{1024,1025,65536,65537}){
            ByteBuffer a=ByteBuffer.allocateDirect(n*4+3);a.position(1);a=a.slice();a.limit(4*n);
            ByteBuffer b=ByteBuffer.allocate(4*n);
            for(int i=0;i<n;i++)for(int k=0;k<4;k++){
                byte v=(byte)(n==65536?(k==3?i>>8:i):r.nextInt(256));
                a.put(4*i+k,v);b.put(4*i+k,v);
            }
            a.position(5);ok(Kernels.alpha(a,n));ok(a.position()==5);a.position(0);
            Loading.alphaPixels(b,n);ok(a.equals(b));
        }
        System.out.println("RGBA all 65536, odd sizes, offsets pass");
        for(int k=0;k<10000;k++){
            int n=32+r.nextInt(151);float[] a=new float[n*2];
            for(int i=0;i<a.length;i++)a[i]=k%3==0?r.nextInt(10):Float.intBitsToFloat(r.nextInt());
            float x=r.nextFloat(),y=r.nextFloat(),max=k%3==1?100:Float.POSITIVE_INFINITY;
            float min=max;int want=-1;
            for(int i=0;i<n;i++){float v=Rally.distance(x,y,a[2*i],a[2*i+1]);if(v<min){min=v;want=i;}}
            ok(Kernels.scan(a,n,x,y,max)==want);
        }
        System.out.println("nearest 10000 pass");
        Kernels.stream=true;
        var draw=new TextureDraw();
        var f=FloatBuffer.allocate(36);
        for(int count:new int[]{1,63,64,127,128,129,4095,4096,4097,16384}){
            var buffer=ByteBuffer.allocateDirect(12*count+12).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer();
            buffer.position(1);GlStream.begin(buffer);
            for(int i=0;i<count;i++){
                draw.singleCol=false;draw.col0=0;draw.col2=i%2;
                IsoBatch.local.get().pack(draw,f.clear(),buffer,4*i,true,false,false);
            }
            GlStream.end(buffer);
            ok(buffer.position()==1+count*6&&buffer.get(0)==0&&buffer.get(buffer.position())==0);
            int[] pattern={0,1,2,0,2,3};
            for(int i=0;i<count;i++)for(int j=0;j<6;j++)ok(buffer.get(1+i*6+j)==(short)(4*i+((pattern[j]+i%2)&3)));
        }
        ok(GlStream.uploaded);
        GlStream.automatic=true;
        var q=IsoBatch.local.get();
        var testBuffer=ByteBuffer.allocateDirect(12*256).order(ByteOrder.nativeOrder()).asShortBuffer();
        q.lastQuads=0;
        GlStream.begin(testBuffer);ok(q.target==null);
        testBuffer.position(6*256);GlStream.end(testBuffer);
        GlStream.begin(testBuffer.clear());ok(q.target==testBuffer);
        GlStream.end(testBuffer);GlStream.begin(testBuffer);ok(q.target==null);
        GlStream.end(testBuffer);GlStream.automatic=false;
        System.out.println("automatic batch gate pass");
        System.out.println("index batches, tails, cursor and diagonal pass");
        var invalid=ShortBuffer.allocate(6);
        ok(!Kernels.expand(new byte[0],invalid,0,1,0));
        ok(!Kernels.alpha(ByteBuffer.allocateDirect(12),1024));
        ok(Kernels.scan(new float[12],33,1,1,1)==-2);
        ok(Kernels.active);
        System.out.println("invalid bounds pass");
        var nodes=new Work.Nodes();var ref=new ArrayList<Object>();
        Object[] keys=new Object[80];Arrays.setAll(keys,i->new Object());
        for(int i=0;i<8000;i++){
            Object key=keys[r.nextInt(keys.length)];
            if(ref.size()<50||r.nextBoolean()){nodes.add(key);ref.add(key);}
            else if(r.nextBoolean()){ok(nodes.remove(key)==ref.remove(key));}
            else {int k=r.nextInt(ref.size());ok(nodes.remove(k)==ref.remove(k));}
            ok(nodes.size()==ref.size()&&nodes.contains(key)==ref.contains(key));
            ok((Work.find(nodes,key)!=null)==ref.contains(key));
        }
        System.out.println("A* multiset 8000 pass");
    }
}