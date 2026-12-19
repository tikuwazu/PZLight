package pzlight;
import java.nio.*;
import java.util.*;
import zombie.core.textures.TextureDraw;
public class IsoCheck{
    public static void main(String[] args)throws Exception{
        var rng=new Random(3072);var d=new TextureDraw();
        var q=new IsoBatch();
        var f=ByteBuffer.allocateDirect(160).order(ByteOrder.nativeOrder()).asFloatBuffer();
        var s=ByteBuffer.allocateDirect(18).order(ByteOrder.nativeOrder()).asShortBuffer();
        float[][] data=new float[4][8];
        for(int i=0;i<4;i++){
            int j=0;
            for(String field:new String[]{"x","y","u","v","tex1U","tex1V","tex2U","tex2V"}){
                float value=rng.nextFloat();
                TextureDraw.class.getField(field+i).setFloat(d,value);data[i][j++]=value;
            }
        }
        for(int i=0;i<10000;i++){
            d.col0=rng.nextInt();d.col1=rng.nextInt();d.col2=rng.nextInt();d.col3=rng.nextInt();
            d.flipped=(i&1)!=0;d.singleCol=(i&2)!=0;
            f.position(3);s.position(2);int at=rng.nextInt(65536);
            q.pack(d,f,s,at,(i&4)!=0,(i&8)!=0,(i&16)!=0);
            if(f.position()!=39||s.position()!=8)throw new AssertionError("positions");
            for(int k=0;k<4;k++){
                int base=3+k*9;
                for(int j=0;j<8;j++){
                    int vert=(d.flipped&&j==2)?k^1:k;
                    float expected=j<2||(i&(1<<(1+j/2)))!=0?data[vert][j]:0;
                    if(f.get(base+j+(j>=4?1:0))!=expected)throw new AssertionError("uv");
                }
                if(Float.floatToRawIntBits(f.get(base+4))!=d.getColor(k))throw new AssertionError("color");
            }
            int[] pattern=d.getColor(0)==d.getColor(2)?new int[]{0,1,2,0,2,3}:new int[]{1,2,3,1,3,0};
            for(int k=0;k<6;k++)if(s.get(k+2)!=(short)(at+pattern[k]))throw new AssertionError("indices");
        }
        System.out.println("ISO 10000 pass");
    }
}
