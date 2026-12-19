package pzlight;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
public final class Work {
    private static final ClassValue<Boolean> identity=new ClassValue<>(){
        protected Boolean computeValue(Class<?> c){
            try{return c.getMethod("equals",Object.class).getDeclaringClass()==Object.class;}
            catch(Exception e){return false;}
        }
    };
    static boolean plain(Object o){return o!=null&&identity.get(o.getClass());}
    // Used exclusively for the private A* list. Never change heap order, poll semantics or tie breaks.
    public static final class Nodes extends ArrayList<Object>{
        private IdentityHashMap<Object,Integer> index;
        private boolean fallback;
        public Nodes(){super();}
        public Nodes(int cap){super(cap);}
        @Override public boolean add(Object x){
            if(!fallback){
                if(!plain(x))fallback=true;
                else if(size()==31&&index==null){
                    index=new IdentityHashMap<>(64);
                    for(Object p:this)index.merge(p,1,Integer::sum);
                }
                if(!fallback&&index!=null)index.merge(x,1,Integer::sum);
            }
            return super.add(x);
        }
        @Override public boolean remove(Object x){
            boolean yes=super.remove(x);
            if(yes&&index!=null&&!fallback){
                if(!plain(x))fallback=true;
                else {
                    Integer count=index.get(x);
                    if(count==null)fallback=true;
                    else if(count==1)index.remove(x);
                    else index.put(x,count-1);
                }
            }
            return yes;
        }
        @Override public Object remove(int at){
            Object old=super.remove(at);
            if(index!=null&&!fallback){
                Integer count=index.get(old);
                if(count==null)fallback=true;
                else if(count==1)index.remove(old);
                else index.put(old,count-1);
            }
            return old;
        }
        @Override public boolean contains(Object x){
            return !fallback&&index!=null&&plain(x)?index.containsKey(x):super.contains(x);
        }
        @Override public void clear(){
            super.clear();fallback=false;
            if(index!=null){if(index.size()>8192)index=null;else index.clear();}
        }
    }
    public static Object find(ArrayList<?> a,Object x){
        if(a instanceof Nodes n&&!n.fallback&&n.index!=null)return n.index.containsKey(x)?x:null;
        for(int i=0;i<a.size();i++){Object p=a.get(i);if(p.equals(x))return p;}
        return null;
    }
    // The game only calls add, remove(int), clear, contains and sort on this private stack.
    public static final class Jobs extends Stack<Object>{
        private final IdentityHashMap<Object,Integer> index=new IdentityHashMap<>();
        @Override public synchronized boolean add(Object x){
            boolean result=super.add(x);index.merge(x,1,Integer::sum);return result;
        }
        @Override public synchronized Object remove(int i){
            Object x=super.remove(i);int n=index.get(x);
            if(n==1)index.remove(x);else index.put(x,n-1);return x;
        }
        @Override public synchronized boolean contains(Object x){return plain(x)?index.containsKey(x):super.contains(x);}
        @Override public synchronized void clear(){super.clear();index.clear();}
    }
    public static boolean lit(Stack<?> lights,Object x,int i){
        if(lights.getClass()==Stack.class&&plain(x)){
            synchronized(lights){
                if(i<lights.size()&&lights.get(i)==x)return true;
                return lights.contains(x);
            }
        }
        return lights.contains(x);
    }
    public static boolean remove(List<?> a,Object x,int i){
        if(a.getClass()==ArrayList.class&&plain(x)&&i>=0&&i<a.size()&&a.get(i)==x){a.remove(i);return true;}
        return a.remove(x);
    }
    // Eight levels, including the trailing row/column on odd dimensions.
    static final class DepthWorker {
        static final java.util.concurrent.ThreadPoolExecutor pool=new java.util.concurrent.ThreadPoolExecutor(
            0,1,5,java.util.concurrent.TimeUnit.SECONDS,new java.util.concurrent.ArrayBlockingQueue<>(1),
            Thread.ofPlatform().daemon().name("PZ depth rows").factory());
    }
    static final boolean parallelDepth=Runtime.getRuntime().availableProcessors()>=4;
    public static void reduce(float[][] depth,int[] w,int[] h){
        for(int k=1;k<8;k++){
            float[] src=depth[k-1],dst=depth[k];int stride=w[k-1],rows=h[k-1],width=w[k],height=h[k];
            if(parallelDepth&&src!=dst&&height>=2&&(long)width*height>=65536){
                int cut=height/2;
                var task=new java.util.concurrent.FutureTask<Void>(()->{
                    rows(src,dst,stride,rows,width,height,0,cut);return null;
                });
                try{DepthWorker.pool.execute(task);}
                catch(java.util.concurrent.RejectedExecutionException ex){task.run();}
                // Join even if the caller fails. A level never escapes its frame.
                try{rows(src,dst,stride,rows,width,height,cut,height);}
                finally{
                    boolean interrupted=false;
                    try{
                        for(;;)try{task.get();break;}
                        catch(InterruptedException ex){interrupted=true;}
                        catch(java.util.concurrent.ExecutionException ex){throw new IllegalStateException(ex.getCause());}
                    }finally{if(interrupted)Thread.currentThread().interrupt();}
                }
            }else rows(src,dst,stride,rows,width,height,0,height);
        }
    }
    static void rows(float[] src,float[] dst,int stride,int rows,int width,int height,int first,int end){
            for(int y=first;y<end;y++){
                int y0=y*2,y1=y+1==height?rows-1:Math.min(rows-1,y0+1);
                int off=y0*stride;
                for(int x=0;x<width;x++){
                    int x0=x*2,x1=x+1==width?stride-1:Math.min(stride-1,x0+1);
                    float m=0;
                    if(x1==x0+1&&y1==y0+1){
                        int i=off+x0;
                        m=Math.max(Math.max(Math.max(Math.max(0f,src[i]),src[i+1]),src[i+stride]),src[i+stride+1]);
                    }else for(int r=y0;r<=y1;r++)for(int col=x0;col<=x1;col++)m=Math.max(m,src[r*stride+col]);
                    dst[y*width+x]=m;
                }
            }
    }
    static final class SortSpace {long[] tmp;int[] counts=new int[256];}
    private static final ThreadLocal<SortSpace> scratch=ThreadLocal.withInitial(SortSpace::new);
    public static void batch(long[] a,int start,int end){
        if(start!=0||end<4096||end>131072||end>a.length){Arrays.sort(a,start,end);return;}
        long changes=0;boolean ordered=true;
        for(int i=1;i<end;i++){changes|=a[i]^a[0];if(a[i]<a[i-1])ordered=false;}
        if(ordered)return;
        SortSpace s=scratch.get();
        if(s.tmp==null||s.tmp.length<end)s.tmp=new long[Integer.highestOneBit(end-1)*2];
        long[] in=a,out=s.tmp;int[] c=s.counts;
        for(int shift=0;shift<64;shift+=8){
            if(((changes>>>shift)&255)==0)continue;
            int mask=shift==56?128:0;
            Arrays.fill(c,0);
            for(int i=0;i<end;i++)c[((int)(in[i]>>>shift)&255)^mask]++;
            int prefix=0;
            for(int i=0;i<256;i++){int n=c[i];c[i]=prefix;prefix+=n;}
            for(int i=0;i<end;i++){long x=in[i];out[c[((int)(x>>>shift)&255)^mask]++]=x;}
            long[] t=in;in=out;out=t;
        }
        if(in!=a)System.arraycopy(in,0,a,0,end);
    }
    static volatile int shadowLimit;
    static int budget(int total,int free){return total>0&&free>0&&(total<=3072||free<768)?512:1024;}
    public static int shadow(int requested){
        int limit=shadowLimit;
        if(limit==0)limit=detect();
        return Math.min(requested,limit);
    }
    private static synchronized int detect(){
        if(shadowLimit!=0)return shadowLimit;
        int limit=1024;
        try{
            Object caps=Class.forName("org.lwjgl.opengl.GL").getMethod("getCapabilities").invoke(null);
            if(caps.getClass().getField("GL_NVX_gpu_memory_info").getBoolean(caps)){
                var read=Class.forName("org.lwjgl.opengl.GL11").getMethod("glGetInteger",int.class);
                int total=(int)read.invoke(null,0x9047)/1024,free=(int)read.invoke(null,0x9049)/1024;
                limit=budget(total,free);
                Light.note("NVX total/free MiB "+total+"/"+free);
            }
        }catch(ReflectiveOperationException|RuntimeException|LinkageError ignored){}
        Light.note("shadow cap "+limit);
        return shadowLimit=limit;
    }
}
