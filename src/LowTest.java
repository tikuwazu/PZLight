package pzlight;
import java.nio.*;
import java.util.*;
public class LowTest{
    static void check(boolean b){if(!b)throw new AssertionError();}
    public static void main(String[] args){
        var gate=new Rally.Gate();
        check(!gate.allow(3));
        for(int i=0;i<1000;i++)if(gate.allow(6))gate.record(false);
        check(gate.avoided>950);
        System.out.println("Skipped after repeated misses: "+gate.avoided+"/1000");
        check(gate.allow(12));gate.record(true);check(gate.allow(12));
        Random r=new Random(7);
        for(int n:new int[]{0,1,3,4,6,64,128,257,8192,16001}){
            float[] xy=new float[n*2];
            for(int i=0;i<250;i++){
                for(int p=0;p<xy.length;p++)xy[p]=r.nextInt(128);
                check(Rally.choose(xy,n,64,64,900)==Rally.scan(xy,0,n,64,64,900));
            }
        }
        long[] times=new long[200];Arrays.fill(times,10000000);
        times[0]=60000000;times[55]=40000000;
        check(Swap.summary(times).endsWith(",1,20.00"));
        for(int n:new int[]{32,255,256,257,1001,8192,32768}){
            byte[] rgb=new byte[3*n+1];r.nextBytes(rgb);
            ByteBuffer dst=ByteBuffer.allocate(n*4+2);dst.position(1);
            check(Loading.color(dst,rgb,null));
            for(int i=0;i<n;i++)for(int k=0;k<4;k++)check(dst.get(1+i*4+k)==(k==3?-1:rgb[1+i*3+k]));
            check(dst.position()==4*n+1&&dst.get(0)==0&&dst.get(4*n+1)==0);
            dst.position(1);byte[] bad=new byte[n+1];bad[n]=2;
            check(!Loading.indexed(dst,bad,new byte[6],null)&&dst.position()==1);
        }
        System.out.println("AI, slow frames and PNG bounds passed");
    }
}