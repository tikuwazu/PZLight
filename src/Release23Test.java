package pzlight;
import java.nio.file.*;
import java.util.*;
import zombie.iso.Vector2;
import zombie.iso.zones.VehicleZone;
import zombie.vehicles.VehicleType.VehicleTypeDefinition;
import zombie.vehicles.QuadranglesIntersection;
import zombie.scripting.objects.VehicleScript.Part;

public final class Release23Test {
    static void ok(boolean condition){if(!condition)throw new AssertionError();}
    static final Random rnd=new Random(2307);
    static boolean hit(VehicleZone v,int x,int y){
        return v.x+v.w>=x*8&&v.y+v.h>=y*8&&v.x<(x+1)*8&&v.y<(y+1)*8;
    }
    static void zones()throws Exception{
        Light.backend="auto";
        ArrayList<VehicleZone> list=new ArrayList<>();
        for(int i=0;i<128;i++)list.add(new VehicleZone("A","B",rnd.nextInt(260),rnd.nextInt(260),0,rnd.nextInt(32),rnd.nextInt(32),null));
        var p=Road.schedule(list,0,0);
        for(int i=0;i<500&&p.sides==null;i++)Thread.sleep(2);
        ok(p.sides!=null);
        for(int i=0;i<4096;i++){
            int x=i&31,y=(i>>5)&31;
            if(i>1023){
                Collections.swap(list,0,rnd.nextInt(list.size()));
                var v=list.get(2);v.x=x*8-v.w;v.y=y*8;
            }
            ArrayList<Integer> a=new ArrayList<>(),b=new ArrayList<>();
            for(int k=0;k<list.size();k++)if(hit(list.get(k),x,y))a.add(k);
            for(int k=0;k<list.size();k++){
                k=Road.next(k,list,x,y);if(k<list.size()&&hit(list.get(k),x,y))b.add(k);
            }
            ok(a.equals(b));
        }
        ok(Road.skipped.sum()>0&&Road.stale.sum()>0);
    }
    static void model(){
        var list=new ArrayList<VehicleTypeDefinition>();
        for(int i=0;i<128;i++)list.add(new VehicleTypeDefinition("a",i,0.78125f));
        for(int i=0;i<30000;i++){
            if(i>2000)list.get(i%128).spawnChance=rnd.nextFloat()*2-0.2f;
            float r=i<129?i*0.78125f:rnd.nextFloat()*100;
            float sum=0;VehicleTypeDefinition chosen=null;
            for(var v:list){chosen=v;sum+=v.spawnChance;if(r<sum)break;}
            ok(Road.choose(r,list)==chosen);
        }
        list.get(0).spawnChance=Float.NaN;ok(Road.choose(3,list)==list.getLast());
    }
    static Vector2[] quad(float x,float y,float angle,float wide,float high){
        var a=new Vector2[4];float c=(float)Math.cos(angle),s=(float)Math.sin(angle);
        for(int i=0;i<4;i++){
            float u=i==0||i==3?wide:-wide,v=i<2?high:-high;
            a[i]=new Vector2(x+c*u-s*v,y+s*u+c*v);
        }
        return a;
    }
    static long collisions(){
        long digest=0;int skipped=0;
        for(int i=0;i<80000;i++){
            float x=i%3==0?0:13000,y=i%4==0?0:1200;
            var a=quad(x,y,rnd.nextFloat()*6,1,2);
            var b=quad(x+rnd.nextFloat()*16-8,y+rnd.nextFloat()*16-8,rnd.nextFloat()*6,i%29==0?0:1,2);
            if(i%10==0){a=quad(x,y,0,1,2);b=quad(x+2+(i%9-4)*0.0006f,y,0,1,2);}
            boolean result=QuadranglesIntersection.IsQuadranglesAreIntersected(a,b);
            if(Road.disjoint(a,b)){
                skipped++;
                ok(result==(QuadranglesIntersection.IsPointInTriangle(a[0],b)||QuadranglesIntersection.IsPointInTriangle(b[0],a)));
            }
            digest=digest*31+(result?1:0);
        }
        ok(skipped>30000);return digest;
    }
    static void lists(){
        var a=new Road.Checked();var b=new ArrayList<Object>();var queue=new HashSet<>();
        Object[] items=new Object[250];Arrays.setAll(items,k->new Object());
        for(int i=0;i<5000;i++){
            Object o=items[rnd.nextInt(items.length)];
            if(rnd.nextBoolean()){a.add(o);b.add(o);}else ok(a.remove(o)==b.remove(o));
            ok(a.contains(o)==b.contains(o)&&a.equals(b));
            ok(Road.enqueued(queue,o)&&queue.contains(o));
        }
        var p=new Batch.Parts();Road.reserve(p,300);ok(Road.snapshot(p).isEmpty());
        p.addAll(b);var copy=Road.snapshot(p);p.clear();ok(copy.equals(b));
        var defs=new ArrayList<Part>();for(String s:new String[]{null,"Aa","BB","BB"}){var d=new Part();d.id=s;defs.add(d);}
        ok(Road.part(defs,"BB")==defs.get(2));defs.get(1).id="BB";ok(Road.part(defs,"BB")==defs.get(1));
    }
    static void logs()throws Exception{
        Path root=Files.createTempDirectory("vehicle-csv");
        VehicleStats.start(root);VehicleStats.chunk(System.nanoTime(),1,2,0,new ArrayList<>(List.of(1)));
        VehicleStats.drain();Profile.finish(System.nanoTime(),40);VehicleStats.window(Profile.row(0));
        for(String f:List.of("vehicles.csv","vehicle-chunks.csv")){
            var rows=Files.readAllLines(root.resolve(f));
            ok(rows.size()==2&&rows.getFirst().split(",",-1).length==rows.getLast().split(",",-1).length);
            Files.delete(root.resolve(f));
        }
        Files.delete(root);
    }
    public static void main(String[] args)throws Exception{
        for(int step:new int[]{3,5})for(int i=-8192;i<=512;i++){
            float original=i*0.5f,fast=Road.align(original,step);
            while(original<0)original+=step;
            while(fast<0)fast+=step;
            ok(Float.floatToRawIntBits(original)==Float.floatToRawIntBits(fast));
        }
        zones();model();lists();logs();
        System.out.println("2.3 parking 17410, zones 4096, draws 30000, membership 5000, logs, collision 80000 hash="+collisions());
    }
}