package top.nanhaiblog.slcatcityfacilities;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import top.nanhaiblog.slcatcityfacilities.registry.TrafficItems;
import top.nanhaiblog.slcatcityfacilities.roadmarking.*;

/** 两个独立客户端都取得同一旧修订后再提交，测试信号通过真实原生方块同步，不修改生产协议。 */
public final class RoadRaceServer {
    public static final BlockPos FLAG=new BlockPos(0,82,30);
    private static boolean registered,ready,running,finished;
    private static final Set<UUID> first=new HashSet<>(),prepared=new HashSet<>(),completed=new HashSet<>();
    private static UUID a,b,segment;
    /** 本夹具仅存在于隔离联机测试进程。 */
    private RoadRaceServer() {}
    /** 仅启用真实第二客户端时登记屏障指令，每次指令以实际连接玩家身份记录。 */
    static void register(MinecraftServer server) {
        if(registered||!Boolean.getBoolean("parkingNetworkObserverRequired"))return;registered=true;
        server.getCommands().getDispatcher().register(net.minecraft.commands.Commands.literal("road_race_ready").executes(c->{ready=true;return 1;}));
        server.getCommands().getDispatcher().register(net.minecraft.commands.Commands.literal("road_race_first").executes(c->{first.add(c.getSource().getPlayerOrException().getUUID());return 1;}));
        server.getCommands().getDispatcher().register(net.minecraft.commands.Commands.literal("road_race_prepared").executes(c->{prepared.add(c.getSource().getPlayerOrException().getUUID());return 1;}));
        server.getCommands().getDispatcher().register(net.minecraft.commands.Commands.literal("road_race_completed").executes(c->{completed.add(c.getSource().getPlayerOrException().getUUID());return 1;}));
    }
    /** 两端点选、参数预览及确认保持生产会话流程；只有双方各自报告后推进下一阶段。 */
    static void tick(MinecraftServer server) {
        if(!registered||!ready||finished)return;var players=server.getPlayerList().getPlayers();if(players.size()!=2)return;
        var graph=RoadStorage.get(server.overworld()).graph();
        if(!running) {
            var pa=graph.addPoint(new RoadVector(-2.5,81,25.5),new BlockPos(-3,80,25).asLong());var pb=graph.addPoint(new RoadVector(2.5,81,25.5),new BlockPos(2,80,25).asLong());
            a=pa.id();b=pb.id();graph.connect(List.of(a,b),RoadStyles.ALL.get("white_solid"),graph.revisions(List.of(a,b)),p->true);segment=graph.between(a,b).id();
            for(var player:players){player.setGameMode(net.minecraft.world.level.GameType.CREATIVE);player.setNoGravity(true);player.getAbilities().flying=true;player.onUpdateAbilities();player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,new net.minecraft.world.item.ItemStack(TrafficItems.CONFIGURATION_WRENCH.get()));teleport(server,player,-2.5);}
            server.overworld().setBlock(FLAG,Blocks.EMERALD_BLOCK.defaultBlockState(),3);running=true;return;
        }
        if(first.size()==2&&server.overworld().getBlockState(FLAG).is(Blocks.EMERALD_BLOCK)) {
            for(var player:players)teleport(server,player,2.5);server.overworld().setBlock(FLAG,Blocks.REDSTONE_BLOCK.defaultBlockState(),3);return;
        }
        if(prepared.size()==2&&server.overworld().getBlockState(FLAG).is(Blocks.REDSTONE_BLOCK)) {
            if(graph.segment(segment).style().bands().get(0).width()!=150)throw new AssertionError("Concurrent previews modified the graph early");
            server.overworld().setBlock(FLAG,Blocks.DIAMOND_BLOCK.defaultBlockState(),3);return;
        }
        if(completed.size()==2) {
            if(graph.segment(segment).style().bands().get(0).width()!=200||graph.point(a).revision()!=2||graph.point(b).revision()!=2)throw new AssertionError("Only one actual concurrent commit must be accepted");
            graph.removePoint(a,graph.revisions(graph.neighbours(a)),p->true);graph.removePoint(b,graph.revisions(graph.neighbours(b)),p->true);
            server.overworld().setBlock(FLAG,Blocks.GOLD_BLOCK.defaultBlockState(),3);finished=true;
            System.out.println("PASS road race: two actual TCP clients previewed one revision; first commit accepted, stale commit rejected atomically");
        }
    }
    /** 原生传送只移动当前测试参与者，另一连接不因一方请求被重新定位。 */
    private static void teleport(MinecraftServer server,ServerPlayer player,double x){server.getCommands().performPrefixedCommand(server.createCommandSourceStack(),"tp "+player.getName().getString()+" "+x+" 83 25.5 0 90");}
}
