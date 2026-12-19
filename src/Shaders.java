package pzlight;
import java.util.concurrent.ConcurrentHashMap;
public final class Shaders {
    static volatile boolean lite;
    static final java.util.Set<String> seen=ConcurrentHashMap.newKeySet();
    static void report(String s){if(seen.add(s))Light.note("shader "+s);}
    public static String apply(String src){
        if(!lite||src==null)return src;
        String s=src;
        if(s.contains("float stepAt(float t)")&&s.contains("float(PIPELINE_CLOUD_STEPS)")&&s.contains("DEFAULT_SAMPLES = 30.0;")&&s.contains("transmittance < 0.01")){
            s=s.replace("DEFAULT_SAMPLES = 30.0;","DEFAULT_SAMPLES = 39.0;")
               .replace("transmittance < 0.01","transmittance < 0.02");
            report("cloud stride x1.30");
        }
        if(s.contains("INK_RING[i] * radius * texel")&&s.contains("clamp(steps - 1.0, 0.0, 1.0)")&&s.contains("float ink = 0.0, steps = 0.0;")){
            s=s.replace("vec2 q = uv + INK_RING[i] * radius * texel;","if (steps >= 2.0 && creases <= 1.0) break; vec2 q = uv + INK_RING[i] * radius * texel;")
               .replace("float qMaterial = texture(uAlbedo, q).a;","if (creases <= 0.0 || off >= INK_STEP || water) continue; float qMaterial = texture(uAlbedo, q).a;");
            if(!s.equals(src))report("ink saturated fragments");
        }
        return s;
    }
}
