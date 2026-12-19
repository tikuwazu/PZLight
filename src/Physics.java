package pzlight;
import zombie.core.physics.Transform;
import java.util.function.Predicate;
public final class Physics {
    static boolean reported;
    static final ThreadLocal<float[]> scratch=new ThreadLocal<>();
    public static boolean apply(int n,zombie.core.physics.WorldSimulation sim,float[] src){
        if(n>0)Pulse.rows.add(n);
        boolean fast=Light.backend.equals("fast");
        if(!Kernels.active||(!fast&&!Light.backend.equals("auto")&&!Light.backend.equals("nativevk"))||n<64||n>4096||src.length<4*n||scratch.get()!=null)return false;
        float x=sim.offsetX,y=sim.offsetY;
        float[] out=pool.get();
        float[] snapshot=input.get();
        System.arraycopy(src,0,snapshot,0,n*4);
        if(!Kernels.convert(snapshot,out,n,x,y))return false;
        Hot.physics.add(n);
        if(!reported){reported=true;Profile.note("Rust world positions active");}
        scratch.set(out);
        try{
            for(int i=0;i<n;i++){
                int k=i*4;
                var obj=sim.physicsObjectMap.get(key((int)src[k]));
                if(obj==null)continue;
                float ox=sim.offsetX,oy=sim.offsetY;
                boolean same=Float.floatToRawIntBits(ox)==Float.floatToRawIntBits(x)&&Float.floatToRawIntBits(oy)==Float.floatToRawIntBits(y);
                int t=k+1;
                // Earlier object callbacks can modify later entries or the offset.
                same&=Float.floatToRawIntBits(src[t])==Float.floatToRawIntBits(snapshot[t])
                    &&Float.floatToRawIntBits(src[t+1])==Float.floatToRawIntBits(snapshot[t+1])
                    &&Float.floatToRawIntBits(src[t+2])==Float.floatToRawIntBits(snapshot[t+2]);
                float px=same?out[3*i]:(src[k+1]+ox)+.18f;
                float py=same?out[3*i+1]:src[k+3]+oy;
                float pz=same?out[3*i+2]:Math.max(0f,src[k+2]/3f/.8164967f);
                obj.removeFromSquare();obj.setX(px);obj.setY(py);obj.setZ(pz);obj.setCurrentSquareFromPosition();
            }
            return true;
        }finally{scratch.remove();}
    }
    static final ThreadLocal<float[]> input=ThreadLocal.withInitial(()->new float[4096*4]);
    static final ThreadLocal<float[]> pool=ThreadLocal.withInitial(()->new float[4096*3]);
    public static boolean moved(Transform a,Transform b){
        if(Kernels.active&&Light.backend.equals("fast")){
            try{
                return (int)Kernels.pose.invokeExact(a.origin.x,a.origin.y,a.origin.z,a.basis.m20(),a.basis.m22(),
                    b.origin.x,b.origin.y,b.origin.z,b.basis.m20(),b.basis.m22())!=0;
            }catch(Throwable e){Kernels.disable(e);}
        }
        return Math.abs(a.origin.x-b.origin.x)>.01f||Math.abs(a.origin.z-b.origin.z)>.01f
            ||(int)a.origin.y!=(int)b.origin.y||Math.abs(a.basis.m20()-b.basis.m20())>.001f
            ||Math.abs(a.basis.m22()-b.basis.m22())>.001f;
    }
    public static boolean impulse(Object[] data,Predicate<Object> enabled){
        if(data==null)return false;
        for(Object p:data)if(p!=null&&enabled.test(p))return true;
        return false;
    }
    private static final Integer[] ids=new Integer[65536];
    public static Integer key(int i){
        if(i<128||i>=ids.length)return Integer.valueOf(i);
        Integer k=ids[i];if(k==null)ids[i]=k=Integer.valueOf(i);
        return k;
    }
}
