package top.nanhaiblog.slcatcityfacilities;

import net.minecraft.core.*;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.*;
import top.nanhaiblog.slcatcityfacilities.block.FacilityBlock;
import top.nanhaiblog.slcatcityfacilities.registry.SignBlocks;
import top.nanhaiblog.slcatcityfacilities.roadsign.*;

/** 可调悬臂顶接与上下独立出口牌的真实射线回归；只写独立测试世界。 */
public final class SignMountingChecks {
    /** 静态断言不持有世界状态。 */
    private SignMountingChecks(){}
    /** 两种外观、四向和 1/3/8 米架高均验证空隙、碰撞与顶部续柱，再搭出独立主牌和出口编号。 */
    public static void verify(GameTestHelper helper,ServerPlayer player,BlockPos root){
        var level=helper.getLevel();int index=0;
        for(String finish:new String[]{"silver","black"})for(var face:Direction.Plane.HORIZONTAL)for(int height:new int[]{1,3,8}){
            var pos=root.east(index++*5);level.getChunk(pos);level.getChunk(pos.north(2));level.getChunk(pos.south(2));
            var source=put(helper,pos,"cantilever_"+finish,face);source.supportHeight=height;var side=face.getClockWise();
            var gap=Vec3.atBottomCenterOf(pos).add(side.getStepX()*.9,height/2.0,side.getStepZ()*.9);
            var from=gap.add(face.getStepX()*2,0,face.getStepZ()*2);var to=gap.add(-face.getStepX()*2,0,-face.getStepZ()*2);
            helper.assertTrue(source.shape().clip(from,to,BlockPos.ZERO)==null,"悬臂空隙不能被整盒挡住: "+face+height+finish);
            helper.assertTrue(level.noCollision(null,new AABB(gap.x-.04,gap.y-.04,gap.z-.04,gap.x+.04,gap.y+.04,gap.z+.04)),"原生碰撞查询也保留悬臂空隙");
            var top=Vec3.atBottomCenterOf(pos).add(0,height,0);var hit=ray(helper,player,top,Direction.UP,pos);
            helper.assertTrue(hit.getDirection()==Direction.UP&&Math.abs(hit.getLocation().y-top.y)<1e-6,"顶面射线随架高更新");
            var body=new AABB(top.x-.04,top.y-.05,top.z-.04,top.x+.04,top.y+.05,top.z+.04);
            helper.assertTrue(!level.noCollision(null,body),"高位立柱顶部参与原生跨格碰撞");
            player.setGameMode(GameType.SURVIVAL);var stack=new ItemStack(SignBlocks.ALL.get("post_273_"+finish).get(),2);player.setItemInHand(InteractionHand.MAIN_HAND,stack);
            stack.useOn(new UseOnContext(player,InteractionHand.MAIN_HAND,hit));var target=pos.above(height);
            helper.assertTrue(level.getBlockEntity(target) instanceof SignEntity,"续柱归属格必须位于实际架顶: "+height+face+finish);
            var post=(SignEntity)level.getBlockEntity(target);
            helper.assertTrue(SignSupports.endpoint(post,0).distanceToSqr(SignSupports.endpoint(source,1))<1e-8&&post.assembly.equals(source.assembly)&&stack.getCount()==1,"竖杆端口齐平、不插入悬臂并扣一物品");
            stack.useOn(new UseOnContext(player,InteractionHand.MAIN_HAND,hit));helper.assertTrue(stack.getCount()==1,"已连接的顶部拒绝重复装柱且不扣物品");
        }
        verifyExit(helper,player,root.south(12));
    }
    /** 顶面点击把牌装到横杆前，主牌上方紧邻编号牌仍独立；两牌都能继续拼板并各自保存外框和版面。 */
    private static void verifyExit(GameTestHelper helper,ServerPlayer player,BlockPos root){
        var level=helper.getLevel();for(int x=-2;x<=4;x++)for(int z=-2;z<=2;z++)level.getChunk(root.offset(x,0,z));
        put(helper,root,"arm_159_silver",Direction.NORTH);
        player.setGameMode(GameType.SURVIVAL);var stack=new ItemStack(SignBlocks.ALL.get("board_green_middle_center").get(),20);player.setItemInHand(InteractionHand.MAIN_HAND,stack);
        var top=Vec3.atBottomCenterOf(root).add(.2,.0795,0);var hit=ray(helper,player,top,Direction.UP,root);stack.useOn(new UseOnContext(player,InteractionHand.MAIN_HAND,hit));
        var firstPos=root.north();helper.assertTrue(level.getBlockEntity(firstPos) instanceof SignEntity&&level.getBlockState(root.above()).isAir(),"点横杆顶面在前方竖直贴牌，不向上堆一格");
        var first=(SignEntity)level.getBlockEntity(firstPos);helper.assertTrue(first.shiftZ>.5&&first.getBlockState().getValue(FacilityBlock.FACING)==Direction.NORTH,"顶面贴牌朝向玩家并与杆体贴合");
        // 主牌先拼右侧一列，编号牌随后装在这列上方，再补其余板块以覆盖与另一牌相邻的续接。
        for(int y=1;y<3;y++)extend(helper,player,(SignEntity)level.getBlockEntity(firstPos.above(y-1)),Direction.UP,firstPos.above(y));
        var upper=put(helper,root.west().above(3),"arm_159_silver",Direction.NORTH);
        hit=ray(helper,player,Vec3.atBottomCenterOf(upper.getBlockPos()).add(.2,.0795,0),Direction.UP,upper.getBlockPos());stack.useOn(new UseOnContext(player,InteractionHand.MAIN_HAND,hit));
        var numberPos=firstPos.west().above(3);var number=(SignEntity)level.getBlockEntity(numberPos);
        helper.assertTrue(number!=null&&!number.assembly.equals(first.assembly)&&number.members.size()==1&&first.members.size()==3,"紧邻同色主牌的编号首板保持独立，不产生接缝或合并画布");
        extend(helper,player,number,Direction.WEST,numberPos.west());
        for(int x=1;x<3;x++)for(int y=0;y<3;y++)extend(helper,player,(SignEntity)level.getBlockEntity(firstPos.west(x-1).above(y)),Direction.WEST,firstPos.west(x).above(y));
        helper.assertTrue(first.members.size()==9&&number.members.size()==2&&first.scene.get("height").getAsInt()==1536&&number.scene.get("width").getAsInt()==1024,"三乘三主牌及两乘一编号牌分别扩展，互不并组");
        first.scene=SignScene.fit(SignScene.template(SignCatalog.read("templates/expressway_exit_advance.json")),1536,1536);
        number.scene=SignScene.fit(SignScene.template(SignCatalog.read("templates/expressway_exit_number.json")),1024,512);
        helper.assertTrue(!first.scene.equals(number.scene),"主牌与编号使用各自可编辑模板");
        var saved=number.saveWithFullMetadata(level.registryAccess());var restored=(SignEntity)net.minecraft.world.level.block.entity.BlockEntity.loadStatic(numberPos,number.getBlockState(),saved,level.registryAccess());
        helper.assertTrue(restored.assembly.equals(number.assembly)&&restored.scene.equals(number.scene),"独立编号牌的身份和内容经 NBT 保留");
    }
    /** 从已放牌的指定边缘真实续接一板，断言目标存在且归属来源牌组，不伪造命中面。 */
    private static void extend(GameTestHelper helper,ServerPlayer player,SignEntity source,Direction edge,BlockPos target){
        var point=source.bounds(0,0).getCenter().add(edge.getStepX()*.45,edge.getStepY()*.45,edge.getStepZ()*.45);
        var hit=ray(helper,player,point,Direction.NORTH,source.getBlockPos());player.getMainHandItem().useOn(new UseOnContext(player,InteractionHand.MAIN_HAND,hit));
        helper.assertTrue(helper.getLevel().getBlockEntity(target) instanceof SignEntity tile&&tile.assembly.equals(source.assembly),"边缘续板只扩展点击的牌组: "+target);
    }
    /** 在专用场地创建固定朝向的测试结构，不依赖其他测试遗留方块。 */
    private static SignEntity put(GameTestHelper helper,BlockPos pos,String model,Direction facing){
        helper.getLevel().setBlock(pos,SignBlocks.ALL.get(model).get().defaultBlockState().setValue(FacilityBlock.FACING,facing),2);return (SignEntity)helper.getLevel().getBlockEntity(pos);
    }
    /** 设置真实玩家视线并使用生产拾取；顶部从上方俯视但保留北向安装朝向，明确校验命中的归属格。 */
    private static BlockHitResult ray(GameTestHelper helper,ServerPlayer player,Vec3 point,Direction outward,BlockPos owner){
        var eye=point.add(outward.getStepX()*3,outward.getStepY()*3,outward.getStepZ()*3);player.setPos(eye.x,eye.y-player.getEyeHeight(),eye.z);
        player.setYRot(outward==Direction.UP?0:outward.getOpposite().toYRot());player.setYHeadRot(player.getYRot());player.setXRot(outward==Direction.UP?90:0);
        var hit=(BlockHitResult)player.pick(5,1,false);helper.assertTrue(hit.getType()==HitResult.Type.BLOCK&&hit.getBlockPos().equals(owner),"真实射线命中预期结构: "+owner+" / "+hit.getBlockPos());return hit;
    }
}
