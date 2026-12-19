package pzlight;
import java.nio.*;
import java.util.concurrent.*;
import zombie.core.textures.MipMapLevel;
public final class Mip {
    static final ForkJoinPool workers=new ForkJoinPool(Math.max(1,Math.min(3,Runtime.getRuntime().availableProcessors()/3)));
    public static boolean run(MipMapLevel a,MipMapLevel b,boolean preserve){
        if(b.width<128||b.height<128||a.width!=b.width*2||a.height!=b.height*2
            ||zombie.debug.DebugOptions.instance.isoSprite.worldMipmapColors.getValue())return false;
        ByteBuffer in=a.getBuffer(),out=b.getBuffer();
        if(in.limit()<(long)a.width*a.height*4||out.limit()<(long)b.width*b.height*4||out.isReadOnly())return false;
        out.rewind();
        compute(in,out,b.width,b.height,preserve);
        return true;
    }
    static void compute(ByteBuffer src,ByteBuffer dst,int w,int h,boolean preserve){
        if(w*h<65536 || Runtime.getRuntime().availableProcessors()<=2 || workers.getQueuedSubmissionCount()>=workers.getParallelism()){
            rows(src,dst,w,0,h,preserve);
            return;
        }
        int parts=workers.getParallelism()+1;
        ForkJoinTask<?>[] tasks=new ForkJoinTask<?>[parts-1];
        for(int i=1;i<parts;i++){
            int lo=h*i/parts,hi=h*(i+1)/parts;
            ByteBuffer a=src.duplicate().order(ByteOrder.LITTLE_ENDIAN),b=dst.duplicate().order(ByteOrder.LITTLE_ENDIAN);
            tasks[i-1]=workers.submit(()->rows(a,b,w,lo,hi,preserve));
        }
        rows(src,dst,w,0,h/parts,preserve);
        for(var task:tasks)task.join();
    }
    static final java.lang.invoke.VarHandle LE=java.lang.invoke.MethodHandles.byteBufferViewVarHandle(int[].class,ByteOrder.LITTLE_ENDIAN);
    static int get(ByteBuffer b,int p){return (int)LE.get(b,p);}
    static void rows(ByteBuffer a,ByteBuffer b,int w,int lo,int hi,boolean preserve){
        final int mask=0x00ff00ff,stride=w*8;
        for(int y=lo;y<hi;y++)for(int x=0;x<w;x++){
            int i=2*y*stride+x*8;
            int p=get(a,i),q=get(a,i+4),r=get(a,i+stride),s=get(a,i+stride+4);
            int n=4;
            if(!preserve&&(p>>>24)==0){n--;p=0;}
            if((q>>>24)==0){n--;q=0;}
            if((r>>>24)==0){n--;r=0;}
            if((s>>>24)==0){n--;s=0;}
            int rg=(p&mask)+(q&mask)+(r&mask)+(s&mask);
            int ba=((p>>>8)&mask)+((q>>>8)&mask)+((r>>>8)&mask)+((s>>>8)&mask);
            int result=switch(n){
                case 4->((rg>>>2)&mask)|(((ba>>>2)&mask)<<8);
                case 2->((rg>>>1)&mask)|(((ba>>>1)&mask)<<8);
                case 3->(rg&65535)/3|(((ba&65535)/3)<<8)|(((rg>>>16)/3)<<16)|(((ba>>>16)/3)<<24);
                default->rg|(ba<<8);
            };
            LE.set(b,4*(y*w+x),result);
        }
    }
}
