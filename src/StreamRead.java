package pzlight;
import java.io.*;
import java.nio.*;
import java.nio.file.*;
import java.nio.file.attribute.BasicFileAttributes;
import java.nio.channels.FileChannel;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import java.util.zip.CRC32;
import static java.nio.file.LinkOption.NOFOLLOW_LINKS;

public final class StreamRead {
    static final boolean enabled=Light.streamJobs();
    static final int MAX=1024*1024,WORKERS=Runtime.getRuntime().availableProcessors()>=6?2:1;
    static final int LIMIT=WORKERS==1?6:12;
    static final long TTL=2_000_000_000L;
    static final AtomicLong warmed=new AtomicLong(),hits=new AtomicLong();
    static final ConcurrentHashMap<Path,Request> cache=new ConcurrentHashMap<>();
    static final ThreadPoolExecutor pool=new ThreadPoolExecutor(WORKERS,WORKERS,3,TimeUnit.SECONDS,
        new ArrayBlockingQueue<>(12),r->Thread.ofPlatform().daemon().priority(Thread.MIN_PRIORITY)
        .name("PZ Light chunk read-ahead").unstarted(r),new ThreadPoolExecutor.AbortPolicy());
    static {pool.allowCoreThreadTimeOut(true);}
    static final class Request {
        final long start=System.nanoTime();
        volatile Snapshot snapshot;
    }
    record Snapshot(BasicFileAttributes stamp,byte[] bytes){}
    // Only coordinates are queued until a save root has been observed.
    static final java.util.LinkedHashMap<Long,Long> waiting=new java.util.LinkedHashMap<>();
    static final AtomicLong queued=new AtomicLong(),submitted=new AtomicLong();
    static long coordinate(int x,int y){return ((long)x<<32)|(y&0xffffffffL);}
    static volatile Path root;
    static volatile long observed;
    public static synchronized void reset(){
        if(!enabled)return;
        observed=0;root=null;waiting.clear();cache.clear();pool.getQueue().clear();
    }
    public static void observe(File file,int x,int y){
        if(!enabled||file==null)return;
        try{
            Path p=file.toPath().toAbsolutePath().normalize(),dir=p.getParent(),map=dir.getParent();
            if(!p.getFileName().toString().equals(y+".bin")||!dir.getFileName().toString().equals(""+x)
                ||!map.getFileName().toString().equals("map")||map.toString().startsWith("\\\\"))return;
            synchronized(StreamRead.class){
                if(root!=null&&!map.equals(root))reset();
                if(root==null)root=map;
                observed=System.nanoTime();
                waiting.remove(coordinate(x,y));
                pump();
            }
        }catch(RuntimeException ignored){}
    }
    static Path key(Path dir,int x,int y){return dir.resolve(Integer.toString(x)).resolve(y+".bin");}
    public static synchronized void invalidate(int x,int y){
        waiting.remove(coordinate(x,y));
        Path dir=root;
        if(enabled&&dir!=null)cache.remove(key(dir,x,y));
    }
    public static synchronized void schedule(int x,int y){
        if(!enabled)return;
        waiting.put(coordinate(x,y),System.nanoTime());
        queued.incrementAndGet();
        if(waiting.size()>128)waiting.pollFirstEntry();
        pump();
    }
    static synchronized void pump(){
        if(waiting.isEmpty())return;
        Path dir=root;long now=System.nanoTime();
        if(dir==null||now-observed>TTL)return;
        if(cache.size()>=LIMIT)cache.forEach((k,v)->{if(now-v.start>TTL)cache.remove(k,v);});
        while(!waiting.isEmpty()&&cache.size()<LIMIT){
            var e=waiting.pollFirstEntry();
            if(now-e.getValue()>TTL)continue;
            long id=e.getKey();
            Path p=key(dir,(int)(id>>32),(int)id);
            Request q=new Request();
            if(cache.putIfAbsent(p,q)!=null)continue;
            try{
                pool.execute(()->{try{fetch(dir,p,q);}finally{if(q.snapshot==null)pump();}});
                submitted.incrementAndGet();
            }catch(RuntimeException ex){cache.remove(p,q);return;}
        }
    }
    static BasicFileAttributes stat(Path p)throws IOException{return Files.readAttributes(p,BasicFileAttributes.class,NOFOLLOW_LINKS);}
    static boolean same(BasicFileAttributes a,BasicFileAttributes b){
        return b.isRegularFile()&&java.util.Objects.equals(a.fileKey(),b.fileKey())&&(a.fileKey()!=null||a.creationTime().toMillis()>0)&&a.size()==b.size()
            &&a.lastModifiedTime().equals(b.lastModifiedTime())&&a.creationTime().equals(b.creationTime());
    }
    static final ThreadLocal<byte[]> verified=new ThreadLocal<>();
    static final AtomicLong reused=new AtomicLong();
    // Only called for the single-use local CRC in the verified loader.
    public static long checksum(CRC32 crc,byte[] out,int offset,int length){
        byte[] b=verified.get();
        if(b!=null){
            verified.remove();
            if(offset==17&&length==b.length-17&&out.length>=b.length&&
               java.util.Arrays.equals(b,0,b.length,out,0,b.length)){
                reused.incrementAndGet();
                return ByteBuffer.wrap(b).getLong(9);
            }
        }
        crc.update(out,offset,length);return crc.getValue();
    }
    static boolean valid(byte[] data){
        if(data.length<17)return false;
        var b=ByteBuffer.wrap(data);
        if(b.getInt(1)!=253||b.getInt(5)!=data.length)return false;
        var crc=new CRC32();crc.update(data,17,data.length-17);return b.getLong(9)==crc.getValue();
    }
    static void fetch(Path dir,Path p,Request q){
        try{
            if(root!=dir||cache.get(p)!=q||System.nanoTime()-q.start>TTL||
               !Files.isDirectory(dir,NOFOLLOW_LINKS)||!Files.isDirectory(p.getParent(),NOFOLLOW_LINKS))return;
            var a=stat(p);
            if(!a.isRegularFile()||a.size()<17||a.size()>MAX)return;
            byte[] bytes=new byte[(int)a.size()];
            try(var f=FileChannel.open(p,StandardOpenOption.READ,NOFOLLOW_LINKS)){
                var data=ByteBuffer.wrap(bytes);
                while(data.hasRemaining())if(root!=dir||cache.get(p)!=q||f.read(data)<=0)return;
            }
            if(warmed.incrementAndGet()==1)Profile.note("chunk read-ahead active");
            if(!valid(bytes)||!same(a,stat(p))||root!=dir)return;
            q.snapshot=new Snapshot(a,bytes);
        }catch(IOException|RuntimeException ignored){}
        finally{if(q.snapshot==null)cache.remove(p,q);}
    }
    // Called under the game's own SafeRead lock; a miss never waits for a task.
    public static int read(FileInputStream in,byte[] out,File file)throws IOException{
        if(enabled&&file!=null){
            Profile.reads.increment();
            try{
                Path p=file.toPath().toAbsolutePath().normalize();
                Request q=cache.remove(p);
                if(q!=null)pump();
                Snapshot s=q==null?null:q.snapshot;
                if(s!=null&&System.nanoTime()-q.start<TTL&&s.bytes.length<=out.length&&same(s.stamp,stat(p))){
                    var channel=in.getChannel();
                    if(channel.position()==0&&channel.size()==s.bytes.length){
                        ByteBuffer h=ByteBuffer.allocate(17);
                        if(channel.read(h,0)==17&&java.util.Arrays.equals(h.array(),0,17,s.bytes,0,17)&&same(s.stamp,stat(p))){
                            channel.position(s.bytes.length);
                            System.arraycopy(s.bytes,0,out,0,s.bytes.length);
                            verified.set(s.bytes);
                            Profile.prefetched.increment();
                            if(hits.incrementAndGet()==1)Profile.note("chunk verified snapshot consumed");
                            return s.bytes.length;
                        }
                    }
                }
            }catch(IOException|RuntimeException ignored){}
        }
        return in.read(out);
    }
}
