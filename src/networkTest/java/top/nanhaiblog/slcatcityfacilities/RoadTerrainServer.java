package top.nanhaiblog.slcatcityfacilities;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StairBlock;
import top.nanhaiblog.slcatcityfacilities.roadmarking.*;

/** 原生客户端楼梯近景夹具；结束删除临时道路并复原隔离场景，正式存档不参与。 */
public final class RoadTerrainServer {
    private static UUID start,end;
    /** 单次专服只有一段临时楼梯道路。 */
    private RoadTerrainServer() {}
    /** 客户端经实际 TCP 请求布景与清理，保存后的对象数必须恢复原值。 */
    public static void register(MinecraftServer server) {
        for(boolean cleanup:new boolean[]{false,true})server.getCommands().getDispatcher().register(net.minecraft.commands.Commands.literal(cleanup?"road_stairs_done":"road_stairs_ready").executes(c->{
            try {change(server,cleanup);return 1;}catch(Exception error){error.printStackTrace();NetworkFixture.result("server","FAIL native stair scene: "+error);return 0;}
        }));
    }
    /** 连续八个原生楼梯两端总高差 7.5 m，真实定义点与保存曲线仅决定层，不把台阶线性抹平。 */
    private static void change(MinecraftServer server,boolean cleanup) throws Exception {
        var level=server.overworld();var graph=RoadStorage.get(level).graph();
        if(!cleanup)permissions(server);
        if(cleanup){graph.removePoint(start,graph.revisions(graph.neighbours(start)),p->true);graph.removePoint(end,graph.revisions(graph.neighbours(end)),p->true);}
        for(int i=0;i<8;i++)level.setBlock(new BlockPos(-20+i,80+i,110),cleanup?(i==0?Blocks.GRAY_CONCRETE:Blocks.AIR).defaultBlockState():Blocks.STONE_STAIRS.defaultBlockState().setValue(StairBlock.FACING,Direction.EAST),3);
        if(!cleanup){
            start=graph.addPoint(new RoadVector(-19.75,80.5,110.25),new BlockPos(-20,80,110).asLong()).id();end=graph.addPoint(new RoadVector(-12.25,88,110.25),new BlockPos(-13,87,110).asLong()).id();
            var refs=List.of(start,end);graph.connect(refs,RoadStyles.ALL.get("white_thick_solid"),graph.revisions(refs),p->true);
        }
        server.getCommands().performPrefixedCommand(server.createCommandSourceStack(),cleanup?"tp @a 0 170 64 180 90":"tp @a -23 88 113 250 30");
    }
    /** 在真实专服启用原生出生点保护，端点均在外而五米宽涂料触及保护区时须整次拒绝；最后恢复权限、物品和临时点。 */
    private static void permissions(MinecraftServer server) throws Exception {
        var level=server.overworld();var graph=RoadStorage.get(level).graph();var player=server.getPlayerList().getPlayers().get(0);
        var hand=net.minecraft.world.InteractionHand.MAIN_HAND;var held=player.getItemInHand(hand).copy();
        int previous=protection(server,null);
        var value=new com.google.gson.JsonObject();value.addProperty("uuid",UUID.randomUUID().toString());value.addProperty("name","road-op-sentinel");value.addProperty("level",4);value.addProperty("bypassesPlayerLimit",false);
        var entry=new net.minecraft.server.players.ServerOpListEntry(value);var ops=server.getPlayerList().getOps();
        var a=graph.addPoint(new RoadVector(-6.5,81,7.5),new BlockPos(-7,80,7).asLong());var b=graph.addPoint(new RoadVector(6.5,81,7.5),new BlockPos(6,80,7).asLong());
        try {
            ops.add(entry);protection(server,5);server.getCommands().performPrefixedCommand(server.createCommandSourceStack(),"setworldspawn 0 81 0");
            if(!server.isUnderSpawnProtection(level,new BlockPos(0,80,5),player)||server.isUnderSpawnProtection(level,new BlockPos(-7,80,7),player))throw new AssertionError("Actual native protection was not established");
            player.setItemInHand(hand,new net.minecraft.world.item.ItemStack(top.nanhaiblog.slcatcityfacilities.registry.RoadItems.ALL.get("white_solid").get()));
            player.setPos(a.position().x(),83,a.position().z());player.setXRot(90);player.setYRot(0);player.setYHeadRot(0);
            var zero=new UUID(0,0);var first=top.nanhaiblog.slcatcityfacilities.network.ConfigNetworking.apply(player,new top.nanhaiblog.slcatcityfacilities.network.ConfigRequest(zero,UUID.randomUUID(),"roadPick","{\"attack\":false}"));
            if(!first.action().equals("roadDraft"))throw new AssertionError("Unprotected first point must be selected: "+first.data());
            var session=top.nanhaiblog.slcatcityfacilities.network.ConfigSessions.get(player).road(player);
            var preview=top.nanhaiblog.slcatcityfacilities.network.ConfigNetworking.apply(player,new top.nanhaiblog.slcatcityfacilities.network.ConfigRequest(session.token,UUID.randomUUID(),"road","{\"op\":\"style\",\"width\":5000,\"dash\":0,\"gap\":0}"));
            if(!preview.action().equals("ok"))throw new AssertionError("Wide-line preview failed: "+preview.data());var before=graph.snapshot();
            player.setPos(b.position().x(),83,b.position().z());
            var denied=top.nanhaiblog.slcatcityfacilities.network.ConfigNetworking.apply(player,new top.nanhaiblog.slcatcityfacilities.network.ConfigRequest(zero,UUID.randomUUID(),"roadPick","{\"attack\":false}"));
            if(!denied.data().contains("road_denied")||!before.equals(graph.snapshot()))throw new AssertionError("Protected paint width must reject the complete transaction: "+denied.data());
            top.nanhaiblog.slcatcityfacilities.network.ConfigNetworking.apply(player,new top.nanhaiblog.slcatcityfacilities.network.ConfigRequest(session.token,UUID.randomUUID(),"road","{\"op\":\"cancel\"}"));
            System.out.println("PASS native spawn protection: endpoints outside, paint inside, complete atomic rejection");
        }finally {
            protection(server,previous);ops.remove(entry);player.setItemInHand(hand,held);
            graph.removePoint(a.id(),graph.revisions(graph.neighbours(a.id())),p->true);graph.removePoint(b.id(),graph.revisions(graph.neighbours(b.id())),p->true);
        }
    }
    /** 新版复用原生可变配置 setter；旧版隔离夹具仅临时改实例字段，null 表示只读取当前保护半径。 */
    private static int protection(MinecraftServer server,Integer radius) throws Exception {
        var dedicated=(net.minecraft.server.dedicated.DedicatedServer)server;var properties=dedicated.getProperties();var field=properties.getClass().getField("spawnProtection");Object value=field.get(properties);
        int current=value instanceof Number number?number.intValue():((Number)((java.util.function.Supplier<?>)value).get()).intValue();
        if(radius!=null){if(value instanceof Number){field.setAccessible(true);field.setInt(properties,radius);}else dedicated.getClass().getMethod("setSpawnProtectionRadius",int.class).invoke(dedicated,radius);}
        return current;
    }
}
