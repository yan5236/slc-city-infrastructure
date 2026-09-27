package top.nanhaiblog.slcatcityfacilities.parking;

import com.google.gson.JsonObject;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.AABB;
import top.nanhaiblog.slcatcityfacilities.compat.LoadedChunks;

/** 以两块地面为水平对角的检测体，底面取较低地面的顶面。 */
public record ParkingRegion(BlockPos first, BlockPos second, int offset, int height) {
    /** 限制选区工作量；两端仍由交互入口验证权限及距离。 */
    public ParkingRegion {
        if (Math.abs(first.getX()-second.getX()) > 127 || Math.abs(first.getZ()-second.getZ()) > 127
                || offset < -32 || offset > 32 || height < 1 || height > 32)
            throw new IllegalArgumentException("error.slcatcityfacilities.invalid_region");
    }
    /** 返回包含所选两块地面宽度的世界坐标体积。 */
    public AABB bounds() {
        int bottom = Math.min(first.getY(), second.getY()) + 1 + offset;
        return new AABB(Math.min(first.getX(), second.getX()), bottom, Math.min(first.getZ(), second.getZ()),
                Math.max(first.getX(), second.getX())+1, bottom+height, Math.max(first.getZ(), second.getZ())+1);
    }
    /** 检查整个选区区块均已加载；不为识别或防夹强行加载。 */
    public boolean loaded(ServerLevel level) {
        AABB box = bounds();
        for (int x = ((int)box.minX)>>4; x <= (((int)box.maxX-1)>>4); x++)
            for (int z = ((int)box.minZ)>>4; z <= (((int)box.maxZ-1)>>4); z++)
                if (!LoadedChunks.contains(level, new BlockPos(x<<4, (int)box.minY, z<<4))) return false;
        return !level.isOutsideBuildHeight(new BlockPos((int)box.minX,(int)box.minY,(int)box.minZ))
                && !level.isOutsideBuildHeight(new BlockPos((int)box.minX,(int)box.maxY-1,(int)box.minZ));
    }
    /** 编码稳定坐标和高度，不保存扫描结果。 */
    public JsonObject encode() {
        JsonObject data = new JsonObject(); data.addProperty("first", first.asLong()); data.addProperty("second", second.asLong());
        data.addProperty("offset", offset); data.addProperty("height", height); return data;
    }
    /** 解码并执行与新配置相同的尺寸约束。 */
    public static ParkingRegion decode(JsonObject data) {
        return new ParkingRegion(BlockPos.of(data.get("first").getAsLong()), BlockPos.of(data.get("second").getAsLong()),
                data.get("offset").getAsBigDecimal().intValueExact(), data.get("height").getAsBigDecimal().intValueExact());
    }
}
