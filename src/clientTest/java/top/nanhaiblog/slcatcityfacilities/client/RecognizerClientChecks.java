package top.nanhaiblog.slcatcityfacilities.client;

import java.nio.ByteOrder;
import com.mojang.blaze3d.vertex.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.SubmitNodeStorage;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.state.CameraRenderState;
import net.minecraft.util.FormattedCharSequence;

/** 在真实客户端检查三款模型的所有旋转和状态，以及可翻译的文本提交。 */
public final class RecognizerClientChecks {
    /** 检查入口无需实例。 */
    private RecognizerClientChecks() {}
    /** 执行三款生产渲染，核对四态灯色、灯面亮度、文字数量与边界及最小窗口下的型号按钮。 */
    public static void verify() {
        var renderer = new RecognizerRenderer(null);
        for (int kind=0;kind<2;kind++) for (int model=0;model<3;model++) for (int angle=0;angle<72;angle++) for (int status=0;status<4;status++) {
            var state = renderer.createRenderState(); state.model=model; state.rotation=-angle*5; state.status=status; state.light=0x00B00090;
            state.cardReader=kind==1;
            var templates=new top.nanhaiblog.slcatcityfacilities.parking.ParkingText();
            for(int row=0;row<4;row++){state.lines[row]=templates.line(status,row,java.util.Map.of("时间","12:34:56","车牌","粤B16888","车辆类型","常驻车","余位","12","原因","车位已满"));state.colors[row]=templates.color(status,row);}
            state.origin=new net.minecraft.core.BlockPos(10,20,30);
            state.gate=state.origin.offset(5,2,3);state.server=state.origin.offset(-4,1,6);
            var collector = new Collector(model, status, state.cardReader);
            renderer.submit(state,new PoseStack(),collector,new CameraRenderState());
            if (collector.batches!=(!state.cardReader && model==2 ? 1 : 2) || collector.lines!=(state.cardReader?0:4) || collector.links!=2) throw new AssertionError("Reader geometry, lamp or text missing");
        }
        var screen = new ModelVariantScreen(new EditorSession(java.util.UUID.randomUUID(), snapshot()));
        screen.init(320,240);
        var widgets = screen.children().stream().filter(net.minecraft.client.gui.components.AbstractWidget.class::isInstance)
                .map(net.minecraft.client.gui.components.AbstractWidget.class::cast).toList();
        if (widgets.size()!=4) throw new AssertionError("Expected three models and cancel");
        for (var w:widgets) if (w.getX()<0 || w.getY()<0 || w.getX()+w.getWidth()>320 || w.getY()+w.getHeight()>240
                || w.getMessage().getString().startsWith("model.slcat")) throw new AssertionError("Model button layout/localization failed");
        System.out.println("PASS reader client: 1728 poses, six models, collision envelopes, state lamps, links and model GUI");
    }
    /** 构造截图和布局检查共用的服务端快照形状，保留三款真实翻译键。 */
    public static com.google.gson.JsonObject snapshot() {
        var data=EditorSession.object("pos",0L,"kind","model","identity","fixture","model",0,"revision",0);
        var names=new com.google.gson.JsonArray();
        for (String name:java.util.List.of("integrated","post","gold")) names.add("model.slcatcityfacilities.recognizer."+name);
        data.add("models",names);
        var previews=new com.google.gson.JsonArray();
        for (String suffix:java.util.List.of("","_post","_gold")) previews.add("slcatcityfacilities:textures/gui/models/license_plate_recognizer"+suffix+".png");
        data.add("previews",previews); return data;
    }
    /** 捕获实际生产渲染提交，不重写被测的模型变换算法。 */
    private static final class Collector extends SubmitNodeStorage {
        private final int model, status;
        private final boolean cardReader;
        private int batches, lines, links;
        /** 保存型号与预期状态，独立核对生产提交的顶点颜色。 */
        Collector(int model, int status, boolean cardReader) { this.model=model; this.status=status; this.cardReader=cardReader; }
        /** 使用真实缓冲校验机身环境光，以及独立灯面批次的四态 RGB、满亮度与无方向光材质。 */
        @Override public void submitCustomGeometry(PoseStack poses, RenderType type, SubmitNodeCollector.CustomGeometryRenderer render) {
            if(type==net.minecraft.client.renderer.rendertype.RenderTypes.lines()) {
                verifyLink(poses,type,render);return;
            }
            batches++;
            try (var allocator=new ByteBufferBuilder(65536)) {
                var buffer=new BufferBuilder(allocator,type.mode(),type.format()); render.render(poses.last(),buffer);
                try (var mesh=buffer.buildOrThrow()) {
                    boolean lamp = batches==2;
                    int count=lamp ? (model==0 ? 17 : 28)*4 : (model==1 ? 24 : 22)*24+(model==2 ? 0 : 4);
                    if(cardReader) count=lamp?24:(model==0?13:15)*24;
                    if (mesh.drawState().vertexCount()!=count) throw new AssertionError("Recognizer cubes missing");
                    if (lamp && type!=SignalDigitRenderType.forTexture(top.nanhaiblog.slcatcityfacilities.compat.Ids.of("slcatcityfacilities",
                            "textures/block/"+(cardReader?"parking_card_reader"+(model==1?"_silver":model==2?"_orange":""):"license_plate_recognizer"+(model==1?"_post":""))+".png"))) throw new AssertionError("Lamp must use unshaded depth-tested material");
                    var bytes=mesh.vertexBuffer().order(ByteOrder.nativeOrder()); int stride=type.format().getVertexSize();
                    int position=type.format().getOffset(VertexFormatElement.POSITION), uv=type.format().getOffset(VertexFormatElement.UV0);
                    int light=type.format().getOffset(VertexFormatElement.UV2);
                    int color=type.format().getOffset(VertexFormatElement.COLOR);
                    for (int i=0;i<count;i++) {
                        int at=i*stride; float x=bytes.getFloat(at+position), y=bytes.getFloat(at+position+4), z=bytes.getFloat(at+position+8);
                        float min=(cardReader?2:3)/16F,max=(cardReader?14:13)/16F;
                        if (!Float.isFinite(x+y+z) || x<min || x>max || z<min || z>max || y<0 || y>2)
                            throw new AssertionError("Model outside two-block collision envelope");
                        if (bytes.getInt(at+light)!=(lamp ? 0xF000F0 : 0x00B00090)) throw new AssertionError("Incorrect lamp/cabinet lighting");
                        int expected=lamp ? new int[]{0xFFFF5555,0xFF55FF88,0xFFFF5555,0xFFFF5555}[status] : 0xFFFFFFFF;
                        for (int k=0;k<4;k++) {
                            int shift=k==3 ? 24 : 16-k*8;
                            if (Byte.toUnsignedInt(bytes.get(at+color+k))!=((expected>>>shift)&255)) throw new AssertionError("Lamp color does not match status "+status);
                        }
                        for (int k=0;k<2;k++) { float value=bytes.getFloat(at+uv+k*4); if(value<0 || value>1) throw new AssertionError("Invalid UV"); }
                    }
                }
            }
        }
        /** 实际线缓冲必须连向主机与服务器，角度变化不得旋转世界端点。 */
        private void verifyLink(PoseStack poses,RenderType type,SubmitNodeCollector.CustomGeometryRenderer render) {
            float[] end=links++==0?new float[]{5.5F,2.9F,3.5F}:new float[]{-3.5F,1.9F,6.5F};
            try(var allocator=new ByteBufferBuilder(4096)) {
                var buffer=new BufferBuilder(allocator,type.mode(),type.format());render.render(poses.last(),buffer);
                try(var mesh=buffer.buildOrThrow()) {
                    var bytes=mesh.vertexBuffer().order(ByteOrder.nativeOrder());int stride=type.format().getVertexSize();
                    int offset=type.format().getOffset(VertexFormatElement.POSITION),count=mesh.drawState().vertexCount();
                    if(count<2)throw new AssertionError("Connection vertices missing");
                    for(int axis=0;axis<3;axis++) {
                        if(Math.abs(bytes.getFloat(offset+axis*4)-new float[]{.5F,.9F,.5F}[axis])>.0001F
                                || Math.abs(bytes.getFloat((count-1)*stride+offset+axis*4)-end[axis])>.0001F)
                            throw new AssertionError("Parking link endpoints rotated or misplaced");
                    }
                }
            }
        }
        /** 检查翻译与字体边界；含贴图 P 的型号禁止重复提交居中的 P，所有文字启用深度测试。 */
        @Override public void submitText(PoseStack poses,float x,float y,FormattedCharSequence text,boolean shadow,Font.DisplayMode mode,int light,int color,int background,int outline) {
            int expected=(lines==0 || lines==3 || (status==2 && lines==2))?0xFFFF5555:0xFF55FF88;
            if(color!=expected)throw new AssertionError("Default text must retain mixed red/green rows");
            lines++;
            StringBuilder value=new StringBuilder(); text.accept((index,style,point)->{value.appendCodePoint(point);return true;});
            if (model!=2 && value.toString().equals("P")) throw new AssertionError("Parking icon must come from the original header texture");
            if (value.toString().startsWith("display.slcat") || mode!=Font.DisplayMode.NORMAL || light!=0xF000F0)
                throw new AssertionError("Text must be translated, full-bright and depth-tested");
            for (float end:new float[]{x,x+Minecraft.getInstance().font.width(text)}) {
                var point=poses.last().pose().transformPosition(new org.joml.Vector3f(end,y,0));
                if(point.x<0 || point.x>1 || point.z<0 || point.z>1 || point.y<0 || point.y>2) throw new AssertionError("Text escaped model bounds");
            }
        }
    }
}
