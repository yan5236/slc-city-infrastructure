package top.nanhaiblog.slcatcityfacilities.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import top.nanhaiblog.slcatcityfacilities.roadmarking.RoadArrows;
import top.nanhaiblog.slcatcityfacilities.roadmarking.RoadStyles;
import top.nanhaiblog.slcatcityfacilities.roadmarking.RoadRegion;
import top.nanhaiblog.slcatcityfacilities.roadmarking.RoadGraphics;
import top.nanhaiblog.slcatcityfacilities.client.ui.Theme;

/** 复用现有深灰外观的道路设置与候选列表；线段结束选择，其他对象保留独立草稿操作。 */
public final class RoadScreen extends ModernScreen {
    private int page;
    private boolean contourPage;
    private String[] textValues;
    private String[] regionValues,parkingValues,lineValues,graphicValues,repeatValues;
    private final java.util.Map<top.nanhaiblog.slcatcityfacilities.client.ui.FlatButton,java.util.UUID> candidates = new java.util.LinkedHashMap<>();
    /** 页面使用虚拟点会话，不假定当前位置有设备方块实体。 */
    public RoadScreen(EditorSession session) { super(Component.translatable("gui.slcatcityfacilities.road_title"), session); }
    /** 线段只提供结束选择；仍需预览的图形与区域保留完成、撤回及取消。 */
    @Override protected void init() {
        super.init();
        candidates.clear();
        regionValues=null;parkingValues=null;lineValues=null;textValues=null;graphicValues=null;repeatValues=null;
        String tool=session.device.get("tool").getAsString();boolean editor=tool.equals("editor");
        if (session.device.has("candidates") && !session.device.getAsJsonArray("candidates").isEmpty()) {
            panelWidth=Math.min(280,width-16);left=8;
            var candidates = session.device.getAsJsonArray("candidates");
            int perPage=Math.max(1,(footer-top-142)/24), start=page*perPage;
            for(int i=start;i<Math.min(candidates.size(),start+perPage);i++) {
                var point=candidates.get(i).getAsJsonObject(); var p=point.getAsJsonObject("position");
                double y=point.has("surfaceHeight")?point.get("surfaceHeight").getAsDouble()+point.get("offsetY").getAsDouble():p.get("y").getAsDouble();
                var label=Component.literal(String.format(java.util.Locale.ROOT,"%d · %.3f, %.3f, %.3f",i+1,p.get("x").getAsDouble(),y,p.get("z").getAsDouble()));
                var choice=button(label,left+10,top+92+(i-start)*24,panelWidth-20,false,()->submit(EditorSession.object("op","choose","point",point.get("id").getAsString())));
                this.candidates.put(choice,java.util.UUID.fromString(point.get("id").getAsString()));
            }
            if(page>0)button(Component.literal("←"),left+10,footer-48,40,false,()->{page--;rebuildWidgets();});
            if(start+perPage<candidates.size())button(Component.literal("→"),left+60,footer-48,40,false,()->{page++;rebuildWidgets();});
            button(Component.translatable("gui.cancel"),left+panelWidth-100,footer,90,false,this::onClose);
            return;
        }
        if (session.device.has("objects")&&!session.device.has("object")) {
            var objects = session.device.getAsJsonArray("objects");
            int perPage=Math.max(1,(footer-top-142)/24);
            page=Math.min(page,Math.max(0,(objects.size()-1)/perPage));
            int start=page*perPage;
            for (int i=start;i<Math.min(objects.size(),start+perPage);i++) {
                var object=objects.get(i).getAsJsonObject(); String kind=object.get("kind").getAsString();
                var label=kind.equals("segment") ? Component.translatable(editor?"gui.slcatcityfacilities.road_segment_edit":"gui.slcatcityfacilities.road_segment")
                        : Component.translatable("item.slcatcityfacilities.road_"+kind);
                var choice=label.copy().append(" "+(i+1));
                button(choice,left+10,top+92+(i-start)*24,panelWidth-20,false,()->{
                    var request=EditorSession.object("op",editor?"object":"commit","object",object.get("id").getAsString());
                    if(editor)preview(request);else submit(request);
                });
            }
            if(page>0)button(Component.literal("←"),left+10,footer-48,40,false,()->{page--;rebuildWidgets();});
            if(start+perPage<objects.size())button(Component.literal("→"),left+60,footer-48,40,false,()->{page++;rebuildWidgets();});
            if(editor) {
                button(Component.translatable("gui.cancel"),left+panelWidth-100,footer,90,false,this::onClose);return;
            }
        }
        String kind=session.device.has("objectKind")?session.device.get("objectKind").getAsString():tool;
        if(contourPage&&session.device.has("objectValue")){contour();return;}
        if(kind.startsWith("arrow_")||kind.startsWith("graphic_")&&RoadGraphics.Kind.valueOf(kind.substring(8).toUpperCase(java.util.Locale.ROOT)).prohibition()) {
            var size=RoadArrows.Size.valueOf(session.device.get("size").getAsString());
            button(Component.literal("GB 5768.3—2025 · "+size.length/100.0+" m"),left+10,top+92,210,false,()->{
                var values=RoadArrows.Size.values();
                session.request("road",EditorSession.object("op","size","size",values[(size.ordinal()+1)%values.length].name()),data->{
                    session.device=data;RoadClient.draft(session.token,data);rebuildWidgets();
                });
            });
        }
        if(kind.startsWith("region_parking"))parking();
        else if(kind.startsWith("region_")&&session.device.has("parameters"))parameters();
        if(session.device.has("objectValue")&&kind.startsWith("region_")&&RoadRegion.Kind.valueOf(kind.substring(7).toUpperCase(java.util.Locale.ROOT)).contour())
            button(Component.translatable("gui.slcatcityfacilities.road_contour"),left+10,top+172,300,false,()->{contourPage=true;page=0;rebuildWidgets();});
        if(session.device.has("style"))style();
        if(kind.startsWith("text"))text();
        if(kind.startsWith("repeat_"))repeat();
        if(kind.startsWith("graphic_")&&!RoadGraphics.Kind.valueOf(kind.substring(8).toUpperCase(java.util.Locale.ROOT)).prohibition())graphic();
        if (!RoadStyles.ALL.containsKey(session.device.get("tool").getAsString())) {
            button(Component.translatable("gui.slcatcityfacilities.road_commit"), left+10, footer, 90, true, () -> operation("commit"));
            if(kind.startsWith("text"))button(Component.translatable("gui.slcatcityfacilities.road_preview"),left+108,footer,110,false,()->previewText(session.device.getAsJsonObject("textSettings")));
            else button(Component.translatable("gui.slcatcityfacilities.road_undo"), left+108, footer, 110, false, () -> operation("undo"));
        }
        button(Component.translatable(RoadStyles.ALL.containsKey(session.device.get("tool").getAsString())
                ? "gui.slcatcityfacilities.road_end_selection" : "gui.cancel"), left+panelWidth-100, footer, 90, false, this::onClose);
    }
    /** 重复放置只设置组数与可编辑间距；表格间距和组内条数由标准操作保持，生成后各对象独立。 */
    private void repeat() {
        var settings=session.device.getAsJsonObject("repeatSettings");repeatValues=new String[]{settings.get("count").getAsString(),settings.get("gap").getAsString()};
        for(int i=0;i<2;i++){final int slot=i;field(repeatValues[i],left+10+i*150,top+112,140,6,value->repeatValues[slot]=value);}
        button(Component.translatable(settings.get("custom").getAsBoolean()?"gui.slcatcityfacilities.road_custom":"gui.slcatcityfacilities.road_standard"),left+10,top+140,190,false,()->{
            var next=settings.deepCopy();next.addProperty("custom",!settings.get("custom").getAsBoolean());var request=EditorSession.object("op","repeat");request.add("settings",next);preview(request);
        });
        button(Component.translatable("gui.slcatcityfacilities.road_preview"),left+208,top+140,100,true,()->{try{preview(repeatRequest());}catch(NumberFormatException invalid){session.error="error.slcatcityfacilities.road_geometry";}});
    }
    /** 重复操作确认读取当前输入，不隐式沿用较早预览的组数。 */
    private com.google.gson.JsonObject repeatRequest(){var settings=session.device.getAsJsonObject("repeatSettings").deepCopy();settings.addProperty("count",Integer.parseInt(repeatValues[0]));settings.addProperty("gap",Integer.parseInt(repeatValues[1]));var request=EditorSession.object("op","repeat");request.add("settings",settings);return request;}
    /** 图形外框宽长按毫米编辑，标准和自定义明确显示；没有固定尺寸的图形按场地范围核验。 */
    private void graphic() {
        var settings=session.device.getAsJsonObject("graphicSettings");graphicValues=new String[]{settings.get("width").getAsString(),settings.get("length").getAsString()};
        for(int i=0;i<2;i++){final int slot=i;field(graphicValues[i],left+10+i*150,top+112,140,6,value->graphicValues[slot]=value);}
        button(Component.translatable(settings.get("custom").getAsBoolean()?"gui.slcatcityfacilities.road_custom":"gui.slcatcityfacilities.road_standard"),left+10,top+140,190,false,()->{
            var next=settings.deepCopy();next.addProperty("custom",!settings.get("custom").getAsBoolean());var request=EditorSession.object("op","graphic");request.add("settings",next);preview(request);
        });
        button(Component.translatable("gui.slcatcityfacilities.road_preview"),left+208,top+140,100,true,()->{try{preview(graphicRequest());}catch(NumberFormatException invalid){session.error="error.slcatcityfacilities.road_geometry";}});
    }
    /** 预览和确认使用同一当前图形输入，不把未预览的字段丢弃。 */
    private com.google.gson.JsonObject graphicRequest(){var settings=session.device.getAsJsonObject("graphicSettings").deepCopy();settings.addProperty("width",Integer.parseInt(graphicValues[0]));settings.addProperty("length",Integer.parseInt(graphicValues[1]));var request=EditorSession.object("op","graphic");request.add("settings",settings);return request;}
    /** 独立轮廓页按坐标与序号编辑，移出引用保留世界点；插入点必须回到世界实际射线选取。 */
    private void contour() {
        var value=session.device.getAsJsonObject("objectValue");var refs=value.getAsJsonArray("points");
        var smooth=value.getAsJsonArray("smooth");int perPage=Math.max(1,(footer-top-150)/24);page=Math.min(page,Math.max(0,(refs.size()-1)/perPage));
        var coordinates=session.device.getAsJsonArray("objectPoints");
        int labelWidth=Math.max(60,panelWidth-220);
        for(int index=page*perPage;index<Math.min(refs.size(),(page+1)*perPage);index++) {
            final int slot=index;String id=refs.get(index).getAsString();int y=top+92+(index-page*perPage)*24;
            var point=coordinates.asList().stream().map(com.google.gson.JsonElement::getAsJsonObject).filter(p->p.get("id").getAsString().equals(id)).findFirst().orElseThrow().getAsJsonObject("position");
            String label=String.format(java.util.Locale.ROOT,"%d · %.2f, %.2f",index+1,point.get("x").getAsDouble(),point.get("z").getAsDouble());
            button(Component.literal(Theme.elide(font,label,labelWidth-8)),left+10,y,labelWidth,false,()->RoadClient.highlight(java.util.UUID.fromString(id)));
            button(Component.literal("←"),left+18+labelWidth,y,20,false,()->preview(EditorSession.object("op","contour","index",slot,"change","back")));
            button(Component.literal("→"),left+42+labelWidth,y,20,false,()->preview(EditorSession.object("op","contour","index",slot,"change","forward")));
            boolean curved=smooth.asList().stream().anyMatch(p->p.getAsString().equals(id));
            button(Component.translatable(curved?"gui.slcatcityfacilities.road_corner_smooth":"gui.slcatcityfacilities.road_corner_sharp"),left+66+labelWidth,y,50,false,()->preview(EditorSession.object("op","contour","index",slot,"change","smooth")));
            button(Component.translatable("gui.slcatcityfacilities.road_contour_remove"),left+120+labelWidth,y,50,false,()->preview(EditorSession.object("op","contour","index",slot,"change","remove")));
            button(Component.literal("+"),left+174+labelWidth,y,20,false,()->{
                if(session.busy)return;session.busy=true;session.request("road",EditorSession.object("op","contour_pick","index",slot),result->{session.busy=false;session.device=result;RoadClient.draft(session.token,result);minecraft.setScreen(null);});
            });
        }
        if(page>0)button(Component.literal("←"),left+10,footer-40,40,false,()->{page--;rebuildWidgets();});
        if((page+1)*perPage<refs.size())button(Component.literal("→"),left+60,footer-40,40,false,()->{page++;rebuildWidgets();});
        button(Component.translatable("gui.back"),left+10,footer,90,false,()->{contourPage=false;rebuildWidgets();});
        button(Component.translatable("gui.slcatcityfacilities.road_commit"),left+108,footer,90,true,()->operation("commit"));
        button(Component.translatable("gui.cancel"),left+panelWidth-100,footer,90,false,this::onClose);
    }
    /** 文字保留原生中文输入，单字尺寸与字间距分开；字体、排版及自定义切换只更新待确认草稿。 */
    private void text() {
        var data=session.device.getAsJsonObject("textSettings");
        textValues=new String[]{session.device.get("text").getAsString(),data.get("height").getAsString(),data.get("width").getAsString(),data.get("gap").getAsString()};
        field(textValues[0],left+10,top+92,300,64,value->textValues[0]=value);
        for(int i=1;i<4;i++){final int index=i;field(textValues[i],left+10+(i-1)*100,top+130,90,6,value->textValues[index]=value);}
        button(Component.literal(data.get("font").getAsString().equals("MINECRAFT")?"Minecraft":"Noto Sans CJK"),left+10,top+156,110,false,()->{
            var next=data.deepCopy();next.addProperty("font",data.get("font").getAsString().equals("MINECRAFT")?"NOTO":"MINECRAFT");previewText(next);
        });
        button(Component.translatable(data.get("vertical").getAsBoolean()?"gui.slcatcityfacilities.road_vertical":"gui.slcatcityfacilities.road_horizontal"),left+128,top+156,80,false,()->{
            var next=data.deepCopy();next.addProperty("vertical",!data.get("vertical").getAsBoolean());previewText(next);
        });
        button(Component.translatable(data.get("custom").getAsBoolean()?"gui.slcatcityfacilities.road_custom":"gui.slcatcityfacilities.road_standard"),left+216,top+156,94,false,()->{
            var next=data.deepCopy();next.addProperty("custom",!data.get("custom").getAsBoolean());previewText(next);
        });
        if(session.device.get("textKind").getAsString().equals("GENERAL")||session.device.get("textKind").getAsString().equals("TIME")||data.get("custom").getAsBoolean())
            button(Component.translatable(data.get("color").getAsInt()==0xffffff?"gui.slcatcityfacilities.road_text_white":"gui.slcatcityfacilities.road_text_yellow"),left+10,top+184,300,false,()->{var next=data.deepCopy();next.addProperty("color",data.get("color").getAsInt()==0xffffff?0xffd52a:0xffffff);previewText(next);});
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
        for(int i=0;i<4;i++) {
            final int index=i;values[i]=settings.get(keys[i]).getAsString();
            var input=field(values[i],left+10+i*75,top+112,65,6,value->values[index]=value);
            if(i==3&&session.device.has("object"))input.setEditable(false);
        }
        button(Component.translatable("gui.slcatcityfacilities.road_preview"),left+10,top+140,100,true,()->{
            try {var next=new com.google.gson.JsonObject();for(int i=0;i<4;i++)next.addProperty(keys[i],Integer.parseInt(values[i]));
                next.addProperty("custom",settings.get("custom").getAsBoolean()||session.device.getAsJsonObject("parameters").get("custom").getAsBoolean());
                var request=EditorSession.object("op","parking");request.add("parking",next);preview(request);
            }catch(NumberFormatException invalid){session.error="error.slcatcityfacilities.road_geometry";}
        });
        var parameters=session.device.getAsJsonObject("parameters");int width=parameters.get("width").getAsInt();
        button(Component.translatable("gui.slcatcityfacilities.road_parking_line",width),left+118,top+140,105,false,()->{
            int next=width==60?80:width==80?100:60;var data=parameters.deepCopy();data.addProperty("width",next);data.addProperty("border",next);
            var request=EditorSession.object("op","parameters");request.add("parameters",data);preview(request);
        });
        button(Component.translatable(parameters.get("custom").getAsBoolean()?"gui.slcatcityfacilities.road_mode_custom":"gui.slcatcityfacilities.road_mode_standard"),left+231,top+140,73,false,()->{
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
        for(int i=0;i<3;i++) {
            final int index=i;
            field(inputs[i],left+10+i*100,top+112,90,6,value->inputs[index]=value);
        }
        button(Component.translatable(data.get("custom").getAsBoolean()?"gui.slcatcityfacilities.road_custom":"gui.slcatcityfacilities.road_standard"),left+10,top+140,190,false,()->{
            var next=data.deepCopy();next.addProperty("custom",!data.get("custom").getAsBoolean());
            var request=EditorSession.object("op","parameters");request.add("parameters",next);preview(request);
        });
        button(Component.translatable("gui.slcatcityfacilities.road_preview"),left+208,top+140,100,true,()->{
            try {
                var next=data.deepCopy();for(int i=0;i<3;i++)next.addProperty(new String[]{"width","gap","border"}[i],Integer.parseInt(inputs[i]));
                var request=EditorSession.object("op","parameters");request.add("parameters",next);preview(request);
            }catch(NumberFormatException invalid){session.error="error.slcatcityfacilities.road_geometry";}
        });
    }
    /** 路径连接器与已选线段共享最小参数入口，保留线带左右位置和颜色，修改后标为自定义。 */
    private void style() {
        var bands=session.device.getAsJsonObject("style").getAsJsonArray("bands");
        var band=bands.asList().stream().map(com.google.gson.JsonElement::getAsJsonObject).filter(b->b.get("dash").getAsInt()>0).findFirst().orElse(bands.get(0).getAsJsonObject());
        String gapText=String.format(java.util.Locale.ROOT,"%.3f",band.get("gap").getAsDouble());
        String[] values={band.get("width").getAsString(),band.get("dash").getAsString(),gapText};lineValues=values;
        for(int i=0;i<3;i++){final int index=i;var input=field(values[i],left+10+i*100,top+112,90,i==2?12:6,value->values[index]=value);if(i>0&&band.get("dash").getAsInt()==0)input.setEditable(false);}
        button(Component.translatable("gui.slcatcityfacilities.road_custom_preview"),left+10,top+140,300,false,()->{
            try {preview(lineRequest());}
            catch(NumberFormatException invalid){session.error="error.slcatcityfacilities.road_geometry";}
        });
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
    /** 展示工具与点数，候选悬停和键盘焦点更新世界高亮；图形与区域预览仍由世界渲染负责。 */
    @Override public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        if(!candidates.isEmpty())RoadClient.highlight(candidates.entrySet().stream().filter(e->e.getKey().isHoveredOrFocused()).map(java.util.Map.Entry::getValue).findFirst().orElse(null));
        String kind=session.device.has("objectKind")?session.device.get("objectKind").getAsString():session.device.get("tool").getAsString();
        var name=Component.translatable(kind.equals("editor")?"gui.slcatcityfacilities.road_editor":kind.equals("segment")?"gui.slcatcityfacilities.road_segment_edit":"item.slcatcityfacilities.road_"+kind);
        if(session.device.has("style")&&session.device.getAsJsonObject("style").get("id").getAsString().startsWith("custom_"))name=name.copy().append(" · ").append(Component.translatable("gui.slcatcityfacilities.road_custom"));
        g.drawString(font,name,left+12,top+40,0xffffffff,false);
        g.drawString(font, Component.translatable("message.slcatcityfacilities.road_selected", session.device.getAsJsonArray("points").size()), left+12, top+64, 0xffcccccc, false);
        if(session.device.has("object")||!session.device.has("objects")) {
            if(kind.startsWith("text"))g.drawString(font,Component.translatable("gui.slcatcityfacilities.road_text_dimensions"),left+10,top+116,0xffcccccc,false);
            else if(kind.startsWith("region_parking"))g.drawString(font,Component.translatable("gui.slcatcityfacilities.road_parking_dimensions"),left+10,top+96,0xffcccccc,false);
            else if(session.device.has("parameters"))g.drawString(font,Component.translatable("gui.slcatcityfacilities.road_region_dimensions"),left+10,top+96,0xffcccccc,false);
            else if(graphicValues!=null)g.drawString(font,Component.translatable("gui.slcatcityfacilities.road_graphic_dimensions"),left+10,top+96,0xffcccccc,false);
            else if(repeatValues!=null)g.drawString(font,Component.translatable("gui.slcatcityfacilities.road_repeat_dimensions"),left+10,top+96,0xffcccccc,false);
            else if(session.device.has("style"))g.drawString(font,Component.translatable("gui.slcatcityfacilities.road_line_dimensions"),left+10,top+96,0xffcccccc,false);
        }
    }
    /** 续期仅检查原生连接存在，点位身份、工具和维度由服务端每次复核。 */
    @Override public void tick() {
        session.keepAlive(); if (minecraft.player == null || minecraft.level == null) onClose();
    }
    /** 取消明确丢弃预览；已放置的标记点不会被一起删除。 */
    @Override public void onClose() { RoadClient.clearDraft(); super.onClose(); }
}
