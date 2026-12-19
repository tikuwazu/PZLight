package pzlight;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import zombie.inventory.InventoryItem;

/** Short-lived membership indexes. No Lua results or game decisions are cached. */
public final class Batch {
    static final LongAdder items=new LongAdder(),sent=new LongAdder(),used=new LongAdder(),stale=new LongAdder();
    static final LongAdder partLookups=new LongAdder(),partBuilds=new LongAdder();
    // Only installed on VehicleParts.parts. Its verified mutation sites
    // append and clear; modCount also covers removals and re-ordering.
    static final class Parts extends ArrayList<Object> {
        private IdentityHashMap<Object,Integer> slots;
        private int version,queries;
        public int indexOf(Object part){
            int n=size();
            if(n<24||n>4096||part==null||!Work.plain(part))return super.indexOf(part);
            if(slots==null||version!=modCount){
                if(++queries<6)return super.indexOf(part);
                var map=new IdentityHashMap<Object,Integer>(n);
                for(int i=0;i<n;i++)map.putIfAbsent(get(i),i);
                slots=map;version=modCount;queries=0;partBuilds.increment();
            }
            partLookups.increment();
            Integer found=slots.get(part);
            return found==null?-1:found;
        }
        public boolean contains(Object part){return indexOf(part)>=0;}
        public void clear(){slots=null;queries=0;super.clear();}
        public Object set(int i,Object value){slots=null;return super.set(i,value);}
    }
    public static List<?> parts(List<?> list){
        return list.getClass()==ArrayList.class&&list.isEmpty()?new Parts():list;
    }
    static final ClassValue<Boolean> plainHash=new ClassValue<>(){
        protected Boolean computeValue(Class<?> c){
            try{return c.getMethod("hashCode").getDeclaringClass()==Object.class;}
            catch(Exception e){return false;}
        }
    };
    public static boolean insert(ArrayList<Object> live,Set<?> remove,ArrayList<?> src){
        if(src==null||live==null||remove==null||src==live||src.getClass()!=ArrayList.class||
           live.getClass()!=ArrayList.class||remove.getClass()!=HashSet.class||
           src.size()<24||live.size()<96||live.size()>65536||src.size()>65536)return false;
        for(int i=0;i<src.size();i++){
            Object v=src.get(i);
            if(v!=null&&(!(v instanceof InventoryItem)||!Work.plain(v)||!plainHash.get(v.getClass())))return false;
        }
        merge(live,remove,src);return true;
    }
    static void merge(ArrayList<Object> live,Set<?> remove,ArrayList<?> src){
        var index=new IdentityHashMap<Object,Boolean>(live.size()+src.size());
        for(int i=0;i<live.size();i++)index.put(live.get(i),true);
        for(int i=0;i<src.size();i++){
            Object v=src.get(i);if(v==null)continue;
            remove.remove(v);
            if(index.put(v,true)==null)live.add(v);
        }
        items.add(src.size());
    }
    // Prepare a private lookup for the next chunk. Only an array of opaque
    // identities crosses threads. A changed order or member invalidates it.
    static final class Prepared implements Runnable {
        final Object[] snapshot;
        volatile IdentityHashMap<Object,Boolean> ready;
        Prepared(Object[] data){snapshot=data;}
        public void run(){
            var m=new IdentityHashMap<Object,Boolean>(snapshot.length+32);
            for(Object v:snapshot)m.put(v,true);
            ready=m;
        }
        // Exclusive ownership after getAndSet. Validate all prior references, including order.
        boolean extend(ArrayList<?> live,IdentityHashMap<Object,Boolean> index){
            int n=live.size();
            if(n==snapshot.length)return matches(live);
            if(n<snapshot.length||n>32768)return false;
            for(int i=0;i<snapshot.length;i++)if(snapshot[i]!=live.get(i))return false;
            for(int i=snapshot.length;i<n;i++)index.put(live.get(i),true);
            Live.extended.increment();return true;
        }
        boolean matches(ArrayList<?> live){
            if(snapshot.length!=live.size())return false;
            for(int i=0;i<snapshot.length;i++)if(snapshot[i]!=live.get(i))return false;
            return true;
        }
    }
    static final AtomicReference<Prepared> next=new AtomicReference<>();
    static final class Loader{
        static final ThreadPoolExecutor pool=new ThreadPoolExecutor(0,1,2,TimeUnit.SECONDS,
            new ArrayBlockingQueue<>(1),Thread.ofPlatform().daemon().name("PZ room lookup").factory());
    }
    public static void prepare(ArrayList<?> target){
        if(!Profile.active||!Light.streamJobs()||target==null||target.getClass()!=ArrayList.class||target.size()<128||target.size()>32768||next.get()!=null)return;
        Prepared job=new Prepared(target.toArray());
        if(!next.compareAndSet(null,job))return;
        try{Loader.pool.execute(job);sent.increment();}
        catch(RuntimeException ex){next.compareAndSet(job,null);}
    }
    static void expire(){Prepared p=next.get();if(p!=null&&p.ready!=null)next.compareAndSet(p,null);}
    public static IdentityHashMap<Object,Boolean> rooms(ArrayList<?> target,ArrayList<?> src){
        if(target!=null&&src!=null&&src!=target&&src.getClass()==ArrayList.class&&target.getClass()==ArrayList.class&&src.size()>=4){
            Prepared job=next.getAndSet(null);
            if(job!=null){
                var index=job.ready;
                if(index!=null&&job.extend(target,index)){
                    for(int i=0;i<src.size();i++){
                        Object o=src.get(i);if(o!=null&&!Work.plain(o))return null;
                    }
                    used.increment();return index;
                }
                stale.increment();
            }
        }
        return Hot.rooms(target,src);
    }
    // This is a pure string transformation. Always consult the current
    // texture pack, missing texture set and asset manager after normalizing.
    static final ThreadLocal<String[]> paths=ThreadLocal.withInitial(()->new String[512]);
    static final LongAdder pathHits=new LongAdder();
    public static String replace(String s,CharSequence a,CharSequence b){
        if(s.length()>384||!(a instanceof String)||!(b instanceof String))return s.replace(a,b);
        int slot=((s.hashCode()*31+a.hashCode())*31+b.hashCode()&127)*4;
        var v=paths.get();
        if(s.equals(v[slot])&&a.equals(v[slot+1])&&b.equals(v[slot+2])){
            pathHits.increment();return s.equals(v[slot+3])?s:v[slot+3];
        }
        String result=s.replace(a,b);
        v[slot]=s;v[slot+1]=(String)a;v[slot+2]=(String)b;
        return v[slot+3]=result;
    }
}