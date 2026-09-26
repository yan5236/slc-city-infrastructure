package top.nanhaiblog.slcatcityfacilities.control;

import top.nanhaiblog.slcatcityfacilities.compat.LoadedChunks;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
//? if >=1.21.11 {
import net.minecraft.world.level.storage.ValueInput;
//?}
//? if >=1.21.11 {
import net.minecraft.world.level.storage.ValueOutput;
//?}
import top.nanhaiblog.slcatcityfacilities.block.CountdownBlock;
import top.nanhaiblog.slcatcityfacilities.block.PedestrianBlock;
import top.nanhaiblog.slcatcityfacilities.block.SignalBlock;
import top.nanhaiblog.slcatcityfacilities.block.SignalPhase;
import top.nanhaiblog.slcatcityfacilities.registry.TrafficEntities;

/** 单灯保存唯一控制柜引用、组号和显示选项；不扫描世界或强制加载区块。 */
public final class SignalEntity extends ControlEntity {
    private String identity = UUID.randomUUID().toString();
    private BlockPos controller;
    private String controllerId = "";
    private int group;
    private UUID groupId;
    private boolean migrated;
    private long configRevision;
    private int flags;
    private int seconds;
    private boolean yellowFlash;
    private SignalPhase manualPhase = SignalPhase.OFF;
    private SignalPhase active = SignalPhase.OFF;

