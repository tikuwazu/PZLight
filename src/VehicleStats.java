package pzlight;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.atomic.LongAdder;
import static java.nio.file.StandardOpenOption.APPEND;

public final class VehicleStats {
    static final ArrayBlockingQueue<Entry> pending=new ArrayBlockingQueue<>(1024);
    static final LongAdder lost=new LongAdder(),startEvents=new LongAdder(),endEvents=new LongAdder();
    record Entry(java.time.Instant when,long window,int x,int y,int before,int after,long ns,long thread){}
    static volatile Path dir;
    static void start(Path root){
        try{
            Files.writeString(root.resolve("vehicle-chunks.csv"),"endTime,window,chunkX,chunkY,before,after,netAdded,spawnMs,threadId\n");
            StringBuilder header=new StringBuilder("time,window,updates,zonesSubmitted,zoneIndexPasses,zonesSkipped,zoneRechecks,queueRejected,modelSelections,checkedLookups,quadPairs,edgeBatchesSkipped,scriptPartQueries,partReservations,spawnStartCallbacks,spawnEndCallbacks,registrationChecksMerged,parkingOffsets,droppedChunks");
            for(int i=40;i<Profile.names.length;i++)header.append(",").append(Profile.names[i]).append("Calls,").append(Profile.names[i]).append("TotalMs,").append(Profile.names[i]).append("MaxMs");
            Files.writeString(root.resolve("vehicles.csv"),header.append('\n'));dir=root;
        }catch(Exception ex){Light.note("vehicle logs unavailable "+ex);}
    }
    public static int size(ArrayList<?> cars){return cars!=null&&cars.getClass()==ArrayList.class?cars.size():-1;}
    public static void chunk(long start,int x,int y,int before,ArrayList<?> cars){
        if(dir==null)return;
        long ns=System.nanoTime()-start;
        if(!pending.offer(new Entry(java.time.Instant.now(),Pulse.window,x,y,before,size(cars),ns,Thread.currentThread().threadId())))lost.increment();
    }
    public static void lua(long start,String name){
        long ns=System.nanoTime()-start;
        if(ns>=2000000L)Pulse.emit("partLua","VehicleParts",Pulse.clean(name),"","",-1,ns,0,"");
    }
    static void drain(){
        if(dir==null||pending.isEmpty())return;
        try{
            StringBuilder out=new StringBuilder();
            for(int i=0;i<1024;i++){
                Entry e=pending.poll();if(e==null)break;
                out.append(java.time.LocalDateTime.ofInstant(e.when,java.time.ZoneId.systemDefault())).append(',').append(e.window).append(',').append(e.x).append(',').append(e.y)
                 .append(',').append(e.before).append(',').append(e.after).append(',');
                if(e.before>=0&&e.after>=0)out.append(e.after-e.before);
                out.append(',').append(e.ns/1e6).append(',').append(e.thread).append('\n');
            }
            Files.writeString(dir.resolve("vehicle-chunks.csv"),out,APPEND);
        }catch(Exception ex){dir=null;Light.note("vehicle chunk log stopped "+ex);}
    }
    static void window(String row){
        if(dir==null)return;
        try{
            String[] r=row.strip().split(",");
            var b=new StringBuilder(r[0]).append(',').append(Pulse.window).append(',').append(r[8]);
            for(var count:new LongAdder[]{Road.submitted,Road.planned,Road.skipped,Road.stale,Road.rejected,Road.choices,Road.checks,
                Road.pairs,Road.culled,Road.partSearches,Road.reserved,startEvents,endEvents,Road.registered,Road.offsets,lost})b.append(',').append(count.sumThenReset());
            for(int i=8+40*3;i<r.length;i++)b.append(',').append(r[i]);
            Files.writeString(dir.resolve("vehicles.csv"),b.append('\n'),APPEND);
        }catch(Exception ex){dir=null;Light.note("vehicle window log stopped "+ex);}
    }
}