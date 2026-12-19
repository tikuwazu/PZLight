package pzlight;
import java.util.*;
import astar.*;
import astar.datastructures.*;
public class DeepTest {
    static void ok(boolean x){if(!x)throw new AssertionError();}
    static final Random rand=new Random(451);
    static class N extends ASearchNode {
        int id;ISearchNode parent;List<N> next=new ArrayList<>();
        N(int id){this.id=id;}
        public double h(){return 0;}
        public double c(ISearchNode n){return 1;}
        public void getSuccessors(ArrayList<ISearchNode> out){out.addAll(next);}
        public ISearchNode getParent(){return parent;}
        public void setParent(ISearchNode p){parent=p;}
        public Integer keyCode(){return null;}
    }
    static class Eq extends N {
        Eq(int id){super(id);}
        public boolean equals(Object x){return x instanceof Eq e&&id==e.id;}
        public int hashCode(){return id;}
    }
    static void depth(){
        for(int n=0;n<100;n++){
            int[] w=new int[8],h=new int[8];float[][] a=new float[8][];
            w[0]=n==0?128:1+rand.nextInt(256);h[0]=n==0?72:1+rand.nextInt(256);
            for(int k=0;k<8;k++){
                if(k!=0){w[k]=Math.max(1,w[k-1]/2);h[k]=Math.max(1,h[k-1]/2);}
                a[k]=new float[w[k]*h[k]];
            }
            for(int i=0;i<a[0].length;i++)a[0][i]=rand.nextFloat();
            Work.reduce(a,w,h);
            for(int k=1;k<8;k++){
                float[] ref=new float[a[k].length];
                for(int y=0;y<h[k-1];y++)for(int x=0;x<w[k-1];x++){
                    int i=Math.min(y/2,h[k]-1)*w[k]+Math.min(x/2,w[k]-1);
                    ref[i]=Math.max(ref[i],a[k-1][y*w[k-1]+x]);
                }
                ok(Arrays.equals(ref,a[k]));
            }
        }
    }
    static volatile long sink;
    public static void main(String[] args){
        depth();
        for(int n:new int[]{0,15,4095,4096,8192,22000,131072,131073}){
            for(int j=0;j<3;j++){
                long[] a=new long[n+1];for(int i=0;i<n;i++)a[i]=j==0?rand.nextLong():j==1?rand.nextInt(7000):i;
                long[] b=a.clone();Arrays.sort(a,0,n);Work.batch(b,0,n);ok(Arrays.equals(a,b));
            }
        }
        ok(Work.budget(2048,1500)==512&&Work.budget(8000,600)==512&&Work.budget(8192,0)==1024&&Work.budget(8192,3000)==1024);
        for(int n:new int[]{0,1,2,3,4,5,6,7,8,12,16,32,63,64,65,127,128,129,256,8191,8192,16001}){
            float[] xy=new float[n*2];
            for(int j=0;j<15;j++){
                for(int i=0;i<xy.length;i++)xy[i]=j==0?0:rand.nextInt(600);
                int best=-1;float d=10000;
                for(int i=0;i<n;i++){float f=(float)(Math.pow(xy[2*i],2)+Math.pow(xy[2*i+1],2));if(f<d){best=i;d=f;}}
                ok(Rally.choose(xy,n,0,0,10000)==best);
            }
        }
        var stack=new Work.Jobs();var ref=new Stack<Object>();var l=new ArrayList<Object>();
        for(int i=0;i<250;i++)l.add(new Object());
        for(int i=0;i<10000;i++){
            Object x=l.get(rand.nextInt(l.size()));
            if(i%2==0||ref.isEmpty()){ref.add(x);stack.add(x);}
            else {int j=rand.nextInt(ref.size());ok(ref.remove(j)==stack.remove(j));}
            ok(ref.contains(x)==stack.contains(x)&&ref.contains(x)==Work.lit(ref,x,rand.nextInt(10)));
        }
        stack.clear();ok(!stack.contains(l.get(0)));
        for(int i=0;i<250;i++){Object x=l.get(i);ok(Work.remove(l,x,i));l.add(i,x);}
        var open=new OpenSet(Comparator.comparingDouble(ISearchNode::g));
        var closed=new ClosedSet(Comparator.comparingDouble(ISearchNode::g));
        N[] nodes=new N[2048];
        for(int i=0;i<nodes.length;i++){N n=nodes[i]=new N(i);open.add(n);closed.add(n);if(i!=0)n.setParent(nodes[i-1]);}
        for(N x:nodes)ok(open.getNode(x)==x&&closed.contains(x));
        ok(AStar.path(nodes[2047]).equals(Arrays.asList(nodes)));
        for(int i=0;i<200;i++){open.remove(nodes[i]);ok(open.getNode(nodes[i])==null);}
        var e=new Eq(10);open.add(e);ok(open.getNode(new Eq(10))==e);
        open.clear();closed.clear();ok(!closed.contains(nodes[0])&&open.getNode(nodes[1000])==null);
        long graph=0;
        for(int j=0;j<50;j++){
            N[] q=new N[300];for(int i=0;i<300;i++)q[i]=new N(i);
            for(int i=0;i<299;i++){q[i].next.add(q[i+1]);for(int k=0;k<5;k++)q[i].next.add(q[rand.nextInt(300)]);}
            AStar astar=new AStar();var path=astar.shortestPath(q[0],p->p==q[299]);
            ok(path!=null&&path.getFirst()==q[0]&&path.getLast()==q[299]);
            for(var p:path)graph=31*graph+((N)p).id;
        }
        System.out.println("graph="+graph);
        for(int i=0;i<2048;i++)open.add(nodes[i]);
        long[] times=new long[7];
        for(int j=-4;j<7;j++){
            long start=System.nanoTime(),val=0;
            for(int i=0;i<50000;i++)val+=((N)open.getNode(nodes[i&2047])).id;
            sink=val;if(j>=0)times[j]=System.nanoTime()-start;
        }
        Arrays.sort(times);System.out.println("open ns/query="+times[3]/50000.0+" checksum="+sink);
    }
}
