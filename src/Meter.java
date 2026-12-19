package pzlight;
import java.util.*;
import java.nio.file.*;
import java.util.concurrent.*;
public final class Meter {
    static long start,last;
    static int size;
    static long[] data=new long[32768];
    static boolean disabled;
    static final ArrayBlockingQueue<long[]> queue=new ArrayBlockingQueue<>(3);
    static void start(String mode){
        if(mode.equals("test")){disabled=true;return;}
        var path=Light.data().resolveSibling("frames-"+mode+".csv");
        Thread.ofPlatform().daemon().name("PZLight statistics").start(()->{
            try {
                Files.writeString(path,"time,steps,stepsPerSec,p50ms,p95ms,p99ms,maxMs,over50ms\n");
                var budget=path.resolveSibling("updates-"+mode+".csv");
                Files.writeString(budget,"time,steps,over16_667ms,withinBudgetPct,worstMs,worstIntervalHz\n");
                while(true){
                    long[] a=queue.take();
                    var time=java.time.LocalDateTime.now();
                    Files.writeString(budget,time+","+Swap.budget(a)+"\n",StandardOpenOption.APPEND);
                    Files.writeString(path,time+","+summary(a)+"\n",StandardOpenOption.APPEND);
                }
            }catch(Exception e){Light.note("statistics unavailable "+e);}
        });
    }
    static String summary(long[] a){
        Arrays.sort(a);int n=a.length;long sum=0,bad=0;
        for(long x:a){sum+=x;if(x>50000000L)bad++;}
        return String.format(Locale.ROOT,"%d,%.2f,%.3f,%.3f,%.3f,%.3f,%d",n,n*1e9/sum,a[(n-1)/2]/1e6,a[(95*n-1)/100]/1e6,a[(99*n-1)/100]/1e6,a[n-1]/1e6,bad);
    }
    public static void tick(long now){
        if(disabled)return;
        if(Profile.main!=Thread.currentThread())Profile.main=Thread.currentThread();
        Profile.beat=now;
        try{
            if(Evidence.running)Evidence.tick(false,now);
            if(last==0){start=last=now;return;}
            long d=now-last;last=now;
            if(d<=0)return;
            data[size++]=d;
            if(now-start>=10000000000L||size==data.length){
                queue.offer(Arrays.copyOf(data,size));size=0;start=now;
            }
        }catch(Throwable e){disabled=true;}
    }
}
