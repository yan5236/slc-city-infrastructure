package top.nanhaiblog.slcatcityfacilities.client;

import java.nio.file.*;
import net.minecraft.client.*;
import net.minecraft.core.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.*;
import top.nanhaiblog.slcatcityfacilities.block.FacilityBlock;
import top.nanhaiblog.slcatcityfacilities.registry.SignBlocks;
import top.nanhaiblog.slcatcityfacilities.roadsign.*;

/** 悬臂顶面续柱、横杆顶面装牌及独立出口牌的原生网络与 GPU 验收。 */
public final class SignMountWorldChecks {
    private static final BlockPos ROOT=new BlockPos(16,71,0),MAIN=ROOT.east(2).north(),NUMBER=MAIN.west().above(3);
    private static int phase,ticks,tile,frames,lastPhase=-1;
    private static boolean screenshot,saving;
    private static volatile boolean saved;
    private static Vec3 prediction;
    /** 仅由显式支架复核入口启动，不进入普通包。 */
    private SignMountWorldChecks(){}
    /** 构造独占的三米悬臂；杆件是夹具，续柱及十一块牌全部通过实际客户端原生交互安装。 */
    public static void start(Minecraft mc)throws java.io.IOException{
        Files.deleteIfExists(Path.of("sign-mount-result.txt"));
        mc.getSingleplayerServer().execute(()->{
            var level=mc.getSingleplayerServer().overworld();
            for(int x=12;x<=22;x++)for(int z=-6;z<=3;z++){level.setBlock(new BlockPos(x,67,z),Blocks.STONE.defaultBlockState(),3);for(int y=68;y<80;y++)level.setBlock(new BlockPos(x,y,z),Blocks.AIR.defaultBlockState(),3);}
            for(int y=68;y<=71;y++)put(new BlockPos(16,y,0),y==68?"base_273_silver":y==71?"cantilever_silver":"post_273_silver");
            var source=(SignEntity)level.getBlockEntity(ROOT);source.supportHeight=3;source.changed();
            var arm=put(ROOT.east(),"arm_159_silver");SignSupports.placeArm(arm,level.getServer().getPlayerList().getPlayers().getFirst(),source,2,0);
            hand("post_273_silver",Vec3.atBottomCenterOf(ROOT).add(0,6,0),0,90);
        });
    }
    /** 逐步等待手持、位置及服务端同步；每次放置返回即验证预测，完成后截图上下分框的出口预告。 */
    public static boolean tick(Minecraft mc)throws Exception{
        if(phase!=lastPhase){System.out.println("Mount review phase: "+phase+" / tile "+tile);lastPhase=phase;}
        if(++ticks>600)throw new AssertionError("Top mounting phase timed out: "+phase+" / eye "+mc.player.getEyePosition()+" / hand "+mc.player.getMainHandItem());
        switch(phase){
            case 0 -> {if(!ready(mc,"post_273_silver",ROOT.getY()+6))return false;place(mc,ROOT,ROOT.above(3));phase=1;ticks=0;}
            case 1 -> {if(ticks<20)return false;synced(mc,ROOT.above(3));hand("board_green_middle_center",Vec3.atBottomCenterOf(ROOT).add(1.6,3.2795,0),0,90);phase=2;ticks=0;}
            case 2 -> {if(!ready(mc,"board_green_middle_center",ROOT.getY()+3.2795))return false;place(mc,ROOT.east(),MAIN);tile=1;phase=3;ticks=0;}
            case 3 -> {if(ticks<20)return false;synced(mc,tile==1?MAIN:target(tile-1));if(tile<9){edgeHand(mc);phase=4;}else{upperHand(mc);phase=5;}ticks=0;}
            case 4 -> {if(!ready(mc,"board_green_middle_center",edgePoint(mc).y))return false;var hit=(BlockHitResult)mc.player.pick(5,1,false);if(!hit.getBlockPos().equals(from(tile)))throw new AssertionError("Main panel edge ray missed");mc.gameMode.useItemOn(mc.player,InteractionHand.MAIN_HAND,hit);remember(mc,target(tile));tile++;phase=3;ticks=0;}
            case 5 -> {if(!ready(mc,"board_green_middle_center",ROOT.getY()+5.8795))return false;place(mc,ROOT,NUMBER);phase=6;ticks=0;}
            case 6 -> {if(ticks<20)return false;synced(mc,NUMBER);var number=(SignEntity)mc.level.getBlockEntity(NUMBER);var main=(SignEntity)mc.level.getBlockEntity(MAIN);if(number.assembly.equals(main.assembly)||main.members.size()!=9||number.members.size()!=1)throw new AssertionError("Mounted exit number merged with main panel");var point=number.bounds(0,0).getCenter().add(-.45,0,0);hand("board_green_middle_center",point.add(0,0,-3),0,0);phase=7;ticks=0;}
            case 7 -> {var number=(SignEntity)mc.level.getBlockEntity(NUMBER);if(!ready(mc,"board_green_middle_center",number.bounds(0,0).getCenter().y))return false;var hit=(BlockHitResult)mc.player.pick(5,1,false);if(!hit.getBlockPos().equals(NUMBER))throw new AssertionError("Exit number edge ray missed");mc.gameMode.useItemOn(mc.player,InteractionHand.MAIN_HAND,hit);remember(mc,NUMBER.west());phase=8;ticks=0;}
            case 8 -> {if(ticks<20)return false;synced(mc,NUMBER.west());mc.getSingleplayerServer().execute(SignMountWorldChecks::decorate);phase=9;ticks=0;}
            case 9 -> {var number=(SignEntity)mc.level.getBlockEntity(NUMBER);if(number.scene.getAsJsonArray("layers").isEmpty()||Math.abs(number.shiftY+.42)>.0001)return false;if(number.members.size()!=2)throw new AssertionError("Exit number must remain a two-tile panel");hand("board_green_middle_center",new Vec3(16.4,73,-6),0,0);screenshot=true;phase=10;ticks=0;}
            case 10 -> {if(!saved)return false;Files.writeString(Path.of("sign-mount-result.txt"),"PASS: native packets confirmed 3m top post, top-face board mounting, separate 3x3 main and 2x1 exit number; prediction equals server; screenshot sign-exit-mount.png");return true;}
            default -> { }
        }return false;
    }
    /** 输出一张原生 GPU 截图，留出同步与渲染帧后才完成验收。 */
    public static void frame(Minecraft mc){if(screenshot&&!saving&&++frames>60){saving=true;Screenshot.grab(Path.of(".").toFile(),"sign-exit-mount.png",mc.getMainRenderTarget(),1,message->{saved=true;});}}
    /** 主牌按三列三行续接，首行横向续板，其他行点击下方牌的上边缘。 */
    private static BlockPos target(int index){return MAIN.west(index%3).above(index/3);}
    /** 返回下一块牌的唯一来源，跨空白处也只点击已装牌。 */
    private static BlockPos from(int index){return index<3?target(index).east():target(index).below();}
    /** 下一次续接的可见边缘位置，不依赖外包围盒的中间空隙。 */
    private static Vec3 edgePoint(Minecraft mc){var source=(SignEntity)mc.level.getBlockEntity(from(tile));return source.bounds(0,0).getCenter().add(tile<3?-.45:0,tile<3?0:.45,0);}
    /** 同步玩家观察点到目标边缘前方，再等待客户端位置确认。 */
    private static void edgeHand(Minecraft mc){hand("board_green_middle_center",edgePoint(mc).add(0,0,-3),0,0);}
    /** 上方编号牌从悬臂自身上横杆顶面安装，比三列主牌少一列并靠右对齐，不加多余的外露延长杆。 */
    private static void upperHand(Minecraft mc){hand("board_green_middle_center",Vec3.atBottomCenterOf(ROOT).add(.8,5.8795,0),0,90);}
    /** 用生产拾取调用原生物品交互，顶面必须真实命中 UP，且新部件立即出现在预期位置。 */
    private static void place(Minecraft mc,BlockPos owner,BlockPos target){
        var hit=(BlockHitResult)mc.player.pick(5,1,false);if(!hit.getBlockPos().equals(owner)||hit.getDirection()!=Direction.UP)throw new AssertionError("Top ray mismatch: "+hit.getBlockPos()+" / "+hit.getDirection());mc.gameMode.useItemOn(mc.player,InteractionHand.MAIN_HAND,hit);remember(mc,target);
    }
    /** 保存实际预测偏移；未发生预测放置直接失败，不能仅靠随后服务端补出方块通过。 */
    private static void remember(Minecraft mc,BlockPos target){if(!(mc.level.getBlockEntity(target) instanceof SignEntity sign))throw new AssertionError("Top/edge placement prediction missing: "+target);prediction=new Vec3(sign.shiftX,sign.shiftY,sign.shiftZ);}
    /** 等待原生确认后比对预测，防止方块短暂出现后被服务端撤销。 */
    private static void synced(Minecraft mc,BlockPos target){if(!(mc.level.getBlockEntity(target) instanceof SignEntity sign)||new Vec3(sign.shiftX,sign.shiftY,sign.shiftZ).distanceToSqr(prediction)>1e-12)throw new AssertionError("Top mounting server sync differs: "+target);}
    /** 只有所需手持、观察高度及世界实体均已同步才允许下一次客户端动作。 */
    private static boolean ready(Minecraft mc,String model,double eyeY){return mc.screen==null&&mc.player.getMainHandItem().is(SignBlocks.ALL.get(model).get().asItem())&&Math.abs(mc.player.getEyePosition().y-eyeY)<.02&&mc.level.getBlockEntity(ROOT) instanceof SignEntity sign&&sign.supportHeight==3;}
    /** 通过现有服务端物品与位置同步设置动作前提，不直接改客户端库存或坐标。 */
    private static void hand(String model,Vec3 eye,float yaw,float pitch){var server=Minecraft.getInstance().getSingleplayerServer();server.execute(()->{var player=server.getPlayerList().getPlayers().getFirst();player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(SignBlocks.ALL.get(model).get()));player.connection.teleport(eye.x,eye.y-player.getEyeHeight(),eye.z,yaw,pitch);});}
    /** 将给定随包模板应用到各自牌组并留八厘米缝；保留两个独立可编辑画布。 */
    private static void decorate(){
        var level=Minecraft.getInstance().getSingleplayerServer().overworld();
        for(var pos:new BlockPos[]{MAIN,NUMBER}){var source=(SignEntity)level.getBlockEntity(pos);var scene=SignScene.fit(SignScene.template(SignCatalog.read("templates/expressway_exit_"+(pos.equals(MAIN)?"advance":"number")+".json")),source.scene.get("width").getAsDouble(),source.scene.get("height").getAsDouble());
            if(pos.equals(NUMBER))scene.getAsJsonArray("layers").get(3).getAsJsonObject().addProperty("text","145");
            for(var member:SignAssembly.members(source,null)){member.scene=scene.deepCopy();member.shiftX=.1;member.shiftY=pos.equals(NUMBER)?-.42:-.5;member.changed();}}
    }
    /** 在服务端创建北向的杆件夹具，所有状态通过正常方块实体包同步。 */
    private static SignEntity put(BlockPos pos,String model){var level=Minecraft.getInstance().getSingleplayerServer().overworld();level.setBlock(pos,SignBlocks.ALL.get(model).get().defaultBlockState().setValue(FacilityBlock.FACING,Direction.NORTH),3);return (SignEntity)level.getBlockEntity(pos);}
}
