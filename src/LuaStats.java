package pzlight;
import java.util.*;
import java.nio.file.*;
import java.util.concurrent.ConcurrentHashMap;
import java.io.IOException;

final class LuaStats {
    static final int LIMIT=4096;
    record Key(String mod,String event,String file,String function,int line){}
    static final class Counter {
        long count,sum,max,vehicles,slow;
        synchronized void add(long ns,long v){count++;vehicles+=v;if(ns>=2000000L)slow++;sum+=ns;max=Math.max(max,ns);}
        synchronized Row take(Key k){
            if(count==0)return null;
            Row row=new Row(k,count,sum,max,vehicles,slow);count=sum=max=vehicles=slow=0;return row;
        }
    }
    record Row(Key key,long count,long sum,long max,long vehicles,long slow){}
    static final ConcurrentHashMap<Key,Counter> counts=new ConcurrentHashMap<>();
    static final Key overflow=new Key("[other]","[other]","","",-1);
    static final Counter other=new Counter();
    static String field(String s){
        if(s==null||s.isBlank())return "[unknown]";
        return s.length()>160?s.substring(0,160):s;
    }
    static synchronized Counter create(Key key){
        Counter c=counts.get(key);
        if(c!=null)return c;
        if(counts.size()>=LIMIT)return other;
        c=new Counter();counts.put(key,c);return c;
    }
    // Cache counters only; never keep a closure, thread or game object.
    static final class Recent {
        final Key[] keys=new Key[2048];
        final Counter[] values=new Counter[2048];
    }
    static final ThreadLocal<Recent> recent=ThreadLocal.withInitial(Recent::new);
    static void record(String mod,String event,long ns){record(mod,event,ns,0,"","",-1);}
    static void record(String mod,String event,long ns,long visits,String file,String function,int line){
        if(mod==null)mod="[unknown]";
        if(event==null)event="[unknown]";
        int hash=31*(31*mod.hashCode()+event.hashCode())+line+file.hashCode();
        int i=(hash^(hash>>>16))&511;
        Recent cache=recent.get();
        int base=i*4;
        i=base;
        for(int p=base;p<base+4;p++){
            Key old=cache.keys[p];
            if(old==null){i=p;break;}
            if(old.line==line&&old.mod.equals(mod)&&old.event.equals(event)&&old.file.equals(file)&&old.function.equals(function)){cache.values[p].add(ns,visits);return;}
        }
        Key k=new Key(field(mod),field(event),file,function,line);
        Counter c=counts.get(k);
        if(c==null)c=create(k);
        cache.keys[i]=k;cache.values[i]=c;
        c.add(ns,visits);
    }
    static String quote(String name){
        String s=name.replace('\r',' ').replace('\n',' ').replace('\t',' ').strip();
        if(!s.isEmpty()&&"=+-@".indexOf(s.charAt(0))>=0)s="'"+s;
        return "\""+s.replace("\"","\"\"")+"\"";
    }
    static Path path;
    static void start(Path log,String mode){
        try{
            Path file=log.resolveSibling("mods-"+mode+".csv");
            Files.writeString(file,"time,modId,event,calls,totalMs,maxMs,window,meanUs,getVehiclesInclusive,over2ms,file,function,firstLine\n");path=file;
        }catch(IOException e){Light.note("mod statistics unavailable "+e);}
    }
    static long calls,total;
    static String top="";
    static void flush(){
        calls=total=0;top="";
        if(path==null)return;
        List<Row> rows=new ArrayList<>();
        counts.forEach((k,v)->{Row r=v.take(k);if(r!=null)rows.add(r);});
        Row extra=other.take(overflow);if(extra!=null)rows.add(extra);
        rows.sort(Comparator.comparingLong(Row::sum).reversed());
        for(Row r:rows){calls+=r.count;total+=r.sum;}
        if(!rows.isEmpty()){Row r=rows.getFirst();top=r.key.mod+" / "+r.key.event+" / "+Pulse.file(r.key.file)+":"+r.key.line+" "+(r.sum/1000000)+" ms";}
        var now=java.time.LocalDateTime.now();
        var out=new StringBuilder();
        for(var r:rows)out.append(now).append(',').append(quote(r.key.mod)).append(',').append(quote(r.key.event))
            .append(',').append(r.count).append(',').append(r.sum/1e6).append(',').append(r.max/1e6).append(',').append(Pulse.window).append(',').append(r.sum/1e3/r.count).append(',').append(r.vehicles).append(',').append(r.slow).append(',').append(quote(Pulse.file(r.key.file))).append(',').append(quote(r.key.function)).append(',').append(r.key.line).append('\n');
        try{if(!rows.isEmpty())Files.writeString(path,out,StandardOpenOption.APPEND);}
        catch(IOException e){path=null;Light.note("mod statistics stopped "+e);}
    }
}
