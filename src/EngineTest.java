package pzlight;
import java.util.*;
import zombie.iso.*;
import java.util.function.IntFunction;
public class EngineTest {
    static volatile long sink;
    static void require(boolean b){if(!b)throw new AssertionError();}
    static void measure(String name,IntFunction<String> fn){
        double[] t=new double[7];
        for(int j=-5;j<7;j++){
            long start=System.nanoTime(),sum=0;
            for(int i=0;i<100000;i++)sum+=fn.apply(i&63).hashCode();
            sink=sum;if(j>=0)t[j]=(System.nanoTime()-start)/100000.;
        }
        Arrays.sort(t);System.out.printf(Locale.ROOT,"%s %.2f ns  %d%n",name,t[3],sink);
    }
    public static void main(String[] args)throws Exception{
        Random r=new Random(26012);
        long hash=1;
        String chars="Aab- _'_..x\\\r\n\u0085\u2028\u2029あßİ";
        for(int i=0;i<10000;i++){
            var b=new StringBuilder();
            for(int j=0;j<(i%48);j++)b.append(chars.charAt(r.nextInt(chars.length())));
            String s=b.toString();
            for(String[] pair:new String[][]{{"(.*)_",""},{"\\\\","/"},{" ","_"},{"-","_"},{"'",""},{"\\.",""},{"\\$this","A"}})
                require(s.replaceAll(pair[0],pair[1]).equals(Fast.replace(s,pair[0],pair[1])));
            for(String re:new String[]{"\\s+","[{}]"})require(Arrays.equals(s.split(re),Fast.split(s,re)));
            for(Locale l:List.of(Locale.ROOT,Locale.JAPAN,Locale.forLanguageTag("tr")))require(Fast.lower(s,l).equals(s.toLowerCase(l)));
            s=s+"rtrafficrtraffic";
            require(s.replaceFirst("rtraffic","traffic").equals(Fast.first(s,"rtraffic","traffic")));
        }
        for(int i=0;i<100000;i++){
            float x=r.nextFloat()*10000,y=r.nextFloat()*10000,a=r.nextFloat()*7;
            Vector2 v=new Vector2(x,y);v.rotate(a);
            for(float f:new float[]{v.x,v.y,v.distanceTo(new Vector2(y,x)),IsoUtils.DistanceTo(x,y,y,x),IsoUtils.DistanceTo2D(x,y,y,x),IsoUtils.DistanceTo(x,y,a,y,x,a),IsoUtils.DistanceToSquared(x,y,a,y,x,a),IsoUtils.DistanceToSquared(x,y,y,x)})
                hash=hash*31+Float.floatToIntBits(f);
            require((i>>3)==i/8 && (i&7)==i%8);
        }
        System.out.println("geometry="+hash);
        require(Meter.summary(new long[]{10000000,20000000,30000000,60000000}).equals("4,33.33,20.000,60.000,60.000,60.000,1"));
        String[] paths=new String[64],tiles=new String[64];
        for(int i=0;i<64;i++){paths[i]="media\\textures\\Building_"+i+".png";tiles[i]="walls_exterior_wood_"+i;}
        measure("path-original",i->paths[i].replaceAll("\\\\","/"));
        measure("path-fast",i->Fast.replace(paths[i],"\\\\","/"));
        measure("tile-original",i->tiles[i].replaceAll("(.*)_",""));
        measure("tile-fast",i->Fast.replace(tiles[i],"(.*)_",""));
        measure("lower-original",i->paths[i].toLowerCase(Locale.ROOT));
        measure("lower-fast",i->Fast.lower(paths[i],Locale.ROOT));
    }
}
