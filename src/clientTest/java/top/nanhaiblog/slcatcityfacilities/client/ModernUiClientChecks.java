package top.nanhaiblog.slcatcityfacilities.client;

import java.util.Set;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
import top.nanhaiblog.slcatcityfacilities.client.ui.*;
import top.nanhaiblog.slcatcityfacilities.roadsign.SignScene;

/** 现代界面的实际控件事件回归：搜索后的键盘选择、预览恢复和跨刷新连续多选。 */
public final class ModernUiClientChecks {
    /** 客户端断言入口无需实例。 */
    private ModernUiClientChecks() {}
    /** 使用独立标牌夹具，所有操作只改本地草稿，不发送保存或删除请求。 */
    static void verify(SignScreen page) throws Exception {
        library(page);
        layers(page);
        System.out.println("PASS modern UI: filtered keyboard selection, empty results, retained previews and native Shift/Ctrl layer selection");
    }
    /** 光标移动到后排后缩小搜索结果，回车仍选中正确素材；切换列表与缩放保持预览，空结果不激活。 */
    private static void library(SignScreen parent) throws Exception {
        var mode=SignLibraryScreen.class.getDeclaredField("gridView");mode.setAccessible(true);boolean old=mode.getBoolean(null);
        try {
            mode.setBoolean(null,true);
            var page=new SignLibraryScreen(parent,false);set(page,"assetPage",1);page.init(320,240);
            var grid=(ThumbnailGrid)page.children().stream().filter(ThumbnailGrid.class::isInstance).findFirst().orElseThrow();
            grid.setFocused(true);for(int i=0;i<4;i++)key(grid,264,0);
            var search=(EditBox)page.children().stream().filter(EditBox.class::isInstance).findFirst().orElseThrow();
            page.setFocused(search);search.setValue("green_rectangle");
            if(page.getFocused()!=search)throw new AssertionError("Filtering must retain the search input focus");
            grid.setFocused(true);key(grid,257,0);
            var preview=(com.google.gson.JsonObject)read(page,"preview");
            if(!Integer.valueOf(0).equals(read(page,"selected"))||preview==null||!preview.getAsJsonArray("layers").get(0).getAsJsonObject().get("asset").getAsString().equals("green_rectangle"))
                throw new AssertionError("Filtered Enter must select the remaining green board");
            var button=page.children().stream().filter(ToolbarButton.class::isInstance).map(ToolbarButton.class::cast)
                    .filter(w->w.getMessage().equals(SignScreen.tr("view_list"))).findFirst().orElseThrow();
            button.onPress(null);page.init(480,255);
            if(!preview.equals(read(page,"preview")))throw new AssertionError("View switching and resizing must preserve the selected preview");
            search=(EditBox)page.children().stream().filter(EditBox.class::isInstance).findFirst().orElseThrow();
            search.setValue("no_such_sign_asset");
            var list=(RowList)page.children().stream().filter(RowList.class::isInstance).findFirst().orElseThrow();list.setFocused(true);
            if(key(list,257,0)||read(page,"preview")!=null||!Integer.valueOf(-1).equals(read(page,"selected")))
                throw new AssertionError("Empty results must clear the preview and ignore Enter");
            search.setValue("green_rectangle");key(list,257,0);
            if(!Integer.valueOf(0).equals(read(page,"selected")))throw new AssertionError("List search must restart keyboard selection at the first result");
        } finally { mode.setBoolean(null,old); }
    }
    /** 用屏幕原生点击与键盘事件连续扩展、缩小和切换选区，刷新工具及调整窗口后锚点仍有效。 */
    private static void layers(SignScreen page) throws Exception {
        page.draft.scene=SignScene.blank(512,512);page.draft.selected.clear();
        for(int i=0;i<6;i++)page.draft.layers().add(SignScene.layer("text","layer "+i,50+i*40,100,30,30));
        set(page,"layersTab",true);page.init(320,240);
        clickRow(page,4,0);clickRow(page,2,ScrollView.SHIFT);clickRow(page,1,ScrollView.SHIFT);
        selected(page,Set.of(1,2,3,4));
        if(page.getFocused()!=page.layerList||!page.layerList.isFocused())throw new AssertionError("Layer selection must preserve native list focus");
        key(page,264,ScrollView.SHIFT);selected(page,Set.of(1,2,3));
        key(page,265,ScrollView.SHIFT);key(page,265,ScrollView.SHIFT);selected(page,Set.of(1,2,3,4,5));
        clickRow(page,3,ScrollView.CONTROL);selected(page,Set.of(1,3,4,5));
        page.init(480,255);clickRow(page,1,ScrollView.SHIFT);selected(page,Set.of(2,3,4));
    }
    /** 检查具体图层身份，防止错误选中同样数量的其他对象仍通过测试。 */
    private static void selected(SignScreen page,Set<Integer> expected) {
        if(!page.draft.selected.equals(expected))throw new AssertionError("Layer selection expected "+expected+" but was "+page.draft.selected);
    }
    /** 将修饰键与行坐标交给屏幕的原生事件分发，覆盖回调中的控件刷新和焦点恢复。 */
    private static void clickRow(SignScreen page,int row,int modifiers) {
        page.mouseClicked(new MouseButtonEvent(page.layerList.getX()+20,page.layerList.getY()+row*LayerList.ROW_HEIGHT+5,new MouseButtonInfo(0,modifiers)),false);
    }
    /** 屏幕与列表共用原生键盘入口，不直接调用受保护的选择算法。 */
    private static boolean key(GuiEventListener listener,int key,int modifiers) {return listener.keyPressed(new KeyEvent(key,0,modifiers));}
    /** 读取夹具选中结果和预览，不向生产界面添加测试专用接口。 */
    private static Object read(Object object,String name)throws Exception{var field=object.getClass().getDeclaredField(name);field.setAccessible(true);return field.get(object);}
    /** 只为夹具指定来源页与图层页，后续选择使用真实控件事件。 */
    private static void set(Object object,String name,Object value)throws Exception{var field=object.getClass().getDeclaredField(name);field.setAccessible(true);field.set(object,value);}
}
