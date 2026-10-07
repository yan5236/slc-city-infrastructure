package top.nanhaiblog.slcatcityfacilities;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.block.Blocks;
import top.nanhaiblog.slcatcityfacilities.roadmarking.*;

/** 道路真实双进程夹具；仅专用联机测试构建包含本类，测试场景不使用用户存档。 */
public final class RoadNetworkServer {
    private static boolean registered, ready, built, done;
    private static java.util.UUID inputA, inputB;
    private static RoadGraph.Segment inputSegment;
    /** 静态夹具只在本次专服进程使用。 */
    private RoadNetworkServer() {}
    /** 建立四档箭头、全部独立图形、平地与半砖长线及两种字体，重启时从磁盘验证实际定义。 */
    public static void tick(MinecraftServer server) {
        if(done)return;
        try {
            RoadRaceServer.register(server);if(built)RoadRaceServer.tick(server);
            if(Boolean.getBoolean("roadArchiveDamagedTest")) {
                boolean rejected=false;try{RoadStorage.get(server.overworld());}catch(IllegalStateException damaged){rejected=damaged.getMessage().equals("Road marking archive is damaged");}
                if(!rejected)throw new AssertionError("Damaged road archive must be rejected instead of becoming empty");
                NetworkFixture.result("server","PASS damaged road archive rejected without creating empty data");done=true;return;
            }
            if(Boolean.getBoolean("signalNetworkReload")) {
                var snapshot=RoadStorage.get(server.overworld()).graph().snapshot();
                if(snapshot.symbols().size()!=RoadArrows.Kind.values().length*RoadArrows.Size.values().length+RoadGraphics.Kind.values().length||snapshot.segments().size()!=2||snapshot.texts().size()!=3)throw new AssertionError("Road disk reload lost objects");
                var nether=RoadStorage.get(server.getLevel(net.minecraft.world.level.Level.NETHER)).graph();
                if(!nether.snapshot().points().isEmpty())throw new AssertionError("Road archives must be independent by dimension");
                nether.addPoint(new RoadVector(0,80,0),new BlockPos(0,79,0).asLong());
                if(!RoadStorage.get(server.overworld()).graph().snapshot().equals(snapshot))throw new AssertionError("Nether mutation changed overworld roads");
                NetworkFixture.result("server","PASS road network: disk reload preserves four arrow sizes, full independent graphics, paths and fonts");done=true;return;
            }
            if(!registered){
                RoadPressureServer.register(server);
                RoadTerrainServer.register(server);
                server.getCommands().getDispatcher().register(net.minecraft.commands.Commands.literal("road_network_ready")
                        .executes(c->{ready=true;return 1;}));
                server.getCommands().getDispatcher().register(net.minecraft.commands.Commands.literal("road_network_seen")
                        .executes(c->{NetworkFixture.result("server","PASS road network: client received and rendered world subscription");done=true;return 1;}));
                for(int stage=0;stage<7;stage++) {
                    final int step=stage;
                    server.getCommands().getDispatcher().register(net.minecraft.commands.Commands.literal("road_input_"+stage)
                            .executes(c->{input(server,step);return 1;}));
                }
                registered=true;
            }
            if(!ready||built||server.getPlayerList().getPlayers().isEmpty())return;
            var level=server.overworld();
            for(int x=-110;x<=110;x++)for(int z=-2;z<=122;z++) {
                var pos=new BlockPos(x,80,z);level.getChunkAt(pos);
                level.setBlock(pos,(z<2?Blocks.SMOOTH_STONE_SLAB:Blocks.GRAY_CONCRETE).defaultBlockState(),3);
                for(int y=81;y<=95;y++)level.setBlock(new BlockPos(x,y,z),Blocks.AIR.defaultBlockState(),3);
            }
            var graph=RoadStorage.get(level).graph();
            if(!graph.snapshot().points().isEmpty())throw new AssertionError("Road fixture requires its own empty test world");
            var a=graph.addPoint(new RoadVector(-100,80.5,0),new BlockPos(-100,80,0).asLong());
            var b=graph.addPoint(new RoadVector(100,80.5,0),new BlockPos(100,80,0).asLong());
            var ids=List.of(a.id(),b.id());graph.connect(ids,RoadStyles.ALL.get("double_yellow"),graph.revisions(ids),p->true);
            a=graph.addPoint(new RoadVector(-12,81,3),new BlockPos(-12,80,3).asLong());
            b=graph.addPoint(new RoadVector(12,81,3),new BlockPos(12,80,3).asLong());
            ids=List.of(a.id(),b.id());graph.connect(ids,RoadStyles.ALL.get("white_dashed"),graph.revisions(ids),p->true);
            int row=0;
            for(var size:RoadArrows.Size.values()) {
                int x=-40,z=7+19*row++;
                for(var kind:RoadArrows.Kind.values()) {
                    a=graph.addPoint(new RoadVector(x,81,z),new BlockPos(x,80,z).asLong());b=graph.addPoint(new RoadVector(x,81,z-1),new BlockPos(x,80,z-1).asLong());
                    ids=List.of(a.id(),b.id());graph.addSymbol(a.id(),b.id(),kind,size,graph.revisions(ids),p->true);x+=8;
                }
            }
            int graphicIndex=0;
            for(var kind:RoadGraphics.Kind.values()) {
                int x=-40+8*(graphicIndex%10),z=75+20*(graphicIndex++/10);
                a=graph.addPoint(new RoadVector(x,81,z),new BlockPos(x,80,z).asLong());b=graph.addPoint(new RoadVector(x,81,z-1),new BlockPos(x,80,z-1).asLong());ids=List.of(a.id(),b.id());
                graph.addSymbol(new RoadSymbol(java.util.UUID.randomUUID(),a.id(),b.id(),null,RoadArrows.Size.THREE,kind,RoadGraphics.Settings.defaults(kind),0),graph.revisions(ids),p->true);
            }
            for(var font:RoadText.Font.values()) {
                int textX=font==RoadText.Font.MINECRAFT?-4:4;
                a=graph.addPoint(new RoadVector(textX,81,16),new BlockPos(textX,80,16).asLong());
                b=graph.addPoint(new RoadVector(textX,81,15),new BlockPos(textX,80,15).asLong());ids=List.of(a.id(),b.id());
                graph.addText(a.id(),b.id(),"停",new RoadText.Settings(font,2500,1000,0,true,0xffffff,false),graph.revisions(ids),p->true);
            }
            a=graph.addPoint(new RoadVector(12,81,16),new BlockPos(12,80,16).asLong());b=graph.addPoint(new RoadVector(12,81,15),new BlockPos(12,80,15).asLong());ids=List.of(a.id(),b.id());
            graph.addText(a.id(),b.id(),"60",new RoadText.Settings(RoadText.Font.MINECRAFT,5000,2000,0,false,0,false),RoadText.Kind.SPEED_SIGN,graph.revisions(ids),p->true);
            var player=server.getPlayerList().getPlayers().get(0);player.setGameMode(net.minecraft.world.level.GameType.CREATIVE);
            player.setNoGravity(true);
            player.getAbilities().flying=true;player.onUpdateAbilities();
            server.getCommands().performPrefixedCommand(server.createCommandSourceStack(),"tp @a 0 170 48 180 90");
            server.getCommands().performPrefixedCommand(server.createCommandSourceStack(),"time set noon");
            built=true;
        }catch(Throwable error){done=true;error.printStackTrace();NetworkFixture.result("server","FAIL road network: "+error);}
    }
    /** 为原生输入安排连接、强拆和标记推拉；各阶段由专服断言结果，最后清理测试点再截图。 */
    private static void input(MinecraftServer server,int stage) {
        try {
            var player=server.getPlayerList().getPlayers().get(0);var graph=RoadStorage.get(server.overworld()).graph();
            if(stage==0) {
                inputA=graph.addPoint(new RoadVector(40.5,81,5.5),new BlockPos(40,80,5).asLong()).id();
                inputB=graph.addPoint(new RoadVector(44.5,81,5.5),new BlockPos(44,80,5).asLong()).id();
            }
            if(stage==1) {
                var session=top.nanhaiblog.slcatcityfacilities.network.ConfigSessions.get(player).road(player);
                if(session==null||!session.road.path.equals(List.of(inputA))||graph.between(inputA,inputB)!=null)throw new AssertionError("First native click must only select A");
            }
            if(stage==2) {
                inputSegment=graph.between(inputA,inputB);
                if(inputSegment==null)throw new AssertionError("Second native click must immediately connect");
                var selection=top.nanhaiblog.slcatcityfacilities.network.ConfigSessions.get(player).road(player);
                if(selection==null||!selection.road.path.isEmpty())throw new AssertionError("Native Escape must clear selection without removing the segment: "+(selection==null?"missing session":selection.road.path.size()+" selected points"));
            }
            if(stage==3) {
                if(graph.point(inputB)!=null||graph.point(inputA)==null||graph.segment(inputSegment.id())!=null
                        ||!server.overworld().getBlockState(new BlockPos(44,80,5)).is(Blocks.GRAY_CONCRETE))throw new AssertionError("Native attack must remove only B and connection, preserving road");
                player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,new net.minecraft.world.item.ItemStack(top.nanhaiblog.slcatcityfacilities.registry.RoadItems.ALL.get("marker").get()));
                server.getCommands().performPrefixedCommand(server.createCommandSourceStack(),"tp @a 40.95 83 5.95 0 90");return;
            }
            if(stage==4) {
                if(!graph.point(inputA).position().equals(new RoadVector(40.5,81-1.0/16,5.5)))
                    throw new AssertionError("Native marker right click must push 1/16 block");
                return;
            }
            if(stage==5) {
                if(!graph.point(inputA).position().equals(new RoadVector(40.5,81,5.5)))
                    throw new AssertionError("Native Shift right click must pull back 1/16 block");
                graph.removePoint(inputA,graph.revisions(graph.neighbours(inputA)),p->true);
                server.getCommands().performPrefixedCommand(server.createCommandSourceStack(),"tp @a 0 86 12 180 45");return;
            }
            if(stage==6){player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,net.minecraft.world.item.ItemStack.EMPTY);server.getCommands().performPrefixedCommand(server.createCommandSourceStack(),"tp @a 0 85 22 180 39");return;}
            String tool=stage==2?"remover":"white_solid";
            player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,new net.minecraft.world.item.ItemStack(top.nanhaiblog.slcatcityfacilities.registry.RoadItems.ALL.get(tool).get()));
            server.getCommands().performPrefixedCommand(server.createCommandSourceStack(),"tp @a "+(stage==0?40.95:44.95)+" 83 5.95 0 90");
        }catch(Throwable failure){failure.printStackTrace();NetworkFixture.result("server","FAIL road input: "+failure);done=true;}
    }
}
