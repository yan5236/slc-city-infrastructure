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
    /** 同色拼板从四边续接；杆架任意表面按实际命中格贴牌，顶面点击也选水平安装面，新装牌不自动并入邻牌。 */
    @Override public InteractionResult place(BlockPlaceContext original){
        var model=((SignBlock)getBlock()).model;var family=SignCatalog.family(model);var pos=original.getClickedPos().relative(original.getClickedFace().getOpposite());Placement plan=null;
        if(!family.isEmpty()&&!original.replacingClickedOnBlock()&&(original.getPlayer()==null||!original.getPlayer().isShiftKeyDown())&&original.getLevel().getBlockEntity(pos) instanceof SignEntity source&&family.equals(SignCatalog.family(source.model()))){
            var edge=edge(source,original);if(edge!=null){
                var state=getBlock().defaultBlockState().setValue(FacilityBlock.FACING,source.getBlockState().getValue(FacilityBlock.FACING));
                plan=new Placement(original,pos.relative(edge),state,source,false);if(!plan.canPlace())return InteractionResult.FAIL;
            }
        }
        if(plan==null&&!original.replacingClickedOnBlock()&&(original.getPlayer()==null||!original.getPlayer().isShiftKeyDown())
                &&original.getLevel().getBlockEntity(pos) instanceof SignEntity source&&SignCatalog.board(source.model()).isEmpty()){
            var face=original.getClickedFace().getAxis().isHorizontal()?original.getClickedFace():original.getHorizontalDirection().getOpposite();
            var target=BlockPos.containing(original.getClickLocation().subtract(face.getStepX()*.001,.001,face.getStepZ()*.001)).relative(face);
            if(!family.isEmpty())target=new BlockPos(target.getX(),(int)Math.round(original.getClickLocation().y),target.getZ());
            plan=new Placement(original,target,getBlock().defaultBlockState().setValue(FacilityBlock.FACING,face),source,true);if(!plan.canPlace())return InteractionResult.FAIL;
        }
        BlockPlaceContext context=plan==null?original:plan;var target=context.getClickedPos();var previous=context.getLevel().getBlockEntity(target);var result=super.place(context);
        if(context.getLevel().getBlockEntity(target) instanceof SignEntity placed&&placed!=previous){
            if(plan!=null&&!plan.mounted)align(placed,plan.source);
            if(plan!=null&&!plan.mounted&&context.getPlayer() instanceof net.minecraft.server.level.ServerPlayer server)SignAssembly.extend(placed,server,plan.source);
            placed.changed();
        }
        return result;
    }
    /** 在原生 setPlacedBy 拼组之前应用跨格安装或已有牌面姿态，双端预测及服务端画布合并从一开始便使用真实安装位置。 */
    @Override protected boolean placeBlock(BlockPlaceContext context,BlockState state){
        if(!super.placeBlock(context,state))return false;
        if(context instanceof Placement plan&&context.getLevel().getBlockEntity(context.getClickedPos()) instanceof SignEntity sign){
            if(plan.mounted)SignBlock.mount(sign,context.getLevel(),plan.source.getBlockPos(),plan.state.getValue(FacilityBlock.FACING));else align(sign,plan.source);
        }return true;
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
        final BlockState state;final SignEntity source;final boolean mounted;
        /** 指定相邻或实际命中格前方的空位；保留真实支架身份，跨格安装无需背后另垫方块。 */
        Placement(BlockPlaceContext original,BlockPos target,BlockState state,SignEntity source,boolean mounted){super(original.getLevel(),original.getPlayer(),original.getHand(),original.getItemInHand(),new net.minecraft.world.phys.BlockHitResult(original.getClickLocation(),original.getClickedFace(),target,false));this.state=state;this.source=source;this.mounted=mounted;replaceClicked=true;}
        /** 放置前校验加载、边界、空位、源/目标权限与新牌完整范围；续板另检查唯一牌组和预算，失败不创建实体或消耗物品。 */
        @Override public boolean canPlace(){
            var level=getLevel();var target=getClickedPos();var player=getPlayer();
            if(!LoadedChunks.contains(level,target)||!LoadedChunks.contains(level,source.getBlockPos())||!level.getWorldBorder().isWithinBounds(target)||!level.getBlockState(target).canBeReplaced(this))return false;
            if(player!=null&&(!level.mayInteract(player,target)||!level.mayInteract(player,source.getBlockPos())||!player.mayUseItemAt(target,getClickedFace(),getItemInHand())))return false;
            try{var preview=new SignEntity(target,state);
                if(mounted){
                    SignBlock.mount(preview,level,source.getBlockPos(),state.getValue(FacilityBlock.FACING));
                    if(Math.abs(preview.shiftX)>2||Math.abs(preview.shiftY)>2||Math.abs(preview.shiftZ)>2)return false;
                    if(player instanceof net.minecraft.server.level.ServerPlayer server){
                        SignAssembly.members(source,server);var bounds=preview.bounds(0,0);
                        for(var pos:BlockPos.betweenClosed(BlockPos.containing(bounds.minX,bounds.minY,bounds.minZ),BlockPos.containing(bounds.maxX,bounds.maxY,bounds.maxZ)))
                            if(!top.nanhaiblog.slcatcityfacilities.control.ControlAccess.allowed(server,pos,false))return false;
                    }
                }else{align(preview,source);SignAssembly.checkExtension(source,preview,player instanceof net.minecraft.server.level.ServerPlayer server?server:null);}return true;}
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
