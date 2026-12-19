package pzlight;
import java.util.concurrent.*;
import zombie.iso.IsoUtils;

/** Speculative member distances for the next group pass. No entity is
 * accessed by the worker. No result is used without matching both deltas. */
public final class MemberMath {
    static final int CAP=4096, MIN=32;
    static final ThreadLocal<Pass> passes=ThreadLocal.withInitial(Pass::new);
    static final class Job implements Runnable {
        final float[] dx=new float[CAP],dy=new float[CAP],out=new float[CAP];
        int count;volatile boolean ready;
        public void run(){
            for(int i=0;i<count;i++){
                double x=dx[i],y=dy[i];out[i]=(float)(x*x+y*y);
            }
            ready=true;
        }
        boolean matches(int i,float x,float y){
            return i<count&&x==dx[i]&&y==dy[i]&&Float.isFinite(x)&&Float.isFinite(y);
        }
    }
    static final class Executor {
        static final ThreadPoolExecutor pool=new ThreadPoolExecutor(0,1,3,TimeUnit.SECONDS,
            new ArrayBlockingQueue<>(2),Thread.ofPlatform().daemon().name("PZ member distances").factory());
    }
    static final class Pass {
        Job active,write=new Job(),spare=new Job();
        int seen,used,cooldown;
        boolean enabled,read;
        void begin(){
            seen=used=0;enabled=cooldown==0;
            if(!enabled){cooldown--;return;}
            read=active!=null&&active.ready;
            write.count=0;
        }
        float next(float a,float b,float c,float d){
            if(enabled&&seen<CAP){
                int i=seen++;float dx=c-a,dy=d-b;
                write.dx[i]=dx;write.dy[i]=dy;write.count=seen;
                if(read&&active.matches(i,dx,dy)){used++;return active.out[i];}
            }
            return IsoUtils.DistanceToSquared(a,b,c,d);
        }
        void end(){
            if(!enabled)return;
            enabled=false;
            if(used!=0)Hot.consumed.add(used);
            if(active!=null&&!active.ready){cooldown=32;return;}
            if(active!=null){spare=active;active=null;}
            if(seen<MIN){cooldown=3;return;}
            if(read&&used*2<seen){cooldown=32;return;}
            Job pending=write;pending.ready=false;
            try{
                Executor.pool.execute(pending);active=pending;write=spare;spare=null;
                Hot.workers.add(seen);
            }catch(RejectedExecutionException ex){cooldown=64;}
        }
    }
    public static void begin(){if(Light.distanceReady)passes.get().begin();}
    public static void end(){passes.get().end();}
    public static float dist(float a,float b,float c,float d){return passes.get().next(a,b,c,d);}
}
