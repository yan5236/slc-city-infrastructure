package top.nanhaiblog.slcatcityfacilities.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import top.nanhaiblog.slcatcityfacilities.client.ui.*;
import top.nanhaiblog.slcatcityfacilities.roadsign.*;
import java.util.*;
import com.google.gson.JsonObject;

/** 模板与素材共用浏览器：可在照片网格与紧凑列表之间切换；选择后右侧大图预览，再明确插入或套用独立副本。 */
final class SignLibraryScreen extends ModernScreen {
    /** 视图模式跨页面保留，玩家切换一次后在模板与素材库中一致生效。 */
    private static boolean gridView=true;
    private final SignScreen parent;
    private final boolean templates;
    private boolean personal;
    private int assetPage;
    private String query="";
    private int selected=-1,scroll;
    private ScrollView browser;
    private List<SignTemplates.Entry> entries=List.of();
    private List<Map.Entry<String,JsonObject>> symbols=List.of();
    private List<String> shapes=List.of();
    private JsonObject preview;
    private String previewBoard="blue_rectangle";
    private int previewX,previewY,previewW,previewH;
    /** 返回编辑器时继续使用同一个草稿和会话。 */
    SignLibraryScreen(SignScreen parent,boolean templates){super(SignScreen.tr(templates?"templates":"assets"),parent.session);this.parent=parent;this.templates=templates;}
    /** 素材库窗口更宽以容纳网格与预览。 */
    @Override protected int preferredWidth(){return 640;}
    /** 网格需要更多纵向空间。 */
    @Override protected int preferredHeight(){return 380;}
    /** 页眉图标区分模板库与素材库。 */
    @Override protected Icon icon(){return templates?Icons.TEMPLATE:Icons.IMAGE;}
    /** 顶部为来源页签、搜索与视图切换；搜索重置当前浏览控件而不重建输入框，切换视图和缩放保留选中预览。 */
    @Override protected void init(){
        super.init();
        int previewWidth=Math.max(96,Math.min(200,bodyWidth*3/10)),browserWidth=bodyWidth-previewWidth-8;
        int y=bodyTop;
        List<Component> labels=templates?List.of(SignScreen.tr("builtin"),SignScreen.tr("personal")):List.of(SignScreen.tr("symbols"),SignScreen.tr("boards"),SignScreen.tr("shapes"));
        List<Icon> icons=templates?List.of(Icons.STAR,Icons.USER):List.of(Icons.IMAGE,Icons.BOARD,Icons.SHAPES);
        addRenderableWidget(new TabBar(bodyLeft,y,bodyWidth,Theme.CONTROL_HEIGHT,labels,icons,templates?(personal?1:0):assetPage,index->{
            if(templates)personal=index==1;else assetPage=index;selected=-1;scroll=0;filter();rebuildWidgets();}));
        y+=Theme.CONTROL_HEIGHT+6;
        var search=field(query,bodyLeft,y,browserWidth-48,80,value->{query=value;selected=-1;scroll=0;filter();if(browser!=null)browser.resetView();});
        search.setHint(Component.translatable("gui.slcatcityfacilities.sign_search"));
        addRenderableWidget(new ToolbarButton(bodyLeft+browserWidth-44,y,20,Theme.CONTROL_HEIGHT,Component.translatable("gui.slcatcityfacilities.sign_view_grid"),Icons.GRID,()->{gridView=true;rebuildWidgets();})).toggled(gridView);
        addRenderableWidget(new ToolbarButton(bodyLeft+browserWidth-20,y,20,Theme.CONTROL_HEIGHT,Component.translatable("gui.slcatcityfacilities.sign_view_list"),Icons.LIST,()->{gridView=false;rebuildWidgets();})).toggled(!gridView);
        y+=Theme.CONTROL_HEIGHT+6;
        filter();
        int listHeight=bodyTop+bodyHeight-y;
        if(gridView)browser=addRenderableWidget(new ThumbnailGrid(bodyLeft,y,browserWidth,listHeight,Math.max(52,Math.min(72,browserWidth/5)),this::count,this::label,i->i==selected,this::select,i->{select(i);apply();},this::paintThumbnail,scroll,value->scroll=value));
        else browser=addRenderableWidget(new RowList(bodyLeft,y,browserWidth,listHeight,this::count,this::label,i->i==selected,this::select,scroll,value->scroll=value));
        previewX=bodyLeft+browserWidth+8;previewY=bodyTop+Theme.CONTROL_HEIGHT+6;previewW=previewWidth;previewH=bodyTop+bodyHeight-previewY;
        footerRight(Component.translatable("gui.back"),Icons.CHEVRON_LEFT,FlatButton.Style.SECONDARY,this::onClose);
        enabledWhen(footerRight(SignScreen.tr(templates?"apply_template":"insert"),templates?Icons.TEMPLATE:Icons.INSERT,FlatButton.Style.PRIMARY,this::apply),()->selected>=0);
        if(templates)enabledWhen(footerRight(SignScreen.tr("insert_group"),Icons.GROUP,FlatButton.Style.SECONDARY,this::insert),()->selected>=0);
    }
    /** 当前来源的条目数。 */
    private int count(){return templates?entries.size():assetPage==2?shapes.size():symbols.size();}
    /** 条目显示名称。 */
    private String label(int i){return templates?entries.get(i).name():assetPage==2?SignScreen.tr(shapes.get(i)).getString():assetName(symbols.get(i));}
    /** 搜索只过滤当前来源；重建时恢复仍有效的选中预览，结果为空或选中项失效时禁用插入。 */
    private void filter(){
        String search=query.toLowerCase(Locale.ROOT);preview=null;
        if(templates){try{entries=(personal?SignTemplates.personal():SignTemplates.builtin()).stream().filter(e->e.name().toLowerCase(Locale.ROOT).contains(search)).toList();}
            catch(java.io.IOException|RuntimeException invalid){session.error="error.slcatcityfacilities.sign_template";entries=List.of();}}
        else if(assetPage==2)shapes=SignScene.SHAPES.stream().filter(id->(id+SignScreen.tr(id).getString()).toLowerCase(Locale.ROOT).contains(search)).toList();
        else symbols=(assetPage==1?SignCatalog.BOARDS:SignCatalog.SYMBOLS).entrySet().stream().filter(e->assetPage!=1||!e.getValue().get("kind").getAsString().equals("tile"))
                .filter(e->(e.getKey()+assetName(e)+(e.getValue().has("category")?e.getValue().get("category").getAsString():"")).toLowerCase(Locale.ROOT).contains(search)).toList();
        if(selected>=count())selected=-1;
        if(selected>=0)select(selected);
    }
    /** 早期底板目录缺少名称，常用底板使用本地化标签，其余沿用制作目录名称。 */
    private String assetName(Map.Entry<String,JsonObject> entry){return entry.getValue().has("name")?entry.getValue().get("name").getAsString():SignScreen.tr("board_"+entry.getKey()).getString();}
    /** 构造第 index 项的单独预览文档：模板用完整版面，素材放在透明方形画布中央。 */
    private JsonObject sceneOf(int index){
        if(templates)return entries.get(index).scene();
        var scene=SignScene.blank(512,512);
        scene.getAsJsonArray("layers").add(assetPage==2?SignScene.shape(shapes.get(index),256,256,420,420):SignScene.layer(assetPage==1?"board":"symbol",symbols.get(index).getKey(),256,256,420,assetPage==1&&symbols.get(index).getKey().endsWith("_rectangle")?210:420));
        return scene;
    }
    /** 预览所用底板：模板沿用当前牌面；白色图标放在蓝底上以便辨认，底板与形状保持透明。 */
    private String boardOf(){return templates?parent.board:assetPage==0?"blue_rectangle":"";}
    /** 使用实际图层合成预览，不用不再可编辑的成品缩略图替代模板源。 */
    private void select(int index){selected=index;preview=sceneOf(index);previewBoard=boardOf();}
    /** 网格卡片：按比例居中绘制合成缩略图，尚未生成时显示占位图标。 */
    private void paintThumbnail(GuiGraphics g,int index,int x,int y,int w,int h){
        var scene=sceneOf(index);var texture=SignTextures.thumbnail(scene,boardOf());
        if(texture==null){Theme.iconCentered(g,icon(),x,y,w,h,Theme.FAINT);return;}
        fit(g,texture,scene,x,y,w,h);
    }
    /** 保持宽高比在矩形内居中绘制纹理。 */
    private static void fit(GuiGraphics g,net.minecraft.resources.Identifier texture,JsonObject scene,int x,int y,int w,int h){
        double ratio=scene.get("width").getAsDouble()/scene.get("height").getAsDouble();
        int dw=Math.min(w,(int)(h*ratio)),dh=Math.max(1,(int)(dw/ratio));
        Theme.texture(g,texture,x+(w-dw)/2,y+(h-dh)/2,Math.max(1,dw),dh);
    }
    /** 套用前整份复制并适配当前画布；修改进入同一个撤销历史。 */
    private void apply(){if(selected<0)return;parent.guard(()->{if(templates){var copy=SignScene.fit(entries.get(selected).scene(),parent.draft.scene.get("width").getAsDouble(),parent.draft.scene.get("height").getAsDouble());parent.draft.edit(()->{parent.draft.scene=copy;parent.draft.selected.clear();});}else if(assetPage==2)parent.add("shape",shapes.get(selected));else parent.add(assetPage==1?"board":"symbol",symbols.get(selected).getKey());minecraft.setScreen(parent);});}
    /** 完整模板作为新组合叠加，可用于在白牌中放禁停、在蓝牌中放绿底文字，不替换已有内容。 */
    private void insert(){if(selected<0)return;parent.guard(()->{parent.draft.insert(entries.get(selected).scene());minecraft.setScreen(parent);});}
    /** 预览面板：大图在上，名称与尺寸在下；未选择时显示提示。 */
    @Override public void render(GuiGraphics g,int x,int y,float tick){
        SignTextures.beginThumbnails();
        super.render(g,x,y,tick);
        Theme.soft(g,previewX,previewY,previewW,previewH,0xFF181D24);Theme.outline(g,previewX,previewY,previewW,previewH,Theme.BORDER);
        int image=Math.min(previewW-16,previewH-44);
        if(preview==null){
            Theme.iconCentered(g,icon(),previewX,previewY,previewW,image+16,Theme.FAINT);
            g.drawCenteredString(font,Theme.elide(font,Component.translatable("gui.slcatcityfacilities.sign_pick_hint").getString(),previewW-12),previewX+previewW/2,previewY+image/2+18,Theme.MUTED);
            return;
        }
        Theme.checker(g,previewX+8,previewY+8,previewW-16,image);
        fit(g,SignTextures.get(preview,previewBoard),preview,previewX+10,previewY+10,previewW-20,image-4);
        g.drawString(font,Theme.elide(font,label(selected),previewW-16),previewX+8,previewY+image+14,Theme.TEXT,false);
        String size=SignInspector.format(preview.get("width").getAsDouble())+" × "+SignInspector.format(preview.get("height").getAsDouble())
                +(templates?" · "+preview.getAsJsonArray("layers").size()+" "+SignScreen.tr("layers").getString():"");
        g.drawString(font,Theme.elide(font,size,previewW-16),previewX+8,previewY+image+26,Theme.MUTED,false);
    }
    /** 返回主编辑器保留草稿，不发送会话退出请求。 */
    @Override public void onClose(){minecraft.setScreen(parent);}
}
