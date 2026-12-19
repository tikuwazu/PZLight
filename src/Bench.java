import se.krka.kahlua.j2se.KahluaTableImpl;
import java.util.*;
public class Bench {
 static volatile long sink;
 public static void main(String[] args)throws Exception{
   for(String s:List.of("TargetFit","UpscalePass","ShadowPass"))Class.forName("viewpoint.render."+s,false,Bench.class.getClassLoader());
   var t=new KahluaTableImpl(new LinkedHashMap<>());
   var m=new KahluaTableImpl(new HashMap<>());
   m.delegate.put("x",123);m.delegate.put("y",567);t.delegate.put("y",null);
   if(t.rawget(null)!=null||t.rawget("x")!=null)throw new Error();
   t.setMetatable(m);
   if(t.rawget("y")!=null||!t.rawget("x").equals(123))throw new Error();
   t.setMetatable(null);
   var keys=new String[4096];
   for(int i=0;i<keys.length;i++){keys[i]="key"+i;t.delegate.put(keys[i],i);}
   var a=new double[9];
   for(int j=-6;j<a.length;j++){
     long sum=0,start=System.nanoTime();
     for(int i=0;i<4000000;i++)sum+=(Integer)t.rawget(keys[(i*1531)&4095]);
     sink=sum;if(j>=0)a[j]=(System.nanoTime()-start)/4e6;
   }
   Arrays.sort(a);System.out.println("ns/get "+a[4]+" checksum "+sink);
 }
}
