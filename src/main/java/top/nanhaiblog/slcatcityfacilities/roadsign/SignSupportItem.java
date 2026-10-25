package top.nanhaiblog.slcatcityfacilities.roadsign;

import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import top.nanhaiblog.slcatcityfacilities.block.FacilityBlock;
import top.nanhaiblog.slcatcityfacilities.compat.LoadedChunks;

/** 横杆与两米桁架从实际端口按各自节长续接，重定位到独立空格，保留原生放置、占用检查和物品消耗。 */
public final class SignSupportItem extends BlockItem {
    /** 使用原横杆方块及物品身份，不增加固定高度或方向的物品变体。 */
    public SignSupportItem(Block block,Properties properties){super(block,properties);}
    /** 先用实际命中挑选端口，再按目录中的真实节长和原架朝向选择空格；潜行、普通地面和非杆架表面仍用原生放置。 */
    @Override public InteractionResult place(BlockPlaceContext original){
        BlockPlaceContext context=original;Placement plan=null;
        var supportPos=original.getClickedPos().relative(original.getClickedFace().getOpposite());
        if(!original.replacingClickedOnBlock()&&(original.getPlayer()==null||!original.getPlayer().isShiftKeyDown())
                &&original.getLevel().getBlockEntity(supportPos) instanceof SignEntity source&&SignCatalog.board(source.model()).isEmpty()
                &&source.model().endsWith("black")==((SignBlock)getBlock()).model.endsWith("black")){
            String model=((SignBlock)getBlock()).model;int index=SignSupports.closestPort(source,original.getClickLocation(),model);
            if(index>=0){
                if(SignSupports.occupied(source,index))return InteractionResult.FAIL;
                var facing=source.getBlockState().getValue(FacilityBlock.FACING);var direction=facing.getClockWise();
                int own=model.startsWith("truss_")&&source.model().startsWith("gantry_end_")?(source.model().startsWith("gantry_end_right_")?1:0)
                        :source.model().startsWith("arm_")||source.model().startsWith("truss_")?(index==0?1:0):original.getClickedFace()==direction.getOpposite()?1:0;
                double length=SignCatalog.MODELS.get(((SignBlock)getBlock()).model).getAsJsonArray("ports_m").get(1).getAsJsonArray().get(0).getAsDouble();
                var point=SignSupports.endpoint(source,index);var origin=point.add(-own*length*direction.getStepX(),0,-own*length*direction.getStepZ());
                var target=new BlockPos((int)Math.floor(origin.x),(int)Math.round(origin.y),(int)Math.floor(origin.z));
                if(target.equals(source.getBlockPos()))target=target.relative(original.getClickedFace());
                plan=new Placement(original,target,getBlock().defaultBlockState().setValue(FacilityBlock.FACING,facing),source,index,own);context=plan;
            }
        }
        var target=context.getClickedPos();var previous=context.getLevel().getBlockEntity(target);var result=super.place(context);
        if(context.getLevel().getBlockEntity(target) instanceof SignEntity placed&&placed!=previous)
            SignSupports.placeArm(placed,context.getPlayer(),plan==null?null:plan.source,plan==null?0:plan.sourcePort,plan==null?0:plan.ownPort);
        return result;
    }
    /** 指定的安装朝向仍通过原生生存条件和实体碰撞检查，不借重定位覆盖已有方块。 */
    @Override protected BlockState getPlacementState(BlockPlaceContext context){if(context instanceof Placement plan)return canPlace(context,plan.state)?plan.state:null;return super.getPlacementState(context);}
    /** 重定位只改变归属格，点击点和原结构身份保留，用同一姿态计算进行双端预测和服务端权限复核。 */
    private static final class Placement extends BlockPlaceContext {
        final BlockState state;final SignEntity source;final int sourcePort,ownPort;
        /** 沿用原生手栈与点击面，明确选择空格，避免上横杆与下横杆共用一个占位。 */
        Placement(BlockPlaceContext original,BlockPos target,BlockState state,SignEntity source,int sourcePort,int ownPort){
            super(original.getLevel(),original.getPlayer(),original.getHand(),original.getItemInHand(),new net.minecraft.world.phys.BlockHitResult(original.getClickLocation(),original.getClickedFace(),target,false));
            this.state=state;this.source=source;this.sourcePort=sourcePort;this.ownPort=ownPort;replaceClicked=true;
        }
        /** 放置前检查源和目标权限、已加载状态、世界边界、替换条件及整个新横杆显示范围，失败不扣物品。 */
        @Override public boolean canPlace(){
            var level=getLevel();var player=getPlayer();var target=getClickedPos();
            if(!LoadedChunks.contains(level,source.getBlockPos())||!LoadedChunks.contains(level,target)||!level.getWorldBorder().isWithinBounds(target)||!level.getBlockState(target).canBeReplaced(this))return false;
            if(player!=null&&(!level.mayInteract(player,source.getBlockPos())||!level.mayInteract(player,target)||!player.mayUseItemAt(target,getClickedFace(),getItemInHand())))return false;
            try{var preview=SignSupports.armPreview(target,state,source,sourcePort,ownPort);if(player instanceof net.minecraft.server.level.ServerPlayer server)SignSupports.checkArm(preview,source,server);return true;}
            catch(IllegalArgumentException invalid){return false;}
        }
    }
}
