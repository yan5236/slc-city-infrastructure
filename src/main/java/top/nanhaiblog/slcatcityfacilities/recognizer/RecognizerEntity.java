package top.nanhaiblog.slcatcityfacilities.recognizer;

import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import top.nanhaiblog.slcatcityfacilities.parking.ParkingLot;
import top.nanhaiblog.slcatcityfacilities.registry.TrafficEntities;
//? if >=1.21.11 {
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jspecify.annotations.Nullable;
//?}

/** 两类停车读取设备共用外观、端点配置与同步；自动车牌及手动刷卡记账由停车模块分别负责。 */
//? if >=1.21.11 {
@org.jspecify.annotations.NullMarked
//?}
public final class RecognizerEntity extends BlockEntity implements top.nanhaiblog.slcatcityfacilities.model.ModelVariantTarget {
    public final RecognizerParking parking = new RecognizerParking();
    private String identity = UUID.randomUUID().toString();
    private int angle, model, status;
    private long revision;
    private static final java.util.List<String> MODELS = java.util.List.of(
            "model.slcatcityfacilities.recognizer.integrated", "model.slcatcityfacilities.recognizer.post", "model.slcatcityfacilities.recognizer.gold");
    /** 创建下半部实体；默认正放、第一款模型及待识别状态。 */
    public RecognizerEntity(BlockPos pos, BlockState state) { super(TrafficEntities.RECOGNIZER.get(), pos, state); }
    /** 返回持久身份，位置被新设备复用时旧面板失效。 */
    @Override public String identity() { return identity; }
    /** 从实际注册方块区分手动读卡器，客户端或存档不能任意切换业务类型。 */
    public boolean cardReader() { return getBlockState().getBlock() instanceof RecognizerBlock block && block.cardReader; }
    /** 返回各类设备稳定编号对应的型号翻译键，保持同一物品下切换外观。 */
    @Override public java.util.List<String> modelNames() {
        return cardReader() ? java.util.List.of("model.slcatcityfacilities.card.classic", "model.slcatcityfacilities.card.silver", "model.slcatcityfacilities.card.orange") : MODELS;
    }
    /** 返回三款制作源的预览图，通用页面不判断设备类型。 */
    @Override public java.util.List<String> modelPreviews() {
        if (cardReader()) return java.util.List.of("slcatcityfacilities:textures/gui/models/parking_card_reader.png",
                "slcatcityfacilities:textures/gui/models/parking_card_reader_silver.png", "slcatcityfacilities:textures/gui/models/parking_card_reader_orange.png");
        return java.util.List.of("slcatcityfacilities:textures/gui/models/license_plate_recognizer.png",
                "slcatcityfacilities:textures/gui/models/license_plate_recognizer_post.png",
                "slcatcityfacilities:textures/gui/models/license_plate_recognizer_gold.png");
    }
    /** 返回当前型号编号。 */
    @Override public int modelIndex() { return model; }
    /** 返回当前型号修订号。 */
    @Override public long modelRevision() { return revision; }
    /** 返回相对于放置朝向的顺时针角度，范围零至三百五十五度。 */
    public int angleDegrees() { return angle * 5; }
    /** 返回待机、通行、拒绝、等待四态之一。 */
    public int status() { return status; }
    /** 按五度步长旋转并正向取模，逆转零度得到三百五十五度；同步至观察者。 */
    public void rotate(int steps) { angle = Math.floorMod(angle + steps, 72); changed(); }
    /** 更新业务显示并仅在字段变化时同步；lot 为空表示离线快照，实体未附着世界时保留上一游戏时间。 */
    public void display(int state, String plate, String reason,
            //? if >=1.21.11 {
            @Nullable
            //?}
            ParkingLot lot) {
        String before = parking.encode().toString(); int previous=status;
        status=state; parking.time=System.currentTimeMillis()/1000; parking.plate=plate; parking.reason=reason;
        if(lot!=null) { parking.resident=lot.residentAtEntry(plate); parking.remaining=lot.remaining(); parking.capacity=lot.capacity; parking.zone=lot.zone; }
        parking.amount=cardReader() || lot==null || !parking.exit || state==1?"0":top.nanhaiblog.slcatcityfacilities.parking.ParkingCurrencies.format(lot.currency,lot.due(plate));
        if(lot!=null) {
            parking.currency=lot.currency; parking.gameDisplay=lot.gameDisplay;
            var money=top.nanhaiblog.slcatcityfacilities.parking.ParkingCurrencies.find(lot.currency);
            parking.currencyName=money==null?lot.currency:money.name();
            if(level!=null) {
                //? if >=26.1 {
                /*parking.dayTime=level.getDefaultClockTime();
                *///?} else {
                parking.dayTime=level.getDayTime();
                //?}
            }
        }
        if(previous!=status || !before.equals(parking.encode().toString())) changed();
    }
    /** 保存配置修订并同步当前识别器，外观修订保持独立。 */
    public void parkingChanged() { parking.revision++; changed(); }
    /** 只更新外观并增加修订号，保留设备角度和状态；越界选项不产生副作用。 */
    @Override public void selectModel(int index) {
        if (index < 0 || index >= MODELS.size()) throw new IllegalArgumentException("error.slcatcityfacilities.invalid_options");
        if (model != index) { model = index; revision++; changed(); }
    }
    /** 标记磁盘数据并向观察本区块的玩家发送原生实体更新。 */
    private void changed() {
        setChanged();
        if (level != null && !level.isClientSide()) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 2);
    }
    /** 读取并约束持久字段，缺失或损坏的编号恢复默认值。 */
    //? if >=1.21.11 {
    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
    //?} else if >=1.21.1 {
    /*@Override
    protected void loadAdditional(net.minecraft.nbt.CompoundTag tag, net.minecraft.core.HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        var input = new top.nanhaiblog.slcatcityfacilities.storage.TagValues(tag);
    *///?} else {
    /*@Override
    public void load(net.minecraft.nbt.CompoundTag tag) {
        super.load(tag);
        var input = new top.nanhaiblog.slcatcityfacilities.storage.TagValues(tag);
    *///?}
        identity = input.getStringOr("identity", identity);
        parking.load(input.getStringOr("parking", ""));
        angle = Math.floorMod(input.getIntOr("angle", 0), 72);
        model = Math.max(0, Math.min(MODELS.size() - 1, input.getIntOr("model", 0)));
        status = Math.max(0, Math.min(3, input.getIntOr("status", 0)));
        revision = Math.max(0, input.getLongOr("revision", 0));
    }
    /** 保存外观、角度、状态和身份，供磁盘重载与多人同步共用。 */
    //? if >=1.21.11 {
    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
    //?} else if >=1.21.1 {
    /*@Override
    protected void saveAdditional(net.minecraft.nbt.CompoundTag tag, net.minecraft.core.HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        var output = new top.nanhaiblog.slcatcityfacilities.storage.TagValues(tag);
    *///?} else {
    /*@Override
    protected void saveAdditional(net.minecraft.nbt.CompoundTag tag) {
        super.saveAdditional(tag);
        var output = new top.nanhaiblog.slcatcityfacilities.storage.TagValues(tag);
    *///?}
        output.putString("identity", identity);
        output.putString("parking", parking.encode().toString());
        output.putInt("angle", angle);
        output.putInt("model", model);
        output.putInt("status", status);
        output.putLong("revision", revision);
    }
    /** 初次加载区块时同步设备所需配置；长方案柜体另行覆盖为小快照。 */
    @Override
    //? if >=1.21.1 {
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) { return saveWithoutMetadata(registries); }
    //?} else {
    /*public CompoundTag getUpdateTag() { return saveWithoutMetadata(); }
    *///?}
    /** 运行时使用原生方块实体消息同步。 */
    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }
}
