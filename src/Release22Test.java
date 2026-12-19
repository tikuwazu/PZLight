package pzlight;
import java.util.*;
import java.nio.file.*;
public final class Release22Test {
    static void ok(boolean b){if(!b)throw new AssertionError();}
    public static void main(String[] args)throws Exception{
        var r=new Random(250);
        for(int i=0;i<200;i++){
            var a=new ArrayList<Object>();var input=new ArrayList<Object>();
            for(int k=0;k<320;k++)a.add(new Object());
            for(int k=0;k<100;k++)input.add(r.nextBoolean()?a.get(r.nextInt(320)):new Object());
            input.addAll(input);input.add(null);
            var rem=new HashSet<>(a);var ref=new ArrayList<>(a);var old=new HashSet<>(a);
            for(Object v:input)if(v!=null){old.remove(v);if(!ref.contains(v))ref.add(v);}
            Batch.merge(a,rem,input);ok(a.equals(ref)&&rem.equals(old));
            var p=new Batch.Prepared(a.toArray());p.run();ok(p.matches(a));
            Batch.next.set(p);var b=Batch.rooms(a,new ArrayList<>(a));ok(b!=null&&b.containsKey(a.getFirst()));
            Collections.swap(a,1,2);ok(!p.matches(a));
            Batch.next.set(p);ok(Batch.rooms(a,new ArrayList<>(a))!=p.ready);
        }
        var parts=new Batch.Parts();
        var original=new ArrayList<Object>();
        Object[] keys=new Object[128];Arrays.setAll(keys,k->new Object());
        for(int n=0;n<12000;n++){
            Object v=keys[r.nextInt(keys.length)];
            if(n%400==0){parts.clear();original.clear();}
            if(n%3==0){parts.add(v);original.add(v);}
            if(n%37==0&&!parts.isEmpty()){parts.set(0,v);original.set(0,v);}
            ok(parts.indexOf(v)==original.indexOf(v)&&parts.contains(v)==original.contains(v));
        }
        ok(Batch.partLookups.sum()>0);
        // Extract the actual transformed masks and check every room flag combination.
        String name="zombie/iso/IsoMetaGrid";
        var loader=Release22Test.class.getClassLoader();
        byte[] data;
        try(var in=loader.getResourceAsStream(name+".class")){data=in.readAllBytes();}
        var model=java.lang.classfile.ClassFile.of().parse(Engine.patch(name,loader,data));
        List<Integer> masks=new ArrayList<>();
        for(var method:model.methods())if(method.methodName().equalsString("savePart")){
            var list=method.code().orElseThrow().elementList();
            for(int i=1;i+3<list.size();i++){
                if(list.get(i) instanceof java.lang.classfile.Instruction ins&&ins.opcode()==java.lang.classfile.Opcode.IMUL&&
                   list.get(i+3) instanceof java.lang.classfile.instruction.StoreInstruction store&&store.slot()==10){
                    ok(list.get(i+2) instanceof java.lang.classfile.Instruction or&&or.opcode()==java.lang.classfile.Opcode.IOR);
                    masks.add((Integer)((java.lang.classfile.instruction.ConstantInstruction)list.get(i-1)).constantValue());
                }
            }
        }
        ok(masks.equals(List.of(1,2,4,8)));
        for(int i=0;i<16;i++){
            short flags=0;for(int k=0;k<4;k++)flags|=((i>>k)&1)*masks.get(k);
            ok(flags==i);
        }
        System.out.println("2.2 transformed room flag masks 16/16, part-list mutations 12000 OK");
        var get=Iterator.class.getMethod("next");var plan=Hot.link(get);
        var it=List.of("a","b").iterator();ok(Hot.accepts(plan,get,it,null));
        ok(Hot.access(plan,it,null).equals("a")&&Hot.access(plan,it,null).equals("b"));
        for(String s:new String[]{"Aa","BB","a.png","foo.png.png","b\\c","xyz"}){
            for(int i=0;i<3;i++)ok(Batch.replace(s,".png","").equals(s.replace(".png","")));
        }
        GlStream.memory=new GlStream.Memory(400,0,0,System.nanoTime());
        ok(GlStream.cap(64,128)==64);
        GlStream.memory=new GlStream.Memory(1024,0,0,System.nanoTime());
        ok(GlStream.cap(64,128)==128);
        GlStream.memory=new GlStream.Memory(400,0,0,System.nanoTime()-6000000000L);
        ok(GlStream.cap(64,128)==128);GlStream.memory=null;
        Path log=Path.of("diagnostic.log").toAbsolutePath();Pulse.start(log);LuaStats.start(log,"unit");
        Profile.active=true;long before=Pulse.before();Pulse.vehicle();
        Pulse.sample(System.nanoTime()-9000000,null,"OnTick",before);
        Pulse.expected(null,"test");Profile.finish(System.nanoTime()-20000000,28);
        Pulse.drain();LuaStats.flush();Pulse.record(Profile.row(0),5000000000L);
        for(String csv:List.of("spikes.csv","mods-unit.csv","detail.csv")){
            var lines=Files.readAllLines(log.resolveSibling(csv));ok(lines.size()>=2);
            for(var line:lines)ok(line.split(",",-1).length==lines.getFirst().split(",",-1).length);
        }
        ok(Files.readString(LuaStats.path).contains(",1,1,"));
        System.out.println("2.2 indexed registration, stale snapshots, iterator order, path keys, detail+spikes+mod columns OK");
    }
}

