package top.nanhaiblog.slcatcityfacilities.item;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import top.nanhaiblog.slcatcityfacilities.control.ControlAccess;
import top.nanhaiblog.slcatcityfacilities.control.ControllerEntity;
import top.nanhaiblog.slcatcityfacilities.control.SignalEntity;

/** 连接仪将第一次点击保存在物品上，第二次点击切换唯一连接；无全局玩家状态。 */
public final class SignalLinkerItem extends Item {
    /** 每件连接仪独立保存选择，禁止堆叠导致选点混淆。 */
    public SignalLinkerItem(Properties properties) { super(properties.stacksTo(1)); }
    /** 验证双端权限、维度、身份与连接距离；停车设备按目标类型反馈，信号灯保留灯组提示。 */
    @Override
    public InteractionResult useOn(UseOnContext context) {
        if (!(context.getPlayer() instanceof ServerPlayer player)) return InteractionResult.SUCCESS;
        var level = player.level();
        BlockPos pos = ControlAccess.base(level, context.getClickedPos());
        if (!ControlAccess.allowed(player, pos, true)) return InteractionResult.FAIL;
        var entity = level.getBlockEntity(pos);
        String id = entity instanceof SignalEntity signal ? signal.identity() : entity instanceof ControllerEntity cabinet ? cabinet.identity() : top.nanhaiblog.slcatcityfacilities.parking.ParkingLinks.identity(entity);
        if (id == null) return InteractionResult.PASS;
        var stack = context.getItemInHand();
        CompoundTag old = LinkerSelection.read(stack);
        //? if >=1.21.11 {
        var stored = old;
        //?} else {
        /*var stored = new top.nanhaiblog.slcatcityfacilities.storage.TagValues(old);
        *///?}
        String dimension = level.dimension().identifier().toString();
        if (stored.getStringOr("dimension", "").equals(dimension) && old.contains("endpoint")) {
            BlockPos first = BlockPos.of(stored.getLongOr("endpoint", 0));
            LinkerSelection.clear(stack);
            if (first.equals(pos)) { message(player, "selection_cleared"); return InteractionResult.SUCCESS; }
            if (!ControlAccess.allowed(player, first, false) || first.distSqr(pos) > 128 * 128) {
                message(player, "invalid_endpoint"); return InteractionResult.FAIL;
            }
            var other = level.getBlockEntity(first);
            String oldId = other instanceof SignalEntity signal ? signal.identity() : other instanceof ControllerEntity cabinet ? cabinet.identity() : top.nanhaiblog.slcatcityfacilities.parking.ParkingLinks.identity(other);
            if (oldId == null || !oldId.equals(stored.getStringOr("identity", ""))) { message(player, "invalid_endpoint"); return InteractionResult.FAIL; }
            try {
                if(top.nanhaiblog.slcatcityfacilities.parking.ParkingLinks.connect(other,entity)) {
                    var parking=((top.nanhaiblog.slcatcityfacilities.recognizer.RecognizerEntity)other).parking;
                    boolean linked=entity instanceof top.nanhaiblog.slcatcityfacilities.parking.ParkingServerEntity?parking.server!=null:parking.gate!=null;
                    message(player,linked?(entity instanceof top.nanhaiblog.slcatcityfacilities.parking.ParkingServerEntity?"parking_server_linked":"barrier_linked"):"unlinked");return InteractionResult.SUCCESS;
                }
            } catch(IllegalArgumentException invalid) {player.displayClientMessage(Component.translatable(invalid.getMessage()),true);return InteractionResult.FAIL;}
            SignalEntity signal = entity instanceof SignalEntity value ? value : other instanceof SignalEntity value ? value : null;
            ControllerEntity cabinet = entity instanceof ControllerEntity value ? value : other instanceof ControllerEntity value ? value : null;
            if (signal != null && cabinet != null) {
                if (signal.linkedTo(cabinet)) { signal.unlink(); message(player, "unlinked"); }
                else { signal.link(cabinet); message(player, "linked"); }
                return InteractionResult.SUCCESS;
            }
        }
        CompoundTag selection = new CompoundTag();
        selection.putLong("endpoint", pos.asLong());
        selection.putString("dimension", dimension);
        selection.putString("identity", id);
        LinkerSelection.write(stack, selection);
        message(player, "selected");
        return InteractionResult.SUCCESS;
    }
    /** 在动作栏显示短反馈，不向聊天记录反复写入。 */
    private static void message(ServerPlayer player, String key) {
        player.displayClientMessage(Component.translatable("message.slcatcityfacilities." + key), true);
    }
}
