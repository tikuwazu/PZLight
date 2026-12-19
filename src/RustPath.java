package pzlight;
import java.lang.foreign.*;
import java.lang.invoke.*;
import java.util.*;
import astar.*;
import astar.datastructures.*;
import static java.lang.foreign.ValueLayout.*;

// One synchronous caller. Node references never cross the native boundary.
// Each callback may run mod code. Never repeat a search that already started.
public final class RustPath {
    static VarHandle limit,steps,queue,hashed,plain,successors;
    static MemorySegment callback;
    static final ThreadLocal<RustPath> current=new ThreadLocal<>();
    static boolean tried;
    static volatile boolean ready;
    static synchronized boolean prepare(){
        if(tried)return ready;
        tried=true;
        try{
            var access=MethodHandles.privateLookupIn(AStar.class,MethodHandles.lookup());
            limit=access.findVarHandle(AStar.class,"maxSteps",int.class);
            steps=access.findVarHandle(AStar.class,"numSearchSteps",int.class);
            queue=access.findVarHandle(AStar.class,"openSet",IOpenSet.class);
            hashed=access.findVarHandle(AStar.class,"closedSetHash",IClosedSet.class);
            plain=access.findVarHandle(AStar.class,"closedSetNoHash",IClosedSet.class);
            successors=access.findVarHandle(AStar.class,"successorNodes",ArrayList.class);
            var fn=MethodHandles.lookup().findStatic(RustPath.class,"event",MethodType.methodType(int.class,int.class,int.class,double.class));
            callback=Linker.nativeLinker().upcallStub(fn,FunctionDescriptor.of(JAVA_INT,JAVA_INT,JAVA_INT,JAVA_DOUBLE),Arena.global());
            ready=true;Light.note("Rust A* adapter ready");
        }catch(Throwable e){Light.note("Rust A* disabled "+e);}
        return ready;
    }
    public static boolean available(){
        return Light.backend.equals("path")&&Kernels.active&&(ready||prepare())&&current.get()==null;
    }
    AStar owner;IGoalNode goal;IOpenSet open;IClosedSet closed;
    ArrayList<ISearchNode> list;
    ISearchNode from,to;MemorySegment cost;Throwable error;boolean present;
    @SuppressWarnings("unchecked")
    public static ISearchNode search(AStar astar,ISearchNode start,IGoalNode end)throws Throwable{
        var a=new RustPath();
        a.owner=astar;a.goal=end;a.open=(IOpenSet)queue.get(astar);
        a.list=(ArrayList<ISearchNode>)successors.get(astar);
        try(var arena=Arena.ofConfined()){
            a.cost=arena.allocate(24,8);current.set(a);
            try{
                boolean key=start.keyCode()!=null;
                start.setDepth(0);a.open.clear();a.open.add(start);
                a.closed=(IClosedSet)(key?hashed:plain).get(astar);
                a.closed.clear();steps.set(astar,0);
                int result=(int)Kernels.route.invokeExact(callback,a.cost);
                if(a.error!=null)throw a.error;
                if(result==1){astar.bestNodeAfterSearch=a.from;return a.from;}
                if(result!=0)throw new IllegalStateException("route adapter");
                astar.bestNodeAfterSearch=a.closed.min();return null;
            }finally{current.remove();}
        }
    }
    static int event(int op,int i,double value){
        RustPath a=current.get();
        if(a==null)return -1;
        try{return a.process(op,i,value);}catch(Throwable t){a.error=t;return -1;}
    }
    int process(int op,int i,double value){
        switch(op){
        case 0:
            if(open.size()<=0)return 0;
            int max=(int)limit.get(owner);
            if(max>=0&&(int)steps.get(owner)>=max)return 0;
            from=open.poll();if(goal.inGoal(from))return 1;
            list.clear();from.getSuccessors(list);return 2;
        case 1:
            if(i>=list.size())return 0;
            to=list.get(i);
            if(to==from.getParent()||closed.contains(to))return 1;
            var known=open.getNode(to);present=known!=null;
            if(present)to=known;
            cost.set(JAVA_DOUBLE,0,from.g());cost.set(JAVA_DOUBLE,8,from.c(to));
            if(present)cost.set(JAVA_DOUBLE,16,to.g());
            return present?3:2;
        case 2:
            to.setParent(from);to.setDepth(from.getDepth()+1);
            if(present)open.remove(to);
            to.setG(value);open.add(to);return 0;
        case 3:
            closed.add(from);steps.set(owner,(int)steps.get(owner)+1);return 0;
        default:return -1;
        }
    }
}