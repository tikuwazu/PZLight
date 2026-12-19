package pzlight;
import java.nio.*;
import java.security.MessageDigest;
import java.util.HexFormat;
import zombie.core.textures.TextureDraw;

public final class IsoBatch {
    static final ThreadLocal<IsoBatch> local=ThreadLocal.withInitial(IsoBatch::new);


    // Keep the game's scratch rectangle up to date. No visibility state survives a call.
    public static void bounds(java.awt.Rectangle r,int x,int y,int w,int h){
        if(r.getClass()!=java.awt.Rectangle.class||r.x!=x||r.y!=y||r.width!=w||r.height!=h)r.setBounds(x,y,w,h);
    }
    public static boolean inside(java.awt.Rectangle r,int x,int y){
        if(r.getClass()!=java.awt.Rectangle.class)return r.contains(x,y);
        return x>=r.x&&y>=r.y&&(long)x-r.x<r.width&&(long)y-r.y<r.height;
    }
    GlStream.Plan plan;
    boolean alternate,allAlternate;
    long copies;
    ShortBuffer target;
    int pending,start,base,lastQuads,firstFlip,lastFlip;
    final byte[] flags=new byte[4096];
    static boolean supported(ClassLoader l){
        return known(l,"zombie/core/textures/TextureDraw","D602006055D324763E2278416DFEF6CA3787B91C070D2EF4C420A950F6D81FB0")
            && known(l,"zombie/core/Styles/AlphaOp","4FEBD400F12EA0FAB39F38CEE856DDF954CEB8D121A3706A2D5A4F1414EED229");
    }
    static boolean known(ClassLoader l,String n,String sha){
        try(var stream=l.getResourceAsStream(n+".class")){
            return HexFormat.of().withUpperCase().formatHex(MessageDigest.getInstance("SHA-256").digest(stream.readAllBytes())).equals(sha);
        }catch(Exception ex){return false;}
    }
    public static boolean write(TextureDraw d,Object op,FloatBuffer f,ShortBuffer s,int cursor){
        if(op==null||f==null||s==null||f.remaining()<36||s.remaining()<6||f.isReadOnly()||s.isReadOnly())return false;
        IsoBatch state=local.get();
        state.pack(d,f,s,cursor,d.tex!=null,d.tex1!=null,d.tex2!=null);
        if(++state.copies==4096)Profile.note("ISO batch active 4096 quads");
        return true;
    }
    // Same nine floats per vertex and the same diagonal as the original renderer.
    void pack(TextureDraw d,FloatBuffer f,ShortBuffer s,int cursor,boolean main,boolean second,boolean third){
        if(main&&!second&&!third){single(d,f,s,cursor);return;}
        general(d,f,s,cursor,main,second,third);
    }
    // Write in vertex order so a single-texture sprite has no auxiliary UV loads.
    private void single(TextureDraw d,FloatBuffer f,ShortBuffer s,int cursor){
        int p=f.position(),q=s.position();
        int c0=d.getColor(0),c1=d.getColor(1),c2=d.getColor(2),c3=d.getColor(3);
        boolean flip=d.flipped;
        f.put(p+0,d.x0).put(p+1,d.y0).put(p+2,flip?d.u1:d.u0).put(p+3,d.v0).put(p+4,Float.intBitsToFloat(c0));
        f.put(p+5,0).put(p+6,0).put(p+7,0).put(p+8,0);
        f.put(p+9,d.x1).put(p+10,d.y1).put(p+11,flip?d.u0:d.u1).put(p+12,d.v1).put(p+13,Float.intBitsToFloat(c1));
        f.put(p+14,0).put(p+15,0).put(p+16,0).put(p+17,0);
        f.put(p+18,d.x2).put(p+19,d.y2).put(p+20,flip?d.u3:d.u2).put(p+21,d.v2).put(p+22,Float.intBitsToFloat(c2));
        f.put(p+23,0).put(p+24,0).put(p+25,0).put(p+26,0);
        f.put(p+27,d.x3).put(p+28,d.y3).put(p+29,flip?d.u2:d.u3).put(p+30,d.v3).put(p+31,Float.intBitsToFloat(c3));
        f.put(p+32,0).put(p+33,0).put(p+34,0).put(p+35,0);
        finish(f,s,p,q,cursor,c0,c2);
    }
    void general(TextureDraw d,FloatBuffer f,ShortBuffer s,int cursor,boolean main,boolean second,boolean third){
        int p=f.position(),q=s.position();
        int c0=d.getColor(0),c1=d.getColor(1),c2=d.getColor(2),c3=d.getColor(3);
        f.put(p+0,d.x0);f.put(p+1,d.y0);f.put(p+9,d.x1);f.put(p+10,d.y1);f.put(p+18,d.x2);f.put(p+19,d.y2);f.put(p+27,d.x3);f.put(p+28,d.y3);
        boolean flip=d.flipped;
        f.put(p+2,main?(flip?d.u1:d.u0):0);f.put(p+3,main?d.v0:0);
        f.put(p+11,main?(flip?d.u0:d.u1):0);f.put(p+12,main?d.v1:0);
        f.put(p+20,main?(flip?d.u3:d.u2):0);f.put(p+21,main?d.v2:0);
        f.put(p+29,main?(flip?d.u2:d.u3):0);f.put(p+30,main?d.v3:0);
        f.put(p+4,Float.intBitsToFloat(c0));f.put(p+13,Float.intBitsToFloat(c1));f.put(p+22,Float.intBitsToFloat(c2));f.put(p+31,Float.intBitsToFloat(c3));
        f.put(p+5,second?d.tex1U0:0);f.put(p+6,second?d.tex1V0:0);f.put(p+14,second?d.tex1U1:0);f.put(p+15,second?d.tex1V1:0);
        f.put(p+23,second?d.tex1U2:0);f.put(p+24,second?d.tex1V2:0);f.put(p+32,second?d.tex1U3:0);f.put(p+33,second?d.tex1V3:0);
        f.put(p+7,third?d.tex2U0:0);f.put(p+8,third?d.tex2V0:0);f.put(p+16,third?d.tex2U1:0);f.put(p+17,third?d.tex2V1:0);
        f.put(p+25,third?d.tex2U2:0);f.put(p+26,third?d.tex2V2:0);f.put(p+34,third?d.tex2U3:0);f.put(p+35,third?d.tex2V3:0);
        finish(f,s,p,q,cursor,c0,c2);
    }
    private void finish(FloatBuffer f,ShortBuffer s,int p,int q,int cursor,int c0,int c2){
        if(target!=null&&GlStream.collect(this,s,q,cursor,c0!=c2)){
            f.position(p+36);s.position(q+6);return;
        }
        int start=cursor+(c0==c2?0:1);
        s.put(q,(short)start);s.put(q+1,(short)(start+1));s.put(q+3,(short)start);
        s.put(q+2,(short)(start+2));s.put(q+4,(short)(start+2));s.put(q+5,(short)(c0==c2?cursor+3:cursor));
        f.position(p+36);s.position(q+6);
    }
}

