package top.nanhaiblog.slcatcityfacilities.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.*;

/** 接收原生字体提交的像素位置与 UV，供道路贴地网格重用实际资源包字形，不读取或分发游戏字体文件。 */
final class RoadFontCapture implements VertexConsumer {
    /** 单个原生字形顶点；颜色、光照和法线由道路提交器统一设置。 */
    record Vertex(float x,float y,float u,float v) {}
    private final List<Vertex> vertices=new ArrayList<>();
    private float x,y,u,v;
    private boolean pending;
    /** 每个原生字体材质拥有独立捕获器，不能把不同图集的顶点混在同一组。 */
    RoadFontCapture() {}
    /** 保存当前完整顶点；旧版以 endVertex 结束，新版在下一次位置写入或收尾时结束。 */
    private void flush() {if(pending){vertices.add(new Vertex(x,y,u,v));pending=false;}}
    /** 返回完整四边形顶点并拒绝格式错误，调用方不能把不完整顶点交给 GPU。 */
    List<Vertex> finish() {flush();if(vertices.size()%4!=0)throw new IllegalArgumentException("Invalid native font quad");return List.copyOf(vertices);}
    //? if >=1.21.1 {
    /** 新版位置开始一个顶点；上一顶点的 UV 已由字体提交器补齐。 */
    @Override public VertexConsumer addVertex(float x,float y,float z) {flush();this.x=x;this.y=y;pending=true;return this;}
    /** 保留原生链式颜色调用，实际道路颜色取受校验对象设置。 */
    @Override public VertexConsumer setColor(int r,int g,int b,int a) {return this;}
    /** ARGB 重载在部分新版是抽象接口，所有现代目标使用同一无状态实现。 */
    @Override public VertexConsumer setColor(int color) {return this;}
    /** 原样保存字体图集坐标，不把字符临摹或转换成另一套字体。 */
    @Override public VertexConsumer setUv(float u,float v) {this.u=u;this.v=v;return this;}
    /** 道路统一不使用破坏叠层，仍满足原生提交契约。 */
    @Override public VertexConsumer setUv1(int u,int v) {return this;}
    /** 道路在实际绘制时使用统一光照。 */
    @Override public VertexConsumer setUv2(int u,int v) {return this;}
    /** 原像素法线不适用于地面，贴地后的法线由提交阶段提供。 */
    @Override public VertexConsumer setNormal(float x,float y,float z) {return this;}
    /** 字体四边形不使用线宽，1.21.11 起的接口扩展仍明确实现。 */
    //? if >=1.21.11 {
    @Override public VertexConsumer setLineWidth(float width) {return this;}
    //?}
    //?} else {
    /*/^* 旧版顶点写入后由 endVertex 明确完成。 ^/
    @Override public VertexConsumer vertex(double x,double y,double z) {flush();this.x=(float)x;this.y=(float)y;pending=true;return this;}
    /^* 实际道路颜色在贴地提交时设置。 ^/
    @Override public VertexConsumer color(int r,int g,int b,int a) {return this;}
    /^* 旧版沿用相同原生字体 UV。 ^/
    @Override public VertexConsumer uv(float u,float v) {this.u=u;this.v=v;return this;}
    /^* 旧版叠层在道路绘制时统一设置。 ^/
    @Override public VertexConsumer overlayCoords(int u,int v) {return this;}
    /^* 旧版光照在道路绘制时统一设置。 ^/
    @Override public VertexConsumer uv2(int u,int v) {return this;}
    /^* 忽略像素平面的法线，后续按地面绘制。 ^/
    @Override public VertexConsumer normal(float x,float y,float z) {return this;}
    /^* 原生字形完成顶点时写入不可变记录。 ^/
    @Override public void endVertex() {flush();}
    /^* 旧版默认颜色与字形位置捕获无关。 ^/
    @Override public void defaultColor(int r,int g,int b,int a) {}
    /^* 旧版颜色状态由实际绘制器管理，不保留资源包状态。 ^/
    @Override public void unsetDefaultColor() {}
    *///?}
}
