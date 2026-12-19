package pzlight;
import java.io.*;
import java.nio.*;
import java.nio.file.*;
import java.nio.file.attribute.*;
import java.util.*;
import java.util.zip.CRC32;
import java.util.concurrent.TimeUnit;
import zombie.core.physics.Transform;

public final class Release14Test {
    static void check(boolean v){if(!v)throw new AssertionError();}
    static void render(Path game)throws Exception{
        var dir=game.resolve("media/shaders");
        check(VkDraw.VS.equals(VkDraw.fingerprint(Files.readString(dir.resolve("default.vert")))));
        check(VkDraw.FS.equals(VkDraw.fingerprint(Files.readString(dir.resolve("default.frag")))));
        check(!VkDraw.FS.equals(VkDraw.fingerprint(Files.readString(dir.resolve("default.frag"))+"x")));
        check(VkDraw.range(4,4,516,768,5123,12));check(!VkDraw.range(4,4,516,768,5123,0));
        var verts=ByteBuffer.allocate(128*144).order(ByteOrder.nativeOrder());
        var idx=ByteBuffer.allocateDirect(128*12).order(ByteOrder.nativeOrder());
        byte[] flags=new byte[128];new Random(471).nextBytes(flags);
        for(int i=0;i<128;i++){flags[i]&=1;verts.putInt(i*144+16,flags[i]);}
        check(Kernels.expand(flags,idx.asShortBuffer(),0,128,4));
        check(VkDraw.geometry(verts,idx,4,128));
        idx.putShort(44,(short)333);check(!VkDraw.geometry(verts,idx,4,128));
        var g=new VkDraw.Gate();
        var a=ByteBuffer.wrap(new byte[4]);var b=ByteBuffer.wrap(new byte[]{0,0,0,1});
        g.compare(a,a,a);g.compare(a,b,b);g.compare(a,b,b);check(!g.qualified());
        g.compare(a,b,b);check(g.qualified());g.compare(a,b,a);check(g.failed&&!g.qualified());
        System.out.println("ISO shader, state range, topology and qualification gate pass");
    }
    static byte[] data(int len,int seed){
        var a=new byte[len];new Random(seed).nextBytes(a);
        var crc=new CRC32();crc.update(a,17,len-17);
        ByteBuffer.wrap(a).position(1).putInt(253).putInt(len).putLong(crc.getValue());
        return a;
    }
    static void enqueue(Path p)throws Exception{
        StreamRead.observe(p.toFile(),-4,12);
        StreamRead.schedule(-4,12);
        var deadline=System.nanoTime()+TimeUnit.SECONDS.toNanos(3);
        while(System.nanoTime()<deadline){
            var q=StreamRead.cache.get(p);
            if(q==null||q.snapshot!=null)return;
            Thread.sleep(1);
        }
        throw new AssertionError("pipeline stalled");
    }
    static void read(Path p,byte[] expected,boolean hit)throws Exception{
        long before=StreamRead.hits.get();
        try(var in=new FileInputStream(p.toFile())){
            byte[] result=new byte[expected.length];
            check(StreamRead.read(in,result,p.toFile())==expected.length);
            check(Arrays.equals(result,expected));
            check(before+(hit?1:0)==StreamRead.hits.get());
        }
    }
    static void chunks()throws Exception{
        var base=Files.createTempDirectory(Path.of(".").toAbsolutePath().normalize(),"mock14");
        var p=Files.createDirectories(base.resolve("map/-4")).resolve("12.bin");
        byte[] a=data(328000,1),b=data(a.length,2);
        Files.write(p,a);enqueue(p);
        var attrs=StreamRead.stat(p);
        System.out.println("key available="+(attrs.fileKey()!=null)+" stamp stable="+StreamRead.same(attrs,StreamRead.stat(p))+" crc="+StreamRead.valid(a));
        read(p,a,true);read(p,a,false);
        var time=Files.getLastModifiedTime(p);enqueue(p);Files.write(p,b);Files.setLastModifiedTime(p,time);read(p,b,false);
        enqueue(p);StreamRead.invalidate(-4,12);read(p,b,false);
        enqueue(p);StreamRead.reset();read(p,b,false);
        b[123]^=1;Files.write(p,b);enqueue(p);read(p,b,false);
        byte[] huge=data(1048577,3);Files.write(p,huge);enqueue(p);read(p,huge,false);
        StreamRead.pool.shutdown();check(StreamRead.pool.awaitTermination(4,TimeUnit.SECONDS));
        System.out.println("async chunks: hit, miss, replacement, write, reset, invalid CRC, oversize pass");
    }
    static void physics(){
        Random r=new Random(88);Transform a=new Transform(),b=new Transform();
        for(int i=0;i<100000;i++){
            a.origin.y=i%2==0?Float.intBitsToFloat(r.nextInt()):0;
            b.origin.y=i%4==0?a.origin.y:0;
            a.origin.x=r.nextFloat();b.origin.x=a.origin.x+.012f*r.nextFloat();
            b.basis.rotationY(.002f*r.nextFloat());
            boolean expect=Math.abs(a.origin.x-b.origin.x)>.01f||(int)a.origin.y!=(int)b.origin.y||
                Math.abs(a.basis.m20()-b.basis.m20())>.001f||Math.abs(a.basis.m22()-b.basis.m22())>.001f;
            check(Physics.moved(a,b)==expect&&Kernels.active);
        }
        System.out.println("Rust transform 100000 pass");
    }
    public static void main(String[] args)throws Throwable{
        Light.log=Path.of("offline14.log").toAbsolutePath();Light.backend="fast";
        Kernels.init(Light.log.getParent(),"fast",true);check(Kernels.active);
        render(Path.of(args[0]));chunks();physics();
        if(args.length>1){
            var loader=Release14Test.class.getClassLoader();
            ViewBridge.loader=loader;
            var pipe="viewpoint/platform/Pipeline";
            try(var in=loader.getResourceAsStream(pipe+".class")){check(Light.matches(pipe,in.readAllBytes()));}
            var dev=ViewBridge.vp("VulkanDevice");var im=ViewBridge.vp("SharedImage");var cr=ViewBridge.vp("Crossing");
            var cmd=ViewBridge.method(dev,"begin").getReturnType();
            ViewBridge.method(dev,"open",ViewBridge.vp("VulkanDevice$Needs"));
            for(var n:List.of("handOver","takeBack"))ViewBridge.method(cr,n,im.arrayType());
            for(var n:List.of("acquire","release"))ViewBridge.method(cr,n,cmd,im.arrayType());
            ViewBridge.method(cr,"submit",cmd);
            ViewBridge.method(dev,"deviceProcAddr");ViewBridge.method(dev,"idle");
            im.getDeclaredConstructor(dev,int.class,int.class,int.class,int.class);
            cr.getDeclaredConstructor(dev);
            for(var n:List.of("device","memory"))dev.getDeclaredField(n).getType().getMethod("address");
            cmd.getMethod("address");
            System.out.println("Viewpoint static interfaces pass (no initialization)");
        }
    }
}