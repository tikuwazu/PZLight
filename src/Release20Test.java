package pzlight;
import java.nio.*;
import java.nio.file.*;
import java.util.*;
import java.util.zip.*;
import javax.xml.parsers.*;

public class Release20Test {
    static void check(boolean value){if(!value)throw new AssertionError();}
    static void fetch(Path p)throws Exception{
        AnimCache.prefetch(new String[]{"first",p.toString()});
        var j=AnimCache.jobs.get(p);
        check(j!=null);
        for(int i=0;i<500&&j.data==null;i++)Thread.sleep(5);
        check(j.data!=null);
    }
    public static void main(String[] args)throws Exception{
        var a=new LuaOps.Front();
        a.put(String.class,1);check(a.get(String.class).equals(1));
        a.put(String.class,2);check(a.get(String.class).equals(2));
        a.clear();check(a.get(String.class)==null);
        Path root=Files.createTempDirectory("test20"),dir=Files.createDirectory(root.resolve("AnimSets"));
        Path p=dir.resolve("node.xml"),idx=root.resolve("idx");
        Files.write(idx,new byte[]{0,1});
        AnimCache.start(idx);
        var builder=new ThreadLocal<DocumentBuilder>();
        builder.set(DocumentBuilderFactory.newInstance().newDocumentBuilder());
        Files.writeString(p,"<a>ok</a>");
        fetch(p);
        check(AnimCache.open(p.toString(),builder).getTextContent().equals("ok"));
        fetch(p);
        Files.writeString(p,"<a>changed</a>");
        check(AnimCache.open(p.toString(),builder)==null);
        check(AnimCache.path(root.resolve("abc.xml").toString())==null);
        Files.delete(p);Files.delete(idx);Files.delete(dir);Files.delete(root);
        byte[] b=new byte[65000];new Random(9).nextBytes(b);
        var c=new CRC32();c.update(b,17,b.length-17);
        ByteBuffer.wrap(b).putInt(1,253).putInt(5,b.length).putLong(9,c.getValue());
        check(StreamRead.valid(b));
        for(int i=0;i<2;i++){
            StreamRead.verified.set(b.clone());
            b[22]^=(byte)i;
            c.reset();c.update(b,17,b.length-17);
            check(StreamRead.checksum(new CRC32(),b,17,b.length-17)==c.getValue());
        }
        check(StreamRead.reused.get()==1);
        check(Swap.budget(new long[]{16666666,16666667}).startsWith("2,1,50.000,"));
        Random r=new Random(17);
        for(int n:new int[]{511,512,513,1024,4096}){
            IsoBatch q=new IsoBatch();
            ShortBuffer dest=ShortBuffer.allocate(6*n+5);
            q.target=dest;
            var expected=new short[dest.capacity()];
            for(int i=0;i<n;i++){
                boolean flip=r.nextBoolean();
                check(GlStream.collect(q,dest,5+6*i,64000+4*i,flip));
                for(int j=0;j<6;j++)expected[5+i*6+j]=(short)(64000+4*i+((new int[]{0,1,2,0,2,3}[j]+(flip?1:0))%4));
            }
            if(q.plan!=null)for(int i=0;i<500&&q.plan.busy;i++)Thread.sleep(2);
            GlStream.flush(q);check(Arrays.equals(dest.array(),expected));
            if(q.plan!=null){q.flags[0]^=1;check(!q.plan.matches(q));}
        }
        float[][] levels=new float[8][];
        int[] w=new int[8],h=new int[8];
        for(int i=0;i<8;i++){
            w[i]=1025>>i;h[i]=769>>i;
            levels[i]=new float[w[i]*h[i]];
        }
        for(int i=0;i<levels[0].length;i++)levels[0][i]=r.nextFloat();
        Work.reduce(levels,w,h);
        for(int k=1;k<8;k++){
            float[] ref=new float[levels[k].length];
            for(int y=0;y<h[k-1];y++)for(int x=0;x<w[k-1];x++){
                int p0=Math.min(y/2,h[k]-1)*w[k]+Math.min(x/2,w[k]-1);
                ref[p0]=Math.max(ref[p0],levels[k-1][y*w[k-1]+x]);
            }
            check(Arrays.equals(ref,levels[k]));
        }
        System.out.println("2.0 depth rows OK");
        System.out.println("2.0 offline XML, CRC, Java/Lua, mixed topology, frame budget OK");
    }
}
