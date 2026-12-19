package pzlight;
import java.nio.*;
import java.nio.file.*;
import java.util.*;
import astar.*;
public final class Release13Test{
    static void ok(boolean v){if(!v)throw new AssertionError();}
    static void nativeTests()throws Exception{
        Light.log=Path.of("native13.log").toAbsolutePath();
        Light.backend="fast";Kernels.init(Light.log.getParent(),"fast",true);
        ok(Kernels.active);
        var r=new Random(1900);
        for(int count:new int[]{1,3,4,7,8,32,127,256,4095,4096,16384}){
            var s=ByteBuffer.allocateDirect(12*count+8).order(ByteOrder.nativeOrder()).asShortBuffer();
            byte[] flags=new byte[count];
            for(int rep=0;rep<16;rep++){
                for(int i=0;i<count;i++)flags[i]=(byte)(i<4?(rep>>(i&3))&1:r.nextInt(2));
                int base=rep==15?65535:r.nextInt(65536);
                ok(Kernels.expand(flags,s,1,count,base));
                int[] corners={0,1,2,0,2,3};
                for(int i=0;i<count;i++)for(int j=0;j<6;j++)ok(s.get(1+i*6+j)==(short)(base+4*i+((corners[j]+flags[i])&3)));
                ok(s.get(0)==0&&s.get(count*6+1)==0);
            }
        }
        System.out.println("SSE2 indices pass");
        for(int pass=0;pass<50;pass++){
            float[] a=new float[4*4096],b=new float[3*4096];
            for(int i=0;i<a.length;i++)a[i]=Float.intBitsToFloat(r.nextInt());
            float x=r.nextFloat()*1024,y=r.nextFloat()*1024;
            ok(Kernels.convert(a,b,4096,x,y));
            for(int i=0;i<4096;i++){
                ok(Float.compare(b[3*i],(a[4*i+1]+x)+.18f)==0);
                ok(Float.compare(b[3*i+1],a[4*i+3]+y)==0);
                ok(Float.compare(b[3*i+2],Math.max(0f,a[4*i+2]/3f/.8164967f))==0);
            }
        }
        System.out.println("204800 world rows pass");
        Path dir=Files.createTempDirectory(Path.of("."),"mock-chunks").resolve("map");
        Files.createDirectories(dir.resolve("-4"));
        Path file=dir.resolve("-4/72.bin");
        byte[] bytes=new byte[320000];r.nextBytes(bytes);Files.write(file,bytes);
        StreamRead.observe(file.toFile(),-4,72);StreamRead.schedule(-4,72);
        StreamRead.pool.shutdown();ok(StreamRead.pool.awaitTermination(10,java.util.concurrent.TimeUnit.SECONDS));
        ok(StreamRead.warmed.get()==1&&Arrays.equals(bytes,Files.readAllBytes(file)));
        System.out.println("mock read-ahead pass");
    }
    public static void main(String[] args)throws Exception{
        if(args.length==0){nativeTests();return;}
        var rng=new Random(13);
        long digest=0;
        for(int j=0;j<200;j++){
            var a=new AStar();a.setMaxSteps(j%3==0?j%20:-1);
            var nodes=new DeepTest.N[60];
            for(int i=0;i<60;i++)nodes[i]=new DeepTest.N(i);
            for(int i=0;i<59;i++){
                if(j%4!=0)nodes[i].next.add(nodes[i+1]);
                for(int z=0;z<4;z++)nodes[i].next.add(nodes[rng.nextInt(59)]);
            }
            ArrayList<ISearchNode> result;
            try{result=a.shortestPath(nodes[0],n->n==nodes[59]);}
            catch(NoSuchElementException expected){ok(j%3==0&&j%20==0);digest=digest*31-1;continue;}
            digest=digest*31+a.numSearchSteps();
            if(a.bestNodeAfterSearch()!=null)digest=digest*31+((DeepTest.N)a.bestNodeAfterSearch()).id;
            if(result!=null)for(var n:result)digest=digest*31+((DeepTest.N)n).id;
        }
        var ex=new IllegalArgumentException("expected");
        try{new AStar().search(new DeepTest.N(2),n->{throw ex;});throw new AssertionError();}
        catch(IllegalArgumentException e){ok(e==ex);}
        System.out.println(digest);
    }
}