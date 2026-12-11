package top.nanhaiblog.slcatcityfacilities.client;

import static top.nanhaiblog.slcatcityfacilities.client.SignScreen.tr;
import com.google.gson.*;
import java.util.*;
import java.util.function.Consumer;
import net.minecraft.network.chat.Component;
import top.nanhaiblog.slcatcityfacilities.client.ui.*;
import top.nanhaiblog.slcatcityfacilities.roadsign.*;

/** 道路标志属性检查器：变换、内容和整牌安装三类表单；只修改页面草稿，提交仍由 SignScreen 负责。 */
final class SignInspector {
    private static final int LABEL = 28;
    private final SignScreen page;
    private final SignDraft draft;
    private Form form;
    /** 检查器每次重建页面时创建，持有页面引用以复用控件工厂和草稿。 */
    SignInspector(SignScreen page){this.page=page;this.draft=page.draft;}
    /** 变换字段分两列显示基础尺寸，下方提供带明确参考的对齐和等间距；独立单元不足时禁用分布工具。 */
    void transform(Form area,JsonObject l){
        form=area;
        form.section(tr("transform"));
        double scale=l.has("scale")?l.get("scale").getAsDouble():1;
        int y=form.row(Theme.CONTROL_HEIGHT);
        paired("short_x",format(l.get("x").getAsDouble()),y,0,value->changeNumber(l,"x",bounded(value,-16384,16384)));
        paired("short_y",format(l.get("y").getAsDouble()),y,1,value->changeNumber(l,"y",bounded(value,-16384,16384)));
        y=form.row(Theme.CONTROL_HEIGHT);
        paired("short_width",format(l.get("width").getAsDouble()/scale),y,0,value->changeSize(l,"width",value));
        paired("short_height",format(l.get("height").getAsDouble()/scale),y,1,value->changeSize(l,"height",value));
        y=form.row(Theme.CONTROL_HEIGHT);
        paired("scale_short",format(scale*100),y,0,value->changeScale(l,value));
        paired("angle",format(l.get("rotation").getAsDouble()),y,1,value->changeNumber(l,"rotation",bounded(value,-16384,16384)));
        form.space(4);form.section(Component.translatable("gui.slcatcityfacilities.sign_align"));
        y=form.row(Theme.CONTROL_HEIGHT);
        String referenceKey=page.alignReference==SignLayout.Reference.AUTO?"auto_"+(draft.selected.size()>1?"primary":SignHierarchy.parent(draft.layers(),draft.selected.iterator().next())>=0?"parent":"board"):page.alignReference.name().toLowerCase(Locale.ROOT);
        form.add(page.actionButton(tr("reference_"+referenceKey),Icons.TARGET,FlatButton.Style.SECONDARY,form.left(),y,form.inner(),()->{
            var choices=SignLayout.Reference.values();page.alignReference=choices[(page.alignReference.ordinal()+1)%choices.length];page.rebuild();
        }));
        y=form.row(12);form.label(Component.literal(tr("primary").getString()+": "+SignScreen.layerName(l)),form.left(),y,form.inner(),Theme.MUTED);
        Icon[] icons={Icons.ALIGN_LEFT,Icons.ALIGN_CENTER,Icons.ALIGN_RIGHT,Icons.ALIGN_TOP,Icons.ALIGN_MIDDLE,Icons.ALIGN_BOTTOM};
        String[] keys={"left","center","right","top","middle","bottom"};
        int w=(form.inner()-5*3)/6;y=form.row(Theme.CONTROL_HEIGHT);
        for(int i=0;i<6;i++){final int slot=i%3;final boolean vertical=i>=3;
            form.add(page.widget(new ToolbarButton(form.left()+i*(w+3),y,w,Theme.CONTROL_HEIGHT,tr(keys[i]),icons[i],()->page.guard(()->{new SignLayout(draft).align(slot,vertical,page.alignReference);page.rebuild();}))));}
        form.space(4);form.section(tr("spacing"));
        y=form.row(Theme.CONTROL_HEIGHT);
        form.add(page.actionButton(tr(page.fixedGap?"gap_fixed":"gap_auto"),Icons.SLIDERS,FlatButton.Style.SECONDARY,form.left(),y,form.inner(),()->{page.fixedGap=!page.fixedGap;page.rebuild();}));
        if(page.fixedGap)property("gap",page.gapText,value->{bounded(value,0,16384);page.gapText=value;});
        int half=(form.inner()-4)/2,units=new SignLayout(draft).unitCount();y=form.row(Theme.CONTROL_HEIGHT);
        for(int i=0;i<2;i++){boolean vertical=i==1;
            var button=form.add(page.actionButton(tr(vertical?"space_vertical":"space_horizontal"),vertical?Icons.SPACE_VERTICAL:Icons.SPACE_HORIZONTAL,FlatButton.Style.SECONDARY,form.left()+i*(half+4),y,half,()->page.guard(()->{
                if(page.fixedGap&&page.invalidInputs.contains("gap"))return;
                new SignLayout(draft).distribute(vertical,page.fixedGap?bounded(page.gapText,0,16384):null);page.rebuild();
            })));button.active=units>=(page.fixedGap?2:3);
        }
        form.finish();
    }
    /** 内容字段独占整行；颜色带实时色块；路径与矩形的样式开关使用图标分段按钮。 */
    void content(Form area,JsonObject l){
        form=area;
        form.section(tr("content"));
        property("name",SignScreen.layerName(l),value->changeText(l,"name",value));
        if(l.has("text"))property("text",l.get("text").getAsString(),value->changeText(l,"text",value));
        int y=property("color",l.get("color").getAsString(),value->{if(!value.matches("#[0-9a-fA-F]{6}"))throw SignScene.invalid();changeText(l,"color",value);});
        form.swatch(form.left()+form.inner()-Theme.CONTROL_HEIGHT,y,Theme.CONTROL_HEIGHT,()->0xFF000000|Integer.parseInt(l.get("color").getAsString().substring(1),16));
        if(l.has("stroke"))property("stroke",format(l.get("stroke").getAsDouble()*100),value->changeNumber(l,"stroke",bounded(value,l.has("text")?0:.1,l.has("text")?15:100)/100));
        if(l.has("points")){
            form.space(4);form.section(Component.translatable("gui.slcatcityfacilities.sign_style"));
            int half=(form.inner()-4)/2;y=form.row(Theme.CONTROL_HEIGHT);
            boolean dashed=l.has("dashed")&&l.get("dashed").getAsBoolean();
            toggle("arrow",Icons.ARROW_END,l.get("arrow").getAsBoolean(),form.left(),y,half,()->changeFlag(l,"arrow"));
            toggle(dashed?"dashed":"solid",dashed?Icons.DASHED:Icons.SOLID,dashed,form.left()+half+4,y,half,()->changeFlag(l,"dashed"));
            form.space(4);form.section(tr("nodes"));
            int w=(form.inner()-8)/3;y=form.row(Theme.CONTROL_HEIGHT);
            toggle("nodes",Icons.NODES,page.canvasNodes(),form.left(),y,w,()->{page.toggleNodes();page.rebuild();});
            toggle("add_node",Icons.NODE_ADD,false,form.left()+w+4,y,w,()->{if(l.getAsJsonArray("points").size()>=32)return;draft.edit(()->{var p=new JsonArray();p.add(.5);p.add(.5);l.getAsJsonArray("points").add(p);});});
            toggle("remove_node",Icons.NODE_REMOVE,false,form.left()+2*(w+4),y,w,()->{var p=l.getAsJsonArray("points");if(p.size()>2)draft.edit(()->p.remove(p.size()-1));});
        }
        if(l.has("filled")){
            boolean filled=l.get("filled").getAsBoolean();
            form.space(4);form.section(Component.translatable("gui.slcatcityfacilities.sign_style"));
            y=form.row(Theme.CONTROL_HEIGHT);
            toggle(filled?"filled":"outline",filled?Icons.FILLED:Icons.OUTLINE,filled,form.left(),y,form.inner(),()->changeFlag(l,"filled"));
        }
        form.finish();
    }
    /** 未选中元素时显示安装参数；牌面沿自身横轴整组平移或调高，不移动版面内对象，悬臂另设架高。 */
    void installation(Form area){
        form=area;
        form.section(Component.translatable("gui.slcatcityfacilities.sign_orientation"));
        int y=form.row(Theme.CONTROL_HEIGHT);
        paired("yaw_short",format(page.yaw),y,0,value->page.yaw=bounded(value,-180,180));
        paired("pitch_short",format(page.pitch),y,1,value->page.pitch=bounded(value,-45,45));
        y=form.row(Theme.CONTROL_HEIGHT);
        form.add(page.actionButton(tr("snap"),Icons.MAGNET,FlatButton.Style.SECONDARY,form.left(),y,form.inner(),()->{page.yaw=Math.round(page.yaw/15)*15;page.rebuild();}));
        if(page.board.isEmpty()){
            if(page.adjustableSupport){form.space(4);form.section(tr("support_settings"));property("frame_height",format(page.supportHeight),value->page.supportHeight=bounded(value,1,SignCantilever.MAX_HEIGHT));}
            form.finish();return;
        }
        form.space(4);form.section(Component.translatable("gui.slcatcityfacilities.sign_mount"));
        y=form.row(Theme.CONTROL_HEIGHT);
        paired("mount_height",format(page.shiftY),y,0,value->page.shiftY=bounded(value,-2,2));
        paired("mount_slide",format(page.shiftU),y,1,value->page.shiftU=bounded(value,-2,2));
        form.space(4);form.section(tr("template_name"));
        y=form.row(Theme.CONTROL_HEIGHT);
        input("template_name",page.templateName,form.left(),y,form.inner(),value->page.templateName=value);
        y=form.row(Theme.CONTROL_HEIGHT);
        form.add(page.actionButton(tr("save_template"),Icons.TEMPLATE,FlatButton.Style.SECONDARY,form.left(),y,form.inner(),()->page.guard(()->{
            try{SignTemplates.save(page.templateName,draft.scene);page.notice=tr("template_saved").getString();}
            catch(java.io.IOException error){page.session.error="error.slcatcityfacilities.sign_template";}
        })));
        form.finish();
    }
    /** 双列字段：短标签在左、输入在右；保留完整辅助文案，最小窗口也能显示带负号的小数。 */
    private void paired(String label,String value,int y,int column,Consumer<String> accept){
        int cell=(form.inner()-6)/2,x=form.left()+column*(cell+6);
        var caption=tr(label.startsWith("mount_")?label+"_short":label);
        int labelWidth=Math.min(LABEL,Math.max(14,page.textWidth(caption)+6));
        form.label(caption,x,y+5,labelWidth,Theme.MUTED);input(label,value,x+labelWidth,y,cell-labelWidth,accept);
    }
    /** 单列字段：标签与输入同一行，返回该行纵坐标供附加装饰定位。 */
    private int property(String label,String value,Consumer<String> accept){
        int y=form.row(Theme.CONTROL_HEIGHT),labelWidth=Math.max(LABEL,Math.min(56,page.textWidth(tr(label))+8));
        int fieldWidth=form.inner()-labelWidth-(label.equals("color")?Theme.CONTROL_HEIGHT+4:0);
        form.label(tr(label),form.left(),y+5,labelWidth-4,Theme.MUTED);input(label,value,form.left()+labelWidth,y,fieldWidth,accept);return y;
    }
    /** 带图标的开关按钮，开启时显示选中样式。 */
    private void toggle(String key,Icon icon,boolean on,int x,int y,int w,Runnable action){
        form.add(page.actionButton(tr(key),icon,on?FlatButton.Style.SELECTED:FlatButton.Style.SECONDARY,x,y,w,action));
    }
    /** 非法中间值保留输入焦点并阻止保存，不把空值强制写成零。 */
    private void input(String label,String value,int x,int y,int width,Consumer<String> accept){
        var box=page.textField(value,x,y,width,label.equals("text")?256:80,text->{try{accept.accept(text);page.invalidInputs.remove(label);if(page.invalidInputs.isEmpty())page.session.error="";}catch(IllegalArgumentException invalid){page.invalidInputs.add(label);page.session.error="error.slcatcityfacilities.invalid_config";}});
        box.setMessage(tr(label));form.add(box);
    }
    /** 先按显示精度舍入，避免拖拽浮点误差把整数显示成带零的小数。 */
    static String format(double value){double rounded=Math.round(value*10)/10.0;return rounded==Math.rint(rounded)?Long.toString((long)rounded):String.format(Locale.ROOT,"%.1f",rounded);}
    /** 样式开关与数值属性同样尊重锁定状态；缺省虚线标志按关闭读取，切换进入统一撤销历史。 */
    private void changeFlag(JsonObject layer,String key){if(layer.get("locked").getAsBoolean())return;draft.edit(()->layer.addProperty(key,!layer.has(key)||!layer.get(key).getAsBoolean()));page.rebuild();}
    /** 修改基础宽或高时保留当前缩放；转换后仍检查实际尺寸预算，锁定与撤销沿用原字段修改入口。 */
    private void changeSize(JsonObject layer,String key,String value){double scale=layer.has("scale")?layer.get("scale").getAsDouble():1;changeNumber(layer,key,bounded(value,1/scale,16384/scale)*scale);}
    /** 每次输入均从当前草稿计算比例，避免改宽高后再改缩放时读到旧快照；整组选区越界则不修改。 */
    private void changeScale(JsonObject layer,String value){
        if(layer.get("locked").getAsBoolean())return;
        double old=layer.has("scale")?layer.get("scale").getAsDouble():1,factor=bounded(value,.0001,1638400)/(old*100);
        for(int index:draft.affected()){var l=draft.layers().get(index).getAsJsonObject();if(l.get("locked").getAsBoolean())continue;
            for(String key:List.of("width","height","scale")){double next=(l.has(key)?l.get(key).getAsDouble():1)*factor;if(next<(key.equals("scale")?.000001:1)||next>16384)throw SignScene.invalid();}}
        var start=draft.scene.deepCopy();var b=draft.bounds();draft.edit(()->draft.transform(start,(b[0]+b[2])/2,(b[1]+b[3])/2,0,0,factor,0));
    }
    /** 锁定层不接受内容修改，输入操作进入同一撤销历史。 */
    private void changeText(JsonObject layer,String key,String value){if(layer.get("locked").getAsBoolean())return;draft.edit(()->layer.addProperty(key,value));}
    /** 位置与角度数值沿用画布变换，父节点后代同样跟随；尺寸仍只改对象的基础宽高。 */
    private void changeNumber(JsonObject layer,String key,double value){
        if(layer.get("locked").getAsBoolean())return;
        if(Set.of("x","y","rotation").contains(key)){
            double delta=value-layer.get(key).getAsDouble();var start=draft.scene.deepCopy();
            draft.edit(()->draft.transform(start,layer.get("x").getAsDouble(),layer.get("y").getAsDouble(),key.equals("x")?delta:0,key.equals("y")?delta:0,1,key.equals("rotation")?delta:0));
        }else draft.edit(()->layer.addProperty(key,value));
    }
    /** 拒绝非有限数与越界输入，服务端仍独立重新校验。 */
    static double bounded(String text,double min,double max){double value=Double.parseDouble(text);if(!Double.isFinite(value)||value<min||value>max)throw SignScene.invalid();return value;}
}
