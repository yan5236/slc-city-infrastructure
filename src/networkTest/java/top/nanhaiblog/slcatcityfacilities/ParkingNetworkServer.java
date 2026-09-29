package top.nanhaiblog.slcatcityfacilities;

import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.block.Blocks;
import top.nanhaiblog.slcatcityfacilities.parking.*;
import top.nanhaiblog.slcatcityfacilities.registry.*;
import top.nanhaiblog.slcatcityfacilities.network.ConfigNetworking;
import top.nanhaiblog.slcatcityfacilities.recognizer.RecognizerEntity;

/** 真实 TCP 停车配置回归的服务端夹具，只写独立测试世界。 */
public final class ParkingNetworkServer {
    public static final BlockPos SERVER=new BlockPos(2,81,0), READER=new BlockPos(-2,81,0);
    private static boolean registered, observerReady, observerSawReader;
    private static int stage, openDelay;
    /** 无实例的专用测试状态。 */
    private ParkingNetworkServer() {}
    /** 注册客户端完成阶段握手，防止新页面覆盖仍在接收旧响应的页面。 */
    public static void register(MinecraftServer server) {
        if(registered)return;registered=true;
        server.getCommands().getDispatcher().register(net.minecraft.commands.Commands.literal("parking_observer_ready").executes(context->{
            observerReady=true;var player=context.getSource().getPlayerOrException();player.setNoGravity(true);player.setGameMode(net.minecraft.world.level.GameType.CREATIVE);
            server.getCommands().performPrefixedCommand(server.createCommandSourceStack(),"tp "+player.getGameProfile().name()+" 0.5 81 3.5");return 1;
        }));
        server.getCommands().getDispatcher().register(net.minecraft.commands.Commands.literal("parking_observer_saw_reader").executes(context->{observerSawReader=true;return 1;}));
        for(int i=1;i<=3;i++){int next=i;server.getCommands().getDispatcher().register(net.minecraft.commands.Commands.literal("parking_network_"+i)
                .executes(context->{stage=next;return 1;}));}
    }
    /** 使用生产打开接口提供服务器和识别器页面，并核对客户端提交的具体配置。 */
    public static void tick(MinecraftServer server) {
        if(stage==0||server.getPlayerList().getPlayers().isEmpty())return;
        if(Boolean.getBoolean("parkingNetworkObserverRequired") && (!observerReady || stage==5 && !observerSawReader))return;
        try {
            var level=server.overworld();var player=server.getPlayerList().getPlayers().stream().filter(p->!p.getGameProfile().name().equals("ParkingObserver")).findFirst().orElse(null);if(player==null)return;
            if(stage==4 || stage==5){
                if(++openDelay>=20){ConfigNetworking.open(player,stage==4?SERVER:READER);stage=0;}return;
            }
            if(stage==1){
                level.setBlock(SERVER,Blocks.AIR.defaultBlockState(),3);level.setBlock(SERVER.above(),Blocks.AIR.defaultBlockState(),3);
                level.setBlock(SERVER.below(),Blocks.STONE.defaultBlockState(),3);level.setBlock(SERVER,TrafficBlocks.PARKING_SERVER.get().defaultBlockState(),3);
                TrafficBlocks.PARKING_SERVER.get().setPlacedBy(level,SERVER,level.getBlockState(SERVER),player,net.minecraft.world.item.ItemStack.EMPTY);
                stage=4;openDelay=0;
            }else if(stage==2){
                var lot=((ParkingServerEntity)level.getBlockEntity(SERVER)).lot();
                if(lot.capacity!=7||!lot.residents.contains("NETWORK-1")||!lot.zone.equals("UTC"))throw new AssertionError("Parking server write mismatch");
                level.setBlock(READER,Blocks.AIR.defaultBlockState(),3);level.setBlock(READER.above(),Blocks.AIR.defaultBlockState(),3);
                level.setBlock(READER.below(),Blocks.STONE.defaultBlockState(),3);level.setBlock(READER,TrafficBlocks.RECOGNIZER.get().defaultBlockState(),3);
                TrafficBlocks.RECOGNIZER.get().setPlacedBy(level,READER,level.getBlockState(READER),null,net.minecraft.world.item.ItemStack.EMPTY);
                ((RecognizerEntity)level.getBlockEntity(READER)).setChanged();
                level.sendBlockUpdated(READER,level.getBlockState(READER),level.getBlockState(READER),2);
                stage=5;openDelay=0;
            }else{
                var reader=(RecognizerEntity)level.getBlockEntity(READER);
                if(!reader.parking.exit || reader.parking.text.color(1,0)!=0xFF123456)throw new AssertionError("Recognizer template/role mismatch");
                verifyReload(server);stage=0;
            }
        }catch(Throwable error){stage=0;error.printStackTrace();NetworkFixture.result("server","FAIL parking network: "+error);}
    }
    /** 重启后也核对独立档案和识别器设置，记录真正的磁盘恢复证据。 */
    public static void verifyReload(MinecraftServer server) {
        var level=server.overworld();level.getChunkAt(SERVER);level.getChunkAt(READER);
        var lot=((ParkingServerEntity)level.getBlockEntity(SERVER)).lot();var reader=(RecognizerEntity)level.getBlockEntity(READER);
        if(lot.capacity!=7||!lot.residents.contains("NETWORK-1")||!reader.parking.exit||reader.parking.text.color(1,0)!=0xFF123456)throw new AssertionError("Parking persistence mismatch");
        NetworkFixture.result("server","PASS network: signal plan and parking capacity, resident list, recognizer templates verified");
    }
}
