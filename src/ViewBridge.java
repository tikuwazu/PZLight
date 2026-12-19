package pzlight;

import java.lang.foreign.*;
import java.lang.invoke.*;
import java.lang.reflect.*;
import java.nio.*;
import java.nio.file.*;
import static java.lang.foreign.ValueLayout.*;
import static org.lwjgl.opengl.GL11.*;

// No Viewpoint classes are resolved until an already-loaded, recognized Viewpoint
// class has been observed. No lookup or registration of mods from disk.
final class ViewBridge implements AutoCloseable {
    static final String PACK="912C196630A3D881F75AA393A211EE0B70637F5336AAA4CB023CA1338CDDF3FA";
    static boolean supported(Path file)throws Exception{
        return Kernels.match(file,PACK)||Kernels.match(file,"5094C574EC906308DFDAD8FBBA67C63BA7DBBB2364F1647093FA43772082C485");
    }
    static volatile ClassLoader loader;
    static MethodHandle open,record,drop;
    static boolean prepared;
    static void init(Path dir)throws Throwable{
        var path=dir.resolve("VulkanDev/PZIsoVk.dll");
        try(var in=ViewBridge.class.getResourceAsStream("/iso.sha256")){
            if(in==null||!Kernels.match(path,new String(in.readAllBytes(),java.nio.charset.StandardCharsets.US_ASCII).trim()))throw new IllegalArgumentException("ISO DLL hash");
        }
        var lib=SymbolLookup.libraryLookup(path,Arena.global());var l=Linker.nativeLinker();
        open=l.downcallHandle(lib.find("pz_open").orElseThrow(),FunctionDescriptor.of(JAVA_LONG,JAVA_LONG,JAVA_LONG,JAVA_LONG,JAVA_LONG,JAVA_LONG,JAVA_INT,JAVA_INT,JAVA_INT,JAVA_INT,JAVA_INT));
        record=l.downcallHandle(lib.find("pz_record").orElseThrow(),FunctionDescriptor.of(JAVA_INT,JAVA_LONG,JAVA_LONG,ADDRESS,ADDRESS,JAVA_INT));
        drop=l.downcallHandle(lib.find("pz_close").orElseThrow(),FunctionDescriptor.ofVoid(JAVA_LONG));
        prepared=true;Light.note("ISO Vulkan ABI ready");
    }
    static Object field(Object obj,String name)throws Exception{
        Field f=obj.getClass().getDeclaredField(name);f.setAccessible(true);return f.get(obj);
    }
    static long address(Object o)throws Exception{return (long)o.getClass().getMethod("address").invoke(o);}
    static Method method(Class<?> c,String n,Class<?>... types)throws Exception{
        Method m=c.getDeclaredMethod(n,types);m.setAccessible(true);return m;
    }
    static Class<?> vp(String n)throws Exception{
        Class<?> c=Class.forName("viewpoint.upscale."+n,false,loader);
        if(c.getClassLoader()!=loader||!supported(Path.of(c.getProtectionDomain().getCodeSource().getLocation().toURI())))throw new IllegalArgumentException("Viewpoint mismatch");
        return c;
    }
    Object vk,cross,src,dst,images;
    int source,target;
    long pass;
    Method begin,hand,acquire,release,submit,take,idle;
    final VkDraw.Shape shape;
    ViewBridge(VkDraw.Shape shape)throws Throwable{
        this.shape=shape;
        try{
            Class<?> dev=vp("VulkanDevice"),needs=vp("VulkanDevice$Needs"),im=vp("SharedImage"),cr=vp("Crossing");
            Object opts=Proxy.newProxyInstance(loader,new Class<?>[]{needs},(self,m,a)->InvocationHandler.invokeDefault(self,m,a==null?new Object[0]:a));
            begin=method(dev,"begin");idle=method(dev,"idle");
            var cmd=begin.getReturnType();var arr=im.arrayType();
            hand=method(cr,"handOver",arr);take=method(cr,"takeBack",arr);
            acquire=method(cr,"acquire",cmd,arr);release=method(cr,"release",cmd,arr);submit=method(cr,"submit",cmd);
            vk=method(dev,"open",needs).invoke(null,opts);
            var c=cr.getDeclaredConstructor(dev);c.setAccessible(true);cross=c.newInstance(vk);
            var i=im.getDeclaredConstructor(dev,int.class,int.class,int.class,int.class);i.setAccessible(true);
            src=i.newInstance(vk,37,GL_RGBA8,shape.tw(),shape.th());
            dst=i.newInstance(vk,37,GL_RGBA8,shape.w(),shape.h());
            source=(int)field(src,"texture");target=(int)field(dst,"texture");
            images=Array.newInstance(im,2);Array.set(images,0,src);Array.set(images,1,dst);
            long proc=(long)method(dev,"deviceProcAddr").invoke(vk);
            long device=address(field(vk,"device")),mem=address(field(vk,"memory"));
            long color=(long)field(dst,"view"),atlas=(long)field(src,"view");
            pass=(long)open.invokeExact(proc,device,mem,color,atlas,shape.w(),shape.h(),shape.filter(),shape.wrap(),shape.alpha());
            if(pass==0)throw new IllegalStateException("Vulkan pass creation failed");
        }catch(Throwable e){close();throw e;}
    }
    void render(FloatBuffer matrix,ByteBuffer v,int quads)throws Throwable{
        Object cmd=begin.invoke(vk);
        acquire.invoke(cross,cmd,images);
        int rc=(int)record.invokeExact(pass,address(cmd),MemorySegment.ofBuffer(matrix),MemorySegment.ofBuffer(v),quads);
        if(rc!=1)throw new IllegalStateException("record failed");
        release.invoke(cross,cmd,images);
        hand.invoke(cross,images);
        submit.invoke(cross,cmd);
        take.invoke(cross,images);
        // Two upload slots follow Viewpoint's two fenced command buffers.
    }
    public void close(){
        try{if(vk!=null)idle.invoke(vk);}catch(Throwable ignored){return;}
        try{if(pass!=0)drop.invokeExact(pass);}catch(Throwable ignored){}
        pass=0;
        for(Object o:new Object[]{dst,src,cross,vk})if(o instanceof AutoCloseable a)try{a.close();}catch(Exception ignored){}
        dst=src=cross=vk=null;
    }
}
