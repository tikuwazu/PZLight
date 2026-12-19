package pzlight;
import java.util.*;
import java.nio.*;
import gnu.trove.list.array.TFloatArrayList;
import gnu.trove.set.hash.TIntHashSet;

// Only constructed for collectBoneFrames' private append-only working lists.
public final class FrameTimes extends TFloatArrayList {
    private TIntHashSet keys;
    private boolean ordered=true;
    private static int bits(float v){return v==0f?0:Float.floatToRawIntBits(v);}
    @Override public boolean contains(float v){
        if(_pos<16)return super.contains(v);
        if(Float.isNaN(v))return false;
        if(ordered&&v>_data[_pos-1])return false;
        if(keys==null){
            keys=new TIntHashSet(_pos*2);
            for(int i=0;i<_pos;i++)keys.add(bits(_data[i]));
        }
        return keys.contains(bits(v));
    }
    @Override public boolean add(float v){
        if(Float.isNaN(v)||(_pos>0&&Float.compare(v,_data[_pos-1])<0))ordered=false;
        if(keys!=null)keys.add(bits(v));
        return super.add(v);
    }
    @Override public void sort(){
        if(ordered)return;
        keys=null;
        if(LoadIndex.file==null||_pos<256||_pos>16384){super.sort();return;}
        byte[] data=new byte[4*_pos];
        ByteBuffer.wrap(data).asFloatBuffer().put(_data,0,_pos);
        String key=LoadIndex.key((byte)2,data);
        var order=LoadIndex.get(key);
        if(order!=null&&replay(order)){LoadIndex.bones.incrementAndGet();return;}
        // Preserve the library's NaN payload and tie handling.
        for(int i=0;i<_pos;i++)if(!Float.isFinite(_data[i])){super.sort();return;}
        var index=new gnu.trove.map.hash.TIntIntHashMap(_pos);
        for(int i=0;i<_pos;i++)index.put(bits(_data[i]),i);
        super.sort();
        if(index.size()!=_pos)return;
        int[] positions=new int[_pos];
        for(int i=0;i<_pos;i++)positions[i]=index.get(bits(_data[i]));
        LoadIndex.put(key,positions);
    }
    private boolean replay(int[] p){
        if(p.length!=_pos)return false;
        float[] result=new float[_pos];
        for(int i=0;i<_pos;i++){
            int at=p[i];if(at<0||at>=_pos)return false;
            float v=_data[at];
            if(!Float.isFinite(v)||(i>0&&!(v>result[i-1])))return false;
            result[i]=v;
        }
        System.arraycopy(result,0,_data,0,_pos);return true;
    }
}
