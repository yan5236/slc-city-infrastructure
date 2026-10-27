package top.nanhaiblog.slcatcityfacilities.client;

import com.google.gson.*;
import java.nio.file.*;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.*;
import net.minecraft.server.level.*;
import net.minecraft.world.*;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.*;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.*;
import top.nanhaiblog.slcatcityfacilities.SLCatCityFacilities;
import top.nanhaiblog.slcatcityfacilities.block.FacilityBlock;
import top.nanhaiblog.slcatcityfacilities.registry.*;
import top.nanhaiblog.slcatcityfacilities.roadsign.*;

/** 可重新生成的道路标志展示存档；运行专用客户端才启用，不进入发布包，不读取用户世界。 */
@EventBusSubscriber(modid=SLCatCityFacilities.MODID,value=Dist.CLIENT)
public final class SignShowcaseChecks {
    private static final String WORLD="SLCat-Road-Sign-Showcase";
    private static final BlockPos PROBE=new BlockPos(-10,74,-20);
    private static int stage,ticks,step,frames,capture;
    private static volatile boolean ready,shot;
    private static boolean shooting;
    private static Vec3 prediction;
    private static final List<BlockPos> displays=new ArrayList<>();
    /** 展示生成器只有显式测试运行才会注册工作，不创建全局管理对象。 */
    private SignShowcaseChecks(){}
    /** 新建或重开专用存档，验证客户端跨格碰撞与真实放置，再截图并正常保存关闭；任何阶段失败均记录而不伪造通过。 */
    @SubscribeEvent public static void tick(ClientTickEvent.Post event)throws Exception{
        if(!"1".equals(System.getenv("SLCAT_SIGN_SHOWCASE")))return;
        var mc=Minecraft.getInstance();
        try{
            if(stage==0){
                if(mc.getOverlay()!=null||mc.screen==null)return;
                Files.deleteIfExists(Path.of("sign-showcase-result.txt"));
                if(SignTextures.resolution(0)!=1024||SignTextures.resolution(576)!=1024||SignTextures.resolution(577)!=512||SignTextures.resolution(4096)!=512||SignTextures.resolution(4097)!=256)throw new AssertionError("Sign distance resolution boundaries changed");
                mc.options.pauseOnLostFocus=false;mc.options.hideGui=true;mc.options.renderDistance().set(12);mc.options.simulationDistance().set(5);
                org.lwjgl.glfw.GLFW.glfwSetWindowSize(mc.getWindow().handle(),1600,900);
                if("1".equals(System.getenv("SLCAT_SIGN_SHOWCASE_REOPEN"))){stage=1;mc.createWorldOpenFlows().openWorld(WORLD,()->{});return;}
                if(Files.exists(mc.gameDirectory.toPath().resolve("saves/"+WORLD)))throw new IllegalStateException("展示世界已存在，请先归档，生成器不覆盖旧存档");
                var settings=new LevelSettings("道路标志与龙门架展示",GameType.CREATIVE,false,Difficulty.PEACEFUL,true,new GameRules(FeatureFlags.DEFAULT_FLAGS),WorldDataConfiguration.DEFAULT);
                stage=1;mc.createWorldOpenFlows().createFreshLevel(WORLD,settings,new WorldOptions(42,false,false),WorldPresets::createFlatWorldDimensions,mc.screen);return;
            }
            if(mc.level!=null&&mc.screen instanceof net.minecraft.client.gui.screens.PauseScreen)mc.setScreen(null);
            if(mc.level==null||mc.player==null||mc.screen!=null)return;
            mc.player.getAbilities().flying=true;
            if(++ticks>1800)throw new AssertionError("Showcase phase timed out: "+stage+" / "+step);
            if(stage==1){stage=2;ticks=0;mc.getSingleplayerServer().execute(()->{try{var server=mc.getSingleplayerServer();server.overworld().setDayTime(6000);server.getCommands().performPrefixedCommand(server.createCommandSourceStack(),"gamerule minecraft:advance_time false");if("1".equals(System.getenv("SLCAT_SIGN_SHOWCASE_REOPEN")))verifyReload(mc);else build(mc);ready=true;}catch(Throwable error){error.printStackTrace();throw new RuntimeException(error);}});return;}
            if(stage==2){if(!ready||ticks<40||!(mc.level.getBlockEntity(PROBE) instanceof SignEntity))return;verifyCollision(mc);stage=3;ticks=0;hand(mc,"truss_silver",new Vec3(-4.5,74.45,-19.5),90);return;}
            if(stage==3){nativePlacement(mc);return;}
            if(stage==4&&shot){
                var field=SignTextures.class.getDeclaredField("cachedBytes");field.setAccessible(true);long bytes=field.getLong(null);
                if(bytes>256L*1024*1024)throw new AssertionError("World texture cache exceeded pixel budget");System.out.println("PASS showcase view "+capture+"; cached texture bytes="+bytes);
                shot=false;shooting=false;frames=0;ticks=0;capture++;
                if(capture==1)camera(mc,11.5,75,11,180,0);
                else if(capture==2)camera(mc,-8,83,-13,-39,20);
                else if(capture==3)camera(mc,67,83,-8,0,24);
                else if(capture==4)camera(mc,49,71,3,0,0);
                else if(capture==5)camera(mc,-27,77,-3,0,15);
                else{
                    stage=5;mc.getSingleplayerServer().execute(()->{
                        var server=mc.getSingleplayerServer();var level=server.overworld();
                        for(var pos:displays){level.getChunk(pos);if(!(level.getBlockEntity(pos) instanceof SignEntity sign)||sign.scene.getAsJsonArray("layers").isEmpty())throw new AssertionError("Missing editable display: "+pos);}
                        var player=server.getPlayerList().getPlayers().getFirst();player.connection.teleport(11.5,70,-18,0,-15);player.getInventory().clearContent();player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(TrafficItems.CONFIGURATION_WRENCH.get()));
                        server.saveEverything(false,true,true);ready=false;
                    });return;
                }
            }
            if(stage==5&&!ready){
                Files.writeString(Path.of("sign-showcase-result.txt"),"PASS: client movement blocked on both truss cells and top; native two-meter extension; client prediction equals server; second-cell mounting; six-tile board via real packets; "+SignCatalog.DATA.getAsJsonArray("templates").size()+" editable templates; "+SignCatalog.MODELS.size()+" model exhibits; front/back gantries; world saved as "+WORLD);
                System.out.println("PASS road sign showcase saved: "+WORLD);stage=6;mc.stop();
            }
        }catch(Throwable error){Files.writeString(Path.of("sign-showcase-result.txt"),"FAIL: "+error);error.printStackTrace();stage=6;mc.stop();}
    }
    /** 在已同步的展示桁架两段实际移动客户端玩家，验证正反阻挡和顶部承重；结束后恢复位置，后续放置仍走真实网络包。 */
    private static void verifyCollision(Minecraft mc){
        var player=mc.player;var saved=player.position();var sign=(SignEntity)mc.level.getBlockEntity(PROBE);var bounds=sign.bounds(sign.yaw,sign.pitch);
        try{
            for(double distance:new double[]{.2,1.8}){
                var point=Vec3.atBottomCenterOf(PROBE).add(distance,.4,0);
                for(int side:new int[]{-1,1}){
                    var start=point.add(0,-.2,side*1.5);player.setPos(start.x,start.y,start.z);player.setOnGround(false);
                    player.move(net.minecraft.world.entity.MoverType.SELF,new Vec3(0,0,-side*2));
                    if(player.getBoundingBox().intersects(bounds)||player.position().distanceTo(start)>=1.5)throw new AssertionError("Client walked through truss: "+distance+" / "+side);
                }
                player.setPos(point.x,bounds.maxY+1,point.z);player.setOnGround(false);player.move(net.minecraft.world.entity.MoverType.SELF,new Vec3(0,-2,0));
                if(Math.abs(player.getY()-bounds.maxY)>1e-6)throw new AssertionError("Client fell through truss top: "+distance);
            }
            System.out.println("PASS client native movement blocked on both truss cells and top");
        }finally{player.setPos(saved.x,saved.y,saved.z);player.setOnGround(false);}
    }
    /** 通过实际客户端包接长两米横梁，再点击第二格装首板，从四边补为三乘二牌；每一步等待服务端确认并比对预测姿态。 */
    private static void nativePlacement(Minecraft mc){
        if(ticks<25)return;
        if(step==0){use(mc,PROBE);if(!(mc.level.getBlockEntity(PROBE.east(2)) instanceof SignEntity sign))throw new AssertionError("Two-meter client extension missing");prediction=new Vec3(sign.shiftX,sign.shiftY,sign.shiftZ);step=1;ticks=0;return;}
        if(step==1){var sign=(SignEntity)mc.level.getBlockEntity(PROBE.east(2));if(sign==null||new Vec3(sign.shiftX,sign.shiftY,sign.shiftZ).distanceToSqr(prediction)>1e-8)throw new AssertionError("Truss prediction changed after server response");hand(mc,"board_green_middle_center",new Vec3(-8.3,74.45,-23),0);step=2;ticks=0;return;}
        if(step==2){use(mc,PROBE);var sign=(SignEntity)mc.level.getBlockEntity(PROBE.east().north());if(sign==null)throw new AssertionError("Second-cell mount missing on client");prediction=new Vec3(sign.shiftX,sign.shiftY,sign.shiftZ);step=3;ticks=0;return;}
        if(step==3){var sign=(SignEntity)mc.level.getBlockEntity(PROBE.east().north());if(sign==null||new Vec3(sign.shiftX,sign.shiftY,sign.shiftZ).distanceToSqr(prediction)>1e-8)throw new AssertionError("Board mount prediction changed after server response");step=4;ticks=0;positionTile(mc);return;}
        if(step>=4&&step<14){
            int tile=(step-4)/2+1;
            if(step%2==0){use(mc,tileSource(tile));if(!(mc.level.getBlockEntity(tileTarget(tile)) instanceof SignEntity))throw new AssertionError("Tile not predicted: "+tile);step++;ticks=0;return;}
            var first=(SignEntity)mc.level.getBlockEntity(PROBE.east().north());var joined=(SignEntity)mc.level.getBlockEntity(tileTarget(tile));
            if(joined==null||!joined.assembly.equals(first.assembly)||joined.shiftZ!=first.shiftZ)throw new AssertionError("Tile not confirmed by server: "+tile);
            step++;ticks=0;if(step<14)positionTile(mc);return;
        }
        var first=(SignEntity)mc.level.getBlockEntity(PROBE.east().north());if(first.members.size()!=6||first.scene.get("width").getAsInt()!=1536||first.scene.get("height").getAsInt()!=1024)throw new AssertionError("Native six-tile assembly incomplete");
        mc.getSingleplayerServer().execute(()->{
            var sign=(SignEntity)mc.getSingleplayerServer().overworld().getBlockEntity(PROBE.east().north());var scene=SignScene.blank(1536,1024);
            scene.getAsJsonArray("layers").add(SignScene.layer("text","跨格装牌",768,350,1200,220));scene.getAsJsonArray("layers").add(SignScene.layer("text","3×2 连续画布",768,700,1200,170));
            for(var member:SignAssembly.members(sign,null)){member.scene=SignScene.checked(scene);member.changed();}
        });
        stage=4;capture=0;frames=0;ticks=0;camera(mc,11.5,74,-14,0,-4);
    }
    /** 原生拾取必须选中预期旧件，然后才发送真实使用物品包；不手工构造放置结果或绕开服务端校验。 */
    private static void use(Minecraft mc,BlockPos expected){var hit=mc.player.pick(5,1,false);if(!(hit instanceof BlockHitResult block)||hit.getType()!=HitResult.Type.BLOCK||!block.getBlockPos().equals(expected))throw new AssertionError("Native ray missed "+expected+": "+hit.getType()+" / "+(hit instanceof BlockHitResult block?block.getBlockPos():hit.getLocation())+" eye="+mc.player.getEyePosition()+" yaw="+mc.player.getYRot());mc.gameMode.useItemOn(mc.player,InteractionHand.MAIN_HAND,block);}
    /** 展示测试的三列两行从右边与上边续接，归属格始终留在横梁前方。 */
    private static BlockPos tileTarget(int tile){return PROBE.east(1+tile%3).north().above(tile/3);}
    /** 首行点击前一格右边，第二行点击下方上边，直接跨越镂空区域。 */
    private static BlockPos tileSource(int tile){return tile<3?tileTarget(tile).west():tileTarget(tile).below();}
    /** 服务端设置下一点击观察位置，客户端等待同步后再执行真实射线。 */
    private static void positionTile(Minecraft mc){int tile=(step-4)/2+1;var pos=tileSource(tile);hand(mc,"board_green_middle_center",new Vec3(pos.getX()+(tile<3?.95:.5),pos.getY()+(tile<3?.5:.95),-23),0);}
    /** 重开专用存档后比较全部模板的持久化图层；模板保持原样，只刷新参考门架和测试角落以复测本轮安装修复。 */
    private static void verifyReload(Minecraft mc){
        var level=mc.getSingleplayerServer().overworld();int index=0;
        for(var entry:SignCatalog.DATA.getAsJsonArray("templates")){
            var pos=new BlockPos(38+(index%12)*7,71,(index/12)*8+8);level.getChunk(pos);
            if(!(level.getBlockEntity(pos) instanceof SignEntity sign))throw new AssertionError("Saved display missing: "+index);
            var expected=SignScene.template(SignCatalog.read(entry.getAsJsonObject().get("path").getAsString()));
            if(!sign.scene.equals(SignScene.fit(expected,sign.scene.get("width").getAsDouble(),sign.scene.get("height").getAsDouble())))throw new AssertionError("Saved layers changed: "+index);
            if(!SignCatalog.family(sign.model()).isEmpty()){put(level,pos.below(2),"base_89_silver");put(level,pos.below(),"post_89_silver");}
            displays.add(pos);index++;
        }
        index=0;for(String model:SignCatalog.MODELS.keySet()){
            var pos=new BlockPos(-43+(index%8)*4,71,12+(index/8)*8);level.getChunk(pos);
            if(!(level.getBlockEntity(pos) instanceof SignEntity sign)||!sign.model().equals(model))throw new AssertionError("Saved model exhibit missing: "+model);
            level.setBlock(pos.below(2),Blocks.SMOOTH_QUARTZ.defaultBlockState(),2);level.setBlock(pos.below(),Blocks.QUARTZ_PILLAR.defaultBlockState(),2);index++;
        }
        for(int x=-1;x<=5;x++)for(int y=0;y<=2;y++)for(int z=-1;z<=1;z++)level.setBlock(PROBE.offset(x,y,z),Blocks.AIR.defaultBlockState(),2);
        for(int z:new int[]{0,28}){
            for(int x=-1;x<=24;x++)for(int y=69;y<=79;y++)for(int dz=-1;dz<=0;dz++)if(level.getBlockEntity(new BlockPos(x,y,z+dz)) instanceof SignEntity)level.setBlock(new BlockPos(x,y,z+dz),Blocks.AIR.defaultBlockState(),2);
            gantry(level,level.getServer().getPlayerList().getPlayers().getFirst(),z,z==0?"black":"silver");
        }
        put(level,PROBE,"truss_silver");System.out.println("PASS reloaded all "+displays.size()+" editable template scenes and "+index+" model exhibits");
    }
    /** 仅修改专用世界玩家的物品与观察点，眼高以游戏实际值换算，不直接更新客户端实体。 */
    private static void hand(Minecraft mc,String model,Vec3 eye,float yaw){mc.getSingleplayerServer().execute(()->{var player=mc.getSingleplayerServer().getPlayerList().getPlayers().getFirst();player.getAbilities().flying=true;player.onUpdateAbilities();player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(SignBlocks.ALL.get(model).get(),64));player.connection.teleport(eye.x,eye.y-player.getEyeHeight(),eye.z,yaw,0);});}
    /** 平地展示区包含参考照片门架、连续大牌、完整内置模板目录和全部实体部件；目录数量由实际资源确定。 */
    private static void build(Minecraft mc){
        var server=mc.getSingleplayerServer();var level=server.overworld();var player=server.getPlayerList().getPlayers().getFirst();
        level.setDayTime(6000);server.getCommands().performPrefixedCommand(server.createCommandSourceStack(),"setworldspawn 12 69 -18");player.setGameMode(GameType.CREATIVE);player.getAbilities().flying=true;player.onUpdateAbilities();
        for(int x=-47;x<=121;x++)for(int z=-35;z<=195;z++)level.setBlock(new BlockPos(x,68,z),Blocks.SMOOTH_STONE.defaultBlockState(),2);
        for(int x=1;x<=22;x++)for(int z=-32;z<=35;z++)level.setBlock(new BlockPos(x,68,z),Blocks.GRAY_CONCRETE.defaultBlockState(),2);
        for(int x:new int[]{1,6,11,16,22})for(int z=-32;z<=35;z++)if(x==1||x==22||Math.floorMod(z,7)<4)level.setBlock(new BlockPos(x,68,z),Blocks.WHITE_CONCRETE.defaultBlockState(),2);
        gantry(level,player,0,"black");gantry(level,player,28,"silver");
        label(level,new BlockPos(12,70,-26),"龙门架与道路标志展示",3);
        label(level,new BlockPos(34,70,-5),"全部内置模板："+SignCatalog.DATA.getAsJsonArray("templates").size()+" 个",3);
        label(level,new BlockPos(-27,70,-5),"全部实体部件："+SignCatalog.MODELS.size()+" 个",3);
        int index=0;
        for(var entry:SignCatalog.DATA.getAsJsonArray("templates")){
            var template=SignCatalog.read(entry.getAsJsonObject().get("path").getAsString());var scene=SignScene.template(template);var pos=new BlockPos(38+(index%12)*7,71,(index/12)*8+8);
            String model="board_white_middle_center";
            for(var item:scene.getAsJsonArray("layers")){var layer=item.getAsJsonObject();if(layer.get("type").getAsString().equals("board")&&SignBlocks.ALL.containsKey("board_"+layer.get("asset").getAsString())){model="board_"+layer.get("asset").getAsString();break;}}
            SignEntity display;
            if(SignCatalog.family(model).isEmpty()){
                put(level,pos.below(2),"base_89_silver");put(level,pos.below(),"post_89_silver");display=put(level,pos,model);display.shiftZ=-.12;
                var def=SignCatalog.MODELS.get(model);display.scene=SignScene.fit(scene,def.get("width_m").getAsDouble()*512,def.get("height_m").getAsDouble()*512);display.changed();
            }else{
                put(level,pos.below(2),"base_89_silver");put(level,pos.below(),"post_89_silver");
                double aspect=scene.get("width").getAsDouble()/scene.get("height").getAsDouble();int width=aspect>1.4?3:2,height=aspect<.7?3:2;
                display=panel(level,player,pos,model,width,height,scene,-.12);
            }
            displays.add(display.getBlockPos());label(level,pos.below().north(),String.format("%03d %s",index+1,template.get("name").getAsString()),2);index++;
        }
        index=0;for(String model:SignCatalog.MODELS.keySet()){
            var pos=new BlockPos(-43+(index%8)*4,71,12+(index/8)*8);level.setBlock(pos.below(2),Blocks.SMOOTH_QUARTZ.defaultBlockState(),2);level.setBlock(pos.below(),Blocks.QUARTZ_PILLAR.defaultBlockState(),2);put(level,pos,model);
            label(level,pos.below(2).north(),model,2);index++;
        }
        put(level,PROBE,"truss_silver");player.connection.teleport(11.5,70,-18,0,0);
        try{Files.writeString(Path.of("sign-showcase-catalog.txt"),"world="+WORLD+"\ntemplates="+displays.size()+"\nmodels="+index+"\nspawn=11.5 70 -18\ngantries=0..23 69..78 z=0,28\ntemplates=x38..117 z8..176\nmodels=x-43..-15 z12..68\n");}catch(Exception error){throw new RuntimeException(error);}
        if(displays.size()!=SignCatalog.DATA.getAsJsonArray("templates").size()||index!=SignCatalog.MODELS.size())throw new AssertionError("Incomplete showcase");
        server.saveEverything(false,true,true);
    }
    /** 两米节段门架配四块四乘三绿牌，保留自然比例标题、速度圆牌和下箭头独立图层，牌心与横梁中心对齐。 */
    private static void gantry(ServerLevel level,ServerPlayer player,int z,String finish){
        for(int x:new int[]{0,23}){
            var base=put(level,new BlockPos(x,69,z),"base_377_"+finish);SignAssembly.place(base,player);
            for(int y=70;y<=75;y++){var post=put(level,new BlockPos(x,y,z),"post_377_"+finish);SignAssembly.place(post,player);}
            var end=put(level,new BlockPos(x,76,z),(x==0?"gantry_end_":"gantry_end_right_")+finish);SignAssembly.place(end,player);
        }
        for(int x=1;x<23;x+=2){var beam=put(level,new BlockPos(x,76,z),"truss_"+finish);SignAssembly.place(beam,player);}
        for(int x=1;x<21;x+=2){var beam=(SignEntity)level.getBlockEntity(new BlockPos(x,76,z));var next=(SignEntity)level.getBlockEntity(new BlockPos(x+2,76,z));if(SignSupports.endpoint(beam,1).distanceToSqr(SignSupports.endpoint(next,0))>1e-8)throw new AssertionError("Gantry beam joint detached: "+x);}
        for(int i=0;i<4;i++){
            var board=panel(level,player,new BlockPos(20-i*5,75,z-1),"board_green_middle_center",4,3,lane(i<2?"小　客　车":"客　货　车",i<2?70:60),.5585);
            for(var member:SignAssembly.members(board,null)){member.shiftY=.15;member.changed();}
        }
    }
    /** 返回照片参考的结构化车道牌，圆牌沿用已有底板素材，数字、车辆文字和箭头保持独立可编辑。 */
    private static JsonObject lane(String title,int minimum){
        var scene=SignScene.blank(2048,1536);var layers=scene.getAsJsonArray("layers");
        layers.add(naturalText(title,1024,330,300));
        layers.add(SignScene.layer("board","prohibition_circle",480,1040,600,600));
        var speed=naturalText("80",480,1040,330);speed.addProperty("color","#111111");layers.add(speed);
        var arrow=SignScene.layer("symbol","arrow_straight",1024,1050,700,540);arrow.addProperty("rotation",180);layers.add(arrow);
        layers.add(SignScene.layer("board","mandatory_circle",1568,1040,600,600));
        layers.add(SignScene.layer("board","minimum_speed_cap",1568,1040,600,600));
        layers.add(naturalText(Integer.toString(minimum),1568,975,330));return SignScene.checked(scene);
    }
    /** 使用与世界合成相同的许可字体与字形轮廓测宽，给定高度时保持字形纵横比，避免示例标题和数字被横向硬拉伸。 */
    private static JsonObject naturalText(String text,double x,double y,double height){
        try(var input=SignShowcaseChecks.class.getResourceAsStream("/assets/slcatcityfacilities/font/road_sans_sc_regular.ttf")){
            var font=java.awt.Font.createFont(java.awt.Font.TRUETYPE_FONT,input).deriveFont(100F);var context=new java.awt.font.FontRenderContext(null,true,true);
            var bounds=font.createGlyphVector(context,text).getOutline().getBounds2D();return SignScene.layer("text",text,x,y,height*bounds.getWidth()/bounds.getHeight(),height);
        }catch(java.io.IOException|java.awt.FontFormatException error){throw new IllegalStateException("Unable to measure gantry label",error);}
    }
    /** 逐块使用生产拼组逻辑形成一张牌，再等比适配指定版面并同步每个成员；不生成不可编辑的整图方块。 */
    private static SignEntity panel(ServerLevel level,ServerPlayer player,BlockPos root,String model,int width,int height,JsonObject scene,double shiftZ){
        SignEntity first=null;
        for(int y=0;y<height;y++)for(int x=0;x<width;x++){
            var sign=put(level,root.west(x).above(y),model);sign.shiftZ=shiftZ;SignAssembly.place(sign,player);if(first==null)first=sign;
        }
        if(first.members.size()!=width*height)throw new AssertionError("Display panel assembly failed: "+root);
        var fitted=SignScene.fit(scene,width*512,height*512);for(var member:SignAssembly.members(first,null)){member.scene=fitted.deepCopy();member.changed();}return first;
    }
    /** 放置受信目录中的真实方块实体，基础朝向为北，调用者明确负责需要的拼组与版面。 */
    private static SignEntity put(ServerLevel level,BlockPos pos,String model){level.setBlock(pos,SignBlocks.ALL.get(model).get().defaultBlockState().setValue(FacilityBlock.FACING,Direction.NORTH),2);return (SignEntity)level.getBlockEntity(pos);}
    /** 地图文字说明同样使用现有可编辑白牌，多格宽的说明只改变图层及实体安装，不注册额外展示物品。 */
    private static void label(ServerLevel level,BlockPos pos,String text,int width){
        var player=level.getServer().getPlayerList().getPlayers().getFirst();var scene=SignScene.blank(width*512,512);var title=SignScene.layer("text",text,width*256,256,width*465,110);title.addProperty("color","#222222");scene.getAsJsonArray("layers").add(title);
        panel(level,player,pos,"board_white_middle_center",width,1,scene,0);
    }
    /** 镜头由专用世界服务器传送，同步后等待真实渲染帧再截图。 */
    private static void camera(Minecraft mc,double x,double y,double z,float yaw,float pitch){mc.getSingleplayerServer().execute(()->mc.getSingleplayerServer().getPlayerList().getPlayers().getFirst().connection.teleport(x,y,z,yaw,pitch));}
    /** 保存六张原生 GPU 截图供人工检查，涵盖正面、背面、总体、模板区和部件区。 */
    @SubscribeEvent public static void frame(RenderFrameEvent.Post event){
        if(!"1".equals(System.getenv("SLCAT_SIGN_SHOWCASE"))||stage!=4||shooting||Minecraft.getInstance().screen!=null||++frames<100)return;
        shooting=true;Screenshot.grab(Path.of(".").toFile(),"sign-showcase-"+capture+".png",Minecraft.getInstance().getMainRenderTarget(),1,message->{shot=true;});
    }
}
