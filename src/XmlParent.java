package pzlight;
import java.nio.file.*;
import zombie.ZomboidFileSystem;
public final class XmlParent {
    static final String ACTION="media/AnimSets/player-vehicle/actions/";
    static boolean known(String name){
        return "AttachItem_BackBMW0.xml".equals(name)||"Eat1HandBWM0.xml".equals(name)||"default-fallback.xml".equals(name);
    }
    static String select(String original,String name,String candidate){
        if(!known(name)||candidate==null||original==null)return original;
        Path local=Path.of(original).normalize(),dep=Path.of(candidate).normalize();
        if(!local.isAbsolute()||!dep.isAbsolute()||
           !local.endsWith("3854050606/mods/MotorcyclesOf93ISO/common/"+ACTION+name)||
           !(dep.endsWith("3404737883/mods/AutotsarMotorClub/common/"+ACTION+name)||
             dep.endsWith("3404737883/mods/AutotsarMotorClub/"+ACTION+name))||
           !Files.notExists(local,LinkOption.NOFOLLOW_LINKS)||!Files.isRegularFile(dep,LinkOption.NOFOLLOW_LINKS))return original;
        return candidate;
    }
    public static String resolve(String original,String name){
        if(!known(name)||original==null||!original.contains("MotorcyclesOf93ISO"))return original;
        try{
            String candidate=ZomboidFileSystem.instance.getAbsolutePath(ACTION+name);
            String result=select(original,name,candidate);
            if(result!=original)Profile.note("XML parent from active AutotsarMotorClub "+name);
            return result;
        }catch(RuntimeException|LinkageError ignored){return original;}
    }
}
