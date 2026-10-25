package top.nanhaiblog.slcatcityfacilities.client.ui;

import java.util.List;
import java.util.function.IntConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.network.chat.Component;
//? if >=1.21.11 {
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.KeyEvent;
//?}

/** 独立页签控件：连续基线与选中下划线表示页面，不使用操作按钮的填充外观。 */
public final class TabBar extends AbstractWidget {
    private final List<Component> labels;
    private final IntConsumer choose;
    private int selected;
    /** 页签共享一个键盘焦点；回调负责切换内容，选中索引必须在标签范围内。 */
    public TabBar(int x,int y,int width,int height,List<Component> labels,int selected,IntConsumer choose){
        super(x,y,width,height,labels.get(selected));this.labels=List.copyOf(labels);this.selected=selected;this.choose=choose;
    }
    /** 文本与底线是唯一常驻装饰，悬停和键盘焦点使用轻量背景提示。 */
    @Override protected void renderWidget(GuiGraphics g,int mouseX,int mouseY,float tick){
        var font=Minecraft.getInstance().font;
        g.fill(getX(),getY()+getHeight()-1,getX()+getWidth(),getY()+getHeight(),Theme.CONTROL);
        for(int i=0;i<labels.size();i++){
            int x=getX()+i*getWidth()/labels.size(),end=getX()+(i+1)*getWidth()/labels.size();
            if(isMouseOver(mouseX,mouseY)&&mouseX>=x&&mouseX<end||isFocused()&&i==selected)
                g.fill(x,getY(),end,getY()+getHeight()-2,Theme.PANEL);
            g.drawCenteredString(font,Theme.elide(font,labels.get(i).getString(),end-x-8),(x+end)/2,getY()+(getHeight()-9)/2,i==selected?Theme.TEXT:Theme.MUTED);
            if(i==selected)g.fill(x+4,getY()+getHeight()-2,end-4,getY()+getHeight(),0xff79afd7);
        }
    }
    /** 点击命中页签，重复点击当前页不重建内容。 */
    //? if >=1.21.11 {
    @Override public void onClick(MouseButtonEvent event,boolean doubleClick){select((int)((event.x()-getX())*labels.size()/getWidth()));}
    //?} else if neoforge {
    /*@Override public void onClick(double x,double y,int button){select((int)((x-getX())*labels.size()/getWidth()));}
    *///?} else {
    /*@Override public void onClick(double x,double y){select((int)((x-getX())*labels.size()/getWidth()));}
    *///?}
    /** 左右方向键切换页签，其他按键保留给原生焦点遍历。 */
    //? if >=1.21.11 {
    @Override public boolean keyPressed(KeyEvent event){return key(event.key());}
    //?} else {
    /*@Override public boolean keyPressed(int key,int scan,int modifiers){return key(key);}
    *///?}
    /** 只响应已聚焦页签栏，边界处保持当前页面。 */
    private boolean key(int key){if(!isFocused()||key!=262&&key!=263)return false;select(Math.max(0,Math.min(labels.size()-1,selected+(key==262?1:-1))));return true;}
    /** 同步选中语义后通知页面；回调可替换整个内容区域。 */
    private void select(int index){if(index<0||index>=labels.size()||index==selected)return;selected=index;setMessage(labels.get(index));choose.accept(index);}
    /** 旁白明确读出页签位置和左右键操作，不把标签描述成执行按钮。 */
    @Override protected void updateWidgetNarration(NarrationElementOutput output){
        output.add(NarratedElementType.TITLE,Component.translatable("gui.slcatcityfacilities.tabs",labels.get(selected),selected+1,labels.size()));
        output.add(NarratedElementType.USAGE,Component.translatable("gui.slcatcityfacilities.tab_navigation"));
    }
}
