package pzlight;
import java.nio.file.*;
import java.util.concurrent.atomic.*;
import java.util.*;

public final class Profile {
    static final String[] names={"update","render","worldUpdate","terrain","cellRender","chunkMap","read","decode","ringRender","lighting","physics","cellUpdate","bufferMap","items","removals","staticUpdates","movingObjects","isoObjects","skeleton","worldInit","gridAttach","mainChunk","streamChunk","recalcNeighbours","chunkDirect","cellCache","chunkPos","chunkLock","savePart","bulletStep","vehiclePhysics","textureCreate","textureUpdate","aiPreupdate","gridObjects","erosionLoad","objectPhysicsRead","vehiclePhysicsRead","upload2D","uploadSub2D","vehicleSpawn","parkingZone","roadPolyline","vehicleModel","vehiclePlacementCheck","vehicleCreatePhysics","vehicleAddWorld","vehicleSetParts","vehicleCreateParts","vehicleInitParts","vehiclePartLua","vehicleUpdate","vehiclePostUpdate","vehicleUpdateParts","trafficJam","vehiclePartsLoop","vehicleChunkCheck","vehicleZoneAt","vehicleTypeDraw"};
    static final AtomicLongArray count=new AtomicLongArray(names.length),sum=new AtomicLongArray(names.length),peak=new AtomicLongArray(names.length);
    static final LongAdder paths=new LongAdder(),quads=new LongAdder(),bulk=new LongAdder(),hits=new LongAdder(),reads=new LongAdder(),prefetched=new LongAdder();
    static final java.util.concurrent.ArrayBlockingQueue<String> messages=new java.util.concurrent.ArrayBlockingQueue<>(32);
    static volatile boolean active;
    static void note(String line){if(active)messages.offer(line);else Light.note(line);}
    static volatile Thread main,worldThread;
    public static void world(boolean start){worldThread=start?Thread.currentThread():null;}
    static void capture(Path file,Thread thread)throws java.io.IOException{
        StackTraceElement[] trace=thread.getStackTrace();
        if(trace.length==0)return;
        StringBuilder line=new StringBuilder(java.time.LocalDateTime.now().toString());
        for(int i=0;i<Math.min(14,trace.length);i++)line.append(" ").append(trace[i]);
        Files.writeString(file,line.append("\n"),StandardOpenOption.APPEND);
    }
    static volatile long beat;
    static volatile boolean playing;
    static int site(String key){
        return switch(key){
            case "IngameState.update" -> 0;
            case "IngameState.render" -> 1;
            case "IsoWorld.update" -> 2;
            case "IsoWorld.renderTerrain" -> 3;
            case "IsoCell.render" -> 4;
            case "IsoChunkMap.update" -> 5;
            case "IsoChunk.SafeRead" -> 6;
            case "IsoChunk.LoadFromDiskOrBufferInternal" -> 7;
            case "SpriteRenderer$RingBuffer.render" -> 8;
            case "LightingJNI.update" -> 9;
            case "WorldSimulation.update" -> 10;
            case "IsoCell.update" -> 11;
            case "IsoCell.ProcessItems" -> 13;
            case "IsoCell.ProcessRemoveItems" -> 14;
            case "IsoCell.ProcessStaticUpdaters" -> 15;
            case "IsoCell.ProcessObjects" -> 16;
            case "IsoCell.ProcessIsoObject" -> 17;
            case "ImportedSkeleton.processAnimation" -> 18;
            case "IsoWorld.init" -> 19;
            case "IsoChunk.doLoadGridsquare" -> 20;
            case "IsoChunk.loadInMainThread" -> 21;
            case "IsoChunk.loadInWorldStreamerThread" -> 22;
            case "IsoChunk.recalcNeighboursNow" -> 23;
            case "IsoChunkMap.setChunkDirect" -> 24;
            case "IsoChunkMap.UpdateCellCache" -> 25;
            case "IsoChunkMap.ProcessChunkPos" -> 26;
            case "IsoMetaGrid.savePart" -> 28;
            case "WorldSimulation.updatePhysic" -> 29;
            case "WorldSimulation.updateVehiclePhysics" -> 30;
            case "TextureID.generateHwId" -> 31;
            case "TextureID.setData" -> 32;
            case "ZombieGroupManager.preupdate" -> 33;
            case "IsoChunk.AddVehicles" -> 40;
            case "IsoChunk.AddVehicles_OnZone" -> 41;
            case "IsoChunk.AddVehicles_OnZonePolyline" -> 42;
            case "IsoChunk.RandomizeModel" -> 43;
            case "IsoChunk.doSpawnedVehiclesInInvalidPosition" -> 44;
            case "BaseVehicle.createPhysics" -> 45;
            case "BaseVehicle.addToWorld" -> 46;
            case "VehicleParts.setScript" -> 47;
            case "VehicleParts.createParts" -> 48;
            case "VehicleParts.initParts" -> 49;
            case "VehicleParts.callLuaVoid" -> 50;
            case "BaseVehicle.update" -> 51;
            case "BaseVehicle.postupdate" -> 52;
            case "BaseVehicle.updateParts" -> 53;
            
            case "VehicleParts.update" -> 55;
            case "BaseVehicle.hasChunksAllAround" -> 56;
            case "IsoMetaGrid.getVehicleZoneAt" -> 57;
            case "VehicleType.getRandomVehicleType" -> 58;
            default -> key.startsWith("IsoChunk.AddVehicles_TrafficJam_")?54:-1;
        };
    }
    public static void finish(long start,int slot){
        long ns=System.nanoTime()-start;
        count.incrementAndGet(slot);sum.addAndGet(slot,ns);
        peak.accumulateAndGet(slot,ns,Math::max);
        if(ns>=2000000L)Pulse.finish(slot,ns);
    }
    static String header(){
        var s=new StringBuilder("time,pathHits,quads,bulkIndices,scriptHits,chunkReads,chunkHits,gcMs");
        for(String name:names)s.append(",").append(name).append("Calls,").append(name).append("TotalMs,").append(name).append("MaxMs");
        return s.append("\n").toString();
    }
    static long gc(){
        long t=0;
        for(var bean:java.lang.management.ManagementFactory.getGarbageCollectorMXBeans())t+=Math.max(0,bean.getCollectionTime());
        return t;
    }
    static String row(long elapsedGc){
        var s=new StringBuilder(java.time.LocalDateTime.now().toString());
        for(var a:new LongAdder[]{paths,quads,bulk,hits,reads,prefetched})s.append(',').append(a.sumThenReset());
        s.append(',').append(elapsedGc);
        for(int i=0;i<names.length;i++)s.append(',').append(count.getAndSet(i,0)).append(',').append(sum.getAndSet(i,0)/1e6).append(',').append(peak.getAndSet(i,0)/1e6);
        return s.append("\n").toString();
    }
    static void start(String mode){
        Thread.ofPlatform().daemon().name("PZ Light frame diagnostics").start(()->{
            try{
                Path csv=Light.data().resolveSibling("profile-"+mode+".csv"),stalls=Light.data().resolveSibling("stalls-"+mode+".log");
                Path load=Light.data().resolveSibling("loading-"+mode+".log");
                Files.writeString(load,"");long nextLoad=System.nanoTime();int loadSamples=0;
                Files.writeString(csv,header());Files.writeString(stalls,"");
                long last=System.nanoTime(),sample=last,seen=0,prev=gc();
                int samples=0;
                if(!mode.equals("baseline")&&!Light.off.contains("base"))LuaStats.start(Light.data(),mode);
                Evidence.start(mode);Pulse.start(csv);VehicleStats.start(csv.getParent());
                active=true;
                while(true){
                    Thread.sleep(50);
                    for(String m;(m=messages.poll())!=null;)Light.note(m);
                    long now=System.nanoTime(),b=beat;Thread t=main;
                    Evidence.poll(now);Pulse.drain();VehicleStats.drain();
                    Thread loader=worldThread;
                    if(loader!=null&&now-nextLoad>=0&&loadSamples<1200){
                        nextLoad=now+500000000L;capture(load,loader);loadSamples++;
                    }
                    if(playing&&t!=null&&b!=0&&b!=seen&&now-b>16666666L&&now-sample>250000000L&&samples<2000){
                        seen=b;sample=now;
                        var frames=t.getStackTrace();
                        if(b==beat&&frames.length>0){
                            StringBuilder line=new StringBuilder(java.time.LocalDateTime.now()+" gapMs="+(now-b)/1000000);
                            for(int i=0;i<Math.min(10,frames.length);i++)line.append(" ").append(frames[i]);
                            Files.writeString(stalls,line.append("\n"),StandardOpenOption.APPEND);samples++;
                        }
                    }
                    if(now-last>=5000000000L){
                        LuaStats.flush();long cur=gc();String r=row(cur-prev);Files.writeString(csv,r,StandardOpenOption.APPEND);VehicleStats.window(r);Pulse.record(r,now-last);Evidence.window(r,now);prev=cur;last=now;
                    }
                }
            }catch(Exception|LinkageError e){active=false;Light.note("profile stopped "+e);}
        });
    }
}
