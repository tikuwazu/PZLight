package pzlight;
import java.util.*;
import java.util.concurrent.atomic.*;
import java.nio.file.*;
import java.io.*;
import java.time.LocalDateTime;
import static java.nio.file.StandardOpenOption.*;

final class Evidence {
    static final LongAdder searches=new LongAdder(),submitted=new LongAdder(),joined=new LongAdder(),nativePoints=new LongAdder(),
        rustQuads=new LongAdder(),javaQuads=new LongAdder(),draws=new LongAdder(),attempts=new LongAdder(),
        probes=new LongAdder(),presented=new LongAdder(),vkTime=new LongAdder();
    static volatile boolean running;
    static volatile int phase=-1;
    static volatile long generation;
    static String mode;
    static Path dir;
    static long lastPoll,priorGeneration;
    static final String stats="Intervals,Hz,Low1Hz,P99ms,MaxMs,OverBudget";
    static final String header="time,mode,backend,phase,display"+stats.replace(",",",display")+",update"+stats.replace(",",",update")
        +",aiSearches,aiDispatched,aiUsed,aiNativePoints,bulkQuads,parallelQuads,rustQuads,javaQuads,ringQuads,vkDraws,vkAttempts,vkChecks,vkPresented,vkAttemptMs,chunkReads,chunkHits,chunkQueued,chunkSent,chunkFetched,crcReused,xmlHits,xmlMiss,scriptIndexTotal,animIndexTotal,luaCalls,luaInclusiveMs,heapUsedMiB,heapMaxMiB,gcCollectorMs,updateAvgMs,renderAvgMs,chunkMapAvgMs,attachAvgMs,lockAvgMs,lightingAvgMs,movingAvgMs,linkedMethodsTotal,modelListsTotal,physicsRowsTotal,sparseQuadsTotal,memberSentTotal,memberUsedTotal,roomBatchesTotal\n";
    static final long[] previous=new long[18];
    static long delta(int i,long v){long n=v-previous[i];previous[i]=v;return n;}
    static String fmt(double v){return String.format(Locale.ROOT,"%.3f",v);}
    static String rate(long n,long d){return d==0?"対象なし":n+" / "+d;}
    static class Series {
        long[] data=new long[32768];int size;long last;boolean overflow;
        void add(long t){
            if(last!=0&&t>last){
                if(size==data.length)overflow=true;
                else data[size++]=t-last;
            }
            last=t;
        }
        String result(){
            if(overflow||size==0)return "0,,,,,";
            Arrays.sort(data,0,size);
            long sum=0,tail=0;int bad=0,k=(size+99)/100;
            for(int i=0;i<size;i++){sum+=data[i];if(i>=size-k)tail+=data[i];if(data[i]>16666666L)bad++;}
            return size+","+fmt(size*1e9/sum)+","+fmt(k*1e9/tail)+","+fmt(data[(99*size-1)/100]/1e6)+","+fmt(data[size-1]/1e6)+","+bad;
        }
    }
    static class Pair {
        final Series display=new Series(),update=new Series();
        void add(boolean show,long t){(show?display:update).add(t);}
        String csv(){return display.result()+","+update.result();}
    }
    static Pair current=new Pair(),recycled=new Pair(),test;
    static long begin,end;
    static volatile boolean aborted;
    static synchronized void phase(int n){
        phase=n;generation++;
        if(test!=null){test=null;aborted=true;}
    }
    static synchronized void tick(boolean show,long now){
        if(phase!=4)return;
        current.add(show,now);
        if(test!=null&&now>=begin&&now<end)test.add(show,now);
    }
    static synchronized Pair rotate(Pair next){Pair p=current;current=next;next.display.last=p.display.last;next.update.last=p.update.last;return p;}
    static void start(String m){
        try{
            mode=m;dir=Light.data().getParent();
            Files.writeString(dir.resolve("effects.csv"),header);
            Files.writeString(dir.resolve("report.txt"),"PZ Light 1.0.1   "+m+" / "+Light.backend+"   "+LocalDateTime.now()+"\n"
                +"表示は生成分を含みます。通常記録では視点は未判定です。時間には呼び出し先が含まれます。件数から短縮時間は推定しません。\n"
                +"比較用モードの詳細計測や無効な機能は 0 と記録されます。GC 時間には並行処理が含まれる場合があります。\n");
            running=true;
        }catch(Exception e){Light.note("effects unavailable "+e);}
    }
    static void status(String text)throws IOException{
        Files.writeString(dir.resolve("status.txt"),text+"\n");
        Files.writeString(dir.resolve("report.txt"),LocalDateTime.now()+" "+text+"\n",APPEND);
    }
    static void poll(long now){
        if(!running||now-lastPoll<500000000L)return;
        lastPoll=now;
        try{
            Path request=dir.resolve("iso.request");
            boolean asked=Files.deleteIfExists(request);
            Pair done=null;String message=null;
            synchronized(Evidence.class){
                if(aborted){message="ワールドが切り替わったため計測を中止しました";aborted=false;}
                if(test!=null&&now>=end){done=test;test=null;}
                else if(asked&&test==null){
                    if(phase!=4)message="ワールドに入ってから計測してください";
                    else{test=new Pair();begin=now+5000000000L;end=begin+30000000000L;message="5 秒後から ISO を 30 秒間計測します";}
                }else if(test!=null&&now>=begin&&now-begin<600000000L)message="ISO 計測中";
            }
            if(message!=null)status(message);
            if(done!=null)saveTest(done);
        }catch(Exception e){Light.note("measurement error "+e);}
    }
    static void saveTest(Pair p)throws IOException{
        if(!valid(p.display)||!valid(p.update)){status("計測無効　表示・更新の記録不足または長時間の停止");return;}
        StringBuilder raw=new StringBuilder("series,index,intervalNs\n");
        for(Series series:new Series[]{p.display,p.update}){
            String tag=series==p.display?"display,":"update,";
            for(int i=0;i<series.size;i++)raw.append(tag).append(i).append(',').append(series.data[i]).append('\n');
        }
        String stamp=LocalDateTime.now().toString();
        String rawName="iso-"+stamp.replace(':','-')+".csv";
        Files.writeString(dir.resolve(rawName),raw,CREATE_NEW);
        String csv=p.csv();String[] values=csv.split(",");
        String record=stamp+","+dir.getFileName()+","+mode+","+Light.backend+","+csv+","+rawName+"\n";
        Path file=Light.log.resolveSibling("ISO-30s.csv");
        if(!Files.exists(file))Files.writeString(file,"time,run,mode,backend,display"+stats.replace(",",",display")+",update"+stats.replace(",",",update")+",intervalFile\n",CREATE_NEW);
        Files.writeString(file,record,APPEND);
        status("ISO 30秒  表示 "+values[1]+" FPS   1% Low "+values[2]+"   16.67ms 超 "+values[5]+" 回   更新 "+values[7]+" Hz");
    }
    static boolean valid(Series s){
        if(s.overflow||s.size<2)return false;
        long total=0;for(int i=0;i<s.size;i++)total+=s.data[i];return total>=29000000000L;
    }
    static String avg(String[] r,int i){
        int at=8+i*3;long count=Long.parseLong(r[at]);return count==0?"":fmt(Double.parseDouble(r[at+1])/count);
    }
    static String desc(String[] r,int i){String a=avg(r,i);return a.isEmpty()?"－":a+" ms";}
    static String hints(String[] r,String[] f,long attempts,long shown,long sent,long used,long fetched){
        StringBuilder b=new StringBuilder();
        if(!f[5].isEmpty()&&Long.parseLong(f[5])>0){
            int top=-1;double ms=0;
            for(int i:new int[]{0,1}){
                if(Double.parseDouble(r[10+3*i])>ms){ms=Double.parseDouble(r[10+3*i]);top=i;}
            }
            if(ms>=1000.0/60)b.append("  確認候補　").append(top==0?"ゲーム更新":"ゲーム描画").append("の最長 ").append(fmt(ms)).append(" ms。");
            else b.append("  表示間隔が予算超過。更新・描画単体の最長は予算内。合計と待機を確認。");
            if(!mode.equals("baseline")){
                double max=0;int key=-1;
                for(int i:new int[]{5,9,10,16,4,8}){
                    double t=Double.parseDouble(r[10+3*i]);
                    if(t>max){key=i;max=t;}
                }
                if(max>=8){
                    String label=switch(key){case 5->"チャンクマップ";case 9->"照明";case 10->"物理";case 16->"移動物";case 4->"セル描画";default->"描画リング";};
                    b.append(" 詳細では ").append(label).append(" が最長 ").append(fmt(max)).append(" ms。");
                }
            }
            b.append("同じフレームかは未確定。\n");
        }
        if(sent>0&&used==0)b.append("  AI の並列結果は採用ゼロ。逐次処理に戻っています。\n");
        if(attempts>0&&shown==0)b.append("  独自 Vulkan の画面転送はゼロ。照合中か対象外です。session.log を確認してください。\n");
        if(fetched>0&&r[6].equals("0"))b.append("  先読みデータの利用はこの区間でゼロ。次の区間も確認してください。\n");
        return b.toString();
    }
    static void window(String row,long now){
        if(!running)return;
        try{
            String[] r=row.strip().split(",");
            long gen=generation;
            String stage=priorGeneration!=gen?"transition":phase==4?"play":phase==0?"menu":phase==1?"load":"other";
            priorGeneration=gen;
            Pair p=rotate(recycled);
            if(!stage.equals("play")){p.display.size=p.update.size=0;}
            String rates=p.csv();
            p.display.size=p.update.size=0;p.display.overflow=p.update.overflow=false;recycled=p;
            long ai=delta(0,searches.sum()),sent=delta(1,submitted.sum()),used=delta(2,joined.sum()),points=delta(3,nativePoints.sum()),
                parallel=delta(4,GlStream.parallel.sum()),rust=delta(5,rustQuads.sum()),java=delta(6,javaQuads.sum()),
                all=delta(7,draws.sum()),tries=delta(8,attempts.sum()),checks=delta(9,probes.sum()),vk=delta(10,presented.sum()),
                cost=delta(11,vkTime.sum()),crc=delta(12,StreamRead.reused.get()),xml=delta(13,AnimCache.hits.get()),
                miss=delta(14,AnimCache.miss.get()),bulk=Long.parseLong(r[3])/6;
            long queued=delta(15,StreamRead.queued.get()),posted=delta(16,StreamRead.submitted.get()),fetched=delta(17,StreamRead.warmed.get());
            var mem=Runtime.getRuntime();
            String out=r[0]+","+mode+","+Light.backend+","+stage+","+rates+","+ai+","+sent+","+used+","+points+","+bulk+","+parallel+","+rust+","+java+","+r[2]+","+all+","+tries+","+checks+","+vk+","+fmt(cost/1e6)+","+r[5]+","+r[6]+","+queued+","+posted+","+fetched+","+crc+","+xml+","+miss+","+LoadIndex.scripts.get()+","+LoadIndex.bones.get()+","+LuaStats.calls+","+fmt(LuaStats.total/1e6)+","+((mem.totalMemory()-mem.freeMemory())>>20)+","+(mem.maxMemory()>>20)+","+r[7];
            for(int site:new int[]{0,1,5,20,27,9,16})out+=","+avg(r,site);
            out+=","+Hot.links.sum()+","+Hot.lists.sum()+","+Hot.physics.sum()+","+Hot.renders.sum()+","+Hot.workers.sum()+","+Hot.consumed.sum()+","+Hot.roomBatches.sum();
            Files.writeString(dir.resolve("effects.csv"),out+"\n",APPEND);
            if(stage.equals("play")){
                String[] f=rates.split(",",-1);
                String info=r[0]+"  表示 "+f[1]+" FPS  1% Low "+f[2]+"  最長 "+f[4]+" ms  予算超過 "+f[5]+" / "+f[0]+"  更新 "+f[7]+" Hz\n"
                    +"  1回平均　更新 "+desc(r,0)+"　描画 "+desc(r,1)+"　チャンクマップ "+desc(r,5)+"　マス初期化 "+desc(r,20)+"　ロック待ち "+desc(r,27)+"　照明 "+desc(r,9)+"　移動物 "+desc(r,16)+"\n";
                if(!mode.equals("baseline")){
                    info+="  AI 採用 / 依頼 "+rate(used,sent)+"　探索 "+ai+"　Rust 候補 "+points+"　チャンク先読み "+r[6]+" / "+r[5]+"　CRC 再利用 "+crc+"\n"
                        +"  四角形　一括 "+bulk+"　並列結果・再利用 "+parallel+"　Rust "+rust+"　Java "+java+"　リング全体 "+r[2]+"\n"
                        +"  MOD等のイベント合計 "+fmt(LuaStats.total/1e6)+" ms　最大合計 "+LuaStats.top+"　GC 集計 "+r[7]+" ms\n";
                    if(Light.backend.equals("nativevk"))info+="  Vulkan 表示 / 対象判定 "+rate(vk,all)+"　試行 "+tries+"　照合 "+checks+"　試行全体 "+fmt(cost/1e6)+" ms\n";
                }
                if(!mode.equals("baseline"))info+="  起動後累計　Java 連結 "+Hot.links.sum()+" メソッド　照明索引 "+Hot.roomBatches.sum()+"　モデルリスト "+Hot.lists.sum()+"　物理座標 "+Hot.physics.sum()+"　混在一括 "+Hot.renders.sum()+"　個体計算採用 / 依頼 "+Hot.consumed.sum()+" / "+Hot.workers.sum()+"\n";
                if(!mode.equals("baseline")){
                    info+="  詳細 #"+(Pulse.window-1)+"　ワールド "+desc(r,2)+"　物理 "+desc(r,10)+"　セーブ "+desc(r,28)+"　テクスチャ転送 "+desc(r,38)+"　差分転送 "+desc(r,39)+"\n";
                    long n=Long.parseLong(r[8]);
                    if(n>0)info+="  1更新あたりのイベント "+fmt(LuaStats.total/1e6/n)+" ms（入れ子を含む）　呼出 "+fmt((double)LuaStats.calls/n)+" 回　目標 16.67 ms に対する更新の超過 "+fmt(Math.max(0,Double.parseDouble(r[9])/n-1000.0/60))+" ms\n";
                }
                if(!mode.equals("baseline"))info+="  車両 1回平均　配置 "+desc(r,40)+"　駐車ゾーン "+desc(r,41)+"　道路折れ線 "+desc(r,42)+"　渋滞 "+desc(r,54)+"　物理登録 "+desc(r,45)+"　更新 "+desc(r,51)+"　部品 Lua "+desc(r,50)+"\n";
                info+=hints(r,f,tries,vk,sent,used,fetched);
                Files.writeString(dir.resolve("report.txt"),info,APPEND);
            }
        }catch(Exception|LinkageError ex){running=false;Light.note("effects stopped "+ex);}
    }
}




