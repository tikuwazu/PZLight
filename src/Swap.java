package pzlight;
import java.util.*;
import java.nio.file.*;
import java.util.concurrent.*;
public final class Swap {
    static long start,last;
    static int size;
    static long[] data=new long[32768];
    static boolean disabled;
    static final ArrayBlockingQueue<long[]> queue=new ArrayBlockingQueue<>(3);
    static void start(String mode){
        if(mode.equals("test")){disabled=true;return;}
        var path=Light.data().resolveSibling("swaps-"+mode+".csv");
        Thread.ofPlatform().daemon().name("PZLight statistics").start(()->{
            try {
                Files.writeString(path,"time,steps,stepsPerSec,p50ms,p95ms,p99ms,maxMs,over50ms,low1FPS\n");
                var budget=path.resolveSibling("budget-"+mode+".csv");
                Files.writeString(budget,"time,steps,over16_667ms,withinBudgetPct,worstMs,worstIntervalFPS,crcReused,xmlHits,parallelQuads\n");
                while(true){
                    long[] a=queue.take();
                    var time=java.time.LocalDateTime.now();
                    Files.writeString(budget,time+","+budget(a)+","+StreamRead.reused.get()+","+AnimCache.hits.get()+","+GlStream.parallel.sum()+"\n",StandardOpenOption.APPEND);
                    Files.writeString(path,time+","+summary(a)+"\n",StandardOpenOption.APPEND);
                }
            }catch(Exception e){Light.note("statistics unavailable "+e);}
        });
    }
    static String budget(long[] a){
        long bad=0,worst=0;
        for(long d:a){if(d>16666666L)bad++;worst=Math.max(d,worst);}
        return String.format(Locale.ROOT,"%d,%d,%.3f,%.4f,%.3f",a.length,bad,100.0*(a.length-bad)/a.length,worst/1e6,1e9/worst);
    }
    static String summary(long[] a){
        Arrays.sort(a);int n=a.length;long sum=0,bad=0;
        for(long x:a){sum+=x;if(x>50000000L)bad++;}
        int count=(n+99)/100;
        long slow=0;
        for(int i=n-count;i<n;i++)slow+=a[i];
        return String.format(Locale.ROOT,"%d,%.2f,%.3f,%.3f,%.3f,%.3f,%d,%.2f",n,n*1e9/sum,a[(n-1)/2]/1e6,a[(95*n-1)/100]/1e6,a[(99*n-1)/100]/1e6,a[n-1]/1e6,bad,count*1e9/slow);
    }
    public static void tick(long now){
        if(disabled)return;
        try{
            if(Evidence.running)Evidence.tick(true,now);
            if(last==0){start=last=now;return;}
            long d=now-last;last=now;
            if(d<=0)return;
            data[size++]=d;
            if(now-start>=5000000000L||size==data.length){
                queue.offer(Arrays.copyOf(data,size));size=0;start=now;
            }
        }catch(Throwable e){disabled=true;}
    }
}

