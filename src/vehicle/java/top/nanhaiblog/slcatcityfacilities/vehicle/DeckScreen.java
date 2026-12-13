package top.nanhaiblog.slcatcityfacilities.vehicle;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.*;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;

/** 乘车时展开的无暂停触控界面，所有操作以逻辑画布为基准。 */
final class DeckScreen extends Screen {
    private int left,top,w,h;
    private boolean seek,volume;
    private int preview=-1;
    private long token;

    /** 拖动时显示尚未提交的预览位置，松开或换曲后使用服务端位置。 */
    int preview(){return seek&&DeckClient.car.cabin.state.token()==token?preview:-1;}

    /** 将屏幕位置换算为有效音频块，包含左右两端的边界。 */
    private int block(int x){
        return (int)(Math.max(0,DeckClient.car.cabin.state.blocks()-1)*Math.clamp((x-424)/778f,0,1));
    }

    /** 为辅助功能提供当前界面标题。 */
    DeckScreen(){super(Component.translatable("vehicle.cockpit"));}

    /** 保持横屏比例，适配自定义 GUI 缩放和非标准宽高比。 */
    protected void init(){
        double scale=Math.min(width*.926/DeckView.W,height*.89/DeckView.H);
        w=(int)Math.round(DeckView.W*scale);h=(int)Math.round(DeckView.H*scale);
        left=(width-w)/2;top=(height-h)/2;
    }

    /** 将原版鼠标横坐标反算到纹理内部。 */
    private int x(double px){return (int)((px-left)*DeckView.W/w);}
    /** 将原版鼠标纵坐标反算到纹理内部。 */
    private int y(double py){return (int)((py-top)*DeckView.H/h);}

    /** 保留游戏原有背景虚化，额外压暗风挡以突出屏幕边缘。 */
    public void render(GuiGraphics g,int mx,int my,float t){
        if(DeckClient.car==null)return;
        DeckTexture.update(DeckClient.car,x(mx),y(my),true);
        g.fill(0,0,width,height,0x80050a11);
        g.blit(RenderPipelines.GUI_TEXTURED,DeckTexture.ID,left,top,0,0,w,h,DeckView.W,DeckView.H,DeckView.W,DeckView.H);
    }

    /** 展开中控时保持世界和同车音乐运行。 */
    public boolean isPauseScreen(){return false;}

    /** 再按绑定键或 Esc 退出，保留当前歌曲和最后访问的共享页面。 */
    public boolean keyPressed(KeyEvent e){
        if(DeckClient.KEY.matches(e)){onClose();return true;}
        return super.keyPressed(e);
    }

    /** 进度和音量条捕获拖动，其余按键统一交给当前帧的命中区域。 */
    public boolean mouseClicked(MouseButtonEvent e,boolean doubleClick){
        if(e.button()!=0||DeckClient.car==null)return false;
        int x=x(e.x()),y=y(e.y());
        var s=DeckClient.car.cabin.state;
        if(s.page()==Cabin.MUSIC){
            seek=x>=410&&x<=1217&&y>=325&&y<=372&&s.blocks()>0;
            if(seek){token=s.token();preview=block(x);}
            volume=x>=1069&&x<=1215&&y>=407&&y<=462;
            if(volume)setVolume(x);
            if(volume||seek)return true;
        }
        return DeckTexture.VIEW.click(x,y);
    }

    /** 本地音量连续变化，无需向服务端发送任何设置。 */
    private void setVolume(int x){DeckClient.volume=Math.clamp((x-1083)/116f,0,1);}

    /** 拖动中预览目标时间并调整本机音量，共享进度在松手时一次提交。 */
    public boolean mouseDragged(MouseButtonEvent e,double dx,double dy){
        if(seek&&DeckClient.car!=null)preview=block(x(e.x()));
        if(volume)setVolume(x(e.x()));
        return volume||seek;
    }

    /** 允许拖出进度条后松开，以最近端点为目标，并在页面变化后丢弃手势。 */
    public boolean mouseReleased(MouseButtonEvent e){
        boolean handled=seek||volume;
        if(seek&&DeckClient.car!=null){
            var state=DeckClient.car.cabin.state;
            if(state.page()==Cabin.MUSIC&&state.token()==token)DeckClient.command(Cabin.SEEK,block(x(e.x())));
        }
        seek=volume=false;return handled;
    }

    /** 曲库滚轮只滚动本机文件，不改变驾驶员的快捷栏选择。 */
    public boolean mouseScrolled(double x,double y,double dx,double dy){
        if(DeckClient.car!=null&&DeckClient.car.cabin.state.page()==Cabin.LIBRARY)
            MusicLibrary.scroll(-(int)Math.signum(dy));
        return true;
    }
}
