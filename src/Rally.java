package pzlight;
import java.util.*;
import java.util.concurrent.*;
import zombie.SandboxOptions;
import zombie.characters.ZombieGroup;
import zombie.core.math.PZMath;
import zombie.iso.IsoUtils;

// Only arithmetic on private coordinate arrays can leave the game thread.
public final class Rally {
    static int scan(float[] xy,int lo,int hi,float x,float y,float bound){
        if(lo==0&&hi>=32&&Kernels.active){
            int nativePick=Kernels.scan(xy,hi,x,y,bound);
            if(nativePick>=-1){Evidence.nativePoints.add(hi);return nativePick;}
        }
        int pick=-1;
        for(int i=lo;i<hi;i++){
            float d=bounded(x,y,xy[2*i],xy[2*i+1],bound);
            if(d<bound){pick=i;bound=d;}
        }
        return pick;
    }
    static final boolean MULTI=Runtime.getRuntime().availableProcessors()>=2;
    static final class Lane implements Runnable {
        final float[] xy=new float[128];
        volatile int sent,done;
        int count,answer;float x,y,bound;
        volatile boolean ready;
        final Thread thread;
        Lane(){thread=Thread.ofPlatform().daemon().name("PZLight group distances").start(this);}
        public void run(){
            ready=true;
            while(true){
                int id=sent;
                if(id==done){java.util.concurrent.locks.LockSupport.park();continue;}
                answer=scan(xy,0,count,x,y,bound);
                done=id;
            }
        }
        void submit(int n,float ax,float ay,float max){
            x=ax;y=ay;bound=max;count=n;sent++;
            java.util.concurrent.locks.LockSupport.unpark(thread);
        }
    }
    static final class Gate {
        int misses,skip,previous,avoided,minUseful=12,retry;
        boolean issue(int groups){
            if(groups<minUseful&&++retry<512){avoided++;return false;}
            retry=0;
            return allow(groups);
        }
        void completed(boolean used){
            record(used);
            if(used)minUseful=Math.max(12,previous/2);
            else if(misses>=3){
                minUseful=Math.min(256,previous+Math.max(4,previous/2));
                if(previous<256)skip=0;
            }
        }
        boolean allow(int count){
            if(count<4)return false;
            // Resume immediately if the workload has grown significantly.
            if(skip>0 && count<2L*previous){skip--;avoided++;return false;}
            previous=count;return true;
        }
        void record(boolean used){
            if(used){misses=skip=0;return;}
            misses=Math.min(9,misses+1);
            skip=misses<3?0:1<<(misses-1);
        }
    }
    static final class Local {
        Lane lane;
        Lane worker(){if(lane==null)lane=new Lane();return lane;}
        final Gate gate=new Gate();
        Block block;
        final ZombieGroup[] groups=new ZombieGroup[64];
        int attempts,used,calls,peak,direct;
    }
    static final ThreadLocal<Local> local=ThreadLocal.withInitial(Local::new);
    static float distance(float x,float y,float xx,float yy){
        double dx=xx-x,dy=yy-y;return (float)(dx*dx+dy*dy);
    }
    static int choose(float[] xy,int n,float x,float y,float bound){
        if(!MULTI||n<4)return scan(xy,0,n,x,y,bound);
        Lane l=local.get().worker();
        if(l.sent!=l.done)return scan(xy,0,n,x,y,bound);
        int left=Math.min(64,n/2);
        System.arraycopy(xy,0,l.xy,0,left*2);
        l.submit(left,x,y,bound);
        int b=scan(xy,left,n,x,y,bound);
        int a=l.sent==l.done?l.answer:scan(xy,0,left,x,y,bound);
        if(a<0)return b;
        return b<0||distance(x,y,xy[a*2],xy[a*2+1])<=distance(x,y,xy[b*2],xy[b*2+1])?a:b;
    }
    // Per-search snapshots only: no cross-tick cache, no persistent game references.
    static final class Block {
        final float[] xy=new float[512];
        final ZombieGroup[] refs=new ZombieGroup[256];
        int count;
        float best;ZombieGroup chosen;
        void finish(float x,float y){
            int i=scan(xy,0,count,x,y,best);
            if(i>=0){chosen=refs[i];best=distance(x,y,xy[2*i],xy[2*i+1]);}
            Arrays.fill(refs,0,count,null);count=0;
        }
    }
    static int prefix(int groups){
        // Leave most of the work on the caller so it overlaps with the first candidates.
        return groups<12?0:Math.min(64,Math.max(4,groups>>>2));
    }
    // A squared coordinate alone is a lower bound. Use identical float
    // subtraction, double products and one final rounding to compare.
    static float bounded(float x,float y,float xx,float yy,float best){
        double dx=xx-x,xx2=dx*dx;
        if((float)xx2>=best)return best;
        double dy=yy-y;
        return (float)(xx2+dy*dy);
    }
    public static ZombieGroup closest(ArrayList<ZombieGroup> groups,float x,float y,float z){
        int travel=SandboxOptions.instance.zombieConfig.rallyTravelDistance.getValue();
        float bound=travel*travel,best=bound;
        int floor=PZMath.fastfloor(z);
        Local ctx=MULTI?local.get():null;
        Block batch=null;
        if(ctx!=null&&Kernels.active&&groups.size()>=48){
            if(ctx.block==null)ctx.block=new Block();
            batch=ctx.block;batch.best=bound;batch.chosen=null;batch.count=0;
        }
        int split=prefix(groups.size());
        Lane lane=split!=0&&ctx!=null&&ctx.gate.issue(groups.size())?ctx.worker():null;
        if(lane==null||!lane.ready||lane.sent!=lane.done){split=0;if(ctx!=null)ctx.direct++;}
        int n=0;boolean submitted=false,completedInTime=false;
        final int cutoff=groups.size()-Math.max(3,split);
        ZombieGroup found=null;
        for(int i=0;i<groups.size();i++){
            ZombieGroup g=groups.get(i);
            int size=Math.max(1,(int)(SandboxOptions.instance.zombieConfig.rallyGroupSize.getValue()*g.idealSizeFactor));
            if(g.isEmpty()){groups.remove(i--);continue;}
            var leader=g.getLeader();
            if(PZMath.fastfloor(leader.getZ())!=floor||g.size()>=size)continue;
            float gx=leader.getX(),gy=leader.getY();
            if(n==0&&i>cutoff)split=0;
            if(n<split){
                lane.xy[2*n]=gx;lane.xy[2*n+1]=gy;ctx.groups[n++]=g;
                if(n==split&&i<=cutoff){lane.submit(n,x,y,bound);submitted=true;ctx.attempts++;}
            }else if(batch!=null){
                int at=batch.count++;
                batch.xy[2*at]=gx;batch.xy[2*at+1]=gy;batch.refs[at]=g;
                if(batch.count==256)batch.finish(x,y);
            }else{
                float d=bounded(x,y,gx,gy,best);
                if(d<best){best=d;found=g;}
            }
        }
        if(batch!=null){
            if(batch.count!=0)batch.finish(x,y);
            best=batch.best;found=batch.chosen;batch.chosen=null;
        }
        if(n>0){
            int a;
            if(!submitted)ctx.direct++;
            boolean joined=submitted&&lane.sent==lane.done;
            if(submitted)ctx.gate.completed(joined);
            if(joined){completedInTime=true;a=lane.answer;ctx.used++;}
            else a=scan(lane.xy,0,n,x,y,bound);
            if(a>=0&&distance(x,y,lane.xy[2*a],lane.xy[2*a+1])<=best)found=ctx.groups[a];
            Arrays.fill(ctx.groups,0,n,null);
        }
        if(ctx!=null){
            ctx.peak=Math.max(ctx.peak,groups.size());
            Evidence.searches.increment();if(submitted){Evidence.submitted.increment();if(completedInTime)Evidence.joined.increment();}
            int k=++ctx.calls;
            if((k&(k-1))==0)Profile.note("AI searches="+k+" peakGroups="+ctx.peak+" dispatched="+ctx.attempts+" joined="+ctx.used+" minGroups="+ctx.gate.minUseful+" direct="+ctx.direct+" bypassed="+ctx.gate.avoided);
        }
        return found;
    }
}
