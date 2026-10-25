package top.nanhaiblog.slcatcityfacilities.client;

import com.google.gson.*;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import top.nanhaiblog.slcatcityfacilities.client.ui.*;
import top.nanhaiblog.slcatcityfacilities.roadsign.*;
import java.util.*;
import java.util.function.Consumer;

/** 道路标志工作区：画布持续占据主体，页签切换面板，工具和提交动作分层显示。 */
public final class SignScreen extends ModernScreen {
    final SignDraft draft;
    final String board;
    private final boolean adjustableSupport;
    private SignCanvas canvas;
    private TabBar mainTabs,propertyTabs;
    private boolean layersTab;
    private int propertyPage,layerScroll;
    private double yaw,pitch,shiftY,shiftU,supportHeight;
    private String templateName="",notice="";
    private int rightX,rightWidth;
    private final List<Label> labels=new ArrayList<>();
    private final Set<String> invalidInputs=new HashSet<>();
    /** 标签位置与控件同步产生，不使用与输入框脱节的固定行号。 */
    private record Label(Component text,int x,int y){}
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
    /** 三百二十像素宽仍保持完整画布和固定底栏，不为工具额外占一整行预览高度。 */
    @Override protected void init(){
        super.init();left=top=0;panelWidth=width;panelHeight=height;footer=height-26;
        rightWidth=Math.min(210,Math.max(144,(width-16)/3));rightX=width-rightWidth-8;
        labels.clear();invalidInputs.clear();
        var previous=canvas;
        canvas=addRenderableWidget(new SignCanvas(8,54,rightX-16,footer-62,draft,
                board.isEmpty()?"@"+session.device.get("model").getAsString():board,this::rebuildWidgets));
        if(previous!=null)canvas.copyView(previous);
        if(!board.isEmpty()){
            tool("undo",width-76,6,32,()->{draft.history(false);rebuildWidgets();});
            tool("redo",width-40,6,32,()->{draft.history(true);rebuildWidgets();});
            int w=Math.min(36,(canvas.getWidth()-12)/4);
            tool("text",8,32,w,()->add("text",tr("sample").getString()));
            tool("line",12+w,32,w,()->add("path",""));
            tool("curve",16+w*2,32,w,()->add("curve",""));
            tool("fit",20+w*3,32,w,canvas::fit);
        }
        mainTabs=addRenderableWidget(new TabBar(rightX,30,rightWidth,20,List.of(tr("properties"),tr("layers")),layersTab?1:0,index->{
            layersTab=index==1;rebuildWidgets();setFocused(mainTabs);mainTabs.setFocused(true);
        }));
        if(layersTab)layers();else properties();
        button(tr("save"),8,footer,58,true,this::save);
        if(!board.isEmpty()){
            button(tr("templates"),70,footer,58,false,()->minecraft.setScreen(new SignLibraryScreen(this,true)));
            button(tr("assets"),132,footer,58,false,()->minecraft.setScreen(new SignLibraryScreen(this,false)));
        }
        button(Component.translatable("gui.cancel"),width-72,footer,64,false,this::onClose);
    }
    /** 工具动作使用紧凑原生按钮，页签始终由 TabBar 承担。 */
    private void tool(String key,int x,int y,int width,Runnable action){addRenderableWidget(new ToolbarButton(x,y,width,tr(key),action));}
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
    /** 两行工具留在列表下沿，小窗口的列表仍至少显示四个层行。 */
    private void layers(){
        int listHeight=footer-108;
        addRenderableWidget(new RowList(rightX,56,rightWidth,listHeight,()->draft.layers().size(),row->{
            int i=draft.layers().size()-1-row;var l=draft.layers().get(i).getAsJsonObject();
            return (l.get("visible").getAsBoolean()?"":"○ ")+(l.get("locked").getAsBoolean()?"▣ ":"")+layerName(l);
        },row->draft.selected.contains(draft.layers().size()-1-row),row->{draft.select(draft.layers().size()-1-row,false);rebuildWidgets();},layerScroll,value->layerScroll=value));
        int y=footer-46,w=(rightWidth-6)/4;
        tool("up",rightX,y,w,()->{draft.reorder(1);rebuildWidgets();});
        tool("down",rightX+w+2,y,w,()->{draft.reorder(-1);rebuildWidgets();});
        tool("copy",rightX+2*(w+2),y,w,()->guard(()->{draft.duplicate();rebuildWidgets();}));
        tool("delete",rightX+3*(w+2),y,w,()->{draft.delete();rebuildWidgets();});
        y+=22;w=(rightWidth-8)/5;
        tool("visible",rightX,y,w,()->toggle("visible"));tool("lock",rightX+w+2,y,w,()->toggle("locked"));
        tool("group",rightX+2*(w+2),y,w,()->{draft.group(true);rebuildWidgets();});
        tool("ungroup",rightX+3*(w+2),y,w,()->{draft.group(false);rebuildWidgets();});
        tool("all",rightX+4*(w+2),y,w,()->{draft.selected.clear();for(int i=0;i<draft.layers().size();i++)if(!draft.layers().get(i).getAsJsonObject().get("locked").getAsBoolean())draft.selected.add(i);rebuildWidgets();});
    }
    /** 显隐与锁定可从列表恢复，不删除任何对象。 */
    private void toggle(String key){var l=draft.active();if(l==null)return;draft.edit(()->l.addProperty(key,!l.get(key).getAsBoolean()));rebuildWidgets();}
    /** 变换与内容使用可见的两个页签，不以单个按钮循环隐藏页面。 */
    private void properties(){
        var l=draft.active();
        labels.add(new Label(l==null?tr(board.isEmpty()?"support_settings":"installation"):Component.literal(layerName(l)),rightX,57));
        if(l==null){installation();return;}
        propertyTabs=addRenderableWidget(new TabBar(rightX,70,rightWidth,18,List.of(tr("transform"),tr("content")),propertyPage,index->{
            propertyPage=index;rebuildWidgets();setFocused(propertyTabs);propertyTabs.setFocused(true);
        }));
        if(propertyPage==0)transform(l);else content(l);
    }
    /** 宽高显示未缩放的基础尺寸，改尺寸保留比例、改比例保留基础尺寸；存档仍使用实际宽高，旧牌无需迁移。 */
    private void transform(JsonObject l){
        String[] keys={"x","y","width","height","rotation"};String[] shortNames={"short_x","short_y","short_width","short_height","angle"};
        for(int i=0;i<keys.length;i++){
            String key=keys[i];int slot=i==4?5:i;
            boolean dimension=key.equals("width")||key.equals("height");double scale=l.has("scale")?l.get("scale").getAsDouble():1;
            paired(shortNames[i],format(l.get(key).getAsDouble()/(dimension?scale:1)),94+(slot/2)*22,slot%2,value->{if(dimension)changeSize(l,key,value);else changeNumber(l,key,bounded(value,-16384,16384));});
        }
        double originalScale=l.has("scale")?l.get("scale").getAsDouble():1;
        paired("scale_short",format(originalScale*100),138,0,value->changeScale(l,value));
        int w=(rightWidth-4)/3;
        for(int i=0;i<3;i++){
            final int slot=i;tool(new String[]{"left","center","right"}[i],rightX+i*(w+2),166,w,()->align(slot,false));
            tool(new String[]{"top","middle","bottom"}[i],rightX+i*(w+2),188,w,()->align(slot,true));
        }
    }
    /** 内容字段独占整行，中文文字保留输入宽度；路径工具复用相同区域。 */
    private void content(JsonObject l){
        property("name",layerName(l),94,value->changeText(l,"name",value));
        if(l.has("text"))property("text",l.get("text").getAsString(),116,value->changeText(l,"text",value));
        property("color",l.get("color").getAsString(),138,value->{if(!value.matches("#[0-9a-fA-F]{6}"))throw SignScene.invalid();changeText(l,"color",value);});
        if(l.has("stroke"))property("stroke",format(l.get("stroke").getAsDouble()*100),160,value->changeNumber(l,"stroke",bounded(value,l.has("text")?0:.1,l.has("text")?15:100)/100));
        if(l.has("points")){
            int half=(rightWidth-4)/2;
            tool("arrow",rightX,116,half,()->changeFlag(l,"arrow"));
            tool(l.has("dashed")&&l.get("dashed").getAsBoolean()?"dashed":"solid",rightX+half+4,116,half,()->changeFlag(l,"dashed"));
            int w=(rightWidth-4)/3;
            tool("nodes",rightX,184,w,()->{canvas.nodes=!canvas.nodes;rebuildWidgets();});
            tool("add_node",rightX+w+2,184,w,()->{if(l.getAsJsonArray("points").size()>=32)return;draft.edit(()->{var p=new JsonArray();p.add(.5);p.add(.5);l.getAsJsonArray("points").add(p);});});
            tool("remove_node",rightX+2*(w+2),184,w,()->{var p=l.getAsJsonArray("points");if(p.size()>2)draft.edit(()->p.remove(p.size()-1));});
        }
        if(l.has("filled"))tool(l.get("filled").getAsBoolean()?"filled":"outline",rightX,116,rightWidth,()->changeFlag(l,"filled"));
    }
    /** 样式开关与数值属性同样尊重锁定状态；缺省虚线标志按关闭读取，切换进入统一撤销历史。 */
    private void changeFlag(JsonObject layer,String key){if(layer.get("locked").getAsBoolean())return;draft.edit(()->layer.addProperty(key,!layer.has(key)||!layer.get(key).getAsBoolean()));rebuildWidgets();}
    /** 修改基础宽或高时保留当前缩放；转换后仍检查实际尺寸预算，锁定与撤销沿用原字段修改入口。 */
    private void changeSize(JsonObject layer,String key,String value){double scale=layer.has("scale")?layer.get("scale").getAsDouble():1;changeNumber(layer,key,bounded(value,1/scale,16384/scale)*scale);}
    /** 每次输入均从当前草稿计算比例，避免改宽高后再改缩放时读到旧快照；整组选区越界则不修改。 */
    private void changeScale(JsonObject layer,String value){
        if(layer.get("locked").getAsBoolean())return;
        double old=layer.has("scale")?layer.get("scale").getAsDouble():1,factor=bounded(value,.0001,1638400)/(old*100);
        for(int index:draft.selected){var l=draft.layers().get(index).getAsJsonObject();if(l.get("locked").getAsBoolean())continue;
            for(String key:List.of("width","height","scale")){double next=(l.has(key)?l.get(key).getAsDouble():1)*factor;if(next<(key.equals("scale")?.000001:1)||next>16384)throw SignScene.invalid();}}
        var start=draft.scene.deepCopy();var b=draft.bounds();draft.edit(()->draft.transform(start,(b[0]+b[2])/2,(b[1]+b[3])/2,0,0,factor,0));
    }
    /** 未选中元素时显示安装参数；牌面沿自身横轴整组平移或调高，不移动版面内对象，悬臂另设架高。 */
    private void installation(){
        paired("yaw_short",format(yaw),76,0,value->yaw=bounded(value,-180,180));
        paired("pitch_short",format(pitch),76,1,value->pitch=bounded(value,-45,45));
        tool("snap",rightX,100,rightWidth,()->{yaw=Math.round(yaw/15)*15;rebuildWidgets();});
        if(board.isEmpty()){if(adjustableSupport)property("frame_height",format(supportHeight),124,value->supportHeight=bounded(value,1,SignCantilever.MAX_HEIGHT));return;}
        paired("mount_height",format(shiftY),124,0,value->shiftY=bounded(value,-2,2));
        paired("mount_slide",format(shiftU),124,1,value->shiftU=bounded(value,-2,2));
        labels.add(new Label(tr("template_name"),rightX,150));
        input("template_name",templateName,rightX,164,rightWidth,value->templateName=value);
        button(tr("save_template"),rightX,190,rightWidth,false,()->guard(()->{try{SignTemplates.save(templateName,draft.scene);notice=tr("template_saved").getString();}catch(java.io.IOException error){session.error="error.slcatcityfacilities.sign_template";}}));
    }
    /** 双列安装字段用含米制单位的短标签，保留完整辅助文案，最小窗口也能显示带负号的小数。 */
    private void paired(String label,String value,int y,int column,Consumer<String> accept){
        int cell=(rightWidth-8)/2,x=rightX+column*(cell+8),labelWidth=label.startsWith("short_")?12:24;
        labels.add(new Label(tr(label.startsWith("mount_")?label+"_short":label),x,y+6));input(label,value,x+labelWidth,y,cell-labelWidth,accept);
    }
    /** 内容文本使用完整宽度，标签固定四十像素，字段与绘制位置同步。 */
    private void property(String label,String value,int y,Consumer<String> accept){labels.add(new Label(tr(label),rightX,y+6));input(label,value,rightX+40,y,rightWidth-40,accept);}
    /** 非法中间值保留输入焦点并阻止保存，不把空值强制写成零。 */
    private void input(String label,String value,int x,int y,int width,Consumer<String> accept){
        var box=field(value,x,y,width,label.equals("text")?256:80,text->{try{accept.accept(text);invalidInputs.remove(label);if(invalidInputs.isEmpty())session.error="";}catch(IllegalArgumentException invalid){invalidInputs.add(label);session.error="error.slcatcityfacilities.invalid_config";}});box.setMessage(tr(label));
    }
    /** 先按显示精度舍入，避免拖拽浮点误差把整数显示成带零的小数。 */
    private static String format(double value){double rounded=Math.round(value*10)/10.0;return rounded==Math.rint(rounded)?Long.toString((long)rounded):String.format(Locale.ROOT,"%.1f",rounded);}
    /** 旧模板的默认资源标识显示为素材名称，玩家自行改过的层名保持原样。 */
    private static String layerName(JsonObject layer){
        String name=layer.get("name").getAsString();if(!layer.has("asset")||!name.equals(layer.get("asset").getAsString()))return name;
        var source=(layer.get("type").getAsString().equals("symbol")?SignCatalog.SYMBOLS:SignCatalog.BOARDS).get(name);
        return source==null||!source.has("name")?name:source.get("name").getAsString();
    }
    /** 锁定层不接受内容修改，输入操作进入同一撤销历史。 */
    private void changeText(JsonObject layer,String key,String value){if(layer.get("locked").getAsBoolean())return;draft.edit(()->layer.addProperty(key,value));}
    /** 数值与画布直接操作共用同一字段。 */
    private void changeNumber(JsonObject layer,String key,double value){if(layer.get("locked").getAsBoolean())return;draft.edit(()->layer.addProperty(key,value));}
    /** 拒绝非有限数与越界输入，服务端仍独立重新校验。 */
    private static double bounded(String text,double min,double max){double value=Double.parseDouble(text);if(!Double.isFinite(value)||value<min||value>max)throw SignScene.invalid();return value;}
    /** 以整牌边界对齐选区，保持多选对象之间的距离。 */
    private void align(int slot,boolean vertical){var b=draft.bounds();double size=draft.scene.get(vertical?"height":"width").getAsDouble();double delta=slot==0?-b[vertical?1:0]:slot==1?(size-b[vertical?1:0]-b[vertical?3:2])/2:size-b[vertical?3:2];var start=draft.scene.deepCopy();draft.edit(()->draft.transform(start,0,0,vertical?0:delta,vertical?delta:0,1,0));rebuildWidgets();}
    /** 提交前验证整份文档；保存失败保持原草稿，成功才关闭编辑器。 */
    private void save(){if(session.busy||!invalidInputs.isEmpty())return;guard(()->{var data=EditorSession.object("revision",session.device.get("revision").getAsLong(),"yaw",yaw,"pitch",pitch,"shiftY",shiftY,"supportHeight",supportHeight);if(!board.isEmpty())data.addProperty("shiftU",shiftU);data.add("scene",SignScene.checked(draft.scene));session.busy=true;session.request("sign",data,result->{session.busy=false;session.device=result;minecraft.setScreen(null);});});}
    /** 可逆本地操作使用现有短错误样式，不因错误关闭编辑器。 */
    void guard(Runnable action){try{action.run();}catch(RuntimeException invalid){session.error="error.slcatcityfacilities.invalid_config";}}
    /** 细线区分工作区，临时状态只在需要时出现，不永久占用预览高度。 */
    @Override public void render(GuiGraphics g,int x,int y,float tick){
        super.render(g,x,y,tick);
        g.fill(8,27,width-8,28,Theme.CONTROL);g.fill(rightX-5,30,rightX-4,footer-8,Theme.CONTROL);g.fill(8,footer-5,width-8,footer-4,Theme.CONTROL);
        for(var label:labels)g.drawString(font,Theme.elide(font,label.text.getString(),rightWidth),label.x,label.y,Theme.MUTED,false);
        String message=session.error.isEmpty()?notice:UiText.error(session.error).getString();
        if(!message.isEmpty()){g.fill(8,footer-18,width-8,footer-5,Theme.BACKGROUND);g.drawString(font,Theme.elide(font,message,width-24),12,footer-16,session.error.isEmpty()?0xff79afd7:0xffff9292,false);}
    }
    /** 切换素材页或退出时释放独占预览纹理，草稿留在页面对象中。 */
    @Override public void removed(){if(canvas!=null)canvas.release();super.removed();}
}
