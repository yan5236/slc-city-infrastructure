package top.nanhaiblog.slcatcityfacilities.vehicle.mixin;

import java.util.*;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.EntityGetter;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import top.nanhaiblog.slcatcityfacilities.vehicle.*;

/** 原版查询会把每个实体当作整块长方体，只将其中的跑车替换为本次扫过的车身截面。 */
@Mixin(EntityGetter.class)
public interface CarCollisionMixin {
    /** 保留其他实体碰撞，剔除斜停空角。若玩家已被车身压住则允许其走出。 */
    @Inject(method="getEntityCollisions",at=@At("RETURN"),cancellable=true)
    private void slcatCarShape(Entity actor,AABB query,CallbackInfoReturnable<List<VoxelShape>> callback){
        if(callback.getReturnValue().isEmpty())return;
        ArrayList<VoxelShape> result=null;
        for(Car car:((EntityGetter)this).getEntitiesOfClass(Car.class,query.inflate(1e-7))){
            if(!(car.getBoundingBox() instanceof CarBox box))continue;
            if(result==null)result=new ArrayList<>(callback.getReturnValue());
            boolean removed=result.removeIf(shape->!shape.isEmpty()&&shape.bounds().equals(box));
            if(!removed||!box.touches(query)||actor!=null&&box.touches(actor.getBoundingBox()))continue;
            for(var part:box.slices())if(part.bounds().intersects(query))result.add(part);
        }
        if(result!=null)callback.setReturnValue(result);
    }
}
