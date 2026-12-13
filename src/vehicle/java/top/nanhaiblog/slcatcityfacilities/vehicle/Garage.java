package top.nanhaiblog.slcatcityfacilities.vehicle;

import java.awt.*;
import java.awt.image.BufferedImage;
import java.util.List;
import net.minecraft.client.input.MouseButtonEvent;
import static top.nanhaiblog.slcatcityfacilities.vehicle.VehicleText.tr;

/** 车型卡片、个人车库与独立的配置页。关闭、返回或仅切换颜色均不会发送部署请求。 */
public final class Garage extends VehicleScreen {
    private List<MotorPool.Entry> rows;
    private boolean mine,dragging;
    private int page,paint;
    private VehicleSpec model;
    private MotorPool.Entry saved;
    private double angle=54,elevation=14;

    /** 首次打开只展示可选车型。 */
    public Garage(){super("garage",1440,800);}
    /** 接收私有车单，不覆盖正在浏览的新车配置。 */
    void receive(List<MotorPool.Entry> values){rows=values;dirty=true;}
    /** 返回当前页签的条目总数；车单到达前不虚构占位车辆。 */
    private int count(){return mine?rows==null?0:rows.size():VehicleSpec.ALL.size();}
    /** 个人页根据服务端保存的车型恢复卡片与试装外观。 */
    private VehicleSpec type(int index){return mine?VehicleSpec.find(rows.get(index).model()):VehicleSpec.ALL.get(index);}
    /** 配置页返回时只丢弃本页草稿，目录页返回才关闭。 */
    public void onClose(){
        if(model!=null){model=null;saved=null;dragging=false;dirty=true;return;}
        super.onClose();
    }
    /** 切换手持工具或退出世界时丢弃本机草稿。 */
    public void tick(){
        if(minecraft.player==null||!minecraft.player.getMainHandItem().is(Vehicles.SPAWN.get()))super.onClose();
    }
    /** 选车和换色只改本页草稿。预览按钮将草稿交给世界中的部署器，直到再次使用工具才提交。 */
    void click(int x,int y,boolean twice){
        if(inside(x,y,1340,24,72,68)){onClose();return;}
        if(model==null){
            if(inside(x,y,40,104,460,68)){mine=x>=270;page=0;return;}
            if(inside(x,y,1170,690,225,78)){
                page=Math.clamp(page+(x<1280?-1:1),0,Math.max(0,(count()-1)/2));return;
            }
            for(int i=0;i<2&&page*2+i<count();i++)if(inside(x,y,42+688*i,195,666,465)){
                int index=page*2+i;model=type(index);saved=mine?rows.get(index):null;
                paint=mine?saved.paint():0;angle=54;elevation=14;return;
            }
            return;
        }
        if(inside(x,y,42,690,230,76)){onClose();return;}
        if(inside(x,y,968,685,430,80)){
            if(minecraft.player==null||!minecraft.player.getMainHandItem().is(Vehicles.SPAWN.get()))return;
            super.onClose();
            CarClient.preview(model,paint,saved);
            return;
        }
        if(inside(x,y,42,130,895,516)){
            dragging=true;
            if(twice){angle=54;elevation=14;}
        }
        if(saved==null)for(int i=0;i<model.paints().size();i++)if(inside(x,y,968,183+i*77,430,66)){
            paint=i;return;
        }
    }
    /** 横向无限环绕、上下改变俯仰，按实际画布尺寸归一化拖动量。 */
    public boolean mouseDragged(MouseButtonEvent e,double dx,double dy){
        if(!dragging)return false;
        angle+=dx*1440/w*.4;elevation=Math.clamp(elevation+dy*800/h*.13,2,48);dirty=true;return true;
    }
    /** 松开后保持当前观察角度。 */
    public boolean mouseReleased(MouseButtonEvent e){boolean was=dragging;dragging=false;return was;}
    /** 在柔光背景上铺设接地阴影，再绘制离线网格实时投影。 */
    private void stage(int x,int y,int width,int height,BufferedImage car){
        art.setPaint(new GradientPaint(x,y,new Color(0x7792a3),x,y+height,new Color(0x263848)));
        art.fillRoundRect(x,y,width,height,32,32);
        int cy=y+height*7/10;
        art.setColor(new Color(0x55ffffff,true));art.drawLine(x+1,cy,x+width-1,cy);
        for(int i=0;i<20;i++){
            art.setColor(new Color(0,0,0,15));art.fillOval(x+width/10+i*4,cy-i,width*8/10-8*i,46);
        }
        if(car!=null)art.drawImage(car,x,y+(height-width/2)/2,width,width/2,null);
        else label(tr("loading"),x+width/2,cy-40,23,WHITE,width,true);
    }
    /** 目录按两列分页，每张卡片展示同一网格的独立视角、车名、座位数及原厂或已保存性能。 */
    private void cards(int x,int y){
        for(int i=0;i<2;i++){
            boolean on=mine==(i==1);int bx=42+i*228;
            box(bx,104,220,64,16,on?FOCUS:PLATE);
            label(tr(i==0?"catalog":"owned"),bx+110,146,26,on?INK:WHITE,196,true);
        }
        if(count()==0)label(tr(rows==null?"loading":"emptyGarage"),720,412,30,DIM,1150,true);
        for(int i=0;i<2&&page*2+i<count();i++){
            int index=page*2+i,bx=42+i*688;
            var spec=type(index);var entry=mine?rows.get(index):null;
            Tune kit=Tune.load(mine?entry.kit():0).forCar(spec);
            boolean hover=inside(x,y,bx,195,666,465);
            box(bx,195,666,465,21,hover?FOCUS:PLATE);
            stage(bx+5,200,656,322,Showroom.catalog(spec,mine?entry.paint():0,kit.part(Tune.AERO),53,14,true));
            label(spec.title(),bx+26,578,37,hover?INK:WHITE,470,false);
            label(tr("seats",spec.seats().length),bx+560,577,23,hover?INK:FOCUS,162,true);
            String detail=mine?spec.color(entry.paint())+"    /    #%04X".formatted(entry.key()&65535):tr("class."+spec.cockpit());
            label(detail,bx+26,626,22,hover?INK:DIM,320,false);
            label(kit.power()+" PS    /    "+kit.top()+" km/h",bx+500,626,22,hover?INK:DIM,300,true);
        }
        label(tr("select"),44,737,24,DIM,1000,false);
        if(count()>2)label("<    "+(page+1)+"  /  "+Math.max(1,(count()+1)/2)+"    >",1280,737,28,WHITE,225,true);
    }
    /** 配置页左侧展示可旋转模型，右侧只允许新车更改车漆，回收车显示锁定的原有色卡。 */
    void draw(int x,int y){
        box(0,0,1440,800,0,INK);
        label(model==null?tr("garage"):model.title(),42,72,43,WHITE,1190,false);
        DeckArt.icon(art,DeckArt.CLOSE,1376,57,32,WHITE);
        if(model==null){cards(x,y);return;}
        int wing=saved==null?0:Tune.load(saved.kit()).part(Tune.AERO);
        stage(42,130,895,516,Showroom.catalog(model,paint,wing,(int)angle,(int)elevation,false));
        label(tr("rotate"),490,618,21,WHITE,820,true);
        label(tr(saved==null?"finish":"original"),970,150,27,DIM,420,false);
        for(int i=0;i<model.paints().size();i++){
            if(saved!=null&&i!=paint)continue;
            int by=183+(saved==null?i:0)*77;
            box(968,by,430,66,15,i==paint?FOCUS:inside(x,y,968,by,430,66)?0x394e5e:PLATE);
            box(986,by+13,78,40,10,model.rgb(i));
            label(model.color(i),1086,by+43,25,i==paint?INK:WHITE,255,false);
            if(i==paint)DeckArt.icon(art,DeckArt.CHECK,1360,by+33,28,INK);
        }
        box(42,690,230,76,16,PLATE);label(tr("back"),157,738,26,WHITE,200,true);
        label(tr("space"),300,737,21,DIM,635,false);
        box(968,685,430,80,16,inside(x,y,968,685,430,80)?WHITE:FOCUS);
        label(tr("confirm"),1183,736,29,INK,392,true);
    }
}
