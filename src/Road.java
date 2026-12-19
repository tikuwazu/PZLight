package pzlight;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.LongAdder;
import zombie.iso.Vector2;
import zombie.iso.zones.VehicleZone;
import zombie.scripting.objects.VehicleScript.Part;
import zombie.vehicles.VehicleType.VehicleTypeDefinition;

public final class Road {
    static final LongAdder submitted=new LongAdder(),planned=new LongAdder(),skipped=new LongAdder(),
        stale=new LongAdder(),rejected=new LongAdder(),pairs=new LongAdder(),culled=new LongAdder(),
        checks=new LongAdder(),partSearches=new LongAdder(),choices=new LongAdder(),reserved=new LongAdder();
    // For each of 32 chunk columns/rows store a separating side, never
    // a spawn decision. Workers see only primitive data, no world objects.
    static final class Plan implements Runnable{
        final int x,y,n; final int[] box;
        volatile byte[] sides;
        Plan(int x,int y,int[] box){this.x=x;this.y=y;this.box=box;n=box.length/4;}
        public void run(){
            byte[] data=new byte[64*n];
            for(int i=0;i<32;i++){
                int left=(x+i)*8,top=(y+i)*8;
                for(int k=0;k<n;k++){
                    int j=k*4;
                    data[i*n+k]=side(box[j],box[j+2],left);
                    data[(32+i)*n+k]=side(box[j+1],box[j+3],top);
                }
            }
            sides=data;
        }
        static byte side(int a,int width,int start){
            return (byte)(a>=start+8?1:a+width<start?2:0);
        }
    }
    static final class Workers{
        static final ThreadPoolExecutor pool=new ThreadPoolExecutor(0,1,3,TimeUnit.SECONDS,
            new ArrayBlockingQueue<>(4),Thread.ofPlatform().daemon().priority(Thread.MIN_PRIORITY).name("PZ vehicle zones").factory());
    }
    static final ThreadLocal<Plan[]> plans=ThreadLocal.withInitial(()->new Plan[8]);
    static Plan schedule(ArrayList<?> zones,int wx,int wy){
        int n=zones.size(),x=wx&~31,y=wy&~31;
        var table=plans.get();int slot=((x>>5)+3*(y>>5))&7;
        Plan p=table[slot];
        if(p!=null&&p.x==x&&p.y==y&&p.n==n)return p;
        int[] box=new int[4*n];
        for(int i=0;i<n;i++){
            if(!(zones.get(i) instanceof VehicleZone v))return null;
            box[4*i]=v.x;box[4*i+1]=v.y;box[4*i+2]=v.w;box[4*i+3]=v.h;
        }
        p=new Plan(x,y,box);
        try{Workers.pool.execute(p);table[slot]=p;submitted.increment();}
        catch(RejectedExecutionException ex){rejected.increment();return null;}
        return p;
    }
    static boolean outside(int side,int a,int width,int start){
        return side==1?a>=start+8:side==2&&a+width<start;
    }
    public static int next(int start,ArrayList<?> list,int wx,int wy){
        if(list.getClass()!=ArrayList.class||start>=list.size()||list.size()<24||list.size()>4096||!Light.streamJobs())return start;
        Plan p=schedule(list,wx,wy);
        if(p==null||p.sides==null)return start;
        byte[] data=p.sides;
        int i=start,ix=(wx&31)*p.n,iy=(32+(wy&31))*p.n;
        for(;i<p.n;i++){
            int sx=data[ix+i],sy=data[iy+i];
            // Callback edits, reordering and replacements are valid. Never skip
            // until a live inequality from the original method is proven.
            if((sx|sy)==0||!(list.get(i) instanceof VehicleZone v))break;
            if(sx!=0&&outside(sx,v.x,v.w,wx*8))continue;
            if(sy!=0&&outside(sy,v.y,v.h,wy*8))continue;
            stale.increment();break;
        }
        planned.increment();skipped.add(i-start);
        return i;
    }
    static final LongAdder offsets=new LongAdder();
    // Half tiles and small integer steps are exactly representable here.
    // For other values leave the original loop in charge.
    public static float align(float start,int step){
        if(start>=-10f||!(start>=-4194304f)||(step!=3&&step!=5))return start;
        int twice=(int)(start*2);
        if(twice!=start*2)return start;
        offsets.increment();
        return Math.floorMod(twice,step*2)*0.5f;
    }
    // One draw has already happened. Preserve float rounding, the strict
    // comparison, and the final entry on a cumulative probability shortfall.
    public static VehicleTypeDefinition choose(float roll,ArrayList<?> list){
        if(list.getClass()!=ArrayList.class)return null;
        int n=list.size(),i=0;float sum=0;VehicleTypeDefinition last=null;
        while(i<n){
            if(!(list.get(i++) instanceof VehicleTypeDefinition v))return null;
            last=v;sum+=v.spawnChance;
            if(roll<sum)break;
        }
        choices.increment();return last;
    }
    // Exact necessary condition for between() on both segments, including
    // the game's asymmetric float/double epsilons. Still run containment.
    static boolean apart(float max,float min){return (double)(max+0.001f)+0.001f<min;}
    public static boolean disjoint(Vector2[] a,Vector2[] b){
        if(a==null||b==null||a.length!=4||b.length!=4)return false;
        float ax=Float.POSITIVE_INFINITY,ay=ax,bx=ax,by=ax,au=-ax,av=-ax,bu=-ax,bv=-ax;
        for(int i=0;i<4;i++){
            Vector2 p=a[i],q=b[i];if(p==null||q==null)return false;
            ax=Math.min(ax,p.x);ay=Math.min(ay,p.y);au=Math.max(au,p.x);av=Math.max(av,p.y);
            bx=Math.min(bx,q.x);by=Math.min(by,q.y);bu=Math.max(bu,q.x);bv=Math.max(bv,q.y);
        }
        pairs.increment();
        if(apart(au,bx)||apart(bu,ax)||apart(av,by)||apart(bv,ay)){culled.increment();return true;}
        return false;
    }
    static final LongAdder registered=new LongAdder();
    // At the second membership test the original next operation is an
    // insertion into the pending set. Keep custom sets and hooks intact.
    public static boolean enqueued(Set<Object> queue,Object vehicle){
        if(queue.getClass()!=HashSet.class||!Work.plain(vehicle)||!Batch.plainHash.get(vehicle.getClass()))return queue.contains(vehicle);
        queue.add(vehicle);registered.increment();return true;
    }
    // Private checked-vehicle list has only add, remove(Object), clear, get
    // and contains. A search with custom equality still uses the original loop.
    static final class Checked extends ArrayList<Object>{
        final IdentityHashMap<Object,Integer> seen=new IdentityHashMap<>();
        public boolean add(Object v){boolean ok=super.add(v);seen.merge(v,1,Integer::sum);return ok;}
        public boolean contains(Object v){
            if(v!=null&&!Work.plain(v))return super.contains(v);
            checks.increment();return seen.containsKey(v);
        }
        public boolean remove(Object v){
            int i=super.indexOf(v);if(i<0)return false;
            Object actual=super.remove(i);
            seen.computeIfPresent(actual,(k,c)->c==1?null:c-1);return true;
        }
        public void clear(){super.clear();seen.clear();}
    }
    public static ArrayList<?> checked(ArrayList<?> old){
        return old.getClass()==ArrayList.class&&old.isEmpty()?new Checked():old;
    }
    // The private snapshot is read only, even during recursive script binding.
    private static final ArrayList<?> empty=new ArrayList<>();
    public static ArrayList<?> snapshot(Collection<?> src){
        if(src instanceof Batch.Parts p){
            if(p.isEmpty())return empty;
            var copy=new ArrayList<Object>(p.size());
            for(int i=0;i<p.size();i++)copy.add(p.get(i));
            return copy;
        }
        return new ArrayList<>(src);
    }
    public static void reserve(List<?> list,int n){
        if(list instanceof Batch.Parts p&&n>10&&n<=4096){p.ensureCapacity(n);reserved.increment();}
    }
    public static Part part(ArrayList<?> list,String id){
        partSearches.increment();
        int hash=id==null?0:id.hashCode();
        for(int i=0;i<list.size();i++){
            Part p=(Part)list.get(i);String k=p.id;
            if(k!=null&&(k==id||k.hashCode()==hash&&k.equals(id)))return p;
        }
        return null;
    }
}