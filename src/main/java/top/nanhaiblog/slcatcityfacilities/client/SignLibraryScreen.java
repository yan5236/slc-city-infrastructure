package top.nanhaiblog.slcatcityfacilities.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import top.nanhaiblog.slcatcityfacilities.client.ui.*;
import top.nanhaiblog.slcatcityfacilities.roadsign.*;
import java.util.*;
import com.google.gson.JsonObject;

/** 模板与素材共用可搜索列表；选择后先预览，再明确插入或套用独立副本。 */
final class SignLibraryScreen extends ModernScreen {
    private final SignScreen parent;
    private final boolean templates;
    private boolean personal;
    private int assetPage;
    private String query="";
    private int selected=-1,scroll;
    private List<SignTemplates.Entry> entries=List.of();
    private List<Map.Entry<String,JsonObject>> symbols=List.of();
    private List<String> shapes=List.of();
    private JsonObject preview;
    private String previewBoard="blue_rectangle";
    /** 返回编辑器时继续使用同一个草稿和会话。 */
    SignLibraryScreen(SignScreen parent,boolean templates){super(SignScreen.tr(templates?"templates":"assets"),parent.session);this.parent=parent;this.templates=templates;}
    /** 复用现有列表、输入框与底栏，资源详情在右侧实时预览。 */
    @Override protected void init(){
        super.init();int listWidth=Math.max(140,panelWidth/2-12);
        field(query,left+10,top+32,listWidth,80,value->{query=value;selected=-1;scroll=0;filter();});
        if(templates)addRenderableWidget(new TabBar(left+panelWidth/2+4,top+32,panelWidth/2-14,20,List.of(SignScreen.tr("builtin"),SignScreen.tr("personal")),personal?1:0,index->{personal=index==1;selected=-1;scroll=0;filter();rebuildWidgets();}));
        else addRenderableWidget(new TabBar(left+panelWidth/2+4,top+32,panelWidth/2-14,20,List.of(SignScreen.tr("symbols"),SignScreen.tr("boards"),SignScreen.tr("shapes")),assetPage,index->{assetPage=index;selected=-1;scroll=0;filter();rebuildWidgets();}));
        filter();addRenderableWidget(new RowList(left+10,top+58,listWidth,Math.max(40,footer-top-68),()->templates?entries.size():assetPage==2?shapes.size():symbols.size(),i->templates?entries.get(i).name():assetPage==2?SignScreen.tr(shapes.get(i)).getString():assetName(symbols.get(i)),i->i==selected,this::select,scroll,value->scroll=value));
        button(SignScreen.tr(templates?"apply_template":"insert"),left+10,footer,templates?88:140,true,this::apply);
        if(templates)button(SignScreen.tr("insert_group"),left+104,footer,90,false,this::insert);
        button(Component.translatable("gui.back"),left+panelWidth-100,footer,90,false,this::onClose);
    }
    /** 搜索只过滤当前来源，不把文件名作为用户可控资源路径。 */
    private void filter(){
        String search=query.toLowerCase(Locale.ROOT);preview=null;
        if(templates){try{entries=(personal?SignTemplates.personal():SignTemplates.builtin()).stream().filter(e->e.name().toLowerCase(Locale.ROOT).contains(search)).toList();}
            catch(java.io.IOException|RuntimeException invalid){session.error="error.slcatcityfacilities.sign_template";entries=List.of();}}
        else if(assetPage==2)shapes=SignScene.SHAPES.stream().filter(id->(id+SignScreen.tr(id).getString()).toLowerCase(Locale.ROOT).contains(search)).toList();
        else symbols=(assetPage==1?SignCatalog.BOARDS:SignCatalog.SYMBOLS).entrySet().stream().filter(e->assetPage!=1||!e.getValue().get("kind").getAsString().equals("tile"))
                .filter(e->(e.getKey()+assetName(e)+(e.getValue().has("category")?e.getValue().get("category").getAsString():"")).toLowerCase(Locale.ROOT).contains(search)).toList();
    }
    /** 早期底板目录缺少名称，常用底板使用本地化标签，其余沿用制作目录名称。 */
    private String assetName(Map.Entry<String,JsonObject> entry){return entry.getValue().has("name")?entry.getValue().get("name").getAsString():SignScreen.tr("board_"+entry.getKey()).getString();}
    /** 使用实际图层合成预览，不用不再可编辑的成品缩略图替代模板源。 */
    private void select(int index){selected=index;if(templates){preview=entries.get(index).scene();previewBoard=parent.board;}else{preview=SignScene.blank(512,512);preview.getAsJsonArray("layers").add(assetPage==2?SignScene.shape(shapes.get(index),256,256,420,420):SignScene.layer(assetPage==1?"board":"symbol",symbols.get(index).getKey(),256,256,420,assetPage==1&&symbols.get(index).getKey().endsWith("_rectangle")?210:420));previewBoard="blue_rectangle";}}
    /** 套用前整份复制并适配当前画布；修改进入同一个撤销历史。 */
    private void apply(){if(selected<0)return;parent.guard(()->{if(templates){var copy=SignScene.fit(entries.get(selected).scene(),parent.draft.scene.get("width").getAsDouble(),parent.draft.scene.get("height").getAsDouble());parent.draft.edit(()->{parent.draft.scene=copy;parent.draft.selected.clear();});}else if(assetPage==2)parent.add("shape",shapes.get(selected));else parent.add(assetPage==1?"board":"symbol",symbols.get(selected).getKey());minecraft.setScreen(parent);});}
    /** 完整模板作为新组合叠加，可用于在白牌中放禁停、在蓝牌中放绿底文字，不替换已有内容。 */
    private void insert(){if(selected<0)return;parent.guard(()->{parent.draft.insert(entries.get(selected).scene());minecraft.setScreen(parent);});}
    /** 列表右侧按比例展示实际选中素材，保持 PNG 透明边缘与图层颜色。 */
    @Override public void render(GuiGraphics g,int x,int y,float tick){super.render(g,x,y,tick);if(preview==null)return;int space=panelWidth/2-24,h=footer-top-86;double ratio=preview.get("width").getAsDouble()/preview.get("height").getAsDouble();int w=Math.min(space,(int)(h*ratio));h=(int)(w/ratio);SignCanvas.blit(g,SignTextures.get(preview,previewBoard),left+panelWidth/2+12,top+66,w,h);}
    /** 返回主编辑器保留草稿，不发送会话退出请求。 */
    @Override public void onClose(){minecraft.setScreen(parent);}
}
