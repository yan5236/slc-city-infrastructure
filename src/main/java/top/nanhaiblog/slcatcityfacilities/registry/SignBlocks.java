package top.nanhaiblog.slcatcityfacilities.registry;
//? if fabric {
/*import top.nanhaiblog.slcatcityfacilities.platform.fabric.registry.ContentRegistration;
*///?} else {
import top.nanhaiblog.slcatcityfacilities.platform.neoforge.registry.ContentRegistration;
//?}
import java.util.*;
import java.util.function.Supplier;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.entity.BlockEntityType;
import top.nanhaiblog.slcatcityfacilities.roadsign.*;

/** 独立道路标志创造栏；模型目录只决定型号，不把图标注册为成品牌。 */
public final class SignBlocks {
    public static final Map<String,Supplier<SignBlock>> ALL = new LinkedHashMap<>();
    static {
        for(String model:SignCatalog.MODELS.keySet()) ALL.put(model, ContentRegistration.block("sign_"+model,
                p->new SignBlock(p,model),p->p.strength(2).sound(net.minecraft.world.level.block.SoundType.METAL).noOcclusion().dynamicShape()
                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)));
    }
    public static final Supplier<BlockEntityType<SignEntity>> ENTITY = ContentRegistration.entity("road_sign",
            ()->ContentRegistration.entityType(SignEntity::new,ALL.values().stream().map(Supplier::get).toArray(SignBlock[]::new)));
    /** 注册容器不持有世界数据。 */
    private SignBlocks() {}
    /** 保留全部型号身份；牌板共用跨格装牌和四边续接入口，横杆及两米桁架共用端口安装物品，创造栏仍只展示三色通用板。 */
    public static void register() {
        ALL.forEach((model,block)->{
            if(!SignCatalog.board(model).isEmpty()||model.startsWith("arm_")||model.startsWith("truss_"))ContentRegistration.item("sign_"+model,p->{
                    //? if >=1.21.11 {
                    p.useBlockDescriptionPrefix();
                    //?}
                    return SignCatalog.board(model).isEmpty()?new SignSupportItem(block.get(),p):new SignBoardItem(block.get(),p);
            });else ContentRegistration.blockItem(block);
        });
        ContentRegistration.tab("road_signs",()->ContentRegistration.tabBuilder().title(Component.translatable("itemGroup.slcatcityfacilities.road_signs"))
                .icon(()->ALL.get("board_prohibition_circle").get().asItem().getDefaultInstance())
                .displayItems((parameters,output)->{ALL.forEach((model,block)->{if(SignCatalog.listed(model))output.accept(block.get());});output.accept(TrafficItems.CONFIGURATION_WRENCH.get());}).build());
    }
}
