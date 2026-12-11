package top.nanhaiblog.slcatcityfacilities;

import com.google.gson.*;
import java.util.*;
import top.nanhaiblog.slcatcityfacilities.roadsign.*;

/** 以错位文字复现用户排版问题，同时覆盖旋转、锁定、撤销及父子关系的保存约束。 */
public final class SignLayoutChecks {
    private static int assertions;
    /** 针对性断言无需测试框架实例。 */
    private SignLayoutChecks(){}
    /** 由原有标牌规则入口执行；失败直接终止任务。 */
    public static void verify(){alignment();spacing();hierarchy();System.out.println("Sign layout checks passed: "+assertions);}
    /** 三个尺寸不同的文字，明确避开牌面中心，便于区分局部对齐和全局居中。 */
    private static SignDraft sample(){var scene=SignScene.blank(1024,512);var layers=scene.getAsJsonArray("layers");
        layers.add(SignScene.layer("text","甲",120,90,40,40));layers.add(SignScene.layer("text","乙",270,140,80,60));layers.add(SignScene.layer("text","丙",500,190,60,80));
        var draft=new SignDraft(scene);draft.select(0,false);draft.select(1,true);draft.select(2,true);return draft;}
    /** 对齐必须改变选中对象之间的关系，主选坐标稳定；每种边与旋转几何共用生产边界。 */
    private static void alignment(){
        for(boolean vertical:List.of(false,true))for(int slot=0;slot<3;slot++){
            var d=sample();d.layers().get(1).getAsJsonObject().addProperty("rotation",35);var old=d.scene.deepCopy();int axis=vertical?1:0;
            new SignLayout(d).align(slot,vertical,SignLayout.Reference.PRIMARY);
            check(d.layers().get(0).equals(old.getAsJsonArray("layers").get(0)),"Primary object remains stationary");
            double target=anchor(d,0,axis,slot);near(anchor(d,1,axis,slot),target,"Rotated object shares primary anchor");near(anchor(d,2,axis,slot),target,"Third object shares primary anchor");
            d.history(false);check(d.scene.equals(old),"One undo restores whole alignment");
        }
        var d=sample();new SignLayout(d).align(1,true,SignLayout.Reference.PRIMARY);near(value(d,1,"y"),90,"Two letters share local row instead of board center");
        d=sample();new SignLayout(d).align(1,true,SignLayout.Reference.SELECTION);near(value(d,0,"y"),150,"Selection center considers unequal heights");
        d=sample();d.select(0,false);new SignLayout(d).align(1,true,SignLayout.Reference.BOARD);near(value(d,0,"y"),256,"Explicit board reference remains available");
        var before=d.scene.deepCopy();new SignLayout(d).align(1,false,SignLayout.Reference.PRIMARY);check(d.scene.equals(before),"Single primary alignment is a no-op");
        d=sample();new SignLayout(d).align(1,true,SignLayout.Reference.AUTO);near(value(d,1,"y"),90,"Auto multi-selection uses primary");
        d=sample();d.select(0,false);new SignLayout(d).align(1,true,SignLayout.Reference.AUTO);near(value(d,0,"y"),256,"Auto single root keeps board alignment available");
        d=sample();d.layers().get(1).getAsJsonObject().addProperty("locked",true);new SignLayout(d).align(1,true,SignLayout.Reference.PRIMARY);near(value(d,1,"y"),140,"Locked alignment target never moves");
        d=sample();d.group(true);new SignLayout(d).align(1,true,SignLayout.Reference.PRIMARY);near(value(d,2,"y"),90,"A single selected group allows arranging its members");
        d=sample();d.select(0,false);d.select(1,true);d.group(true);d.select(0,false);d.select(2,true);new SignLayout(d).align(1,true,SignLayout.Reference.PRIMARY);
        near(value(d,1,"y")-value(d,0,"y"),50,"Mixed groups remain rigid layout units");
    }
    /** 自动等空隙固定两端，指定间距只固定首项；负空隙、锁定和越界失败不能留下半成品。 */
    private static void spacing(){
        for(boolean vertical:List.of(false,true)){
            var d=sample();if(vertical){d.layers().get(1).getAsJsonObject().addProperty("y",240);d.layers().get(2).getAsJsonObject().addProperty("y",450);}
            int axis=vertical?1:0;String key=vertical?"y":"x";double first=value(d,0,key),last=value(d,2,key);var old=d.scene.deepCopy();
            new SignLayout(d).distribute(vertical,null);near(value(d,0,key),first,"Auto spacing fixes first");near(value(d,2,key),last,"Auto spacing fixes last");near(gap(d,0,1,axis),gap(d,1,2,axis),"Unequal sizes have equal edge gaps");
            d.history(false);check(d.scene.equals(old),"Spacing has one undo");
            d.select(2,false);d.select(0,true);d.select(1,true);new SignLayout(d).distribute(vertical,24.0);near(value(d,0,key),first,"Fixed spacing sorts spatially instead of selection order");near(gap(d,0,1,axis),24,"First explicit gap");near(gap(d,1,2,axis),24,"Second explicit gap");
        }
        var d=sample();d.select(0,false);d.select(1,true);new SignLayout(d).distribute(false,0.0);near(gap(d,0,1,0),0,"Two objects accept zero explicit gap");
        d=sample();d.layers().get(1).getAsJsonObject().addProperty("width",1000);final var overlap=d;rejectUnchanged(d,()->new SignLayout(overlap).distribute(false,null));
        d=sample();d.layers().get(1).getAsJsonObject().addProperty("locked",true);final var locked=d;rejectUnchanged(d,()->new SignLayout(locked).distribute(false,20.0));
        d=sample();final var badGap=d;rejectUnchanged(d,()->new SignLayout(badGap).distribute(false,Double.NaN));rejectUnchanged(d,()->new SignLayout(badGap).distribute(false,-1.0));
        d=sample();final var outside=d;rejectUnchanged(d,()->new SignLayout(outside).distribute(false,16384.0));
    }
    /** 层级保持绝对坐标并随父变换，身份重映射使复制、模板和排序不改变原有关系。 */
    private static void hierarchy(){
        var d=sample();d.select(0,false);d.select(1,true);var geometry=d.layers().get(1).deepCopy();d.parent(true);check(SignHierarchy.parent(d.layers(),1)==0,"Attach to primary");near(value(d,1,"x"),geometry.getAsJsonObject().get("x").getAsDouble(),"Attach keeps absolute position");
        d.select(1,false);d.select(2,true);d.parent(true);check(SignHierarchy.parent(d.layers(),2)==1,"Nested parenting");
        check(SignHierarchy.depth(d.layers(),2)==2&&SignHierarchy.order(d.layers()).equals(List.of(0,1,2)),"Layer tree shows parent before descendants");
        var serialized=JsonParser.parseString(d.scene.toString()).getAsJsonObject();check(SignScene.checked(serialized).equals(d.scene),"Relations survive checked JSON round trip");
        d.select(0,false);d.select(2,true);var start=d.scene.deepCopy();d.transform(start,120,90,10,20,2,90);
        near(value(d,0,"x"),130,"Parent moves once");near(value(d,1,"x"),30,"Child rotates and scales about parent pivot");near(value(d,2,"y"),870,"Explicitly selected grandchild transforms once");
        d=new SignDraft(serialized);d.select(0,false);d.duplicate();check(d.layers().size()==6&&SignHierarchy.parent(d.layers(),4)==3&&SignHierarchy.parent(d.layers(),5)==4,"Parent duplication includes and remaps nested children");
        check(!SignHierarchy.field(d.layers().get(0).getAsJsonObject(),"id").equals(SignHierarchy.field(d.layers().get(3).getAsJsonObject(),"id")),"Copies do not share identities");
        d=new SignDraft(serialized);d.select(1,false);new SignLayout(d).align(1,false,SignLayout.Reference.PARENT);near(value(d,1,"x"),120,"Child aligns to own parent, never board center");near(value(d,2,"x"),350,"Grandchild follows child alignment");
        d=new SignDraft(serialized);d.select(1,false);new SignLayout(d).align(1,false,SignLayout.Reference.AUTO);near(value(d,1,"x"),120,"Auto single child aligns to its parent");
        d=new SignDraft(serialized);d.select(2,false);d.select(0,true);final var cycle=d;rejectUnchanged(d,()->cycle.parent(true));
        d=new SignDraft(serialized);d.select(0,false);d.delete();check(d.layers().size()==2&&SignHierarchy.parent(d.layers(),0)==-1&&SignHierarchy.parent(d.layers(),1)==0,"Deleting parent preserves child subtree and removes dangling edge");near(value(d,0,"x"),270,"Surviving child stays in place");d.history(false);check(d.scene.equals(serialized),"Undo restores deleted parent and relation");
        d=new SignDraft(serialized);d.select(1,false);d.parent(false);check(SignHierarchy.parent(d.layers(),1)==-1&&SignHierarchy.parent(d.layers(),2)==1,"Unparent retains nested descendants");
        d=new SignDraft(serialized);d.select(0,false);d.reorder(1);check(SignHierarchy.parent(d.layers(),0)==1&&SignHierarchy.parent(d.layers(),2)==0,"Reordering cannot break stable parent identity");
        var duplicate=serialized.deepCopy();duplicate.getAsJsonArray("layers").get(2).getAsJsonObject().add("id",duplicate.getAsJsonArray("layers").get(0).getAsJsonObject().get("id"));reject(()->SignScene.checked(duplicate));
        var dangling=serialized.deepCopy();dangling.getAsJsonArray("layers").get(1).getAsJsonObject().addProperty("parent","missing");reject(()->SignScene.checked(dangling));
        var target=new SignDraft(SignScene.blank(1024,512));target.insert(serialized);target.insert(serialized);check(SignScene.checked(target.scene).getAsJsonArray("layers").size()==6,"Repeated template insert remaps IDs independently");
        var independent=sample();independent.layers().add(SignScene.layer("text","另一父节点",700,100,80,40));independent.select(0,false);independent.select(1,true);independent.parent(true);independent.select(3,false);independent.select(2,true);independent.parent(true);
        independent.select(1,false);independent.select(2,true);new SignLayout(independent).align(1,false,SignLayout.Reference.PARENT);near(value(independent,1,"x"),120,"First child uses own parent");near(value(independent,2,"x"),700,"Second child uses different own parent");
        d=new SignDraft(serialized);d.select(0,false);d.reorder(1);d.duplicate();check(d.layers().get(3).getAsJsonObject().get("name").getAsString().equals("乙")&&d.layers().get(4).getAsJsonObject().get("name").getAsString().equals("甲"),"Copy preserves paint order when parent is above child");
        d=new SignDraft(serialized);d.select(0,false);d.select(1,true);check(new SignLayout(d).unitCount()==1,"Parent and child do not form independent spacing units");
    }
    /** 读取单对象旋转后边界中的起点、中心或终点。 */
    private static double anchor(SignDraft d,int index,int axis,int slot){var b=SignLayout.bounds(d.layers(),List.of(index));return slot==0?b[axis]:slot==1?(b[axis]+b[axis+2])/2:b[axis+2];}
    /** 使用真实边界求相邻对象空隙，避免把中心距离相等误报为等间距。 */
    private static double gap(SignDraft d,int a,int b,int axis){return anchor(d,b,axis,0)-anchor(d,a,axis,2);}
    /** 读取图层数值字段。 */
    private static double value(SignDraft d,int index,String key){return d.layers().get(index).getAsJsonObject().get(key).getAsDouble();}
    /** 检查非法操作原子拒绝且不改变当前草稿。 */
    private static void rejectUnchanged(SignDraft d,Runnable action){var before=d.scene.deepCopy();reject(action);check(d.scene.equals(before),"Rejected operation leaves draft untouched");}
    /** 非法关系与几何必须抛出协议异常。 */
    private static void reject(Runnable action){try{action.run();}catch(IllegalArgumentException expected){assertions++;return;}throw new AssertionError("Invalid layout accepted");}
    /** 浮点几何允许机器误差，但不容忍可见位移。 */
    private static void near(double actual,double expected,String message){check(Math.abs(actual-expected)<1e-7,message+": "+actual+" != "+expected);}
    /** 累计业务断言并说明失败的预期行为。 */
    private static void check(boolean value,String message){assertions++;if(!value)throw new AssertionError(message);}
}
