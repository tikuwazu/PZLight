package pzlight;
import java.nio.file.*;
public class EvidenceTest {
    static void ok(boolean value){if(!value)throw new AssertionError();}
    public static void main(String[] args)throws Exception{
        Path d=Files.createTempDirectory("evidence");
        Light.log=d.resolve("session.log");Light.metrics=Files.createDirectory(d.resolve("single")).resolve("session.log");
        Light.note("test");
        ok(Files.mismatch(Light.log,Light.metrics)==-1);
        Evidence.start("cpu");Evidence.phase(4);
        Evidence.window(Profile.row(0),0);
        Path cmd=Evidence.dir.resolve("iso.request");Files.createFile(cmd);
        long now=1000000000L;
        Evidence.poll(now);
        for(int i=0;i<36*100;i++){
            long t=now+i*10000000L;
            Evidence.tick(true,t);if((i&1)==0)Evidence.tick(false,t);
            if(i%500==499)Evidence.window(Profile.row(3),t);
        }
        Evidence.poll(now+36000000000L);
        String summary=Files.readAllLines(d.resolve("ISO-30s.csv")).get(1);
        ok(summary.contains(",2999,100.000,100.000,10.000,10.000,0,1499,50.000,50.000,20.000,20.000,1499"));
        ok(Files.readAllLines(Evidence.dir.resolve(summary.split(",")[16])).size()==4499);
        String[] profile=Profile.row(0).strip().split(",");
        profile[10]="100.0";profile[25]="78.5";
        String hints=Evidence.hints(profile,new String[]{"","","","","","2"},4,0,5,0,1);
        ok(hints.contains("チャンクマップ")&&hints.contains("Vulkan")&&hints.contains("AI"));
        var rows=Files.readAllLines(Evidence.dir.resolve("effects.csv"));
        for(String line:rows)ok(line.split(",",-1).length==rows.getFirst().split(",",-1).length);
        ok(rows.get(1).contains(",transition,")&&rows.get(2).contains(",play,"));
        Files.createFile(cmd);Evidence.poll(now+37000000000L);
        Evidence.phase(5);Evidence.poll(now+40000000000L);
        ok(Evidence.test==null&&Files.readAllLines(d.resolve("ISO-30s.csv")).size()==2);
        ok(!Evidence.valid(new Evidence.Series()));
        try(var walk=Files.walk(d)){for(Path p:walk.sorted(java.util.Comparator.reverseOrder()).toList())Files.delete(p);}
        System.out.println("2.0.1 session isolation, windows, CSV, synthetic ISO capture, abort OK");
    }
}
