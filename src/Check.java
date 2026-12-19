package pzlight;
public final class Check {
    public static void main(String[] args) throws Exception {
        var list=new java.util.ArrayList<>(Engine.hashes.keySet());
        list.addAll(java.util.List.of(Light.LUA,Light.FIT,Light.UP,Light.SH));
        for(String n:list){
            try { Class.forName(n.replace('/','.'),false,Check.class.getClassLoader()); }
            catch(Throwable t){ Light.note("unavailable "+n+" "+t); }
        }
        if(Light.log==null) throw new IllegalStateException("Agent missing");
        Light.note("Offline check complete. No game or graphics initialized.");
    }
}

