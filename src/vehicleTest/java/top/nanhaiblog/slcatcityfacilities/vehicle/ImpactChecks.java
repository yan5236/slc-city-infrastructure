package top.nanhaiblog.slcatcityfacilities.vehicle;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.animal.cow.Cow;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.phys.*;

/** 专用世界里的碰撞回归，使用真实方块、牛和服务端玩家，失败时停止录制。 */
final class ImpactChecks {
    private static Car car;
    private static Cow cow;
    private static volatile boolean verified;
    /** 依次关闭 PvP、关闭队伍友伤、允许伤害，验证保护同时覆盖生命和速度。 */
    static void permissions(ServerPlayer driver,ServerPlayer other,Car vehicle){
        var level=driver.level();
        var server=level.getServer();
        var rules=level.getGameRules();
        var board=level.getScoreboard();
        var team=board.addPlayerTeam("S7-test");
        var solver=new CarMotion();
        other.setGameMode(GameType.SURVIVAL);
        boolean initial=rules.get(GameRules.PVP);
        try{
            float hp=other.getHealth();
            Vec3 v=other.getDeltaMovement();
            rules.set(GameRules.PVP,false,server);
            solver.impact(vehicle,driver,other,1,new Vec3(0,0,1));
            if(other.getHealth()!=hp||!v.equals(other.getDeltaMovement()))throw new AssertionError("PvP disabled");
            rules.set(GameRules.PVP,true,server);
            board.addPlayerToTeam(driver.getScoreboardName(),team);
            board.addPlayerToTeam(other.getScoreboardName(),team);
            team.setAllowFriendlyFire(false);
            solver.impact(vehicle,driver,other,1,new Vec3(0,0,1));
            if(other.getHealth()!=hp||!v.equals(other.getDeltaMovement()))throw new AssertionError("friendly fire disabled");
            team.setAllowFriendlyFire(true);
            solver.impact(vehicle,driver,other,1,new Vec3(0,0,1));
            if(other.getHealth()>=hp||other.getDeltaMovement().y<=0)throw new AssertionError("PvP enabled");
            System.out.println("S7 PASS PvP off, team protection, PvP on hp="+other.getHealth()+" velocity="+other.getDeltaMovement());
            other.setHealth(hp);other.setDeltaMovement(v);
        }finally{
            board.removePlayerTeam(team);
            rules.set(GameRules.PVP,initial,server);
        }
    }
    /** 先确认碰撞场的实体已加入世界，再检查斜停空角可站立且可移动，随后建造直道终点墙并放置静止测试牛。 */
    static void setup(Minecraft mc){
        var server=mc.getSingleplayerServer();
        server.execute(()->{
            var level=server.overworld();
            var driver=server.getPlayerList().getPlayers().getFirst();
            car=new Car(Vehicles.CAR.get(),level);
            car.snapTo(24,-60,15,45,0);
            if(!level.addFreshEntity(car)||level.getEntity(car.getId())!=car)throw new AssertionError("impact course not loaded");
            var gap=new AABB(26.3,-60,17.3,26.9,-58.2,17.9);
            if(!car.getBoundingBox().intersects(gap)||!level.noCollision(null,gap)||level.noCollision(null,gap.move(-2.6,0,-2.6)))
                throw new AssertionError("rotated body / air corner");
            var side=new BlockPos(26,-60,17);
            level.setBlockAndUpdate(side,Blocks.STONE.defaultBlockState());
            level.setBlockAndUpdate(side.above(),Blocks.STONE.defaultBlockState());
            if(new CarMotion().advance(car,.45f,0,0,driver)<.44||car.getY()>-59.99)throw new AssertionError("air wall");
            System.out.println("S7 PASS diagonal clearance with wall "+car.position());
            level.removeBlock(side,false);level.removeBlock(side.above(),false);
            car.snapTo(24,-60,15,0,0);car.setDeltaMovement(Vec3.ZERO);
            car.toggle(0);
            driver.connection.teleport(26.5,-60,15,90,10);
            for(int x=17;x<32;x++)for(int y=-60;y<-56;y++)
                level.setBlockAndUpdate(new BlockPos(x,y,46),Blocks.STONE_BRICKS.defaultBlockState());
            cow=new Cow(EntityType.COW,level);
            cow.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED).setBaseValue(0);
            cow.snapTo(24.8,-60,30,180,0);
            level.addFreshEntity(cow);
        });
    }
    /** 将测试驾驶员安排到驾驶位，运动仍由原版按键和服务端逻辑触发。 */
    static void board(Minecraft mc){
        var server=mc.getSingleplayerServer();
        server.execute(()->car.board(server.getPlayerList().getPlayers().getFirst(),0));
    }
    /** 检查被撞生物的剩余生命、位移与车头停靠位置，确认不会穿透四格墙。 */
    static void verify(Minecraft mc){
        mc.getSingleplayerServer().execute(()->{
            System.out.println("S7 IMPACT cow hp="+cow.getHealth()+" location="+cow.position()+" car="+car.position()+" speed="+car.speed());
            verified=cow.getHealth()<cow.getMaxHealth()&&cow.getZ()>31&&car.getZ()>42.1&&car.getZ()<42.36&&!car.moving();
        });
    }
    /** 向录制线程报告碰撞结果，防止异常被服务端调度队列吞掉。 */
    static void finish(){
        if(!verified)throw new AssertionError("wall or impact");
        System.out.println("S7 PASS impacts and wall");
    }
}
