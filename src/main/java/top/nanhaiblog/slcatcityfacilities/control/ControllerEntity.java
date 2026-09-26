package top.nanhaiblog.slcatcityfacilities.control;

import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
//? if >=1.21.11 {
import net.minecraft.world.level.storage.ValueInput;
//?}
//? if >=1.21.11 {
import net.minecraft.world.level.storage.ValueOutput;
//?}
import top.nanhaiblog.slcatcityfacilities.block.SignalPhase;
import top.nanhaiblog.slcatcityfacilities.group.GroupCatalog;
import top.nanhaiblog.slcatcityfacilities.group.GroupCatalogStorage;
import top.nanhaiblog.slcatcityfacilities.registry.TrafficEntities;

/** 下半柜体装配目录和纯时间轴，保存独立身份与运行配置。 */
public final class ControllerEntity extends ControlEntity {
    private ControllerTimeline timeline = new ControllerTimeline(TimingPlan.parse(TimingPlan.PRESET, 3, 2), 0);
    private String identity = UUID.randomUUID().toString();
    private boolean running;
    private boolean yellowFlash;
    private boolean migrated;
    private boolean loadedLegacy;
    private long configRevision;
    /** 新柜体默认停止，避免未配置分组就自动放行。 */
    public ControllerEntity(BlockPos pos, BlockState state) { super(TrafficEntities.CONTROLLER.get(), pos, state); }
    /** 返回过滤删除引用后的编辑视图，同时维护运行边界。 */
    public TimingPlan plan() { synchronize(); return timeline.plan(); }
    /** 柜体唯一身份防止同位置替换继承旧连接。 */
    public String identity() { return identity; }
    /** 返回设备配置修订；自动周期切换不改变此值。 */
    public long configRevision() { return configRevision; }
    /** 返回运行状态。 */
    public boolean running() { return running; }
    /** 返回独立的整柜黄闪覆盖。 */
    public boolean yellowFlash() { return yellowFlash; }
    /** 将旧占位组解析到本存档；已删除映射保留失效身份供事件重放。 */
    public TimingPlan resolveLegacy(TimingPlan value) {
        var catalog = GroupCatalogStorage.get((ServerLevel) level).catalog();
        return value.mapGroups(id -> TimingPlan.legacyIndex(id) < 0 ? id : catalog.legacyId(TimingPlan.legacyIndex(id)));
    }
    /** 以主世界游戏刻作为跨维度共同基准，不读取可修改的昼夜时钟。 */
    public long now() { return ((ServerLevel) level).getServer().overworld().getGameTime(); }
    /** 实体加载后再迁移，不扫描区块；保留旧相位并重放相关删除事件。 */
    private void synchronize() {
        if (!(level instanceof ServerLevel server)) return;
        var catalog = GroupCatalogStorage.get(server).catalog();
        if (!migrated) {
            TimingPlan converted = resolveLegacy(timeline.plan());
            if (!loadedLegacy && converted.groups().stream().anyMatch(id -> catalog.group(id) == null))
                converted = new TimingPlan(java.util.List.of(new TimingPlan.Stage(UUID.randomUUID(), 20, java.util.Set.of())), 3, 2);
            long epoch = now() - (level.getGameTime() - timeline.epoch());
            timeline = new ControllerTimeline(converted, epoch); migrated = true; setChanged();
            converted.groups().forEach(catalog::markReferenced);
        }
        timeline.synchronize(catalog, now(), running);
    }
    /** 完整验证后的手动保存保持两秒全红启动保护，并清除待切换方案。 */
    public void configure(TimingPlan value, boolean enabled, boolean flash) {
        value = resolveLegacy(value);
        GroupCatalog catalog = GroupCatalogStorage.get((ServerLevel) level).catalog();
        if (value.groups().stream().anyMatch(id -> catalog.group(id) == null)) throw new IllegalArgumentException("error.slcatcityfacilities.group_deleted");
        timeline = new ControllerTimeline(value, now() + 40); running = enabled; yellowFlash = flash;
        migrated = true; configRevision++; value.groups().forEach(catalog::markReferenced); changed();
    }
    /** 有效组按本柜时间轴采样；目录损坏或已删除组安全降级为红灯。 */
    public TimingPlan.Sample sample(UUID group, boolean pedestrian) {
        try {
            synchronize();
            if (GroupCatalogStorage.get((ServerLevel) level).catalog().group(group) == null)
                return new TimingPlan.Sample(SignalPhase.RED, 0);
            return timeline.sample(now(), group, pedestrian, running);
        } catch (IllegalStateException damaged) { return new TimingPlan.Sample(SignalPhase.RED, 0); }
    }
    /** 旧编号调用仅经本存档迁移映射转发。 */
    public TimingPlan.Sample sample(int group, boolean pedestrian) {
        return sample(GroupCatalogStorage.get((ServerLevel) level).catalog().legacyId(group), pedestrian);
    }
    /** 按显式版本读取新旧格式，新格式损坏不回退读取旧字段。 */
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
        identity = input.getStringOr("identity", identity); running = input.getBooleanOr("running", false);
        yellowFlash = input.getBooleanOr("yellowFlash", false); configRevision = input.getLongOr("configRevision", 0);
        if (input.getBooleanOr("displayOnly", false)) return;
        int schema = input.getIntOr("controlSchema", 0); migrated = schema != 0; loadedLegacy = schema == 0;
        try {
            long epoch = input.getLongOr("epoch", 0);
            if (schema == 0) timeline = new ControllerTimeline(TimingPlan.parse(input.getStringOr("plan", TimingPlan.PRESET),
                    input.getIntOr("yellow", 3), input.getIntOr("clearance", 2)), epoch);
            else {
                if (schema != 1) throw new IllegalArgumentException("Unknown control schema");
                TimingPlan active = input.read("activePlan", TimingPlanCodec.CODEC).orElseThrow();
                var pending = input.read("pendingPlan", TimingPlanCodec.CODEC);
                timeline = new ControllerTimeline(new ControllerTimeline.State(active.encode(), pending.map(TimingPlan::encode).orElse(""),
                        epoch, input.getLongOr("switchAt", 0), input.getLongOr("processedDeletion", 0)));
            }
        } catch (RuntimeException invalid) {
            timeline = new ControllerTimeline(new TimingPlan(java.util.List.of(new TimingPlan.Stage(UUID.randomUUID(), 20, java.util.Set.of())), 3, 2), 0);
            running = false; migrated = true;
        }
    }
    /** 以结构化列表保存长方案，避免单个字符串和区块网络包长度限制。 */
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
        synchronize();
        var state = timeline.state();
        output.putInt("controlSchema", 1); output.putString("identity", identity);
        output.putLong("configRevision", configRevision); output.putBoolean("running", running);
        output.putBoolean("yellowFlash", yellowFlash); output.putLong("epoch", state.epoch());
        output.store("activePlan", TimingPlanCodec.CODEC, TimingPlan.decode(state.active()));
        if (!state.pending().isEmpty()) output.store("pendingPlan", TimingPlanCodec.CODEC, TimingPlan.decode(state.pending()));
        output.putLong("switchAt", state.switchAt()); output.putLong("processedDeletion", state.processed());
    }
    /** 区块追踪仅发送小状态快照，完整阶段表通过面板分块读取。 */
    @Override
    //? if >=1.21.1 {
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
    //?} else {
    /*public CompoundTag getUpdateTag() {
    *///?}
        CompoundTag tag = new CompoundTag(); tag.putBoolean("displayOnly", true); tag.putInt("controlSchema", 1); tag.putString("identity", identity);
        tag.putBoolean("running", running); tag.putBoolean("yellowFlash", yellowFlash); tag.putLong("configRevision", configRevision);
        return tag;
    }
}
