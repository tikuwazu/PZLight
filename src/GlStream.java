package pzlight;
import java.nio.*;
import org.lwjgl.opengl.*;
import zombie.core.VBO.GLVertexBufferObject;

public final class GlStream {
    static final ThreadLocal<GLVertexBufferObject> mapping=new ThreadLocal<>();
    static boolean reported,uploaded,bulkReported;
    static boolean automatic;
    static final java.util.concurrent.atomic.LongAdder limited=new java.util.concurrent.atomic.LongAdder();
    record Memory(int free,long evictions,long evicted,long stamp){}
    static volatile Memory memory;
    static volatile boolean pressure;
    static void observe(Memory m){
        Memory old=memory;
        boolean recent=old!=null&&m.stamp-old.stamp>=0&&m.stamp-old.stamp<=5_000_000_000L;
        pressure=m.free<768||recent&&(m.evictions>old.evictions||m.evicted>old.evicted||pressure&&m.free<1024);
        memory=m;
    }
    static boolean constrained(){
        Memory m=memory;
        return m!=null&&(pressure||m.free<768)&&System.nanoTime()-m.stamp<=5_000_000_000L;
    }
    static long deadline;
    static boolean unavailable;
    // Optional driver counters. Only called inside the existing GL render path.
    static void sampleMemory(){
        if(unavailable||!automatic||Light.diagnostic)return;
        long now=System.nanoTime();
        if(deadline!=0&&now-deadline<0)return;
        deadline=now+2_000_000_000L;
        try{
            if(!GL.getCapabilities().GL_NVX_gpu_memory_info){unavailable=true;return;}
            int free=GL11.glGetInteger(0x9049);
            if(free<=0){memory=null;return;}
            observe(new Memory(free/1024,Integer.toUnsignedLong(GL11.glGetInteger(0x904A)),
                Integer.toUnsignedLong(GL11.glGetInteger(0x904B)),now));
        }catch(RuntimeException|LinkageError ex){unavailable=true;memory=null;}
    }
    static String stats(){
        Memory m=memory;
        return m==null||System.nanoTime()-m.stamp>5_000_000_000L?",,":m.free+","+m.evictions+","+m.evicted;
    }
    static long cap(long base,long requested){
        Memory m=memory;
        if(!constrained())return requested;
        if(requested>base)limited.increment();
        return base;
    }
    static void detect(){
        if(!Kernels.probe)return;
        Kernels.probe=false;
        try{
            var cap=GL.getCapabilities();
            String device=GL11.glGetString(GL11.GL_RENDERER);
            if(device==null)return;
            boolean zink=device.toLowerCase(java.util.Locale.ROOT).contains("zink");
            if(automatic)Kernels.stream=Kernels.active&&cap.OpenGL30&&!zink;
            Kernels.fastMap&=cap.OpenGL30&&!zink;
            Profile.note("GL renderer="+device+" Zink="+zink+" indices="+Kernels.stream+" map="+Kernels.fastMap);
        }catch(LinkageError|RuntimeException ex){Kernels.stream=Kernels.fastMap=false;Profile.note("GL default "+ex);}
    }
    public static ByteBuffer map(GLVertexBufferObject obj){
        long start=System.nanoTime();
        try{return mapInner(obj);}finally{Profile.finish(start,12);}
    }
    static ByteBuffer mapInner(GLVertexBufferObject obj){
        detect();
        if(!Kernels.fastMap||obj.getClass()!=GLVertexBufferObject.class)return obj.map();
        mapping.set(obj);
        try{return obj.map();}finally{mapping.set(null);}
    }
    // Only on an already allocated, unmodified ring buffer. No UNSYNCHRONIZED flag.
    public static ByteBuffer reuse(Object obj,ByteBuffer old,long size,int type,boolean mapped){
        if(!Kernels.fastMap||mapped||old==null||old.capacity()!=size||size<=0||
           (type!=34962&&type!=34963)||mapping.get()!=obj)return null;
        try{
            ByteBuffer next=GL30.glMapBufferRange(type,0,size,GL30.GL_MAP_WRITE_BIT|GL30.GL_MAP_INVALIDATE_BUFFER_BIT,old);
            if(next!=null){
                if(!reported){reported=true;Profile.note("GL range active");}
                return next.order(ByteOrder.nativeOrder()).clear();
            }
        }catch(RuntimeException|LinkageError ex){Profile.note("GL range fallback "+ex);}
        Kernels.fastMap=false;return null;
    }
    // Defer index writes only inside a verified ring next() ... render() interval.
    // Never retain a writable view after render(), or read back GPU data.
    public static void begin(ShortBuffer buffer){
        var q=IsoBatch.local.get();
        q.target=Kernels.stream&&(!automatic||q.lastQuads>=Kernels.threshold)&&buffer!=null&&buffer.isDirect()&&buffer.order()==ByteOrder.LITTLE_ENDIAN?buffer:null;
        q.pending=0;
    }
    public static void end(ShortBuffer buffer){
        sampleMemory();
        var q=IsoBatch.local.get();
        if(buffer!=null){q.lastQuads=buffer.position()/6;Profile.quads.add(q.lastQuads);}
        if(q.target!=null&&q.target==buffer)flush(q);
        q.target=null;q.pending=0;
    }
    static final java.util.concurrent.atomic.LongAdder parallel=new java.util.concurrent.atomic.LongAdder();
    static final class Workers{
        static final java.util.concurrent.ThreadPoolExecutor pool=new java.util.concurrent.ThreadPoolExecutor(
            0,1,4,java.util.concurrent.TimeUnit.SECONDS,new java.util.concurrent.ArrayBlockingQueue<>(2),
            Thread.ofPlatform().daemon().name("PZ ISO topology").factory());
    }
    // Only private topology data crosses threads. No GL buffer or texture reference.
    static final class Plan implements Runnable {
        static final int N=256;
        final byte[] flags=new byte[N];
        final short[] indices=new short[N*6];
        volatile boolean busy;
        boolean ready;
        int base,backoff;
        boolean matches(IsoBatch q){
            return !busy&&ready&&q.base==base&&java.util.Arrays.equals(flags,0,N,q.flags,0,N);
        }
        void request(IsoBatch q){
            if(busy||matches(q))return;
            if(backoff>0){backoff--;return;}
            System.arraycopy(q.flags,0,flags,0,N);
            base=q.base;ready=false;busy=true;
            try{Workers.pool.execute(this);}catch(RuntimeException ex){busy=false;backoff=256;}
        }
        public void run(){
            try{
                for(int i=0;i<N;i++){
                    int a=base+i*4,b=a+flags[i],p=i*6;
                    indices[p]=(short)b;indices[p+1]=(short)(b+1);indices[p+2]=(short)(b+2);
                    indices[p+3]=(short)b;indices[p+4]=(short)(b+2);indices[p+5]=(short)(a==b?a+3:a);
                }
                ready=true;
            }finally{busy=false;}
        }
    }
    static final boolean multi=Runtime.getRuntime().availableProcessors()>=4;
    static boolean collect(IsoBatch q,ShortBuffer s,int pos,int cursor,boolean alternate){
        if(q.target!=s)return false;
        if(q.pending!=0&&(q.start+6*q.pending!=pos||q.base+4*q.pending!=cursor||q.pending==q.flags.length))flush(q);
        if(q.pending==0){q.start=pos;q.base=cursor;q.alternate=false;q.allAlternate=true;}
        if(alternate){if(!q.alternate)q.firstFlip=q.pending;q.lastFlip=q.pending;q.alternate=true;}
        else q.allAlternate=false;
        q.flags[q.pending++]=(byte)(alternate?1:0);
        if(q.pending==Plan.N&&multi&&q.alternate&&!q.allAlternate){
            if(q.plan==null)q.plan=new Plan();
            q.plan.request(q);
        }
        return true;
    }
    // Standard diagonal. One bulk transfer into the game's mapped range.
    static final short[] standard=table();
    static short[] table(){
        short[] a=new short[6*16384];
        for(int i=0,p=0;i<65536;i+=4){
            a[p++]=(short)i;a[p++]=(short)(i+1);a[p++]=(short)(i+2);
            a[p++]=(short)i;a[p++]=(short)(i+2);a[p++]=(short)(i+3);
        }
        return a;
    }
    static final class Reverse {
        static final short[] table=make();
        static short[] make(){
            short[] result=new short[standard.length];
            for(int i=0;i<result.length;i++)
                result[i]=(short)(standard[i]+(i%6==5?-3:1));
            return result;
        }
    }
    static void flush(IsoBatch q){
        int n=q.pending;
        if(n==0)return;
        // Sparse alternate diagonals: copy long standard runs straight to
        // mapped memory and generate only the mixed middle. No GPU readback.
        if(n>=128&&q.alternate&&!q.allAlternate&&q.base>=0&&(q.base&3)==0&&q.base<=65536-4*n
            &&q.lastFlip-q.firstFlip<48){
            int left=q.firstFlip,right=n-q.lastFlip-1;
            int offset=6*(q.base/4);
            if(left!=0)q.target.put(q.start,standard,offset,left*6);
            if(right!=0)q.target.put(q.start+(n-right)*6,standard,offset+(n-right)*6,right*6);
            for(int i=left;i<n-right;i++)
                q.target.put(q.start+i*6,q.flags[i]==0?standard:Reverse.table,offset+i*6,6);
            Hot.renders.add(n);Profile.bulk.add(n*6L);q.pending=0;return;
        }
        if(n>=Plan.N&&q.plan!=null&&q.alternate&&!q.allAlternate){
            if(q.plan.matches(q)){
                q.target.put(q.start,q.plan.indices,0,Plan.N*6);
                parallel.add(Plan.N);
                n-=Plan.N;q.start+=Plan.N*6;q.base+=Plan.N*4;
                if(n==0){q.pending=0;return;}
                System.arraycopy(q.flags,Plan.N,q.flags,0,n);
            }else if(q.plan.busy)q.plan.backoff=32;
        }
        if(n>=32&&(!q.alternate||q.allAlternate)&&q.base>=0&&(q.base&3)==0&&q.base<=65536-4*n){
            q.target.put(q.start,q.alternate?Reverse.table:standard,6*(q.base/4),6*n);
            Profile.bulk.add(n*6L);
            if(!bulkReported){bulkReported=true;Profile.note("ISO bulk indices active "+n);}
        }else if(n>=Kernels.threshold&&Kernels.expand(q.flags,q.target,q.start,n,q.base)){
            Evidence.rustQuads.add(n);
            if(!uploaded){uploaded=true;Profile.note("Rust ISO indices active "+n);}
        }else{
            Evidence.javaQuads.add(n);
            ShortBuffer s=q.target;
            for(int i=0;i<n;i++){
                int a=q.base+4*i,b=a+q.flags[i],p=q.start+6*i;
                s.put(p,(short)b).put(p+1,(short)(b+1)).put(p+2,(short)(b+2));
                s.put(p+3,(short)b).put(p+4,(short)(b+2)).put(p+5,(short)(b==a?a+3:a));
            }
        }
        q.pending=0;
    }
}
