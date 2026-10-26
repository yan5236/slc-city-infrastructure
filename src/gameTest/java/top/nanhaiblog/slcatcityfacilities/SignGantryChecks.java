package top.nanhaiblog.slcatcityfacilities;

import net.minecraft.core.*;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.*;
import top.nanhaiblog.slcatcityfacilities.block.FacilityBlock;
import top.nanhaiblog.slcatcityfacilities.registry.SignBlocks;
import top.nanhaiblog.slcatcityfacilities.roadsign.*;

/** 两米龙门架的真实射线、端口续接与大牌安装回归；只在独立游戏测试世界执行。 */
public final class SignGantryChecks {
    /** 测试工具无实例或跨世界状态。 */
    private SignGantryChecks(){}
    /** 两种桁架在四向均按两米接长并验证实体阻挡；第二格可贴牌，随后跨空白拼成三乘二大牌，重复占用不扣物品。 */
    public static void verify(GameTestHelper helper,ServerPlayer player,BlockPos root){
        var level=helper.getLevel();int index=0;
        for(String finish:new String[]{"silver","black"})for(var face:Direction.Plane.HORIZONTAL){
            var pos=root.east(index++*8);var right=face.getClockWise();
            for(int x=-4;x<=5;x++)for(int z=-4;z<=5;z++){level.getChunk(pos.offset(x,0,z));for(int y=-1;y<=3;y++)level.setBlock(pos.offset(x,y,z),Blocks.AIR.defaultBlockState(),2);}
            level.setBlock(pos,SignBlocks.ALL.get("truss_"+finish).get().defaultBlockState().setValue(FacilityBlock.FACING,face),2);
            var source=(SignEntity)level.getBlockEntity(pos);var end=SignSupports.endpoint(source,1);
            player.setGameMode(GameType.SURVIVAL);var stack=new ItemStack(SignBlocks.ALL.get("truss_"+finish).get(),3);player.setItemInHand(InteractionHand.MAIN_HAND,stack);
            var hit=ray(helper,player,end.add(0,.45,0),right,pos);stack.useOn(new UseOnContext(player,InteractionHand.MAIN_HAND,hit));
            var next=pos.relative(right,2);helper.assertTrue(level.getBlockEntity(next) instanceof SignEntity,"两米桁架续接归属格必须前进两格: "+face+finish);
            var extension=(SignEntity)level.getBlockEntity(next);
            helper.assertTrue(extension.assembly.equals(source.assembly)&&SignSupports.endpoint(extension,0).distanceToSqr(end)<1e-8&&stack.getCount()==2,"桁架无重叠接长、共享身份且消耗一个物品");
            stack.useOn(new UseOnContext(player,InteractionHand.MAIN_HAND,hit));helper.assertTrue(stack.getCount()==2,"已接端口拒绝重复续接且不扣物品");
            hit=ray(helper,player,SignSupports.endpoint(source,0).add(0,.45,0),right.getOpposite(),pos);stack.useOn(new UseOnContext(player,InteractionHand.MAIN_HAND,hit));
            var previous=(SignEntity)level.getBlockEntity(pos.relative(right,-2));
            helper.assertTrue(previous!=null&&previous.assembly.equals(source.assembly)&&SignSupports.endpoint(previous,1).distanceToSqr(SignSupports.endpoint(source,0))<1e-8&&stack.getCount()==1,"反向续接也按两米定位且保持端口连续");
            var click=Vec3.atBottomCenterOf(pos).add(right.getStepX()*1.2,.45,right.getStepZ()*1.2);
            stack=new ItemStack(SignBlocks.ALL.get("board_green_middle_center").get(),12);player.setItemInHand(InteractionHand.MAIN_HAND,stack);
            hit=ray(helper,player,click,face,pos);stack.useOn(new UseOnContext(player,InteractionHand.MAIN_HAND,hit));
            var firstPos=BlockPos.containing(click).relative(face);var first=(SignEntity)level.getBlockEntity(firstPos);
            helper.assertTrue(first!=null&&first.getBlockState().getValue(FacilityBlock.FACING)==face&&stack.getCount()==11,"点击桁架第二格在该格前方装牌，不退回第一格");
            var a=source.bounds(0,0).deflate(.02,0,.02);var b=first.bounds(0,0).deflate(.02,0,.02);
            double gap=face.getAxisDirection()==Direction.AxisDirection.POSITIVE?b.min(face.getAxis())-a.max(face.getAxis()):a.min(face.getAxis())-b.max(face.getAxis());
            helper.assertTrue(Math.abs(gap-.002)<1e-6,"牌背与桁架外弦保留两毫米间隙，不穿架");
            for(int i=1;i<6;i++){
                var target=firstPos.relative(right,i%3).above(i/3);var from=i<3?target.relative(right.getOpposite()):target.below();var tile=(SignEntity)level.getBlockEntity(from);
                var center=tile.bounds(0,0).getCenter().add(i<3?right.getStepX()*.45:0,i<3?0:.45,i<3?right.getStepZ()*.45:0);
                hit=ray(helper,player,center,face,from);stack.useOn(new UseOnContext(player,InteractionHand.MAIN_HAND,hit));
                helper.assertTrue(level.getBlockEntity(target) instanceof SignEntity joined&&joined.assembly.equals(first.assembly),"无背板续接三乘二大牌: "+i+face+finish);
            }
            helper.assertTrue(first.members.size()==6&&first.scene.get("width").getAsInt()==1536&&first.scene.get("height").getAsInt()==1024&&stack.getCount()==6,"整张三米乘两米牌共用画布且准确消耗六板");
        }
        verifyEnd(helper,player,root.north(12));
        SignCollisionChecks.verify(helper,player,root.north(24));
    }
    /** 右端部的竖向接口比横向座更接近默认横梁时，自动吸附与正面点击仍必须选横向座，保持整梁等高。 */
    private static void verifyEnd(GameTestHelper helper,ServerPlayer player,BlockPos root){
        var level=helper.getLevel();var endPos=root.east(5);var beamPos=root.east(3);level.getChunk(root);level.getChunk(endPos);
        level.setBlock(endPos,SignBlocks.ALL.get("gantry_end_right_silver").get().defaultBlockState().setValue(FacilityBlock.FACING,Direction.NORTH),2);
        var end=(SignEntity)level.getBlockEntity(endPos);end.shiftY=.15;
        level.setBlock(beamPos,SignBlocks.ALL.get("truss_silver").get().defaultBlockState().setValue(FacilityBlock.FACING,Direction.NORTH),2);
        var beam=(SignEntity)level.getBlockEntity(beamPos);SignSupports.place(beam,player);
        helper.assertTrue(SignSupports.endpoint(beam,1).distanceToSqr(SignSupports.endpoint(end,2))<1e-8,"自动吸附只能对接端部横向座，不能吸到竖向端口造成落差");
        level.setBlock(beamPos,Blocks.AIR.defaultBlockState(),2);var stack=new ItemStack(SignBlocks.ALL.get("truss_silver").get(),2);player.setItemInHand(InteractionHand.MAIN_HAND,stack);
        var hit=ray(helper,player,Vec3.atBottomCenterOf(endPos).add(0,.45,0),Direction.NORTH,endPos);stack.useOn(new UseOnContext(player,InteractionHand.MAIN_HAND,hit));
        helper.assertTrue(level.getBlockEntity(beamPos) instanceof SignEntity attached&&SignSupports.endpoint(attached,1).distanceToSqr(SignSupports.endpoint(end,2))<1e-8&&stack.getCount()==1,"正面点击右端部也从内侧反向接两米横梁");
    }
    /** 设置玩家视线后使用生产拾取；明确要求射线选中预期归属格，避免手造包掩盖跨格命中错误。 */
    private static BlockHitResult ray(GameTestHelper helper,ServerPlayer player,Vec3 point,Direction outward,BlockPos expected){
        var eye=point.add(outward.getStepX()*3,0,outward.getStepZ()*3);player.setPos(eye.x,eye.y-player.getEyeHeight(),eye.z);
        player.setYRot(outward.getOpposite().toYRot());player.setXRot(0);player.setYHeadRot(player.getYRot());
        var hit=(BlockHitResult)player.pick(5,1,false);helper.assertTrue(hit.getType()==HitResult.Type.BLOCK&&hit.getBlockPos().equals(expected),"真实射线命中桁架或牌面: "+expected+" / "+hit);return hit;
    }
}
