package top.nanhaiblog.slcatcityfacilities.client.ui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;

/** 紧凑工具动作，复用原生按钮输入和旁白；只在悬停或焦点时绘制背景。 */
public final class ToolbarButton extends Button {
    /** 固定十八像素高，完整名称保留在提示中，窄工具栏仍能识别操作。 */
    public ToolbarButton(int x,int y,int width,Component label,Runnable action){
        super(x,y,width,18,label,ignored->action.run(),DEFAULT_NARRATION);setTooltip(Tooltip.create(label));
    }
    /** 工具与页签保持不同轮廓：工具悬停矩形，页签始终保留整条基线。 */
    @Override
    //? if >=1.21.11 {
    protected void renderContents(GuiGraphics g,int mouseX,int mouseY,float tick){
    //?} else {
    /*protected void renderWidget(GuiGraphics g,int mouseX,int mouseY,float tick){
    *///?}
        if(isHoveredOrFocused())g.fill(getX(),getY(),getX()+getWidth(),getY()+getHeight(),Theme.CONTROL);
        var font=Minecraft.getInstance().font;
        g.drawCenteredString(font,Theme.elide(font,getMessage().getString(),getWidth()-6),getX()+getWidth()/2,getY()+5,active?Theme.TEXT:Theme.MUTED);
        if(isFocused())g.fill(getX()+2,getY()+getHeight()-1,getX()+getWidth()-2,getY()+getHeight(),Theme.MUTED);
    }
}
