package top.nanhaiblog.slcatcityfacilities.parking;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import top.nanhaiblog.slcatcityfacilities.barrier.BarrierEntity;
import top.nanhaiblog.slcatcityfacilities.compat.LoadedChunks;
import top.nanhaiblog.slcatcityfacilities.control.InteractionRange;
import top.nanhaiblog.slcatcityfacilities.item.ParkingCardItem;
import top.nanhaiblog.slcatcityfacilities.item.PlateConfiguratorItem;
import top.nanhaiblog.slcatcityfacilities.recognizer.RecognizerEntity;

/** 发卡与刷卡的服务端入口；物品只携带引用，权限、档案及道闸身份均现场重验。 */
public final class CardAccess {
    /** 无跨世界静态状态，不创建服务单例。 */
    private CardAccess() {}

    /** 管理者持扳手打开页面后，按背包槽位寻找首张空白卡并原位绑定；含副手，失败不创建卡号。 */
    public static void issue(ServerPlayer player, ParkingServerEntity server) {
        var lot = server.lot(); ParkingPayments.requireManager(player, lot);
        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
            var stack = player.getInventory().getItem(slot);
            if (!(stack.getItem() instanceof ParkingCardItem) || stack.getCount() != 1 || !ParkingCardItem.id(stack).isEmpty()
                    || !PlateConfiguratorItem.value(stack, "parkingArchive").isEmpty()) continue;
            String id = lot.cards.issue();
            PlateConfiguratorItem.value(stack, "parkingArchive", server.archive);
            PlateConfiguratorItem.value(stack, "parkingCard", id);
            player.getInventory().setChanged(); player.containerMenu.broadcastChanges();
            lot.log(id, "card_issued", player.getUUID().toString()); return;
        }
        throw new IllegalArgumentException("error.slcatcityfacilities.blank_card_required");
    }

    /** 持卡玩家可步行刷卡；校验交互权限、端点身份与登记卡号后交给主机串行放行。 */
    public static void swipe(ServerPlayer player, InteractionHand hand, RecognizerEntity reader) {
        var world = (ServerLevel) player.level(); var pos = reader.getBlockPos();
        if (player.isSpectator() || !world.mayInteract(player, pos) || !InteractionRange.within(player, pos, 1)) return;
        var stack = player.getItemInHand(hand); var p = reader.parking;
        String reason = "offline";
        if (reader.cardReader() && stack.getItem() instanceof ParkingCardItem && p.server != null && p.gate != null
                && LoadedChunks.contains(world, p.server) && LoadedChunks.contains(world, p.gate)
                && world.getBlockEntity(p.server) instanceof ParkingServerEntity server && server.identity.equals(p.serverId)
                && world.getBlockEntity(p.gate) instanceof BarrierEntity gate && gate.identity.equals(p.gateId)) {
            try {
                var lot = server.lot(); String id = ParkingCardItem.id(stack);
                reason = !server.archive.equals(PlateConfiguratorItem.value(stack, "parkingArchive")) ? "card_invalid"
                        : lot.cards.reason(id, p.exit, lot.remaining());
                if (reason.isEmpty()) reason = gate.traffic.swipe(world, gate, reader, player, lot, id);
                if (!reason.isEmpty()) reader.display(2, lot.cards.entries.containsKey(id) ? id : "", reason, lot);
            } catch (IllegalArgumentException | IllegalStateException invalid) { reason = "offline"; }
        }
        player.displayClientMessage(Component.translatable("parking.slcatcityfacilities." + (reason.isEmpty() ? "card_allowed" : reason)), true);
    }
}
