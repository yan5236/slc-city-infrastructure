package top.nanhaiblog.slcatcityfacilities.roadsign;

import com.google.gson.*;
import java.util.*;

/** 旋转后可见边界的对齐与等间距排版；组合和父节点作为整体移动，所有操作只占一个撤销点。 */
public final class SignLayout {
    /** 自动参考保持常见单选行为；其他选项让用户明确指定主选、选区、父节点或整牌。 */
    public enum Reference { AUTO, PRIMARY, SELECTION, PARENT, BOARD }
    private final SignDraft draft;
    /** 使用当前草稿，不缓存会因撤销或排序而失效的图层对象。 */
    public SignLayout(SignDraft draft){this.draft=draft;}
    /** 返回可独立排版的单元数，供 UI 禁用不能形成间隔的父子整组选区。 */
    public int unitCount(){return units().size();}
    /** 根据选区形成排版单元；仅选一个组合时排其成员，混选时保持各组合；父子始终合并，锁定成员固定整个单元。 */
    private List<Set<Integer>> units(){
        var result=new ArrayList<Set<Integer>>();
        boolean preserveGroups=draft.selected.stream().map(i->SignHierarchy.field(draft.layers().get(i).getAsJsonObject(),"group")).distinct().count()>1;
        for(int index:draft.selected){var unit=SignHierarchy.descendants(draft.layers(),List.of(index));String group=SignHierarchy.field(draft.layers().get(index).getAsJsonObject(),"group");
            if(preserveGroups&&!group.isEmpty())for(int other:draft.selected)if(group.equals(SignHierarchy.field(draft.layers().get(other).getAsJsonObject(),"group")))unit.addAll(SignHierarchy.descendants(draft.layers(),List.of(other)));
            for(var existing:new ArrayList<>(result))if(!Collections.disjoint(unit,existing)){unit.addAll(existing);result.remove(existing);}result.add(unit);
        }
        return result;
    }
    /** 旋转后的轴向包围盒，包含父节点后代；槽位 0/1/2 分别表示起边、中心、末边。 */
    public static double[] bounds(JsonArray layers,Collection<Integer> indices){
        double[] b={Double.POSITIVE_INFINITY,Double.POSITIVE_INFINITY,Double.NEGATIVE_INFINITY,Double.NEGATIVE_INFINITY};
        for(int index:indices){var l=layers.get(index).getAsJsonObject();double a=Math.toRadians(l.get("rotation").getAsDouble()),w=l.get("width").getAsDouble()/2,h=l.get("height").getAsDouble()/2;
            double ex=Math.abs(w*Math.cos(a))+Math.abs(h*Math.sin(a)),ey=Math.abs(w*Math.sin(a))+Math.abs(h*Math.cos(a)),x=l.get("x").getAsDouble(),y=l.get("y").getAsDouble();
            b[0]=Math.min(b[0],x-ex);b[1]=Math.min(b[1],y-ey);b[2]=Math.max(b[2],x+ex);b[3]=Math.max(b[3],y+ey);}
        return indices.isEmpty()?new double[]{0,0,0,0}:b;
    }
    /** 读取单元的指定对齐边或中心；axis 为 0 时水平，为 1 时垂直。 */
    private static double anchor(double[] b,int axis,int slot){return slot==0?b[axis]:slot==1?(b[axis]+b[axis+2])/2:b[axis+2];}
    /** 锁定层不被自动排版间接移动。 */
    private boolean locked(Set<Integer> unit){return unit.stream().anyMatch(i->draft.layers().get(i).getAsJsonObject().get("locked").getAsBoolean());}
    /** 相对主选对象、选区、父对象或牌面对齐；自动模式多选用主选、单选用父节点或牌面，主选参考保持原位。 */
    public void align(int slot,boolean vertical,Reference reference){
        if(draft.selected.isEmpty())return;int axis=vertical?1:0,primary=draft.selected.iterator().next();var units=units();
        if(reference==Reference.AUTO)reference=draft.selected.size()>1?Reference.PRIMARY:SignHierarchy.parent(draft.layers(),primary)>=0?Reference.PARENT:Reference.BOARD;
        var main=units.stream().filter(unit->unit.contains(primary)).findFirst().orElseThrow();double[] target;
        if(reference==Reference.BOARD)target=new double[]{0,0,draft.scene.get("width").getAsDouble(),draft.scene.get("height").getAsDouble()};
        else if(reference==Reference.PARENT)target=null;
        else if(reference==Reference.PRIMARY)target=bounds(draft.layers(),main);
        else target=bounds(draft.layers(),draft.affected());
        var deltas=new LinkedHashMap<Set<Integer>,Double>();
        for(var unit:units)if(!locked(unit)&&!(reference==Reference.PRIMARY&&unit==main)){
            if(reference==Reference.PARENT){int parent=SignHierarchy.parent(draft.layers(),unit.iterator().next());if(parent<0)continue;target=bounds(draft.layers(),List.of(parent));}
            var source=reference==Reference.PARENT?bounds(draft.layers(),List.of(unit.iterator().next())):bounds(draft.layers(),unit);
            deltas.put(unit,anchor(target,axis,slot)-anchor(source,axis,slot));
        }
        apply(deltas,axis);
    }
    /** 水平或垂直统一空隙；自动模式固定两端，指定模式固定首项。尺寸不同或旋转时仍按边界空隙计算；空间不足拒绝重叠。 */
    public void distribute(boolean vertical,Double requestedGap){
        int axis=vertical?1:0;var units=units();if(units.size()<(requestedGap==null?3:2))return;
        if(units.stream().anyMatch(this::locked))throw SignScene.invalid();
        units.sort(Comparator.comparingDouble(unit->bounds(draft.layers(),unit)[axis]));
        var first=bounds(draft.layers(),units.get(0));double extent=0;
        for(var unit:units){var b=bounds(draft.layers(),unit);extent+=b[axis+2]-b[axis];}
        double gap=requestedGap==null?(bounds(draft.layers(),units.get(units.size()-1))[axis+2]-first[axis]-extent)/(units.size()-1):requestedGap;
        if(!Double.isFinite(gap)||gap<0||gap>16384)throw SignScene.invalid();
        var deltas=new LinkedHashMap<Set<Integer>,Double>();double cursor=first[axis];
        for(int i=0;i<units.size();i++){var unit=units.get(i);var b=bounds(draft.layers(),unit);double delta=cursor-b[axis];if(i>0&&(requestedGap!=null||i<units.size()-1))deltas.put(unit,delta);cursor+=b[axis+2]-b[axis]+gap;}
        apply(deltas,axis);
    }
    /** 先在深副本中完成全部位移并校验同步预算；失败不污染草稿，成功才写入统一历史。 */
    private void apply(Map<Set<Integer>,Double> deltas,int axis){
        if(deltas.values().stream().allMatch(delta->Math.abs(delta)<1e-8))return;var result=draft.scene.deepCopy();
        for(var entry:deltas.entrySet())for(int index:entry.getKey()){var l=result.getAsJsonArray("layers").get(index).getAsJsonObject();String key=axis==0?"x":"y";l.addProperty(key,l.get(key).getAsDouble()+entry.getValue());}
        SignScene.checked(result);draft.edit(()->draft.scene=result);
    }
}
