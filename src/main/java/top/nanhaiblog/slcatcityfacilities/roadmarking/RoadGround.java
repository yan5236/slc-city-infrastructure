package top.nanhaiblog.slcatcityfacilities.roadmarking;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;

/** 双端共用原生碰撞顶面采样；只读取参考层，不无限向下投射到桥下道路。 */
public final class RoadGround {
    /** 原生支撑身份与顶面高度同时返回，手动微调不会在跨过整数 Y 时误绑定到空气层。 */
    public record Surface(BlockPos support,double height) {}
    /** 采样函数不保存世界引用。 */
    private RoadGround() {}
    /** 在指定原生支撑状态中读取该列真正最高碰撞面；旧状态也可用于替换前后比较，空列返回 NaN。 */
    public static double top(net.minecraft.world.level.block.state.BlockState state,Level level,BlockPos support,RoadVector point) {
        double result=Double.NaN;
        for(var box:state.getCollisionShape(level,support).toAabbs())if(point.x()-support.getX()>=box.minX&&point.x()-support.getX()<box.maxX
                &&point.z()-support.getZ()>=box.minZ&&point.z()-support.getZ()<box.maxZ) {
            double height=support.getY()+box.maxY;if(!Double.isFinite(result)||height>result)result=height;
        }
        return result;
    }
    /** 从水平位置和原参考高度取得顶面；未加载、无支撑或超出半格连续范围返回 NaN。
     * 每个候选方块先取该列真实最高碰撞面，避免把楼梯下层碰撞盒误当作穿入实体的表面。
     */
    public static double height(Level level,RoadVector reference) {
        var surface=surface(level,reference);return surface==null?Double.NaN:surface.height();
    }
    /** 按同一参考层采样规则返回实际支撑方块；缺口返回 null，调用方保留已有依附身份。 */
    public static Surface surface(Level level,RoadVector reference) {
        var pos=BlockPos.containing(reference.x(),reference.y()-.5,reference.z());
        //? if >=1.21.1 {
        if(level.getChunkSource().getChunk(pos.getX()>>4,pos.getZ()>>4,net.minecraft.world.level.chunk.status.ChunkStatus.FULL,false)==null)return null;
        //?} else {
        /*if(level.getChunkSource().getChunk(pos.getX()>>4,pos.getZ()>>4,net.minecraft.world.level.chunk.ChunkStatus.FULL,false)==null)return null;
        *///?}
        Surface found=null;
        for(int offset=0;offset<=1;offset++) {
            var support=pos.above(offset);double top=top(level.getBlockState(support),level,support,reference);
            if(Double.isFinite(top)&&exposed(level,reference.x(),top,reference.z())&&Math.abs(top-reference.y())<=.50001
                    &&(found==null||Math.abs(top-reference.y())<Math.abs(found.height()-reference.y())))found=new Surface(support,top);
        }
        return found;
    }
    /** 顶面上方若仍有原生碰撞体，则该面埋在实体内，不可作为另一条可见道路层。 */
    private static boolean exposed(Level level,double x,double y,double z) {
        var pos=BlockPos.containing(x,y+1e-5,z);double local=y+1e-5-pos.getY();
        for(var box:level.getBlockState(pos).getCollisionShape(level,pos).toAabbs())if(x-pos.getX()>=box.minX&&x-pos.getX()<box.maxX&&z-pos.getZ()>=box.minZ&&z-pos.getZ()<box.maxZ&&local>=box.minY&&local<box.maxY)return false;
        return true;
    }
    /** 高踏面实体必须覆盖低面至高面全部高度，顶部半砖悬空边不能被当成完整台阶跳到桥下。 */
    public static boolean canWrap(Level level,RoadVector upper,double lower) {
        if(level==null||!Double.isFinite(lower)||upper.y()-lower>1.00001||upper.y()<lower)return false;var intervals=new java.util.ArrayList<double[]>();
        for(int y=(int)Math.floor(lower)-1;y<=(int)Math.floor(upper.y());y++) {
            var pos=BlockPos.containing(upper.x(),y,upper.z());
            for(var box:level.getBlockState(pos).getCollisionShape(level,pos).toAabbs())if(upper.x()-pos.getX()>=box.minX&&upper.x()-pos.getX()<box.maxX&&upper.z()-pos.getZ()>=box.minZ&&upper.z()-pos.getZ()<box.maxZ)intervals.add(new double[]{y+box.minY,y+box.maxY});
        }
        intervals.sort(java.util.Comparator.comparingDouble(v->v[0]));double covered=lower;
        for(var interval:intervals){if(interval[0]>covered+1e-5)break;covered=Math.max(covered,interval[1]);if(covered>=upper.y()-1e-5)return true;}return false;
    }
    /** 为单个对象沿连续半格踏面建立临时采样器；缺口、未加载及不同悬空层均保留为空。
     * read 记录全部访问区块，缓存只属于本次网格构建，不写世界或存档。
     */
    public static java.util.function.ToDoubleFunction<RoadVector> follow(Level level,java.util.List<RoadVector> references,java.util.function.Consumer<RoadVector> read) {
        return new Follower(level,references,read);
    }
    /** 单对象临时高度图，最多 131072 个半格；使用邻格及已知定义点追踪，不限制整段总高差。 */
    private static final class Follower implements java.util.function.ToDoubleFunction<RoadVector> {
        private final Level level;private final java.util.List<RoadVector> refs;private final java.util.function.Consumer<RoadVector> read;
        private final java.util.Map<Long,Surface> cells=new java.util.HashMap<>();private final java.util.List<Long> origins=new java.util.ArrayList<>();
        /** 从真实定义点原路面层开始，埋入碰撞体的面不会成为种子，无法读取的端点不强制加载。 */
        Follower(Level level,java.util.List<RoadVector> references,java.util.function.Consumer<RoadVector> read) {
            this.level=level;refs=java.util.List.copyOf(references);this.read=read;
            if(refs.size()>130)throw RoadBudget.exceeded();
            for(var p:refs){long key=key(p);var center=center(key,p.y());read.accept(center);var surface=surface(level,center);if(surface!=null){if(cells.containsKey(key)){var old=cells.get(key);if(old==null||Math.abs(old.height()-surface.height())>1e-7){cells.put(key,null);origins.removeIf(k->k==key);}}else{cells.put(key,surface);origins.add(key);}}}
        }
        /** 先复用同格与邻格，之后按定义点的最短轴向路径追踪；两端未加载时仅接受原高度范围内唯一表面。 */
        @Override public double applyAsDouble(RoadVector reference) {
            long target=key(reference);if(cells.containsKey(target)){var saved=cells.get(target);return saved==null?Double.NaN:saved.height();}
            if(cells.size()>=131072)throw RoadBudget.exceeded();int x=(int)(target>>32),z=(int)target;
            Surface found=null;
            for(long neighbour:new long[]{key(x-1,z),key(x+1,z),key(x,z-1),key(x,z+1)}) {
                var previous=cells.get(neighbour);if(previous==null)continue;var candidate=step(neighbour,target,previous);if(candidate!=null){if(found!=null&&Math.abs(found.height()-candidate.height())>1e-7){cells.put(target,null);return Double.NaN;}found=candidate;}
            }
            if(found==null) {
                var order=new java.util.ArrayList<>(origins);order.sort(java.util.Comparator.comparingDouble(k->center(k,0).distance(reference)));
                for(long origin:order){found=walk(origin,target);if(found!=null)break;}
            }
            if(found==null&&origins.isEmpty())found=fallback(reference,target);
            cells.put(target,found);return found==null?Double.NaN:found.height();
        }
        /** 局部每次只搜索相邻三层，候选必须真实暴露且有连续实体立面；多层歧义直接留空。 */
        private Surface step(long previousKey,long target,Surface previous) {
            var p=center(target,previous.height());read.accept(p);var base=BlockPos.containing(p.x(),p.y()-.5,p.z());
            if(surface(level,p)==null&&level.getChunkSource().getChunk(base.getX()>>4,base.getZ()>>4,
                //? if >=1.21.1 {
                net.minecraft.world.level.chunk.status.ChunkStatus.FULL,
                //?} else {
                /*net.minecraft.world.level.chunk.ChunkStatus.FULL,
                *///?}
                false)==null)return null;
            Surface found=null;
            for(int dy=-1;dy<=1;dy++){var support=base.above(dy);double height=top(level.getBlockState(support),level,support,p);
                if(!Double.isFinite(height)||Math.abs(height-previous.height())>1.00001||!exposed(level,p.x(),height,p.z()))continue;
                var upper=height>=previous.height()?new RoadVector(p.x(),height,p.z()):center(previousKey,previous.height());
                if(Math.abs(height-previous.height())>1e-7&&!canWrap(level,upper,Math.min(height,previous.height())))continue;
                if(found!=null&&Math.abs(found.height()-height)>1e-7)return null;found=new Surface(support,height);
            }
            return found;
        }
        /** 定义点与请求格之间最多 1024 半步；途中缺口停止，不绕到其他道路层或加载远处区块。 */
        private Surface walk(long origin,long target) {
            // ponytail: 轴向追踪最多 1024 半步；复杂窄弯路出现实测缺口时再引入沿曲线的受限寻路。
            int x=(int)(origin>>32),z=(int)origin,tx=(int)(target>>32),tz=(int)target;
            if(Math.abs(tx-x)+Math.abs(tz-z)>1024)return null;long previousKey=origin;Surface previous=cells.get(origin);
            while(x!=tx||z!=tz){if(x!=tx)x+=Integer.signum(tx-x);else z+=Integer.signum(tz-z);long next=key(x,z);
                Surface current=cells.get(next);if(current==null)current=step(previousKey,next,previous);
                if(current==null)return null;if(Math.abs(current.height()-previous.height())>1.00001)return null;
                var upper=current.height()>=previous.height()?center(next,current.height()):center(previousKey,previous.height());
                if(Math.abs(current.height()-previous.height())>1e-7&&!canWrap(level,upper,Math.min(current.height(),previous.height())))return null;
                if(!cells.containsKey(next)&&cells.size()>=131072)throw RoadBudget.exceeded();cells.put(next,current);previous=current;previousKey=next;
            }
            return previous;
        }
        /** 无已加载定义点时只接受原曲线所指层附近半格内的唯一表面；高度夹在定义点范围，不能因桥面缺失落到远处低层。 */
        private Surface fallback(RoadVector reference,long target) {
            if(refs.isEmpty())return null;int low=(int)Math.floor(refs.stream().mapToDouble(RoadVector::y).min().orElseThrow()-.5),high=(int)Math.floor(refs.stream().mapToDouble(RoadVector::y).max().orElseThrow()-.5)+1;
            if(high-low>32)return null;var p=center(target,reference.y());read.accept(p);
            double expected=Math.max(refs.stream().mapToDouble(RoadVector::y).min().orElseThrow(),Math.min(refs.stream().mapToDouble(RoadVector::y).max().orElseThrow(),reference.y()));
            // 局部 surface 先检查加载状态；没有候选不代表可强制读取未加载区块。
            var pos=BlockPos.containing(p.x(),p.y()-.5,p.z());
            if(level.getChunkSource().getChunk(pos.getX()>>4,pos.getZ()>>4,
                //? if >=1.21.1 {
                net.minecraft.world.level.chunk.status.ChunkStatus.FULL,
                //?} else {
                /*net.minecraft.world.level.chunk.ChunkStatus.FULL,
                *///?}
                false)==null)return null;
            Surface found=null;for(int y=low;y<=high;y++){var support=BlockPos.containing(p.x(),y,p.z());double h=top(level.getBlockState(support),level,support,p);if(!Double.isFinite(h)||Math.abs(h-expected)>.50001||!exposed(level,p.x(),h,p.z()))continue;if(found!=null&&Math.abs(found.height()-h)>1e-7)return null;found=new Surface(support,h);}return found;
        }
        /** 半格整数键避免浮点近似相等导致重复采样，负坐标始终向下取整。 */
        private static long key(RoadVector p){return key((int)Math.floor(p.x()*2),(int)Math.floor(p.z()*2));}
        /** 两个有符号半格坐标无损组合，支持远坐标道路。 */
        private static long key(int x,int z){return((long)x<<32)^(z&0xffffffffL);}
        /** 半格内部取固定中心，以对应原生完整方块、半砖和楼梯四分区碰撞顶面。 */
        private static RoadVector center(long key,double y){return new RoadVector((int)(key>>32)*.5+.25,y,(int)key*.5+.25);}
    }
}
