package top.nanhaiblog.slcatcityfacilities.roadsign;

import com.google.gson.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.*;
import top.nanhaiblog.slcatcityfacilities.registry.SignBlocks;
import top.nanhaiblog.slcatcityfacilities.block.FacilityBlock;
//? if >=1.21.11 {
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
//?}

/** 部件身份、拼装归属及版面；每块保存副本，拆除任意单块不会清空剩余设计。 */
public final class SignEntity extends BlockEntity {
    public String identity=java.util.UUID.randomUUID().toString(),assembly=identity;
    public long revision;
    public JsonObject scene;
    public JsonArray members=new JsonArray();
    public BlockPos origin;
    public int u,v,minU,minV;
    public double yaw,pitch;
    public double supportHeight=1;
    public double shiftX,shiftY,shiftZ;
    private record ShapeState(double yaw,double pitch,double height,Vec3 offset,BlockState block){}
    private ShapeState shapeState;
    private VoxelShape cachedShape;
    /** 新部件使用真实牌面尺寸建立空画布，杆件保留空画布以统一角度编辑。 */
    public SignEntity(BlockPos pos,BlockState state){
        super(SignBlocks.ENTITY.get(),pos,state);origin=pos.immutable();members.add(pos.asLong());
        var definition=SignCatalog.MODELS.get(model());
        scene=SignScene.blank(definition.has("width_m")?definition.get("width_m").getAsDouble()*512:512,
                definition.has("height_m")?definition.get("height_m").getAsDouble()*512:512);
    }
    /** 型号来自服务端真实注册方块，客户端不能通过 JSON 改成其他设备。 */
    public String model(){return ((SignBlock)getBlockState().getBlock()).model;}
    /** 所有成员围绕同一水平原点旋转；本块位移随原点旋转而非独立旋转。 */
    public Vec3 offset(double angle){
        return offset(angle,pitch);
    }
    /** 安装俯仰围绕整牌同一原点计算成员位移，纵向板缝不因逐块倾斜而断开。 */
    public Vec3 offset(double angle,double tilt){
        double x=worldPosition.getX()-origin.getX()+shiftX,y=worldPosition.getY()-origin.getY()+shiftY,z=worldPosition.getZ()-origin.getZ()+shiftZ;
        double base=Math.toRadians(180-getBlockState().getValue(FacilityBlock.FACING).toYRot()),a=base-Math.toRadians(angle),p=Math.toRadians(tilt);
        double lx=x*Math.cos(base)-z*Math.sin(base),lz=x*Math.sin(base)+z*Math.cos(base);
        double yy=y*Math.cos(p)-lz*Math.sin(p),zz=y*Math.sin(p)+lz*Math.cos(p);
        return new Vec3(lx*Math.cos(a)+zz*Math.sin(a)-x+shiftX,yy-y+shiftY,-lx*Math.sin(a)+zz*Math.cos(a)-z+shiftZ);
    }
    /** 计算模型全部角点的世界包围盒，用于权限、视锥及真实碰撞共同校验。 */
    public AABB bounds(double angle,double tilt){
        var b=SignCatalog.MODELS.get(model()).getAsJsonArray("bounds");
        return transformBounds(new AABB(b.get(0).getAsDouble(),b.get(1).getAsDouble(),b.get(2).getAsDouble(),b.get(3).getAsDouble(),b.get(4).getAsDouble()*(SignCantilever.adjustable(model())?supportHeight:1),b.get(5).getAsDouble()),angle,tilt);
    }
    /** 将局部盒的八角应用同一安装变换；外包围盒用于权限，分段盒用于实际命中和碰撞。 */
    private AABB transformBounds(AABB box,double angle,double tilt){
        var offset=offset(angle,tilt);
        double a=Math.toRadians(180-getBlockState().getValue(FacilityBlock.FACING).toYRot()-angle),p=Math.toRadians(tilt);
        double minX=Double.POSITIVE_INFINITY,minY=minX,minZ=minX,maxX=Double.NEGATIVE_INFINITY,maxY=maxX,maxZ=maxX;
        for(int i=0;i<8;i++){
            double x=(i&1)==0?box.minX:box.maxX,y=(i&2)==0?box.minY:box.maxY,z=(i&4)==0?box.minZ:box.maxZ;
            double yy=y*Math.cos(p)-z*Math.sin(p),zz=y*Math.sin(p)+z*Math.cos(p);
            double xx=x*Math.cos(a)+zz*Math.sin(a);zz=-x*Math.sin(a)+zz*Math.cos(a);
            minX=Math.min(minX,xx);maxX=Math.max(maxX,xx);minY=Math.min(minY,yy);maxY=Math.max(maxY,yy);minZ=Math.min(minZ,zz);maxZ=Math.max(maxZ,zz);
        }
        return new AABB(minX-.02,minY,minZ-.02,maxX+.02,maxY,maxZ+.02).move(worldPosition.getX()+.5+offset.x,worldPosition.getY()+offset.y,worldPosition.getZ()+.5+offset.z);
    }
    /** 悬臂按立柱、横杆、抱箍和斜撑分别生成形状；按当前架高与姿态缓存一份，变换后立即重算，空隙不被整盒填满。 */
    public VoxelShape shape(){
        if(!SignCantilever.adjustable(model()))return Shapes.create(bounds(yaw,pitch));
        var key=new ShapeState(yaw,pitch,supportHeight,offset(yaw),getBlockState());
        if(key.equals(shapeState))return cachedShape;
        var shapes=Shapes.empty();
        for(var box:SignCantilever.boxes(supportHeight))shapes=Shapes.joinUnoptimized(shapes,Shapes.create(transformBounds(box,yaw,pitch)),BooleanOp.OR);
        shapeState=key;cachedShape=shapes;return shapes;
    }
    /** 返回沿牌板基础横轴的安装偏移，正值向面对牌面的右侧；不受画布内容与整牌旋转影响。 */
    public double slide(){var right=getBlockState().getValue(FacilityBlock.FACING).getCounterClockWise();return shiftX*right.getStepX()+shiftZ*right.getStepZ();}
    /** 返回编辑快照；横移从现有安装位移计算，旧存档不增加重复坐标字段。 */
    public JsonObject snapshot(){
        var result=new JsonObject();result.addProperty("kind","road_sign");result.addProperty("pos",worldPosition.asLong());result.addProperty("identity",identity);
        result.addProperty("revision",revision);result.addProperty("model",model());result.addProperty("yaw",yaw);result.addProperty("pitch",pitch);result.addProperty("shiftY",shiftY);result.addProperty("shiftU",slide());result.addProperty("supportHeight",supportHeight);result.add("scene",scene.deepCopy());return result;
    }
    /** 标记持久化并通知当前区块观察者，静态标牌不安装 ticker。 */
    public void changed(){setChanged();if(level!=null&&!level.isClientSide())level.sendBlockUpdated(worldPosition,getBlockState(),getBlockState(),2);}
    /** 加载版面及可调架高；旧文件缺架高时按一米读取，仅对旧格式应用法兰位移修复，避免误改新架高产生的合法偏移。 */
    //? if >=1.21.11 {
    @Override protected void loadAdditional(ValueInput input){super.loadAdditional(input);
    //?} else if >=1.21.1 {
    /*@Override protected void loadAdditional(CompoundTag tag,HolderLookup.Provider registries){super.loadAdditional(tag,registries);var input=new top.nanhaiblog.slcatcityfacilities.storage.TagValues(tag);
    *///?} else {
    /*@Override public void load(CompoundTag tag){super.load(tag);var input=new top.nanhaiblog.slcatcityfacilities.storage.TagValues(tag);
    *///?}
        String document=input.getStringOr("sign","");if(document.isEmpty())return;
        var data=JsonParser.parseString(document).getAsJsonObject();scene=SignScene.checked(data.getAsJsonObject("scene"));
        identity=java.util.UUID.fromString(data.get("identity").getAsString()).toString();assembly=java.util.UUID.fromString(data.get("assembly").getAsString()).toString();
        revision=SignScene.integer(data,"revision");if(revision<0)throw SignScene.invalid();
        yaw=SignScene.number(data,"yaw",-180,180);pitch=SignScene.number(data,"pitch",-45,45);origin=BlockPos.of(SignScene.integer(data,"origin"));
        supportHeight=data.has("supportHeight")?SignScene.number(data,"supportHeight",1,SignCantilever.MAX_HEIGHT):1;
        if(!SignCantilever.adjustable(model())&&supportHeight!=1)throw SignScene.invalid();
        u=(int)SignScene.number(data,"u",-16,16);v=(int)SignScene.number(data,"v",-16,16);minU=(int)SignScene.number(data,"minU",-16,16);minV=(int)SignScene.number(data,"minV",-16,16);
        members=data.getAsJsonArray("members").deepCopy();if(members.size()>64)throw SignScene.invalid();
        shiftX=data.has("shiftX")?SignScene.number(data,"shiftX",-2,2):0;shiftY=data.has("shiftY")?SignScene.number(data,"shiftY",SignCatalog.board(model()).isEmpty()?-16:-2,SignCatalog.board(model()).isEmpty()?16:2):0;shiftZ=data.has("shiftZ")?SignScene.number(data,"shiftZ",-2,2):0;
        if(!data.has("supportHeight")&&model().startsWith("post_")&&origin.getY()<worldPosition.getY()&&Math.abs(shiftY+.78)<.000001)shiftY=0;
    }
    /** 保存身份、安装坐标和完整图层；横移仅为坐标派生的界面字段，缓存、字体、纹理均不写入存档。 */
    //? if >=1.21.11 {
    @Override protected void saveAdditional(ValueOutput output){super.saveAdditional(output);
    //?} else if >=1.21.1 {
    /*@Override protected void saveAdditional(CompoundTag tag,HolderLookup.Provider registries){super.saveAdditional(tag,registries);var output=new top.nanhaiblog.slcatcityfacilities.storage.TagValues(tag);
    *///?} else {
    /*@Override protected void saveAdditional(CompoundTag tag){super.saveAdditional(tag);var output=new top.nanhaiblog.slcatcityfacilities.storage.TagValues(tag);
    *///?}
        var data=snapshot();data.remove("shiftU");data.addProperty("assembly",assembly);data.addProperty("origin",origin.asLong());data.addProperty("u",u);data.addProperty("v",v);
        data.addProperty("minU",minU);data.addProperty("minV",minV);data.add("members",members);data.addProperty("shiftX",shiftX);data.addProperty("shiftY",shiftY);data.addProperty("shiftZ",shiftZ);output.putString("sign",data.toString());
    }
    /** 初次观察区块同步可编辑文档，世界和 GUI 使用同一份图层。 */
    @Override
    //? if >=1.21.1 {
    public CompoundTag getUpdateTag(HolderLookup.Provider registries){return saveWithoutMetadata(registries);}
    //?} else {
    /*public CompoundTag getUpdateTag(){return saveWithoutMetadata();}
    *///?}
    /** 更新仍走原生实体同步，避免新增自定义广播协议。 */
    @Override public ClientboundBlockEntityDataPacket getUpdatePacket(){return ClientboundBlockEntityDataPacket.create(this);}
}
