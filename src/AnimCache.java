package pzlight;
import java.io.*;
import java.nio.file.*;
import java.nio.file.attribute.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import javax.xml.parsers.DocumentBuilder;
import org.w3c.dom.Element;

public final class AnimCache {
    static final int MAX=262144;
    static final AtomicLong hits=new AtomicLong(),miss=new AtomicLong();
    static final class Job {
        volatile byte[] data;
        BasicFileAttributes attr;
        long stamp;
    }
    static final ConcurrentHashMap<Path,Job> jobs=new ConcurrentHashMap<>();
    static final ThreadPoolExecutor pool=new ThreadPoolExecutor(2,2,2,TimeUnit.SECONDS,
        new ArrayBlockingQueue<>(64), Thread.ofPlatform().daemon().priority(Thread.MIN_PRIORITY).name("PZ XML ",0).factory());
    static {pool.allowCoreThreadTimeOut(true);}
    static volatile Path index;
    static volatile Set<Integer> warm=Set.of();
    static final Set<Integer> learned=ConcurrentHashMap.newKeySet();
    static void start(Path file){
        try(var in=new DataInputStream(Files.newInputStream(file))){
            if(in.readInt()==0x414e3230){
                var keys=new HashSet<Integer>();
                for(int n=in.readUnsignedShort();n>0;n--)keys.add(in.readInt());
                warm=keys;
            }
        }catch(Exception ignored){}
        index=file;
    }
    static void stage(){
        jobs.clear();pool.getQueue().clear();
        Path file=index;
        if(file==null||learned.isEmpty())return;
        Light.note("anim xml hit="+hits.get()+" fallback="+miss.get());
        Thread.ofPlatform().daemon().priority(Thread.MIN_PRIORITY).start(()->{
            Path tmp=null;
            try{
                tmp=Files.createTempFile(file.getParent(),"anim-",".tmp");
                Integer[] keys=learned.toArray(Integer[]::new);
                int n=Math.min(65535,keys.length);
                try(var out=new DataOutputStream(new BufferedOutputStream(Files.newOutputStream(tmp)))){
                    out.writeInt(0x414e3230);out.writeShort(n);
                    for(int i=0;i<n;i++)out.writeInt(keys[i]);
                }
                Files.move(tmp,file,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);
            }catch(Exception ignored){}finally{if(tmp!=null)try{Files.deleteIfExists(tmp);}catch(Exception ignored){}}
        });
    }
    static Path path(String s){
        if(s==null||s.startsWith("\\\\")||s.startsWith("//")||!s.regionMatches(true,s.length()-4,".xml",0,4))return null;
        Path p=Path.of(s).toAbsolutePath();
        if(!p.normalize().equals(p))return null;
        for(Path part:p)if(part.toString().equalsIgnoreCase("AnimSets"))return p;
        return null;
    }
    public static void prefetch(String[] names){
        if(index==null||names==null||names.length<2)return;
        long now=System.nanoTime();
        if(jobs.size()>48)jobs.entrySet().removeIf(e->now-e.getValue().stamp>2_000_000_000L);
        for(int pass=0;pass<2;pass++)for(int i=1;i<names.length;i++){
            if(jobs.size()>=64)return;
            try{
                Path p=path(names[i]);
                if(p==null||warm.contains(p.hashCode())!=(pass==0))continue;
                Job j=new Job();j.stamp=now;
                if(jobs.putIfAbsent(p,j)!=null)continue;
                try{pool.execute(()->fetch(p,j));}catch(RuntimeException ex){jobs.remove(p,j);}
            }catch(RuntimeException ignored){}
        }
    }
    static void fetch(Path p,Job j){
        try{
            if(jobs.get(p)!=j)return;
            var a=StreamRead.stat(p);
            if(!a.isRegularFile()||a.size()<1||a.size()>MAX)return;
            try(var input=Files.newInputStream(p,LinkOption.NOFOLLOW_LINKS)){
                byte[] b=input.readNBytes((int)a.size()+1);
                if(b.length!=a.size()||!StreamRead.same(a,StreamRead.stat(p)))return;
                j.attr=a;j.data=b;
            }
        }catch(Exception ignored){}finally{if(j.data==null)jobs.remove(p,j);}
    }
    public static Element open(String name,ThreadLocal<?> builders) throws IOException,org.xml.sax.SAXException {
        if(index==null||jobs.isEmpty())return null;
        byte[] b;
        try{
            Path p=path(name);if(p==null)return null;
            Job j=jobs.remove(p);if(j==null)return null;
            if(learned.size()<65535)learned.add(p.hashCode());
            b=j.data;
            if(b==null||System.nanoTime()-j.stamp>2_000_000_000L||!StreamRead.same(j.attr,StreamRead.stat(p))){
                miss.incrementAndGet();return null;
            }
        }catch(Exception ex){return null;}
        hits.incrementAndGet();
        try(var in=new BufferedInputStream(new ByteArrayInputStream(b))){
            Element e=((DocumentBuilder)builders.get()).parse(in).getDocumentElement();
            e.normalize();return e;
        }
    }
}
