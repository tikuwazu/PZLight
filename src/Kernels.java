package pzlight;
import java.nio.*;
import java.nio.file.*;
import java.lang.foreign.*;
import java.lang.invoke.*;
import java.util.*;
import java.security.*;
import static java.lang.foreign.ValueLayout.*;

final class Kernels {
    static volatile boolean active;
    static boolean stream,fastMap,probe;
    static int threshold=128;
    static MethodHandle alpha,nearest,indices,world,route,pose;
    static boolean match(Path p,String sha)throws Exception{
        if(!Files.isRegularFile(p))return false;
        MessageDigest hash=MessageDigest.getInstance("SHA-256");
        try(var in=Files.newInputStream(p)){byte[] b=new byte[65536];int n;while((n=in.read(b))>0)hash.update(b,0,n);}
        return sha.equalsIgnoreCase(HexFormat.of().formatHex(hash.digest()));
    }
    static void init(Path dir,String mode,boolean test){
        if(mode.equals("java")){Light.note("backend Java");return;}
        try{
            Path dll=dir.resolve("PZKernels.dll");
            String sha;
            try(var in=Kernels.class.getResourceAsStream("/kernels.sha256")){
                sha=new String(in.readAllBytes(),java.nio.charset.StandardCharsets.US_ASCII).trim();
            }
            if(!match(dll,sha))throw new IllegalStateException("DLL absent or hash mismatch");
            var lib=SymbolLookup.libraryLookup(dll,Arena.global());
            var link=Linker.nativeLinker();
            int version=(int)link.downcallHandle(lib.find("pz_version").orElseThrow(),FunctionDescriptor.of(JAVA_INT)).invokeExact();
            if(version!=1201&&version!=1202)throw new IllegalStateException("ABI");
            alpha=link.downcallHandle(lib.find("pz_alpha").orElseThrow(),FunctionDescriptor.of(JAVA_INT,ADDRESS,JAVA_LONG));
            nearest=link.downcallHandle(lib.find("pz_nearest").orElseThrow(),FunctionDescriptor.of(JAVA_INT,ADDRESS,JAVA_LONG,JAVA_FLOAT,JAVA_FLOAT,JAVA_FLOAT),Linker.Option.critical(true));
            indices=link.downcallHandle(lib.find("pz_indices").orElseThrow(),FunctionDescriptor.of(JAVA_INT,ADDRESS,ADDRESS,JAVA_LONG,JAVA_INT),Linker.Option.critical(true));
            pose=link.downcallHandle(lib.find("pz_pose").orElseThrow(),FunctionDescriptor.of(JAVA_INT,JAVA_FLOAT,JAVA_FLOAT,JAVA_FLOAT,JAVA_FLOAT,JAVA_FLOAT,JAVA_FLOAT,JAVA_FLOAT,JAVA_FLOAT,JAVA_FLOAT,JAVA_FLOAT),Linker.Option.critical(false));
            route=link.downcallHandle(lib.find("pz_route").orElseThrow(),FunctionDescriptor.of(JAVA_INT,ADDRESS,ADDRESS));
            world=link.downcallHandle(lib.find("pz_world").orElseThrow(),FunctionDescriptor.of(JAVA_INT,ADDRESS,ADDRESS,JAVA_LONG,JAVA_FLOAT,JAVA_FLOAT),Linker.Option.critical(true));
            int cores=Runtime.getRuntime().availableProcessors();
            threshold=cores<=4?64:128;
            active=true;
            probe=!test&&!Light.off.contains("iso");
            stream=probe&&mode.equals("fast");
            fastMap=stream;
            Light.note("backend Rust "+(version==1202?"AVX2":"scalar")+" mode="+mode+" cores="+cores+" threshold="+threshold);
            if(mode.equals("zink")){
                Path gl=dir.resolve("zink/opengl32.dll");
                if(!match(gl,"2AE2472A335B400BBC0D16B99981FEACB3A7653EB4ADD6F694AC0E6D6351BBB3")||
                    !match(gl.resolveSibling("libgallium_wgl.dll"),"8F6A0670AAF73604EA0AD8241AF583A4EBC21D8A0C112102FAFE2BF7695EF6C4"))
                    throw new IllegalStateException("Zink files");
                if(test){Light.note("Zink files verified, GPU not initialized");return;}
                if(System.getProperty("org.lwjgl.opengl.libname")!=null||!"zink".equals(System.getenv("GALLIUM_DRIVER")))throw new IllegalStateException("GL config");
                try(var arena=Arena.ofConfined()){
                    var path=arena.allocateFrom(gl.toString(),java.nio.charset.StandardCharsets.UTF_16LE);
                    int rc=(int)link.downcallHandle(lib.find("pz_zink").orElseThrow(),FunctionDescriptor.of(JAVA_INT,ADDRESS)).invokeExact(path);
                    if(rc!=1)throw new IllegalStateException("Zink preload "+rc);
                    System.setProperty("org.lwjgl.opengl.libname",gl.toString());
                    Light.note("Zink loaded, renderer pending");
                }
            }
        }catch(Throwable ex){disable(ex);}
    }
    static void disable(Throwable e){
        active=false;stream=false;fastMap=false;probe=false;Light.note("backend Java fallback "+e);
    }
    static boolean convert(float[] src,float[] dst,int n,float x,float y){
        if(!active||n<1||n>4096||src==dst||src.length<n*4||dst.length<n*3)return false;
        try{return (int)world.invokeExact(MemorySegment.ofArray(src),MemorySegment.ofArray(dst),(long)n,x,y)==1;}
        catch(Throwable ex){disable(ex);return false;}
    }
    static boolean alpha(ByteBuffer buf,int n){
        if(!active||!buf.isDirect()||buf.isReadOnly()||n<1024||n>16777216||buf.limit()<4*n)return false;
        try{
            var data=MemorySegment.ofBuffer(buf.duplicate().position(0));
            return (int)alpha.invokeExact(data,(long)n)==1;
        }catch(Throwable ex){disable(ex);return false;}
    }
    static int scan(float[] xy,int n,float x,float y,float bound){
        if(!active||n<32||n>16384||xy.length<2*n)return -2;
        try{return (int)nearest.invokeExact(MemorySegment.ofArray(xy),(long)n,x,y,bound);}
        catch(Throwable ex){disable(ex);return -2;}
    }
    static boolean expand(byte[] flags,ShortBuffer out,int start,int count,int base){
        if(!active||count<1||count>flags.length||count>16384||start<0||start>out.limit()-6*count||
           !out.isDirect()||out.order()!=ByteOrder.LITTLE_ENDIAN||out.isReadOnly())return false;
        try{
            var dst=MemorySegment.ofBuffer(out.duplicate().position(start)).asSlice(0,count*12L);
            return (int)indices.invokeExact(MemorySegment.ofArray(flags),dst,(long)count,base)==1;
        }catch(Throwable ex){disable(ex);return false;}
    }
}