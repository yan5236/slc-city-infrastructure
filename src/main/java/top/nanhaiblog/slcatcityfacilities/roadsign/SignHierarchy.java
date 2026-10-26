package top.nanhaiblog.slcatcityfacilities.roadsign;

import com.google.gson.*;
import java.util.*;

/** 父子关系只保存稳定身份，几何仍为牌面绝对坐标；旧版面与共同栅格化路径无需转换。 */
public final class SignHierarchy {
    /** 纯数据工具不持有世界或客户端状态。 */
    private SignHierarchy(){}
    /** 可选关系字段缺省为空，旧存档无须补写身份。 */
    public static String field(JsonObject layer,String key){return layer.has(key)?layer.get(key).getAsString():"";}
    /** 按稳定身份寻找父节点下标；根节点返回 -1，不受图层排序影响。 */
    public static int parent(JsonArray layers,int index){
        String id=field(layers.get(index).getAsJsonObject(),"parent");if(id.isEmpty())return -1;
        for(int i=0;i<layers.size();i++)if(id.equals(field(layers.get(i).getAsJsonObject(),"id")))return i;
        return -1;
    }
    /** 服务端与客户端共同拒绝重复身份、悬空父节点及循环；可选字段仍使用协议字符串约束。 */
    public static void validate(JsonArray layers){
        var ids=new HashSet<String>();
        for(var item:layers){var l=item.getAsJsonObject();
            for(String key:List.of("id","parent"))if(l.has(key))SignScene.string(l,key,40);
            String id=field(l,"id");if(!id.isEmpty()&&!ids.add(id))throw SignScene.invalid();
        }
        for(int i=0;i<layers.size();i++){
            var seen=new HashSet<Integer>();int cursor=i;
            while(cursor>=0){if(!seen.add(cursor))throw SignScene.invalid();var l=layers.get(cursor).getAsJsonObject();
                String id=field(l,"parent");if(!id.isEmpty()&&!ids.contains(id))throw SignScene.invalid();cursor=parent(layers,cursor);}
        }
    }
    /** 返回所给节点及全部后代，每个下标至多出现一次，供父节点手势、复制与布局共同使用。 */
    public static Set<Integer> descendants(JsonArray layers,Collection<Integer> roots){
        var result=new LinkedHashSet<Integer>(roots);boolean added;
        do{added=false;for(int i=0;i<layers.size();i++)if(!result.contains(i)&&result.contains(parent(layers,i))){result.add(i);added=true;}}while(added);
        return result;
    }
    /** 图层列表按父节点在前、子节点缩进排列；同级仍沿用从前景到背景的绘制顺序。 */
    public static List<Integer> order(JsonArray layers){var result=new ArrayList<Integer>();append(layers,-1,result);return result;}
    /** 有界的已验证层级递归，不改变实际绘制数组。 */
    private static void append(JsonArray layers,int root,List<Integer> result){for(int i=layers.size()-1;i>=0;i--)if(parent(layers,i)==root){result.add(i);append(layers,i,result);}}
    /** 返回层级深度，供列表显示关系而不改变绘制顺序。 */
    public static int depth(JsonArray layers,int index){int depth=0;while((index=parent(layers,index))>=0)depth++;return depth;}
    /** 复制节点时重新分配身份；内部关系指向副本，未复制的外部父节点解除，避免副本跟随原件。 */
    public static void remap(JsonArray copies){
        var ids=new HashMap<String,String>();for(var item:copies){String id=field(item.getAsJsonObject(),"id");if(!id.isEmpty())ids.put(id,UUID.randomUUID().toString());}
        for(var item:copies){var l=item.getAsJsonObject();String id=field(l,"id"),parent=field(l,"parent");
            if(!id.isEmpty())l.addProperty("id",ids.get(id));if(!parent.isEmpty()){if(ids.containsKey(parent))l.addProperty("parent",ids.get(parent));else l.remove("parent");}}
    }
}