    /** 所有已注册灯型共用此实体，现有朝向与图案仍由方块状态保存。 */
    public SignalEntity(BlockPos pos, BlockState state) { super(TrafficEntities.SIGNAL.get(), pos, state); }
    /** 返回实体身份，防止连接仪选中后方块被替换。 */
    public String identity() { return identity; }
    /** 返回控制柜下半坐标，未连接时为空。 */
    public BlockPos controller() { return controller; }
    /** 返回零起始组号 A 至 H。 */
    public int group() { return group; }
    /** 延迟映射旧编号，目录损坏时保持未分配且不重建身份。 */
    public UUID groupId() {
        if (!migrated && level instanceof net.minecraft.server.level.ServerLevel server) {
            groupId = top.nanhaiblog.slcatcityfacilities.group.GroupCatalogStorage.get(server).catalog().legacyId(group);
            migrated = true; setChanged();
        }
        return groupId;
    }
    /** 返回单灯配置修订，不随每刻输出变化。 */
    public long configRevision() { return configRevision; }
    /** 显示位分别表示内嵌数字、九秒提示与三秒闪烁。 */
    public int flags() { return flags; }
    /** 返回仅作用于本机动车灯的黄闪设置。 */
    public boolean yellowFlash() { return yellowFlash; }
    /** 黄闪中返回保存的手动灯色，避免面板读到瞬时熄灭状态。 */
    public SignalPhase configuredPhase() {
        return yellowFlash ? manualPhase : getBlockState().getValue(
                getBlockState().getBlock() instanceof PedestrianBlock ? PedestrianBlock.PHASE : SignalBlock.PHASE);
    }
    /** 返回服务端同步的剩余秒数，零表示不倒计时。 */
    public int seconds() { return seconds; }
    /** 返回逻辑灯色，闪烁熄灭时仍保留原色用于显示判断。 */
    public SignalPhase active() { return active; }
    /** 修改已验证的显示配置，下个游戏刻重新计算灯态。 */
    public void configure(int group, int flags, boolean flash, SignalPhase phase) {
        var catalog = top.nanhaiblog.slcatcityfacilities.group.GroupCatalogStorage.get((net.minecraft.server.level.ServerLevel) level).catalog();
        configure(catalog.legacyId(group), flags, flash, phase);
        this.group = group;
    }
    /** 稳定身份保存先验证全部输入，再一次提交显示设置和组引用。 */
    public void configure(UUID id, int flags, boolean flash, SignalPhase phase) {
        var catalog = top.nanhaiblog.slcatcityfacilities.group.GroupCatalogStorage.get((net.minecraft.server.level.ServerLevel) level).catalog();
        if (id != null && catalog.group(id) == null) throw new IllegalArgumentException("error.slcatcityfacilities.group_deleted");
        if (controller == null && (!yellowFlash || !flash)) manualPhase = flash ? configuredPhase() : phase;
        boolean restore = yellowFlash && !flash && controller == null;
        groupId = id; migrated = true; this.flags = flags; yellowFlash = flash; configRevision++;
        catalog.markReferenced(id);
        if (restore) apply(new TimingPlan.Sample(manualPhase, 0));
        changed();
    }
    /** 仅在当前柜体身份匹配时认为存在连接。 */
    public boolean linkedTo(ControllerEntity cabinet) {
        return cabinet.getBlockPos().equals(controller) && cabinet.identity().equals(controllerId);
    }
    /** 建立或切换唯一连接，灯色先置红避免沿用手动绿灯。 */
    public void link(ControllerEntity cabinet) {
        controller = cabinet.getBlockPos().immutable();
        controllerId = cabinet.identity();
        configRevision++;
        manualPhase = SignalPhase.RED;
        applyOutput(new TimingPlan.Sample(SignalPhase.RED, 0), cabinet.yellowFlash());
        changed();
    }
    /** 解除连接后保持红灯，玩家可再次打开面板手动设置。 */
    public void unlink() {
        controller = null;
        controllerId = "";
        configRevision++;
        manualPhase = SignalPhase.RED;
        applyOutput(new TimingPlan.Sample(SignalPhase.RED, 0), false);
        changed();
    }
    /** 服务端每刻按控制柜时钟更新；柜体未加载时保留连接但暂时显示红灯。 */
    public void tickSignal() {
        if (controller == null) {
            if (yellowFlash) applyOutput(new TimingPlan.Sample(manualPhase, 0), false);
            return;
        }
        if (!LoadedChunks.contains(level, controller)) { applyOutput(new TimingPlan.Sample(SignalPhase.RED, 0), false); return; }
        if (!(level.getBlockEntity(controller) instanceof ControllerEntity cabinet) || !linkedTo(cabinet)) { unlink(); return; }
        TimingPlan.Sample sample;
        try { sample = cabinet.sample(groupId(), getBlockState().getBlock() instanceof PedestrianBlock); }
        catch (IllegalStateException damaged) { sample = new TimingPlan.Sample(SignalPhase.RED, 0); }
        applyOutput(sample, cabinet.yellowFlash());
    }
    /** 在连接校验后统一覆盖灯态，清零数字并阻止普通提示闪烁干扰黄闪。 */
    private void applyOutput(TimingPlan.Sample normal, boolean cabinetFlash) {
        SignalPhase override = YellowFlashPolicy.resolve(getBlockState().getBlock() instanceof SignalBlock,
                yellowFlash, cabinetFlash, level.getGameTime());
        apply(override == null ? normal : new TimingPlan.Sample(override, 0));
    }
    /** 应用颜色与显示值，仅在可见结果变化时同步，数显不增加方块状态组合。 */
    private void apply(TimingPlan.Sample sample) {
        int nextSeconds = sample.seconds();
        boolean blink = (sample.phase() == SignalPhase.RED || sample.phase() == SignalPhase.GREEN)
                && (((flags & 2) != 0 && nextSeconds == 9) || ((flags & 4) != 0 && nextSeconds >= 1 && nextSeconds <= 3))
                && (sample.remainingTicks() - 1) % 20 >= 10;
        SignalPhase visible = blink ? SignalPhase.OFF : sample.phase();
        BlockState state = getBlockState();
        BlockState updated = state.setValue(state.getBlock() instanceof PedestrianBlock ? PedestrianBlock.PHASE : SignalBlock.PHASE, visible);
        if (state.getBlock() instanceof CountdownBlock) updated = updated.setValue(CountdownBlock.NUMBER, Math.min(99, nextSeconds));
        if (state.getBlock() instanceof CountdownBlock && nextSeconds == 0) updated = updated.setValue(CountdownBlock.PHASE, SignalPhase.OFF);
        boolean displayChanged = seconds != nextSeconds || active != sample.phase();
        seconds = nextSeconds;
        active = sample.phase();
        if (updated != state) level.setBlock(worldPosition, updated, 2);
        if (displayChanged) changed();
    }
    /** 读取连接和可选显示状态，并夹紧旧存档中的组号与标志。 */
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
        controller = input.getBooleanOr("linked", false) ? BlockPos.of(input.getLongOr("controller", 0)) : null;
        controllerId = input.getStringOr("controllerId", "");
        group = net.minecraft.util.Mth.clamp(input.getIntOr("group", 0), 0, 7);
        migrated = input.getIntOr("controlSchema", 0) != 0;
        groupId = null;
        if (migrated) {
            try { String id = input.getStringOr("groupId", ""); if (!id.isEmpty()) groupId = UUID.fromString(id); }
            catch (IllegalArgumentException invalid) { groupId = null; }
        }
        configRevision = input.getLongOr("configRevision", 0);
        flags = input.getIntOr("flags", 0) & 7;
        yellowFlash = getBlockState().getBlock() instanceof SignalBlock && input.getBooleanOr("yellowFlash", false);
        manualPhase = SignalPhase.values()[net.minecraft.util.Mth.clamp(input.getIntOr("manualPhase", 0), 0, 3)];
        seconds = Math.max(0, input.getIntOr("seconds", 0));
        active = SignalPhase.values()[net.minecraft.util.Mth.clamp(input.getIntOr("active", 0), 0, 3)];
    }
    /** 将连接和显示配置写入原生区块存档及同步消息。 */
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
        output.putBoolean("linked", controller != null);
        if (controller != null) output.putLong("controller", controller.asLong());
        output.putString("controllerId", controllerId);
        if (level instanceof net.minecraft.server.level.ServerLevel) groupId();
        output.putInt("controlSchema", migrated ? 1 : 0);
        output.putString("groupId", groupId == null ? "" : groupId.toString());
        output.putLong("configRevision", configRevision);
        if (!migrated) output.putInt("group", group);
        output.putInt("flags", flags);
        output.putBoolean("yellowFlash", yellowFlash);
        output.putInt("manualPhase", manualPhase.ordinal());
        output.putInt("seconds", seconds);
        output.putInt("active", active.ordinal());
    }
}
