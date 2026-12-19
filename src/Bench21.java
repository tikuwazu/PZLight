package pzlight;
import java.util.*;
import java.lang.reflect.*;

// Offline CPU-only paired trials. Inputs are synthetic, unrelated to game FPS.
public class Bench21 {
    static final ArrayList<Object> target=new ArrayList<>(),input=new ArrayList<>();
    static final Method[] methods=new Method[3];
    static final Hot[] plans=new Hot[3];
    static final Object[] arg={7};
    static volatile long sink;
    static long rooms(boolean optimized){
        long begin=System.nanoTime(),ref=0;
        for(int i=0;i<250;i++){
            var dest=new ArrayList<>(target);
            var index=optimized?Hot.rooms(dest,input):null;
            for(var o:input)if(!(optimized?Hot.registered(dest,o,index):dest.contains(o)))dest.add(o);
            ref+=dest.size();
        }
        sink=ref;return System.nanoTime()-begin;
    }
    static long dispatch(boolean optimized)throws Exception{
        long begin=System.nanoTime(),ref=0;
        for(int i=0;i<500000;i++){
            int at=i%3;
            Method method=methods[at];Hot h=plans[at];
            Object[] a=at==0?arg:null;
            Object x=optimized&&Hot.accepts(h,method,target,a)?Hot.access(h,target,a):method.invoke(target,a);
            ref+=x.hashCode();
        }
        sink=ref;return System.nanoTime()-begin;
    }
    public static void main(String[] args)throws Exception{
        for(int i=0;i<4096;i++)target.add(new Object());
        for(int i=0;i<128;i++)input.add(i%2==0?target.get(i*29):new Object());
        methods[0]=ArrayList.class.getMethod("get",int.class);
        methods[1]=ArrayList.class.getMethod("size");
        methods[2]=ArrayList.class.getMethod("isEmpty");
        for(int i=0;i<3;i++){methods[i].setAccessible(true);plans[i]=Hot.link(methods[i]);}
        for(int test=0;test<2;test++){
            long[][] all=new long[2][9];
            for(int pass=-5;pass<9;pass++){
                long ref=0;
                for(int j=0;j<2;j++){
                    int variant=(pass+j)&1;
                    long t=test==0?rooms(variant==1):dispatch(variant==1);
                    if(j==0)ref=sink;else if(ref!=sink)throw new AssertionError();
                    if(pass>=0)all[variant][pass]=t;
                }
            }
            for(var group:all)Arrays.sort(group);
            System.out.printf(Locale.ROOT,"%s median reference %.2f ns optimized %.2f ns%n",
                test==0?"register":"access",all[0][4]/(test==0?250.0:500000.0),all[1][4]/(test==0?250.0:500000.0));
        }
    }
}
