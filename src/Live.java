package pzlight;
import java.util.*;
import java.util.concurrent.atomic.LongAdder;
import zombie.iso.*;
import zombie.core.physics.Transform;
import zombie.core.physics.WorldSimulation;
import org.joml.Vector3f;
import zombie.vehicles.BaseVehicle;

public final class Live {
    static final LongAdder vehicleReads=new LongAdder(),nameHits=new LongAdder(),extended=new LongAdder();
    static final ThreadLocal<String[]> names=ThreadLocal.withInitial(()->new String[512]);
    // Only called for a bucket lookup. No ScriptObject or resolved model is retained.
    public static String item(String full){
        int i=(full.hashCode()&255)*2;
        String[] a=names.get();
        if(a[i]==full){nameHits.increment();return a[i+1];}
        int dot=full.indexOf('.');
        if(dot<0)return full;
        String result=full.substring(dot+1);
        if(full.length()<=192){a[i]=full;a[i+1]=result;}
        return result;
    }
    public static boolean member(ArrayList<?> list,Object obj){
        if(list.getClass()==ArrayList.class&&obj!=null&&list.size()!=0){
            // Exact engine types only. Never skip a mod's equals implementation.
            if(list.size()>3&&list.get(list.size()-1)==obj&&Work.plain(obj))return true;
        }
        return list.contains(obj);
    }
    public static IsoChunk chunk(IsoCell cell,int x,int y){
        var m=cell.chunkMap[0];
        return m.ignore?null:m.getChunk(x-m.getWorldXMin(),y-m.getWorldYMin());
    }
    static boolean inside(int x,int y,int z,int w){
        return (x|y)>=0&&x<w&&y<w&&(z+32>>>6)==0;
    }
    public static IsoGridSquare square(IsoCell cell,int x,int y,int z){
        int w=IsoChunkMap.chunkWidthInTiles;
        var m=cell.chunkMap[0];
        if(m.ignore)return null;
        x-=m.getWorldXMinTiles();y-=m.getWorldYMinTiles();
        return inside(x,y,z,w)?m.getGridSquareDirect(x,y,z):null;
    }
    static Object next(Iterator<?> it){
        Object v=it.next();
        if(v instanceof BaseVehicle&&!Light.off.contains("meter"))vehicleReads.increment();
        return v;
    }
    // Read each live part in encounter order. Mods can replace, reorder or duplicate parts.
    public static BaseVehicle.ModelInfo model(ArrayList<BaseVehicle.ModelInfo> models,zombie.vehicles.VehiclePart part){
        int n=models.size(),i=0;
        if(models.getClass()==ArrayList.class){
            for(;i<=n-4;i+=4){
                var a=models.get(i);if(a.part==part)return a;
                var b=models.get(i+1);if(b.part==part)return b;
                var c=models.get(i+2);if(c.part==part)return c;
                var d=models.get(i+3);if(d.part==part)return d;
            }
        }
        for(;i<models.size();i++){var m=models.get(i);if(m.part==part)return m;}
        return null;
    }
    static final LongAdder reused=new LongAdder(),rebuilt=new LongAdder();
    static final class Slot {
        final Transform input=new Transform(),output=new Transform();
        boolean valid;
        static boolean eq(float x,float y){return Float.floatToRawIntBits(x)==Float.floatToRawIntBits(y);}
        boolean same(Transform t){
            var p=t.origin;var q=input.origin;
            if(!valid||!eq(p.x,q.x)||!eq(p.y,q.y)||!eq(p.z,q.z))return false;
            var a=t.basis;var b=input.basis;
            return eq(a.m00,b.m00)&&eq(a.m01,b.m01)&&eq(a.m02,b.m02)
                &&eq(a.m10,b.m10)&&eq(a.m11,b.m11)&&eq(a.m12,b.m12)
                &&eq(a.m20,b.m20)&&eq(a.m21,b.m21)&&eq(a.m22,b.m22);
        }
        Transform inverse(Transform t){
            if(same(t)){reused.increment();return output;}
            valid=false;input.set(t);output.set(input);output.inverse();valid=true;
            rebuilt.increment();return output;
        }
    }
    static final ThreadLocal<Slot[]> slots=ThreadLocal.withInitial(()->new Slot[256]);
    static Transform cached(Transform t){
        Slot[] table=slots.get();int i=System.identityHashCode(t)&255;
        Slot slot=table[i];if(slot==null)table[i]=slot=new Slot();
        return slot.inverse(t);
    }
    public static Vector3f local(Transform t,float x,float y,Vector3f dst){
        var inverse=cached(t);
        dst.set(x-WorldSimulation.instance.offsetX,0f,y-WorldSimulation.instance.offsetY);
        inverse.transform(dst);return dst;
    }
    // Slab test for the private local-space overload. Preserve float operation order.
    public static Vector3f hit(Vector3f a,Vector3f b,Vector3f half,Vector3f dst){
        float lo=0,hi=1,dx=b.x-a.x,dy=b.y-a.y,dz=b.z-a.z;
        for(int i=0;i<3;i++){
            float p=a.get(i),max=half.get(i),min=max*(-1f),d=i==0?dx:i==1?dy:dz;
            if(Math.abs(d)<1e-6){
                if(p<min||p>max)return null;
            }else{
                float u=(min-p)/d,v=(max-p)/d;
                if(u>v){float tmp=u;u=v;v=tmp;}
                lo=Math.max(lo,u);hi=Math.min(hi,v);
                if(lo>hi)return null;
            }
        }
        return dst.set(a).add(dx*lo,dy*lo,dz*lo);
    }
    static String counters(){return ","+vehicleReads.sumThenReset()+","+nameHits.sumThenReset()+","+extended.sumThenReset()+","+reused.sumThenReset()+","+rebuilt.sumThenReset();}
}