package top.nanhaiblog.slcatcityfacilities;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import top.nanhaiblog.slcatcityfacilities.control.ControllerEntity;
import top.nanhaiblog.slcatcityfacilities.group.GroupCatalogStorage;
import top.nanhaiblog.slcatcityfacilities.network.ConfigNetworking;
import top.nanhaiblog.slcatcityfacilities.registry.*;
/** 独立服务端提供真实设备和扳手，只通过生产协议接受客户端方案。 */
public final class NetworkServerCheck {
    private static final BlockPos POS = new BlockPos(0, 81, 0);
    private static int phase, wait;
    private static boolean commandRegistered, clientReady;
    /** 测试事件入口无需实例。 */
    private NetworkServerCheck() {}
    /** 按显式测试模式分派道路夹具；默认等真实客户端连接后验证信号上传、续期及重开。 */
    public static void tick(MinecraftServer server) {
        if(Boolean.getBoolean("roadNetworkTests")){RoadNetworkServer.tick(server);return;}
        ParkingNetworkServer.register(server);
        if (phase == 3) {if(!Boolean.getBoolean("signalNetworkReload"))ParkingNetworkServer.tick(server);return;}
        if (Boolean.getBoolean("signalNetworkReload")) { verifyReload(server); return; }
        if (!commandRegistered) {
            server.getCommands().getDispatcher().register(net.minecraft.commands.Commands.literal("signal_network_ready")
                    .executes(context -> { clientReady = true; return 1; }));
            commandRegistered = true;
        }
        if (!clientReady || server.getPlayerList().getPlayers().isEmpty()) return;
        try {
            var player = server.getPlayerList().getPlayers().get(0);
            var level = server.overworld();
            if (phase == 0) {
                level.getChunkAt(POS);
                level.setBlock(POS, Blocks.AIR.defaultBlockState(), 3);
                level.setBlock(POS.above(), Blocks.AIR.defaultBlockState(), 3);
                level.setBlock(POS.below(), Blocks.STONE.defaultBlockState(), 3);
                var state = TrafficBlocks.TRAFFIC_CONTROLLER.get().defaultBlockState();
                level.setBlock(POS, state, 3);
                level.setBlock(POS.above(), state.setValue(DoublePlantBlock.HALF, DoubleBlockHalf.UPPER), 3);
                player.setGameMode(net.minecraft.world.level.GameType.CREATIVE);
                player.setNoGravity(true);
                player.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND, new net.minecraft.world.item.ItemStack(TrafficItems.CONFIGURATION_WRENCH.get()));
                server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), "tp @a 0.5 81 2.5");
                phase = 1; wait = 0; return;
            }
            if (phase == 1 && ++wait >= 60) { ConfigNetworking.open(player, POS); phase = 2; wait = 0; return; }
            if (phase == 2) {
                var cabinet = (ControllerEntity) level.getBlockEntity(POS);
                if (cabinet.configRevision() > 0) {
                    var expected = NetworkFixture.plan(GroupCatalogStorage.get(level).catalog().legacyId(0));
                    if (!cabinet.plan().encode().equals(expected.encode()) || !cabinet.running() || !cabinet.yellowFlash())
                        throw new AssertionError("Uploaded plan or device flags differ");
                    System.out.println("PASS signal upload: 384 stages and flags");
                    ConfigNetworking.open(player, POS); phase = 3;
                } else if (++wait > 2400) throw new AssertionError("Client upload timed out");
            }
        } catch (Throwable error) { phase = 3; error.printStackTrace(); NetworkFixture.result("server", "FAIL network: " + error); }
    }
    /** 第二个独立服务器进程从磁盘加载原设备，比较方案、目录身份和持久化开关。 */
    private static void verifyReload(MinecraftServer server) {
        try {
            var level = server.overworld();
            if (Boolean.getBoolean("signalNetworkDamagedCatalog")) {
                try { GroupCatalogStorage.get(level); throw new AssertionError("Damaged catalog was silently recreated"); }
                catch (IllegalStateException expected) {
                    if (!expected.getMessage().contains("refusing to recreate")) throw expected;
                    NetworkFixture.result("server", "PASS network: damaged catalog rejected without recreating identities");
                    phase = 3; return;
                }
            }
            level.getChunkAt(POS);
            var cabinet = (ControllerEntity) level.getBlockEntity(POS);
            var expected = NetworkFixture.plan(GroupCatalogStorage.get(level).catalog().legacyId(0));
            if (cabinet == null) throw new AssertionError("Saved cabinet missing: " + level.getBlockState(POS));
            if (!cabinet.plan().encode().equals(expected.encode())) throw new AssertionError("Saved plan differs: revision="
                    + cabinet.configRevision() + " stages=" + cabinet.plan().stages().size() + " groups=" + cabinet.plan().groups()
                    + " expected=" + expected.groups());
            if (cabinet.configRevision() <= 0 || !cabinet.running() || !cabinet.yellowFlash())
                throw new AssertionError("Saved flags differ: revision=" + cabinet.configRevision() + " running=" + cabinet.running() + " flash=" + cabinet.yellowFlash());
            ParkingNetworkServer.verifyReload(server);
        } catch (Throwable error) { error.printStackTrace(); NetworkFixture.result("server", "FAIL reload: " + error); }
        phase = 3;
    }

}
