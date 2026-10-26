package top.nanhaiblog.slcatcityfacilities;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import top.nanhaiblog.slcatcityfacilities.block.FacilityBlock;
import top.nanhaiblog.slcatcityfacilities.registry.SignBlocks;
import top.nanhaiblog.slcatcityfacilities.roadsign.SignEntity;

/** 使用原生世界碰撞查询和玩家移动验证跨格桁架，避免只检查方块返回的包围盒。 */
public final class SignCollisionChecks {
    /** 检查器不保存玩家或世界引用。 */
    private SignCollisionChecks(){}

    /** 在独立空域验证两种桁架四向的两段阻挡、顶部承重、变换后更新及跨格点击拆除；root 为已加载测试区域原点。 */
    public static void verify(GameTestHelper helper,ServerPlayer player,BlockPos root){
        var level=helper.getLevel();int index=0;
        for(String finish:new String[]{"silver","black"})for(var face:Direction.Plane.HORIZONTAL){
            var pos=root.east(index++*8);var right=face.getClockWise();
            for(int x=-4;x<=4;x++)for(int z=-4;z<=4;z++){
                level.getChunk(pos.offset(x,0,z));
                for(int y=-2;y<=4;y++)level.setBlock(pos.offset(x,y,z),Blocks.AIR.defaultBlockState(),2);
            }
            level.setBlock(pos,SignBlocks.ALL.get("truss_"+finish).get().defaultBlockState().setValue(FacilityBlock.FACING,face),2);
            var sign=(SignEntity)level.getBlockEntity(pos);
            for(double distance:new double[]{.2,1.2,1.8}){
                var point=Vec3.atBottomCenterOf(pos).add(right.getStepX()*distance,.4,right.getStepZ()*distance);
                helper.assertTrue(!level.noCollision(new AABB(point,point).inflate(.04)),"桁架每一段必须进入原生世界碰撞查询: "+finish+face+distance);
                for(var side:new Direction[]{face,face.getOpposite()}){
                    var start=point.add(side.getStepX()*1.5,-.2,side.getStepZ()*1.5);
                    player.setPos(start.x,start.y,start.z);player.setOnGround(false);
                    player.move(MoverType.SELF,new Vec3(-side.getStepX()*2,0,-side.getStepZ()*2));
                    var bounds=sign.bounds(sign.yaw,sign.pitch);var body=player.getBoundingBox();
                    helper.assertTrue(!body.intersects(bounds)&&player.position().distanceTo(start)<1.5,"玩家从正反两面移动均被桁架阻挡: "+finish+face+distance+side);
                }
                player.setPos(point.x,sign.bounds(0,0).maxY+1,point.z);player.setOnGround(false);
                player.move(MoverType.SELF,new Vec3(0,-2,0));
                helper.assertTrue(Math.abs(player.getY()-sign.bounds(0,0).maxY)<1e-6,"两段顶部都能承载玩家: "+finish+face+distance);
            }
            var oldBounds=sign.bounds(0,0);sign.yaw=30;sign.pitch=12;sign.shiftY=3;
            var moved=sign.bounds(sign.yaw,sign.pitch);var point=moved.getCenter();
            helper.assertTrue(!level.noCollision(new AABB(point,point).inflate(.04))&&level.noCollision(oldBounds.deflate(.05)),"旋转和移高后碰撞更新，原位置不残留幽灵碰撞");
            sign.yaw=0;sign.pitch=0;sign.shiftY=0;
            point=Vec3.atBottomCenterOf(pos).add(right.getStepX()*1.8,.4,right.getStepZ()*1.8);
            var eye=point.add(face.getStepX()*3,0,face.getStepZ()*3);
            player.setPos(eye.x,eye.y-player.getEyeHeight(),eye.z);player.setYRot(face.getOpposite().toYRot());player.setXRot(0);player.setYHeadRot(player.getYRot());
            var hit=player.pick(5,1,false);
            helper.assertTrue(hit instanceof net.minecraft.world.phys.BlockHitResult block&&block.getBlockPos().equals(pos),"第二格远端选中真实归属格: "+finish+face+" / "+hit);
            helper.assertTrue(player.gameMode.destroyBlock(pos)&&level.noCollision(oldBounds.deflate(.05)),"原生拆除后跨格碰撞立即消失");
        }
    }
}
