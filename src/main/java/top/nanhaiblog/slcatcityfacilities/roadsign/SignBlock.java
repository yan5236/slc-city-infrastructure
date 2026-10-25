package top.nanhaiblog.slcatcityfacilities.roadsign;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.Level;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.shapes.*;
import top.nanhaiblog.slcatcityfacilities.block.FacilityBlock;

/** 模型目录中的独立标牌部件；真实几何在客户端提交，选区使用对应米制范围。 */
public final class SignBlock extends FacilityBlock implements net.minecraft.world.level.block.EntityBlock {
    public final String model;
    /** 创建金属部件；形状取制作模型范围，避免细牌成为整方块碰撞。 */
    public SignBlock(Properties properties,String model) {super(properties,shape(model));this.model=model;}
    /** OBJ 原点以方块水平中心为基准；给薄板至少 1/16 格厚度用于稳定选中。 */
    private static VoxelShape shape(String model) {
        var b=SignCatalog.MODELS.get(model).getAsJsonArray("bounds");
        return Shapes.box(b.get(0).getAsDouble()+.5,b.get(1).getAsDouble(),Math.min(b.get(2).getAsDouble(),-.03125)+.5,
                b.get(3).getAsDouble()+.5,b.get(4).getAsDouble(),Math.max(b.get(5).getAsDouble(),.03125)+.5);
    }
    /** 每个部件保存身份与版面副本，不安装逐刻扫描器。 */
    @Override public net.minecraft.world.level.block.entity.BlockEntity newBlockEntity(BlockPos pos,BlockState state){return new SignEntity(pos,state);}
    /** 选择和碰撞使用已旋转的部件边界，与服务端权限范围一致。 */
    @Override public VoxelShape getShape(BlockState state,net.minecraft.world.level.BlockGetter level,BlockPos pos,CollisionContext context){
        if(level.getBlockEntity(pos) instanceof SignEntity sign)return Shapes.create(sign.bounds(sign.yaw,sign.pitch).move(-pos.getX(),-pos.getY(),-pos.getZ()));
        return super.getShape(state,level,pos,context);
    }
    /** 杆架续接继承被点击结构的基础朝向，允许玩家从侧面安装；牌板仍朝点击面贴杆，潜行保持自由放置。 */
    @Override public BlockState getStateForPlacement(net.minecraft.world.item.context.BlockPlaceContext context){
        var state=super.getStateForPlacement(context);var face=context.getClickedFace();
        if(!context.replacingClickedOnBlock()&&(context.getPlayer()==null||!context.getPlayer().isShiftKeyDown())){
            var supportState=context.getLevel().getBlockState(context.getClickedPos().relative(face.getOpposite()));var support=supportState.getBlock();
            if(SignCatalog.board(model).isEmpty()&&support instanceof SignBlock sign&&SignCatalog.board(sign.model).isEmpty())return state.setValue(FACING,supportState.getValue(FACING));
            if(!SignCatalog.board(model).isEmpty()&&face.getAxis().isHorizontal()&&support instanceof FacilityBlock&&(!(support instanceof SignBlock sign)||SignCatalog.board(sign.model).isEmpty()))
                return state.setValue(FACING,face);
        }
        return state;
    }
    /** 双端放置时立即计算贴杆位置；横杆和两米桁架由专用物品完成端口拼接，其余拼装仍只在服务端执行。 */
    @Override public void setPlacedBy(Level level,BlockPos pos,BlockState state,LivingEntity placer,ItemStack stack){
        if(level.getBlockEntity(pos) instanceof SignEntity sign){
            if(placer!=null&&!placer.isShiftKeyDown()&&!SignCatalog.board(model).isEmpty()){
                var face=state.getValue(FACING);var supportPos=pos.relative(face.getOpposite());var support=level.getBlockState(supportPos);
                if(support.getBlock() instanceof FacilityBlock&&(!(support.getBlock() instanceof SignBlock block)||SignCatalog.board(block.model).isEmpty())){
                    mount(sign,level,supportPos,face);
                    sign.changed();
                }
            }
            if(!level.isClientSide()&&!model.startsWith("arm_")&&!model.startsWith("truss_"))SignAssembly.place(sign,placer);
        }
    }
    /** 按真实支架身份计算贴合，供原生相邻安装与跨格桁架安装共用；只调整新牌实体，不修改支架或已有版面。 */
    static void mount(SignEntity sign,Level level,BlockPos supportPos,net.minecraft.core.Direction face){
        var support=level.getBlockState(supportPos);var surface=support.getShape(level,supportPos).bounds().move(supportPos);
        var board=sign.bounds(0,0).deflate(.02,0,.02);
        if(support.getBlock() instanceof SignBlock)surface=surface.deflate(.02,0,.02);
        double boundary=mountBoundary(level,supportPos,face,surface,board);
        double shift=face.getAxisDirection()==net.minecraft.core.Direction.AxisDirection.POSITIVE
                ?boundary-board.min(face.getAxis())+.002:boundary-board.max(face.getAxis())-.002;
        sign.shiftX+=face.getStepX()!=0?shift:0;sign.shiftZ+=face.getStepZ()!=0?shift:0;
        if(SignCatalog.family(sign.model()).isEmpty()&&surface.getYsize()>=.8&&Math.max(surface.getXsize(),surface.getZsize())<=.75&&level.getBlockState(supportPos.above()).isAir()){
            var definition=SignCatalog.MODELS.get(sign.model());double height=definition.get("height_m").getAsDouble(),width=definition.get("width_m").getAsDouble();
            double diameter=Math.max(surface.getXsize(),surface.getZsize());
            if(support.getBlock() instanceof SignBlock pole&&SignCatalog.MODELS.get(pole.model).has("diameter_mm"))diameter=SignCatalog.MODELS.get(pole.model).get("diameter_mm").getAsDouble()/1000;
            double inset=sign.model().equals("board_warning_triangle")?height*(diameter+.04)/width:.06;
            sign.shiftY=surface.maxY-sign.getBlockPos().getY()-height+Math.min(height*.49,inset);
        }
    }
    /** 贴牌取同高度已加载杆架最靠外的表面，避免细横杆上的牌板被粗立柱穿过；不把远低于牌面的底座算入安装间隙。 */
    private static double mountBoundary(Level level,BlockPos pos,net.minecraft.core.Direction face,net.minecraft.world.phys.AABB surface,net.minecraft.world.phys.AABB board){
        boolean positive=face.getAxisDirection()==net.minecraft.core.Direction.AxisDirection.POSITIVE;double result=positive?surface.max(face.getAxis()):surface.min(face.getAxis());
        if(level.getBlockEntity(pos) instanceof SignEntity source)for(var entry:source.members){var memberPos=BlockPos.of(entry.getAsLong());
            if(top.nanhaiblog.slcatcityfacilities.compat.LoadedChunks.contains(level,memberPos)&&level.getBlockEntity(memberPos) instanceof SignEntity member&&member.assembly.equals(source.assembly)&&SignCatalog.board(member.model()).isEmpty()){
                var bounds=member.bounds(member.yaw,member.pitch).deflate(.02,0,.02);if(bounds.maxY<=board.minY||bounds.minY>=board.maxY)continue;
                result=positive?Math.max(result,bounds.max(face.getAxis())):Math.min(result,bounds.min(face.getAxis()));
            }
        }return result;
    }
}
