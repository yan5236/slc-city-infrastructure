package top.nanhaiblog.slcatcityfacilities.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import top.nanhaiblog.slcatcityfacilities.roadmarking.RoadArrows;
import top.nanhaiblog.slcatcityfacilities.roadmarking.RoadStyles;
import top.nanhaiblog.slcatcityfacilities.roadmarking.RoadRegion;
import top.nanhaiblog.slcatcityfacilities.roadmarking.RoadGraphics;
import top.nanhaiblog.slcatcityfacilities.client.ui.*;

/** 复用统一外观的道路设置与候选列表；线段结束选择，其他对象保留独立草稿操作。 */
public final class RoadScreen extends ModernScreen {
    private static final int GAP = 4;
    private int formScroll;
    private boolean contourPage;
    private String[] textValues;
    private String[] regionValues,parkingValues,lineValues,graphicValues,repeatValues;
    private final java.util.Map<FlatButton,java.util.UUID> candidates = new java.util.LinkedHashMap<>();
    private Form form;
    /** 页面使用虚拟点会话，不假定当前位置有设备方块实体。 */
    public RoadScreen(EditorSession session) { super(Component.translatable("gui.slcatcityfacilities.road_title"), session); }
    /** 页眉显示折线图标。 */
    @Override protected Icon icon() { return Icons.POLYLINE; }
    /** 道路草稿只需中等宽度，世界预览保持可见。 */
    @Override protected int preferredWidth() { return 420; }
    /** 线段只提供结束选择；仍需预览的图形与区域保留完成、撤回及取消。顶部信息卡下方为可滚动设置表单。 */
    @Override protected void init() {
        super.init();
        candidates.clear();
        regionValues=null;parkingValues=null;lineValues=null;textValues=null;graphicValues=null;repeatValues=null;
        String tool=session.device.get("tool").getAsString();boolean editor=tool.equals("editor");
        boolean choosing=session.device.has("candidates") && !session.device.getAsJsonArray("candidates").isEmpty();
        if (choosing) { panelWidth=Math.min(300,width-8);left=4;layoutFrame(); }
        form=form(bodyLeft,bodyTop+32,bodyWidth,bodyHeight-32,formScroll,value->formScroll=value);
        if (choosing) {
            var candidates = session.device.getAsJsonArray("candidates");
            for(int i=0;i<candidates.size();i++) {
                var point=candidates.get(i).getAsJsonObject(); var p=point.getAsJsonObject("position");
                double y=point.has("surfaceHeight")?point.get("surfaceHeight").getAsDouble()+point.get("offsetY").getAsDouble():p.get("y").getAsDouble();
                var label=Component.literal(String.format(java.util.Locale.ROOT,"%d · %.3f, %.3f, %.3f",i+1,p.get("x").getAsDouble(),y,p.get("z").getAsDouble()));
                var choice=form.add(button(label,Icons.TARGET,FlatButton.Style.SECONDARY,bodyLeft,form.row(Theme.CONTROL_HEIGHT),form.inner(),()->submit(EditorSession.object("op","choose","point",point.get("id").getAsString()))));
                this.candidates.put(choice,java.util.UUID.fromString(point.get("id").getAsString()));
            }
            form.finish();
            footerRight(Component.translatable("gui.cancel"),Icons.CLOSE,FlatButton.Style.SECONDARY,this::onClose);
            return;
        }
        if (session.device.has("objects")&&!session.device.has("object")) {
            var objects = session.device.getAsJsonArray("objects");
            for (int i=0;i<objects.size();i++) {
                var object=objects.get(i).getAsJsonObject(); String kind=object.get("kind").getAsString();
                var label=kind.equals("segment") ? Component.translatable(editor?"gui.slcatcityfacilities.road_segment_edit":"gui.slcatcityfacilities.road_segment")
                        : Component.translatable("item.slcatcityfacilities.road_"+kind);
                var choice=label.copy().append(" "+(i+1));
                form.add(button(choice,editor?Icons.EDIT:kind.equals("segment")?Icons.TRASH:Icons.POLYLINE,FlatButton.Style.SECONDARY,bodyLeft,form.row(Theme.CONTROL_HEIGHT),form.inner(),()->{
                    var request=EditorSession.object("op",editor?"object":"commit","object",object.get("id").getAsString());
                    if(editor)preview(request);else submit(request);
                }));
            }
            if(editor) {
                form.finish();footerRight(Component.translatable("gui.cancel"),Icons.CLOSE,FlatButton.Style.SECONDARY,this::onClose);return;
            }
            form.space(GAP);
        }
        String kind=session.device.has("objectKind")?session.device.get("objectKind").getAsString():tool;
        if(contourPage&&session.device.has("objectValue")){contour();return;}
        if(kind.startsWith("arrow_")||kind.startsWith("graphic_")&&RoadGraphics.Kind.valueOf(kind.substring(8).toUpperCase(java.util.Locale.ROOT)).prohibition()) {
            var size=RoadArrows.Size.valueOf(session.device.get("size").getAsString());
            var value=Component.literal("GB 5768.3—2025 · "+size.length/100.0+" m");
            form.add(cycle(value,null,value,bodyLeft,form.row(Theme.CONTROL_HEIGHT),form.inner(),()->{
                var values=RoadArrows.Size.values();
                session.request("road",EditorSession.object("op","size","size",values[(size.ordinal()+1)%values.length].name()),data->{
                    session.device=data;RoadClient.draft(session.token,data);rebuildWidgets();
                });
            }));
        }
        if(kind.startsWith("region_parking"))parking();
        else if(kind.startsWith("region_")&&session.device.has("parameters"))parameters();
        if(session.device.has("objectValue")&&kind.startsWith("region_")&&RoadRegion.Kind.valueOf(kind.substring(7).toUpperCase(java.util.Locale.ROOT)).contour())
            form.add(button(Component.translatable("gui.slcatcityfacilities.road_contour"),Icons.NODES,FlatButton.Style.SECONDARY,bodyLeft,form.row(Theme.CONTROL_HEIGHT),form.inner(),()->{contourPage=true;formScroll=0;rebuildWidgets();}));
        if(session.device.has("style"))style();
        if(kind.startsWith("text"))text();
        if(kind.startsWith("repeat_"))repeat();
        if(kind.startsWith("graphic_")&&!RoadGraphics.Kind.valueOf(kind.substring(8).toUpperCase(java.util.Locale.ROOT)).prohibition())graphic();
        form.finish();
        boolean line=RoadStyles.ALL.containsKey(session.device.get("tool").getAsString());
        footerRight(Component.translatable(line ? "gui.slcatcityfacilities.road_end_selection" : "gui.cancel"),line?Icons.CHECK:Icons.CLOSE,FlatButton.Style.SECONDARY,this::onClose);
        if (!line) {
            footerRight(Component.translatable("gui.slcatcityfacilities.road_commit"),Icons.CHECK,FlatButton.Style.PRIMARY,() -> operation("commit"));
            if(kind.startsWith("text"))footerLeft(Component.translatable("gui.slcatcityfacilities.road_preview"),Icons.EYE,FlatButton.Style.SECONDARY,()->previewText(session.device.getAsJsonObject("textSettings")));
            else footerLeft(Component.translatable("gui.slcatcityfacilities.road_undo"),Icons.UNDO,FlatButton.Style.SECONDARY,() -> operation("undo"));
        }
    }
    /** 等宽多列中第 index 列的横坐标。 */
    private int column(int index,int count){return bodyLeft+index*(cell(count)+GAP);}
    /** 等宽多列的单列宽度。 */
    private int cell(int count){return (form.inner()-(count-1)*GAP)/count;}
    /** 字段组说明行，弱化显示在输入行上方。 */
    private void caption(String key){int y=form.row(9);form.label(Component.translatable(key),bodyLeft,y,form.inner(),Theme.MUTED);}
    /** 一行等宽输入框，写回给定数组；返回创建的输入框供页面调整可编辑状态。 */
    private net.minecraft.client.gui.components.EditBox[] inputs(String[] values,int max){
        int y=form.row(Theme.CONTROL_HEIGHT),count=values.length;var boxes=new net.minecraft.client.gui.components.EditBox[count];
        for(int i=0;i<count;i++){final int slot=i;boxes[i]=form.add(field(values[i],column(i,count),y,cell(count),max,value->values[slot]=value));}
        return boxes;
    }
    /** 国标/自定义规格切换按钮，当前为自定义时显示选中样式。 */
    private FlatButton modeButton(boolean custom,String customKey,String standardKey,int x,int y,int w,Runnable action){
        return form.add(choice(Component.translatable(custom?customKey:standardKey),Icons.GEAR,custom,x,y,w,action));
    }
    /** 重复放置只设置组数与可编辑间距；表格间距和组内条数由标准操作保持，生成后各对象独立。 */
    private void repeat() {
        var settings=session.device.getAsJsonObject("repeatSettings");repeatValues=new String[]{settings.get("count").getAsString(),settings.get("gap").getAsString()};
        caption("gui.slcatcityfacilities.road_repeat_dimensions");inputs(repeatValues,6);
        int y=form.row(Theme.CONTROL_HEIGHT);
        modeButton(settings.get("custom").getAsBoolean(),"gui.slcatcityfacilities.road_custom","gui.slcatcityfacilities.road_standard",column(0,2),y,cell(2),()->{
            var next=settings.deepCopy();next.addProperty("custom",!settings.get("custom").getAsBoolean());var request=EditorSession.object("op","repeat");request.add("settings",next);preview(request);
        });
        form.add(button(Component.translatable("gui.slcatcityfacilities.road_preview"),Icons.EYE,FlatButton.Style.PRIMARY,column(1,2),y,cell(2),()->{try{preview(repeatRequest());}catch(NumberFormatException invalid){session.error="error.slcatcityfacilities.road_geometry";}}));
    }
    /** 重复操作确认读取当前输入，不隐式沿用较早预览的组数。 */
    private com.google.gson.JsonObject repeatRequest(){var settings=session.device.getAsJsonObject("repeatSettings").deepCopy();settings.addProperty("count",Integer.parseInt(repeatValues[0]));settings.addProperty("gap",Integer.parseInt(repeatValues[1]));var request=EditorSession.object("op","repeat");request.add("settings",settings);return request;}
    /** 图形外框宽长按毫米编辑，标准和自定义明确显示；没有固定尺寸的图形按场地范围核验。 */
    private void graphic() {
        var settings=session.device.getAsJsonObject("graphicSettings");graphicValues=new String[]{settings.get("width").getAsString(),settings.get("length").getAsString()};
        caption("gui.slcatcityfacilities.road_graphic_dimensions");inputs(graphicValues,6);
        int y=form.row(Theme.CONTROL_HEIGHT);
        modeButton(settings.get("custom").getAsBoolean(),"gui.slcatcityfacilities.road_custom","gui.slcatcityfacilities.road_standard",column(0,2),y,cell(2),()->{
            var next=settings.deepCopy();next.addProperty("custom",!settings.get("custom").getAsBoolean());var request=EditorSession.object("op","graphic");request.add("settings",next);preview(request);
        });
        form.add(button(Component.translatable("gui.slcatcityfacilities.road_preview"),Icons.EYE,FlatButton.Style.PRIMARY,column(1,2),y,cell(2),()->{try{preview(graphicRequest());}catch(NumberFormatException invalid){session.error="error.slcatcityfacilities.road_geometry";}}));
    }
    /** 预览和确认使用同一当前图形输入，不把未预览的字段丢弃。 */
    private com.google.gson.JsonObject graphicRequest(){var settings=session.device.getAsJsonObject("graphicSettings").deepCopy();settings.addProperty("width",Integer.parseInt(graphicValues[0]));settings.addProperty("length",Integer.parseInt(graphicValues[1]));var request=EditorSession.object("op","graphic");request.add("settings",settings);return request;}
    /** 独立轮廓页按坐标与序号编辑，移出引用保留世界点；插入点必须回到世界实际射线选取。 */
    private void contour() {
        var value=session.device.getAsJsonObject("objectValue");var refs=value.getAsJsonArray("points");
        var smooth=value.getAsJsonArray("smooth");
        var coordinates=session.device.getAsJsonArray("objectPoints");
        int small=20,toggle=Math.max(36,font.width(Component.translatable("gui.slcatcityfacilities.road_corner_smooth"))+10);
        int labelWidth=form.inner()-(small*4+toggle+GAP*5);
        for(int index=0;index<refs.size();index++) {
            final int slot=index;String id=refs.get(index).getAsString();int y=form.row(Theme.CONTROL_HEIGHT);
            var point=coordinates.asList().stream().map(com.google.gson.JsonElement::getAsJsonObject).filter(p->p.get("id").getAsString().equals(id)).findFirst().orElseThrow().getAsJsonObject("position");
            String label=String.format(java.util.Locale.ROOT,"%d · %.2f, %.2f",index+1,point.get("x").getAsDouble(),point.get("z").getAsDouble());
            int x=bodyLeft;
            form.add(button(Component.literal(Theme.elide(font,label,labelWidth-8)),null,FlatButton.Style.SECONDARY,x,y,labelWidth,()->RoadClient.highlight(java.util.UUID.fromString(id))));x+=labelWidth+GAP;
            form.add(addRenderableWidget(new ToolbarButton(x,y,small,Theme.CONTROL_HEIGHT,Component.literal("←"),Icons.CHEVRON_LEFT,()->preview(EditorSession.object("op","contour","index",slot,"change","back")))));x+=small+GAP;
            form.add(addRenderableWidget(new ToolbarButton(x,y,small,Theme.CONTROL_HEIGHT,Component.literal("→"),Icons.CHEVRON_RIGHT,()->preview(EditorSession.object("op","contour","index",slot,"change","forward")))));x+=small+GAP;
            boolean curved=smooth.asList().stream().anyMatch(p->p.getAsString().equals(id));
            form.add(choice(Component.translatable(curved?"gui.slcatcityfacilities.road_corner_smooth":"gui.slcatcityfacilities.road_corner_sharp"),null,curved,x,y,toggle,()->preview(EditorSession.object("op","contour","index",slot,"change","smooth"))));x+=toggle+GAP;
            form.add(addRenderableWidget(new ToolbarButton(x,y,small,Theme.CONTROL_HEIGHT,Component.translatable("gui.slcatcityfacilities.road_contour_remove"),Icons.MINUS,()->preview(EditorSession.object("op","contour","index",slot,"change","remove")))));x+=small+GAP;
            form.add(addRenderableWidget(new ToolbarButton(x,y,small,Theme.CONTROL_HEIGHT,Component.literal("+"),Icons.PLUS,()->{
                if(session.busy)return;session.busy=true;session.request("road",EditorSession.object("op","contour_pick","index",slot),result->{session.busy=false;session.device=result;RoadClient.draft(session.token,result);minecraft.setScreen(null);});
            })));
        }
        form.finish();
        footerLeft(Component.translatable("gui.back"),Icons.CHEVRON_LEFT,FlatButton.Style.SECONDARY,()->{contourPage=false;formScroll=0;rebuildWidgets();});
        footerRight(Component.translatable("gui.cancel"),Icons.CLOSE,FlatButton.Style.SECONDARY,this::onClose);
        footerRight(Component.translatable("gui.slcatcityfacilities.road_commit"),Icons.CHECK,FlatButton.Style.PRIMARY,()->operation("commit"));
    }
    /** 文字保留原生中文输入，单字尺寸与字间距分开；字体、排版及自定义切换只更新待确认草稿。 */
    private void text() {
        var data=session.device.getAsJsonObject("textSettings");
        textValues=new String[]{session.device.get("text").getAsString(),data.get("height").getAsString(),data.get("width").getAsString(),data.get("gap").getAsString()};
        form.add(field(textValues[0],bodyLeft,form.row(Theme.CONTROL_HEIGHT),form.inner(),64,value->textValues[0]=value));
        caption("gui.slcatcityfacilities.road_text_dimensions");
        int y=form.row(Theme.CONTROL_HEIGHT);
        for(int i=1;i<4;i++){final int index=i;form.add(field(textValues[i],column(i-1,3),y,cell(3),6,value->textValues[index]=value));}
        y=form.row(Theme.CONTROL_HEIGHT);
        var fontName=Component.literal(data.get("font").getAsString().equals("MINECRAFT")?"Minecraft":"Noto Sans CJK");
        form.add(cycle(fontName,null,fontName,column(0,3),y,cell(3),()->{
            var next=data.deepCopy();next.addProperty("font",data.get("font").getAsString().equals("MINECRAFT")?"NOTO":"MINECRAFT");previewText(next);
        }));
        var direction=Component.translatable(data.get("vertical").getAsBoolean()?"gui.slcatcityfacilities.road_vertical":"gui.slcatcityfacilities.road_horizontal");
        form.add(cycle(direction,null,direction,column(1,3),y,cell(3),()->{
            var next=data.deepCopy();next.addProperty("vertical",!data.get("vertical").getAsBoolean());previewText(next);
        }));
        modeButton(data.get("custom").getAsBoolean(),"gui.slcatcityfacilities.road_custom","gui.slcatcityfacilities.road_standard",column(2,3),y,cell(3),()->{
            var next=data.deepCopy();next.addProperty("custom",!data.get("custom").getAsBoolean());previewText(next);
        });
        if(session.device.get("textKind").getAsString().equals("GENERAL")||session.device.get("textKind").getAsString().equals("TIME")||data.get("custom").getAsBoolean()) {
            var color=Component.translatable(data.get("color").getAsInt()==0xffffff?"gui.slcatcityfacilities.road_text_white":"gui.slcatcityfacilities.road_text_yellow");
            y=form.row(Theme.CONTROL_HEIGHT);
            form.add(cycle(color,null,color,bodyLeft+Theme.CONTROL_HEIGHT+GAP,y,form.inner()-Theme.CONTROL_HEIGHT-GAP,()->{var next=data.deepCopy();next.addProperty("color",data.get("color").getAsInt()==0xffffff?0xffd52a:0xffffff);previewText(next);}));
            form.swatch(bodyLeft,y,Theme.CONTROL_HEIGHT,()->0xFF000000|data.get("color").getAsInt());
        }
    }
    /** 当前输入全部经服务端验证才刷新世界预览；无效数值显示既有错误并保留输入，不写业务对象。 */
    private void previewText(com.google.gson.JsonObject settings) {
        try {
            preview(textRequest(settings));
        }catch(NumberFormatException invalid){session.error="error.slcatcityfacilities.road_geometry";}
    }
    /** 从当前输入构造唯一文字草稿请求，预览与保存共用，避免确认时悄悄忽略未点击预览的内容。 */
    private com.google.gson.JsonObject textRequest(com.google.gson.JsonObject settings) {
        var next=settings.deepCopy();for(int i=1;i<4;i++)next.addProperty(new String[]{"height","width","gap"}[i-1],Integer.parseInt(textValues[i]));
        var request=EditorSession.object("op","text","text",textValues[0]);request.add("settings",next);return request;
    }
    /** 车位长宽及排布角度与线宽分开；编辑已选单格时固定数量一，不能借尺寸设置推移整排。 */
    private void parking() {
        var settings=session.device.getAsJsonObject("parking");String[] keys={"width","length","angle","count"};var values=new String[4];parkingValues=values;
        for(int i=0;i<4;i++)values[i]=settings.get(keys[i]).getAsString();
        caption("gui.slcatcityfacilities.road_parking_dimensions");
        var boxes=inputs(values,6);
        if(session.device.has("object"))boxes[3].setEditable(false);
        int y=form.row(Theme.CONTROL_HEIGHT);
        form.add(button(Component.translatable("gui.slcatcityfacilities.road_preview"),Icons.EYE,FlatButton.Style.PRIMARY,column(0,3),y,cell(3),()->{
            try {var next=new com.google.gson.JsonObject();for(int i=0;i<4;i++)next.addProperty(keys[i],Integer.parseInt(values[i]));
                next.addProperty("custom",settings.get("custom").getAsBoolean()||session.device.getAsJsonObject("parameters").get("custom").getAsBoolean());
                var request=EditorSession.object("op","parking");request.add("parking",next);preview(request);
            }catch(NumberFormatException invalid){session.error="error.slcatcityfacilities.road_geometry";}
        }));
        var parameters=session.device.getAsJsonObject("parameters");int width=parameters.get("width").getAsInt();
        var lineWidth=Component.translatable("gui.slcatcityfacilities.road_parking_line",width);
        form.add(cycle(lineWidth,null,lineWidth,column(1,3),y,cell(3),()->{
            int next=width==60?80:width==80?100:60;var data=parameters.deepCopy();data.addProperty("width",next);data.addProperty("border",next);
            var request=EditorSession.object("op","parameters");request.add("parameters",data);preview(request);
        }));
        modeButton(parameters.get("custom").getAsBoolean(),"gui.slcatcityfacilities.road_mode_custom","gui.slcatcityfacilities.road_mode_standard",column(2,3),y,cell(3),()->{
            var next=parameters.deepCopy();next.addProperty("custom",!parameters.get("custom").getAsBoolean());
            var request=EditorSession.object("op","parameters");request.add("parameters",next);preview(request);
        });
    }
    /** 设置请求只更新服务端草稿及世界预览；实际业务对象仍需点击完成，关闭丢弃未提交参数。 */
    private void preview(com.google.gson.JsonObject request) {
        if(session.busy)return;session.busy=true;
        session.request("road",request,result->{session.busy=false;session.device=result;RoadClient.draft(session.token,result);rebuildWidgets();});
    }
    /** 区域参数按毫米输入，标准与自定义明确显示；业务范围和离散规格在服务端重新校验。 */
    private void parameters() {
        var data=session.device.getAsJsonObject("parameters");
        String[] inputs={data.get("width").getAsString(),data.get("gap").getAsString(),data.get("border").getAsString()};regionValues=inputs;
        caption("gui.slcatcityfacilities.road_region_dimensions");inputs(inputs,6);
        int y=form.row(Theme.CONTROL_HEIGHT);
        modeButton(data.get("custom").getAsBoolean(),"gui.slcatcityfacilities.road_custom","gui.slcatcityfacilities.road_standard",column(0,2),y,cell(2),()->{
            var next=data.deepCopy();next.addProperty("custom",!data.get("custom").getAsBoolean());
            var request=EditorSession.object("op","parameters");request.add("parameters",next);preview(request);
        });
        form.add(button(Component.translatable("gui.slcatcityfacilities.road_preview"),Icons.EYE,FlatButton.Style.PRIMARY,column(1,2),y,cell(2),()->{
            try {
                var next=data.deepCopy();for(int i=0;i<3;i++)next.addProperty(new String[]{"width","gap","border"}[i],Integer.parseInt(inputs[i]));
                var request=EditorSession.object("op","parameters");request.add("parameters",next);preview(request);
            }catch(NumberFormatException invalid){session.error="error.slcatcityfacilities.road_geometry";}
        }));
    }
    /** 路径连接器与已选线段共享最小参数入口，保留线带左右位置和颜色，修改后标为自定义。 */
    private void style() {
        var bands=session.device.getAsJsonObject("style").getAsJsonArray("bands");
        var band=bands.asList().stream().map(com.google.gson.JsonElement::getAsJsonObject).filter(b->b.get("dash").getAsInt()>0).findFirst().orElse(bands.get(0).getAsJsonObject());
        String gapText=String.format(java.util.Locale.ROOT,"%.3f",band.get("gap").getAsDouble());
        String[] values={band.get("width").getAsString(),band.get("dash").getAsString(),gapText};lineValues=values;
        caption("gui.slcatcityfacilities.road_line_dimensions");
        int y=form.row(Theme.CONTROL_HEIGHT);
        for(int i=0;i<3;i++){final int index=i;var input=form.add(field(values[i],column(i,3),y,cell(3),i==2?12:6,value->values[index]=value));if(i>0&&band.get("dash").getAsInt()==0)input.setEditable(false);}
        form.add(button(Component.translatable("gui.slcatcityfacilities.road_custom_preview"),Icons.EYE,FlatButton.Style.SECONDARY,bodyLeft,form.row(Theme.CONTROL_HEIGHT),form.inner(),()->{
            try {preview(lineRequest());}
            catch(NumberFormatException invalid){session.error="error.slcatcityfacilities.road_geometry";}
        }));
    }
    /** 预览与确认共用线型输入；未改动的小数间隔保留原值，避免显示舍入破坏闭环排列。 */
    private com.google.gson.JsonObject lineRequest() {
        var bands=session.device.getAsJsonObject("style").getAsJsonArray("bands");
        var band=bands.asList().stream().map(com.google.gson.JsonElement::getAsJsonObject).filter(b->b.get("dash").getAsInt()>0).findFirst().orElse(bands.get(0).getAsJsonObject());
        double gap=lineValues[2].equals(String.format(java.util.Locale.ROOT,"%.3f",band.get("gap").getAsDouble()))?band.get("gap").getAsDouble():Double.parseDouble(lineValues[2]);
        return EditorSession.object("op","style","width",Integer.parseInt(lineValues[0]),"dash",Integer.parseInt(lineValues[1]),"gap",gap);
    }
    /** 提交成功才清理预览，失败保留当前点序和错误，不能重复点击造成重复写入。 */
    private void operation(String operation) {
        String kind=session.device.has("objectKind")?session.device.get("objectKind").getAsString():session.device.get("tool").getAsString();
        if(operation.equals("commit")&&repeatValues!=null){try{updateThenCommit(repeatRequest());}catch(NumberFormatException invalid){session.error="error.slcatcityfacilities.road_geometry";}return;}
        if(operation.equals("commit")&&graphicValues!=null){try{updateThenCommit(graphicRequest());}catch(NumberFormatException invalid){session.error="error.slcatcityfacilities.road_geometry";}return;}
        if(operation.equals("commit")&&kind.startsWith("text")) {
            if(session.busy)return;
            try {var request=textRequest(session.device.getAsJsonObject("textSettings"));session.busy=true;
                session.request("road",request,result->{session.busy=false;session.device=result;RoadClient.draft(session.token,result);submit(EditorSession.object("op","commit"));});
            }catch(NumberFormatException invalid){session.error="error.slcatcityfacilities.road_geometry";}
            return;
        }
        if(operation.equals("commit")&&(regionValues!=null||parkingValues!=null||lineValues!=null)) {
            try {
                var request=new com.google.gson.JsonObject();
                if(parkingValues!=null) {
                    request.addProperty("op","parking");var parameters=new com.google.gson.JsonObject();
                    for(int i=0;i<4;i++)parameters.addProperty(new String[]{"width","length","angle","count"}[i],Integer.parseInt(parkingValues[i]));request.add("parking",parameters);
                    parameters.addProperty("custom",session.device.getAsJsonObject("parking").get("custom").getAsBoolean()||session.device.getAsJsonObject("parameters").get("custom").getAsBoolean());
                } else if(regionValues!=null) {
                    request.addProperty("op","parameters");var parameters=session.device.getAsJsonObject("parameters").deepCopy();
                    for(int i=0;i<3;i++)parameters.addProperty(new String[]{"width","gap","border"}[i],Integer.parseInt(regionValues[i]));request.add("parameters",parameters);
                } else {
                    request=lineRequest();
                }
                updateThenCommit(request);
            }catch(NumberFormatException invalid){session.error="error.slcatcityfacilities.road_geometry";}
            return;
        }
        submit(EditorSession.object("op",operation));
    }
    /** 确认读取当前字段而非上一次预览值，验证草稿成功后才提交；服务器仍以原预览修订拒绝冲突。 */
    private void updateThenCommit(com.google.gson.JsonObject request) {
        if(session.busy)return;session.busy=true;
        session.request("road",request,result->{session.busy=false;session.device=result;RoadClient.draft(session.token,result);submit(EditorSession.object("op","commit"));});
    }
    /** 发送当前界面选定的具体对象；多候选不通过排列顺序偷偷确定拆除目标。 */
    private void submit(com.google.gson.JsonObject request) {
        if (session.busy) return; session.busy = true;
        session.request("road", request, result -> {
            session.busy = false; session.device = result; RoadClient.draft(session.token, result);RoadClient.highlight(null);
            if(result.get("tool").getAsString().equals("editor")&&result.getAsJsonArray("points").size()==2)rebuildWidgets();else minecraft.setScreen(null);
        });
    }
    /** 顶部信息卡显示工具名称与已选点数；候选悬停和键盘焦点更新世界高亮，图形与区域预览仍由世界渲染负责。 */
    @Override public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        if(!candidates.isEmpty())RoadClient.highlight(candidates.entrySet().stream().filter(e->e.getKey().visible&&e.getKey().isHoveredOrFocused()).map(java.util.Map.Entry::getValue).findFirst().orElse(null));
        String kind=session.device.has("objectKind")?session.device.get("objectKind").getAsString():session.device.get("tool").getAsString();
        var name=Component.translatable(kind.equals("editor")?"gui.slcatcityfacilities.road_editor":kind.equals("segment")?"gui.slcatcityfacilities.road_segment_edit":"item.slcatcityfacilities.road_"+kind);
        boolean custom=session.device.has("style")&&session.device.getAsJsonObject("style").get("id").getAsString().startsWith("custom_");
        Theme.soft(g,bodyLeft,bodyTop,bodyWidth,26,Theme.PANEL);
        Theme.icon(g,Icons.POLYLINE,bodyLeft+7,bodyTop+7,Theme.ACCENT_TEXT);
        g.drawString(font,Theme.elide(font,name.getString(),bodyWidth-(custom?90:30)),bodyLeft+24,bodyTop+4,Theme.TEXT,false);
        g.drawString(font,Theme.elide(font,Component.translatable("message.slcatcityfacilities.road_selected", session.device.getAsJsonArray("points").size()).getString(),bodyWidth-30),bodyLeft+24,bodyTop+15,Theme.MUTED,false);
        if(custom){String badge=Component.translatable("gui.slcatcityfacilities.road_custom").getString();int w=font.width(badge)+10;
            Theme.soft(g,bodyLeft+bodyWidth-w-5,bodyTop+7,w,12,Theme.ACCENT_SOFT);g.drawString(font,badge,bodyLeft+bodyWidth-w,bodyTop+9,Theme.ACCENT_TEXT,false);}
    }
    /** 续期仅检查原生连接存在，点位身份、工具和维度由服务端每次复核。 */
    @Override public void tick() {
        session.keepAlive(); if (minecraft.player == null || minecraft.level == null) onClose();
    }
    /** 取消明确丢弃预览；已放置的标记点不会被一起删除。 */
    @Override public void onClose() { RoadClient.clearDraft(); super.onClose(); }
}
