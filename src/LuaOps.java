package pzlight;
import java.util.*;
import se.krka.kahlua.vm.*;

public final class LuaOps {
    // Exact-version private converter maps use only get, put and clear.
    // Never retain converted Lua arguments or skip a converter invocation.
    static final class Front extends HashMap<Object,Object> {
        record Entry(Object key,Object value){}
        final Entry[] slots=new Entry[32];
        public Object get(Object k){
            int i=System.identityHashCode(k)&31;
            Entry a=slots[i];
            return a!=null&&a.key==k?a.value:super.get(k);
        }
        public Object put(Object k,Object v){
            Object old=super.put(k,v);
            slots[System.identityHashCode(k)&31]=new Entry(k,v);
            return old;
        }
        public void clear(){Arrays.fill(slots,null);super.clear();}
    }
    public static Map<?,?> front(Map<?,?> map){
        return map.getClass()==HashMap.class&&map.isEmpty()?new Front():map;
    }
    private static final ThreadLocal<String[]> labels=ThreadLocal.withInitial(()->new String[128]);
    public static String eventLabel(String name){
        if(name==null||name.length()>128)return "Lua - "+name;
        int p=(name.hashCode()&63)*2;
        var a=labels.get();
        if(!name.equals(a[p])){a[p]=name;a[p+1]="Lua - "+name;}
        return a[p+1];
    }
    public static void frameClear(int base,int first,int last,Object[] stack){
        if(first>last)return;
        int start=first+base,end=last+base;
        if(start>=0&&end>=start&&end<stack.length)clear(stack,start,end);
        else for(int i=first;i<=last;i++)stack[base+i]=null;
    }
    public static boolean removeItems(ArrayList<?> live,Collection<?> removed){
        if(live.getClass()==ArrayList.class&&removed.getClass()==HashSet.class&&removed.isEmpty())return false;
        return live.removeAll(removed);
    }
    public static boolean present(ArrayList<?> list,Object callback,int slot){
        if(list.getClass()==ArrayList.class && slot>=0 && slot<list.size() && list.get(slot)==callback)return true;
        return list.contains(callback);
    }
    public static void clear(Object[] stack,int first,int last){
        if(first>last)return;
        if(first<0||last>=stack.length){
            // Keep original partial writes and exception on invalid ranges.
            for(int i=first;i<=last;i++)stack[i]=null;
        }else if(last-first<4){
            stack[first]=null;
            if(last!=first){stack[last]=null;if(last-first>=2)stack[first+1]=null;if(last-first==3)stack[first+2]=null;}
        }else Arrays.fill(stack,first,last+1,null);
    }
    public static Object primitive(Map<?,?> original,Object type){
        if(type==int.class)return Integer.class;
        if(type==double.class)return Double.class;
        if(type==boolean.class)return Boolean.class;
        if(type==float.class)return Float.class;
        if(type==long.class)return Long.class;
        // Includes the game's unusual short -> short mapping.
        return original.get(type);
    }
    private static final Object MISSING=new Object();
    public static Object lookup(Map<Object,Object> map,Object key,KahluaTable parent){
        Class<?> type=map.getClass();
        if((type==HashMap.class||type==LinkedHashMap.class)&&(key instanceof String||key instanceof Double||key instanceof Boolean)){
            if(parent==null)return map.get(key);
            Object value=map.getOrDefault(key,MISSING);
            return value!=MISSING?value:parent.rawget(key);
        }
        return !map.containsKey(key)&&parent!=null?parent.rawget(key):map.get(key);
    }
    public static Object viewRead(Map<Object,Object> map,Object key,se.krka.kahlua.j2se.KahluaTableImpl table){
        Class<?> type=map.getClass();
        if((type==HashMap.class||type==LinkedHashMap.class)&&(key instanceof String||key instanceof Double||key instanceof Boolean)
           &&table.getClass()==se.krka.kahlua.j2se.KahluaTableImpl.class){
            Object value=map.getOrDefault(key,MISSING);
            if(value!=MISSING)return value;
            var parent=table.getMetatable();
            return parent==null?null:parent.rawget(key);
        }
        Object value=map.get(key);
        if(value!=null)return value;
        var parent=table.getMetatable();
        return parent!=null&&!table.delegate.containsKey(key)?parent.rawget(key):null;
    }
    public static void sample(long start,LuaClosure fn,String event){
        long elapsed=System.nanoTime()-start;
        if(!Profile.active)return;
        try{
            var source=fn==null||fn.prototype==null?null:fn.prototype.origin;
            LuaStats.record(source==null?null:source.modId(),event,elapsed);
        }catch(RuntimeException|LinkageError ignored){}
    }
}
