package pzlight;
import java.util.*;
import java.nio.*;
import java.nio.file.*;
import gnu.trove.list.array.TFloatArrayList;
public class Release17Test {
    static void ok(boolean value){if(!value)throw new AssertionError();}
    static void frames(int count,int seed){
        Random rng=new Random(seed);
        var fast=new FrameTimes();var original=new TFloatArrayList();
        for(int i=0;i<count;i++){
            float x=seed==0?switch(i%40){case 0->Float.NaN;case 1->-0f;case 2->0f;case 3->Float.NEGATIVE_INFINITY;default->i%121;}:rng.nextInt(800);
            ok(fast.contains(x)==original.contains(x));
            if(!original.contains(x)){original.add(x);fast.add(x);}
        }
        fast.sort();original.sort();ok(Arrays.equals(fast.toArray(),original.toArray()));
    }
    static void cache(Path dir)throws Exception{
        Path file=dir.resolve("test.idx");LoadIndex.open(file);
        String a="item Item { nested { foo } } ".repeat(500)+"end";
        var parsed=Loading.parse(a);
        ok(parsed.equals(zombie.scripting.ScriptParser.parseTokens(a)));
        frames(1200,0);frames(1600,123);
        LoadIndex.save();LoadIndex.open(file);
        ok(Loading.parse(a).equals(parsed)&&LoadIndex.scripts.get()==1);
        ok(!Loading.parse(a+"changed").equals(parsed)&&LoadIndex.scripts.get()==1);
        frames(1600,123);ok(LoadIndex.bones.get()==1);
        byte[] bytes=Files.readAllBytes(file);bytes[20]^=1;Files.write(file,bytes);
        LoadIndex.open(file);ok(LoadIndex.entries.isEmpty()&&Loading.parse(a).equals(parsed));
        LoadIndex.save();LoadIndex.open(file);ok(Loading.parse(a).equals(parsed));
        for(int i=0;i<10000;i++)LoadIndex.put(LoadIndex.scriptKey("item"+i),new int[200]);
        ok(LoadIndex.bytes<=LoadIndex.MAX&&LoadIndex.entries.size()<=LoadIndex.COUNT);
        LoadIndex.save();LoadIndex.open(file);ok(!LoadIndex.entries.isEmpty());
    }
    static void logic(){
        var list=new ArrayList<>(List.of(1,2,3,2));
        ok(!LuaOps.removeItems(list,new HashSet<>()));
        ok(LuaOps.removeItems(list,new HashSet<>(List.of(2)))&&list.equals(List.of(1,3)));
        for(int i=0;i<2000;i++){
            String name="OnTest"+(i%141);
            ok(LuaOps.eventLabel(name).equals("Lua - "+name));
        }
        for(int base=0;base<8;base++)for(int i=-2;i<17;i++)for(int j=-2;j<17;j++){
            Object[] expect=new Object[16];Arrays.fill(expect,"a");var actual=expect.clone();
            boolean x=false,y=false;
            try{for(int k=i;k<=j;k++)expect[k+base]=null;}catch(IndexOutOfBoundsException err){x=true;}
            try{LuaOps.frameClear(base,i,j,actual);}catch(IndexOutOfBoundsException err){y=true;}
            ok(x==y&&Arrays.equals(actual,expect));
        }
        var q=new IsoBatch();q.target=ShortBuffer.allocate(6144);
        for(int i=0;i<1024;i++)GlStream.collect(q,q.target,i*6,i*4,true);
        GlStream.flush(q);
        int[] pattern={1,2,3,1,3,0};
        for(int i=0;i<6144;i++)ok(q.target.get(i)==4*(i/6)+pattern[i%6]);
    }
    static void xml(Path dir)throws Exception{
        for(String name:List.of("default-fallback.xml","Eat1HandBWM0.xml","AttachItem_BackBMW0.xml")){
            var target=dir.resolve("3854050606/mods/MotorcyclesOf93ISO/common/"+XmlParent.ACTION+name);
            var dep=dir.resolve("3404737883/mods/AutotsarMotorClub/common/"+XmlParent.ACTION+name);
            Files.createDirectories(dep.getParent());Files.writeString(dep,"<animNode/>");
            String a=target.toString(),b=dep.toString();
            ok(XmlParent.select(a,name,b).equals(b)&&XmlParent.select(a,name,null).equals(a));
            ok(XmlParent.select(a,"other.xml",b).equals(a));
            Files.createDirectories(target.getParent());Files.writeString(target,"<animNode/>");
            ok(XmlParent.select(a,name,b).equals(a));
        }
    }
    static void stream(Path dir)throws Exception{
        Light.backend="auto";
        Path root=Files.createDirectories(dir.resolve("map/7"));
        for(int i=0;i<24;i++){
            Files.write(root.resolve(i+".bin"),Release14Test.data(5000,i));StreamRead.schedule(7,i);
        }
        ok(StreamRead.cache.isEmpty()&&StreamRead.waiting.size()==24);
        StreamRead.observe(root.resolve("0.bin").toFile(),7,0);
        for(int i=1;i<24;i++){
            Path f=root.resolve(i+".bin");long start=System.nanoTime();
            while(true){
                var req=StreamRead.cache.get(f);
                if(req!=null&&req.snapshot!=null)break;
                if(System.nanoTime()-start>3000000000L)throw new AssertionError("queue "+i);
                Thread.sleep(1);
            }
            Release14Test.read(f,Files.readAllBytes(f),true);
        }
        StreamRead.reset();ok(StreamRead.waiting.isEmpty()&&StreamRead.cache.isEmpty());
    }
    public static void main(String[] args)throws Exception{
        var dir=Files.createTempDirectory(Path.of(".").toAbsolutePath().normalize(),"mock17");
        Light.log=dir.resolve("test.log");
        logic();cache(dir);stream(dir);xml(dir);
        System.out.println("1.7 stack ranges 2888, labels 2000, ISO 1024, removal, animation, persistent cache corruption and limits, chunk backlog, XML pass");
    }
}
