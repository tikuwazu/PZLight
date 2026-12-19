package pzlight;
import java.lang.classfile.*;
import java.lang.classfile.instruction.*;
import java.lang.constant.*;
import java.lang.instrument.*;
import java.nio.file.*;
import java.security.*;
import java.util.*;
import java.util.zip.*;
import static java.lang.constant.ConstantDescs.*;
import static java.lang.classfile.Opcode.*;

public final class Light implements ClassFileTransformer {
    static final String LUA="se/krka/kahlua/j2se/KahluaTableImpl", R="viewpoint/render/",
        FIT=R+"TargetFit", UP=R+"UpscalePass", SH=R+"ShadowPass", PIPE="viewpoint/platform/Pipeline";
    static final Map<String,String> hashes=Map.of(
        LUA,"1E79DBFF83E85C8863DF63F7847D3A506FDDBAEFA423CB676734751599DB1AEA",
        FIT,"840BC0D975229F9972D9B6CA4F4127B9CF90F299C8B83E21204D44910CE67F5F",
        UP,"47EDC0FA2850C08A90387D67C4E712FBF93D0CFF2EEE439C9D28148D1C8F4021",
        SH,"26DB6F6E4F9679083449AF6D0B920D133A0557332A0D713578DBEA524FE8643C",
        PIPE,"CC46C93F2FE09B33CB9E89CBCABFFEF16D66D9E8478171844E8209FE54C95884");
    static Path log,metrics;
    static Path data(){return metrics==null?log:metrics;}
    static final Set<String> off=new HashSet<>(Arrays.asList(System.getenv().getOrDefault("PZLIGHT_DISABLE","").split(",")));
    static String group(String n){
        if(n.startsWith("viewpoint/"))return "vp";
        if(n.startsWith("astar/"))return "path";
        return switch(n){
            case "zombie/core/textures/TextureID","zombie/iso/IsoCell","zombie/core/VBO/GLVertexBufferObject","zombie/core/SpriteRenderer$RingBuffer" -> "iso";
            case "zombie/characters/ZombieGroup","zombie/ai/ZombieGroupManager" -> "ai";
            case "zombie/iso/IsoMovingObject","zombie/vehicles/VehicleType","zombie/scripting/objects/VehicleScript","zombie/vehicles/QuadranglesIntersection","zombie/core/physics/WorldSimulation","zombie/vehicles/BaseVehicle","zombie/vehicles/VehicleParts","zombie/CollisionManager" -> "physics";
            case "zombie/iso/LightingJNI" -> "light";
            case "zombie/iso/WorldStreamer" -> "jobs";
            case "zombie/core/skinnedmodel/advancedanimation/AnimState","zombie/util/PZXmlUtil","zombie/core/skinnedmodel/model/jassimp/ImportedSkeleton","zombie/core/textures/PNGDecoder","zombie/fileSystem/FileSystemImpl","zombie/core/textures/TextureIDAssetManager" -> "load";
            case Engine.FPS,Engine.SWAP,"zombie/gameStates/MainScreenState","zombie/gameStates/GameLoadingState","zombie/gameStates/IngameState" -> "meter";
            default -> "base";
        };
    }
    final String mode;
    static boolean diagnostic;
    static String backend="java";
    static boolean streamJobs(){return (backend.equals("auto")||backend.equals("fast")||backend.equals("nativevk"))&&!off.contains("jobs")&&!off.contains("base");}
    static volatile boolean distanceReady;
    static boolean memberJobs(){
        return (backend.equals("fast")||backend.equals("auto")||backend.equals("nativevk"))&&Runtime.getRuntime().availableProcessors()>=4&&!off.contains("ai")&&!off.contains("base");
    }
    static boolean enabled(String mode,String n){
        if(off.contains(group(n)))return false;
        if(off.contains("meter")&&(n.equals("zombie/core/textures/TextureID")||n.equals("viewpoint/addons/lua/ExportEnv")))return false;
        if(n.endsWith("/ZombieGroup")&&!memberJobs())return false;
        if(n.endsWith("/GLVertexBufferObject")&&!backend.equals("fast"))return false;
        if(mode.equals("baseline"))return group(n).equals("meter");
        return !mode.equals("cpu")||(!n.equals(SH)&&!n.equals(FIT)&&!n.equals(UP)&&!n.equals("viewpoint/platform/Shaders$Source"));
    }
    Light(String m){ mode=m; }
    static synchronized void note(String s){
        try {
            String line=s+System.lineSeparator();
            Files.writeString(log,line,StandardOpenOption.CREATE,StandardOpenOption.APPEND);
            if(metrics!=null)Files.writeString(metrics,line,StandardOpenOption.CREATE,StandardOpenOption.APPEND);
        }
        catch(Exception ignored){}
    }
    public static void premain(String args, Instrumentation inst){
        try{
            if(!Set.of("cpu","balanced","lite","test","baseline").contains(args)) return;
            if(!args.equals("test") && !ProcessHandle.current().info().command().orElse("").toLowerCase(Locale.ROOT).endsWith("\\projectzomboid64.exe")) return;
            diagnostic=args.equals("test");
            if(diagnostic)args=System.getenv().getOrDefault("PZLIGHT_PROFILE","lite");
            log=Path.of(Light.class.getProtectionDomain().getCodeSource().getLocation().toURI()).resolveSibling(diagnostic?"diagnostic.log":"session.log");
            Files.writeString(log,java.time.LocalDateTime.now()+"  "+args+"  Java "+Runtime.version()+"\n");
            if(!diagnostic){
                String id=System.getenv("PZLIGHT_SESSION");
                if(id!=null&&id.matches("[a-f0-9]{32}"))try{
                    Path dir=Files.createDirectories(log.resolveSibling("runs")).resolve(id);
                    Files.createDirectory(dir);
                    metrics=dir.resolve("session.log");
                    Files.copy(log,metrics);
                }catch(Exception ex){metrics=null;note("archive unavailable "+ex);}
            }
            note("session "+System.getenv("PZLIGHT_SESSION")+" "+args+" "+ProcessHandle.current().pid());
            note("disabled groups "+off);
            if(!args.equals("baseline")){
                backend=System.getenv().getOrDefault("PZLIGHT_BACKEND","java");
                if(off.contains("iso")&&backend.equals("zink"))backend="compat";
                if(!diagnostic&&!off.contains("load")){LoadIndex.open(log.resolveSibling("load-v17.idx"));AnimCache.start(log.resolveSibling("anim-v20.idx"));}
                Kernels.init(log.getParent(),backend,diagnostic);
                GlStream.automatic=backend.equals("auto")||backend.equals("nativevk");
                if(backend.equals("nativevk")&&!off.contains("iso")&&!off.contains("vp")){
                    try{
                        ViewBridge.init(log.getParent());
                        if(diagnostic){
                            var entry=Light.class.getClassLoader().getResource(PIPE+".class");
                            if(entry==null||!(entry.openConnection() instanceof java.net.JarURLConnection jar)||
                               !ViewBridge.supported(Path.of(jar.getJarFileURL().toURI()) ))
                                throw new IllegalStateException("Viewpoint version");
                            note("ISO Vulkan pack verified");
                        }
                    }catch(Throwable ex){ViewBridge.prepared=false;note("ISO Vulkan fallback "+ex);}
                }
            }
            var targets=new TreeSet<>(Engine.hashes.keySet());
            targets.addAll(List.of(LUA,FIT,UP,SH));
            for(String n:targets)if(enabled(args,n))note("target "+group(n)+" "+n);
            note("StringDeduplication flag "+java.lang.management.ManagementFactory.getRuntimeMXBean().getInputArguments().contains("-XX:+UseStringDeduplication"));
            Shaders.lite=args.equals("lite");Engine.hashes.size(); if(!diagnostic){Meter.start(args); Swap.start(args); if(!off.contains("meter"))Profile.start(args);} inst.addTransformer(new Light(args));
        }catch(Throwable t){note("disabled "+t);}
    }
    static boolean matches(String n,byte[] data)throws Exception{
        String hash=HexFormat.of().withUpperCase().formatHex(MessageDigest.getInstance("SHA-256").digest(data));
        return hash.equals(hashes.getOrDefault(n,Engine.hashes.get(n)))||hash.equals(Engine.build27379912.get(n));
    }
    // Check all cooperating render classes in the same archive before changing any of them.
    static boolean knownPack(ProtectionDomain pd)throws Exception{
        try(var zip=new ZipFile(Path.of(pd.getCodeSource().getLocation().toURI()).toFile())){
            for(String n:List.of(PIPE,FIT,UP,SH)){
                var e=zip.getEntry(n+".class");
                if(e==null || e.getSize()>2000000 || !matches(n,zip.getInputStream(e).readAllBytes())) return false;
            }
            return true;
        }
    }
    public byte[] transform(ClassLoader l,String n,Class<?> old,ProtectionDomain pd,byte[] data){
        if(backend.equals("nativevk")&&!diagnostic&&ViewBridge.prepared&&PIPE.equals(n)&&l!=null){
            try{
                if(matches(n,data)&&ViewBridge.supported(Path.of(pd.getCodeSource().getLocation().toURI()) )){
                    ViewBridge.loader=l;note("ISO Vulkan Viewpoint loader observed");
                }
            }catch(Exception ex){note("ISO Vulkan fallback "+ex);}
        }
        if(n==null||(!Engine.hashes.containsKey(n)&&!hashes.containsKey(n)))return null;
        if(!enabled(mode,n))return null;
        
        if(Engine.hashes.containsKey(n)){
            try{return Engine.patch(n,l,data);}catch(Throwable ex){note("skip "+n+" "+ex);return null;}
        }
        if(!hashes.containsKey(n) || n.equals(PIPE) || (mode.equals("cpu")&&!n.equals(LUA)))return null;
        try{
            if(!matches(n,data)||(!n.equals(LUA)&&!knownPack(pd))){note("skip "+n+" (version or mod)");return null;}
            var cf=ClassFile.of(ClassFile.ClassHierarchyResolverOption.of(ClassHierarchyResolver.ofResourceParsing(l).cached()));
            int[] count={0};
            byte[] out;
            if(n.equals(LUA)){
                // Keep debugger, null key and reload handling ahead of the map lookup.
                out=cf.transformClass(cf.parse(data),ClassTransform.transformingMethodBodies(
                    m->m.methodName().equalsString("rawget")&&m.methodType().equalsString("(Ljava/lang/Object;)Ljava/lang/Object;"),
                    (b,e)->{
                        if(e instanceof FieldInstruction f && f.opcode()==GETFIELD && f.name().equalsString("delegate") && count[0]++==0){
                            b.with(f).aload(1).aload(0).getfield(ClassDesc.ofInternalName(LUA),"metatable",ClassDesc.of("se.krka.kahlua.vm.KahluaTable"))
                             .invokestatic(ClassDesc.of("pzlight.LuaOps"),"lookup",MethodTypeDesc.ofDescriptor("(Ljava/util/Map;Ljava/lang/Object;Lse/krka/kahlua/vm/KahluaTable;)Ljava/lang/Object;")).areturn();
                            return;
                        }
                        b.with(e);
                    }));
                if(count[0]!=2)throw new IllegalStateException("Lua sites "+count[0]);
            }else{
                boolean shadow=n.equals(SH);
                int cap=shadow?1024:mode.equals("lite")?50:67;
                out=cf.transformClass(cf.parse(data),ClassTransform.transformingMethodBodies((b,e)->{
                    b.with(e);
                    if(e instanceof FieldInstruction f && f.opcode()==GETFIELD && f.owner().asInternalName().equals(PIPE)
                            && f.name().equalsString(shadow?"shadowResolution":"renderScale")){
                        if(shadow&&mode.equals("lite")&&l==Light.class.getClassLoader())b.invokestatic(ClassDesc.of("pzlight.Work"),"shadow",MethodTypeDesc.of(CD_int,CD_int));
                        else b.loadConstant(cap).invokestatic(ClassDesc.of("java.lang.Math"),"min",MethodTypeDesc.of(CD_int,CD_int,CD_int));
                        count[0]++;
                    }
                }));
                if(count[0]!=(shadow?3:n.equals(FIT)?2:1))throw new IllegalStateException("render sites "+count[0]);
            }
            var errors=cf.verify(out);
            if(!errors.isEmpty())throw errors.getFirst();
            note("applied "+n);
            return out;
        }catch(Throwable t){note("skip "+n+" "+t);return null;}
    }
}







