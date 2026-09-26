package top.nanhaiblog.slcatcityfacilities.registry;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** 实体注册工厂只依赖游戏类型，避免将加载器特有构造接口暴露给共享定义。 */
@FunctionalInterface
public interface EntityFactory<T extends BlockEntity> {
    /** 在指定位置和实际方块状态下创建独立实体，不读取其他注册表状态。 */
    T create(BlockPos position, BlockState state);
}
