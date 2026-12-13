package top.nanhaiblog.slcatcityfacilities.vehicle;

import java.util.List;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.gui.*;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

/** 当前车型的六色选择器和驾驶仪表，共用离线图集。 */
public final class Garage extends Screen {
    private static final Identifier DIAL=Identifier.fromNamespaceAndPath(Vehicles.ID,"textures/gui/s7.png");
    private static final Identifier DIGITS=Identifier.fromNamespaceAndPath(Vehicles.ID,"textures/gui/s7_digits.png");
    private static final String[] PAINT={"熔橙","钴蓝","珍珠白","碧绿","石墨黑","石榴红"};
    private List<MotorPool.Entry> rows;
    private boolean mine;
    private int page;
    /** 收到服务器私有车单后重建按钮，首屏仍保留快捷选色。 */
    void receive(List<MotorPool.Entry> values){rows=values;page=0;rebuildWidgets();}
    /** 设置读屏标题，打开后不自动进入部署。 */
    public Garage(){super(Component.literal("选择车辆"));}
    private static final Identifier SHOWROOM=Identifier.fromNamespaceAndPath(Vehicles.ID,"textures/gui/s7_showroom.png");
    /** 车单经网络返回，单机也必须保持集成服务器运行以便接收。 */
    public boolean isPauseScreen(){return false;}
    /** 车漆按钮共用原版键鼠和读屏机制，左侧色块对应实车材质。 */
    private final class Swatch extends Button {
        private final int index;
        /** 按车漆顺序纵向排布，确认时只保存当前槽和颜色。 */
        Swatch(int x,int y,int i){
            super(x,y,83,18,Component.literal(PAINT[i]),button->{
                CarClient.preview(i,null);
                Garage.this.onClose();
            },DEFAULT_NARRATION);
            index=i;
        }
        /** 高亮当前焦点，并绘制不会随字体变化的实际色标。 */
        protected void renderContents(GuiGraphics g,int mx,int my,float t){
            int x=getX(),y=getY();
            boolean focus=isHoveredOrFocused();
            g.fill(x,y,x+83,y+18,focus?0xffdeefff:0xff242e3b);
            g.fill(x+4,y+4,x+20,y+14,0xff000000|CarRender.COLORS[index]);
            g.drawString(Garage.this.font,getMessage(),x+27,y+5,focus?0xff101722:0xffeef3fd,false);
            if(focus)g.drawString(Garage.this.font,">",x+72,y+5,0xff172233,false);
        }
    }
    /** 个人车库每页五辆，选择时保留对应凭据，不能通过新车通道传入配件。 */
    private final class Saved extends Button {
        final MotorPool.Entry entry;
        /** 用真实回收序号区分同漆同款车，并将按钮绑定到该条记录。 */
        Saved(int x,int y,MotorPool.Entry e){
            super(x,y,270,22,Component.literal("曜隼 S7 R  /  "+PAINT[e.paint()]),b->{
                CarClient.preview(e.paint(),e);Garage.this.onClose();
            },DEFAULT_NARRATION);
            entry=e;
        }
        /** 显示车漆、功率、极速及唯一编号的末四位。 */
        protected void renderContents(GuiGraphics g,int mx,int my,float t){
            int x=getX(),y=getY();var kit=Tune.load(entry.kit());
            g.fill(x,y,x+270,y+22,isHoveredOrFocused()?0xff354a60:0xff1c2938);
            g.fill(x,y,x+4,y+22,0xff000000|CarRender.COLORS[entry.paint()]);
            g.drawString(font,getMessage(),x+9,y+7,-1,false);
            g.drawString(font,kit.power()+" PS   "+kit.top()+" km/h",x+103,y+7,0xffccff41,false);
            g.drawString(font,"#%04X".formatted(entry.key()&65535),x+234,y+7,0xff95aabf,false);
        }
    }
    /** 新车显示六色，回收车按私有车单分页，每次切换移除上一页的交互区域。 */
    protected void init(){
        if(mine){
            if(rows!=null)for(int i=0;i<5&&page*5+i<rows.size();i++)
                addRenderableWidget(new Saved(width/2-135,height/2-58+i*25,rows.get(page*5+i)));
            return;
        }
        for(int i=0;i<6;i++)addRenderableWidget(new Swatch(width/2+53,height/2-61+i*21,i));
    }
    /** 处理两个页签和翻页热区，其余点击交给原版按钮。 */
    public boolean mouseClicked(MouseButtonEvent e,boolean twice){
        double x=e.x()-width/2,y=e.y()-height/2;
        if(e.button()==0&&y>=-92&&y<-68&&x>=-136&&x<20){
            mine=x>=-66;page=0;rebuildWidgets();return true;
        }
        if(mine&&rows!=null&&e.button()==0&&y>=70&&y<94&&x>=52&&x<140){
            page=Math.clamp(page+(x<95?-1:1),0,Math.max(0,(rows.size()-1)/5));rebuildWidgets();return true;
        }
        return super.mouseClicked(e,twice);
    }
    /** 新车目录直接展示左前方拍摄的 R3 图，完整映射原图 UV，个人页仅列车单与色标。 */
    public void render(GuiGraphics g,int mx,int my,float t){
        int x=width/2,y=height/2;
        g.fill(x-148,y-95,x+148,y+95,0xf8101620);
        g.fill(x-148,y-95,x-145,y-68,0xff47d8ff);
        g.drawString(font,"新车目录",x-133,y-84,mine?0xff92a3b9:-1);
        g.drawString(font,"我的车辆"+(rows==null?"":"  "+rows.size()),x-61,y-84,mine?-1:0xff92a3b9);
        int tab=x+(mine?-62:-134);
        g.fill(tab,y-71,tab+54,y-69,0xffcaff38);
        if(mine){
            if(rows==null||rows.isEmpty())g.drawCenteredString(font,rows==null?"读取中…":"用回收器回收改装车后，会保存在这里",x,y,0xffb1c6d6);
            g.drawString(font,"选择车辆预览    /    右键部署",x-135,y+78,0xffc3d4e0);
            if(rows!=null&&rows.size()>5)g.drawString(font,"<    "+(page+1)+" / "+((rows.size()+4)/5)+"    >",x+57,y+78,-1);
            super.render(g,mx,my,t);return;
        }
        g.drawString(font,"车身颜色",x+54,y-84,0xffa6becf);
        g.blit(RenderPipelines.GUI_TEXTURED,SHOWROOM,x-136,y-61,0,0,180,101,1600,900,1600,900);
        g.drawString(font,"曜隼  S7 R",x-135,y+50,-1);
        g.drawString(font,"双座    120 km/h",x-43,y+50,0xffb1c6d6);
        g.fill(x-136,y+70,x+136,y+71,0xff324155);
        g.drawString(font,"选色预览     /     右键部署     /     ESC 取消",x-135,y+78,0xffc3d4e0);
        super.render(g,mx,my,t);
    }
    /** 从数字图集中按目标宽高绘制一个斜体字符。 */
    private static void digit(GuiGraphics g,int value,int x,int y,int w,int h){
        g.blit(RenderPipelines.GUI_TEXTURED,DIGITS,x,y,value*96f,0,w,h,96,144,1152,144);
    }
    /** 右下角同步绘制速度、挡位、转速及灯光指示，指示箭头最后绘制以免被指针遮挡。 */
    static void dial(GuiGraphics g,Car c){
        int x=g.guiWidth()-74,y=g.guiHeight()-74;
        g.blit(RenderPipelines.GUI_TEXTURED,DIAL,x-68,y-68,0,0,136,136,512,512,512,512);
        int v=CarPose.kmh(c.speed()),gear=c.tune().gear(c.speed());
        digit(g,gear<0?10:gear==0?11:gear,x-6,y-9,12,18);
        String s=Integer.toString(v);
        for(int i=0;i<s.length();i++)digit(g,s.charAt(i)-48,x+46-(s.length()-i)*21,y+14,24,38);
        if(Math.abs(c.slip())>4){
            g.fill(x-42,y-70,x+42,y-56,0xd6091119);
            g.drawCenteredString(net.minecraft.client.Minecraft.getInstance().font,"DRIFT   "+Math.round(Math.abs(c.slip()))+"°",x,y-67,0xffd5ff42);
        }
        double angle=Math.toRadians(132+244*CarPose.rpm(c));
        for(int i=30;i<63;i++){
            int px=x+(int)Math.round(Math.cos(angle)*i),py=y+(int)Math.round(Math.sin(angle)*i);
            g.fill(px-1,py-1,px+1,py+1,0xffffffff);
        }
        Dashboard.draw(g,c,x,y);
    }
}
