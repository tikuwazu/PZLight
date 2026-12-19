package pzlight;
import java.nio.*;
import java.nio.file.*;
import java.security.MessageDigest;
import java.util.*;
import java.util.concurrent.atomic.*;

// Store offsets and permutations, never executable Lua or serialized game objects.
final class LoadIndex {
    static final int MAGIC=0x505a1701,MAX=4*1024*1024,COUNT=8192;
    static final LinkedHashMap<String,int[]> entries=new LinkedHashMap<>(256,.75f,true);
    static final AtomicLong scripts=new AtomicLong(),bones=new AtomicLong();
    static final AtomicBoolean writing=new AtomicBoolean();
    static volatile Path file;
    static int bytes;
    static boolean dirty;
    static final ThreadLocal<MessageDigest> digest=ThreadLocal.withInitial(()->{
        try{return MessageDigest.getInstance("SHA-256");}catch(Exception ex){throw new AssertionError(ex);}
    });
    static byte[] hash(byte[] a){return digest.get().digest(a);}
    static String key(byte tag,byte[] data){
        MessageDigest d=digest.get();d.update(tag);
        return HexFormat.of().formatHex(d.digest(data));
    }
    static String scriptKey(String s){
        byte[] data=new byte[s.length()*2];
        ByteBuffer.wrap(data).asCharBuffer().put(s);
        return key((byte)1,data);
    }
    static synchronized int[] get(String key){return entries.get(key);}
    static synchronized void put(String key,int[] data){
        if(data.length>16384)return;
        var old=entries.put(key,data);
        bytes+=36+4*data.length-(old==null?0:36+4*old.length);
        while(entries.size()>COUNT||bytes>MAX)bytes-=36+4*entries.pollFirstEntry().getValue().length;
        dirty=true;
    }
    static synchronized void open(Path path){
        file=path;entries.clear();bytes=0;dirty=false;
        try{
            if(!Files.isRegularFile(path,LinkOption.NOFOLLOW_LINKS)||Files.size(path)>MAX+40)return;
            byte[] raw;
            try(var in=Files.newInputStream(path,LinkOption.NOFOLLOW_LINKS)){raw=in.readNBytes(MAX+41);}
            if(raw.length<40||raw.length>MAX+40)return;
            var b=ByteBuffer.wrap(raw,0,raw.length-32);
            if(!MessageDigest.isEqual(hash(Arrays.copyOf(raw,b.limit())),Arrays.copyOfRange(raw,b.limit(),raw.length))||b.getInt()!=MAGIC)return;
            int count=b.getInt();
            if(count<0||count>COUNT)return;
            for(int i=0;i<count;i++){
                byte[] k=new byte[32];b.get(k);
                int n=b.getInt();
                if(n<0||n>16384||n>b.remaining()/4)throw new IllegalArgumentException();
                int[] a=new int[n];for(int j=0;j<n;j++)a[j]=b.getInt();
                put(HexFormat.of().formatHex(k),a);
            }
            if(b.hasRemaining())throw new IllegalArgumentException();
            dirty=false;
        }catch(Exception ex){entries.clear();bytes=0;dirty=false;}
    }
    static synchronized ByteBuffer snapshot(){
        if(!dirty)return null;
        var b=ByteBuffer.allocate(8+bytes+32).putInt(MAGIC).putInt(entries.size());
        entries.forEach((k,v)->{b.put(HexFormat.of().parseHex(k)).putInt(v.length);for(int i:v)b.putInt(i);});
        dirty=false;return b;
    }
    static void save(){
        var target=file;if(target==null||!writing.compareAndSet(false,true))return;
        Path tmp=null;
        try{
            ByteBuffer b=snapshot();if(b==null)return;
            b.put(hash(Arrays.copyOf(b.array(),b.position())));
            tmp=Files.createTempFile(target.getParent(),"pz-index-", ".tmp");
            Files.write(tmp,b.array());
            Files.move(tmp,target,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);
        }catch(Exception ex){
            synchronized(LoadIndex.class){dirty=true;}
            Light.note("load index write skipped "+ex.getClass().getSimpleName());
        }finally{
            if(tmp!=null)try{Files.deleteIfExists(tmp);}catch(Exception ignored){}
            writing.set(false);
        }
    }
    static void stage(){
        if(file==null)return;
        Profile.note("load index scriptHits="+scripts.get()+" boneHits="+bones.get());
        try{Thread.ofPlatform().daemon().name("PZ Light load index").priority(Thread.MIN_PRIORITY).start(LoadIndex::save);}
        catch(RuntimeException ignored){}
    }
    static ArrayList<String> restore(String s,int[] ends){
        ArrayList<String> result=new ArrayList<>(ends.length+1);int start=0;
        for(int end:ends){
            if(end<=start+1||end>s.length()||s.charAt(end-1)!='}')return null;
            result.add(s.substring(start,end).trim());start=end;
        }
        String tail=s.substring(start).trim();if(!tail.isEmpty())result.add(tail);
        return result;
    }
}
