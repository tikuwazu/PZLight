package pzlight;
import java.lang.classfile.*;
import java.lang.classfile.instruction.*;
import java.lang.constant.*;
import java.util.*;
import static java.lang.classfile.Opcode.*;
import static java.lang.constant.ConstantDescs.*;

final class VehicleHooks {
    static final ClassDesc road=ClassDesc.of("pzlight.Road"),stats=ClassDesc.of("pzlight.VehicleStats"),
        array=ClassDesc.of("java.util.ArrayList"),list=ClassDesc.of("java.util.List"),
        type=ClassDesc.of("zombie.vehicles.VehicleType"),vector=ClassDesc.of("zombie.iso.Vector2");
    static MethodTypeDesc desc(String s){return MethodTypeDesc.ofDescriptor(s);}
    static boolean apply(CodeBuilder b,Instruction op,String key,ClassDesc owner,boolean first,boolean grid,boolean currentVehicle,boolean knownVector,
                         Map<String,Integer> local,int[] edits){
        if(grid&&key.equals("IsoChunk.AddVehicles")&&op instanceof LoadInstruction l&&l.slot()==3&&l.typeKind()==TypeKind.INT&&local.put("zoneNext",1)==null){
            b.iload(3).aload(2).aload(0).getfield(owner,"wx",CD_int).aload(0).getfield(owner,"wy",CD_int)
             .invokestatic(road,"next",MethodTypeDesc.of(CD_int,CD_int,array,CD_int,CD_int)).dup().istore(3);
            edits[0]++;return true;
        }
        if(grid&&key.equals("IsoChunk.<clinit>")&&op instanceof FieldInstruction f&&f.opcode()==PUTSTATIC&&f.name().equalsString("BaseVehicleCheckedVehicles")){
            b.invokestatic(road,"checked",MethodTypeDesc.of(array,array));edits[0]++;
        }
        if(grid&&key.equals("IsoChunk.RandomizeModel")&&op instanceof StoreInstruction s&&s.slot()==8&&s.typeKind()==TypeKind.INT&&local.put("roll",1)==null){
            // Start with the original zero index. On success the stock loop
            // ends immediately, leaving the chosen definition in local 7.
            var fallback=b.newLabel();var done=b.newLabel();
            b.with(op).fload(5).aload(4).getfield(type,"vehiclesDefinition",array)
             .invokestatic(road,"choose",desc("(FLjava/util/ArrayList;)Lzombie/vehicles/VehicleType$VehicleTypeDefinition;"))
             .dup().ifnull(fallback).astore(7).aload(4).getfield(type,"vehiclesDefinition",array)
             .invokevirtual(array,"size",MethodTypeDesc.of(CD_int)).istore(8).goto_(done)
             .labelBinding(fallback).pop().labelBinding(done);
            edits[0]++;return true;
        }
        if(first&&key.equals("QuadranglesIntersection.IsQuadranglesAreIntersected")){
            var original=b.newLabel();var hit=b.newLabel();
            var tri=MethodTypeDesc.of(CD_boolean,vector,vector.arrayType());
            b.aload(0).aload(1).invokestatic(road,"disjoint",MethodTypeDesc.of(CD_boolean,vector.arrayType(),vector.arrayType()))
             .ifeq(original).aload(0).iconst_0().aaload().aload(1).invokestatic(owner,"IsPointInTriangle",tri)
             .ifne(hit).aload(1).iconst_0().aaload().aload(0).invokestatic(owner,"IsPointInTriangle",tri)
             .ireturn().labelBinding(hit).iconst_1().ireturn().labelBinding(original);
            edits[0]++;
        }
        if(key.equals("VehicleParts.setScript")){
            if(op instanceof NewObjectInstruction obj&&obj.className().asInternalName().equals("java/util/ArrayList")){
                local.put("copy",1);return true;
            }
            if(op.opcode()==DUP&&local.getOrDefault("copy",0)==1){local.put("copy",2);return true;}
            if(op instanceof InvokeInstruction f){
                if(local.containsKey("copy")&&f.name().equalsString("<init>")&&f.type().equalsString("(Ljava/util/Collection;)V")){
                    b.invokestatic(road,"snapshot",MethodTypeDesc.of(array,ClassDesc.of("java.util.Collection")));
                    local.remove("copy");edits[0]++;return true;
                }
                if(f.name().equalsString("getPartCount")&&local.put("capacity",1)==null){
                    var done=b.newLabel();
                    b.with(op).iload(3).ifne(done).dup().aload(0).getfield(owner,"parts",list).swap()
                     .invokestatic(road,"reserve",MethodTypeDesc.of(CD_void,list,CD_int)).labelBinding(done);
                    edits[0]++;return true;
                }
            }
        }
        if(key.equals("VehicleParts.update")&&op instanceof InvokeInstruction f&&f.name().equalsString("getPartByIndex")){
            // Both original loops just checked this index against getPartCount.
            b.swap().getfield(owner,"parts",list).swap().invokeinterface(list,"get",MethodTypeDesc.of(CD_Object,CD_int))
             .checkcast(ClassDesc.of("zombie.vehicles.VehiclePart"));edits[0]++;return true;
        }
        if(currentVehicle&&key.equals("BaseVehicle.createPhysics")&&op instanceof InvokeInstruction f&&
            f.owner().asInternalName().equals("java/util/Set")&&f.name().equalsString("contains")&&local.merge("set",1,Integer::sum)==2){
            b.invokestatic(road,"enqueued",desc("(Ljava/util/Set;Ljava/lang/Object;)Z"));edits[0]++;return true;
        }
        if(grid&&key.equals("IsoChunk.AddVehicles_OnZone")&&op instanceof StoreInstruction st&&st.typeKind()==TypeKind.FLOAT&&
            (st.slot()==7||st.slot()==8)&&local.put("align"+st.slot(),1)==null){
            b.iload(st.slot()==7?5:4).invokestatic(road,"align",MethodTypeDesc.of(CD_float,CD_float,CD_int));edits[0]++;
        }
        if(knownVector&&key.equals("IsoChunk.AddVehicles_OnZonePolyline")&&op instanceof InvokeInstruction f&&f.owner().asInternalName().equals("zombie/iso/Vector2")&&f.name().equalsString("getLength")){
            if(!local.containsKey("length")){
                int slot=b.allocateLocal(TypeKind.FLOAT);local.put("length",slot);
                b.with(op).dup().fstore(slot);
            }else b.pop().fload(local.get("length"));
            edits[0]++;return true;
        }
        if((grid&&key.startsWith("IsoChunk.AddVehicles_")||key.startsWith("VehicleType."))&&op instanceof InvokeInstruction f&&f.owner().asInternalName().equals("java/lang/String")
            &&f.name().equalsString("toLowerCase")&&f.type().equalsString("()Ljava/lang/String;")){
            b.invokestatic(ClassDesc.of("pzlight.Fast"),"lower",MethodTypeDesc.of(CD_String,CD_String));edits[0]++;return true;
        }
        return false;
    }
}