package pzlight;
import java.nio.*;
import java.util.*;
import zombie.core.textures.TextureDraw;
public class IsoBench{
    static void scalar(TextureDraw d,FloatBuffer f,ShortBuffer s,int c,boolean main,boolean second,boolean third){
        f.put(d.x0);f.put(d.y0);
        if(main){f.put(d.flipped?d.u1:d.u0);f.put(d.v0);}else{f.put(0);f.put(0);}
        f.put(Float.intBitsToFloat(d.getColor(0)));
        if(second){f.put(d.tex1U0);f.put(d.tex1V0);}else{f.put(0);f.put(0);}
        if(third){f.put(d.tex2U0);f.put(d.tex2V0);}else{f.put(0);f.put(0);}
        f.put(d.x1);f.put(d.y1);
        if(main){f.put(d.flipped?d.u0:d.u1);f.put(d.v1);}else{f.put(0);f.put(0);}
        f.put(Float.intBitsToFloat(d.getColor(1)));
        if(second){f.put(d.tex1U1);f.put(d.tex1V1);}else{f.put(0);f.put(0);}
        if(third){f.put(d.tex2U1);f.put(d.tex2V1);}else{f.put(0);f.put(0);}
        f.put(d.x2);f.put(d.y2);
        if(main){f.put(d.flipped?d.u3:d.u2);f.put(d.v2);}else{f.put(0);f.put(0);}
        f.put(Float.intBitsToFloat(d.getColor(2)));
        if(second){f.put(d.tex1U2);f.put(d.tex1V2);}else{f.put(0);f.put(0);}
        if(third){f.put(d.tex2U2);f.put(d.tex2V2);}else{f.put(0);f.put(0);}
        f.put(d.x3);f.put(d.y3);
        if(main){f.put(d.flipped?d.u2:d.u3);f.put(d.v3);}else{f.put(0);f.put(0);}
        f.put(Float.intBitsToFloat(d.getColor(3)));
        if(second){f.put(d.tex1U3);f.put(d.tex1V3);}else{f.put(0);f.put(0);}
        if(third){f.put(d.tex2U3);f.put(d.tex2V3);}else{f.put(0);f.put(0);}
        boolean diag=d.getColor(0)==d.getColor(2);
        int a=diag?c:c+1;
        s.put((short)a);s.put((short)(a+1));s.put((short)(a+2));s.put((short)a);s.put((short)(a+2));s.put((short)(diag?c+3:c));
    }
    static final FloatBuffer f=ByteBuffer.allocateDirect(144*4096).order(ByteOrder.nativeOrder()).asFloatBuffer();
    static final ShortBuffer s=ByteBuffer.allocateDirect(12*4096).order(ByteOrder.nativeOrder()).asShortBuffer();
    static final TextureDraw[] data=new TextureDraw[4096];
    static long run(boolean bulk){
        long start=System.nanoTime();
        for(int k=0;k<160;k++){
            s.clear();f.clear();
            for(int i=0;i<4096;i++){
                TextureDraw d=data[i];
                if(bulk)IsoBatch.local.get().pack(d,f,s,i*4,true,(i&7)==0,(i&31)==0);
                else IsoBatch.local.get().general(d,f,s,i*4,true,(i&7)==0,(i&31)==0);
            }
        }
        long elapsed=System.nanoTime()-start;
        long check=1;
        for(int i=0;i<f.position();i++)check=31*check+Float.floatToRawIntBits(f.get(i));
        for(int i=0;i<s.position();i++)check=31*check+s.get(i);
        System.out.printf(Locale.ROOT,"%s %.2f ns/quad %d%n",bulk?"v07":"v06",elapsed/(160.0*4096),check);
        return check;
    }
    public static void main(String[] args)throws Exception{
        Random r=new Random(380);
        for(int i=0;i<data.length;i++){
            var d=data[i]=new TextureDraw();
            for(var field:TextureDraw.class.getFields())if(field.getType()==float.class&&!java.lang.reflect.Modifier.isStatic(field.getModifiers()))field.setFloat(d,r.nextFloat());
            d.col0=r.nextInt();d.col1=r.nextInt();d.col2=r.nextInt();d.col3=r.nextInt();d.singleCol=i%2==0;d.flipped=i%3==0;
        }
        long base=run(false);
        for(int i=0;i<16;i++)if(run(i%4<2)!=base)throw new AssertionError("output mismatch");
    }
}

