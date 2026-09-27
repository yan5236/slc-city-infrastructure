package top.nanhaiblog.slcatcityfacilities.item;

import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraft.server.level.ServerPlayer;
import top.nanhaiblog.slcatcityfacilities.network.ParkingNetworking;
import top.nanhaiblog.slcatcityfacilities.parking.VehiclePlates;

/** 非堆叠车牌配置器保存待绑定文字，空气右键编辑，实体右键确认绑定或清除。 */
public final class PlateConfiguratorItem extends Item {
    /** 每件工具独立保存车牌与会话身份，不消耗耐久。 */
    public PlateConfiguratorItem(Properties properties) {super(properties.stacksTo(1));}
    /** 从版本适配后的物品标签读取指定字段，不改变其他自定义数据。 */
    public static String value(ItemStack stack,String key) {
        var tag=LinkerSelection.read(stack);
        //? if >=1.21.11 {
        return tag.getStringOr(key,"");
        //?} else {
        /*return tag.getString(key);
        *///?}
    }
    /** 更新单字段并保留原物品元数据，供服务端会话保存使用。 */
    public static void value(ItemStack stack,String key,String value) {
        var tag=LinkerSelection.read(stack);tag.putString(key,value);LinkerSelection.write(stack,tag);
    }
    /** 空气右键只打开服务端校验过的编辑会话。 */
    @Override
    //? if >=1.21.11 {
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if(player instanceof ServerPlayer server)ParkingNetworking.openPlate(server,hand,null);
        return InteractionResult.SUCCESS;
    }
    //?} else {
    /*public net.minecraft.world.InteractionResultHolder<ItemStack> use(Level level,Player player,InteractionHand hand) {
        if(player instanceof ServerPlayer server)ParkingNetworking.openPlate(server,hand,null);
        return net.minecraft.world.InteractionResultHolder.success(player.getItemInHand(hand));
    }
    *///?}
    /** 两加载器的实体交互前置事件共用此入口，船和矿车也不会先载入玩家。 */
    public static boolean interact(Player player,InteractionHand hand,Entity target) {
        if(!(player.getItemInHand(hand).getItem() instanceof PlateConfiguratorItem) || !VehiclePlates.supported(target))return false;
        if(player instanceof ServerPlayer server)ParkingNetworking.openPlate(server,hand,target);
        return true;
    }
}
