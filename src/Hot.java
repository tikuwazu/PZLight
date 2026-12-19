package pzlight;

import java.lang.invoke.*;
import java.lang.reflect.*;
import java.util.*;
import java.util.concurrent.atomic.LongAdder;

/** Per-call data always comes from the caller. No converted value, object,
 * vehicle, mod closure or world reference is kept here. */
public final class Hot {
    static final LongAdder links=new LongAdder(),lists=new LongAdder(),
        physics=new LongAdder(),renders=new LongAdder(),workers=new LongAdder(),consumed=new LongAdder();
    // Only installed on private construction sites whose entire mutation
    // surface is put/putAll/clear. Only the private parts map also tracks absent strings.
    public static final class Index extends HashMap<Object,Object>{
        private static final Object ABSENT=new Object();
        private final String[] missing;
        private final String[] keys;
        private final Object[] values;
        Index(boolean event){
            missing=event?null:new String[32];keys=new String[event?256:32];values=new Object[keys.length];
        }
        private void reset(){Arrays.fill(keys,null);Arrays.fill(values,null);if(missing!=null)Arrays.fill(missing,null);}
        public Object put(Object k,Object v){
            Object old=super.put(k,v);
            if(k instanceof String s){
                int slot=s.hashCode()&(keys.length-1);
                if(missing!=null)missing[slot]=null;
                keys[slot]=s;values[slot]=v;
            }
            return old;
        }
        public void putAll(Map<?,?> m){reset();super.putAll(m);}
        public void clear(){reset();super.clear();}
        public Object remove(Object k){reset();return super.remove(k);}
        public Object get(Object k){return getOrDefault(k,null);}
        public Object getOrDefault(Object k,Object def){
            if(!(k instanceof String s))return super.getOrDefault(k,def);
            int slot=s.hashCode()&(keys.length-1);
            if(s==keys[slot]||s.equals(keys[slot]))return values[slot];
            if(missing!=null&&s.length()<=96){
                if(s.equals(missing[slot]))return def;
                Object found=super.getOrDefault(k,ABSENT);
                if(found==ABSENT)missing[slot]=s;
                return found==ABSENT?def:found;
            }
            return super.getOrDefault(k,def);
        }
    }
    public static HashMap<?,?> eventIndex(HashMap<?,?> old){
        return old.getClass()==HashMap.class&&old.isEmpty()?new Index(true):old;
    }
    public static Map<?,?> partsIndex(Map<?,?> old){
        return old.getClass()==HashMap.class&&old.isEmpty()?new Index(false):old;
    }
    static final LongAdder roomBatches=new LongAdder();
    // This local index exists only for a single loop. When any source
    // implements value equality, keep all original contains() calls.
    public static IdentityHashMap<Object,Boolean> rooms(ArrayList<?> target,ArrayList<?> incoming){
        if(target==null||incoming==null||target==incoming||target.getClass()!=ArrayList.class||
           incoming.getClass()!=ArrayList.class||incoming.size()<32||target.size()<128||target.size()>32768)return null;
        for(int i=0;i<incoming.size();i++){
            Object o=incoming.get(i);if(o!=null&&!Work.plain(o))return null;
        }
        var seen=new IdentityHashMap<Object,Boolean>(target.size()+incoming.size());
        for(int i=0;i<target.size();i++)seen.put(target.get(i),Boolean.TRUE);
        roomBatches.increment();return seen;
    }
    public static boolean registered(ArrayList<?> target,Object value,IdentityHashMap<Object,Boolean> seen){
        return seen==null?target.contains(value):seen.put(value,Boolean.TRUE)!=null;
    }
    // Copy small private model lists without Collection.toArray() temporaries.
    public static boolean models(ArrayList<Object> dst,Collection<?> src){
        if(dst==src||dst.getClass()!=ArrayList.class||src.getClass()!=ArrayList.class)return dst.addAll(src);
        ArrayList<?> list=(ArrayList<?>)src;
        int n=list.size();
        if(n==0||n>24)return dst.addAll(src);
        for(int i=0;i<n;i++)dst.add(list.get(i));
        lists.increment();return true;
    }
    // A pre-linked virtual call for public instance accessors. Keep the
    // original Method.invoke instruction for any unsupported argument shape.

