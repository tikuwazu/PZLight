package pzlight;
import java.nio.file.*;
import zombie.scripting.ScriptParser;
public class ScriptCheck {
    static int checked,split,strip;
    static void test(String text, String name){
        String a=Loading.comments(text),b=ScriptParser.stripComments(text);
        if(a!=null){strip++;if(!a.equals(b))throw new AssertionError("comments "+name);}
        var fast=Loading.tokens(b);
        if(fast!=null){
            if(!fast.equals(ScriptParser.parseTokens(b)))throw new AssertionError("tokens "+name);
            split++;
        }
        checked++;
    }
    public static void main(String[] args)throws Exception{
        var random=new java.util.Random(42);
        for(int i=0;i<1000;i++){
            var sb=new StringBuilder(" ".repeat(256));
            for(int j=0;j<100;j++)sb.append(switch(random.nextInt(6)){
                case 0->"x { y { } }";case 1->"/* foo */";case 2->"*/";case 3->"//";case 4->"abc";default->"   ";});
            test(sb.toString(),"seed"+i);
        }
        for(String root:args){
            try(var walk=Files.walk(Path.of(root))){
                for(var f:walk.filter(p->p.toString().endsWith(".txt")&&Files.isRegularFile(p)).toList()){
                    test(new String(Files.readAllBytes(f),java.nio.charset.StandardCharsets.UTF_8),f.toString());
                }
            }
        }
        System.out.println("Checked "+checked+" token fast path "+split+" comment fast path "+strip);
    }
}
