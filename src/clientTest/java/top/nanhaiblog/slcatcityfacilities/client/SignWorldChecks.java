package top.nanhaiblog.slcatcityfacilities.client;

import java.nio.file.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.*;
import net.minecraft.world.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.phys.*;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import top.nanhaiblog.slcatcityfacilities.SLCatCityFacilities;
import top.nanhaiblog.slcatcityfacilities.block.FacilityBlock;
import top.nanhaiblog.slcatcityfacilities.registry.SignBlocks;
import top.nanhaiblog.slcatcityfacilities.roadsign.*;

/** 独立平坦测试世界，复核真实放置同步、六类小牌、蓝牌嵌绿牌及白牌嵌彩色禁停组合。 */
@EventBusSubscriber(modid=SLCatCityFacilities.MODID,value=Dist.CLIENT)
public final class SignWorldChecks {
    private static final BlockPos POST=new BlockPos(4,71,0);
    private static int stage,ticks,frames,capture;
    private static boolean saving;
    private static volatile boolean saved;
    private static Vec3 predicted;
    private static final BlockPos SUPPORT=new BlockPos(0,71,0);
    private static int supportStep,supportTicks;
    private static boolean supportScreenshot;
    private static Vec3 supportPrediction;
    private static final BlockPos PANEL=SUPPORT.east().north();
    private static int panelIndex;
    private static String panelScene;
    /** 夹具仅由环境变量启用，不进入正常安装包。 */
    private SignWorldChecks(){}
    /** 逐阶段启动专用世界、真实放置并比较同步前后偏移；失败写出结果并关闭测试客户端。 */
    @SubscribeEvent public static void tick(ClientTickEvent.Post event)throws Exception{
        if("1".equals(System.getenv("SLCAT_SIGN_LAYOUT_REVIEW"))){layoutTick(Minecraft.getInstance());return;}
        if(!"1".equals(System.getenv("SLCAT_SIGN_WORLD_REVIEW"))&&!supportReview())return;
        var mc=Minecraft.getInstance();
        try{
            if(stage==0){
                if(mc.getOverlay()!=null||mc.screen==null)return;
                mc.options.pauseOnLostFocus=false;mc.options.hideGui=true;mc.options.renderDistance().set(8);mc.options.simulationDistance().set(5);
                org.lwjgl.glfw.GLFW.glfwSetWindowSize(mc.getWindow().handle(),1600,900);
                stage=1;
                var settings=new LevelSettings("Sign rendering review",GameType.CREATIVE,false,Difficulty.PEACEFUL,true,new GameRules(FeatureFlags.DEFAULT_FLAGS),WorldDataConfiguration.DEFAULT);
                mc.createWorldOpenFlows().createFreshLevel("sign-review-"+System.currentTimeMillis(),settings,new WorldOptions(42,false,false),WorldPresets::createFlatWorldDimensions,mc.screen);return;
            }
            if(mc.level!=null&&mc.screen instanceof net.minecraft.client.gui.screens.PauseScreen)mc.setScreen(null);
            if(supportReview()&&mc.level!=null&&mc.player!=null){supportTick(mc);return;}
            if(mc.level==null||mc.player==null||mc.screen!=null)return;
            if(stage==1){stage=2;mc.getSingleplayerServer().execute(SignWorldChecks::prepare);return;}
            if(stage==2){
                if(!(mc.level.getBlockEntity(POST) instanceof SignEntity)||!mc.player.getMainHandItem().is(SignBlocks.ALL.get("board_warning_triangle").get().asItem()))return;
                var hit=new BlockHitResult(Vec3.atCenterOf(POST).add(0,0,-.05),Direction.NORTH,POST,false);
                mc.gameMode.useItemOn(mc.player,InteractionHand.MAIN_HAND,hit);
                if(!(mc.level.getBlockEntity(POST.north()) instanceof SignEntity board)||board.shiftZ<.5||board.shiftY<.25)throw new AssertionError("Client placement must be mounted before useItemOn returns");
                predicted=new Vec3(board.shiftX,board.shiftY,board.shiftZ);stage=3;ticks=0;capture=0;frames=0;
                System.out.println("PASS sign prediction before server response: "+predicted);return;
            }
            if(stage==3&&++ticks>=50&&saved){
                var board=(SignEntity)mc.level.getBlockEntity(POST.north());
                if(board==null||new Vec3(board.shiftX,board.shiftY,board.shiftZ).distanceTo(predicted)>.000001)throw new AssertionError("Server sync changed predicted mounting");
                saved=false;saving=false;capture=1;stage=4;camera(5.5,71,-9,0,7);frames=0;
            }
            if(stage==4&&saved){saved=false;saving=false;capture++;frames=0;
                if(capture==2)camera(-2.5,71.6,-6,-48,10);
                if(capture==3)camera(.5,69.4,-2.5,0,4);
                if(capture==4)camera(-4.5,70.6,-6,0,4);
                if(capture==5)camera(14,70.6,-5,0,-2);
                if(capture==6)camera(-14.5,70.6,-6,0,4);
                if(capture>=7){Files.writeString(Path.of("sign-world-result.txt"),"PASS: placement prediction equals sync; six board types; colored embedded signs; lane distribution with editable vertical dashed lines, horizontal line and rectangle outline");System.out.println("PASS sign world rendering review");stage=5;mc.stop();}
            }
        }catch(Throwable error){Files.writeString(Path.of(supportReview()?"sign-support-result.txt":"sign-world-result.txt"),"FAIL: "+error);error.printStackTrace();stage=5;mc.stop();}
    }
    /** 为人工鼠标验收建立独立双格牌，使用真实服务器会话；持续记录草稿和服务端内容，便于区分预览与保存结果。 */
    private static void layoutTick(Minecraft mc)throws Exception{
        if(stage==0){
            if(mc.getOverlay()!=null||mc.screen==null)return;
            mc.options.pauseOnLostFocus=false;mc.options.hideGui=false;mc.options.guiScale().set(2);mc.options.renderDistance().set(5);mc.options.simulationDistance().set(5);
            org.lwjgl.glfw.GLFW.glfwSetWindowSize(mc.getWindow().handle(),1280,900);stage=1;
            var settings=new LevelSettings("Sign layout UI review",GameType.CREATIVE,false,Difficulty.PEACEFUL,true,new GameRules(FeatureFlags.DEFAULT_FLAGS),WorldDataConfiguration.DEFAULT);
            mc.createWorldOpenFlows().createFreshLevel("sign-layout-review-"+System.currentTimeMillis(),settings,new WorldOptions(42,false,false),WorldPresets::createFlatWorldDimensions,mc.screen);return;
        }
        if(mc.level==null||mc.player==null)return;
        var pos=new BlockPos(0,70,0);
        if(stage==1){stage=2;mc.getSingleplayerServer().execute(()->{
            var level=mc.getSingleplayerServer().overworld();var player=mc.getSingleplayerServer().getPlayerList().getPlayers().getFirst();level.setDayTime(6000);player.setGameMode(GameType.CREATIVE);
            for(int x=-3;x<=3;x++)for(int z=-5;z<=2;z++)level.setBlock(new BlockPos(x,68,z),Blocks.STONE.defaultBlockState(),3);
            for(var p:java.util.List.of(pos,pos.west())){level.setBlock(p,SignBlocks.ALL.get("board_blue_middle_center").get().defaultBlockState().setValue(FacilityBlock.FACING,Direction.NORTH),3);SignAssembly.place((SignEntity)level.getBlockEntity(p),player);}
            var scene=SignScene.blank(1024,512);var layers=scene.getAsJsonArray("layers");layers.add(SignScene.layer("text","主路",170,150,160,80));layers.add(SignScene.layer("text","辅路",440,200,160,80));layers.add(SignScene.layer("text","出口",800,250,160,80));
            for(var member:SignAssembly.members((SignEntity)level.getBlockEntity(pos),null)){member.scene=scene.deepCopy();member.changed();}
            player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(top.nanhaiblog.slcatcityfacilities.registry.TrafficItems.CONFIGURATION_WRENCH.get()));player.connection.teleport(0,69,-3,0,0);
        });return;}
        if(stage==2&&mc.screen==null&&mc.player.getMainHandItem().is(top.nanhaiblog.slcatcityfacilities.registry.TrafficItems.CONFIGURATION_WRENCH.get())&&mc.level.getBlockEntity(pos) instanceof SignEntity){
            SignClientChecks.verify();mc.gameMode.useItemOn(mc.player,InteractionHand.MAIN_HAND,new BlockHitResult(Vec3.atCenterOf(pos).add(0,0,-.1),Direction.NORTH,pos,false));stage=3;
        }
        if(stage>=3&&++ticks%10==0){
            if(mc.screen instanceof SignScreen page){Files.writeString(Path.of("sign-layout-ui-draft.json"),page.draft.scene.toString());Files.writeString(Path.of("sign-layout-ui-selection.txt"),page.draft.selected.toString());}
            mc.getSingleplayerServer().execute(()->{try{if(mc.getSingleplayerServer().overworld().getBlockEntity(pos) instanceof SignEntity sign)Files.writeString(Path.of("sign-layout-ui-server.json"),sign.scene.toString());}catch(java.io.IOException error){throw new RuntimeException(error);}});
        }
    }
    /** 仅显式开启的新支架复核使用侧面实际视线和真实编辑保存，不与既有牌面夹具混用。 */
    private static boolean supportReview(){return "1".equals(System.getenv("SLCAT_SIGN_SUPPORT_REVIEW"));}
    /** 连续验证侧接与架高往返；可选装牌模式再实际拼三乘三面板并横移遮住杆端，每步有界等待并等待服务端确认。 */
    private static void supportTick(Minecraft mc)throws Exception{
        if(++supportTicks>600)throw new AssertionError("Support phase timed out: "+supportStep+" / "+(mc.screen==null?"world":mc.screen.getClass().getSimpleName()));
        switch(supportStep){
            case 0 -> {supportStep=1;supportTicks=0;mc.getSingleplayerServer().execute(SignWorldChecks::prepareSupport);}
            case 1 -> {if(!supportReady(mc,.2,"arm_159_silver"))return;supportPlace(mc,SUPPORT,SUPPORT.east(),.2);supportStep=2;supportTicks=0;}
            case 2 -> {if(supportTicks<20)return;supportSynced(mc,SUPPORT.east(),.2);supportHand("arm_159_silver",3,71.8,.5,90,0);supportStep=3;supportTicks=0;}
            case 3 -> {if(!supportReady(mc,.8,"arm_159_silver"))return;supportPlace(mc,SUPPORT,SUPPORT.east().above(),.8);supportStep=4;supportTicks=0;}
            case 4 -> {if(supportTicks<20)return;supportSynced(mc,SUPPORT.east().above(),.8);supportCapture(0,70);supportStep=5;supportTicks=0;}
            case 5 -> {if(!saved)return;supportScreenshot=false;saved=false;supportHand("wrench",.5,71.5,-3,0,0);supportStep=6;supportTicks=0;}
            case 6 -> {if(!supportReady(mc,.5,"wrench"))return;supportOpen(mc);supportStep=7;supportTicks=0;}
            case 7 -> {if(!(mc.screen instanceof SignScreen page))return;supportHeight(page,3);supportStep=8;supportTicks=0;}
            case 8 -> {if(mc.screen!=null||!(mc.level.getBlockEntity(SUPPORT) instanceof SignEntity sign)||sign.supportHeight!=3)return;if(Math.abs(((SignEntity)mc.level.getBlockEntity(SUPPORT.east().above())).bounds(0,0).getCenter().y-73.8)>.0001)throw new AssertionError("Upper arm detached after editor height save");supportCapture(1,71);supportStep=9;supportTicks=0;}
            case 9 -> {if(!saved)return;supportScreenshot=false;saved=false;supportHand("arm_159_silver",4,73.8,.5,90,0);supportStep=10;supportTicks=0;}
            case 10 -> {if(!supportReady(mc,2.8,"arm_159_silver"))return;supportPlace(mc,SUPPORT.east().above(),SUPPORT.east(2).above(3),2.8);supportStep=11;supportTicks=0;}
            case 11 -> {if(supportTicks<20)return;supportSynced(mc,SUPPORT.east(2).above(3),2.8);supportCapture(2,71);supportStep=12;supportTicks=0;}
            case 12 -> {if(!saved)return;supportScreenshot=false;saved=false;supportHand("wrench",.5,71.5,-3,0,0);supportStep=13;supportTicks=0;}
            case 13 -> {if(!supportReady(mc,.5,"wrench"))return;supportOpen(mc);supportStep=14;supportTicks=0;}
            case 14 -> {if(!(mc.screen instanceof SignScreen page))return;supportHeight(page,1);supportStep=15;supportTicks=0;}
            case 15 -> {if(mc.screen!=null||!(mc.level.getBlockEntity(SUPPORT) instanceof SignEntity sign)||sign.supportHeight!=1)return;for(var pos:java.util.List.of(SUPPORT.east().above(),SUPPORT.east(2).above(3)))if(Math.abs(((SignEntity)mc.level.getBlockEntity(pos)).bounds(0,0).getCenter().y-71.8)>.0001)throw new AssertionError("Upper extensions detached after shrinking");supportCapture(3,70);supportStep=16;supportTicks=0;}
            case 16 -> {if(!saved)return;supportScreenshot=false;if("1".equals(System.getenv("SLCAT_SIGN_BOARD_MOUNT_REVIEW"))){mc.getSingleplayerServer().execute(()->mc.getSingleplayerServer().overworld().setBlock(SUPPORT.east(2).above(3),Blocks.AIR.defaultBlockState(),3));supportHand("wrench",.5,71.5,-3,0,0);supportStep=17;supportTicks=0;return;}finishSupport(mc,"real side-ray placement without scaffolding; client prediction equals server; editor saves 1 -> 3 -> 1 meters; raised endpoint extension remains connected");}
            case 17 -> {if(!supportReady(mc,.5,"wrench"))return;supportOpen(mc);supportStep=18;supportTicks=0;}
            case 18 -> {if(!(mc.screen instanceof SignScreen page))return;supportHeight(page,3);supportStep=19;supportTicks=0;}
            case 19 -> {if(mc.screen!=null||!(mc.level.getBlockEntity(SUPPORT) instanceof SignEntity sign)||sign.supportHeight!=3)return;supportHand("board_blue_middle_center",1.8,71.2,-3,0,0);supportStep=20;supportTicks=0;}
            case 20 -> {if(!supportReady(mc,.2,"board_blue_middle_center"))return;var hit=(BlockHitResult)mc.player.pick(5,1,false);if(!hit.getBlockPos().equals(SUPPORT.east())||hit.getDirection()!=Direction.NORTH)throw new AssertionError("First panel must mount on actual lower arm");mc.gameMode.useItemOn(mc.player,InteractionHand.MAIN_HAND,hit);if(!(mc.level.getBlockEntity(PANEL) instanceof SignEntity board)||board.shiftZ<.5)throw new AssertionError("First panel mounting prediction missing");supportStep=21;supportTicks=0;}
            case 21 -> {if(supportTicks<20)return;if(!(mc.level.getBlockEntity(PANEL) instanceof SignEntity board)||board.shiftZ<.5)throw new AssertionError("First panel server mount missing");panelIndex=1;panelHand(mc);supportStep=22;supportTicks=0;}
            case 22 -> {if(!panelReady(mc))return;var hit=(BlockHitResult)mc.player.pick(5,1,false);if(!hit.getBlockPos().equals(panelSource())||hit.getDirection()!=Direction.NORTH)throw new AssertionError("Panel edge ray must hit front of previous tile: index="+panelIndex+" expected="+panelSource()+" actual="+hit.getBlockPos()+" / "+hit.getDirection());mc.gameMode.useItemOn(mc.player,InteractionHand.MAIN_HAND,hit);var target=panelTarget();if(!(mc.level.getBlockEntity(target) instanceof SignEntity board)||board.shiftZ!=((SignEntity)mc.level.getBlockEntity(PANEL)).shiftZ)throw new AssertionError("Edge placement must immediately continue same plane: "+target);supportStep=23;supportTicks=0;}
            case 23 -> {if(supportTicks<20)return;var first=(SignEntity)mc.level.getBlockEntity(PANEL);var board=(SignEntity)mc.level.getBlockEntity(panelTarget());if(board==null||!board.assembly.equals(first.assembly)||board.shiftZ!=first.shiftZ)throw new AssertionError("Edge extension was not acknowledged by server");if(++panelIndex<9){panelHand(mc);supportStep=22;}else{if(first.members.size()!=9||first.scene.get("width").getAsInt()!=1536||first.scene.get("height").getAsInt()!=1536)throw new AssertionError("Nine clicks must create one 3x3 panel");panelScene=first.scene.toString();supportHand("wrench",1.5,71.5,-3,0,0);supportStep=24;}supportTicks=0;}
            case 24 -> {if(!supportReady(mc,.5,"wrench"))return;var hit=(BlockHitResult)mc.player.pick(5,1,false);if(!hit.getBlockPos().equals(PANEL))throw new AssertionError("Wrench must select the assembled panel");mc.gameMode.useItemOn(mc.player,InteractionHand.MAIN_HAND,hit);supportStep=25;supportTicks=0;}
            case 25 -> {if(!(mc.screen instanceof SignScreen page))return;page.children().stream().filter(net.minecraft.client.gui.components.EditBox.class::isInstance).map(net.minecraft.client.gui.components.EditBox.class::cast).filter(box->box.getMessage().equals(SignScreen.tr("mount_slide"))).findFirst().orElseThrow().setValue("-0.6");page.children().stream().filter(net.minecraft.client.gui.components.Button.class::isInstance).map(net.minecraft.client.gui.components.Button.class::cast).filter(button->button.getMessage().equals(SignScreen.tr("save"))).findFirst().orElseThrow().onPress(null);supportStep=26;supportTicks=0;}
            case 26 -> {if(mc.screen!=null||!(mc.level.getBlockEntity(PANEL) instanceof SignEntity first)||Math.abs(first.slide()+.6)>.00001)return;for(var member:SignAssembly.members(first,null))if(Math.abs(member.shiftX-.6)>.00001||!member.scene.toString().equals(panelScene))throw new AssertionError("Horizontal mount alignment changed scene or detached a tile");double edge=first.bounds(0,0).maxX-.02,tip=((SignEntity)mc.level.getBlockEntity(SUPPORT.east())).bounds(0,0).maxX-.02;if(edge<tip+.05)throw new AssertionError("Panel must cover the outer arm tip with margin");supportCapture(4,71);supportStep=27;supportTicks=0;}
            case 27 -> {if(!saved)return;supportScreenshot=false;SignMountWorldChecks.start(mc);supportStep=28;supportTicks=0;}
            case 28 -> {supportTicks=0;if(SignMountWorldChecks.tick(mc))finishSupport(mc,"native top post and top-face mounting; separate main/exit panels; existing frame resize, front-edge 3x3 assembly and editor slide regression passed");}
            default -> { }
        }
    }
    /** 完整流程成功才写 PASS 并关闭测试客户端，避免只完成空支架便宣布装牌通过。 */
    private static void finishSupport(Minecraft mc,String result)throws Exception{Files.writeString(Path.of("sign-support-result.txt"),"PASS: "+result);System.out.println("PASS sign support end-to-end review: "+result);supportStep=28;stage=5;mc.stop();}
    /** 按行生成三乘三目标，首行向左续接，后两行从下方牌面上边缘续接。 */
    private static BlockPos panelTarget(){return PANEL.west(panelIndex%3).above(panelIndex/3);}
    /** 返回本次实际点击的已有牌块，不用任何背面方块作为支撑。 */
    private static BlockPos panelSource(){return panelIndex<3?panelTarget().east():panelTarget().below();}
    /** 服务端正常同步每个边缘观察点及手持物，保留真实客户端射线与放置包。 */
    private static void panelHand(Minecraft mc){var source=panelSource();var sign=(SignEntity)mc.level.getBlockEntity(source);supportHand("board_blue_middle_center",source.getX()+(panelIndex<3?.05:.5),source.getY()+sign.shiftY+(panelIndex<3?.5:.95),-3,0,0);}
    /** 等待相应观察位置和物品到达，避免使用上一次点击的视线。 */
    private static boolean panelReady(Minecraft mc){var source=panelSource();var sign=(SignEntity)mc.level.getBlockEntity(source);double x=source.getX()+(panelIndex<3?.05:.5),y=source.getY()+sign.shiftY+(panelIndex<3?.5:.95);return supportReady(mc,y-SUPPORT.getY(),"board_blue_middle_center")&&Math.abs(mc.player.getX()-x)<.01;}
    /** 专用世界只放一套基础支架，不在端头后方垫任何方块，横杆留给客户端实际放置。 */
    private static void prepareSupport(){
        var server=Minecraft.getInstance().getSingleplayerServer();var level=server.overworld();var player=server.getPlayerList().getPlayers().getFirst();
        level.setDayTime(6000);player.setGameMode(GameType.CREATIVE);player.getAbilities().flying=true;player.onUpdateAbilities();player.setPos(.5,69,-3);player.setYRot(0);player.setYHeadRot(0);
        for(int x=-3;x<=7;x++)for(int z=-7;z<=3;z++)level.setBlock(new BlockPos(x,67,z),Blocks.STONE.defaultBlockState(),3);
        for(int y=68;y<=71;y++){var pos=new BlockPos(0,y,0);String model=y==68?"base_273_silver":y==71?"cantilever_silver":"post_273_silver";level.setBlock(pos,SignBlocks.ALL.get(model).get().defaultBlockState().setValue(FacilityBlock.FACING,Direction.NORTH),3);SignAssembly.place((SignEntity)level.getBlockEntity(pos),player);}
        supportHand("arm_159_silver",3,71.2,.5,90,0);
    }
    /** 通过服务端正常同步手持物与玩家位置，给下个真实客户端动作设置可重复的观察点。 */
    private static void supportHand(String model,double x,double eyeY,double z,float yaw,float pitch){
        var server=Minecraft.getInstance().getSingleplayerServer();server.execute(()->{var player=server.getPlayerList().getPlayers().getFirst();player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(model.equals("wrench")?top.nanhaiblog.slcatcityfacilities.registry.TrafficItems.CONFIGURATION_WRENCH.get():SignBlocks.ALL.get(model).get().asItem()));player.connection.teleport(x,eyeY-player.getEyeHeight(),z,yaw,pitch);});
    }
    /** 等待物品与观察高度到达客户端，不把服务端请求已发送误当作同步完成。 */
    private static boolean supportReady(Minecraft mc,double height,String model){
        var item=model.equals("wrench")?top.nanhaiblog.slcatcityfacilities.registry.TrafficItems.CONFIGURATION_WRENCH.get():SignBlocks.ALL.get(model).get().asItem();
        return mc.screen==null&&mc.level.getBlockEntity(SUPPORT) instanceof SignEntity&&mc.player.getMainHandItem().is(item)&&Math.abs(mc.player.getEyePosition().y-SUPPORT.getY()-height)<.03;
    }
    /** 从当前玩家视线取得真正命中并调用原生交互，在返回前验证预测几何已连续贴合且朝向继承原架。 */
    private static void supportPlace(Minecraft mc,BlockPos owner,BlockPos target,double height){
        var hit=(BlockHitResult)mc.player.pick(5,1,false);if(!hit.getBlockPos().equals(owner)||hit.getDirection()!=Direction.EAST)throw new AssertionError("Side ray owner mismatch: "+hit.getBlockPos()+" / "+hit.getDirection());
        mc.gameMode.useItemOn(mc.player,InteractionHand.MAIN_HAND,hit);
        if(!(mc.level.getBlockEntity(target) instanceof SignEntity sign)||sign.getBlockState().getValue(FacilityBlock.FACING)!=Direction.NORTH||Math.abs(sign.bounds(0,0).getCenter().y-SUPPORT.getY()-height)>.0001)throw new AssertionError("Side connection prediction missing: "+target);
        supportPrediction=new Vec3(sign.shiftX,sign.shiftY,sign.shiftZ);System.out.println("PASS side support prediction: "+target+" / "+supportPrediction);
    }
    /** 收到服务端实体数据后再比较偏移和实际高度，避免仅靠客户端短暂出现的横杆判定成功。 */
    private static void supportSynced(Minecraft mc,BlockPos target,double height){
        if(!(mc.level.getBlockEntity(target) instanceof SignEntity sign)||new Vec3(sign.shiftX,sign.shiftY,sign.shiftZ).distanceTo(supportPrediction)>.000001||Math.abs(sign.bounds(0,0).getCenter().y-SUPPORT.getY()-height)>.0001||sign.members.size()<5)throw new AssertionError("Support server sync differs from prediction: "+target);
    }
    /** 用实际扳手右键请求服务器会话，打开真实支架编辑器。 */
    private static void supportOpen(Minecraft mc){var hit=(BlockHitResult)mc.player.pick(5,1,false);if(!hit.getBlockPos().equals(SUPPORT))throw new AssertionError("Wrench ray missed connector");mc.gameMode.useItemOn(mc.player,InteractionHand.MAIN_HAND,hit);}
    /** 真实输入架高并点击保存按钮，后续阶段等待服务器响应和成员同步，不直接改实体字段。 */
    private static void supportHeight(SignScreen page,int height){
        page.children().stream().filter(net.minecraft.client.gui.components.EditBox.class::isInstance).map(net.minecraft.client.gui.components.EditBox.class::cast).filter(box->box.getMessage().equals(SignScreen.tr("frame_height"))).findFirst().orElseThrow().setValue(Integer.toString(height));
        page.children().stream().filter(net.minecraft.client.gui.components.Button.class::isInstance).map(net.minecraft.client.gui.components.Button.class::cast).filter(button->button.getMessage().equals(SignScreen.tr("save"))).findFirst().orElseThrow().onPress(null);
    }
    /** 切换到前方观察点再请求 GPU 截图，分别记录一米、三米、高位续接和回缩结果。 */
    private static void supportCapture(int index,double feetY){capture=index;frames=0;saved=false;saving=false;supportScreenshot=true;camera(2.5,feetY,-5.5,10,0);}
    /** 构造专用夹具及两块组合大牌；第一块三角牌留给客户端真实右键放置，不打开用户存档。 */
    private static void prepare(){
        var server=Minecraft.getInstance().getSingleplayerServer();var level=server.overworld();var player=server.getPlayerList().getPlayers().getFirst();
        level.setDayTime(6000);player.setGameMode(GameType.CREATIVE);player.getAbilities().flying=true;player.onUpdateAbilities();
        for(int x=-18;x<=16;x++)for(int z=-12;z<=6;z++)level.setBlock(new BlockPos(x,68,z),Blocks.STONE.defaultBlockState(),3);
        String[] models={"board_auxiliary_rectangle","board_prohibition_circle","board_warning_triangle","board_mandatory_circle","board_stop_octagon","board_yield_triangle"};
        for(int i=0;i<models.length;i++){
            var pos=new BlockPos(i*2,71,0);
            for(int y=69;y<=71;y++)level.setBlock(new BlockPos(i*2,y,0),SignBlocks.ALL.get(y==69?"base_89_silver":"post_89_silver").get().defaultBlockState().setValue(FacilityBlock.FACING,Direction.NORTH),3);
            if(i==2){
                var lower=pos.below();player.setPos(pos.getX()+.5,pos.getY(),-3);player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(SignBlocks.ALL.get("board_auxiliary_rectangle").get()));
                player.getMainHandItem().useOn(new UseOnContext(player,InteractionHand.MAIN_HAND,new BlockHitResult(Vec3.atCenterOf(lower),Direction.NORTH,lower,false)));continue;
            }
            var stack=new ItemStack(SignBlocks.ALL.get(models[i]).get());player.setItemInHand(InteractionHand.MAIN_HAND,stack);player.setPos(pos.getX()+.5,pos.getY(),-3);
            stack.useOn(new UseOnContext(player,InteractionHand.MAIN_HAND,new BlockHitResult(Vec3.atCenterOf(pos),Direction.NORTH,pos,false)));
        }
        composition(level,player,new BlockPos(-3,72,0),"blue",4,2);
        composition(level,player,new BlockPos(14,73,0),"white",2,3);
        lanes(level,player,new BlockPos(-13,72,0));
        player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(SignBlocks.ALL.get("board_warning_triangle").get()));
        player.connection.teleport(4.5,70.9,-3,0,8);
    }
    /** 使用实际通用板自动拼接完整牌面；测试层明确模拟照片中的绿底路名和白底禁停。 */
    private static SignEntity composition(net.minecraft.server.level.ServerLevel level,net.minecraft.server.level.ServerPlayer player,BlockPos root,String color,int width,int height){
        SignEntity first=null;
        for(int y=0;y<height;y++)for(int x=0;x<width;x++){
            var pos=root.west(x).below(y);level.setBlock(pos,SignBlocks.ALL.get("board_"+color+"_middle_center").get().defaultBlockState().setValue(FacilityBlock.FACING,Direction.NORTH),3);
            var tile=(SignEntity)level.getBlockEntity(pos);if(first==null)first=tile;else SignAssembly.place(tile,player);
        }
        var scene=first.scene.deepCopy();var layers=scene.getAsJsonArray("layers");
        if(color.equals("blue")){
            layers.add(SignScene.layer("text","西区工业路",1024,160,600,105));
            layers.add(SignScene.layer("text","Xiqugongye RD.",1024,270,430,55));
            layers.add(SignScene.layer("board","green_rectangle",430,570,660,280));
            layers.add(SignScene.layer("text","示例路名",430,520,530,90));
            layers.add(SignScene.layer("text","EXAMPLE ROAD",430,635,520,55));
            layers.add(SignScene.layer("symbol","guide_cross",1100,570,450,430));
            layers.add(SignScene.layer("text","天河西路",1680,570,480,100));
            layers.add(SignScene.layer("text","永盛路",1100,900,380,90));
        }else{
            var source=SignScene.template(SignCatalog.read("templates/no_stopping.json"));
            for(var item:source.getAsJsonArray("layers")){var layer=item.getAsJsonObject();layer.addProperty("x",512);layer.addProperty("y",410);layer.addProperty("width",700);layer.addProperty("height",700);layers.add(layer);}
            layers.add(SignScene.layer("board","panel_yellow",512,900,900,210));
            var text=SignScene.layer("text","严管路段",512,900,750,120);text.addProperty("color","#111111");layers.add(text);
            text=SignScene.layer("text","白沙大道西",512,1190,780,135);text.addProperty("color","#111111");layers.add(text);
        }
        for(var member:SignAssembly.members(first,null)){member.scene=SignScene.checked(scene);member.changed();}
        return first;
    }
    /** 参考车道分布图构造六车道夹具，每根虚线、分隔实线、矩形框及箭头均为单独可编辑图层。 */
    private static void lanes(net.minecraft.server.level.ServerLevel level,net.minecraft.server.level.ServerPlayer player,BlockPos root){
        var first=composition(level,player,root,"blue",4,2);var scene=SignScene.blank(2048,1024);var layers=scene.getAsJsonArray("layers");
        for(int i=0;i<6;i++)layers.add(SignScene.layer("symbol","arrow_straight",190+i*334,360,180,450));
        for(int i=0;i<5;i++)layers.add(SignScene.shape("dash_vertical",357+i*334,365,100,540));
        layers.add(SignScene.shape("line_horizontal",1024,710,1900,100));
        layers.add(SignScene.shape("rectangle_outline",1024,850,1900,180));
        layers.add(SignScene.layer("text","前方路口车道分布",1024,850,1690,110));
        for(var member:SignAssembly.members(first,null)){member.scene=SignScene.checked(scene);member.changed();}
    }
    /** 镜头移动只作用于专用世界玩家，由服务端发送原生传送和姿态同步。 */
    private static void camera(double x,double y,double z,float yaw,float pitch){
        var mc=Minecraft.getInstance();mc.getSingleplayerServer().execute(()->mc.getSingleplayerServer().getPlayerList().getPlayers().getFirst().connection.teleport(x,y,z,yaw,pitch));
    }
    /** 帧结束后保存原生 GPU 画面；先记录预测放置，再记录同步后的正面与斜视图。 */
    @SubscribeEvent public static void frame(RenderFrameEvent.Post event){
        if(supportReview()){
            SignMountWorldChecks.frame(Minecraft.getInstance());
            if(supportScreenshot&&!saving&&Minecraft.getInstance().screen==null&&++frames>40){saving=true;var mc=Minecraft.getInstance();Screenshot.grab(Path.of(".").toFile(),"sign-support-"+capture+".png",mc.getMainRenderTarget(),1,message->{saved=true;});}
            return;
        }
        if(!"1".equals(System.getenv("SLCAT_SIGN_WORLD_REVIEW"))||saving||stage<3||stage>=5)return;
        if(stage==3&&capture==0||stage==4&&++frames>80){
            saving=true;var mc=Minecraft.getInstance();
            Screenshot.grab(Path.of(".").toFile(),"sign-world-"+capture+".png",mc.getMainRenderTarget(),1,message->{saved=true;});
        }
    }
}