    final MethodHandle call;
    final Class<?> owner,arg;
    final Method method;
    final int arity;
    final int direct;
    private Hot(Method m,MethodHandle h,Class<?> arg){
        method=m;call=h;owner=m.getDeclaringClass();this.arg=arg;arity=m.getParameterCount();
        direct=owner==zombie.iso.IsoCell.class&&m.getName().equals("getGridSquare")&&arity==3&&m.getParameterTypes()[0]==int.class?4:
            arity!=0?0:owner==zombie.iso.IsoCell.class&&m.getName().equals("getVehicles")?5:
            owner==zombie.iso.IsoMovingObject.class&&m.getName().equals("getX")?6:
            owner==zombie.iso.IsoMovingObject.class&&m.getName().equals("getY")?7:
            owner==zombie.iso.IsoMovingObject.class&&m.getName().equals("getZ")?8:
            owner==zombie.vehicles.BaseVehicle.class&&m.getName().equals("getScriptName")?9:
            owner==zombie.iso.IsoGridSquare.class&&m.getName().equals("getRoom")?10:
            owner==Iterator.class&&m.getName().equals("next")?1:
            owner==Iterator.class&&m.getName().equals("hasNext")?2:
            Iterable.class.isAssignableFrom(owner)&&m.getName().equals("iterator")?3:0;
    }
    public static Hot link(Method m){
        try{
            var c=m.getDeclaringClass();
            String name=m.getName();
            if(!(c.getName().startsWith("zombie.")&&c.getClassLoader()==Hot.class.getClassLoader()||
                c==ArrayList.class||c==HashMap.class||c==String.class||c==List.class||c==Map.class||c==Iterator.class||c==Iterable.class||c==Collection.class||c==Set.class||c==HashSet.class))return null;
            if(!Modifier.isPublic(c.getModifiers())||!Modifier.isPublic(m.getModifiers())||Modifier.isStatic(m.getModifiers())||
                m.isVarArgs()||m.isBridge()||m.isSynthetic()||m.getParameterCount()>3||m.getReturnType()==void.class||
                !(name.startsWith("get")||name.startsWith("is")||name.equals("size")||name.equals("contains")||name.equals("iterator")||name.equals("hasNext")||name.equals("next")||name.startsWith("has")))return null;
            if(m.getParameterCount()>1){
                for(Class<?> t:m.getParameterTypes())if(t!=int.class)return null;
                var h=MethodHandles.publicLookup().unreflect(m).asType(MethodType.genericMethodType(1+m.getParameterCount()));
                links.increment();return new Hot(m,h,int[].class);
            }
            Class<?> a=m.getParameterCount()==0?null:m.getParameterTypes()[0];
            if(a!=null&&a.isPrimitive()&&a!=int.class)return null;
            var h=MethodHandles.publicLookup().unreflect(m);
            Hot plan=new Hot(m,h.asType(MethodType.genericMethodType(a==null?1:2)),a==int.class?Integer.class:a);
            links.increment();return plan;
        }catch(Exception|LinkageError failure){return null;}
    }
    public static boolean accepts(Hot plan,Method m,Object obj,Object[] args){
        if(plan==null||plan.method!=m||!plan.owner.isInstance(obj))return false;
        int n=args==null?0:args.length;
        if(plan.arity>1)
            return n==plan.arity&&args[0] instanceof Integer&&args[1] instanceof Integer&&(n==2||args[2] instanceof Integer);
        return plan.arg==null?n==0:n==1&&plan.arg.isInstance(args[0]);
    }
    public static Object access(Hot plan,Object obj,Object[] args)throws InvocationTargetException{
        try{
            if(plan.arg==null){
                if(plan.direct==1)return Live.next((Iterator<?>)obj);
                if(plan.direct==5)return ((zombie.iso.IsoCell)obj).getVehicles();
                if(plan.direct==6)return ((zombie.iso.IsoMovingObject)obj).getX();
                if(plan.direct==7)return ((zombie.iso.IsoMovingObject)obj).getY();
                if(plan.direct==8)return ((zombie.iso.IsoMovingObject)obj).getZ();
                if(plan.direct==9)return ((zombie.vehicles.BaseVehicle)obj).getScriptName();
                if(plan.direct==10)return ((zombie.iso.IsoGridSquare)obj).getRoom();
                if(plan.direct==2)return ((Iterator<?>)obj).hasNext();
                if(plan.direct==3)return ((Iterable<?>)obj).iterator();
                return (Object)plan.call.invokeExact(obj);
            }
            if(plan.direct==4)return ((zombie.iso.IsoCell)obj).getGridSquare(((Integer)args[0]).intValue(),((Integer)args[1]).intValue(),((Integer)args[2]).intValue());
            if(args.length==3)return (Object)plan.call.invokeExact(obj,args[0],args[1],args[2]);
            if(args.length==2)return (Object)plan.call.invokeExact(obj,args[0],args[1]);
            return (Object)plan.call.invokeExact(obj,args[0]);
        }catch(Throwable t){throw new InvocationTargetException(t);}
    }
    // No shared arguments and no change to the copy order in overlapping ranges.
    public static void args(Object a,int src,Object b,int dst,int length){
        if(length>0&&length<=3&&a!=b&&a instanceof Object[] x&&b!=null&&b.getClass()==Object[].class
            &&src==0&&x.length>=length&&dst>=0&&dst<=((Object[])b).length-length){
            Object[] y=(Object[])b;y[dst]=x[0];
            if(length>1)y[dst+1]=x[1];
            if(length>2)y[dst+2]=x[2];
        }else System.arraycopy(a,src,b,dst,length);
    }
}
