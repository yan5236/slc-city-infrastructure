package top.nanhaiblog.slcatcityfacilities.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import top.nanhaiblog.slcatcityfacilities.client.ui.Theme;
import top.nanhaiblog.slcatcityfacilities.compat.Ids;
import top.nanhaiblog.slcatcityfacilities.control.InteractionRange;

/** 独立图片选择界面：模型预览卡片为主体，点击即选，保留原生键盘焦点与旁白。 */
@SuppressWarnings("CommentedOutCode") // Stonecutter 保留旧版原生背景入口的条件代码。
public final class ModelVariantScreen extends Screen {
    public final EditorSession session;
    private int page, left, top, panelWidth, panelHeight;
    /** 保存服务端型号快照，预览图片和名称由设备契约提供。 */
    public ModelVariantScreen(EditorSession session) {
        super(Component.translatable("gui.slcatcityfacilities.models")); this.session = session;
    }
    /** 每页最多三张图片卡片；按窗口压缩图片区域，名称与关闭入口始终可见。 */
    @Override protected void init() {
        panelWidth = Math.min(580, width - 24); panelHeight = Math.min(310, height - 24);
        left = (width - panelWidth)/2; top = (height - panelHeight)/2;
        var names = session.device.getAsJsonArray("models");
        var previews = session.device.getAsJsonArray("previews");
        page = Math.max(0, Math.min(page, (names.size()-1)/3));
        int count = Math.min(3, names.size()-page*3), gap = 8, cardWidth = (panelWidth-24-gap*(count-1))/count;
        for (int i=0;i<count;i++) {
            int index = page*3+i;
            String[] texture = previews.get(index).getAsString().split(":",2);
            addRenderableWidget(new PreviewCard(left+12+i*(cardWidth+gap),top+43,cardWidth,panelHeight-78,
                    Component.translatable(names.get(index).getAsString()), Ids.of(texture[0],texture[1]),
                    index==session.device.get("model").getAsInt(), () -> select(index)));
        }
        addRenderableWidget(Button.builder(Component.translatable("gui.cancel"), button -> onClose())
                .bounds(left+panelWidth-72,top+panelHeight-26,60,18).build());
        if (page>0) addRenderableWidget(Button.builder(Component.literal("<"), button -> { page--; rebuildWidgets(); })
                .bounds(left+12,top+panelHeight-26,22,18).build());
        if ((page+1)*3<names.size()) addRenderableWidget(Button.builder(Component.literal(">"), button -> { page++; rebuildWidgets(); })
                .bounds(left+38,top+panelHeight-26,22,18).build());
    }
    /** 一次只发送一个选择请求，服务器确认后关闭，失败保留画面与错误信息。 */
    private void select(int index) {
        if (session.busy) return;
        session.busy=true;
        session.request("model", EditorSession.object("model",index,"revision",session.device.get("revision").getAsLong()),
                ignored -> minecraft.setScreen(null));
    }
    /** 绘制画廊背景与标题，卡片承担主要视觉内容，不复用配置表单布局。 */
    @Override public void render(GuiGraphics g,int mouseX,int mouseY,float partialTick) {
        g.fill(0,0,width,height,0xB510141B);
        g.fill(left,top,left+panelWidth,top+panelHeight,0xFF151C26);
        g.fill(left,top,left+panelWidth,top+1,0xFF334757);
        g.drawString(font,title,left+12,top+12,0xFFF0F5F7,false);
        g.drawString(font,Component.translatable("gui.slcatcityfacilities.models_hint"),left+12,top+27,0xFF8FADB9,false);
        if (!session.error.isEmpty()) g.drawString(font,Theme.elide(font,UiText.error(session.error).getString(),panelWidth-96),left+12,top+panelHeight-20,0xFFFF9292,false);
        super.render(g,mouseX,mouseY,partialTick);
    }
    //? if >=1.20.4 && <1.21.11 {
    /*// 旧版父类会追加背景，画廊已经绘制过遮罩。
    @Override public void renderBackground(GuiGraphics g,int mouseX,int mouseY,float partialTick) {}
    *///?}
    /** 选图期间自动续期；玩家离开或目标被替换时退出，服务端仍独立校验每个请求。 */
    @Override public void tick() {
        session.keepAlive();
        if (minecraft.player==null || minecraft.level==null || !InteractionRange.within(minecraft.player,session.pos,1)) { onClose(); return; }
        if (!(minecraft.level.getBlockEntity(session.pos) instanceof top.nanhaiblog.slcatcityfacilities.model.ModelVariantTarget target)
                || !target.identity().equals(session.device.get("identity").getAsString())) onClose();
    }
    /** 取消只关闭界面，不提交外观变化。 */
    @Override public void onClose() {
        if (minecraft.getConnection()!=null) session.request("abort",new com.google.gson.JsonObject(),ignored -> {});
        super.onClose();
    }
    /** 多人世界在选图期间继续运行。 */
    @Override public boolean isPauseScreen() { return false; }

    /** 图片卡片继承原生按钮语义，整张预览可点击，当前型号与焦点分别提示。 */
    private static final class PreviewCard extends Button {
        private final Identifier texture;
        private final boolean selected;
        /** 保存图片、名称和动作，尺寸由画廊计算。 */
        PreviewCard(int x,int y,int width,int height,Component name,Identifier texture,boolean selected,Runnable action) {
            super(x,y,width,height,name,ignored -> action.run(),DEFAULT_NARRATION);
            this.texture=texture; this.selected=selected;
        }
        /** 按比例展示完整源预览，名称自动换行，选中描边和悬停底色不遮住模型。 */
        @Override
        //? if >=1.21.11 {
        protected void renderContents(GuiGraphics g,int mouseX,int mouseY,float partialTick) {
        //?} else {
        /*protected void renderWidget(GuiGraphics g,int mouseX,int mouseY,float partialTick) {
        *///?}
            int x=getX(),y=getY(),w=getWidth(),h=getHeight();
            int border=selected ? 0xFF5DC6BD : isHoveredOrFocused() ? 0xFF779CAE : 0xFF30414D;
            g.fill(x,y,x+w,y+h,border); g.fill(x+1,y+1,x+w-1,y+h-1,isHoveredOrFocused() ? 0xFF253642 : 0xFF1C2933);
            int imageHeight=h-38, imageWidth=Math.min(w-12,imageHeight*750/950);
            imageHeight=imageWidth*950/750;
            //? if >=1.21.11 {
            g.blit(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED,texture,x+(w-imageWidth)/2,y+3,0,0,imageWidth,imageHeight,750,950,750,950);
            //?} else {
            /*g.blit(texture,x+(w-imageWidth)/2,y+3,imageWidth,imageHeight,0,0,750,950,750,950);
            *///?}
            var font=Minecraft.getInstance().font;
            var lines=font.split(getMessage(),w-12);
            int textY=y+h-30;
            for (int i=0;i<Math.min(2,lines.size());i++) g.drawString(font,lines.get(i),x+(w-font.width(lines.get(i)))/2,textY+i*10,0xFFE5EFF2,false);
            if (selected) g.fill(x+6,y+6,x+10,y+10,0xFF5DC6BD);
        }
    }
}
