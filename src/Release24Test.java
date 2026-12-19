package pzlight;
import org.joml.Vector3f;
import zombie.core.physics.Transform;
import java.util.*;

public final class Release24Test {
    static void check(boolean b){if(!b)throw new AssertionError();}
    static void equal(Vector3f a,Vector3f b){
        if(a==null||b==null){check(a==b);return;}
        for(int i=0;i<3;i++)check(Float.floatToRawIntBits(a.get(i))==Float.floatToRawIntBits(b.get(i)));
    }
    static Vector3f reference(Vector3f a,Vector3f b,Vector3f h,Vector3f out){
        var min=new Vector3f(h).mul(-1f);var max=new Vector3f(h);
        var delta=new Vector3f(b).sub(a);
        float low=0,high=1;
        for(int i=0;i<3;i++){
            float p=a.get(i),x=min.get(i),y=max.get(i),d=delta.get(i);
            if(Math.abs(d)<1e-6){if(p<x||p>y)return null;}
            else{
                float near=(x-p)/d,far=(y-p)/d;
                if(near>far){float v=near;near=far;far=v;}
                low=Math.max(low,near);high=Math.min(high,far);
                if(low>high)return null;
            }
        }
        return out.set(a).add(delta.mul(low));
    }
    static Vector3f vector(Random r){return new Vector3f(r.nextFloat()*20-10,r.nextFloat()*20-10,r.nextFloat()*20-10);}
    public static void main(String[] args)throws Exception{
        Random r=new Random(240);
        Transform t=new Transform(),ref=new Transform();
        for(int i=0;i<60000;i++){
            Vector3f a=vector(r),b=vector(r),h=vector(r).absolute();
            if(i%5==0)b.x=a.x;if(i%7==0)b.y=a.y;if(i%11==0)b.z=a.z;
            Vector3f x=new Vector3f(99),y=new Vector3f(99);
            equal(reference(a,b,h,x),Live.hit(a,b,h,y));equal(x,y);
            if(i%3==0)t.origin.set(a);
            if(i%5==0)t.basis.rotationXYZ(b.x,b.y,b.z);
            ref.set(t);ref.inverse();var q=Live.cached(t);
            equal(ref.origin,q.origin);check(ref.basis.equals(q.basis));
            int u=r.nextInt(600)-200,v=r.nextInt(600)-200,z=r.nextInt(100)-50;
            check(Live.inside(u,v,z,256)==(u>=0&&u<256&&v>=0&&v<256&&z>=-32&&z<=31));
        }
        check(Live.reused.sum()>0&&Live.rebuilt.sum()>0);
        var a=new ArrayList<>(List.of(new Object(),new Object()));
        var job=new Batch.Prepared(a.toArray());job.run();a.add(new Object());
        check(job.extend(a,job.ready)&&job.ready.containsKey(a.get(2)));
        Collections.swap(a,0,1);check(!job.extend(a,job.ready));
        for(String name:List.of("A.B.C","x.","x","車.車両"))for(int i=0;i<3;i++)check(Live.item(name).equals(name.substring(name.indexOf('.')+1)));
        long now=System.nanoTime();
        for(int f:new int[]{451,900,1100,1200,1300}){
            GlStream.observe(new GlStream.Memory(f,f>=1200?1:0,0,now++));
            check(GlStream.constrained()==(f==451||f==900||f==1200));
        }
        System.out.println("2.4 local transforms, segment hits, tile bounds x60000, prefix, suffix, VRAM OK");
    }
}