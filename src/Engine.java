package pzlight;
import java.lang.classfile.*;
import java.lang.classfile.instruction.*;
import java.lang.constant.*;
import java.util.*;
import static java.lang.classfile.Opcode.*;
import static java.lang.constant.ConstantDescs.*;
final class Engine {
    static final String SWAP="org/lwjgl/glfw/GLFW"; static final String FPS="zombie/FPSTracking";
    // Entry stack: frame, register. Never hoist either field across Lua calls or yields.
    static void register24(CodeBuilder b){
        var frame=ClassDesc.of("se.krka.kahlua.vm.LuaCallFrame");
        var coroutine=ClassDesc.of("se.krka.kahlua.vm.Coroutine");
        b.swap().dup().getfield(frame,"coroutine",coroutine).getfield(coroutine,"objectStack",CD_Object.arrayType())
         .swap().getfield(frame,"localBase",CD_int).dup2_x1().pop2().iadd().aaload();
    }
    static final Map<String,String> hashes=Map.ofEntries(
        Map.entry("zombie/iso/IsoMovingObject","5C48B89651BB18AF44C0FFB227776240A88F4652AC6DAFDBD6C4D092C959BF9A"),
        Map.entry("zombie/scripting/ScriptBucketCollection","61BA45EA197992413AF259C3736820D1669A5678F577F661956D0C3E8FBF9781"),
        Map.entry("zombie/vehicles/VehicleType","A258E7F3258796FA44C1041F0D2661EE6B3929C6044699ED15A8CF5B5A105B83"),
        Map.entry("zombie/vehicles/QuadranglesIntersection","6B443A5835695FB83C208676AA5B85DB33FCCA2D7E4B10B50B48852E55096BB2"),
        Map.entry("zombie/scripting/objects/VehicleScript","0995C905048FD64A2F611D6C46710DA07E1DB85E4DA334DABC5B73ACBB28C45F"),
        Map.entry("zombie/iso/IsoMetaGrid","DC5207FA777F9FFE83A125BE133EB58C4F83BA503523081128EE38065759F80C"),
        Map.entry("zombie/core/textures/TextureID","DF67F3B84AC3CDB2C8E71E854857EB69F2850B2A075A0D623CDE83BDA3C06C1B"),
        Map.entry("viewpoint/addons/lua/ExportEnv","0C5E741A6D724262793CCF749207BE473CEDD240A81EB2B893A71C7E0A329969"),
        Map.entry("viewpoint/game/TableReads","166EEF71FB35BD7E8F49A95A40ECFEE7740CB07CC69DC43E6E8B2886A63D6175"),
        Map.entry("zombie/characters/ZombieGroup","28DECBFDC3AFC4A48AA686C11819700CC6F5A88AB3CEB77D2AE1F3FDAC121867"),
        Map.entry("se/krka/kahlua/integration/expose/caller/MethodCaller","511BA515B1D0E6ACD1671AEA0195D37E3302EB7E992C73543A5844D6A5A6D098"),
        Map.entry("zombie/Lua/LuaEventManager","086405E9384B84542AFC432F52CF6E470BFF8F7AD629F5D8FA738C0670484583"),
        Map.entry("zombie/vehicles/VehicleParts","2F9E7C579A921D922F587AFA254E1BE01C4381207C775C492429E9790283D9AA"),
        Map.entry("viewpoint/world/ChunkWalk","6DEC0D5BF3EAD30B61CFE7A08513521A40262732E3BF3F0B469E131CDF8AD2ED"),
        Map.entry("se/krka/kahlua/vm/KahluaThread","8586DD96BF2F71D9B28D5DD75E01A21D4616FC8556503D79133289379859821C"),
        Map.entry("zombie/core/skinnedmodel/advancedanimation/AnimState","24A10DB6D34C457E56D8EBCF5ED1E42356D35400C3513422636E1672DFAA0FE0"),
        Map.entry("zombie/util/PZXmlUtil","5007BCB0F2AD16ABDDFA85EA65AD577B2CEC187497A31608865A92D35392D167"),
        Map.entry("se/krka/kahlua/vm/LuaCallFrame","5262C43F69D463803A0DC1605E4E0EDB8A6AE4D768B62C58FEAAB141A1C3C890"),
        Map.entry("zombie/core/skinnedmodel/model/jassimp/ImportedSkeleton","BC7BF45B16291D1631F960A3C7C0BC196DB581B5969E80404F720503EB653DD8"),
        Map.entry("se/krka/kahlua/vm/Coroutine","B0ECB5F6F004ED43E356D5177403FEE4B190E58F659709CC34B9BC89BEB6DFA4"),
        Map.entry("se/krka/kahlua/integration/expose/MethodArguments","9F8D5CFEBB0BB6E994FECC3F4307D204AF2502E644FCB2D30D4B068ACA39D5D6"),
        Map.entry("se/krka/kahlua/converter/KahluaConverterManager","D2293D6B953C17D3E9F7849B3403A35FC04EC5A76F8D138D8FBD778F5ACCD15C"),
        Map.entry("zombie/Lua/Event","09F43A09CD5B1C430057ED833CF19FCAB1EFE19E1432D38733E0F1DCF9E3B286"),
        Map.entry("zombie/iso/IsoCell","46D715E0AE656A2D5F7F6E36FADF8D3A538A9DC57C2555C534E66B7E17256A0F"),Map.entry("zombie/core/VBO/GLVertexBufferObject","06DB10A82FE636A253EEA1DC37F6376C3F2A680B4D46FA1A1421EAC0B0F8028D"),Map.entry("zombie/core/SpriteRenderer$RingBuffer","C50A46274331398BA2168A33F9B87D2D164301CC239C238830F6BD8588DFC8C3"),Map.entry("zombie/core/textures/PNGDecoder","B9BC18A4A1A969C93520B5E78729AEDBDA46A819846AF6A4328D04F143769D1D"),        Map.entry("zombie/fileSystem/FileSystemImpl","6486A2122FF3BC51AD502BB2DF0A6AD4B19F112D0C885B8B802F05096C52AE84"),
        Map.entry("zombie/core/textures/TextureIDAssetManager","59FBF0AE907F0FF052977F2E22121B1315488F8F5C860AE1F255A04C012D26F1"),
        Map.entry("zombie/gameStates/GameLoadingState","CD148FBAD663F060C33915D8994C66D00DD1C9B220C551E5C9C5DC936A81CFA2"),
        Map.entry("zombie/gameStates/MainScreenState","9F17E1516C62ECA74E83D8A7CB838221F72D9E6514AD2FAC1F200FB7834EE5C1"),
        Map.entry("zombie/gameStates/IngameState","33BE11F3BB736B611A2EF18BF693CB59524E049F7D01D0E6B268285804F9C3C9"),Map.entry("zombie/core/textures/ImageData","A19C0DC062BE96B38D552EFB5A40AAB365360D5BF66D95730CF621144F833B59"),Map.entry("zombie/core/physics/WorldSimulation","F41D89D8C1FAFD21F35B4ECD3AC3917FC58A6B9F5BBBE26404EF5C035238C09A"), Map.entry("zombie/vehicles/BaseVehicle","354B166DB919F8DE692A5327B7AFD01FEFDBFB8021F0C99E2B2B44A3FE606DE3"), Map.entry("viewpoint/platform/Shaders$Source","DA54D3EB2F642288DE87F4BEEE75474DF24A340855D35E0A19C2082578CD1041"),Map.entry(SWAP,"F32400D666AB0DE59CDABB5D87F8ECF58773AFCA6E75FA40211E83EF5B84EA77"),
        Map.entry("zombie/ai/ZombieGroupManager","B71F2892ADE8E7F19C99E0F49FC1A2A69310E4ECA0F75DC7F0E120E2FBDFD6D2"),
        Map.entry("zombie/iso/LightingJNI","4C9103B4D2979520B2EE5EA013F5F62870D2789D777D3A205B4B04F91830B245"),
        Map.entry("zombie/CollisionManager","9C34A078A33CA7C4F8C79DB367D0631B532CCCB37C26DF4B4209BEAEB0F1EF01"),
        Map.entry("zombie/iso/WorldStreamer","B5163E2BD2BED1F4383CFBB53582F2C60184D932202BC6A6B5CBC0CA44D87D8B"),
        Map.entry("astar/AStar","F851CE7B0ED01E3971ADC3C98777DBE23CB37C785C438AD5F02B20A471566E82"),
        Map.entry("astar/datastructures/OpenSet","B2E3AA3EC2360D0E4DE6F44BA89C89F069A0E875BD72D9FB31AB3E0A7AD5E896"),
        Map.entry("astar/datastructures/ClosedSet","7ED46749370B1D86D3612D9577F2CAB78753C4B47BE8FB67CA74E244ABBCB1FB"),
        Map.entry("viewpoint/render/FarOcclusion","C0BDAB605C51D653FCB65152B0EFC136A4C154C991DBA3265FF64D40D56E346D"),
        Map.entry("viewpoint/render/ModelBatches","EFA76AE68C25DC7021503E08388361AA4E2837EC81EF3258ABC47489E016121C"),
        Map.entry("zombie/iso/IsoUtils","CA57014EB89ECD6B28CF97A8F9F087D2CCBC64922B87DCE9B39E4D4FE810187B"),
        Map.entry("zombie/iso/Vector2","9D6C5BB38AB9DFE5EAB3EDF7BA02F0F2442F0D84DB4D330F494F528F198B6CE9"),
        Map.entry("zombie/iso/IsoChunkMap","7A64D736A95BA700AFD2916AD7A93875CE39CE9390F7B1EA14197D1E90DB49E4"),
        Map.entry("zombie/iso/IsoWorld","E17F9D3266154E7715237656612832123A9032E7BB9FF73AE7A29ECDF73374DF"),
        Map.entry("zombie/iso/IsoGridSquare","B8CEF32A10BB76433BAD174397B51F1A046BE1EEF47997DC1E79DD8547D726C5"),
        Map.entry("zombie/iso/IsoChunk","B069A07B79DC86D2A1133DFF187FDCDE904E1FE9A9D2F066B877B9EA0EA31AF8"),
        Map.entry("zombie/core/textures/Texture","AAEFAF09C5E572BF88B4D58D3A982884D206B89014F24F371558E906AD27A642"),
        Map.entry("zombie/core/skinnedmodel/advancedanimation/AnimCondition","45FE7B7D863E8D34E4793DFD70D1B3A0664A94B02056FB7EA810C7AA9CE81F93"),
        Map.entry("zombie/scripting/ScriptParser","5F33328E2551FD40797697C15A9381B770FB547AC027F199E7DFC9172AC78F87"),
        Map.entry("zombie/scripting/ScriptBucket","DC7A234F0D1FB162EF6B6CE316F16D13D87A52A93D863016ABC7A7B9BA41D4DC"),
        Map.entry("zombie/scripting/ScriptBucket$Template","16D6F672B8A21768AF2E9989F4612ED070C2569AEE3D9A41FE38D8A1F497123F"),
        Map.entry("zombie/ZomboidFileSystem","9F902CC912C7802A08F80614F5F8D3B74F249FC5F2C0204EB759F2E74DDA175E"),
        Map.entry("zombie/characters/action/ActionGroup","4F2B8EE84016EDAA351712B409E6F94ABA22DC37A27A75F238D87C00151F4893"),
        Map.entry("zombie/core/skinnedmodel/ModelManager","9BD955DED08C284DD1E1A5F39C84DD8576E7A46186B3C6FDF69EF4B12D8709E5"),
        Map.entry("zombie/FPSTracking","977AF7037F45C547BC6F07FBDC9A546D7EDE441CE8E2AC38FE857A247AF05EC1")

    );
    // Steam BuildID 27379912. Earlier build retained in hashes. Keep the exact fingerprints separate.
    static final Map<String,String> build27379912=Map.ofEntries(
        Map.entry("zombie/core/textures/PNGDecoder","582968DA7F6109D332D44A309D5F451900F50DD0643ABFC8B992AA794C728B92"),
        Map.entry("zombie/fileSystem/FileSystemImpl","A270FFFE2E1B907217D05FD4669A57CAEEBB31FA378403A50EF818F8B44B75BD"),
        Map.entry("zombie/core/textures/TextureIDAssetManager","6AB065661A55BB5EF3EC699A89D8E516BC412BF9962064ABB10DB890D7F4CCB0"),
        Map.entry("zombie/gameStates/GameLoadingState","0E585BB9BB8F531E64E2E15CC0268A98638BF663FF1BDF10FB89AA42511721FB"),
        Map.entry("zombie/gameStates/MainScreenState","B52C1FC22D992DABF6C89696B7B6BCD4490E47DB1FEDCA509D1C80D60FB8CEB0"),
        Map.entry("zombie/gameStates/IngameState","5E7FDCE7079C36CA1A5B9BCE41045CA6E42B27886B6A2F89AD3DE00E469A1112"),
        Map.entry("zombie/core/textures/ImageData","4B8797219FCAA731CC992A5F4BEEEB0EA242D5C967CC549FF3CAD685FAF83F35"),
        Map.entry("zombie/vehicles/BaseVehicle","D26E15D4A0BE400591B6B3DE6B35F91FE10CE68FB48BD2000A73D7CD122FDB6E"),
        Map.entry("zombie/ai/ZombieGroupManager","451F416F92A75097914A5F9B878DC8C79D1DD88346E4EDFFBBACB06EBC38CB6A"),
        Map.entry("zombie/iso/LightingJNI","6A839218BC04838A6F7D91AE589B52B000C9215D84720049BADD8777B258CB43"),
        Map.entry("zombie/CollisionManager","EA272243366B7F565C60CA31A9DBEE5E8C110B013CE7D2C2D9DF62A4AFFAE5D3"),
        Map.entry("zombie/iso/WorldStreamer","3A7CE36389CE900264682145A96C7B34CFEA782793B393C839FFA44B68754FE0"),
        Map.entry("astar/AStar","4D126FBBBB3B4E595C1FFEABBF03193D912FF5FE56138193272B37DCD1EFC63E"),
        Map.entry("zombie/iso/IsoChunkMap","3E3005B2F68A01603CE750BE543B8A03D7F4C5994128041F0DD8B6835B70D818"),
        Map.entry("zombie/iso/IsoWorld","48AE74ECC050A8013937FB467A2A5BA9681DE2B652823C0C029CAB7529FA02A5"),
        Map.entry("zombie/iso/IsoGridSquare","18DF2AEE0B4DDADC394ACD6FF2E6ED036210D1C671531312282C1B0154FA2AD7"),
        Map.entry("zombie/iso/IsoChunk","257ABF277D84885A96ED6AFBA03788FA4743FF7088A984D996BEF2EACAC76BAD"),
        Map.entry("zombie/core/textures/Texture","33182D8ECB605DBBC0C0B7D7463074BFB8667ABCE6FFB5ED8E3E0B24E9B94958"),
        Map.entry("zombie/ZomboidFileSystem","D0FD5F975BC3B94D1721BCD7F485C3E0068D1CDB66BAF68D6DD2D18AF37EE39D"),
        Map.entry("zombie/characters/action/ActionGroup","6EBE6F4047987115271C33A6FB55BB5417D55F81074985E347475522FBBBF721"),
        Map.entry("zombie/core/skinnedmodel/ModelManager","1E8E2B3B8534AE6C0AD0E73DB7E4E15AB8595650BAC74F0120C70C84C0CB924A")
    );
    static final ClassDesc FAST=ClassDesc.of("pzlight.Fast");
    static byte[] patch(String n,ClassLoader loader,byte[] bytes)throws Exception{
        if(!Light.matches(n,bytes)){Light.note("skip "+n+" (version or mod)");return null;}
        if(Class.forName("pzlight.Fast",false,loader)!=Fast.class || Class.forName("pzlight.Meter",false,loader)!=Meter.class)
            throw new IllegalStateException("different loader");
        if(Class.forName("pzlight.Work",false,loader)!=Work.class || (n.endsWith("ZombieGroupManager") && loader!=Light.class.getClassLoader())){Light.note("skip "+n+" (class loader)");return null;}
        if(n.endsWith("/SpriteRenderer$RingBuffer")&&!IsoBatch.supported(loader))throw new IllegalStateException("unknown sprite format");
        var cf=ClassFile.of(ClassFile.ClassHierarchyResolverOption.of(ClassHierarchyResolver.ofResourceParsing(loader).cached()));
        int[] edits={0},labels={0};
        boolean noConversion=n.endsWith("/KahluaConverterManager")&&IsoBatch.known(loader,n+"$1","02EF2C2E34AB792E48EDFAA18ACF128BC018C2D7AC6FD12D0975792467938AE2");
        boolean profiler22=n.equals("zombie/Lua/Event")&&IsoBatch.known(loader,"zombie/GameProfiler","0667A2E92F487973DBB83F50B63B4168D23E591988EB389310EEFF757777CE8C");
        boolean items22=n.equals("zombie/iso/IsoCell")&&HexFormat.of().withUpperCase().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(bytes)).equals("46D715E0AE656A2D5F7F6E36FADF8D3A538A9DC57C2555C534E66B7E17256A0F");
        ClassDesc pulse=ClassDesc.of("pzlight.Pulse"),batch=ClassDesc.of("pzlight.Batch");
        boolean currentVehicle=n.equals("zombie/vehicles/BaseVehicle")&&HexFormat.of().withUpperCase().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(bytes)).equals(build27379912.get(n));
        boolean grid21=n.equals("zombie/iso/IsoChunk")&&HexFormat.of().withUpperCase().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(bytes)).equals(build27379912.get(n));
        boolean knownVector=grid21&&IsoBatch.known(loader,"zombie/iso/Vector2",hashes.get("zombie/iso/Vector2"));
        boolean transform24=currentVehicle&&IsoBatch.known(loader,"zombie/core/physics/Transform","358F5134BEB0EA3845FD6AE839AF8A9B09C925E091CD2C73FD4984C1D827565F");
        boolean frame24=n.endsWith("/KahluaThread")&&IsoBatch.known(loader,"se/krka/kahlua/vm/LuaCallFrame",hashes.get("se/krka/kahlua/vm/LuaCallFrame"));
        boolean script24=n.endsWith("/ScriptBucketCollection")&&IsoBatch.known(loader,"zombie/scripting/ScriptManager","F27BE7978B3A6756D7F11ECC2CEFC09FBC08641113DFBD241702A3D2B1D0CFFC");
        ClassDesc live=ClassDesc.of("pzlight.Live");
        String simple=n.substring(n.lastIndexOf('/')+1);
        byte[] result=cf.transformClass(cf.parse(bytes),(cb,el)->{
            if(!(el instanceof MethodModel m)){cb.with(el);return;}
            String method=m.methodName().stringValue();
            String key=simple+"."+method;
            ClassDesc ownerType=ClassDesc.ofInternalName(n),work=ClassDesc.of("pzlight.Work");
            ClassDesc list=ClassDesc.of("java.util.ArrayList"),node=ClassDesc.of("astar.ISearchNode");
            ClassDesc lua=ClassDesc.of("pzlight.LuaOps");
            ClassDesc hot=ClassDesc.of("pzlight.Hot");
            ClassDesc meth=ClassDesc.of("java.lang.reflect.Method");
            if(key.equals("MethodCaller.<init>"))cb.withField("pzlightPlan",hot,ClassFile.ACC_PRIVATE|ClassFile.ACC_FINAL|ClassFile.ACC_SYNTHETIC);
            if(currentVehicle&&!Light.off.contains("physics")){
                ClassDesc vec=ClassDesc.of("org.joml.Vector3f"),pose=ClassDesc.of("zombie.core.physics.Transform");
                if(method.equals("getModelInfoForPart")){
                    cb.transformMethod(m,(mb,x)->{
                        if(x instanceof CodeModel)mb.withCode(b->b.aload(0).getfield(ownerType,"models",list).aload(1)
                            .invokestatic(live,"model",m.methodTypeSymbol().insertParameterTypes(0,list)).areturn());
                        else mb.with(x);
                    });edits[0]++;return;
                }
                if(transform24&&method.equals("getLocalPos")&&m.methodTypeSymbol().equals(MethodTypeDesc.of(vec,CD_float,CD_float,CD_float,vec))){
                    cb.transformMethod(m,(mb,x)->{
                        if(x instanceof CodeModel)mb.withCode(b->b.aload(0).getfield(ownerType,"jniTransform",pose)
                            .fload(1).fload(2).aload(4).invokestatic(live,"local",MethodTypeDesc.of(vec,pose,CD_float,CD_float,vec)).areturn());
                        else mb.with(x);
                    });edits[0]++;return;
                }
                if(method.equals("getIntersectPoint")&&m.methodTypeSymbol().equals(MethodTypeDesc.of(vec,vec,vec,vec,vec))){
                    cb.transformMethod(m,(mb,x)->{
                        if(x instanceof CodeModel)mb.withCode(b->b.aload(1).aload(2).aload(3).aload(4)
                            .invokestatic(live,"hit",m.methodTypeSymbol()).areturn());
                        else mb.with(x);
                    });edits[0]++;return;
                }
            }
            if(key.equals("VehicleScript.getPartById")&&m.methodType().equalsString("(Ljava/lang/String;)Lzombie/scripting/objects/VehicleScript$Part;")){
                cb.transformMethod(m,(mb,x)->{
                    if(x instanceof CodeModel)mb.withCode(b->b.aload(0).getfield(ownerType,"parts",list).aload(1)
                        .invokestatic(VehicleHooks.road,"part",VehicleHooks.desc("(Ljava/util/ArrayList;Ljava/lang/String;)Lzombie/scripting/objects/VehicleScript$Part;")).areturn());
                    else mb.with(x);
                });edits[0]++;return;
            }
            if(key.equals("IsoChunk.getGridSquare")&&m.methodType().equalsString("(III)Lzombie/iso/IsoGridSquare;")&&
                grid21){
                // 8x8 levels. Read the live level array, never an earlier tile.
                var cells=ClassDesc.of("zombie.iso.IsoGridSquare").arrayType(2);
                cb.transformMethod(m,(mb,x)->{
                    if(x instanceof CodeModel)mb.withCode(b->{
                        var outside=b.newLabel();
                        b.iload(1).iload(2).ior().bipush(-8).iand().ifne(outside)
                         .iload(3).aload(0).getfield(ownerType,"maxLevel",CD_int).if_icmpgt(outside)
                         .aload(0).getfield(ownerType,"minLevel",CD_int).istore(4)
                         .iload(3).iload(4).if_icmplt(outside)
                         .iload(3).iload(4).isub().istore(4).iload(4).iflt(outside)
                         .aload(0).getfield(ownerType,"squares",cells).astore(5)
                         .iload(4).aload(5).arraylength().if_icmpge(outside)
                         .aload(5).iload(4).aaload().iload(2).iconst_3().ishl().iload(1).ior().aaload().areturn()
                         .labelBinding(outside).aconst_null().areturn();
                    });else mb.with(x);
                });edits[0]++;return;
            }
            if(key.equals("LuaCallFrame.stackClear")&&m.methodType().equalsString("(II)V")){
                cb.transformMethod(m,(mb,x)->{
                    if(x instanceof CodeModel)mb.withCode(b->{
                        var done=b.newLabel();
                        b.iload(1).iload(2).if_icmpgt(done).aload(0).getfield(ownerType,"localBase",CD_int)
                         .iload(1).iload(2).aload(0).getfield(ownerType,"coroutine",ClassDesc.of("se.krka.kahlua.vm.Coroutine"))
                         .getfield(ClassDesc.of("se.krka.kahlua.vm.Coroutine"),"objectStack",CD_Object.arrayType())
                         .invokestatic(lua,"frameClear",MethodTypeDesc.ofDescriptor("(III[Ljava/lang/Object;)V")).labelBinding(done).return_();
                    });else mb.with(x);
                });edits[0]++;return;
            }
            if(key.equals("Coroutine.stackClear")&&m.methodType().equalsString("(II)V")){
                cb.transformMethod(m,(mb,x)->{
                    if(x instanceof CodeModel)mb.withCode(b->b.aload(0).getfield(ownerType,"objectStack",CD_Object.arrayType())
                        .iload(1).iload(2).invokestatic(lua,"clear",MethodTypeDesc.ofDescriptor("([Ljava/lang/Object;II)V")).return_());
                    else mb.with(x);
                });edits[0]++;return;
            }
            if(key.equals("WorldSimulation.compareTransform")){
                cb.transformMethod(m,(mb,x)->{
                    if(x instanceof CodeModel)mb.withCode(b->b.aload(1).aload(2).invokestatic(ClassDesc.of("pzlight.Physics"),"moved",m.methodTypeSymbol()).ireturn());
                    else mb.with(x);
                });edits[0]++;return;
            }
            if(key.equals("OpenSet.getNode")){
                cb.transformMethod(m,(mb,x)->{
                    if(x instanceof CodeModel)mb.withCode(b->b.aload(0).getfield(ownerType,"qa",list).aload(1)
                        .invokestatic(work,"find",MethodTypeDesc.of(CD_Object,list,CD_Object)).checkcast(node).areturn());
                    else mb.with(x);
                });edits[0]++;
                return;
            }
            if(key.equals("FarOcclusion.pyramid")){
                cb.transformMethod(m,(mb,x)->{
                    if(x instanceof CodeModel)mb.withCode(b->b.aload(0).getfield(ownerType,"levels",CD_float.arrayType(2))
                        .aload(0).getfield(ownerType,"levelWide",CD_int.arrayType()).aload(0).getfield(ownerType,"levelHigh",CD_int.arrayType())
                        .invokestatic(work,"reduce",MethodTypeDesc.ofDescriptor("([[F[I[I)V")).return_());
                    else mb.with(x);
                }); edits[0]++;return;
            }
            if(key.equals("ZombieGroupManager.findNearestGroup")){
                cb.transformMethod(m,(mb,x)->{
                    if(x instanceof CodeModel)mb.withCode(b->b.aload(0).getfield(ownerType,"groups",list)
                        .fload(1).fload(2).fload(3).invokestatic(ClassDesc.of("pzlight.Rally"),"closest",
                            MethodTypeDesc.ofDescriptor("(Ljava/util/ArrayList;FFF)Lzombie/characters/ZombieGroup;")).areturn());
                    else mb.with(x);
                });edits[0]++;return;
            }
            String alloc=switch(key){
                case "OpenSet.<init>","ClosedSet.<init>" -> "java/util/ArrayList";
                case "ImportedSkeleton.collectBoneFrames" -> "gnu/trove/list/array/TFloatArrayList";
                case "WorldStreamer.<init>" -> "java/util/Stack";
                default -> "";
            };
            ClassDesc replacement=simple.equals("ImportedSkeleton")?ClassDesc.of("pzlight.FrameTimes"):ClassDesc.of("pzlight.Work$"+(simple.equals("WorldStreamer")?"Jobs":"Nodes"));
            var saved=new HashMap<String,Integer>();
            int site=Light.off.contains("meter")||
                ((key.equals("BaseVehicle.createPhysics")||key.equals("BaseVehicle.addToWorld"))&&!m.methodType().equalsString("(Z)V"))||
                (key.equals("VehicleType.getRandomVehicleType")&&m.methodTypeSymbol().parameterCount()!=2)
                ?-1:Profile.site(key);
            Label[] packed={null};int[] indexWrites={0};
            cb.transformMethod(m,MethodTransform.transformingCode((b,e)->{
                if(key.equals("Event.trigger")&&e instanceof InvokeDynamicInstruction call&&call.name().equalsString("makeConcatWithConstants")&&call.type().equalsString("(Ljava/lang/String;)Ljava/lang/String;")){
                    if(profiler22){
                        // profile() returns null when the stock profiler is off.
                        // Check per callback so in-event toggles remain visible.
                        var active=b.newLabel();var end=b.newLabel();
                        b.invokestatic(ClassDesc.of("zombie.GameProfiler"),"isRunning",MethodTypeDesc.of(CD_boolean))
                         .ifne(active).pop().aconst_null().goto_(end).labelBinding(active)
                         .invokestatic(lua,"eventLabel",MethodTypeDesc.of(CD_String,CD_String)).labelBinding(end);
                    }else b.invokestatic(lua,"eventLabel",MethodTypeDesc.of(CD_String,CD_String));
                    labels[0]++;return;
                }
                if(key.equals("MethodArguments.put")&&e instanceof FieldInstruction field&&field.opcode()==PUTFIELD&&field.name().equalsString("returnValues")){
                    // Substitute bulk clear; original loop runs zero iterations.
                    b.with(e).aload(0).getfield(ownerType,"params",CD_Object.arrayType()).aconst_null()
                        .invokestatic(ClassDesc.of("java.util.Arrays"),"fill",MethodTypeDesc.ofDescriptor("([Ljava/lang/Object;Ljava/lang/Object;)V"));
                    saved.put("clear",1);edits[0]++;return;
                }
                if(saved.containsKey("clear")&&e instanceof Instruction ins&&ins.opcode()==ICONST_0){
                    saved.remove("clear");b.aload(0).getfield(ownerType,"params",CD_Object.arrayType()).arraylength();edits[0]++;return;
                }
                ClassDesc gl=ClassDesc.of("pzlight.GlStream"),bb=ClassDesc.of("java.nio.ByteBuffer");
                if(Light.backend.equals("nativevk")&&key.equals("SpriteRenderer$RingBuffer.drawElements")&&e instanceof InvokeInstruction draw&&draw.owner().asInternalName().equals("org/lwjgl/opengl/GL12")&&draw.name().equalsString("glDrawRangeElements")&&draw.type().equalsString("(IIIIIJ)V")){
                    b.invokestatic(ClassDesc.of("pzlight.VkDraw"),"draw",draw.typeSymbol());edits[0]++;return;
                }
                if(key.equals("SpriteRenderer$RingBuffer.next")&&e instanceof InvokeInstruction call&&call.name().equalsString("map")&&call.owner().asInternalName().equals("zombie/core/VBO/GLVertexBufferObject")){
                    b.invokestatic(gl,"map",MethodTypeDesc.of(bb,ClassDesc.of("zombie.core.VBO.GLVertexBufferObject")));edits[0]++;return;
                }
                if(key.equals("SpriteRenderer$RingBuffer.next")&&e instanceof Instruction done&&done.opcode()==RETURN){
                    b.aload(0).getfield(ownerType,"currentIndices",ClassDesc.of("java.nio.ShortBuffer"))
                     .invokestatic(gl,"begin",MethodTypeDesc.ofDescriptor("(Ljava/nio/ShortBuffer;)V"));edits[0]++;
                }
                if(key.equals("SpriteRenderer$RingBuffer.add")){
                    if(e instanceof StoreInstruction st&&st.opcode()==ASTORE&&st.slot()==5){
                        b.with(e);
                        packed[0]=b.newLabel();
                        b.aload(1).aload(5).aload(4).aload(0).getfield(ownerType,"currentIndices",ClassDesc.of("java.nio.ShortBuffer"))
                            .aload(0).getfield(ownerType,"vertexCursor",CD_int)
                            .invokestatic(ClassDesc.of("pzlight.IsoBatch"),"write",MethodTypeDesc.ofDescriptor("(Lzombie/core/textures/TextureDraw;Ljava/lang/Object;Ljava/nio/FloatBuffer;Ljava/nio/ShortBuffer;I)Z"))
                            .ifne(packed[0]);
                        return;
                    }
                    if(e instanceof InvokeInstruction call&&call.owner().asInternalName().equals("java/nio/ShortBuffer")&&call.name().equalsString("put"))indexWrites[0]++;
                    if(indexWrites[0]==12&&e instanceof Instruction ins&&ins.opcode()==POP&&packed[0]!=null){
                        b.with(e).labelBinding(packed[0]);edits[0]++;packed[0]=null;return;
                    }
                }
                ClassDesc load=ClassDesc.of("pzlight.Loading");
                boolean speed=!Light.off.contains("load");
                if(e instanceof Instruction op){
                    boolean first=!saved.containsKey("!first");
                    if(first)saved.put("!first",0);
                    if(first&&items22&&(key.equals("IsoCell.getChunk")&&m.methodType().equalsString("(II)Lzombie/iso/IsoChunk;")||
                            key.equals("IsoCell.getGridSquare")&&m.methodType().equalsString("(III)Lzombie/iso/IsoGridSquare;"))){
                        boolean square=method.equals("getGridSquare");
                        var original=b.newLabel();
                        if(square)b.getstatic(ClassDesc.of("zombie.network.GameServer"),"server",CD_boolean).ifne(original);
                        b.getstatic(ClassDesc.of("zombie.characters.IsoPlayer"),"numPlayers",CD_int).iconst_1().if_icmpne(original)
                         .aload(0).iload(1).iload(2);
                        if(square)b.iload(3);
                        b.invokestatic(live,square?"square":"chunk",m.methodTypeSymbol().insertParameterTypes(0,ownerType)).areturn().labelBinding(original);
                        edits[0]++;
                    }
                    if(op instanceof InvokeInstruction v){
                        if(key.equals("IsoMovingObject.setMovingSquare")&&v.owner().asInternalName().equals("java/util/ArrayList")&&v.name().equalsString("contains")){
                            b.invokestatic(live,"member",MethodTypeDesc.of(CD_boolean,list,CD_Object));edits[0]++;return;
                        }
                        if(key.equals("ScriptBucketCollection.getScript")){
                            if(script24&&v.name().equalsString("getItemName")){
                                b.invokestatic(live,"item",v.typeSymbol());edits[0]++;return;
                            }
                            if(v.name().equalsString("contains")&&v.owner().asInternalName().equals("java/lang/String")){
                                // Both literal "." checks. indexOf(char) avoids the CharSequence conversion.
                                var absent=b.newLabel();var end=b.newLabel();
                                b.pop().bipush(46).invokevirtual(CD_String,"indexOf",MethodTypeDesc.of(CD_int,CD_int))
                                 .iflt(absent).iconst_1().goto_(end).labelBinding(absent).iconst_0().labelBinding(end);
                                edits[0]++;return;
                            }
                        }
                        if(frame24&&key.equals("KahluaThread.luaMainloop")&&v.owner().asInternalName().equals("se/krka/kahlua/vm/LuaCallFrame")
                           &&v.name().equalsString("get")&&v.type().equalsString("(I)Ljava/lang/Object;")){
                            register24(b);edits[0]++;return;
                        }
                    }
                    if(!Light.off.contains("physics")&&VehicleHooks.apply(b,op,key,ownerType,first,grid21,currentVehicle,knownVector,saved,edits))return;
                    if(first&&key.equals("KahluaThread.getClassMetatable")){
                        // Positive hits need a single lookup. A cached null still
                        // follows containsKey, including the stock negative cache.
                        var miss=b.newLabel();
                        b.aload(0).getfield(ownerType,"cachedMetatables",ClassDesc.of("java.util.Map"))
                         .aload(1).invokeinterface(ClassDesc.of("java.util.Map"),"get",MethodTypeDesc.of(CD_Object,CD_Object))
                         .dup().ifnull(miss).checkcast(ClassDesc.of("se.krka.kahlua.vm.KahluaTable")).areturn()
                         .labelBinding(miss).pop();edits[0]++;
                    }
                    if(key.equals("IsoCell.getVehicles")&&op.opcode()==ARETURN&&!Light.off.contains("meter")){
                        b.invokestatic(pulse,"vehicle",MethodTypeDesc.of(CD_void));edits[0]++;
                    }
                    if(first&&items22&&key.equals("IsoCell.addToProcessItems")&&m.methodType().equalsString("(Ljava/util/ArrayList;)V")){
                        var original=b.newLabel();
                        b.getstatic(ClassDesc.of("zombie.network.GameClient"),"client",CD_boolean).ifne(original)
                         .aload(0).getfield(ownerType,"processItems",list)
                         .aload(0).getfield(ownerType,"processItemsRemove",ClassDesc.of("java.util.Set"))
                         .aload(1).invokestatic(batch,"insert",MethodTypeDesc.ofDescriptor("(Ljava/util/ArrayList;Ljava/util/Set;Ljava/util/ArrayList;)Z"))
                         .ifeq(original).return_().labelBinding(original);edits[0]++;
                    }
                    if(first&&grid21&&key.equals("IsoChunk.doLoadGridsquare")){
                        int slot=b.allocateLocal(TypeKind.REFERENCE);saved.put("lights22",slot);
                        b.aconst_null().astore(slot);
                    }
                    if(key.equals("IsoMetaGrid.savePart")){
                        // Pack four room flags without four unpredictable branches.
                        if(op instanceof BranchInstruction branch&&op.opcode()==IFEQ&&saved.containsKey("bit")){
                            int bit=saved.remove("bit");
                            b.loadConstant(bit).imul().iload(10).ior().istore(10).goto_(branch.target());
                            edits[0]++;return;
                        }
                        if(op instanceof FieldInstruction fi&&fi.opcode()==GETFIELD&&fi.owner().asInternalName().equals("zombie/iso/RoomDef")){
                            int mask=switch(fi.name().stringValue()){case "explored"->1;case "lightsActive"->2;case "doneSpawn"->4;default->0;};
                            if(mask!=0)saved.put("bit",mask);
                        }
                    }
                    if(key.equals("ZombieGroupManager.preupdate")&&Light.memberJobs()){
                        var ai=ClassDesc.of("pzlight.MemberMath");
                        if(first){b.invokestatic(ai,"begin",MethodTypeDesc.of(CD_void));edits[0]++;}
                        if(op.opcode()==RETURN){b.invokestatic(ai,"end",MethodTypeDesc.of(CD_void));edits[0]++;}
                    }
                    if(key.equals("MethodCaller.<init>")&&op.opcode()==RETURN){
                        b.aload(0).aload(0).getfield(ownerType,"method",meth)
                        .invokestatic(hot,"link",MethodTypeDesc.of(hot,meth)).putfield(ownerType,"pzlightPlan",hot);
                        edits[0]++;
                    }
                    if(op instanceof FieldInstruction field){
                        if(grid21&&key.equals("IsoChunk.doLoadGridsquare")&&field.opcode()==GETFIELD&&field.owner().asInternalName().equals("zombie/iso/IsoCell")&&field.name().equalsString("roomLights")){
                            int slot=b.allocateLocal(TypeKind.REFERENCE);saved.put("roomIndex",slot);
                            b.with(e).dup().astore(saved.get("lights22")).dup().aload(0).getfield(ownerType,"roomLights",list)
                             .invokestatic(batch,"rooms",MethodTypeDesc.of(ClassDesc.of("java.util.IdentityHashMap"),list,list)).astore(slot);
                            edits[0]++;return;
                        }
                        if(key.equals("LuaEventManager.<clinit>")&&op.opcode()==PUTSTATIC&&field.name().equalsString("EventMap")){
                            var hm=ClassDesc.of("java.util.HashMap");
                            b.invokestatic(hot,"eventIndex",MethodTypeDesc.of(hm,hm));edits[0]++;
                        }
                        if(key.equals("VehicleParts.<init>")&&op.opcode()==PUTFIELD&&field.name().equalsString("parts")){
                            b.invokestatic(batch,"parts",MethodTypeDesc.ofDescriptor("(Ljava/util/List;)Ljava/util/List;"));edits[0]++;
                        }
                        if(key.equals("VehicleParts.<init>")&&op.opcode()==PUTFIELD&&field.name().equalsString("partsById")){
                            var map=ClassDesc.of("java.util.Map");
                            b.invokestatic(hot,"partsIndex",MethodTypeDesc.of(map,map));edits[0]++;
                        }
                    }
                    if(first&&speed&&key.equals("PZXmlUtil.parseXmlInternal")){
                        var orig=b.newLabel();
                        b.aload(0).getstatic(ownerType,"documentBuilders",ClassDesc.of("java.lang.ThreadLocal"))
                        .invokestatic(ClassDesc.of("pzlight.AnimCache"),"open",MethodTypeDesc.ofDescriptor("(Ljava/lang/String;Ljava/lang/ThreadLocal;)Lorg/w3c/dom/Element;"))
                        .dup().ifnull(orig).areturn().labelBinding(orig).pop();edits[0]++;
                    }
                    if(key.equals("KahluaConverterManager.<init>")&&op instanceof FieldInstruction fi&&fi.opcode()==PUTFIELD&&
                        (fi.name().equalsString("luatoJavaCache")||fi.name().equalsString("javaToLuaCache"))){
                        b.invokestatic(lua,"front",MethodTypeDesc.ofDescriptor("(Ljava/util/Map;)Ljava/util/Map;")).with(e);edits[0]++;return;
                    }
                    if(site==19&&(first||op instanceof ReturnInstruction)){
                        b.loadConstant(first?1:0).invokestatic(ClassDesc.of("pzlight.Profile"),"world",MethodTypeDesc.of(CD_void,CD_boolean));
                    }
                    if(site>=0){
                        if(first){
                            int clock=b.allocateLocal(TypeKind.LONG);
                            saved.put("clock",clock);
                            if(site==40&&grid21){
                                int before=b.allocateLocal(TypeKind.INT);saved.put("carsBefore",before);
                                b.aload(0).getfield(ownerType,"vehicles",list).invokestatic(VehicleHooks.stats,"size",MethodTypeDesc.of(CD_int,list)).istore(before);
                            }
                            b.invokestatic(ClassDesc.of("java.lang.System"),"nanoTime",MethodTypeDesc.of(CD_long)).lstore(clock);
                        }
                        if(op instanceof ReturnInstruction){
                            if(site==40&&grid21)b.lload(saved.get("clock")).aload(0).getfield(ownerType,"wx",CD_int)
                                .aload(0).getfield(ownerType,"wy",CD_int).iload(saved.get("carsBefore")).aload(0).getfield(ownerType,"vehicles",list)
                                .invokestatic(VehicleHooks.stats,"chunk",MethodTypeDesc.of(CD_void,CD_long,CD_int,CD_int,CD_int,list));
                            if(site==50)b.lload(saved.get("clock")).aload(1).invokestatic(VehicleHooks.stats,"lua",MethodTypeDesc.of(CD_void,CD_long,CD_String));
                            b.lload(saved.get("clock")).loadConstant(site).invokestatic(ClassDesc.of("pzlight.Profile"),"finish",MethodTypeDesc.of(CD_void,CD_long,CD_int));
                        }
                    }
                    if(first&&Light.backend.equals("nativevk")&&key.equals("GLFW.glfwDestroyWindow")){
                        b.invokestatic(ClassDesc.of("pzlight.VkDraw"),"shutdown",MethodTypeDesc.of(CD_void));edits[0]++;
                    }
                    if(first&&key.equals("SpriteRenderer$RingBuffer.render")){
                        b.aload(0).getfield(ownerType,"currentIndices",ClassDesc.of("java.nio.ShortBuffer"))
                         .invokestatic(gl,"end",MethodTypeDesc.ofDescriptor("(Ljava/nio/ShortBuffer;)V"));edits[0]++;
                    }
                    if(first&&key.equals("GLVertexBufferObject.map")&&m.methodType().equalsString("()Ljava/nio/ByteBuffer;")){
                        var orig=b.newLabel();
                        b.aload(0).aload(0).getfield(ownerType,"buffer",bb).aload(0).getfield(ownerType,"size",CD_long)
                         .aload(0).getfield(ownerType,"type",CD_int).aload(0).getfield(ownerType,"mapped",CD_boolean)
                         .invokestatic(gl,"reuse",MethodTypeDesc.of(bb,CD_Object,bb,CD_long,CD_int,CD_boolean))
                         .dup().ifnull(orig).dup().aload(0).swap().putfield(ownerType,"buffer",bb)
                         .aload(0).iconst_1().putfield(ownerType,"mapped",CD_boolean)
                         .aload(0).iconst_0().putfield(ownerType,"cleared",CD_boolean).areturn().labelBinding(orig).pop();edits[0]++;
                    }
                    if(first&&key.equals("AStar.search")&&Light.backend.equals("path")){
                        var old=b.newLabel();
                        ClassDesc rt=ClassDesc.of("pzlight.RustPath");
                        b.invokestatic(rt,"available",MethodTypeDesc.of(CD_boolean)).ifeq(old)
                         .aload(0).aload(1).aload(2).invokestatic(rt,"search",MethodTypeDesc.ofDescriptor("(Lastar/AStar;Lastar/ISearchNode;Lastar/IGoalNode;)Lastar/ISearchNode;"))
                         .areturn().labelBinding(old);edits[0]++;
                    }
                    if(first&&Light.streamJobs()){
                        if(key.equals("IsoChunk.SafeWrite")&&m.methodType().equalsString("(IILjava/nio/ByteBuffer;)V")){
                            b.iload(0).iload(1).invokestatic(ClassDesc.of("pzlight.StreamRead"),"invalidate",MethodTypeDesc.ofDescriptor("(II)V"));edits[0]++;
                        }
                        if(key.equals("WorldStreamer.quit")||key.equals("WorldStreamer.stop")||key.equals("WorldStreamer.create")){
                            b.invokestatic(ClassDesc.of("pzlight.StreamRead"),"reset",MethodTypeDesc.of(CD_void));edits[0]++;
                        }
                    }
                    int phase=-1;
                    if(first&&key.equals("IngameState.exit"))phase=5;
                    if(key.equals("MainScreenState.enter")&&op.opcode()==RETURN)phase=0;
                    if(key.equals("GameLoadingState.enter")&&first)phase=1;
                    if(key.equals("GameLoadingState.exit")&&first)phase=3;
                    if(key.equals("IngameState.enter")&&op.opcode()==RETURN)phase=4;
                    if(key.equals("GameLoadingState.render")&&op instanceof FieldInstruction fi&&fi.opcode()==PUTSTATIC&&fi.name().equalsString("showedClickToSkip"))phase=2;
                    if(phase>=0){b.loadConstant(phase).invokestatic(load,"stage",MethodTypeDesc.of(CD_void,CD_int));edits[0]++;}
                    if(speed&&key.equals("FileSystemImpl.<init>")&&op instanceof InvokeInstruction call&&call.name().equalsString("newFixedThreadPool")){
                        b.invokestatic(load,"workers",MethodTypeDesc.of(CD_int,CD_int));edits[0]++;
                    }
                    if(speed&&key.equals("TextureIDAssetManager.waitFileTask")&&op instanceof ConstantInstruction ci&&ci.constantValue() instanceof Long l&&(l==52428800L||l==67108864L||l==20L)){
                        if(l==20L)b.invokestatic(load,"delay",MethodTypeDesc.of(CD_long));
                        else b.loadConstant(l).invokestatic(load,"cap",MethodTypeDesc.of(CD_long,CD_long));edits[0]++;return;
                    }
                    if(speed&&key.equals("ZomboidFileSystem.searchFolders")&&op instanceof InvokeInstruction y&&y.name().equalsString("yield")){
                        b.invokestatic(load,"folder",MethodTypeDesc.of(CD_void));edits[0]++;return;
                    }
                    if(speed&&first&&(key.equals("ScriptParser.parseTokens")||key.equals("ScriptParser.stripComments"))){
                        var original=b.newLabel();
                        b.aload(0).invokestatic(load,method.equals("parseTokens")?"tokens":"comments",m.methodTypeSymbol())
                         .dup().ifnull(original).areturn().labelBinding(original).pop();edits[0]++;
                    }
                    if(first&&key.equals("PNGDecoder.copyPALtoRGBA")){
                        var old=b.newLabel();
                        b.aload(1).aload(2).aload(0).getfield(ownerType,"palette",CD_byte.arrayType()).aload(0).getfield(ownerType,"paletteA",CD_byte.arrayType())
                          .invokestatic(load,"indexed",MethodTypeDesc.ofDescriptor("(Ljava/nio/ByteBuffer;[B[B[B)Z")).ifeq(old).return_().labelBinding(old);edits[0]++;
                    }
                    if(first&&key.equals("PNGDecoder.copyRGBtoRGBA")){
                        var old=b.newLabel();
                        b.aload(1).aload(2).aload(0).getfield(ownerType,"transPixel",CD_byte.arrayType())
                          .invokestatic(load,"color",MethodTypeDesc.ofDescriptor("(Ljava/nio/ByteBuffer;[B[B)Z")).ifeq(old).return_().labelBinding(old);edits[0]++;
                    }
                    if(first&&key.equals("PNGDecoder.unfilterPaeth")){
                        var old=b.newLabel();
                        b.aload(1).aload(2).aload(0).getfield(ownerType,"bytesPerPixel",CD_int)
                          .invokestatic(load,"filter",MethodTypeDesc.ofDescriptor("([B[BI)Z")).ifeq(old).return_().labelBinding(old);edits[0]++;
                    }
                    if(speed&&first&&key.equals("ImageData.performPreMultipliedAlpha")&&m.methodType().equalsString("(Lzombie/core/textures/MipMapLevel;)V")){
                        var old=b.newLabel();
                        b.aload(1).invokestatic(load,"alpha",MethodTypeDesc.ofDescriptor("(Lzombie/core/textures/MipMapLevel;)Z")).ifeq(old).return_().labelBinding(old);edits[0]++;
                    }
                    if(speed&&first&&key.equals("ImageData.scaleMipLevelAverage")){
                        var old=b.newLabel();
                        b.aload(1).aload(2).invokestatic(load,"reduce",MethodTypeDesc.ofDescriptor("(Lzombie/core/textures/MipMapLevel;Lzombie/core/textures/MipMapLevel;)Z")).ifeq(old).return_().labelBinding(old);edits[0]++;
                    }
                }
                if(key.equals("ImageData.scaleMipLevelMaxAlpha")&&e instanceof FieldInstruction mip&&mip.name().equalsString("TL_generateMipMaps")){
                    var old=b.newLabel();
                    b.aload(1).aload(2).aload(0).getfield(ownerType,"preserveTransparentColor",CD_boolean)
                        .invokestatic(ClassDesc.of("pzlight.Mip"),"run",MethodTypeDesc.ofDescriptor("(Lzombie/core/textures/MipMapLevel;Lzombie/core/textures/MipMapLevel;Z)Z"))
                        .ifeq(old).return_().labelBinding(old);edits[0]++;
                }
                if(key.equals("Shaders$Source.<init>")&&e instanceof FieldInstruction ff&&ff.opcode()==PUTFIELD&&ff.name().equalsString("text")){
                    b.invokestatic(ClassDesc.of("pzlight.Shaders"),"apply",MethodTypeDesc.of(CD_String,CD_String));edits[0]++;
                }
                if(e instanceof NewObjectInstruction obj&&obj.className().asInternalName().equals(alloc)){
                    b.new_(replacement);edits[0]++;return;
                }
                if(key.equals("AStar.path")&&e instanceof Instruction ret&&ret.opcode()==ARETURN){
                    b.dup().invokestatic(ClassDesc.of("java.util.Collections"),"reverse",MethodTypeDesc.ofDescriptor("(Ljava/util/List;)V"));edits[0]++;
                }
                if(e instanceof InvokeInstruction f){
                    String owner=f.owner().asInternalName(), fn=f.name().stringValue();
                    if(key.equals("IsoMetaGrid.savePart")&&owner.equals("zombie/iso/RoomDef")&&fn.equals("isRoofFixed"))saved.put("bit",8);
                    if(profiler22&&key.equals("Event.trigger")&&owner.equals("zombie/GameProfiler")&&fn.equals("profile")){
                        var active=b.newLabel();var end=b.newLabel();
                        b.dup().ifnonnull(active).pop2().aconst_null().goto_(end).labelBinding(active).with(e).labelBinding(end);return;
                    }
                    if(key.equals("ExportEnv.onMain")&&fn.equals("get")&&owner.equals("java/util/function/Supplier")){
                        b.with(e).dup().aload(0).getfield(ownerType,"id",CD_String).invokestatic(pulse,"expected",MethodTypeDesc.of(CD_void,CD_Object,CD_String));edits[0]++;return;
                    }
                    if(grid21&&key.equals("IsoChunk.doLoadGridsquare")&&owner.equals("java/util/ArrayList")&&fn.equals("clear")&&saved.containsKey("roomIndex")&&saved.put("once22",1)==null){
                        b.aload(saved.get("lights22")).invokestatic(batch,"prepare",MethodTypeDesc.of(CD_void,list));edits[0]++;
                    }
                    if((key.equals("Texture.getSharedTextureInternal")||key.equals("Texture.getTexture"))&&owner.equals("java/lang/String")&&fn.equals("replace")&&f.type().equalsString("(Ljava/lang/CharSequence;Ljava/lang/CharSequence;)Ljava/lang/String;")){
                        b.invokestatic(batch,"replace",f.typeSymbol().insertParameterTypes(0,CD_String));edits[0]++;return;
                    }
                    if(!Light.off.contains("meter")){
                        int stage=switch(owner+"."+fn){
                            case "zombie/Lua/MapObjects.loadGridSquare","zombie/Lua/MapObjects.newGridSquare" -> grid21&&method.equals("doLoadGridsquare")?34:-1;
                            case "zombie/erosion/ErosionMain.LoadGridsquare" -> grid21&&method.equals("doLoadGridsquare")?35:-1;
                            case "zombie/core/physics/Bullet.getObjectPhysics" -> key.equals("WorldSimulation.updateInternal")?36:-1;
                            case "zombie/core/physics/Bullet.getVehiclePhysics" -> key.equals("WorldSimulation.updateInternal")?37:-1;
                            case "org/lwjgl/opengl/GL11.glTexImage2D" -> simple.equals("TextureID")?38:-1;
                            case "org/lwjgl/opengl/GL11.glTexSubImage2D" -> simple.equals("TextureID")?39:-1;
                            default -> -1;
                        };
                        if(stage>=0){
                            int stamp=b.allocateLocal(TypeKind.LONG);
                            b.invokestatic(ClassDesc.of("java.lang.System"),"nanoTime",MethodTypeDesc.of(CD_long)).lstore(stamp)
                             .with(e).lload(stamp).loadConstant(stage).invokestatic(ClassDesc.of("pzlight.Profile"),"finish",MethodTypeDesc.of(CD_void,CD_long,CD_int));
                            edits[0]++;
                            if(stage!=36)return;
                            saved.put("read22",1);
                        }
                    }
                    // Decode the private VM operands in place. No cached instructions
                    // or dependence on a closure remaining unchanged between ticks.
                    if(!Light.off.contains("meter")&&key.equals("IsoChunkMap.updateInternal")&&owner.equals("java/util/concurrent/locks/ReentrantLock")&&fn.equals("lock")){
                        int clock=b.allocateLocal(TypeKind.LONG);
                        b.invokestatic(ClassDesc.of("java.lang.System"),"nanoTime",MethodTypeDesc.of(CD_long)).lstore(clock)
                         .with(e).lload(clock).loadConstant(27).invokestatic(ClassDesc.of("pzlight.Profile"),"finish",MethodTypeDesc.of(CD_void,CD_long,CD_int));
                        edits[0]++;return;
                    }
                    if(key.equals("KahluaThread.luaMainloop")&&owner.equals(n)&&f.opcode()==INVOKESTATIC&&f.type().equalsString("(I)I")){
                        switch(fn){
                            case "getA8" -> {b.loadConstant(6).iushr().loadConstant(255).iand();edits[0]++;return;}
                            case "getB9" -> {b.loadConstant(23).iushr();edits[0]++;return;}
                            case "getC9" -> {b.loadConstant(14).iushr().loadConstant(511).iand();edits[0]++;return;}
                            case "getBx" -> {b.loadConstant(14).iushr();edits[0]++;return;}
                            case "getSBx" -> {b.loadConstant(14).iushr().loadConstant(131071).isub();edits[0]++;return;}
                        }
                    }
                    if(speed&&key.equals("AnimState.Parse")&&owner.equals("zombie/ZomboidFileSystem")&&fn.equals("resolveAllFiles")){
                        b.with(e).dup().invokestatic(ClassDesc.of("pzlight.AnimCache"),"prefetch",MethodTypeDesc.ofDescriptor("([Ljava/lang/String;)V"));edits[0]++;return;
                    }
                    if(key.equals("PZXmlUtil.parseXml")&&owner.equals("zombie/ZomboidFileSystem")&&fn.equals("resolveRelativePath")){
                        b.with(e).aload(3).invokestatic(ClassDesc.of("pzlight.XmlParent"),"resolve",MethodTypeDesc.of(CD_String,CD_String,CD_String));
                        edits[0]++;return;
                    }
                    if(key.equals("IsoCell.ProcessRemoveItems")&&owner.equals("java/util/ArrayList")&&fn.equals("removeAll")){
                        b.invokestatic(lua,"removeItems",MethodTypeDesc.ofDescriptor("(Ljava/util/ArrayList;Ljava/util/Collection;)Z"));edits[0]++;return;
                    }
                    if(grid21&&key.equals("IsoChunk.doLoadGridsquare")&&owner.equals("java/util/ArrayList")&&fn.equals("contains")&&saved.containsKey("roomIndex")){
                        b.aload(saved.remove("roomIndex")).invokestatic(hot,"registered",
                          MethodTypeDesc.of(CD_boolean,list,CD_Object,ClassDesc.of("java.util.IdentityHashMap")));
                        edits[0]++;return;
                    }
                    if(key.equals("ZombieGroup.update")&&owner.equals("zombie/iso/IsoUtils")&&fn.equals("DistanceToSquared")&&f.type().equalsString("(FFFF)F")){
                        b.invokestatic(ClassDesc.of("pzlight.MemberMath"),"dist",f.typeSymbol());edits[0]++;return;
                    }
                    if(noConversion&&key.equals("KahluaConverterManager.fromJavaToLua")&&fn.equals("getJavaCache")){
                        var custom=b.newLabel();
                        b.with(e).dup().getstatic(ownerType,"NULL_CONVERTER",ClassDesc.of("se.krka.kahlua.converter.JavaToLuaConverter"))
                         .if_acmpne(custom).pop().aload(1).areturn().labelBinding(custom);
                        edits[0]++;return;
                    }
                    if(key.equals("TableReads.rawget")&&owner.equals("java/util/Map")&&fn.equals("get")){
                        // At this point Viewpoint has already handled live reload and null keys.
                        b.aload(0).invokestatic(lua,"viewRead",MethodTypeDesc.ofDescriptor("(Ljava/util/Map;Ljava/lang/Object;Lse/krka/kahlua/j2se/KahluaTableImpl;)Ljava/lang/Object;")).areturn();
                        edits[0]++;return;
                    }
                    if(key.equals("ChunkWalk.<init>")&&owner.equals("java/lang/Math")&&fn.equals("floorDiv")&&f.type().equalsString("(II)I")){
                        b.pop().iconst_3().ishr();edits[0]++;return;
                    }
                    if(key.equals("MethodCaller.call")&&owner.equals("java/lang/reflect/Method")&&fn.equals("invoke")){
                        var fallback=b.newLabel();var done=b.newLabel();
                        b.aload(0).getfield(ownerType,"pzlightPlan",hot).aload(0).getfield(ownerType,"method",meth)
                         .aload(1).aload(3).invokestatic(hot,"accepts",MethodTypeDesc.of(CD_boolean,hot,meth,CD_Object,CD_Object.arrayType()))
                         .ifeq(fallback).pop2().pop().aload(0).getfield(ownerType,"pzlightPlan",hot).aload(1).aload(3)
                         .invokestatic(hot,"access",MethodTypeDesc.of(CD_Object,hot,CD_Object,CD_Object.arrayType()))
                         .goto_(done).labelBinding(fallback).with(e).labelBinding(done);
                        edits[0]++;return;
                    }
                    if(key.equals("KahluaThread.luaMainloop")&&owner.equals(n)&&fn.equals("getRegisterOrConstant")){
                        // Reuse local slots across the eight private dispatch sites.
                        int proto=saved.computeIfAbsent("rkproto",t->b.allocateLocal(TypeKind.REFERENCE));
                        int index=saved.computeIfAbsent("rkindex",t->b.allocateLocal(TypeKind.INT));
                        int frame=saved.computeIfAbsent("rkframe",t->b.allocateLocal(TypeKind.REFERENCE));
                        var constant=b.newLabel();var end=b.newLabel();
                        b.astore(proto).istore(index).astore(frame).pop()
                         .iload(index).loadConstant(256).if_icmpge(constant)
                         .aload(frame).iload(index);
                        if(frame24)register24(b);else b.invokevirtual(ClassDesc.of("se.krka.kahlua.vm.LuaCallFrame"),"get",MethodTypeDesc.of(CD_Object,CD_int));
                        b.goto_(end)
                         .labelBinding(constant).aload(proto).getfield(ClassDesc.of("se.krka.kahlua.vm.Prototype"),"constants",CD_Object.arrayType())
                         .iload(index).loadConstant(256).isub().aaload().labelBinding(end);
                        edits[0]++;return;
                    }
                    if(key.equals("KahluaThread.pcallvoid")&&owner.equals("java/lang/System")&&fn.equals("arraycopy")){
                        b.invokestatic(hot,"args",f.typeSymbol());edits[0]++;return;
                    }
                    if(key.equals("ChunkWalk.models")&&owner.equals("java/util/ArrayList")&&fn.equals("addAll")){
                        b.invokestatic(hot,"models",f.typeSymbol().insertParameterTypes(0,list));edits[0]++;return;
                    }
                    if(key.equals("Event.trigger")&&fn.equals("contains")&&owner.equals("java/util/ArrayList")){
                        b.iload(5).invokestatic(lua,"present",MethodTypeDesc.ofDescriptor("(Ljava/util/ArrayList;Ljava/lang/Object;I)Z"));
                        edits[0]++;return;
                    }
                    if(key.equals("Event.trigger")&&fn.equals("protectedCallVoid")&&owner.equals("se/krka/kahlua/integration/LuaCaller")&&!Light.off.contains("meter")){
                        int timer=b.allocateLocal(TypeKind.LONG),visits=b.allocateLocal(TypeKind.LONG);
                        b.invokestatic(pulse,"before",MethodTypeDesc.of(CD_long)).lstore(visits).invokestatic(ClassDesc.of("java.lang.System"),"nanoTime",MethodTypeDesc.of(CD_long)).lstore(timer)
                            .with(e).lload(timer).aload(6).aload(0).getfield(ownerType,"name",CD_String)
                            .lload(visits).invokestatic(pulse,"sample",MethodTypeDesc.ofDescriptor("(JLse/krka/kahlua/vm/LuaClosure;Ljava/lang/String;J)V"));
                        edits[0]++;return;
                    }
                    if(key.equals("KahluaConverterManager.fromLuaToJava")&&owner.equals("java/util/Map")&&fn.equals("get")&&saved.put("primitive",1)==null){
                        b.invokestatic(lua,"primitive",MethodTypeDesc.ofDescriptor("(Ljava/util/Map;Ljava/lang/Object;)Ljava/lang/Object;"));edits[0]++;return;
                    }
                    if(speed&&key.equals("ZomboidFileSystem.getRelativeFile")&&owner.equals("java/net/URI")&&fn.equals("relativize")){
                        b.invokestatic(load,"relative",MethodTypeDesc.ofDescriptor("(Ljava/net/URI;Ljava/net/URI;)Ljava/net/URI;"));edits[0]++;return;
                    }
                    if(key.equals("IsoCell.CanBuildingSquareOccludePlayer")&&owner.equals("java/awt/Rectangle")){
                        if(fn.equals("setBounds")&&f.type().equalsString("(IIII)V")){
                            b.invokestatic(ClassDesc.of("pzlight.IsoBatch"),"bounds",MethodTypeDesc.ofDescriptor("(Ljava/awt/Rectangle;IIII)V"));edits[0]++;return;
                        }
                        if(fn.equals("contains")&&f.type().equalsString("(II)Z")){
                            b.invokestatic(ClassDesc.of("pzlight.IsoBatch"),"inside",MethodTypeDesc.ofDescriptor("(Ljava/awt/Rectangle;II)Z"));edits[0]++;return;
                        }
                    }
                    if(!alloc.isEmpty()&&owner.equals(alloc)&&fn.equals("<init>")){
                        b.invokespecial(replacement,"<init>",f.typeSymbol());edits[0]++;return;
                    }
                    if(key.equals("AStar.path")&&fn.equals("addFirst")&&owner.equals("java/util/ArrayList")){
                        b.invokevirtual(list,"add",MethodTypeDesc.of(CD_boolean,CD_Object)).pop();edits[0]++;return;
                    }
                    if(key.equals("AStar.path")&&fn.equals("add")&&f.type().equalsString("(ILjava/lang/Object;)V")){
                        b.swap().pop().invokevirtual(list,"add",MethodTypeDesc.of(CD_boolean,CD_Object)).pop();edits[0]++;return;
                    }
                    if(key.equals("IsoChunk.LoadFromDiskOrBufferInternal")&&owner.equals("java/util/zip/CRC32")&&Light.streamJobs()){
                        if(fn.equals("update")&&f.type().equalsString("([BII)V")){
                            int slot=b.allocateLocal(TypeKind.LONG);saved.put("crc20",slot);
                            b.invokestatic(ClassDesc.of("pzlight.StreamRead"),"checksum",MethodTypeDesc.ofDescriptor("(Ljava/util/zip/CRC32;[BII)J")).lstore(slot);
                            edits[0]++;return;
                        }
                        if(fn.equals("getValue")&&saved.containsKey("crc20")){
                            b.pop().lload(saved.get("crc20"));edits[0]++;return;
                        }
                    }
                    if(key.equals("IsoChunk.SafeRead")&&owner.equals("java/io/FileInputStream")&&fn.equals("read")&&f.type().equalsString("([B)I")&&Light.streamJobs()){
                        b.aload(4).invokestatic(ClassDesc.of("pzlight.StreamRead"),"read",MethodTypeDesc.ofDescriptor("(Ljava/io/FileInputStream;[BLjava/io/File;)I"));edits[0]++;return;
                    }
                    if(key.equals("IsoChunk.SafeRead")&&owner.equals("zombie/ChunkMapFilenames")&&fn.equals("getFilename")&&!Light.off.contains("jobs")){
                        b.with(e).dup().iload(0).iload(1).invokestatic(ClassDesc.of("pzlight.StreamRead"),"observe",MethodTypeDesc.ofDescriptor("(Ljava/io/File;II)V"));edits[0]++;return;
                    }
                    if(key.equals("WorldStreamer.addJob")&&owner.equals("java/util/concurrent/ConcurrentLinkedQueue")&&fn.equals("add")){
                        b.with(e).iload(2).iload(3).invokestatic(ClassDesc.of("pzlight.StreamRead"),"schedule",MethodTypeDesc.ofDescriptor("(II)V"));edits[0]++;return;
                    }
                    if(key.equals("WorldSimulation.updateInternal")&&owner.equals("zombie/core/physics/Bullet")&&fn.equals("getObjectPhysics")){
                        var original=b.newLabel();
                        if(!saved.containsKey("read22"))b.with(e);
                        b.dup().aload(0).aload(0).getfield(ownerType,"ff",CD_float.arrayType())
                         .invokestatic(ClassDesc.of("pzlight.Physics"),"apply",MethodTypeDesc.ofDescriptor("(ILzombie/core/physics/WorldSimulation;[F)Z"))
                         .ifeq(original).pop().return_().labelBinding(original);edits[0]++;return;
                    }
                    if(key.equals("CollisionManager.resolveContactsInternal")&&fn.equals("remove")&&owner.equals("java/util/List")){
                        b.iload(12).invokestatic(work,"remove",MethodTypeDesc.ofDescriptor("(Ljava/util/List;Ljava/lang/Object;I)Z"));edits[0]++;return;
                    }
                    if(key.equals("LightingJNI.checkLights")&&fn.equals("contains")&&owner.equals("java/util/Stack")){
                        b.iload(2).invokestatic(work,"lit",MethodTypeDesc.ofDescriptor("(Ljava/util/Stack;Ljava/lang/Object;I)Z"));edits[0]++;return;
                    }
                    if(key.equals("ModelBatches.order")&&fn.equals("sort")&&owner.equals("java/util/Arrays")){
                        b.invokestatic(work,"batch",f.typeSymbol());edits[0]++;return;
                    }
                    if(key.equals("WorldSimulation.updateInternal")&&owner.equals("java/lang/Integer")&&fn.equals("valueOf")){
                        b.invokestatic(ClassDesc.of("pzlight.Physics"),"key",f.typeSymbol());edits[0]++;return;
                    }
                    if(key.equals("BaseVehicle.applyAllImpulsesFromProneCharacters")&&owner.equals("zombie/util/list/PZArrayUtil")&&fn.equals("contains")){
                        b.invokestatic(ClassDesc.of("pzlight.Physics"),"impulse",f.typeSymbol());edits[0]++;return;
                    }
                    if(key.equals("GLFW.glfwSwapBuffers")&&fn.equals("invokePV")){b.with(e).invokestatic(ClassDesc.of("java.lang.System"),"nanoTime",MethodTypeDesc.of(CD_long)).invokestatic(ClassDesc.of("pzlight.Swap"),"tick",MethodTypeDesc.of(CD_void,CD_long));edits[0]++;return;}
                    if(key.equals("FPSTracking.frameStep")&&fn.equals("nanoTime")){
                        b.with(e).dup2().invokestatic(ClassDesc.of("pzlight.Meter"),"tick",MethodTypeDesc.of(CD_void,CD_long));
                        edits[0]++;return;
                    }
                    if(owner.equals("java/lang/String")){
                        String target=switch(key){
                            case "Texture.processFilePath","IsoWorld.LoadTileDefinitions","IsoGridSquare.DoCutawayShaderSprite","AnimCondition.parse" -> fn.equals("replaceAll")?"replace":null;
                            case "IsoChunk.AddVehicles" -> fn.equals("replaceFirst")?"first":null;
                            case "ScriptBucket.CreateFromTokenPP","ScriptBucket$Template.CreateFromTokenPP","ScriptParser.readBlock" -> fn.equals("split")?"split":null;
                            case "ZomboidFileSystem.getString","ZomboidFileSystem.getAbsolutePath","ZomboidFileSystem.isKnownFile","ActionGroup.findState","ModelManager.createModelKey","ModelManager.createModelKey2","ModelManager.getAnimationAsset" -> fn.equals("toLowerCase")?"lower":null;
                            default -> null;
                        };
                        if(target!=null){
                            b.invokestatic(FAST,target,f.typeSymbol().insertParameterTypes(0,CD_String));edits[0]++;return;
                        }
                    }
                    if(key.equals("IsoChunkMap.getGridSquareDirect")||key.equals("IsoChunkMap.getChunkForGridSquare")){
                        // Both axes were already checked for non-negative values, chunk side = 8.
                        if(fn.equals("chunkMapSquareToChunkMapChunkXY")){b.iconst_3().ishr();edits[0]++;return;}
                        if(fn.equals("chunkMapSquareToChunkSquareXY")){b.swap().pop().bipush(7).iand();edits[0]++;return;}
                    }
                    if(owner.equals("java/lang/Math")){
                        if(fn.equals("pow")&&(simple.equals("IsoUtils")||key.equals("Vector2.distanceTo"))){
                            // All exponents in these exact class revisions are 2.0.
                            b.pop2().dup2().dmul();edits[0]++;return;
                        }
                        if(key.equals("Vector2.rotate")&&(fn.equals("sin")||fn.equals("cos"))){
                            if(saved.containsKey(fn)){b.pop2().dload(saved.get(fn));edits[0]++;}
                            else {int slot=b.allocateLocal(TypeKind.DOUBLE);saved.put(fn,slot);b.with(e).dup2().dstore(slot);}
                            return;
                        }
                    }
                }
                b.with(e);
            }));
        });
        if((n.equals("astar/AStar")&&edits[0]!=(Light.backend.equals("path")?3:2))||(n.endsWith("/TextureIDAssetManager")&&edits[0]!=2))throw new IllegalStateException("pair mismatch");
        if(n.endsWith("/SpriteRenderer$RingBuffer")&&edits[0]!=(Light.backend.equals("nativevk")?6:5))throw new IllegalStateException("incomplete ring hooks");
        if(n.equals("zombie/Lua/Event")&&labels[0]!=2)throw new IllegalStateException("labels");
        if(n.endsWith("/ImportedSkeleton")&&edits[0]!=2)throw new IllegalStateException("times");
        if(n.equals("zombie/Lua/Event")&&edits[0]!=(Light.off.contains("meter")?2:4))throw new IllegalStateException("event hooks");
        if(n.endsWith("/MethodArguments")&&edits[0]!=2)throw new IllegalStateException("args hooks");
        if(simple.equals("MethodCaller")&&edits[0]!=2)throw new IllegalStateException("link pair");
        if(simple.equals("IsoMetaGrid")&&edits[0]!=4)throw new IllegalStateException("save flags");
        if(edits[0]==0)throw new IllegalStateException("no sites");
        var errors=cf.verify(result);
        if(!errors.isEmpty())throw errors.getFirst();
        if(n.equals("zombie/iso/IsoUtils")&&loader==Light.class.getClassLoader())Light.distanceReady=true;
        Light.note("applied "+n+" x"+edits[0]);
        return result;
    }
}





