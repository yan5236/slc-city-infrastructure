package top.nanhaiblog.slcatcityfacilities.roadsign;

import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.InteractionResult;
import top.nanhaiblog.slcatcityfacilities.block.FacilityBlock;
import net.minecraft.core.*;
import net.minecraft.world.level.block.state.BlockState;
import top.nanhaiblog.slcatcityfacilities.compat.LoadedChunks;

/** 牌板沿实际显示边缘续接，辅助小牌按命中点贴杆；保留原生放置、消耗与占用规则。 */
public final class SignBoardItem extends BlockItem {
    /** 绑定原牌板身份，不新增安装专用品种。 */
    public SignBoardItem(Block block,Properties properties){super(block,properties);}
    /** 同色通用拼板点击正面最外四分之一或薄侧边时，扩展同平面的相邻格；中心与潜行仍用原生独立放置。 */
    @Override public InteractionResult place(BlockPlaceContext original){
        var model=((SignBlock)getBlock()).model;var family=SignCatalog.family(model);var pos=original.getClickedPos().relative(original.getClickedFace().getOpposite());Placement plan=null;
        if(!family.isEmpty()&&!original.replacingClickedOnBlock()&&(original.getPlayer()==null||!original.getPlayer().isShiftKeyDown())&&original.getLevel().getBlockEntity(pos) instanceof SignEntity source&&family.equals(SignCatalog.family(source.model()))){
            var edge=edge(source,original);if(edge!=null){
                var state=getBlock().defaultBlockState().setValue(FacilityBlock.FACING,source.getBlockState().getValue(FacilityBlock.FACING));
                plan=new Placement(original,pos.relative(edge),state,source);if(!plan.canPlace())return InteractionResult.FAIL;
            }
        }
        BlockPlaceContext context=plan==null?original:plan;var target=context.getClickedPos();var previous=context.getLevel().getBlockEntity(target);var result=super.place(context);
        if(plan!=null&&context.getLevel().getBlockEntity(target) instanceof SignEntity placed&&placed!=previous){align(placed,plan.source);placed.changed();}
        return result;
    }
    /** 将命中点逆变换到牌板局部坐标，按实际四边选择续接方向，整牌旋转后仍保持同一安装平面。 */
    private static Direction edge(SignEntity source,BlockPlaceContext context){
        var facing=source.getBlockState().getValue(FacilityBlock.FACING);
        var point=context.getClickLocation().subtract(source.getBlockPos().getX()+.5,source.getBlockPos().getY(),source.getBlockPos().getZ()+.5).subtract(source.offset(source.yaw));
        double a=Math.toRadians(180-facing.toYRot()-source.yaw),p=Math.toRadians(source.pitch),x=point.x*Math.cos(a)-point.z*Math.sin(a),z=point.x*Math.sin(a)+point.z*Math.cos(a),y=point.y*Math.cos(p)+z*Math.sin(p);
        if(context.getPlayer()!=null){
            var eye=context.getPlayer().getEyePosition().subtract(source.getBlockPos().getX()+.5,source.getBlockPos().getY(),source.getBlockPos().getZ()+.5).subtract(source.offset(source.yaw));
            double ex=eye.x*Math.cos(a)-eye.z*Math.sin(a),ez=eye.x*Math.sin(a)+eye.z*Math.cos(a),ey=eye.y*Math.cos(p)+ez*Math.sin(p),depth=-point.y*Math.sin(p)+z*Math.cos(p);ez=-eye.y*Math.sin(p)+ez*Math.cos(p);
            if(Math.abs(depth-ez)>1e-8){double t=((ez>0?.035:-.006)-ez)/(depth-ez);if(t<=0)return null;x=ex+(x-ex)*t;y=ey+(y-ey)*t;}
        }
        double[] gaps={x+.5,.5-x,y,1-y};int selected=0;for(int i=1;i<4;i++)if(gaps[i]<gaps[selected])selected=i;
        if(gaps[selected]>.25)return null;return switch(selected){case 0->facing.getCounterClockWise();case 1->facing.getClockWise();case 2->Direction.DOWN;default->Direction.UP;};
    }
    /** 拼板继承同组已有安装偏移和旋转原点，双端采用相同预测，后续服务器拼装仍维护版面及成员表。 */
    private static void align(SignEntity placed,SignEntity source){placed.shiftX=source.shiftX;placed.shiftY=source.shiftY;placed.shiftZ=source.shiftZ;placed.origin=source.origin;placed.yaw=source.yaw;placed.pitch=source.pitch;}
    /** 重定位后的状态仍经过原生生存和实体碰撞检查。 */
    @Override protected BlockState getPlacementState(BlockPlaceContext context){if(context instanceof Placement plan)return canPlace(context,plan.state)?plan.state:null;return super.getPlacementState(context);}
    /** 仅改变目标归属格；保留玩家、物品、真实点击点和命中面。 */
    private static final class Placement extends BlockPlaceContext {
        final BlockState state;final SignEntity source;
        /** 指定相邻空格，避免正面边缘点击向前堆出第二层牌板。 */
        Placement(BlockPlaceContext original,BlockPos target,BlockState state,SignEntity source){super(original.getLevel(),original.getPlayer(),original.getHand(),original.getItemInHand(),new net.minecraft.world.phys.BlockHitResult(original.getClickLocation(),original.getClickedFace(),target,false));this.state=state;this.source=source;replaceClicked=true;}
        /** 放置前校验加载、边界、空位、源/目标权限、唯一牌组及全组预算；无效操作不创建实体、不消耗物品。 */
        @Override public boolean canPlace(){
            var level=getLevel();var target=getClickedPos();var player=getPlayer();
            if(!LoadedChunks.contains(level,target)||!LoadedChunks.contains(level,source.getBlockPos())||!level.getWorldBorder().isWithinBounds(target)||!level.getBlockState(target).canBeReplaced(this))return false;
            if(player!=null&&(!level.mayInteract(player,target)||!level.mayInteract(player,source.getBlockPos())||!player.mayUseItemAt(target,getClickedFace(),getItemInHand())))return false;
            try{var preview=new SignEntity(target,state);align(preview,source);SignAssembly.checkExtension(source,preview,player instanceof net.minecraft.server.level.ServerPlayer server?server:null);return true;}
            catch(IllegalArgumentException invalid){return false;}
        }
    }
    /** 双端完成原生放置后以点击点作为牌面中心；失败或目标原有实体不移动，潜行继续自由放置。 */
    @Override public InteractionResult useOn(UseOnContext context){
        var level=context.getLevel();var support=level.getBlockState(context.getClickedPos()).getBlock();
        var target=new BlockPlaceContext(context).getClickedPos();var previous=level.getBlockEntity(target);
        boolean mounted=context.getClickedFace().getAxis().isHorizontal()&&(context.getPlayer()==null||!context.getPlayer().isShiftKeyDown())
                &&support instanceof FacilityBlock&&(!(support instanceof SignBlock sign)||SignCatalog.board(sign.model).isEmpty());
        var result=super.useOn(context);
        if(mounted&&level.getBlockEntity(target) instanceof SignEntity sign&&sign!=previous&&sign.model().equals("board_auxiliary_rectangle")){
            sign.shiftY=context.getClickLocation().y-target.getY()-SignCatalog.MODELS.get(sign.model()).get("height_m").getAsDouble()/2;sign.changed();
        }
        return result;
    }
}
