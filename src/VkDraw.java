package pzlight;
import java.nio.*;
import java.util.*;
import java.security.*;
import static org.lwjgl.opengl.GL45.*;
import org.lwjgl.opengl.GL;

// The original GL call stays available and always runs during image qualification.
public final class VkDraw {
    static final String VS="1A85B57AEFA7D2E874B3504E1401D879113EAAADDBDD6C52D2D2874F758C4FAA";
    static final String FS="1832553B6CC6D7B5B150F007067BDAB1391CBA43DB90D10E4E9B7BCB47F0C9B2";
    record Shape(int w,int h,int tw,int th,int filter,int wrap,int alpha,int program){}
    static final class Gate {
        int passed;
        boolean failed;
        boolean qualified(){return !failed&&passed>=3;}
        void compare(ByteBuffer initial,ByteBuffer gl,ByteBuffer vk){
            if(!gl.equals(vk)){failed=true;return;}
            if(!initial.equals(gl))passed++;
        }
    }
    static boolean disabled,reported;
    static VkDraw state;
    static final int MAX=16384;
    final Object context=GL.getCapabilities();
    final Thread owner=Thread.currentThread();
    final FloatBuffer matrix=direct(68).asFloatBuffer();
    final ByteBuffer vertices=direct(MAX*144),indices=direct(MAX*12),mask=direct(4);
    final int[] viewport=new int[4],attached=new int[2];
    ByteBuffer original,result,other;
    ViewBridge bridge;
    Gate gate=new Gate();
    long last;
    static ByteBuffer direct(int n){return ByteBuffer.allocateDirect(n).order(ByteOrder.nativeOrder());}
    static String fingerprint(String s)throws Exception{
        String t=s.replaceAll("//[^\\r\\n]*","").replaceAll("\\s","");
        return HexFormat.of().withUpperCase().formatHex(MessageDigest.getInstance("SHA-256").digest(t.getBytes(java.nio.charset.StandardCharsets.UTF_8)));
    }
    static boolean known(int program,int[] a)throws Exception{
        if(program==0||glGetProgrami(program,GL_ATTACHED_SHADERS)!=2)return false;
        glGetAttachedShaders(program,(int[])null,a);
        boolean v=false,f=false;
        for(int shader:a){
            String code=fingerprint(glGetShaderSource(shader));
            if(glGetShaderi(shader,GL_SHADER_TYPE)==GL_VERTEX_SHADER)v=VS.equals(code);
            else if(glGetShaderi(shader,GL_SHADER_TYPE)==GL_FRAGMENT_SHADER)f=FS.equals(code);
        }
        return v&&f;
    }
    static boolean range(int mode,int start,int end,int count,int type,long offset){
        return mode==4&&type==5123&&start>=0&&(start&3)==0&&count>=768&&count%6==0&&count<=6*MAX
            &&offset==3L*start&&end==start+count/6*4&&end<=65536;
    }
    static boolean geometry(ByteBuffer v,ByteBuffer s,int start,int n){
        if(n<1||n>MAX||v.remaining()!=144*n||s.remaining()!=12*n)return false;
        for(int i=0;i<n;i++){
            int x=i*144,base=start+4*i,diag=v.getInt(x+16)==v.getInt(x+88)?0:1;
            for(int j=0;j<6;j++){
                int corner=switch(j){case 0,3->0;case 1->1;case 2,4->2;default->3;};
                if(Short.toUnsignedInt(s.getShort(12*i+2*j))!=base+((corner+diag)&3))return false;
            }
        }
        return true;
    }
    static int level(int tex,int p){return glGetTextureLevelParameteri(tex,0,p);}
    static int tex(int t,int p){return glGetTextureParameteri(t,p);}
    static int attr(int index,int param){return glGetVertexAttribi(index,param);}
    static void copy(int a,int b,int w,int h){
        glCopyImageSubData(a,GL_TEXTURE_2D,0,0,0,0,b,GL_TEXTURE_2D,0,0,0,0,w,h,1);
    }
    static void read(int id,ByteBuffer b){glGetTextureImage(id,0,GL_RGBA,GL_UNSIGNED_BYTE,b.clear());}
    static boolean packing(){
        return glGetInteger(GL_PIXEL_PACK_BUFFER_BINDING)==0&&glGetInteger(GL_PACK_ROW_LENGTH)==0&&
            glGetInteger(GL_PACK_SKIP_ROWS)==0&&glGetInteger(GL_PACK_SKIP_PIXELS)==0&&glGetInteger(GL_PACK_ALIGNMENT)<=4;
    }
    boolean drawn;
    boolean attempt(int start,int count,long off)throws Throwable{
        if(GL.getCapabilities()!=context||Thread.currentThread()!=owner||!GL.getCapabilities().OpenGL45)return false;
        int fb=glGetInteger(GL_DRAW_FRAMEBUFFER_BINDING);
        if(fb==0||glGetInteger(GL_DRAW_BUFFER0)!=GL_COLOR_ATTACHMENT0||glGetInteger(GL_DRAW_BUFFER1)!=GL_NONE||
           glIsEnabled(GL_DEPTH_TEST)||glIsEnabled(GL_STENCIL_TEST)||glIsEnabled(GL_SCISSOR_TEST)||
           glIsEnabled(GL_CULL_FACE)||glIsEnabled(GL_FRAMEBUFFER_SRGB)||glIsEnabled(GL_COLOR_LOGIC_OP)||
           glIsEnabled(GL_RASTERIZER_DISCARD)||glIsEnabled(GL_PRIMITIVE_RESTART)||glIsEnabled(GL_PRIMITIVE_RESTART_FIXED_INDEX)||
           glGetInteger(GL_CLIP_ORIGIN)!=GL_LOWER_LEFT||glGetInteger(GL_CLIP_DEPTH_MODE)!=GL_NEGATIVE_ONE_TO_ONE||
           !glIsEnabled(GL_BLEND)||glGetInteger(GL_BLEND_SRC_RGB)!=GL_SRC_ALPHA||glGetInteger(GL_BLEND_DST_RGB)!=GL_ONE_MINUS_SRC_ALPHA||
           glGetInteger(GL_BLEND_DST_ALPHA)!=GL_ONE_MINUS_SRC_ALPHA||glGetInteger(GL_BLEND_EQUATION_RGB)!=GL_FUNC_ADD||
           glGetInteger(GL_BLEND_EQUATION_ALPHA)!=GL_FUNC_ADD||!packing())return false;
        int alpha=glGetInteger(GL_BLEND_SRC_ALPHA);
        if(alpha!=GL_ONE&&alpha!=GL_SRC_ALPHA)return false;
        glGetBooleanv(GL_COLOR_WRITEMASK,mask);
        for(int i=0;i<4;i++)if(mask.get(i)==0)return false;
        int prog=glGetInteger(GL_CURRENT_PROGRAM);
        if(!known(prog,attached))return false;
        int u=glGetUniformLocation(prog,"useTexture"),sam=glGetUniformLocation(prog,"DIFFUSE"),m=glGetUniformLocation(prog,"ModelViewProjection");
        if(u<0||sam<0||m<0||glGetUniformi(prog,u)!=1||glGetUniformi(prog,sam)!=0||glGetIntegeri(GL_SAMPLER_BINDING,0)!=0)return false;
        if(glGetNamedFramebufferAttachmentParameteri(fb,GL_COLOR_ATTACHMENT0,GL_FRAMEBUFFER_ATTACHMENT_OBJECT_TYPE)!=GL_TEXTURE||
           glGetNamedFramebufferAttachmentParameteri(fb,GL_COLOR_ATTACHMENT0,GL_FRAMEBUFFER_ATTACHMENT_TEXTURE_LEVEL)!=0)return false;
        int target=glGetNamedFramebufferAttachmentParameteri(fb,GL_COLOR_ATTACHMENT0,GL_FRAMEBUFFER_ATTACHMENT_OBJECT_NAME);
        int source=glGetIntegeri(GL_TEXTURE_BINDING_2D,0);
        if(source==0||target==source||tex(target,GL_TEXTURE_TARGET)!=GL_TEXTURE_2D||level(source,GL_TEXTURE_INTERNAL_FORMAT)!=GL_RGBA8||
            level(target,GL_TEXTURE_INTERNAL_FORMAT)!=GL_RGBA8||tex(source,GL_TEXTURE_BASE_LEVEL)!=0||tex(target,GL_TEXTURE_BASE_LEVEL)!=0)return false;
        int tm=tex(target,GL_TEXTURE_MIN_FILTER);
        if(tm!=GL_NEAREST&&tm!=GL_LINEAR&&tex(target,GL_TEXTURE_MAX_LEVEL)!=0)return false;
        int filter=tex(source,GL_TEXTURE_MIN_FILTER),wrap=tex(source,GL_TEXTURE_WRAP_S);
        if((filter!=GL_LINEAR&&filter!=GL_NEAREST)||filter!=tex(source,GL_TEXTURE_MAG_FILTER)||
            (wrap!=GL_CLAMP_TO_EDGE&&wrap!=GL_REPEAT)||wrap!=tex(source,GL_TEXTURE_WRAP_T))return false;
        if(tex(source,GL_TEXTURE_SWIZZLE_R)!=GL_RED||tex(source,GL_TEXTURE_SWIZZLE_G)!=GL_GREEN||
            tex(source,GL_TEXTURE_SWIZZLE_B)!=GL_BLUE||tex(source,GL_TEXTURE_SWIZZLE_A)!=GL_ALPHA)return false;
        int w=level(target,GL_TEXTURE_WIDTH),h=level(target,GL_TEXTURE_HEIGHT),tw=level(source,GL_TEXTURE_WIDTH),th=level(source,GL_TEXTURE_HEIGHT);
        glGetIntegerv(GL_VIEWPORT,viewport);
        if(viewport[0]!=0||viewport[1]!=0||viewport[2]!=w||viewport[3]!=h||w<1||h<1||tw<1||th<1||
            (long)w*h>4194304L||(long)tw*th>4194304L)return false;
        int vb=attr(0,GL_VERTEX_ATTRIB_ARRAY_BUFFER_BINDING),ib=glGetInteger(GL_ELEMENT_ARRAY_BUFFER_BINDING);
        int n=count/6;
        if(vb==0||ib==0||glGetNamedBufferParameteri64(vb,GL_BUFFER_SIZE)<36L*start+144L*n||
            glGetNamedBufferParameteri64(ib,GL_BUFFER_SIZE)<off+12L*n)return false;
        for(int i=0;i<3;i++){
            if(attr(i,GL_VERTEX_ATTRIB_ARRAY_BUFFER_BINDING)!=vb||attr(i,GL_VERTEX_ATTRIB_ARRAY_ENABLED)==0||
               attr(i,GL_VERTEX_ATTRIB_ARRAY_SIZE)!=(i==2?4:2)||attr(i,GL_VERTEX_ATTRIB_ARRAY_TYPE)!=(i==2?GL_UNSIGNED_BYTE:GL_FLOAT)||
               attr(i,GL_VERTEX_ATTRIB_ARRAY_STRIDE)!=36||attr(i,GL_VERTEX_ATTRIB_ARRAY_DIVISOR)!=0||
               glGetVertexAttribPointer(i,GL_VERTEX_ATTRIB_ARRAY_POINTER)!=8L*i)return false;
        }
        if(attr(2,GL_VERTEX_ATTRIB_ARRAY_NORMALIZED)==0)return false;
        Shape shape=new Shape(w,h,tw,th,filter==GL_LINEAR?1:0,wrap==GL_REPEAT?1:0,alpha==GL_SRC_ALPHA?1:0,prog);
        if(bridge!=null&&!shape.equals(bridge.shape)){
            if(System.nanoTime()-last>5000000000L){glFinish();bridge.close();bridge=null;gate=new Gate();}
            return false;
        }
        glGetNamedBufferSubData(vb,36L*start,vertices.clear().limit(n*144));
        glGetNamedBufferSubData(ib,off,indices.clear().limit(n*12));
        if(!geometry(vertices,indices,start,n))return false;
        int z=glGetUniformLocation(prog,"zDepth"),chunk=glGetUniformLocation(prog,"chunkDepth");
        if(z<0||chunk<0)return false;
        glGetUniformfv(prog,m,matrix.clear());matrix.put(16,glGetUniformf(prog,z)+glGetUniformf(prog,chunk));
        if(bridge==null){
            bridge=new ViewBridge(shape);
            original=direct(w*h*4);result=direct(w*h*4);other=direct(w*h*4);
        }
        last=System.nanoTime();
        boolean test=!gate.qualified();
        if(test)read(target,original);
        copy(source,bridge.source,tw,th);copy(target,bridge.target,w,h);
        bridge.render(matrix,vertices,n);
        if(test){
            drawn=true;glDrawRangeElements(GL_TRIANGLES,start,start+n*4,count,GL_UNSIGNED_SHORT,off);
            read(target,result);read(bridge.target,other);
            Evidence.probes.increment();gate.compare(original,result,other);
            if(gate.failed)throw new IllegalStateException("pixel mismatch");
            if(gate.qualified()){original=result=other=null;Light.note("ISO Vulkan 3 matching batches");}
        }else{
            copy(bridge.target,target,w,h);Evidence.presented.increment();
            if(!reported){reported=true;Light.note("ISO Vulkan presented");}
        }
        return true;
    }
    public static void draw(int mode,int start,int end,int count,int type,long off){
        Evidence.draws.increment();
        if(!disabled&&ViewBridge.prepared&&ViewBridge.loader!=null&&range(mode,start,end,count,type,off)&&!GlStream.constrained()){
            try{
                if(state==null)state=new VkDraw();
                state.drawn=false;
                Evidence.attempts.increment();
                long t=System.nanoTime();
                try{if(state.attempt(start,count,off))return;}
                finally{Evidence.vkTime.add(System.nanoTime()-t);}
            }catch(Throwable ex){
                boolean done=state!=null&&state.drawn;
                disabled=true;Light.note("ISO Vulkan fallback "+ex);shutdown();
                if(done)return;
            }
        }
        glDrawRangeElements(mode,start,end,count,type,off);
    }
    public static void shutdown(){
        var v=state;
        if(v==null||v.owner!=Thread.currentThread())return;
        try{if(v.bridge!=null&&v.context==GL.getCapabilities()){glFinish();v.bridge.close();}}catch(Throwable ignored){}
        state=null;
    }
}
