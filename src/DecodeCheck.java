package pzlight;
import zombie.core.textures.PNGDecoder;
import java.nio.*;
import java.nio.file.*;
import java.io.*;
import java.security.*;
import java.util.*;
public class DecodeCheck {
    public static void main(String[] args)throws Exception{
        var digest=MessageDigest.getInstance("SHA-256");
        long bytes=0;int[] byType=new int[7];int errors=0;
        var buffer=ByteBuffer.allocateDirect(16<<20);
        for(String name:Files.readAllLines(Path.of(args[0]))){
            try(var stream=new BufferedInputStream(Files.newInputStream(Path.of(name)))){
                stream.mark(32);byte[] header=stream.readNBytes(26);stream.reset();
                int color=header[25]&255;
                if(color>=7||byType[color]>=150)continue;
                var png=new PNGDecoder(stream,false);
                int w=png.getWidth(),h=png.getHeight();
                if(png.isAnimated()||w<32||w>2048||h>2048)continue;
                buffer.clear();
                png.decode(buffer,4*w,h,PNGDecoder.Format.RGBA,PNGDecoder.IDAT);
                if(buffer.position()!=4*w*h)throw new AssertionError("size "+name);
                buffer.flip();bytes+=buffer.remaining();digest.update(buffer);byType[color]++;
            }catch(IOException|RuntimeException ex){errors++;}
        }
        if(bytes==0)throw new AssertionError("no images");
        System.out.println("images="+Arrays.toString(byType)+" bytes="+bytes+" errors="+errors+" sha256="+HexFormat.of().formatHex(digest.digest()));
    }
}
