package pzlight;
import java.nio.*;
import java.util.concurrent.atomic.LongAdder;
import zombie.core.textures.MipMapLevel;

public final class Loading {
    static final LongAdder premul=new LongAdder(),average=new LongAdder(),files=new LongAdder();
    private static long world,ready,click;
    static volatile boolean loading=true;
    static final ThreadLocal<int[]> yields=ThreadLocal.withInitial(()->new int[1]);
    public static void folder(){
        files.increment();
        if(!loading||(++yields.get()[0]&127)==0)Thread.yield();
    }
    static long budget(int cores,long heap,long ram,long free){
        int mb=50;
        if(cores>=6&&heap>=4096&&free>=2048&&ram>=8192)mb=96;
        if(cores>=8&&heap>=6144&&free>=4096&&ram>=16384)mb=160;
        return mb*1048576L;
    }
    static final long ceiling=limit();
    private static long limit(){
        try{
            var os=(com.sun.management.OperatingSystemMXBean)java.lang.management.ManagementFactory.getOperatingSystemMXBean();
            return budget(Runtime.getRuntime().availableProcessors(),Runtime.getRuntime().maxMemory()>>20,os.getTotalMemorySize()>>20,os.getFreeMemorySize()>>20);
        }catch(Throwable error){return 52428800L;}
    }
    public static int workers(int base){
        int count=ceiling>=160L*1048576&&Runtime.getRuntime().availableProcessors()>=12?Math.max(base,6):base;
        Light.note("load workers="+count+" imageBudgetMiB="+(ceiling>>20));
        return count;
    }
    public static long cap(long base){return loading?GlStream.cap(base,Math.max(base,ceiling)):base;}
    public static long delay(){return loading?5:20;}
    public static void stage(int step){
        try{
            long now=System.nanoTime();
            if(step==0||step==4){LoadIndex.stage();AnimCache.stage();}
            if(step!=3)Profile.world(false);
            if(step==0||step==1||step==4||step==5){Profile.playing=step==4;Evidence.phase(step);}
            if(step==4){
                synchronized(cache){cache.clear();chars=0;}
                localPaths.remove();
            }
            if(step==0){
                loading=false;
                Light.note("load menuMs="+java.lang.management.ManagementFactory.getRuntimeMXBean().getUptime()+" files="+files.sum());
            }else if(step==1){
                loading=true;world=now;ready=click=0;
                Light.note("load worldStart="+java.time.LocalDateTime.now());
            }else if(step==2&&ready==0&&world!=0){
                ready=now;
                Light.note("load readyMs="+((ready-world)/1000000));
            }else if(step==3){
                click=now;
            }else if(step==4){
                loading=false;
                if(world!=0&&click>=world)Light.note("load enterMs="+((now-click)/1000000)+" totalMs="+((now-world)/1000000));
                Light.note("load premultipliedPixels="+premul.sum()+" averagedPixels="+average.sum());
                world=0;
            }
        }catch(Throwable ignored){}
    }
    public static boolean alpha(MipMapLevel image){
        long n=(long)image.width*image.height;
        if(n<256||n>Integer.MAX_VALUE/4)return false;
        var a=image.getBuffer();
        if(a.limit()<n*4||a.isReadOnly())return false;
        if(!Kernels.alpha(a,(int)n))alphaPixels(a,(int)n);
        premul.add(n);return true;
    }
    static void alphaPixels(ByteBuffer src,int n){
        var a=src;
        for(int i=0;i<n*4;i+=4){
            int p=Mip.get(a,i),k=p>>>24;
            if(k==255)continue;
            if(k==0){if(p!=0)Mip.LE.set(a,i,0);continue;}
            Mip.LE.set(a,i,(k<<24)|((p&255)*k/255)|((((p>>>8)&255)*k/255)<<8)|((((p>>>16)&255)*k/255)<<16));
        }
    }
    public static boolean reduce(MipMapLevel a,MipMapLevel b){
        int w=b.width,h=b.height;
        if(w<8||h<8||a.width!=2*w||a.height!=2*h||zombie.debug.DebugOptions.instance.isoSprite.worldMipmapColors.getValue())return false;
        var in=a.getBuffer();var out=b.getBuffer();
        if(in.limit()<16L*w*h||out.limit()<4L*w*h||out.isReadOnly())return false;
        out.rewind();box(in,out,w,h);average.add((long)w*h);return true;
    }
    static void box(ByteBuffer src,ByteBuffer dst,int w,int h){
        var a=src;
        var b=dst;
        final int m=0xff00ff,stride=w*8;
        for(int y=0;y<h;y++)for(int x=0;x<w;x++){
            int i=y*stride*2+x*8;
            int p=Mip.get(a,i),q=Mip.get(a,i+4),r=Mip.get(a,i+stride),s=Mip.get(a,i+stride+4);
            int rb=(p&m)+(q&m)+(r&m)+(s&m);
            int ga=((p>>>8)&m)+((q>>>8)&m)+((r>>>8)&m)+((s>>>8)&m);
            Mip.LE.set(b,(y*w+x)*4,((rb>>>2)&m)|(((ga>>>2)&m)<<8));
        }
    }
    // Vanilla starts the brace search at offset one of each remaining token.
    // null delegates unusual or incomplete input to the original implementation.
    // Cache only the pure part after File.toURI has resolved directory state.
    static final class Paths {
        final String[] bases=new String[1024],paths=new String[1024];
        final java.net.URI[] results=new java.net.URI[1024];
    }
    static final ThreadLocal<Paths> localPaths=ThreadLocal.withInitial(Paths::new);
    public static java.net.URI relative(java.net.URI base,java.net.URI path){
        if(!loading)return base.relativize(path);
        String b=base.toString(),p=path.toString();
        if(b.length()>512||p.length()>512)return base.relativize(path);
        Paths c=localPaths.get();
        int i=(b.hashCode()*31+p.hashCode())&1023;
        if(p.equals(c.paths[i])&&b.equals(c.bases[i])){
            Profile.paths.increment();
            return c.results[i]==null?path:c.results[i];
        }
        var r=base.relativize(path);
        c.bases[i]=b;c.paths[i]=p;c.results[i]=r==path?null:r;
        return r;
    }
    // Exact source content, no paths or resolved mod priorities retained.
    static final java.util.LinkedHashMap<String,java.util.ArrayList<String>> cache=new java.util.LinkedHashMap<>(128,.75f,true);
    static int chars;
    public static java.util.ArrayList<String> tokens(String s){
        if(!loading||s==null||s.length()<256||s.length()>131072)return parse(s);
        synchronized(cache){
            var hit=cache.get(s);
            if(hit!=null){Profile.hits.increment();return new java.util.ArrayList<>(hit);}
        }
        var result=parse(s);
        if(result!=null&&result.size()<=2048)synchronized(cache){
            if(!cache.containsKey(s)){
                cache.put(s,new java.util.ArrayList<>(result));chars+=s.length();
                while(chars>1048576||cache.size()>512)chars-=cache.pollFirstEntry().getKey().length();
            }
        }
        return result;
    }
    static java.util.ArrayList<String> parse(String s){
        if(s==null||s.length()<256)return null;
        String key=LoadIndex.file!=null&&loading&&s.length()>=4096&&s.length()<=1048576?LoadIndex.scriptKey(s):null;
        if(key!=null){
            int[] saved=LoadIndex.get(key);
            if(saved!=null){
                var hit=LoadIndex.restore(s,saved);
                if(hit!=null){LoadIndex.scripts.incrementAndGet();return hit;}
            }
        }
        var result=new java.util.ArrayList<String>();
        int[] ends=key==null?null:new int[32];
        int start=0,depth=0;
        boolean close=false;
        for(int i=1;i<s.length();i++){
            char ch=s.charAt(i);
            if(ch=='{')depth++;
            else if(ch=='}'){
                close=true;
                if(--depth<=0){
                    if(ends!=null){
                        if(result.size()==ends.length)ends=java.util.Arrays.copyOf(ends,ends.length*2);
                        ends[result.size()]=i+1;
                    }
                    result.add(s.substring(start,i+1).trim());
                    start=i+1;i=start;depth=0;close=false;
                }
            }
        }
        if(close)return null;
        if(ends!=null)LoadIndex.put(key,java.util.Arrays.copyOf(ends,result.size()));
        String tail=s.substring(start).trim();
        if(!tail.isEmpty())result.add(tail);
        return result;
    }
    public static String comments(String s){
        if(s==null||s.length()<256)return null;
        int at=s.indexOf("/*");
        if(at<0)return s;
        StringBuilder out=new StringBuilder(s.length());
        int first=0;
        while(at>=0){
            int end=s.indexOf("*/",at+2);
            if(end<0||s.indexOf("*/",first)<at||s.charAt(at+2)=='/')return null;
            int next=s.indexOf("/*",at+1);
            if(next>=0&&next<=end+1)return null;
            out.append(s,first,at);
            first=end+2;
            if(out.length()>0&&(out.charAt(out.length()-1)=='/'||out.charAt(out.length()-1)=='*'))return null;
            at=next;
        }
        if(s.indexOf("*/",first)>=0)return null;
        return out.append(s,first,s.length()).toString();
    }
    static final class Row {
        final int[] colors=new int[256];
        static final java.lang.invoke.VarHandle LE=java.lang.invoke.MethodHandles.byteArrayViewVarHandle(int[].class,ByteOrder.LITTLE_ENDIAN);
        byte[] tmp=new byte[1024];
        byte[] key,alpha;
        byte[] room(int n){if(n*4>tmp.length)tmp=new byte[Integer.highestOneBit(n*4-1)<<1];return tmp;}
        void put(ByteBuffer dest,int n){
            dest.put(tmp,0,4*n);
        }
    }
    private static final ThreadLocal<Row> rows=ThreadLocal.withInitial(Row::new);
    static int rgb(byte[] a,int i){return (a[i]&255)|((a[i+1]&255)<<8)|((a[i+2]&255)<<16);}
    public static boolean indexed(ByteBuffer dest,byte[] src,byte[] colors,byte[] alpha){
        int n=src.length-1;
        if(n<32||n>32768||dest.remaining()<4*n||dest.isReadOnly()||colors==null||colors.length>768||colors.length%3!=0)return false;
        int count=colors.length/3;
        if(alpha!=null&&alpha.length<count)return false;
        Row r=rows.get();
        if(!java.util.Arrays.equals(colors,r.key)||!java.util.Arrays.equals(alpha,r.alpha)){
            for(int i=0;i<count;i++)r.colors[i]=rgb(colors,3*i)|((alpha==null?255:alpha[i])<<24);
            r.key=colors.clone();r.alpha=alpha==null?null:alpha.clone();
        }
        byte[] pixels=r.room(n);
        for(int i=0;i<n;i++){
            int j=src[i+1]&255;if(j>=count)return false;
            Row.LE.set(pixels,i*4,r.colors[j]);
        }
        r.put(dest,n);return true;
    }
    public static boolean color(ByteBuffer dest,byte[] src,byte[] transparent){
        int n=(src.length-1)/3;
        if(n<32||n>32768||dest.remaining()<4*n||dest.isReadOnly()||n*3+1!=src.length||(transparent!=null&&transparent.length<6))return false;
        int key=transparent==null?-1:(transparent[1]&255)|((transparent[3]&255)<<8)|((transparent[5]&255)<<16);
        Row r=rows.get();byte[] pixels=r.room(n);
        for(int i=0;i<n;i++){
            int p=rgb(src,1+i*3);Row.LE.set(pixels,i*4,p==key?p:p|0xff000000);
        }
        r.put(dest,n);return true;
    }
    static int predict(int a,int b,int c){
        int t=3*c-a-b,low=Math.min(a,b),high=Math.max(a,b);
        return t>=high?low:t<=low?high:c;
    }
    public static boolean filter(byte[] data,byte[] prev,int channels){
        if(channels<1||channels>4||data.length<=channels||prev.length<data.length||prev==data)return false;
        for(int i=1;i<=channels;i++)data[i]+=prev[i];
        for(int i=channels+1;i<data.length;i++){
            int a=data[i-channels]&255,b=prev[i]&255,c=prev[i-channels]&255;
            data[i]+=predict(a,b,c);
        }
        return true;
    }
}
