package top.nanhaiblog.slcatcityfacilities.vehicle;

import com.mojang.blaze3d.vertex.PoseStack;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import net.minecraft.client.renderer.SubmitNodeStorage;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.*;
import net.minecraft.world.phys.shapes.Shapes;
import net.neoforged.neoforge.common.Tags;

/** 单车左右灯共用的投影物。静态网格每刻更新一次，动态网格取当前帧的动作和位置。 */
final class LampScene implements AutoCloseable {
    private static final Direction[] SIDES=Direction.values();
    final ShadowMesh blocks=new ShadowMesh(),actors=new ShadowMesh();
    private final Int2ObjectOpenHashMap<Entity> pending=new Int2ObjectOpenHashMap<>();
    private final PoseStack poses=new PoseStack();
    private int vehicle=-1,tick=-1;
    private int range;
    private double sin,cos;
    private Vec3 anchor;

    /** 以车头为起点筛掉光锥外的列。预留一刻位移和转向余量，近光不扫描远光末端。 */
    private boolean inside(double dx,double dz,double margin){
        double forward=dz*cos-dx*sin-3.2;
        return forward>=-margin&&forward<=range+margin&&Math.abs(dx*cos+dz*sin)<1.6+.6*forward+margin;
    }

    /** 扫描已加载区域并剔除相邻方块的共面。台阶只剔除贴住方块边界的面，保留中间高度的踏面。 */
    private void terrain(Car car){
        vehicle=car.getId();
        tick=car.tickCount;
        var level=car.level();
        var pos=new BlockPos.MutableBlockPos();
        var adjacent=new BlockPos.MutableBlockPos();
        var origin=car.blockPosition();
        anchor=Vec3.atLowerCornerOf(origin);
        int radius=range+6;
        for(int x=-radius;x<=radius;x++)for(int z=-radius;z<=radius;z++){
            if(!inside(x,z,3.5))continue;
            pos.setWithOffset(origin,x,0,z);
            var chunk=level.getChunkSource().getChunkNow(pos.getX()>>4,pos.getZ()>>4);
            if(chunk==null)continue;
            for(int y=-4;y<=3;y++){
                pos.setY(origin.getY()+y);
                var state=chunk.getBlockState(pos);
                if(state.isAir()||state.is(Tags.Blocks.GLASS_PANES)
                    ||state.is(Tags.Blocks.GLASS_BLOCKS)&&!state.is(Tags.Blocks.GLASS_BLOCKS_TINTED)
                    ||state.is(Blocks.ICE))continue;
                var shape=state.getOcclusionShape();
                if(shape.isEmpty()){
                    if(state.getCollisionShape(level,pos).isEmpty())continue;
                    shape=state.getShape(level,pos);
                }
                if(shape.isEmpty())continue;
                int faces=0;
                for(var side:SIDES){
                    adjacent.setWithOffset(pos,side);
                    var next=level.getBlockState(adjacent);
                    if(!next.isSolidRender()&&(shape==Shapes.block()||Block.shouldRenderFace(level,pos,state,next,side)))
                        faces|=1<<side.get3DDataValue();
                }
                if(shape==Shapes.block())blocks.box(x,y,z,x+1,y+1,z+1,faces);
                else for(var a:shape.toAabbs()){
                    int inset=(a.minY>0?1:0)|(a.maxY<1?2:0)|(a.minZ>0?4:0)|(a.maxZ<1?8:0)
                        |(a.minX>0?16:0)|(a.maxX<1?32:0);
                    blocks.box((float)(x+a.minX),(float)(y+a.minY),(float)(z+a.minZ),
                        (float)(x+a.maxX),(float)(y+a.maxY),(float)(z+a.maxZ),faces|inset);
                }
            }
        }
        blocks.upload();
    }

    /** 在原版实体绘制前登记候选。排除本车、乘员、隐身和旁观者，保留不在观察者视野内的物体。 */
    void begin(Car car,float partial){
        var center=car.getPosition(partial);
        double angle=car.getViewYRot(partial)*Mth.DEG_TO_RAD;
        sin=Math.sin(angle);
        cos=Math.cos(angle);
        int distance=car.controls.beam()==CarControls.HIGH?35:20;
        if(tick!=car.tickCount||vehicle!=car.getId()||range!=distance){
            range=distance;
            terrain(car);
        }
        int radius=range+6;
        var region=new AABB(center,center).inflate(radius,4,radius);
        pending.clear();
        for(var e:car.level().getEntities(car,region)){
            if(e.isRemoved()||e.isSpectator()||e.isInvisible()||e.isPassengerOfSameVehicle(car))continue;
            if(!(e instanceof LivingEntity||e instanceof Car||e.isPickable()||e.canBeCollidedWith(car)))continue;
            var p=e.getPosition(partial);
            var box=e.getBoundingBox();
            if(inside(p.x-center.x,p.z-center.z,Math.max(box.getXsize(),box.getZsize())+1))
                pending.put(e.getId(),e);
        }
    }

    /** 复用原版已经摆好姿态的主体模型及相机相对矩阵。只收一次，盔甲和重复轮廓不叠加。 */
    void capture(int id,SubmitNodeStorage.ModelSubmit<?> submit){
        if(pending.remove(id)==null)return;
        poses.last().set(submit.pose());
        submit.model().renderToBuffer(poses,actors.writer(),0,0);
    }

    /** 未被相机看见或不使用原版骨骼的实体仍然投影。斜停车辆沿真实车身切片，避免把外接盒的空角投到路上。 */
    void finish(Vec3 eye,float t){
        for(var e:pending.values()){
            var pos=e.getPosition(t);
            if(e instanceof Car c){
                for(var shape:CarBox.at(c.spec(),pos,c.getViewYRot(t)).slices())
                    actors.box(shape.bounds(),-eye.x,-eye.y,-eye.z);
            }else{
                var offset=pos.subtract(e.position()).subtract(eye);
                actors.box(e.getBoundingBox(),offset.x,offset.y,offset.z);
            }
        }
        pending.clear();
        actors.upload();
    }

    /** 返回方块批次的世界原点。仅在扣除插值车位后才将结果转换为浮点数。 */
    Vec3 blockOrigin(){return anchor;}

    /** 此槽位下一次启用必须重取地形，不能沿用上个世界的方块数据。 */
    void reset(){vehicle=-1;pending.clear();}

    /** 随客户端设备释放两组独立的投影网格。 */
    @Override public void close(){blocks.close();actors.close();}
}
