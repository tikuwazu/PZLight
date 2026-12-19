package pzlight;
import java.util.*;
import java.util.regex.Pattern;
public final class Fast {
    private static final Pattern SPACE=Pattern.compile("\\s+"), BRACES=Pattern.compile("[{}]"),
        SELF=Pattern.compile("\\$this"), SOURCE=Pattern.compile("\\$source"), TARGET=Pattern.compile("\\$target");
    public static String[] split(String s,String r){
        return switch(r){case "\\s+" -> SPACE.split(s);case "[{}]" -> BRACES.split(s);default -> s.split(r);};
    }
    public static String first(String s,String r,String v){
        if(!"rtraffic".equals(r)||!"traffic".equals(v))return s.replaceFirst(r,v);
        int i=s.indexOf("rtraffic");
        return i<0?s:s.substring(0,i)+s.substring(i+1);
    }
    public static String replace(String s,String r,String v){
        switch(r){
            case "\\\\": if("/".equals(v))return s.replace('\\','/');break;
            case " ": case "-": if("_".equals(v))return s.replace(r.charAt(0),'_');break;
            case "'": if("".equals(v))return s.replace("'","");break;
            case "\\.": if("".equals(v))return s.replace(".","");break;
            case "(.*)_":
                if("".equals(v)){
                    int i=s.lastIndexOf('_');
                    if(i<0)return s;
                    for(int j=0;j<i;j++){
                        char c=s.charAt(j);
                        if(c=='\n'||c=='\r'||c==133||c==8232||c==8233)return s.replaceAll(r,v);
                    }
                    return s.substring(i+1);
                }break;
            case "\\$this":return SELF.matcher(s).replaceAll(v);
            case "\\$source":return SOURCE.matcher(s).replaceAll(v);
            case "\\$target":return TARGET.matcher(s).replaceAll(v);
        }
        return s.replaceAll(r,v);
    }
    // Only cache the immutable text transformation. Never cache a file, mod or game object.
    private static final class Lines {
        final String[] key=new String[128],value=new String[128];
        final Locale[] locale=new Locale[128];
    }
    private static final ThreadLocal<Lines> lines=ThreadLocal.withInitial(Lines::new);
    public static String lower(String s){return lower(s,Locale.getDefault());}
    public static String lower(String s,Locale l){
        if(s.length()>256 || s.length()<4)return s.toLowerCase(l);
        int i=s.hashCode()&127;
        Lines t=lines.get();
        if(l==t.locale[i] && s.equals(t.key[i]))return t.key[i]==t.value[i]?s:t.value[i];
        String v=s.toLowerCase(l);
        t.key[i]=s;t.locale[i]=l;t.value[i]=v;
        return v;
    }
}
