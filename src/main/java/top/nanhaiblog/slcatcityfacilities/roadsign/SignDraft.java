package top.nanhaiblog.slcatcityfacilities.roadsign;

import com.google.gson.*;
import java.util.*;

/** 纯数据编辑草稿；一次鼠标手势只生成一个撤销点，多选与组合共用中心变换。 */
public final class SignDraft {
    public JsonObject scene;
    public final Set<Integer> selected=new LinkedHashSet<>();
    private final Deque<JsonObject> undo=new ArrayDeque<>(),redo=new ArrayDeque<>();
    public long generation;
    /** 首次打开深复制服务器文档，取消与本地操作不会污染快照。 */
    public SignDraft(JsonObject source){scene=SignScene.checked(source);}
    /** 图层按绘制顺序返回，下标越大越靠前。 */
    public JsonArray layers(){return scene.getAsJsonArray("layers");}
    /** 返回主选对象；无选择时调用方显示整牌属性。 */
    public JsonObject active(){return selected.isEmpty()?null:layers().get(selected.iterator().next()).getAsJsonObject();}
    /** 操作开始前记录快照，历史最多五十步，避免长会话无限占用内存。 */
    public void checkpoint(){undo.addLast(scene.deepCopy());while(undo.size()>50)undo.removeFirst();redo.clear();}
    /** 标记可见内容变化，UI 仅在代次变化时更新动态纹理。 */
    public void changed(){generation++;}
    /** 一次性应用可逆修改，用于增删、属性、图层排序与模板。 */
    public void edit(Runnable action){checkpoint();action.run();changed();}
    /** 撤销与重做交换深快照，选择清空以免下标指向其他对象。 */
    public void history(boolean forward){var from=forward?redo:undo;var to=forward?undo:redo;if(from.isEmpty())return;to.addLast(scene.deepCopy());scene=from.removeLast();selected.clear();changed();}
    /** 选中同组对象，追加选择用于多选；锁定图层只能在右侧解锁，画布不拾取。 */
    public void select(int index,boolean append){
        if(!append)selected.clear();if(index<0)return;
        var layer=layers().get(index).getAsJsonObject();String group=layer.get("group").getAsString();
        if(append&&selected.contains(index)){selected.remove(index);return;}
        for(int i=0;i<layers().size();i++)if(i==index||!group.isEmpty()&&layers().get(i).getAsJsonObject().get("group").getAsString().equals(group))selected.add(i);
    }
    /** 逆变换命中最上层可见对象，选择不依赖缩放或旋转后的轴向包围盒。 */
    public int hit(double x,double y){for(int i=layers().size()-1;i>=0;i--){var l=layers().get(i).getAsJsonObject();if(!l.get("visible").getAsBoolean()||l.get("locked").getAsBoolean())continue;
        double a=Math.toRadians(-l.get("rotation").getAsDouble()),dx=x-l.get("x").getAsDouble(),dy=y-l.get("y").getAsDouble();
        if(Math.abs(dx*Math.cos(a)-dy*Math.sin(a))<=l.get("width").getAsDouble()/2&&Math.abs(dx*Math.sin(a)+dy*Math.cos(a))<=l.get("height").getAsDouble()/2)return i;}return -1;}
    /** 返回实际变换范围，父节点的全部后代随动，重复选中的子节点只计算一次。 */
    public Set<Integer> affected(){return SignHierarchy.descendants(layers(),selected);}
    /** 选区范围包括旋转角点及后代，手柄不截断斜放对象。 */
    public double[] bounds(){return SignLayout.bounds(layers(),affected());}
    /** 图层面板可绕过组合选择单个成员，便于保留组合时编辑内部排版；追加时切换该成员。 */
    public void selectIndividual(int index,boolean append){if(!append)selected.clear();if(!selected.add(index)&&append)selected.remove(index);}
    /** 从手势快照计算变换；统一限制整组选区的缩放范围，避免单独截断宽高后改变基础尺寸，锁定层始终不变。 */
    public void transform(JsonObject start,double cx,double cy,double dx,double dy,double scale,double angle){
        double min=0,max=Double.POSITIVE_INFINITY;
        for(int index:affected()){var l=start.getAsJsonArray("layers").get(index).getAsJsonObject();if(l.get("locked").getAsBoolean())continue;
            for(String key:List.of("width","height","scale")){double value=l.has(key)?l.get(key).getAsDouble():1;min=Math.max(min,(key.equals("scale")?.000001:1)/value);max=Math.min(max,16384/value);}}
        scale=Math.max(min,Math.min(max,scale));
        double a=Math.toRadians(angle);for(int index:affected()){var original=start.getAsJsonArray("layers").get(index).getAsJsonObject();if(original.get("locked").getAsBoolean())continue;
            var l=layers().get(index).getAsJsonObject();double x=(original.get("x").getAsDouble()-cx)*scale,y=(original.get("y").getAsDouble()-cy)*scale;
            l.addProperty("x",cx+dx+x*Math.cos(a)-y*Math.sin(a));l.addProperty("y",cy+dy+x*Math.sin(a)+y*Math.cos(a));
            l.addProperty("width",Math.max(1,original.get("width").getAsDouble()*scale));l.addProperty("height",Math.max(1,original.get("height").getAsDouble()*scale));
            l.addProperty("scale",(original.has("scale")?original.get("scale").getAsDouble():1)*scale);
            l.addProperty("rotation",original.get("rotation").getAsDouble()+angle);
        }changed();
    }
    /** 新图层放最上方，保留整体最多 64 层的同步预算。 */
    public void add(JsonObject layer){if(layers().size()>=SignScene.MAX_LAYERS)throw SignScene.invalid();edit(()->{layers().add(layer.deepCopy());selected.clear();selected.add(layers().size()-1);});}
    /** 将完整模板等比缩小并居中插入为新组合，保留当前版面；先校验总层数及字节预算，失败不改变草稿或历史。 */
    public void insert(JsonObject source){
        var copy=SignScene.checked(source);SignHierarchy.remap(copy.getAsJsonArray("layers"));var result=scene.deepCopy();var target=result.getAsJsonArray("layers");
        double w=scene.get("width").getAsDouble(),h=scene.get("height").getAsDouble(),sw=copy.get("width").getAsDouble(),sh=copy.get("height").getAsDouble();
        double factor=Math.min(w*.5/sw,h*.5/sh);String group=UUID.randomUUID().toString();int first=target.size();
        for(var item:copy.getAsJsonArray("layers")){
            var l=item.getAsJsonObject();l.addProperty("x",w/2+(l.get("x").getAsDouble()-sw/2)*factor);l.addProperty("y",h/2+(l.get("y").getAsDouble()-sh/2)*factor);
            for(String key:List.of("width","height"))l.addProperty(key,l.get(key).getAsDouble()*factor);
            l.addProperty("scale",(l.has("scale")?l.get("scale").getAsDouble():1)*factor);l.addProperty("group",group);l.addProperty("locked",false);target.add(l);
        }
        SignScene.checked(result);edit(()->{scene=result;selected.clear();for(int i=first;i<target.size();i++)selected.add(i);});
    }
    /** 删除仅作用于显式选中且未锁定的节点；保留的子节点解除失效父关系，位置不变。 */
    public void delete(){edit(()->{var removed=new HashSet<String>();for(int i:selected){var l=layers().get(i).getAsJsonObject();if(!l.get("locked").getAsBoolean())removed.add(SignHierarchy.field(l,"id"));}
        selected.stream().sorted(Comparator.reverseOrder()).filter(i->!layers().get(i).getAsJsonObject().get("locked").getAsBoolean()).forEach(i->layers().remove(i));
        for(var item:layers()){var l=item.getAsJsonObject();if(removed.contains(SignHierarchy.field(l,"parent")))l.remove("parent");}selected.clear();});}
    /** 复制包含父节点后代并保持绘制顺序，重映射内部身份并解除外部父关系；组与副本均不引用原件。 */
    public void duplicate(){var indices=new ArrayList<>(affected());Collections.sort(indices);if(layers().size()+indices.size()>SignScene.MAX_LAYERS)throw SignScene.invalid();
        var copies=new JsonArray();var groups=new HashMap<String,String>();for(int index:indices){var copy=layers().get(index).getAsJsonObject().deepCopy();copy.addProperty("x",copy.get("x").getAsDouble()+20);copy.addProperty("y",copy.get("y").getAsDouble()+20);
            String group=copy.get("group").getAsString();if(!group.isEmpty())copy.addProperty("group",groups.computeIfAbsent(group,key->UUID.randomUUID().toString()));copies.add(copy);}
        SignHierarchy.remap(copies);var result=scene.deepCopy();for(var copy:copies)result.getAsJsonArray("layers").add(copy);SignScene.checked(result);
        edit(()->{int first=layers().size();scene=result;var next=new LinkedHashSet<Integer>();int offset=0;for(int index:indices){if(selected.contains(index))next.add(first+offset);offset++;}selected.clear();selected.addAll(next);});}
    /** 图层前后移动只改变绘制顺序，不修改内容或名称。 */
    public void reorder(int direction){if(selected.size()!=1)return;int index=selected.iterator().next(),next=index+direction;if(next<0||next>=layers().size())return;edit(()->{var value=layers().get(index);layers().set(index,layers().get(next));layers().set(next,value);selected.clear();selected.add(next);});}
    /** 组合不栅格化内容，解组后每个元素仍独立可编辑。 */
    public void group(boolean combine){edit(()->{String id=combine?UUID.randomUUID().toString():"";for(int index:selected)layers().get(index).getAsJsonObject().addProperty("group",id);});}
    /** 将其余所选节点挂到首选节点，或解除所选节点的父关系；保持绝对位置，循环或锁定修改在写入前拒绝。 */
    public void parent(boolean attach){
        if(selected.isEmpty()||attach&&selected.size()<2)return;var result=scene.deepCopy();var next=result.getAsJsonArray("layers");int first=selected.iterator().next();
        var root=next.get(first).getAsJsonObject();String id=SignHierarchy.field(root,"id");if(attach&&id.isEmpty()){id=UUID.randomUUID().toString();root.addProperty("id",id);}
        for(int index:selected){if(attach&&index==first)continue;var l=next.get(index).getAsJsonObject();if(l.get("locked").getAsBoolean())throw SignScene.invalid();if(attach)l.addProperty("parent",id);else l.remove("parent");}
        SignScene.checked(result);edit(()->scene=result);
    }
}
