package pzlight;
import java.util.*;
import java.nio.*;
import java.lang.reflect.*;
import se.krka.kahlua.vm.*;
import se.krka.kahlua.j2se.KahluaTableImpl;
import se.krka.kahlua.luaj.compiler.LuaCompiler;
import se.krka.kahlua.integration.expose.caller.MethodCaller;

public final class Release21Test {
    static void ok(boolean b){if(!b)throw new AssertionError();}
    static final class ThrowList extends ArrayList<Object>{
        int n;
        public Object get(int index){n++;throw new IllegalStateException("single");}
    }
    static void bridge()throws Exception{
        var get=ArrayList.class.getMethod("get",int.class);
        var plan=Hot.link(get);
        var list=new ArrayList<Object>(List.of("test"));
        Object[] a={0};
        ok(Hot.accepts(plan,get,list,a));
        ok(Hot.access(plan,list,a)==list.getFirst());
        ok(!Hot.accepts(plan,get,list,new Object[]{(byte)0}));
        ok(!Hot.accepts(plan,get,null,a));
        ok(!Hot.accepts(plan,get,list,null));
        ok(!Hot.accepts(plan,get,list,new Object[]{null}));
        ok(Hot.link(ArrayList.class.getMethod("add",Object.class))==null);
        var target=new ThrowList();
        try{Hot.access(plan,target,a);throw new AssertionError();}
        catch(InvocationTargetException ex){ok(ex.getCause() instanceof IllegalStateException&&target.n==1);}
        var actual=new MethodCaller(get,null,true);
        var field=MethodCaller.class.getDeclaredField("pzlightPlan");field.setAccessible(true);
        ok(field.get(actual)!=null);
        var z=String.class.getMethod("isEmpty");
        ok(Hot.access(Hot.link(z),"",null).equals(true));
    }
    static void maps(){
        for(boolean event:new boolean[]{true,false}){
            var m=new Hot.Index(event);
            var ref=new HashMap<Object,Object>();
            Random r=new Random(214);String[] ids={"Aa","BB","OnTick","LoadGridsquare","Wheel","Door","a","b","c","d"};
            for(int i=0;i<50000;i++){
                String k=ids[r.nextInt(ids.length)];
                Object v=(i%8==0)?null:i;
                switch(r.nextInt(12)){
                    case 0->{m.clear();ref.clear();}
                    case 1->{m.putAll(Map.of(k,i));ref.putAll(Map.of(k,i));}
                    case 2->{m.remove(k);ref.remove(k);}
                    default->{m.put(k,v);ref.put(k,v);}
                }
                for(String id:ids){
                    ok(Objects.equals(m.get(id),ref.get(id)));
                    ok(Objects.equals(m.getOrDefault(new String(id),-1),ref.getOrDefault(id,-1)));
                }
            }
        }
    }
    static void rooms(){
        var rng=new Random(15);
        for(int n:new int[]{0,31,32,64,128,512}){
            var pool=new Object[700];
            for(int i=1;i<pool.length;i++)pool[i]=new Object();
            for(int iter=0;iter<24;iter++){
                var target=new ArrayList<Object>();
                var input=new ArrayList<Object>();
                for(int i=0;i<300;i++)target.add(pool[rng.nextInt(pool.length)]);
                for(int i=0;i<n;i++)input.add(pool[rng.nextInt(pool.length)]);
                var original=new ArrayList<>(target);
                var seen=Hot.rooms(target,input);
                ok((seen==null)==(n<32));
                for(var value:input){
                    if(!original.contains(value))original.add(value);
                    if(!Hot.registered(target,value,seen))target.add(value);
                }
                ok(target.equals(original));
                input.add(new String("equal"));ok(Hot.rooms(target,input)==null);
            }
        }
    }
    static void mixed(){
        var rng=new Random(81);
        for(int i=0;i<800;i++){
            int n=128+rng.nextInt(3969);
            int first=rng.nextInt(n),base=(i%5==0)?65535:rng.nextInt(1000)*4;
            var q=new IsoBatch();ShortBuffer s=ShortBuffer.allocate(n*6+2);q.target=s;
            boolean[] f=new boolean[n];
            for(int k=0;k<n;k++){
                f[k]=k==first||(k>first&&k<first+48&&rng.nextBoolean());
                ok(GlStream.collect(q,s,1+6*k,base+4*k,f[k]));
            }
            GlStream.flush(q);
            int[] diag={0,1,2,0,2,3};
            for(int k=0;k<n;k++)for(int j=0;j<6;j++)
                ok(s.get(1+6*k+j)==(short)(base+k*4+((diag[j]+(f[k]?1:0))&3)));
        }
        ok(Hot.renders.sum()>0);
        var dest=new ArrayList<Object>();
        for(int n=0;n<50;n++){
            var src=new ArrayList<Object>(Collections.nCopies(n,"foo"));
            dest.clear();ok(Hot.models(dest,src)==(n>0)&&dest.equals(src));
            Hot.models(dest,dest);ok(dest.size()==2*n);
        }
    }
    static void members()throws Exception{
        var p=new MemberMath.Pass();
        p.begin();
        for(int i=0;i<256;i++)ok(p.next(i,1,0,3)==i*i+4);
        p.end();
        for(int i=0;i<500&&!p.active.ready;i++)Thread.sleep(2);
        p.begin();
        for(int i=0;i<256;i++){
            int x=i%2==0?i:i+1;
            ok(p.next(x,1,0,3)==x*x+4);
        }
        ok(p.used==128);p.end();
    }
    static void tables(){
        for(Map<Object,Object> m:List.<Map<Object,Object>>of(new HashMap<>(),new LinkedHashMap<>(),new IdentityHashMap<>())){
            var parent=new KahluaTableImpl(new HashMap<>());
            var child=new KahluaTableImpl(m);
            child.setMetatable(parent);
            for(Object key:List.of(5.0,true,"room",new Object())){
                parent.delegate.put(key,1);
                ok(LuaOps.viewRead(m,key,child).equals(1)&&viewpoint.game.TableReads.rawget(child,key).equals(1));
                m.put(key,null);ok(LuaOps.viewRead(m,key,child)==null&&viewpoint.game.TableReads.rawget(child,key)==null);
                m.put(key,3);ok(LuaOps.viewRead(m,key,child).equals(3)&&viewpoint.game.TableReads.rawget(child,key).equals(3));
            }
        }
        var conv=new se.krka.kahlua.converter.KahluaConverterManager();
        Object o=new Object();ok(conv.fromJavaToLua(o)==o);
        int[] calls={0};
        conv.addJavaConverter(new se.krka.kahlua.converter.JavaToLuaConverter<Object>(){
            public Class<Object> getJavaType(){return Object.class;}
            public Object fromJavaToLua(Object obj){return ++calls[0];}
        });
        ok(conv.fromJavaToLua(o).equals(1)&&conv.fromJavaToLua(o).equals(2));
    }
    static void copying(){
        for(int n=0;n<=5;n++){
            Object[] input={1,null,3,4,5},a=new Object[6],b=new Object[6];
            Hot.args(input,0,a,1,n);System.arraycopy(input,0,b,1,n);ok(Arrays.equals(a,b));
            Hot.args(a,0,a,1,n);System.arraycopy(b,0,b,1,n);ok(Arrays.equals(a,b));
        }
    }
    static void script()throws Exception{
        var env=new KahluaTableImpl(new HashMap<>());
        var t=new KahluaThread(null,env);
        var fn=LuaCompiler.loadstring("local x,y=...; local v=0; for i=1,64 do if i%2==0 then v=v+(x*i+y) else v=v-(y*i+x) end end; return v", "synthetic",env,new ChunkOrigin("synthetic","synthetic","offline"));
        long total=0;
        for(int x=0;x<1000;x++){
            int y=991-x,v=0;
            for(int i=1;i<=64;i++)v+=i%2==0?x*i+y:-(y*i+x);
            Object out=t.call(fn,new Object[]{(double)x,(double)y});
            ok(out.equals((double)v));total+=v;
        }
        System.out.println("script checksum "+total);
    }
    public static void main(String[] args)throws Exception{
        if(args.length>0){script();return;}
        maps();rooms();bridge();mixed();members();copying();tables();
        System.out.println("2.1 room registration, Viewpoint lookup, converter reload, private maps, MethodCaller/exception, mixed indices, lists, worker equivalence, arg copies OK");
    }
}
