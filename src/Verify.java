package pzlight;
import java.nio.file.*;
import java.lang.classfile.*;
import java.lang.classfile.instruction.*;
public class Verify {
 public static void main(String[] args)throws Exception{
  Light.log=Path.of("verify.log");
  for(String n:Engine.hashes.keySet()){
   var c=Class.forName(n.replace('/','.'),false,Verify.class.getClassLoader());
   var bytes=c.getResourceAsStream("/"+n+".class").readAllBytes();
   for(String mode:new String[]{"cpu","baseline"}){
    var agent=new Light(mode);
    var out=agent.transform(c.getClassLoader(),n,null,c.getProtectionDomain(),bytes);
    if((out==null)!=(!Light.enabled(mode,n)))throw new AssertionError(n);
    var bad=bytes.clone();bad[bad.length-1]^=1;
    if(agent.transform(c.getClassLoader(),n,null,c.getProtectionDomain(),bad)!=null)throw new AssertionError(n);
   }
  }
  for(String mode:new String[]{"cpu","balanced","lite"}) {
   Light agent=new Light(mode);
   for(String n:new String[]{Light.LUA,Light.FIT,Light.UP,Light.SH}){
    var c=Class.forName(n.replace('/','.'),false,Verify.class.getClassLoader());
    var bytes=c.getResourceAsStream("/"+n+".class").readAllBytes();
    var out=agent.transform(c.getClassLoader(),n,null,c.getProtectionDomain(),bytes);
    boolean render=!n.equals(Light.LUA);
    if((out==null)!=(render&&mode.equals("cpu")))throw new AssertionError(n);
    if(out!=null&&render){
     int cap=n.equals(Light.SH)?1024:mode.equals("lite")?50:67;
     int count=0;
     for(var m:ClassFile.of().parse(out).methods())if(m.code().isPresent()){
      var list=m.code().get().elementList();
      for(int i=0;i<list.size()-2;i++)if(list.get(i) instanceof FieldInstruction f && f.owner().asInternalName().equals(Light.PIPE) && f.name().equalsString(n.equals(Light.SH)?"shadowResolution":"renderScale")){
       if(n.equals(Light.SH)&&mode.equals("lite")){if(!(list.get(i+1) instanceof InvokeInstruction v&&v.name().equalsString("shadow")))throw new AssertionError(n);}
       else if(!(list.get(i+1) instanceof ConstantInstruction k && k.constantValue().equals(cap) && list.get(i+2) instanceof InvokeInstruction x && x.name().equalsString("min")))throw new AssertionError(n);
       count++;
      }
     }
     if(count!=(n.equals(Light.SH)?3:n.equals(Light.FIT)?2:1))throw new AssertionError(n);
    }
    bytes[bytes.length-1]^=1;
    if(agent.transform(c.getClassLoader(),n,null,c.getProtectionDomain(),bytes)!=null)throw new AssertionError("hash");
   }
   System.out.println(mode+" OK");
  }
 }
}



