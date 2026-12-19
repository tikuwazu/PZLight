package pzlight;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import se.krka.kahlua.vm.*;
import static java.nio.file.StandardOpenOption.*;

/** Disk access stays on the diagnostics thread. Gaps are explicitly counted. */
public final class Pulse {
    static final LongAdder rows=new LongAdder(),vehicles=new LongAdder(),mismatches=new LongAdder(),dropped=new LongAdder();
    static final ThreadLocal<long[]> local=ThreadLocal.withInitial(()->new long[1]);
    public static long before(){return local.get()[0];}
    public static void vehicle(){local.get()[0]++;vehicles.increment();}
    record Spike(java.time.Instant end,long nanos,long window,String kind,String thread,long id,boolean meter,
        String label,String event,String file,String function,int line,long ns,long visits,String extra){
        String csv(){
            return java.time.LocalDateTime.ofInstant(end,java.time.ZoneId.systemDefault())+","+nanos+","+window+","+kind+","+LuaStats.quote(thread)+","+id+","+
                meter+","+LuaStats.quote(label)+","+LuaStats.quote(event)+","+LuaStats.quote(file)+","+LuaStats.quote(function)+","+line+","+
                ns/1e6+","+visits+","+LuaStats.quote(extra)+"\n";
        }
    }
    static final ArrayBlockingQueue<Spike> q=new ArrayBlockingQueue<>(1024);
    static volatile Path dir;
    static volatile long window;
    static void emit(String kind,String label,String event,String file,String function,int line,long ns,long visits,String extra){
        if(dir==null)return;
        if(q.remainingCapacity()==0){dropped.increment();return;}
        Thread t=Thread.currentThread();
        if(!q.offer(new Spike(java.time.Instant.now(),System.nanoTime(),window,kind,t.getName(),t.threadId(),
            t==Profile.main,label,event,file,function,line,ns,visits,extra)))dropped.increment();
    }
    static String file(String s){return s.substring(1+Math.max(s.lastIndexOf('/'),s.lastIndexOf('\\')));}
    static String clean(String s){return s==null?"":s;}
    public static void sample(long start,LuaClosure fn,String event,long initial){
        long ns=System.nanoTime()-start;
        if(!Profile.active)return;
        try{
            Prototype p=fn==null?null:fn.prototype;
            var src=p==null?null:p.origin;
            String mod=src==null?null:src.modId();
            long visits=before()-initial;
            int line=p==null||p.lines==null||p.lines.length==0?-1:p.lines[0];
            String file=src==null?"":clean(src.filename());
            String function=p==null?"":clean(p.name);
            LuaStats.record(mod,event,ns,visits,file,function,line);
            if("OnSpawnVehicleStart".equals(event))VehicleStats.startEvents.increment();
            if("OnSpawnVehicleEnd".equals(event))VehicleStats.endEvents.increment();
            if(ns>=2000000L){
                emit("lua",clean(mod),clean(event),file(file),function,line,ns,visits,"");
            }
        }catch(RuntimeException|LinkageError e){dropped.increment();}
    }
    public static void expected(Object expected,String id){
        if(Thread.currentThread()==expected)return;
        mismatches.increment();
        if(dir!=null)emit("vpThread",clean(id),"onMain","","",-1,0,0,
            expected instanceof Thread t?t.getName()+" #"+t.threadId():"unset");
    }
    static void finish(int slot,long ns){
        if(dir!=null&&(ns>=16666667L||slot>=28&&ns>=2000000L||slot==20&&ns>=8000000L))
            emit("stage",Profile.names[slot],"","","",-1,ns,0,"");
    }
    static void start(Path log){
        try{
            Path root=log.getParent();
            Files.writeString(root.resolve("spikes.csv"),"endTime,monotonicNs,window,kind,thread,threadId,meterThread,target,event,file,function,firstLine,durationMs,getVehiclesInclusive,expectedThread\n");
            Files.writeString(root.resolve("detail.csv"),"time,window,elapsedMs,updates,updateAvgMs,worldAvgMs,renderAvgMs,luaInclusivePerUpdateMs,luaUsPerCall,getVehiclesCalls,itemsIndexed,lightSent,lightUsed,lightRejected,physicsRowsSeen,texturePathHits,vpThreadMismatch,spikesDropped,aiMembersSentTotal,aiMembersUsedTotal,rustPhysicsTotal,nvxFreeMiB,nvxEvictionCount,nvxEvictedKiB,textureCapLimited,partLookups,partBuilds,luaIteratorVehicles,scriptSuffixHits,roomPrefixReuse,vehicleInverseHits,vehicleInverseBuilds\n");
            window=1;dir=root;
        }catch(Exception e){Light.note("detail unavailable "+e);}
    }
    static void drain(){
        if(dir==null||q.isEmpty())return;
        var out=new StringBuilder();
        for(int i=0;i<1024;i++){
            Spike s=q.poll();if(s==null)break;out.append(s.csv());
        }
        try{Files.writeString(dir.resolve("spikes.csv"),out,APPEND);}
        catch(Exception e){dir=null;Light.note("detail stopped "+e);}
    }
    static String avg(String[] r,int i){
        long count=Long.parseLong(r[8+i*3]);
        return count==0?"":Evidence.fmt(Double.parseDouble(r[9+i*3])/count);
    }
    static void record(String row,long elapsed){
        Batch.expire();
        if(dir==null)return;
        try{
            String[] r=row.strip().split(",");
            long n=Long.parseLong(r[8]);
            String s=r[0]+","+(window++)+","+elapsed/1e6+","+n+","+avg(r,0)+","+avg(r,2)+","+avg(r,1)+","+
                (n==0?"":Evidence.fmt(LuaStats.total/1e6/n))+","+(LuaStats.calls==0?"":Evidence.fmt(LuaStats.total/1e3/LuaStats.calls));
            for(var a:new LongAdder[]{vehicles,Batch.items,Batch.sent,Batch.used,Batch.stale,rows,Batch.pathHits,mismatches,dropped})s+=","+a.sumThenReset();
            Files.writeString(dir.resolve("detail.csv"),s+","+Hot.workers.sum()+","+Hot.consumed.sum()+","+Hot.physics.sum()+","+GlStream.stats()+","+GlStream.limited.sumThenReset()+","+Batch.partLookups.sumThenReset()+","+Batch.partBuilds.sumThenReset()+Live.counters()+"\n",APPEND);
        }catch(Exception e){dir=null;Light.note("detail stopped "+e);}
    }
}