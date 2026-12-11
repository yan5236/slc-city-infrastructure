package top.nanhaiblog.slcatcityfacilities.client;

import java.util.*;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
import top.nanhaiblog.slcatcityfacilities.roadsign.*;

/** 在真实客户端验证预览手势、模板与控件布局，并提供原生帧截图。 */
public final class SignClientChecks {
    /** 测试不创建全局客户端状态。 */
    private SignClientChecks(){}
    /** 构造相同协议快照，截图数据明确是夹具而非联机保存证据。 */
    private static SignScreen screen(){var data=EditorSession.object("pos",0L,"identity","fixture","kind","road_sign","revision",0,"model","board_blue_top_left","yaw",0,"pitch",0);
        data.add("scene",SignScene.template(SignCatalog.read("templates/blue_direction.json")));return new SignScreen(new EditorSession(UUID.randomUUID(),data));}
    /** 小窗口、原生变换、素材与模板、局部排版和父子数值跟随逐项断言，并复核搜索及连续多选。 */
    public static void verify() throws Exception{
        var page=screen();page.init(480,300);page.draft.select(1,false);var canvas=canvas(page);var before=page.draft.active().deepCopy();
        layout(canvas);double scale=value(canvas,"scale"),ox=value(canvas,"ox"),oy=value(canvas,"oy");
        double x=ox+before.get("x").getAsDouble()*scale,y=oy+before.get("y").getAsDouble()*scale;
        click(canvas,x,y);drag(canvas,x+12,y+8,12,8);release(canvas,x+12,y+8);
        if(Math.abs(page.draft.active().get("x").getAsDouble()-before.get("x").getAsDouble()-12/scale)>.01)throw new AssertionError("Native canvas drag failed");
        canvas=canvas(page);layout(canvas);scale=value(canvas,"scale");ox=value(canvas,"ox");oy=value(canvas,"oy");double[] b=page.draft.bounds();double cx=(b[0]+b[2])/2,cy=(b[1]+b[3])/2;
        x=ox+b[2]*scale;y=oy+b[3]*scale;double oldWidth=page.draft.active().get("width").getAsDouble();
        click(canvas,x,y);drag(canvas,ox+(cx+(b[2]-cx)*1.5)*scale,oy+(cy+(b[3]-cy)*1.5)*scale,0,0);release(canvas,x,y);
        if(Math.abs(page.draft.active().get("width").getAsDouble()-oldWidth*1.5)>.1||Math.abs(page.draft.active().get("scale").getAsDouble()-1.5)>.001)throw new AssertionError("Native corner scale or persistent percentage failed");
        if(page.children().stream().filter(net.minecraft.client.gui.components.EditBox.class::isInstance).map(net.minecraft.client.gui.components.EditBox.class::cast).noneMatch(box->box.getMessage().getString().equals(SignScreen.tr("scale_short").getString())&&box.getValue().equals("150")))throw new AssertionError("Scale property must display 150 after the native drag");
        canvas=canvas(page);layout(canvas);scale=value(canvas,"scale");ox=value(canvas,"ox");oy=value(canvas,"oy");b=page.draft.bounds();cx=(b[0]+b[2])/2;cy=(b[1]+b[3])/2;
        double radius=(cy-b[1])*scale+16;x=ox+cx*scale;y=oy+b[1]*scale-16;
        click(canvas,x,y);drag(canvas,ox+cx*scale+radius,oy+cy*scale,0,0);release(canvas,x,y);
        if(Math.abs(page.draft.active().get("rotation").getAsDouble()-90)>.1)throw new AssertionError("Native rotate handle failed");
        var old=SignTemplates.personal().size();SignTemplates.save("验证模板 / safe",page.draft.scene);var personal=SignTemplates.personal();if(personal.size()!=old+1||personal.stream().noneMatch(e->e.scene().equals(page.draft.scene)))throw new AssertionError("Personal template round trip");
        for(var screen:screens()){screen.init(320,240);var widgets=screen.children().stream().filter(AbstractWidget.class::isInstance).map(AbstractWidget.class::cast).filter(widget->widget.visible).toList();
            for(var widget:widgets){if(widget.getX()<0||widget.getY()<0||widget.getX()+widget.getWidth()>320||widget.getY()+widget.getHeight()>240)throw new AssertionError("Sign control outside small viewport: "+widget.getMessage());
                for(var other:widgets)if(widget!=other&&widget.getX()<other.getX()+other.getWidth()&&widget.getX()+widget.getWidth()>other.getX()&&widget.getY()<other.getY()+other.getHeight()&&widget.getY()+widget.getHeight()>other.getY())throw new AssertionError("Overlapping sign controls: "+widget.getMessage()+" / "+other.getMessage());}
            if(screen instanceof SignScreen sign&&canvas(sign).getHeight()<150)throw new AssertionError("Small preview loses working height");
        }
        var tabsPage=screen();tabsPage.draft.select(1,false);tabsPage.init(320,240);var original=tabsPage.draft.scene.deepCopy();var tabs=tab(tabsPage,0);
        clickTab(tabs,tabs.getX()+tabs.getWidth()*.75,tabs.getY()+5);
        if(tabsPage.children().stream().noneMatch(top.nanhaiblog.slcatcityfacilities.client.ui.LayerList.class::isInstance))throw new AssertionError("Layer tab did not open its panel");
        tabs=tab(tabsPage,0);clickTab(tabs,tabs.getX()+tabs.getWidth()*.25,tabs.getY()+5);tabs=tab(tabsPage,1);clickTab(tabs,tabs.getX()+tabs.getWidth()*.75,tabs.getY()+5);
        if(tabsPage.children().stream().filter(net.minecraft.client.gui.components.EditBox.class::isInstance).count()!=4||!tabsPage.draft.scene.equals(original))throw new AssertionError("Content tab must switch panel without editing draft");
        var install=screen();install.init(320,240);var scene=install.draft.scene.deepCopy();var slide=property(install,"mount_slide");slide.setValue("-0.6");if(slide.getWidth()<40||!install.draft.scene.equals(scene)||!slide.getValue().equals("-0.6"))throw new AssertionError("Mount alignment must keep negative decimals readable and preserve canvas content");
        library();
        exitTemplate();
        dimensions();
        styles();
        arrangement();
        ModernUiClientChecks.verify(screen());
        System.out.println("PASS sign client: native drag, 150% corner scale, 90-degree handle rotation, personal template round trip and small-window controls");
    }
    /** 在两格画布通过真实搜索、套用按钮及内容框修改出口编号，再从形状页插入椭圆并切换描边，验证玩家实际可达的操作入口。 */
    private static void exitTemplate()throws Exception{
        var parent=screen();parent.draft.scene=SignScene.blank(1024,512);
        var templates=new SignLibraryScreen(parent,true);templates.init(480,300);searchAndSelect(templates,"高速出口编号（普通出口）");press(templates,"apply_template");
        if(parent.draft.layers().size()!=4||parent.draft.scene.get("width").getAsInt()!=1024)throw new AssertionError("Exit template must fit two-block board as four editable layers");
        parent.draft.select(3,false);var field=SignScreen.class.getDeclaredField("propertyPage");field.setAccessible(true);field.setInt(parent,1);parent.init(480,300);property(parent,"text").setValue("42");
        if(!parent.draft.active().get("text").getAsString().equals("42"))throw new AssertionError("Exit number must be editable through content field");
        var shapes=new SignLibraryScreen(parent,false);shapes.init(480,300);var tabs=(top.nanhaiblog.slcatcityfacilities.client.ui.TabBar)shapes.children().stream().filter(top.nanhaiblog.slcatcityfacilities.client.ui.TabBar.class::isInstance).findFirst().orElseThrow();
        clickTab(tabs,tabs.getX()+tabs.getWidth()*.85,tabs.getY()+5);searchAndSelect(shapes,"ellipse_outline");press(shapes,"insert");parent.init(480,300);press(parent,"outline");
        if(!parent.draft.active().get("type").getAsString().equals("ellipse")||!parent.draft.active().get("filled").getAsBoolean())throw new AssertionError("Native ellipse insertion and fill toggle failed");
    }
    /** 原生页签、搜索、行点击和按钮插入绿底牌及禁停组合，断言已有图层保留且新增图层仍可编辑。 */
    private static void library()throws Exception{
        var parent=screen();int count=parent.draft.layers().size();var assets=new SignLibraryScreen(parent,false);assets.init(320,240);
        var tabs=(top.nanhaiblog.slcatcityfacilities.client.ui.TabBar)assets.children().stream().filter(top.nanhaiblog.slcatcityfacilities.client.ui.TabBar.class::isInstance).findFirst().orElseThrow();
        clickTab(tabs,tabs.getX()+tabs.getWidth()*.5,tabs.getY()+5);searchAndSelect(assets,"green_rectangle");press(assets,"insert");
        if(parent.draft.layers().size()!=count+1||!parent.draft.active().get("asset").getAsString().equals("green_rectangle"))throw new AssertionError("Native board-library insertion failed");
        var templates=new SignLibraryScreen(parent,true);templates.init(320,240);searchAndSelect(templates,"禁止停车");press(templates,"insert_group");
        if(parent.draft.layers().size()!=count+3||parent.draft.selected.size()!=2||parent.draft.active().get("locked").getAsBoolean())throw new AssertionError("Native template group insertion must preserve existing content");
        var shapes=new SignLibraryScreen(parent,false);shapes.init(320,240);tabs=(top.nanhaiblog.slcatcityfacilities.client.ui.TabBar)shapes.children().stream().filter(top.nanhaiblog.slcatcityfacilities.client.ui.TabBar.class::isInstance).findFirst().orElseThrow();
        clickTab(tabs,tabs.getX()+tabs.getWidth()*.85,tabs.getY()+5);searchAndSelect(shapes,"line_vertical");press(shapes,"insert");
        if(!parent.draft.active().get("type").getAsString().equals("path")||parent.draft.active().getAsJsonArray("points").size()!=2)throw new AssertionError("Vertical line must insert as one editable two-point shape");
    }
    /** 真实数值框连续改宽、高、缩放后核对基础尺寸；滚轮只改变视图，旧文档的实际几何始终不被初始化修改。 */
    private static void dimensions()throws Exception{
        var page=screen();page.draft.add(SignScene.layer("text","sizes",256,256,200,100));page.init(480,300);
        property(page,"short_width").setValue("300");property(page,"scale_short").setValue("200");
        var l=page.draft.active();if(l.get("width").getAsDouble()!=600||l.get("height").getAsDouble()!=200||!property(page,"short_width").getValue().equals("300"))throw new AssertionError("Scale must preserve edited base width, not restore an old snapshot");
        property(page,"short_height").setValue("80");if(l.get("height").getAsDouble()!=160||l.get("scale").getAsDouble()!=2)throw new AssertionError("Base height editing must preserve scale");
        page.init(480,300);if(!property(page,"short_width").getValue().equals("300")||!property(page,"short_height").getValue().equals("80")||!property(page,"scale_short").getValue().equals("200"))throw new AssertionError("Rebuilt properties must show base dimensions and separate percentage");
        var before=page.draft.scene.deepCopy();var canvas=canvas(page);canvas.mouseScrolled(canvas.getX()+10,canvas.getY()+10,0,2);if(!page.draft.scene.equals(before))throw new AssertionError("Preview zoom must not edit geometry");
        var old=page.draft.scene.deepCopy();page.init(480,300);if(!page.draft.scene.equals(old))throw new AssertionError("Opening legacy scaled content must preserve actual dimensions");
    }
    /** 按生产属性框的旁白名称取得控件，测试通过真实输入响应修改数据。 */
    private static net.minecraft.client.gui.components.EditBox property(SignScreen page,String key){return page.children().stream().filter(net.minecraft.client.gui.components.EditBox.class::isInstance).map(net.minecraft.client.gui.components.EditBox.class::cast).filter(box->box.getMessage().equals(SignScreen.tr(key))).findFirst().orElseThrow();}
    /** 用生产按钮切换矩形填充与路径虚线，并验证锁定图层不接受样式修改。 */
    private static void styles()throws Exception{
        var page=screen();page.draft.add(SignScene.shape("rectangle",512,256,300,200));var field=SignScreen.class.getDeclaredField("propertyPage");field.setAccessible(true);field.setInt(page,1);page.init(320,240);
        press(page,"filled");if(page.draft.active().get("filled").getAsBoolean())throw new AssertionError("Rectangle fill toggle failed");
        page.draft.active().addProperty("locked",true);press(page,"outline");if(page.draft.active().get("filled").getAsBoolean())throw new AssertionError("Locked rectangle accepted style change");
        page.draft.add(SignScene.shape("line_vertical",512,256,100,300));page.init(320,240);press(page,"solid");if(!page.draft.active().get("dashed").getAsBoolean())throw new AssertionError("Dashed line toggle failed");
    }
    /** 通过真实按钮、属性框和图层面板验证局部对齐、指定空隙、建立父子及父节点数值移动；不替代人工鼠标验收。 */
    private static void arrangement()throws Exception{
        var page=screen();page.draft.scene=SignScene.blank(1024,512);
        for(int i=0;i<3;i++)page.draft.layers().add(SignScene.layer("text","排版"+i,120+i*220,90+i*50,80+i*20,40));
        page.draft.select(0,false);page.draft.select(1,true);page.draft.select(2,true);page.init(640,450);press(page,"middle");
        for(var item:page.draft.layers())if(item.getAsJsonObject().get("y").getAsDouble()!=90)throw new AssertionError("Native alignment must use first-selected row instead of board center");
        press(page,"gap_auto");property(page,"gap").setValue("24");press(page,"space_horizontal");
        if(page.draft.layers().get(1).getAsJsonObject().get("x").getAsDouble()!=234||page.draft.layers().get(2).getAsJsonObject().get("x").getAsDouble()!=368)throw new AssertionError("Native fixed edge spacing failed for unequal sizes");
        var field=SignScreen.class.getDeclaredField("layersTab");field.setAccessible(true);field.setBoolean(page,true);page.init(640,450);press(page,"parent_attach");
        if(SignHierarchy.parent(page.draft.layers(),1)!=0||SignHierarchy.parent(page.draft.layers(),2)!=0)throw new AssertionError("Layer toolbar did not parent to primary");
        page.draft.select(0,false);field.setBoolean(page,false);page.init(640,450);
        if(page.children().stream().filter(net.minecraft.client.gui.components.Button.class::isInstance).map(net.minecraft.client.gui.components.Button.class::cast).anyMatch(button->button.getMessage().equals(SignScreen.tr("space_horizontal"))&&button.active))throw new AssertionError("One parent subtree must not enable independent spacing");
        property(page,"short_x").setValue("140");
        if(page.draft.layers().get(1).getAsJsonObject().get("x").getAsDouble()!=254||page.draft.layers().get(2).getAsJsonObject().get("x").getAsDouble()!=388)throw new AssertionError("Numeric parent movement did not move children");
    }
    /** 搜索触发真实筛选响应，再点击首个条目（网格卡片或列表行），避免绕过选择逻辑。 */
    private static void searchAndSelect(SignLibraryScreen page,String query){
        page.children().stream().filter(net.minecraft.client.gui.components.EditBox.class::isInstance).map(net.minecraft.client.gui.components.EditBox.class::cast).findFirst().orElseThrow().setValue(query);
        var list=(top.nanhaiblog.slcatcityfacilities.client.ui.ScrollView)page.children().stream().filter(top.nanhaiblog.slcatcityfacilities.client.ui.ScrollView.class::isInstance).findFirst().orElseThrow();
        list.onClick(mouse(list.getX()+10,list.getY()+10),false);
    }
    /** 通过生产按钮回调执行操作，页面跳转仍沿用 Minecraft 客户端。 */
    private static void press(Screen page,String key){var buttons=page.children().stream().filter(net.minecraft.client.gui.components.Button.class::isInstance).map(net.minecraft.client.gui.components.Button.class::cast).toList();
        buttons.stream().filter(button->button.getMessage().getString().equals(SignScreen.tr(key).getString())).findFirst().orElseThrow(()->new AssertionError("Missing button "+key+" in "+buttons.stream().map(b->b.getMessage().getString()).toList())).onPress(null);}
    /** 截图覆盖既有页面、形状库和出口模板的可改编号内容页，允许在两种真实分辨率下复用。 */
    public static List<Screen> screens() throws Exception{
        var edit=screen();edit.draft.select(1,false);var layers=screen();var field=SignScreen.class.getDeclaredField("layersTab");field.setAccessible(true);field.setBoolean(layers,true);
        var content=screen();content.draft.select(1,false);field=SignScreen.class.getDeclaredField("propertyPage");field.setAccessible(true);field.setInt(content,1);
        var shapes=new SignLibraryScreen(screen(),false);field=SignLibraryScreen.class.getDeclaredField("assetPage");field.setAccessible(true);field.setInt(shapes,2);
        var rectangle=screen();rectangle.draft.add(SignScene.shape("rectangle_outline",512,256,300,200));field=SignScreen.class.getDeclaredField("propertyPage");field.setAccessible(true);field.setInt(rectangle,1);
        var scaled=screen();scaled.draft.scene.add("layers",new com.google.gson.JsonArray());var object=SignScene.layer("text","基础尺寸",512,256,400,200);object.addProperty("scale",2);scaled.draft.add(object);
        var install=screen();field=SignScreen.class.getDeclaredField("shiftU");field.setAccessible(true);field.setDouble(install,-.6);
        var exit=screen();exit.draft.scene=SignScene.template(SignCatalog.read("templates/expressway_exit_number.json"));exit.draft.select(3,false);field=SignScreen.class.getDeclaredField("propertyPage");field.setAccessible(true);field.setInt(exit,1);
        return List.of(edit,layers,content,install,new SignLibraryScreen(screen(),false),new SignLibraryScreen(screen(),true),shapes,rectangle,scaled,exit);
    }
    /** 查找真正的页签控件，避免测试通过普通按钮伪装导航。 */
    private static top.nanhaiblog.slcatcityfacilities.client.ui.TabBar tab(SignScreen screen,int index){return screen.children().stream().filter(top.nanhaiblog.slcatcityfacilities.client.ui.TabBar.class::isInstance).map(top.nanhaiblog.slcatcityfacilities.client.ui.TabBar.class::cast).toList().get(index);}
    /** 原生鼠标事件点击页签，断言实际内容区域发生切换。 */
    private static void clickTab(top.nanhaiblog.slcatcityfacilities.client.ui.TabBar tabs,double x,double y){tabs.onClick(mouse(x,y),false);}
    /** 将鼠标按下交给原生画布入口。 */
    private static void click(SignCanvas canvas,double x,double y){canvas.onClick(mouse(x,y),false);}
    /** 将连续拖动交给同一生产变换。 */
    private static void drag(SignCanvas canvas,double x,double y,double dx,double dy){canvas.onDrag(mouse(x,y),dx,dy);}
    /** 松手完成单步撤销事务。 */
    private static void release(SignCanvas canvas,double x,double y){canvas.onRelease(mouse(x,y));}
    /** 使用原生鼠标事件，生产控件处理选择和变换。 */
    private static MouseButtonEvent mouse(double x,double y){return new MouseButtonEvent(x,y,new MouseButtonInfo(0,0));}
    /** 从页面已注册的原生控件中取得画布，避免为测试添加生产入口。 */
    private static SignCanvas canvas(SignScreen page){return (SignCanvas)page.children().stream().filter(SignCanvas.class::isInstance).findFirst().orElseThrow();}
    /** 只请求生产布局算法，不在测试里重建坐标变换。 */
    private static void layout(SignCanvas canvas)throws Exception{var method=SignCanvas.class.getDeclaredMethod("layout");method.setAccessible(true);method.invoke(canvas);}
    /** 读取生产变换结果用于输入事件定位。 */
    private static double value(SignCanvas canvas,String name)throws Exception{var field=SignCanvas.class.getDeclaredField(name);field.setAccessible(true);return field.getDouble(canvas);}
}
