package top.nanhaiblog.slcatcityfacilities.client;

import static top.nanhaiblog.slcatcityfacilities.client.SignScreen.tr;
import com.google.gson.JsonObject;
import top.nanhaiblog.slcatcityfacilities.client.ui.*;
import top.nanhaiblog.slcatcityfacilities.roadsign.SignDraft;

/** 道路标志图层面板：多选图层列表与两行图标工具；所有修改经 SignDraft 进入同一撤销历史。 */
final class SignLayerPanel implements LayerList.Model {
    private final SignScreen page;
    private final SignDraft draft;
    /** 面板随页面重建创建，不保存选择状态，选择始终以草稿为准。 */
    SignLayerPanel(SignScreen page){this.page=page;this.draft=page.draft;}
    /** 复用页面中的列表以保留光标和范围锚点，重建只更新视口尺寸及工具启用状态；模型始终读取同一草稿。 */
    void build(int y){
        int toolHeight=Theme.CONTROL_HEIGHT,listBottom=page.contentBottom-2*(toolHeight+3);
        if(page.layerList==null)page.layerList=new LayerList(page.rightX,y,page.rightWidth,listBottom-y-2,this,page.layerScroll,value->page.layerScroll=value);
        page.layerList.setX(page.rightX);page.layerList.setY(y);page.layerList.setWidth(page.rightWidth);page.layerList.setViewportHeight(listBottom-y-2);
        page.widget(page.layerList);
        int x=page.rightX,w=(page.rightWidth-3*3)/4,row=listBottom+1;
        boolean single=draft.selected.size()==1,any=!draft.selected.isEmpty();
        tool("up",Icons.UP,x,row,w,single,()->{draft.reorder(1);page.rebuild();});
        tool("down",Icons.DOWN,x+(w+3),row,w,single,()->{draft.reorder(-1);page.rebuild();});
        tool("copy",Icons.COPY,x+2*(w+3),row,w,any,()->page.guard(()->{draft.duplicate();page.rebuild();}));
        tool("delete",Icons.TRASH,x+3*(w+3),row,w,any,()->{draft.delete();page.rebuild();});
        row+=toolHeight+3;w=(page.rightWidth-4*3)/5;
        var active=draft.active();
        tool("visible",active!=null&&!active.get("visible").getAsBoolean()?Icons.EYE_OFF:Icons.EYE,x,row,w,any,()->toggleSelected("visible"));
        tool("lock",active!=null&&active.get("locked").getAsBoolean()?Icons.LOCK:Icons.UNLOCK,x+(w+3),row,w,any,()->toggleSelected("locked"));
        tool("group",Icons.GROUP,x+2*(w+3),row,w,draft.selected.size()>1,()->{draft.group(true);page.rebuild();});
        tool("ungroup",Icons.UNGROUP,x+3*(w+3),row,w,any,()->{draft.group(false);page.rebuild();});
        tool("all",Icons.SELECT_ALL,x+4*(w+3),row,w,true,()->{draft.selected.clear();for(int i=0;i<draft.layers().size();i++)if(!layer(i).get("locked").getAsBoolean())draft.selected.add(i);page.rebuild();});
    }
    /** 图标工具；无可操作对象时禁用而不是隐藏，位置保持稳定。 */
    private void tool(String key,Icon icon,int x,int y,int w,boolean enabled,Runnable action){
        page.widget(new ToolbarButton(x,y,w,Theme.CONTROL_HEIGHT,tr(key),icon,action)).active=enabled;
    }
    /** 多选时以主选对象的当前值为基准统一切换，显隐与锁定都不删除任何对象。 */
    private void toggleSelected(String key){
        var l=draft.active();if(l==null)return;boolean next=!l.get(key).getAsBoolean();
        draft.edit(()->{for(int index:draft.selected)layer(index).addProperty(key,next);});page.rebuild();
    }
    /** 列表行号自上而下对应绘制顺序的倒序，最上层显示在第一行。 */
    private int index(int row){return draft.layers().size()-1-row;}
    /** 按草稿下标读取图层对象。 */
    private JsonObject layer(int index){return draft.layers().get(index).getAsJsonObject();}
    @Override public int count(){return draft.layers().size();}
    @Override public String name(int row){return SignScreen.layerName(layer(index(row)));}
    @Override public Icon icon(int row){return SignScreen.layerIcon(layer(index(row)));}
    @Override public boolean visible(int row){return layer(index(row)).get("visible").getAsBoolean();}
    @Override public boolean locked(int row){return layer(index(row)).get("locked").getAsBoolean();}
    @Override public String group(int row){return layer(index(row)).get("group").getAsString();}
    @Override public boolean selected(int row){return draft.selected.contains(index(row));}
    /** 普通单击单选、Ctrl 增减、Shift 以原锚点连续选择；刷新工具后恢复列表焦点，允许继续键盘操作。 */
    @Override public void select(int row,int anchor,int modifiers){
        if((modifiers&ScrollView.SHIFT)!=0&&anchor>=0&&anchor<count()){
            draft.selected.clear();
            for(int r=Math.min(anchor,row);r<=Math.max(anchor,row);r++)if(!draft.selected.contains(index(r)))draft.select(index(r),true);
        }else draft.select(index(row),(modifiers&ScrollView.CONTROL)!=0);
        page.rebuild();
        page.setFocused(page.layerList);page.layerList.setFocused(true);
    }
    /** 行内显隐开关只改该行，进入撤销历史。 */
    @Override public void toggleVisible(int row){var l=layer(index(row));draft.edit(()->l.addProperty("visible",!l.get("visible").getAsBoolean()));page.rebuild();}
    /** 行内锁定开关只改该行，锁定后画布不再拾取该层。 */
    @Override public void toggleLocked(int row){var l=layer(index(row));draft.edit(()->l.addProperty("locked",!l.get("locked").getAsBoolean()));page.rebuild();}
}
