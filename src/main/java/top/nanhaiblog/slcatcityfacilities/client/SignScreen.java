package top.nanhaiblog.slcatcityfacilities.client;

import com.google.gson.*;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import top.nanhaiblog.slcatcityfacilities.client.ui.*;
import top.nanhaiblog.slcatcityfacilities.roadsign.*;
import java.util.*;

/** 道路标志工作区：画布占据主体，上方图标工具栏，右侧属性/图层面板可滚动，底栏只保留提交动作。 */
public final class SignScreen extends ModernScreen {
    final SignDraft draft;
    final String board;
    final boolean adjustableSupport;
    private SignCanvas canvas;
    /** 跨工具刷新与窗口缩放复用，保留键盘光标、Shift 范围锚点和滚动状态。 */
    LayerList layerList;
    private TabBar mainTabs,propertyTabs;
    private boolean layersTab;
    int propertyPage,layerScroll,formScroll;
    SignLayout.Reference alignReference=SignLayout.Reference.AUTO;
    boolean fixedGap;
    String gapText="20";
    double yaw,pitch,shiftY,shiftU,supportHeight;
    String templateName="",notice="";
    int rightX,rightWidth,contentBottom;
    final Set<String> invalidInputs=new HashSet<>();
    /** 独立草稿保留模板往返和窗口缩放前的编辑内容。 */
    public SignScreen(EditorSession session){
        super(tr("title"),session);draft=new SignDraft(session.device.getAsJsonObject("scene"));
        board=SignCatalog.board(session.device.get("model").getAsString());
        adjustableSupport=SignCantilever.adjustable(session.device.get("model").getAsString());
        yaw=session.device.get("yaw").getAsDouble();pitch=session.device.get("pitch").getAsDouble();
        shiftY=session.device.has("shiftY")?session.device.get("shiftY").getAsDouble():0;
        shiftU=session.device.has("shiftU")?session.device.get("shiftU").getAsDouble():0;
        supportHeight=session.device.has("supportHeight")?session.device.get("supportHeight").getAsDouble():1;
    }
    /** 标牌文案沿用模组本地化资源。 */
    static Component tr(String key){return Component.translatable("gui.slcatcityfacilities.sign_"+key);}
    /** 页眉图标表示牌面编辑。 */
    @Override protected Icon icon(){return Icons.BOARD;}
    /** 页眉右侧预留撤销与重做按钮。 */
    @Override protected int headerReserve(){return board.isEmpty()?16:60;}
    /** 全屏工作区；最小 320×240 时画布仍保持至少 150 像素高，右侧面板内容超出时按行滚动。 */
    @Override protected void init(){
        super.init();left=top=0;panelWidth=width;panelHeight=height;layoutFrame();
        invalidInputs.clear();
        rightWidth=Math.min(240,Math.max(150,(width-16)*2/5));rightX=width-rightWidth-8;
        contentBottom=height-Theme.FOOTER_HEIGHT-4;
        int toolsY=Theme.HEADER_HEIGHT+4,canvasTop=toolsY+Theme.CONTROL_HEIGHT+4;
        var previous=canvas;
        canvas=addRenderableWidget(new SignCanvas(8,canvasTop,rightX-16,contentBottom-canvasTop,draft,
                board.isEmpty()?"@"+session.device.get("model").getAsString():board,this::rebuildWidgets));
        if(previous!=null)canvas.copyView(previous);
        if(!board.isEmpty()){
            addRenderableWidget(new ToolbarButton(width-30,3,22,Theme.CONTROL_HEIGHT,tr("redo"),Icons.REDO,()->{draft.history(true);rebuildWidgets();}));
            addRenderableWidget(new ToolbarButton(width-54,3,22,Theme.CONTROL_HEIGHT,tr("undo"),Icons.UNDO,()->{draft.history(false);rebuildWidgets();}));
            toolbar(toolsY);
        }else tool("fit",Icons.FIT,rightX-30,toolsY,22,canvas::fit);
        mainTabs=addRenderableWidget(new TabBar(rightX,toolsY,rightWidth,Theme.CONTROL_HEIGHT,List.of(tr("properties"),tr("layers")),List.of(Icons.SLIDERS,Icons.LAYERS),layersTab?1:0,index->{
            layersTab=index==1;formScroll=0;rebuildWidgets();setFocused(mainTabs);mainTabs.setFocused(true);
        }));
        if(layersTab)new SignLayerPanel(this).build(canvasTop);else properties(canvasTop);
        footerRight(Component.translatable("gui.cancel"),Icons.CLOSE,FlatButton.Style.SECONDARY,this::onClose);
        footerRight(tr("save"),Icons.CHECK,FlatButton.Style.PRIMARY,this::save);
    }
    /** 添加对象与库入口集中在画布上方；画布够宽时显示图标加文字，否则只显示图标并以提示说明。 */
    private void toolbar(int y){
        int room=rightX-16,each=(room-6*2-12)/6,wide=each>=56?Math.min(72,each):20;
        int x=8;
        x=tool("text",Icons.TEXT,x,y,wide,()->add("text",tr("sample").getString()));
        x=tool("line",Icons.POLYLINE,x,y,wide,()->add("path",""));
        x=tool("curve",Icons.CURVE,x,y,wide,()->add("curve",""));
        x+=6;
        x=tool("templates",Icons.TEMPLATE,x,y,wide,()->minecraft.setScreen(new SignLibraryScreen(this,true)));
        x=tool("assets",Icons.IMAGE,x,y,wide,()->minecraft.setScreen(new SignLibraryScreen(this,false)));
        tool("fit",Icons.FIT,Math.max(x+6,rightX-8-wide),y,wide,canvas::fit);
    }
    /** 工具按钮使用紧凑原生按钮；返回下一个按钮的横坐标。 */
    private int tool(String key,Icon icon,int x,int y,int w,Runnable action){addRenderableWidget(new ToolbarButton(x,y,w,Theme.CONTROL_HEIGHT,tr(key),icon,action));return x+w+2;}
    /** 子面板修改草稿后重建控件，保留画布视图与滚动位置。 */
    void rebuild(){rebuildWidgets();}
    /** 画布节点编辑模式，供内容页的开关显示。 */
    boolean canvasNodes(){return canvas.nodes;}
    /** 切换画布节点编辑模式。 */
    void toggleNodes(){canvas.nodes=!canvas.nodes;}
    /** 当前字体下文字宽度，供检查器计算标签列。 */
    int textWidth(Component text){return font.width(text);}
    /** 选中对象时显示名称与“变换/内容”子页签，未选中时显示整牌安装参数；表单区可滚动。 */
    private void properties(int y){
        var l=draft.active();var inspector=new SignInspector(this);
        if(l==null){inspector.installation(form(rightX,y+16,rightWidth,contentBottom-y-16,formScroll,v->formScroll=v));return;}
        propertyTabs=addRenderableWidget(new TabBar(rightX,y+16,rightWidth,16,List.of(tr("transform"),tr("content")),propertyPage,index->{
            propertyPage=index;formScroll=0;rebuildWidgets();setFocused(propertyTabs);propertyTabs.setFocused(true);
        }));
        var area=form(rightX,y+38,rightWidth,contentBottom-y-38,formScroll,v->formScroll=v);
        if(propertyPage==0)inspector.transform(area,l);else inspector.content(area,l);
    }
    /** 新图标、底板与基础形状保持独立对象；矩形小底板默认横向，白色主牌上的文字、线条及形状默认用黑色。 */
    void add(String type,String value){guard(()->{
        double w=draft.scene.get("width").getAsDouble(),h=draft.scene.get("height").getAsDouble();
        var layer=type.equals("shape")?SignScene.shape(value,w/2,h/2,Math.min(240,w*.6),Math.min(240,h*.6)):SignScene.layer(type,value,w/2,h/2,Math.min(240,w*.6),Math.min(type.equals("text")?80:240,h*.6));
        if(type.equals("symbol"))layer.addProperty("name",SignCatalog.SYMBOLS.get(value).get("name").getAsString());
        else if(type.equals("board")){
            var entry=SignCatalog.BOARDS.get(value);layer.addProperty("name",entry.has("name")?entry.get("name").getAsString():tr("board_"+value).getString());
            if(value.endsWith("_rectangle"))layer.addProperty("height",layer.get("width").getAsDouble()/2);
        }
        else if(type.equals("path")||type.equals("curve"))layer.addProperty("name",tr(type.equals("path")?"line":"curve").getString());
        else if(type.equals("shape"))layer.addProperty("name",tr(value).getString());
        if(!type.equals("board")&&(board.startsWith("white_")||board.equals("auxiliary_rectangle")))layer.addProperty("color","#111111");
        draft.add(layer);rebuildWidgets();
    });}
    /** 旧模板的默认资源标识显示为素材名称，玩家自行改过的层名保持原样。 */
    static String layerName(JsonObject layer){
        String name=layer.get("name").getAsString();if(!layer.has("asset")||!name.equals(layer.get("asset").getAsString()))return name;
        var source=(layer.get("type").getAsString().equals("symbol")?SignCatalog.SYMBOLS:SignCatalog.BOARDS).get(name);
        return source==null||!source.has("name")?name:source.get("name").getAsString();
    }
    /** 按图层类型选择列表与属性页眉使用的图标，矩形与椭圆均显示填充或描边状态。 */
    static Icon layerIcon(JsonObject layer){
        return switch(layer.get("type").getAsString()){
            case "text"->Icons.TEXT;case "path"->Icons.POLYLINE;case "curve"->Icons.CURVE;case "board"->Icons.BOARD;
            case "rect","ellipse"->layer.get("filled").getAsBoolean()?Icons.FILLED:Icons.OUTLINE;default->Icons.IMAGE;
        };
    }
    /** 页面控件工厂对检查器开放，字段仍由 ModernScreen 统一外观。 */
    net.minecraft.client.gui.components.EditBox textField(String value,int x,int y,int w,int max,java.util.function.Consumer<String> change){return field(value,x,y,w,max,change);}
    /** 页面按钮工厂对检查器开放。 */
    FlatButton actionButton(Component text,Icon icon,FlatButton.Style style,int x,int y,int w,Runnable action){return button(text,icon,style,x,y,w,action);}
    /** 提交前验证整份文档；保存失败保持原草稿，成功才关闭编辑器。 */
    private void save(){if(session.busy||!invalidInputs.isEmpty())return;guard(()->{var data=EditorSession.object("revision",session.device.get("revision").getAsLong(),"yaw",yaw,"pitch",pitch,"shiftY",shiftY,"supportHeight",supportHeight);if(!board.isEmpty())data.addProperty("shiftU",shiftU);data.add("scene",SignScene.checked(draft.scene));session.busy=true;session.request("sign",data,result->{session.busy=false;session.device=result;minecraft.setScreen(null);});});}
    /** 可逆本地操作使用现有短错误样式，不因错误关闭编辑器。 */
    void guard(Runnable action){try{action.run();}catch(RuntimeException invalid){session.error="error.slcatcityfacilities.invalid_config";}}
    /** 画布与面板之间的分隔线、选中对象的页眉，以及底栏左侧的提示或选择统计。 */
    @Override public void render(GuiGraphics g,int x,int y,float tick){
        super.render(g,x,y,tick);
        int canvasTop=Theme.HEADER_HEIGHT+Theme.CONTROL_HEIGHT+8;
        Theme.separator(g,rightX-5,Theme.HEADER_HEIGHT+4,contentBottom-Theme.HEADER_HEIGHT-4);
        var l=draft.active();
        if(!layersTab){
            Icon icon=l==null?(board.isEmpty()?Icons.GEAR:Icons.BOARD):layerIcon(l);
            String name=l==null?tr(board.isEmpty()?"support_settings":"installation").getString():layerName(l);
            Theme.icon(g,icon,rightX+2,canvasTop+2,Theme.ACCENT_TEXT);
            g.drawString(font,Theme.elide(font,name,rightWidth-20),rightX+17,canvasTop+4,Theme.TEXT,false);
            if(draft.selected.size()>1){String more="+"+(draft.selected.size()-1);g.drawString(font,more,rightX+rightWidth-font.width(more)-2,canvasTop+4,Theme.MUTED,false);}
        }
        if(session.error.isEmpty()&&!notice.isEmpty())footerText(g,notice,Icons.CHECK,Theme.SUCCESS,false);
        else if(session.error.isEmpty()&&layersTab)footerText(g,tr("hierarchy_help").getString(),Icons.NODES,Theme.MUTED,false);
        else if(session.error.isEmpty()&&!draft.selected.isEmpty())footerText(g,Component.translatable("screen.slcatcityfacilities.selected_count",draft.selected.size()).getString(),Icons.LAYERS,Theme.MUTED,false);
    }
    /** 切换素材页或退出时释放独占预览纹理，草稿留在页面对象中。 */
    @Override public void removed(){if(canvas!=null)canvas.release();super.removed();}
}
