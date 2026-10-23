package top.nanhaiblog.slcatcityfacilities;

import java.util.List;
import top.nanhaiblog.slcatcityfacilities.roadmarking.*;

/** 不启动客户端的业务回归；断言曲线、拓扑、权限原子性、坏档和国标离散尺寸。 */
public final class RoadMarkingChecks {
    /** 测试入口无需实例。 */
    private RoadMarkingChecks() {}
    /** 执行可复现的道路核心检查，任一不符合约定的结果立即失败。 */
    public static void main(String[] args) {
        var style = new RoadStyle("white_dashed", List.of(new RoadStyle.Band(150, 0, 2000, 4000, 0xffffff)), true, "GB 5768.3-2025 5.2");
        var graph = new RoadGraph();
        var a = graph.addPoint(new RoadVector(0.1, 0.5, 0.1), 0);
        var sameCell = graph.addPoint(new RoadVector(0.2, 0.5, 0.2), 0);
        require(!a.id().equals(sameCell.id()), "同格多点必须保持不同身份");
        var b = graph.addPoint(new RoadVector(4, 0.5, 3), 1);
        var c = graph.addPoint(new RoadVector(9, 0.5, 2), 2);
        var d = graph.addPoint(new RoadVector(3, 0.5, 9), 3);
        var immediate=new RoadGraph(graph.snapshot());
        var ab=List.of(a.id(),b.id()); var bc=List.of(b.id(),c.id());
        immediate.connect(ab,style,immediate.revisions(ab),p->true);
        var savedFirst=immediate.between(a.id(),b.id());
        immediate.connect(bc,style,immediate.revisions(bc),p->true);
        require(immediate.between(a.id(),b.id()).equals(savedFirst),"逐段立即连接不能重拟合已经生效的前段");
        require(Math.abs(immediate.between(b.id(),c.id()).phase()-savedFirst.curve().length())<1e-9,"第二次点对提交必须继承同规格末端相位");
        var path = List.of(a.id(), b.id(), c.id());
        graph.connect(path, style, graph.revisions(path), p -> true);
        var first = graph.between(a.id(), b.id()); var survivor = graph.between(b.id(), c.id());
        var stale = graph.revisions(path);
        var branch = List.of(b.id(), d.id()); graph.connect(branch, style, graph.revisions(branch), p -> true);
        require(graph.between(a.id(), b.id()).equals(first) && graph.between(b.id(), c.id()).equals(survivor), "分支不能改变旧段");
        var before = graph.snapshot();
        rejected(() -> graph.connect(path, style, stale, p -> true)); require(before.equals(graph.snapshot()), "过期事务不能写入");
        rejected(() -> graph.removePoint(b.id(), graph.revisions(graph.neighbours(b.id())), p -> !p.id().equals(c.id())));
        require(before.equals(graph.snapshot()), "任一端点无权限时必须完整回滚");
        graph.removeSegment(a.id(), b.id(), graph.revisions(List.of(a.id(), b.id())), p -> true);
        require(graph.between(b.id(), c.id()).equals(survivor), "拆前段必须保留后段形状和相位");
        var inserted = graph.insert(survivor.id(), 0.37, 9, graph.revisions(List.of(b.id(), c.id())), p -> true);
        var left = graph.between(b.id(), inserted.id()); var right = graph.between(inserted.id(), c.id());
        require(graph.between(b.id(), c.id()) == null, "插点后旧点对不再直连");
        for (int i = 0; i <= 100; i++) {
            double t = i / 100.0;
            near(left.curve().at(t), survivor.curve().at(t * .37));
            near(right.curve().at(t), survivor.curve().at(.37 + t * .63));
        }
        require(Math.abs(right.phase() - left.phase() - left.curve().length()) < 1e-9, "插点相位必须连续");
        var restored = RoadGraphCodec.decode(RoadGraphCodec.encode(graph)); require(restored.snapshot().equals(graph.snapshot()), "存档重载必须保留精确曲线");
        var bad = RoadGraphCodec.encode(graph); bad.addProperty("schema", 99); rejected(() -> RoadGraphCodec.decode(bad));
        rejected(() -> new RoadVector(Double.NaN, 0, 0));
        for (var size : RoadArrows.Size.values()) for (var kind : RoadArrows.Kind.values()) {
            var outline = RoadArrows.outline(kind, size);
            var far = outline.stream().map(p->p.add(29_000_000,0,-29_000_000)).toList();
            require(Math.abs(RoadPolygon.area(far)-RoadPolygon.area(outline))<1e-7,"远坐标箭头面积不能因乘积相减丢失精度");
            RoadPolygon.triangles(far);
            var triangles=RoadPolygon.triangles(outline);
            double sum=triangles.stream().mapToDouble(t->Math.abs(RoadPolygon.area(t))).sum();
            require(Math.abs(sum-Math.abs(RoadPolygon.area(outline)))<1e-8,"箭头凹形三角化不得填入外侧区域");
            double zMin = outline.stream().mapToDouble(RoadVector::z).min().orElseThrow();
            double zMax = outline.stream().mapToDouble(RoadVector::z).max().orElseThrow();
            require(Math.abs(zMax-zMin-size.length*.01) < 1e-9, "箭头总长必须等于原图规格");
        }
        require(RoadArrows.Size.URBAN_FOUR_HALF.stem == 23 && RoadArrows.Size.URBAN_FOUR_HALF.junction == 203, "4.5 米规格不得等比推算");
        for(var size:RoadArrows.Size.values()) {
            var combined=RoadArrows.outline(RoadArrows.Kind.STRAIGHT_LEFT,size);
            require(Math.abs(Math.abs(combined.get(7).x()-combined.get(8).x())-
                    Math.abs(combined.get(7).z()-combined.get(8).z()))<1e-9,"直行兼左转的斜边必须满足图示 45 度，侧箭头顶端不能对齐主箭头肩部");
            var turn=RoadArrows.outline(RoadArrows.Kind.LEFT,size);
            require(Math.abs(Math.abs(turn.get(7).x()-turn.get(8).x())-
                    Math.abs(turn.get(7).z()-turn.get(8).z()))<=.010001,"转弯内边应保持斜向，4.5 米图仅容忍整数厘米取整");
        }
        rejected(()->new RoadStyle.Band(150,Integer.MIN_VALUE,0,0,0xffffff));
        regions();
        moves();
        joins();
        transverseJoins();
        surfaces();
        reviewRegressions();
        parking();
        texts();
        bindings();
        contours();
        graphics();
        repeatsAndBudgets();
        wire();
        for(var preset:RoadStyles.ALL.values())for(double length:new double[]{.05,.99,2.01})for(var paint:RoadPaint.segment(new RoadGraph.Segment(java.util.UUID.randomUUID(),java.util.UUID.randomUUID(),java.util.UUID.randomUUID(),RoadCurve.line(new RoadVector(0,1,0),new RoadVector(length,1,0)),preset,.2,0)))RoadPolygon.validate(paint.vertices());
        if(args.length==1)RoadGeometryExport.write(java.nio.file.Path.of(args[0]));
        System.out.println("Road marking checks passed: topology, subdivision, phase, atomic rejection, persistence, arrow dimensions, concave regions and crosswalk coverage");
    }
    /** 最大平滑轮廓及点序保留双精度且留在旧信封预算内，损坏 Base64、截断字节和无穷高度不能接受。 */
    private static void wire() {
        var vertices=new java.util.ArrayList<RoadVector>();for(int i=0;i<512;i++)vertices.add(new RoadVector(29_000_000+i*.0625,12.123456789,-29_000_000+i*.0625));
        String packed=RoadWireCodec.vertices(vertices);require(packed.length()==16384&&RoadWireCodec.vertices(packed).equals(vertices),"最大轮廓不能因信封限制丢失双精度坐标");
        var points=new java.util.ArrayList<RoadGraph.Point>();for(int i=0;i<130;i++)points.add(new RoadGraph.Point(java.util.UUID.randomUUID(),vertices.get(i),0,12.5,.0625,99));
        var restored=RoadWireCodec.points(RoadWireCodec.points(points));for(int i=0;i<points.size();i++)require(restored.get(i).id().equals(points.get(i).id())&&restored.get(i).position().equals(points.get(i).position())&&restored.get(i).terrain().equals(points.get(i).terrain())&&restored.get(i).display().equals(points.get(i).display()),"预览点必须保留身份、参考、路面层及微调");
        rejected(()->RoadWireCodec.vertices("AAAA"));rejected(()->RoadWireCodec.points("!"));
        var graph=new RoadGraph();graph.addPoint(new RoadVector(0,1,0),0);var encoded=RoadGraphCodec.encode(graph);encoded.getAsJsonArray("points").get(0).getAsJsonObject().addProperty("revision",1.5);rejected(()->RoadGraphCodec.decode(encoded));
        var a=graph.snapshot().points().get(0);var b=graph.addPoint(new RoadVector(0,1,-1),0);var refs=List.of(a.id(),b.id());graph.addText(a.id(),b.id(),"停",RoadText.Settings.defaults(),graph.revisions(refs),p->true);
        var unknown=RoadGraphCodec.encode(graph);unknown.getAsJsonArray("texts").get(0).getAsJsonObject().addProperty("kind","UNKNOWN_FUTURE_KIND");rejected(()->RoadGraphCodec.decode(unknown));
    }
    /** 标准表格间距与组内条数生成独立对象；预算、权限与重复身份失败在整组写入之前拒绝。 */
    private static void repeatsAndBudgets() {
        var graph=new RoadGraph();var a=graph.addPoint(new RoadVector(0,1,0),0);var b=graph.addPoint(new RoadVector(0,1,-1),0);var refs=List.of(a.id(),b.id());
        var settings=RoadRepeat.Settings.defaults(RoadRepeat.Kind.DISTANCE_CHEVRON);
        var layout=RoadRepeat.layout(RoadRepeat.Kind.DISTANCE_CHEVRON,settings,a.position(),b.position());
        require(layout.size()==4&&layout.get(0).a().distance(layout.get(1).a())==5&&layout.get(0).a().distance(layout.get(2).a())==50,"折线车距标记必须两道一组、组间五十米");
        var before=graph.snapshot();rejected(()->graph.repeat(RoadRepeat.Kind.DISTANCE_CHEVRON,settings,refs,graph.revisions(refs),p->p.position().z()>-20,p->0));require(graph.snapshot().equals(before),"重复末组权限失败须整组回滚");
        graph.repeat(RoadRepeat.Kind.DISTANCE_CHEVRON,settings,refs,graph.revisions(refs),p->true,p->0);require(graph.snapshot().symbols().size()==4,"重复结果为四个独立图形");
        var symbol=graph.snapshot().symbols().get(1);graph.removeSymbol(symbol.id(),graph.revisions(List.of(symbol.anchor(),symbol.direction())),p->true);require(graph.snapshot().symbols().size()==3,"拆一件不删除重复整组");
        var bad=new RoadStyle("custom_small_dashes",List.of(new RoadStyle.Band(1,0,1,1,0xffffff)),true,"自定义");
        var segment=new RoadGraph.Segment(java.util.UUID.randomUUID(),a.id(),b.id(),RoadCurve.line(a.position(),a.position().add(100,0,0)),bad,0,0);
        rejected(()->RoadPaint.segment(segment));
        var colliding=new RoadSymbol(a.id(),a.id(),b.id(),RoadArrows.Kind.STRAIGHT,RoadArrows.Size.THREE,0);
        rejected(()->graph.addSymbol(colliding,graph.revisions(refs),p->true));
        require(RoadStyles.reverse(RoadStyles.ALL.get("variable_direction_left")).id().equals("variable_direction_right"),"反向可变导向齿必须显式镜像");
        rejected(()->new RoadText(java.util.UUID.randomUUID(),a.id(),b.id(),"公交",new RoadText.Settings(RoadText.Font.MINECRAFT,1500,500,0,true,0xffd52a,false),RoadText.Kind.SPEED_MAX,0));
        rejected(()->new RoadText(java.util.UUID.randomUUID(),a.id(),b.id(),"60",new RoadText.Settings(RoadText.Font.MINECRAFT,3000,1000,0,false,0xffffff,false),RoadText.Kind.SPEED_MAX,0));
        rejected(()->new RoadText(java.util.UUID.randomUUID(),a.id(),b.id(),"公交",new RoadText.Settings(RoadText.Font.MINECRAFT,3000,1000,100,true,0xffffff,false),0));
    }
    /** 全部独立图形可生成有面积的凸片；环、车轮与让行三角孔洞保留，定义及自定义位保存往返。 */
    private static void graphics() {
        var graph=new RoadGraph();var a=graph.addPoint(new RoadVector(0,1,0),0);var b=graph.addPoint(new RoadVector(0,1,-1),0);var refs=List.of(a.id(),b.id());
        for(var kind:RoadGraphics.Kind.values()) {
            var settings=RoadGraphics.Settings.defaults(kind);var paints=RoadGraphics.paints(kind,settings,RoadArrows.Size.THREE);
            require(!paints.isEmpty()&&paints.stream().mapToDouble(p->Math.abs(RoadPolygon.area(p.vertices()))).sum()>0,"独立图形必须具有实际涂料: "+kind);
            for(var paint:paints)require(paint.vertices().size()>=3,"含孔图形必须分解为凸片");
            if(kind==RoadGraphics.Kind.CROSSWALK_WARNING||kind==RoadGraphics.Kind.YIELD_TRIANGLE)
                require(paints.stream().noneMatch(p->RoadPolygon.contains(p.vertices(),0,0)),"菱形及让行三角中心必须留空: "+kind);
            var symbol=new RoadSymbol(java.util.UUID.randomUUID(),a.id(),b.id(),null,RoadArrows.Size.THREE,kind,settings,0);
            graph.addSymbol(symbol,graph.revisions(refs),p->true);
        }
        var saved=RoadGraphCodec.decode(RoadGraphCodec.encode(graph));require(saved.snapshot().equals(graph.snapshot()),"独立图形元数据必须保存往返");
        for(var style:RoadStyles.ALL.values()) {
            var segment=new RoadGraph.Segment(java.util.UUID.randomUUID(),a.id(),b.id(),RoadCurve.line(new RoadVector(0,1,0),new RoadVector(0,1,-12)),style,0,0);
            require(!RoadPaint.segment(segment).isEmpty(),"目录线型必须有实际图案: "+style.id());
        }
    }
    /** 轮廓圆滑与移出引用不删除公共点，独立轴仍有效，过期或自交编辑保留完整原图。 */
    private static void contours() {
        var graph=new RoadGraph();var refs=new java.util.ArrayList<java.util.UUID>();
        for(var p:List.of(new RoadVector(0,1,0),new RoadVector(6,1,0),new RoadVector(6,1,4),new RoadVector(0,1,4)))refs.add(graph.addPoint(p,0).id());
        var region=graph.addRegion(RoadRegion.Kind.V_HATCH_WHITE,List.of(refs.get(0),refs.get(1),refs.get(2),refs.get(3),refs.get(0),refs.get(2)),graph.revisions(refs),p->true);
        graph.editRegion(region.id(),refs,region.axis(),region.parameters(),java.util.Set.of(refs.get(1)),graph.revisions(refs),p->true);
        region=graph.snapshot().regions().get(0);require(region.outline(graph).size()==7,"单角圆滑应生成确定边界，不改变原点身份");
        var contour=List.of(refs.get(0),refs.get(1),refs.get(3));
        graph.editRegion(region.id(),contour,region.axis(),region.parameters(),java.util.Set.of(),graph.revisions(refs),p->true);
        require(graph.point(refs.get(2))!=null&&graph.snapshot().regions().get(0).axis().contains(refs.get(2)),"移出轮廓仍保留独立方向引用");
        var restored=RoadGraphCodec.decode(RoadGraphCodec.encode(graph));require(restored.snapshot().equals(graph.snapshot()),"轮廓与轴及圆滑元数据必须保存往返");
        var before=graph.snapshot();var edited=graph.snapshot().regions().get(0);
        rejected(()->graph.editRegion(edited.id(),List.of(refs.get(0),refs.get(2),refs.get(1),refs.get(3)),edited.axis(),edited.parameters(),java.util.Set.of(),graph.revisions(refs),p->true));
        require(graph.snapshot().equals(before),"自交轮廓编辑必须原子拒绝");
        rejected(()->new RoadText(java.util.UUID.randomUUID(),refs.get(0),refs.get(1),"公\u202e交",RoadText.Settings.defaults(),0));
    }
    /** 表面跟随批量提交以避免同格点的临时重合，旧档案的显式高度偏移及精确插点参考同时保留。 */
    private static void bindings() {
        var a=new RoadGraph.Point(java.util.UUID.randomUUID(),new RoadVector(.5,1,.5),0,null,0,0);
        var b=new RoadGraph.Point(java.util.UUID.randomUUID(),new RoadVector(.5,1.5,.5),0,null,0,0);
        var graph=new RoadGraph(new RoadGraph.Snapshot(0,List.of(a,b),List.of()));
        graph.followSurface(java.util.Map.of(a.id(),.5,b.id(),.5),java.util.Map.of(a.id(),1.0,b.id(),1.0));
        require(graph.point(a.id()).display().y()==.5&&graph.point(b.id()).display().y()==1&&graph.point(b.id()).offsetY()==.5,"批量跟随须保留旧点高度偏移而不受临时重合影响");
        require(graph.pointsAt(0).size()==2,"真实支撑索引须保留同格多点");
        var saved=graph.snapshot();require(RoadGraphCodec.decode(RoadGraphCodec.encode(graph)).snapshot().equals(saved),"真实表面与偏移须保留");
        var c=graph.addPoint(new RoadVector(10,2,.5),1);var refs=List.of(a.id(),c.id());
        graph.connect(refs,RoadStyles.ALL.get("white_solid"),graph.revisions(refs),p->true);var curve=graph.between(a.id(),c.id()).curve();
        var inserted=graph.insert(graph.between(a.id(),c.id()).id(),.5,2,2,graph.revisions(refs),p->true);
        require(inserted.position().equals(curve.at(.5))&&inserted.display().y()==2,"精确插点的控制参考与实际标记顶面须分开保存");
    }
    /** 文字必须以整组中心定位、距离只定向；验证有限内容、单字规格、共享点强拆及存档恢复。 */
    private static void texts() {
        var graph=new RoadGraph();var a=graph.addPoint(new RoadVector(0,1,0),0);var b=graph.addPoint(new RoadVector(0,1,-1),0);
        var refs=List.of(a.id(),b.id());var settings=RoadText.Settings.defaults();
        var text=graph.addText(a.id(),b.id(),"公交专用",settings,graph.revisions(refs),p->true);var outline=text.outline(graph);
        require(Math.abs(RoadPolygon.area(outline))==18,"四个三米字高与三段两米间隔须构成十八米整组外框");
        require(Math.abs(outline.stream().mapToDouble(RoadVector::z).average().orElseThrow())<1e-8,"文字整组须围绕定位点中心展开");
        var before=outline;graph.movePoint(b.id(),new RoadVector(0,1,-10),0,graph.revisions(refs),p->true);
        require(graph.snapshot().texts().get(0).outline(graph).equals(before),"方向点距离不能拉伸文字");
        rejected(()->graph.addText(a.id(),b.id(),"非法§a格式",settings,graph.revisions(refs),p->true));
        rejected(()->graph.addText(a.id(),b.id(),"超长".repeat(20),settings,graph.revisions(refs),p->true));
        var saved=graph.snapshot();require(RoadGraphCodec.decode(RoadGraphCodec.encode(graph)).snapshot().equals(saved),"文字内容、字体及尺寸须往返保存");
        graph.removePoint(b.id(),graph.revisions(graph.neighbours(b.id())),p->true);
        require(graph.snapshot().texts().isEmpty()&&graph.point(a.id())!=null,"强拆方向点须删除引用文字并保留其他点");
    }
    /** 成排车位拆中格保留邻格共边，单格尺寸编辑不移动其他格及独立箭头，拒绝失败整行写入。 */
    private static void parking() {
        var graph=new RoadGraph();var a=graph.addPoint(new RoadVector(0,1,0),0);var b=graph.addPoint(new RoadVector(2.5,1,0),0);
        var c=graph.addPoint(new RoadVector(0,1,1),0);var refs=List.of(a.id(),b.id(),c.id());
        var parameters=RoadRegion.Parameters.defaults(RoadRegion.Kind.PARKING_OPEN);
        graph.addParking(RoadRegion.Kind.PARKING_OPEN,refs,new RoadParking.Settings(2500,5000,90,5),parameters,graph.revisions(refs),p->true,p->0);
        var row=graph.snapshot().regions();require(row.size()==5,"一行必须生成五个可独立编辑的车位");
        require(row.get(1).points().get(1).equals(row.get(2).points().get(0))&&row.get(1).points().get(2).equals(row.get(2).points().get(3)),"相邻车位必须实际共用角点身份");
        var before=row.get(1);graph.removeRegion(row.get(2).id(),graph.revisions(row.get(2).refs()),p->true);
        require(graph.snapshot().regions().contains(before)&&graph.point(before.points().get(1))!=null,"拆除中格须保留邻格和共用边角");
        var target=row.get(0);var symbol=graph.addSymbol(target.points().get(0),target.points().get(1),RoadArrows.Kind.STRAIGHT,RoadArrows.Size.THREE,graph.revisions(target.refs()),p->true);
        var outline=symbol.outline(graph);var neighbour=row.get(1).outline(graph);
        graph.resizeParking(target.id(),new RoadParking.Settings(3000,6000,90,1),parameters,graph.revisions(target.refs()),p->true,p->0);
        require(graph.snapshot().regions().stream().filter(r->r.id().equals(row.get(1).id())).findFirst().orElseThrow().outline(graph).equals(neighbour),"改单格尺寸不能推移邻格");
        require(symbol.outline(graph).equals(outline),"改单格尺寸不能移动独立箭头引用点");
        var saved=graph.snapshot();rejected(()->graph.addParking(RoadRegion.Kind.PARKING,refs,new RoadParking.Settings(2500,5000,90,5),parameters,graph.revisions(refs),p->p.position().x()<5,p->0));
        require(saved.equals(graph.snapshot()),"整行任一角点无权限须原子失败");
        require(RoadGraphCodec.decode(RoadGraphCodec.encode(graph)).snapshot().equals(saved),"单格分离引用必须持久化");
    }
    /** 检查虚线真实长度、凹形联合遮盖，以及阶梯水平踏面和立面，缺口不得斜跨或落向下一层。 */
    private static void surfaces() {
        var style=RoadStyles.ALL.get("white_dashed");var curve=RoadCurve.line(new RoadVector(0,1,0),new RoadVector(10,1,0));
        var segment=new RoadGraph.Segment(java.util.UUID.randomUUID(),java.util.UUID.randomUUID(),java.util.UUID.randomUUID(),curve,style,0,0);
        double area=RoadPaint.segment(segment).stream().mapToDouble(p->Math.abs(RoadPolygon.area(p.vertices()))).sum();
        require(Math.abs(area-.6)<1e-8,"十米路径的两节两米实画必须保持精确面积");
        var paint=List.of(new RoadVector(0,1,0),new RoadVector(4,1,0),new RoadVector(4,1,1),new RoadVector(0,1,1));
        var mask=List.of(new RoadVector(1.123,1,-1),new RoadVector(2.789,1,-1),new RoadVector(2.789,1,2),new RoadVector(1.123,1,2));
        var pieces=RoadPaint.subtract(paint,mask);
        require(Math.abs(pieces.stream().mapToDouble(p->Math.abs(RoadPolygon.area(p))).sum()-(4-1.666))<1e-8,"遮盖必须裁到真实边界，不按采样中点吞线");
        require(RoadPaint.subtract(mask,mask).isEmpty(),"完整重叠区域不得在填充间隙露出车道线");
        var faces=RoadSurface.map(paint,p->p.x()<2?1:1.5);
        require(faces.stream().anyMatch(f->f.vertices().stream().mapToDouble(RoadVector::y).max().orElseThrow()
                -f.vertices().stream().mapToDouble(RoadVector::y).min().orElseThrow()>.49),"台阶需要独立立面包覆");
        for(var f:faces) {
            double yMin=f.vertices().stream().mapToDouble(RoadVector::y).min().orElseThrow(),yMax=f.vertices().stream().mapToDouble(RoadVector::y).max().orElseThrow();
            require(Math.abs(yMax-yMin)<1e-8||f.vertices().stream().allMatch(p->Math.abs(p.x()-2)<.003),"不得斜跨不同高度踏面");
        }
        var gap=RoadSurface.map(paint,p->p.x()>=1&&p.x()<3?Double.NaN:1);
        double top=gap.stream().filter(f->Math.abs(RoadPolygon.area(f.vertices()))>1e-10).mapToDouble(f->Math.abs(RoadPolygon.area(f.vertices()))).sum();
        require(Math.abs(top-2)<1e-8,"缺口只隐藏无支撑部分");
    }
    /** 长斜线须完整贴地且保持面积、虚线节距；减速菱形无效周期须在进入存档之前拒绝。 */
    private static void reviewRegressions() {
        for(double extent:new double[]{200,1024}) {
            var graph=new RoadGraph();var a=graph.addPoint(new RoadVector(.5,64,.5),0);
            var b=graph.addPoint(new RoadVector(extent+.5,64,extent+.5),0);var refs=List.of(a.id(),b.id());
            graph.connect(refs,RoadStyles.ALL.get("white_solid"),graph.revisions(refs),p->true);
            var segment=graph.snapshot().segments().get(0);double area=0;
            for(var paint:RoadPaint.segment(segment)) for(var face:RoadSurface.map(paint.vertices(),p->64))
                area+=Math.abs(RoadPolygon.area(face.vertices()));
            require(Math.abs(area-Math.sqrt(2)*extent*.15)<1e-6,"长斜线贴地不得拒绝、截断或重叠");
            require(RoadGraphCodec.decode(RoadGraphCodec.encode(graph)).snapshot().equals(graph.snapshot()),"分片不得改变道路身份及保存定义");
        }
        var curve=RoadCurve.line(new RoadVector(0,64,0),new RoadVector(65,64,0));
        var dashed=new RoadStyle("custom_long_dash",List.of(new RoadStyle.Band(150,0,20000,4000,0xffffff)),true,"custom");
        var segment=new RoadGraph.Segment(java.util.UUID.randomUUID(),java.util.UUID.randomUUID(),java.util.UUID.randomUUID(),curve,dashed,3,0);
        var paints=RoadPaint.segment(segment);
        require(Math.abs(paints.stream().mapToDouble(p->Math.abs(RoadPolygon.area(p.vertices()))).sum()-57*.15)<1e-8,"长虚线分片须保留非零相位及三处实画长度");
        for(double x=.25;x<65;x+=.5) {
            final double sample=x;
            require(paints.stream().anyMatch(p->RoadPolygon.contains(p.vertices(),sample,0))==painted(dashed.bands().get(0),3+x),"分片不得重置虚线相位或填入间隔");
        }
        for(var preset:RoadStyles.ALL.values()) if(preset.id().startsWith("longitudinal_slow")) {
            var band=preset.bands().get(0);
            rejected(()->new RoadStyle("custom_"+preset.id(),List.of(new RoadStyle.Band(band.width(),band.offset(),0,0,band.rgb())),false,"custom"));
            var valid=new RoadStyle("custom_"+preset.id(),preset.bands(),false,"custom");
            var graph=new RoadGraph();var a=graph.addPoint(curve.start(),0);var b=graph.addPoint(curve.end(),0);var refs=List.of(a.id(),b.id());
            graph.connect(refs,valid,graph.revisions(refs),p->true);
            require(!RoadPaint.segment(graph.snapshot().segments().get(0)).isEmpty(),"合法自定义菱形必须保留实际图案");
            var encoded=RoadGraphCodec.encode(graph);var invalid=encoded.getAsJsonArray("segments").get(0).getAsJsonObject().getAsJsonObject("style").getAsJsonArray("bands").get(0).getAsJsonObject();
            invalid.addProperty("dash",0);invalid.addProperty("gap",0);rejected(()->RoadGraphCodec.decode(encoded));
        }
    }
    /** 测试参考公式按累计米数判断实画区间，支持负相位；只作断言基准，不参与生产绘制。 */
    private static boolean painted(RoadStyle.Band band,double metres) {
        return band.dash()==0||((metres*1000%(band.dash()+band.gap()))+band.dash()+band.gap())%(band.dash()+band.gap())<band.dash();
    }
    /** 接通反向保存的路径须保留轨迹及图案方向，分支独立，非法闭环完整回滚。 */
    private static void joins() {
        var graph=new RoadGraph(); var a=graph.addPoint(new RoadVector(0,0,0),0);
        var b=graph.addPoint(new RoadVector(4,0,0),1); var c=graph.addPoint(new RoadVector(8,0,0),2);
        var d=graph.addPoint(new RoadVector(12,0,0),3); var style=RoadStyles.ALL.get("white_dashed");
        var ab=List.of(a.id(),b.id());var dc=List.of(d.id(),c.id());var bc=List.of(b.id(),c.id());
        graph.connect(ab,style,graph.revisions(ab),p->true);graph.connect(dc,style,graph.revisions(dc),p->true);
        var old=graph.between(d.id(),c.id());graph.connect(bc,style,graph.revisions(bc),p->true);
        require(graph.between(c.id(),d.id()).curve().equals(old.curve()),"反向路径接通不能重拟合旧曲线");
        var joined=graph.between(c.id(),d.id());
        for(double t=.05;t<4;t+=.1) require(painted(style.bands().get(0),joined.phase()+t)==painted(style.bands().get(0),12-t),"反向保存段须按同一路径连续排列");
        require(Math.abs(graph.between(b.id(),c.id()).phase()-4)<1e-8,"新连接段须继承前段相位");
        var e=graph.addPoint(new RoadVector(-4,0,0),4);var ae=List.of(a.id(),e.id());
        graph.connect(ae,style,graph.revisions(ae),p->true);
        var extension=graph.between(a.id(),e.id());
        for(double t=.05;t<4;t+=.1) require(painted(style.bands().get(0),extension.phase()+t)==painted(style.bands().get(0),-t),"反向末端续接必须保留旧图案");
        var before=graph.snapshot();var close=List.of(e.id(),d.id());
        rejected(()->graph.connect(close,style,graph.revisions(close),p->true));
        require(before.equals(graph.snapshot()),"闭环不能暗改固定国标节距");
        var loop=new RoadGraph();var points=List.of(loop.addPoint(new RoadVector(0,1,0),0),loop.addPoint(new RoadVector(4,1,0),0),
                loop.addPoint(new RoadVector(4,1,4),0),loop.addPoint(new RoadVector(0,1,4),0));
        var closed=new java.util.ArrayList<java.util.UUID>(points.stream().map(RoadGraph.Point::id).toList());closed.add(points.get(0).id());
        var custom=new RoadStyle("custom_white_dashed",style.bands(),true,"自定义规格");
        loop.connect(closed,custom,loop.revisions(closed),p->true);
        var edges=loop.snapshot().segments();double total=edges.stream().mapToDouble(s->s.curve().length()).sum();var adjusted=edges.get(0).style().bands().get(0);
        double repeats=total*1000/(adjusted.dash()+adjusted.gap());
        require(Math.abs(repeats-Math.rint(repeats))<1e-8&&adjusted.dash()==2000,"自定义闭环须均分间隔并保留每节实画长度");
        require(edges.stream().allMatch(s->s.style().equals(edges.get(0).style())),"闭环所有独立段必须使用同一派生间隔");
        var survived=edges.get(1);loop.removeSegment(edges.get(0).from(),edges.get(0).to(),loop.revisions(List.of(edges.get(0).from(),edges.get(0).to())),p->true);
        require(loop.segment(survived.id()).equals(survived)&&loop.snapshot().segments().size()==3,"拆一段只能打开环，后段相位保留");
        var curve=RoadCurve.line(new RoadVector(0,0,0),new RoadVector(10,0,0));
        require(Math.abs(curve.nearest(new RoadVector(3.7,0,.05))-.37)<1e-7,"路面插点必须取原曲线精确参数");
    }
    /** 横向停止、让行及减速线可直接共用纵向线端点；覆盖两端接入、反选、反向铺设、自定义、移动与保存。
     * 新旧线的类别互换时仍须独立定向；纵向虚实换样式和同类横向线续接继续保留原末端切向。
     */
    private static void transverseJoins() {
        var lane=RoadStyles.ALL.get("double_yellow");
        for(String name:List.of("stop_200","stop_300","stop_400","stop_yield","slow_yield","transverse_slow","toll_slow"))
            for(boolean custom:List.of(false,true))for(boolean reverse:List.of(false,true))for(boolean transverseFirst:List.of(false,true))for(boolean bothEnds:List.of(false,true)) {
                var preset=RoadStyles.ALL.get(name);
                var transverse=custom?new RoadStyle("custom_"+name,preset.bands(),preset.lane(),"自定义规格"):preset;
                var graph=new RoadGraph();var a=graph.addPoint(new RoadVector(0,0,-8),0);
                var b=graph.addPoint(new RoadVector(0,0,0),1);var c=graph.addPoint(new RoadVector(8,0,0),2);
                var d=graph.addPoint(new RoadVector(8,0,-8),3);
                var ab=reverse?List.of(b.id(),a.id()):List.of(a.id(),b.id());
                var dc=reverse?List.of(c.id(),d.id()):List.of(d.id(),c.id());
                var existing=transverseFirst?transverse:lane;var added=transverseFirst?lane:transverse;
                graph.connect(ab,existing,graph.revisions(ab),p->true);
                if(bothEnds)graph.connect(dc,existing,graph.revisions(dc),p->true);
                var old=graph.snapshot().segments();var refs=reverse?List.of(c.id(),b.id()):List.of(b.id(),c.id());
                graph.connect(refs,added,graph.revisions(refs),p->true);
                require(graph.between(b.id(),c.id()).curve().isLine(),name+" 与纵向线共享端点时不得继承切向而弯曲");
                require(old.stream().allMatch(s->s.equals(graph.segment(s.id()))),"横纵标线接入不能修改已有段");
                graph.movePoint(b.id(),b.position().add(0,0,.0625),b.support(),graph.revisions(graph.neighbours(b.id())),p->true);
                require(graph.between(b.id(),c.id()).curve().isLine(),"共享点微调后横纵独立直段仍须为直线");
                require(RoadGraphCodec.decode(RoadGraphCodec.encode(graph)).snapshot().equals(graph.snapshot()),"独立方向及共享点保存重载必须保留");
            }
        for(var styles:List.of(List.of("white_dashed","white_solid"),List.of("stop_200","stop_400"))) {
            var graph=new RoadGraph();var a=graph.addPoint(new RoadVector(0,0,-8),0);
            var b=graph.addPoint(new RoadVector(0,0,0),1);var c=graph.addPoint(new RoadVector(8,0,0),2);
            var ab=List.of(a.id(),b.id());var bc=List.of(b.id(),c.id());
            graph.connect(ab,RoadStyles.ALL.get(styles.get(0)),graph.revisions(ab),p->true);
            var old=graph.between(a.id(),b.id());graph.connect(bc,RoadStyles.ALL.get(styles.get(1)),graph.revisions(bc),p->true);
            var curve=graph.between(b.id(),c.id()).curve();
            near(curve.first(),b.position().add(0,0,8.0/3));
            require(old.equals(graph.between(a.id(),b.id())),"同类平滑续接仍须保留前段");
        }
    }
    /** 移动共享点须更新直段与后续相位、保留身份，并对权限、重合及无效区域完整回滚。 */
    private static void moves() {
        var graph=new RoadGraph();
        var a=graph.addPoint(new RoadVector(.5,1,.5),0);var b=graph.addPoint(new RoadVector(4.5,1,.5),1);
        var c=graph.addPoint(new RoadVector(8.5,1,.5),2);var d=graph.addPoint(new RoadVector(12.5,1,.5),3);
        var ids=List.of(a.id(),b.id(),c.id(),d.id());
        graph.connect(ids,RoadStyles.ALL.get("white_dashed"),graph.revisions(ids),p->true);
        var last=graph.between(c.id(),d.id());
        graph.movePoint(b.id(),b.position().add(0,0,1.0/16),1,graph.revisions(graph.neighbours(b.id())),p->true);
        var ab=graph.between(a.id(),b.id());var bc=graph.between(b.id(),c.id());
        near(ab.curve().at(.5),a.position().lerp(graph.point(b.id()).position(),.5));
        require(Math.abs(bc.phase()-ab.curve().length())<1e-8,"推移后中间段相位必须连续");
        require(Math.abs(graph.between(c.id(),d.id()).phase()-ab.curve().length()-bc.curve().length())<1e-8,"推移必须更新后续虚线相位");
        require(graph.between(c.id(),d.id()).curve().equals(last.curve()),"后续段不能改变形状");
        var before=graph.snapshot();
        rejected(()->graph.movePoint(b.id(),b.position(),9,graph.revisions(graph.neighbours(b.id())),p->p.support()!=9));
        rejected(()->graph.movePoint(b.id(),a.position(),0,graph.revisions(graph.neighbours(b.id())),p->true));
        require(graph.snapshot().equals(before),"权限和重合失败必须保留完整图");
        require(RoadGraphCodec.decode(RoadGraphCodec.encode(graph)).snapshot().equals(before),"推移后位置和引用必须持久化");
        var regionGraph=new RoadGraph();var p=regionGraph.addPoint(new RoadVector(0,0,0),0);
        var q=regionGraph.addPoint(new RoadVector(4,0,0),1);var r=regionGraph.addPoint(new RoadVector(0,0,3),2);
        var refs=List.of(p.id(),q.id(),r.id());regionGraph.addRegion(RoadRegion.Kind.GRID,refs,regionGraph.revisions(refs),x->true);
        var symbol=regionGraph.addSymbol(p.id(),q.id(),RoadArrows.Kind.STRAIGHT,RoadArrows.Size.THREE,regionGraph.revisions(refs),x->true);
        regionGraph.movePoint(p.id(),p.position().add(0,0,-1.0/16),0,regionGraph.revisions(refs),x->true);
        require(regionGraph.snapshot().regions().get(0).revision()==1 && regionGraph.snapshot().symbols().get(0).revision()==symbol.revision()+1,
                "共享点移动必须更新区域和图形同步修订");
        var saved=regionGraph.snapshot();
        var degenerate=regionGraph.point(p.id()).position().lerp(q.position(),.5);
        rejected(()->regionGraph.movePoint(r.id(),degenerate,2,regionGraph.revisions(refs),x->true));
        require(regionGraph.snapshot().equals(saved),"区域退化必须整笔拒绝");
    }
    /** 验证三点横道、凹形裁切、白色网状线及区域引用删除，避免仅验证对象可以构造。 */
    private static void regions() {
        var graph = new RoadGraph();
        var a = graph.addPoint(new RoadVector(0, .5, 0), 0);
        var b = graph.addPoint(new RoadVector(8, .5, 0), 1);
        var c = graph.addPoint(new RoadVector(0, .5, 3), 2);
        var ids = List.of(a.id(), b.id(), c.id());
        var crossing = graph.addRegion(RoadRegion.Kind.CROSSWALK, ids, graph.revisions(ids), p -> true);
        var outline = crossing.outline(graph);
        require(Math.abs(RoadPolygon.area(outline)) == 24, "三点横道必须保持定义边和宽度");
        double paint = RoadRegionGeometry.build(crossing.kind(), outline).stream()
                .mapToDouble(p -> Math.abs(RoadPolygon.area(p.vertices()))).sum();
        require(Math.abs(paint - 9.6) < 1e-8, "横道八个 0.4 米白条必须保留 0.6 米间隔");
        require(crossing.masksLanes(), "横道整体包含空隙参与遮盖");
        var grid = graph.addRegion(RoadRegion.Kind.GRID, ids, graph.revisions(ids), p -> true);
        require(!grid.masksLanes() && RoadRegionGeometry.build(grid.kind(), grid.outline(graph)).stream()
                .allMatch(p -> p.color() == 0xffffff), "本版网状线必须白色且不遮盖纵向线");
        var concave = List.of(new RoadVector(0,0,0),new RoadVector(6,0,0),new RoadVector(6,0,2),
                new RoadVector(2,0,2),new RoadVector(2,0,6),new RoadVector(0,0,6));
        var stripes = RoadRegionGeometry.build(RoadRegion.Kind.HATCH_WHITE, concave);
        for (var polygon : stripes.subList(concave.size(), stripes.size())) {
            double x = polygon.vertices().stream().mapToDouble(RoadVector::x).average().orElseThrow();
            double z = polygon.vertices().stream().mapToDouble(RoadVector::z).average().orElseThrow();
            require(!(x > 2 && z > 2), "凹形条纹不得填进轮廓外缺口");
            RoadPolygon.triangles(polygon.vertices());
        }
        require(RoadGraphCodec.decode(RoadGraphCodec.encode(graph)).snapshot().equals(graph.snapshot()), "区域保存必须保留点引用");
        graph.removePoint(a.id(), graph.revisions(graph.neighbours(a.id())), p -> true);
        require(graph.snapshot().regions().isEmpty() && graph.snapshot().points().size() == 2, "强拆点只删除引用区域并保留其他点");
    }
    /** 同轨迹比较采用纳米级误差，仅容忍浮点运算顺序差别。 */
    private static void near(RoadVector a, RoadVector b) { require(a.distance(b) < 1e-9 && Math.abs(a.y()-b.y()) < 1e-9, "分割前后轨迹不同"); }
    /** 必须抛出参数校验错误；存档反射恢复允许包装异常，但其他运行时错误原样抛出，避免误判通过。 */
    private static void rejected(Runnable operation) {
        try { operation.run(); } catch (RuntimeException expected) {
            for(Throwable cause=expected;cause!=null;cause=cause.getCause())if(cause instanceof IllegalArgumentException)return;
            throw expected;
        }
        throw new AssertionError("非法操作未拒绝");
    }
    /** 无需启用 JVM -ea 的业务断言，失败消息直接指出约定。 */
    private static void require(boolean condition, String message) { if (!condition) throw new AssertionError(message); }
}
