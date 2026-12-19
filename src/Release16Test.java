package pzlight;
import java.nio.file.*;
import java.nio.*;
import java.util.*;
import se.krka.kahlua.vm.*;
import se.krka.kahlua.j2se.KahluaTableImpl;
import se.krka.kahlua.converter.KahluaConverterManager;
public final class Release16Test {
    static void ok(boolean v){if(!v)throw new AssertionError();}
    static void tables(){
        var parent=new KahluaTableImpl(new HashMap<>());
        for(Map<Object,Object> map:List.<Map<Object,Object>>of(new HashMap<>(),new LinkedHashMap<>(),new IdentityHashMap<>())){
            var table=new KahluaTableImpl(map);
            table.setMetatable(parent);
            for(Object key:List.of("k",42.0,true)){
                parent.delegate.put(key,42);
                ok(table.rawget(key).equals(42));
                map.put(key,null);ok(table.rawget(key)==null);
                map.put(key,37);ok(table.rawget(key).equals(37));
                map.remove(key);ok(table.rawget(key).equals(42));
            }
        }
    }
    static void events()throws Exception{
        Prototype p=new Prototype();
        p.origin=new ChunkOrigin("sample.lua","sample.lua","mock");
        LuaClosure c=new LuaClosure(p,null);
        var list=new ArrayList<>(List.of(c,c));
        ok(LuaOps.present(list,c,1));list.remove(0);ok(LuaOps.present(list,c,1));
        list.clear();ok(!LuaOps.present(list,c,0));
        LuaStats.start(Light.log,"offline");
        Profile.active=true;
        for(int i=0;i<2000;i++)LuaOps.sample(System.nanoTime(),c,"OnTick");
        Profile.active=false;
        LuaStats.flush();LuaStats.flush();
        var csv=Files.readAllLines(LuaStats.path);
        ok(csv.size()==2&&csv.get(1).contains("\"mock\",\"OnTick\",2000,"));
        ok(LuaStats.quote("=2+3").equals("\"'=2+3\""));
    }
    static void stacks()throws Exception{
        var a=new Coroutine();a.objectStack=new Object[64];
        for(int i=-1;i<65;i++)for(int j=-1;j<65;j++){
            Arrays.fill(a.objectStack,"x");
            Object[] ref=a.objectStack.clone();
            boolean fail=false,other=false;
            try{for(int k=i;k<=j;k++)ref[k]=null;}catch(ArrayIndexOutOfBoundsException ex){fail=true;}
            try{a.stackClear(i,j);}catch(ArrayIndexOutOfBoundsException ex){other=true;}
            ok(fail==other&&Arrays.equals(a.objectStack,ref));
        }
        var f=KahluaConverterManager.class.getDeclaredField("PRIMITIVE_CLASS");f.setAccessible(true);
        var map=(Map<?,?>)f.get(null);
        for(Class<?> c:List.of(int.class,long.class,short.class,char.class,boolean.class,float.class,double.class,byte.class,void.class))
            ok(LuaOps.primitive(map,c)==map.get(c));
    }
    static void distances(){
        Random rng=new Random(24);
        for(int i=0;i<200000;i++){
            float x=rng.nextFloat()*120,y=rng.nextFloat()*120,b=rng.nextInt(12000);
            float expected=(float)(Math.pow(x,2)+Math.pow(y,2));
            float actual=Rally.bounded(0,0,x,y,b);
            ok((actual<b)==(expected<b)&&(!(actual<b)||actual==expected));
        }
        var g=new Rally.Gate();
        for(int i=0;i<3;i++){ok(g.issue(17));g.completed(false);}
        ok(!g.issue(17)&&g.issue(32));g.completed(true);ok(g.issue(17));
    }
    public static void main(String[] args)throws Exception{
        ok(Light.log!=null&&GlStream.automatic);
        tables();stacks();events();distances();
        var b=ByteBuffer.allocateDirect(4096).order(ByteOrder.nativeOrder()).asShortBuffer();
        Kernels.stream=true;Kernels.threshold=32;
        IsoBatch.local.get().lastQuads=128;
        GlStream.begin(b);ok(IsoBatch.local.get().target==b);GlStream.end(b);
        for(String cls:List.of("zombie.Lua.Event","se.krka.kahlua.integration.expose.MethodArguments"))
            Class.forName(cls,false,Release16Test.class.getClassLoader());
        // The offline Core stub shares this package. Verify signed renderer bytes without loading it.
        var loader=Release16Test.class.getClassLoader();
        String ring="zombie/core/SpriteRenderer$RingBuffer";
        try(var input=loader.getResourceAsStream(ring+".class")){
            ok(Engine.patch(ring,loader,input.readAllBytes())!=null);
        }
        var log=Files.readString(Light.log);
        for(String n:List.of("zombie/Lua/Event x4","se/krka/kahlua/integration/expose/MethodArguments x2","se/krka/kahlua/vm/Coroutine","se/krka/kahlua/converter/KahluaConverterManager","se/krka/kahlua/j2se/KahluaTableImpl","zombie/core/SpriteRenderer$RingBuffer"))
            if(!log.contains("applied "+n))throw new AssertionError(n);
        System.out.println("1.6 Lua table, stack 4356, primitives, callback stats 2000, AI 200000, ring gate pass");
    }
}
