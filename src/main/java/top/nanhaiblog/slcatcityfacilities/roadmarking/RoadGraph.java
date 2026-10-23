package top.nanhaiblog.slcatcityfacilities.roadmarking;

import java.util.*;
import java.util.function.Predicate;

/** 每维度独立的道路关系图；修改先在副本验证，成功才整体替换，不保存玩家或客户端状态。 */
public final class RoadGraph {
    /** 支撑方块身份与真实命中位置分开；同一支撑方块可拥有任意多个不同点。 */
    public record Point(UUID id, RoadVector position, long support, Double surfaceHeight,double offsetY,long revision) {
        /** 校验点身份、坐标及单调修订号，异常不会修改所在图。 */
        public Point {
            Objects.requireNonNull(id);Objects.requireNonNull(position);
            if(revision<0||!Double.isFinite(offsetY)||Math.abs(offsetY)>40_000_000||surfaceHeight!=null&&(!Double.isFinite(surfaceHeight)||Math.abs(surfaceHeight)>20_000_000))throw invalid();
            new RoadVector(position.x(),surfaceHeight==null?position.y():surfaceHeight+offsetY,position.z());
        }
        /** 新点初始贴在真实顶面，旧 JSON 缺少表面字段时保留 null 并在原生更新时初始化。 */
        public Point(UUID id,RoadVector position,long support,long revision) {this(id,position,support,position.y(),0,revision);}
        /** 标记显示位置独立于精确分割的曲线高度参考，竖向微调作为显式偏移保留。 */
        public RoadVector display() {return new RoadVector(position.x(),surfaceHeight==null?position.y():surfaceHeight+offsetY,position.z());}
        /** 返回原生路面参考，手动标记高度偏移不改变道路所属支撑层。 */
        public RoadVector terrain(){return new RoadVector(position.x(),surfaceHeight==null?position.y():surfaceHeight,position.z());}
    }
    /** 单条可独立拆除的段；相位按起点方向累计米数，不随前段删除而重置。 */
    public record Segment(UUID id, UUID from, UUID to, RoadCurve curve, RoadStyle style, double phase, UUID stroke, long revision) {
        /** 拒绝自连、无效相位和空值；实际点引用在完整图验证时检查。 */
        public Segment {
            Objects.requireNonNull(id); Objects.requireNonNull(from); Objects.requireNonNull(to);
            Objects.requireNonNull(curve); Objects.requireNonNull(style);
            if (from.equals(to) || !Double.isFinite(phase) || phase < 0 || revision < 0) throw invalid();
        }
        /** 新段以自身身份作为连续起笔链身份；旧档案缺少 stroke 时保留 null 供兼容相位判定。 */
        public Segment(UUID id,UUID from,UUID to,RoadCurve curve,RoadStyle style,double phase,long revision) {this(id,from,to,curve,style,phase,id,revision);}
    }
    /** 不可变存档快照，外部调用方不能绕过事务直接修改集合。 */
    public record Snapshot(long revision, List<Point> points, List<Segment> segments, List<RoadSymbol> symbols, List<RoadRegion> regions,List<RoadText> texts) {
        /** 复制输入集合，避免存档和预览保留可变别名。 */
        public Snapshot { if (revision < 0) throw invalid(); points = List.copyOf(points); segments = List.copyOf(segments); symbols = List.copyOf(symbols);regions=List.copyOf(regions);texts=List.copyOf(texts); }
        /** 旧调用没有道路文字时显式使用空列表，原存档兼容逻辑在编码器内统一处理。 */
        public Snapshot(long revision,List<Point> points,List<Segment> segments,List<RoadSymbol> symbols,List<RoadRegion> regions) {this(revision,points,segments,symbols,regions,List.of());}
        /** 纯路径草稿没有图形，构造时显式使用空图形列表。 */
        public Snapshot(long revision, List<Point> points, List<Segment> segments) { this(revision,points,segments,List.of(),List.of()); }
    }
    private Map<UUID, Point> points = new LinkedHashMap<>();
    private Map<UUID, Segment> segments = new LinkedHashMap<>();
    private Map<UUID, RoadSymbol> symbols = new LinkedHashMap<>();
    private Map<UUID,RoadRegion> regions=new LinkedHashMap<>();
    private Map<UUID,RoadText> texts=new LinkedHashMap<>();
    private Map<Long,Set<UUID>> supports=new HashMap<>();
    private long revision;
    /** 创建空图，所有世界状态由所属存档实例管理。 */
    public RoadGraph() {}
    /** 从完整快照恢复；重复身份、悬空引用或不一致端点直接报错，不跳过坏对象。 */
    public RoadGraph(Snapshot snapshot) {
        RoadBudget.objects((long)snapshot.points.size()+snapshot.segments.size()+snapshot.symbols.size()+snapshot.regions.size()+snapshot.texts.size());
        revision = snapshot.revision;
        for (var p : snapshot.points) if (points.put(p.id, p) != null) throw invalid();
        for(var p:points.values())supports.computeIfAbsent(p.support,ignored->new LinkedHashSet<>()).add(p.id);
        for (var s : snapshot.segments) if (segments.put(s.id, s) != null) throw invalid();
        for (var s : snapshot.symbols) if (symbols.put(s.id(),s) != null) throw invalid();
        for(var r:snapshot.regions)if(regions.put(r.id(),r)!=null)throw invalid();
        for(var t:snapshot.texts)if(texts.put(t.id(),t)!=null)throw invalid();
        validate();
    }
    /** 返回稳定快照，用于存档、预览和只读检查。 */
    public Snapshot snapshot() { return new Snapshot(revision, new ArrayList<>(points.values()), new ArrayList<>(segments.values()), new ArrayList<>(symbols.values()),new ArrayList<>(regions.values()),new ArrayList<>(texts.values())); }
    /** 返回常数时间的保存修订，脏检查不复制整份存档。 */
    public long revision() { return revision; }
    /** 按内部身份查询点；不存在返回 null，不隐式创建。 */
    public Point point(UUID id) { return points.get(id); }
    /** 按实际依附方块查询已有点，原生方块更新不必扫描整份道路档案。 */
    public List<Point> pointsAt(long support) {return supports.getOrDefault(support,Set.of()).stream().map(points::get).toList();}
    /** 按内部身份查询段；不存在返回 null。 */
    public Segment segment(UUID id) { return segments.get(id); }
    /** 新建点立即成为独立业务对象，不占用或替换支撑方块。 */
    public Point addPoint(RoadVector position, long support) {
        return addPoint(position,support,position.y());
    }
    /** 精确曲线插点允许参考 Y 与实际顶面不同；真实顶面用于标记显现，不重塑原曲线。 */
    public Point addPoint(RoadVector position,long support,double surfaceHeight) {
        RoadBudget.objects((long)points.size()+segments.size()+symbols.size()+regions.size()+texts.size()+1);
        var p = new Point(UUID.randomUUID(), position, support,surfaceHeight,0, 0); points.put(p.id, p);supports.computeIfAbsent(support,ignored->new LinkedHashSet<>()).add(p.id); revision++; return p;
    }
    /** 移动共享点并原子更新引用几何；直段保持直线，曲段仅平移该端控制点，非法区域完整回滚。
     * expected 校验所有直接邻点的修订，allowed 同时核验原位置、目标位置和后续相位受影响点。
     */
    public void movePoint(UUID id,RoadVector position,long support,Map<UUID,Long> expected,Predicate<Point> allowed) {
        var old=requirePoint(id);double height=old.surfaceHeight==null?old.position.y():old.surfaceHeight;
        movePoint(id,position,support,height,old.offsetY+position.y()-old.position.y(),expected,allowed);
    }
    /** 服务端提供重新采样的真实表面与手动偏移；与坐标、关联形状和相位一起原子验证提交。 */
    public void movePoint(UUID id,RoadVector position,long support,double surfaceHeight,double offsetY,Map<UUID,Long> expected,Predicate<Point> allowed) {
        var affected=neighbours(id); check(affected,expected,allowed);
        var old=requirePoint(id); var next=new RoadGraph(snapshot());
        var moved=new Point(id,position,support,surfaceHeight,offsetY,old.revision);
        if(!allowed.test(moved)) throw denied();
        if(points.values().stream().anyMatch(p -> !p.id.equals(id) && p.position.equals(position))) throw invalid();
        next.points.put(id,moved);
        if(old.support!=support){next.supports.get(old.support).remove(id);next.supports.computeIfAbsent(support,ignored->new LinkedHashSet<>()).add(id);}
        double dx=position.x()-old.position.x(),dy=position.y()-old.position.y(),dz=position.z()-old.position.z();
        for(var s:segments.values()) if(s.from.equals(id)||s.to.equals(id)) {
            var curve=s.curve; boolean start=s.from.equals(id);
            var a=start ? position : curve.start(); var b=start ? curve.end() : position;
            if(a.distance(b)<.001) throw invalid();
            boolean straight=close(curve.first(),curve.start().lerp(curve.end(),1.0/3))
                    && close(curve.second(),curve.start().lerp(curve.end(),2.0/3));
            var updated=straight ? RoadCurve.line(a,b) : new RoadCurve(a,
                    start ? curve.first().add(dx,dy,dz) : curve.first(),
                    start ? curve.second() : curve.second().add(dx,dy,dz),b);
            next.segments.put(s.id,new Segment(s.id,s.from,s.to,updated,s.style,s.phase,s.stroke,s.revision+1));
        }
        // 原同规格链按新弧长统一排列，反向段保留绘制方向，分支不串改旧路径。
        for(var changed:segments.values()) if(changed.from.equals(id)||changed.to.equals(id)) {
            affected.addAll(RoadPaths.rephase(next.segments,segments,changed.id));
        }
        for(var symbol:symbols.values()) if(symbol.anchor().equals(id)||symbol.direction().equals(id))
            next.symbols.put(symbol.id(),symbol.revised(symbol.revision()+1));
        for(var region:regions.values()) if(region.refs().contains(id)) {
            var parameters=region.parameters();var parking=region.parking();
            if(region.kind().parking()){parking=RoadParking.measure(region,next);if(parking.custom())parameters=new RoadRegion.Parameters(parameters.width(),parameters.gap(),parameters.border(),true);}
            next.regions.put(region.id(),new RoadRegion(region.id(),region.kind(),region.points(),region.axis(),parameters,parking,region.smooth(),region.revision()+1));
        }
        for(var text:texts.values())if(text.anchor().equals(id)||text.direction().equals(id))
            next.texts.put(text.id(),text.edited(text.content(),text.settings(),text.revision()+1));
        for(var ref:affected) if(!allowed.test(requirePoint(ref))) throw denied();
        next.touch(affected); apply(next);
    }
    /** 控制点比较包含高度，仅容忍贝塞尔拟合的浮点舍入，不把弯曲段当作直段。 */
    private static boolean close(RoadVector a,RoadVector b) { return a.distance(b)<1e-9 && Math.abs(a.y()-b.y())<1e-9; }
    /** 收集预览冲突集合；点修订包含关联关系变化，因此新增分支也会使旧预览失效。 */
    public Map<UUID, Long> revisions(Collection<UUID> ids) {
        var result = new LinkedHashMap<UUID, Long>();
        for (var id : ids) { var p = requirePoint(id); result.put(id, p.revision); }
        return Map.copyOf(result);
    }
    /** 在有界点序中连接；同规格末端续接继承相位，复用旧段仅换样式，提交前核验全部点权限。 */
    public void connect(List<UUID> path, RoadStyle style, Map<UUID, Long> expected, Predicate<Point> allowed) {
        if (path.size() < 2 || path.size() > 128) throw invalid();
        check(path, expected, allowed); var next = new RoadGraph(snapshot()); double phase = 0;
        var affected=new LinkedHashSet<>(path); var created=new ArrayList<UUID>();var restyled=new ArrayList<UUID>();
        var incident = segments.values().stream().filter(s -> s.from.equals(path.get(0)) || s.to.equals(path.get(0))).toList();
        if (incident.size()==1 && incident.get(0).to.equals(path.get(0)) && incident.get(0).style.equals(style)) {
            var previous=incident.get(0); phase=previous.phase+previous.curve.length();
        }
        for (int i = 1; i < path.size(); i++) {
            UUID a = path.get(i - 1), b = path.get(i); if (a.equals(b)) throw invalid();
            var old = next.between(a, b);
            if (old != null) {
                var requested=old.from.equals(a)?style:RoadStyles.reverse(style);
                if (!old.style.equals(requested)) {
                    double start=old.from.equals(a)?0:RoadPaths.reversePhase(requested,0,old.curve.length());
                    next.segments.put(old.id,new Segment(old.id,old.from,old.to,old.curve,requested,start,old.stroke,old.revision+1));restyled.add(old.id);
                }
                phase = old.phase + old.curve.length();
            } else {
                RoadCurve curve = next.fitted(path, i, style);
                UUID id = UUID.randomUUID(); next.segments.put(id, new Segment(id, a, b, curve, style, phase, 0));
                created.add(id);
                phase += curve.length();
            }
        }
        if(created.isEmpty()&&restyled.isEmpty())return;
        for(var id:created) affected.addAll(RoadPaths.join(next.segments,id));
        for(var id:restyled)affected.addAll(RoadPaths.restyle(next.segments,segments,id));
        if(affected.size()>4096) throw invalid();
        for(var id:affected) if(!allowed.test(next.requirePoint(id))) throw denied();
        next.touch(affected); apply(next);
    }
    /** 仅拆直接连接的段；幸存曲线和虚线相位原样保留，不删除端点。 */
    public void removeSegment(UUID a, UUID b, Map<UUID, Long> expected, Predicate<Point> allowed) {
        check(List.of(a, b), expected, allowed); var target = between(a, b); if (target == null) throw invalid();
        var next = new RoadGraph(snapshot()); next.segments.remove(target.id); next.touch(Set.of(a, b)); apply(next);
    }
    /** 强拆点删除全部直接引用段、图形和区域；检查所有定义点修订与权限后原子提交，不向外递归。 */
    public void removePoint(UUID id, Map<UUID, Long> expected, Predicate<Point> allowed) {
        var affected = neighbours(id); check(affected, expected, allowed); var next = new RoadGraph(snapshot());
        next.segments.values().removeIf(s -> s.from.equals(id) || s.to.equals(id)); next.points.remove(id);
        next.supports.get(requirePoint(id).support).remove(id);
        next.symbols.values().removeIf(s -> s.anchor().equals(id) || s.direction().equals(id));
        next.regions.values().removeIf(r->r.refs().contains(id));
        next.texts.values().removeIf(t->t.anchor().equals(id)||t.direction().equals(id));
        affected.remove(id); next.touch(affected); apply(next);
    }
    /** 返回点及直接相邻点，给预览提供真实受影响集合，不向外递归拆除。 */
    public Set<UUID> neighbours(UUID id) {
        requirePoint(id); var result = new LinkedHashSet<UUID>(); result.add(id);
        for (var s : segments.values()) if (s.from.equals(id) || s.to.equals(id)) { result.add(s.from); result.add(s.to); }
        for (var s : symbols.values()) if (s.anchor().equals(id) || s.direction().equals(id)) { result.add(s.anchor()); result.add(s.direction()); }
        for(var r:regions.values())if(r.refs().contains(id))result.addAll(r.refs());
        for(var t:texts.values())if(t.anchor().equals(id)||t.direction().equals(id)){result.add(t.anchor());result.add(t.direction());}
        return result;
    }
    /** 同一原生支撑顶面变化时批量跟随全部依附点，保留玩家手动高度偏移和虚线相位。
     * 先移动所有点再校验，避免同格多点逐个移动时的临时重合；任何无效引用保留完整原图。
     */
    public void followSurface(Map<UUID,Double> heights,Map<UUID,Double> before) {
        if(heights.isEmpty())return;var next=new RoadGraph(snapshot());var affected=new LinkedHashSet<UUID>();var deltas=new HashMap<UUID,Double>();
        for(var entry:heights.entrySet()) {
            var old=requirePoint(entry.getKey());affected.addAll(neighbours(old.id));
            double previous=before.getOrDefault(old.id,old.surfaceHeight==null?old.position.y():old.surfaceHeight);
            double delta=entry.getValue()-previous;if(!Double.isFinite(delta)||Math.abs(delta)>.50001)throw invalid();deltas.put(old.id,delta);
            double offset=old.surfaceHeight==null?old.position.y()-previous:old.offsetY;
            next.points.put(old.id,new Point(old.id,old.position.add(0,delta,0),old.support,entry.getValue(),offset,old.revision));
        }
        for(var s:segments.values())if(deltas.containsKey(s.from)||deltas.containsKey(s.to)) {
            var curve=s.curve;var a=next.requirePoint(s.from).position;var b=next.requirePoint(s.to).position;
            boolean straight=close(curve.first(),curve.start().lerp(curve.end(),1.0/3))&&close(curve.second(),curve.start().lerp(curve.end(),2.0/3));
            var changed=straight?RoadCurve.line(a,b):new RoadCurve(a,curve.first().add(0,deltas.getOrDefault(s.from,0.0),0),curve.second().add(0,deltas.getOrDefault(s.to,0.0),0),b);
            next.segments.put(s.id,new Segment(s.id,s.from,s.to,changed,s.style,s.phase,s.stroke,s.revision+1));
        }
        for(var s:symbols.values())if(deltas.containsKey(s.anchor())||deltas.containsKey(s.direction()))
            next.symbols.put(s.id(),s.revised(s.revision()+1));
        for(var r:regions.values())if(r.refs().stream().anyMatch(deltas::containsKey))
            next.regions.put(r.id(),new RoadRegion(r.id(),r.kind(),r.points(),r.axis(),r.parameters(),r.parking(),r.smooth(),r.revision()+1));
        for(var t:texts.values())if(deltas.containsKey(t.anchor())||deltas.containsKey(t.direction()))
            next.texts.put(t.id(),t.edited(t.content(),t.settings(),t.revision()+1));
        next.touch(affected);apply(next);
    }
    /** 新建独立箭头；先验证点修订、权限和标准轮廓，距离只用于朝向。 */
    public RoadSymbol addSymbol(UUID anchor, UUID direction, RoadArrows.Kind kind, RoadArrows.Size size,
            Map<UUID,Long> expected, Predicate<Point> allowed) {
        return addSymbol(new RoadSymbol(UUID.randomUUID(),anchor,direction,kind,size,0),expected,allowed);
    }
    /** 独立图形和箭头共用引用与原子提交；定义中的规格先完整生成验证再写存档。 */
    public RoadSymbol addSymbol(RoadSymbol symbol,Map<UUID,Long> expected,Predicate<Point> allowed) {
        if(points.containsKey(symbol.id())||segments.containsKey(symbol.id())||symbols.containsKey(symbol.id())||regions.containsKey(symbol.id())||texts.containsKey(symbol.id()))throw invalid();
        UUID anchor=symbol.anchor(),direction=symbol.direction();
        check(List.of(anchor,direction),expected,allowed); var next = new RoadGraph(snapshot());
        RoadPolygon.validate(symbol.outline(next)); next.symbols.put(symbol.id(),symbol);
        next.touch(Set.of(anchor,direction)); apply(next); return symbol;
    }
    /** 按明确图形身份整体拆除，保留定位点和引用它们的其他对象。 */
    public void removeSymbol(UUID id,Map<UUID,Long> expected,Predicate<Point> allowed) {
        var symbol = symbols.get(id); if(symbol == null) throw invalid();
        check(List.of(symbol.anchor(),symbol.direction()),expected,allowed); var next = new RoadGraph(snapshot());
        next.symbols.remove(id); next.touch(Set.of(symbol.anchor(),symbol.direction())); apply(next);
    }
    /** 保存独立文字，内容、布局和全部引用先验证，任何失败不改变图或点修订。 */
    public RoadText addText(UUID anchor,UUID direction,String content,RoadText.Settings settings,Map<UUID,Long> expected,Predicate<Point> allowed) {
        return addText(anchor,direction,content,settings,RoadText.Kind.GENERAL,expected,allowed);
    }
    /** 专用用途和普通文字共用保存边界，数字及限速颜色在值对象构造时一起核验。 */
    public RoadText addText(UUID anchor,UUID direction,String content,RoadText.Settings settings,RoadText.Kind kind,Map<UUID,Long> expected,Predicate<Point> allowed) {
        check(List.of(anchor,direction),expected,allowed);var next=new RoadGraph(snapshot());
        var text=new RoadText(UUID.randomUUID(),anchor,direction,content,settings,kind,0);RoadPolygon.validate(text.outline(next));
        next.texts.put(text.id(),text);next.touch(Set.of(anchor,direction));apply(next);return text;
    }
    /** 参数预览确认后整体替换明确选定的文字，字串按字面保存，不执行格式码或命令。 */
    public void editText(UUID id,String content,RoadText.Settings settings,Map<UUID,Long> expected,Predicate<Point> allowed) {
        var old=texts.get(id);if(old==null)throw invalid();check(List.of(old.anchor(),old.direction()),expected,allowed);var next=new RoadGraph(snapshot());
        var text=old.edited(content,settings,old.revision()+1);RoadPolygon.validate(text.outline(next));
        next.texts.put(id,text);next.touch(Set.of(old.anchor(),old.direction()));apply(next);
    }
    /** 只删除选择的整组文字，保留公共定位点与同点对线段和箭头。 */
    public void removeText(UUID id,Map<UUID,Long> expected,Predicate<Point> allowed) {
        var old=texts.get(id);if(old==null)throw invalid();check(List.of(old.anchor(),old.direction()),expected,allowed);var next=new RoadGraph(snapshot());
        next.texts.remove(id);next.touch(Set.of(old.anchor(),old.direction()));apply(next);
    }
    /** 先检查整个区域轮廓、填充预算和全部共享点，再原子添加对象。 */
    public RoadRegion addRegion(RoadRegion.Kind kind,List<UUID> refs,Map<UUID,Long> expected,Predicate<Point> allowed) {
        return addRegion(kind,refs,RoadRegion.Parameters.defaults(kind),expected,allowed);
    }
    /** 工具草稿传入显式区域规格；先验证完整引用和图案，失败不增加对象或点修订。 */
    public RoadRegion addRegion(RoadRegion.Kind kind,List<UUID> refs,RoadRegion.Parameters parameters,Map<UUID,Long> expected,Predicate<Point> allowed) {
        check(refs,expected,allowed);var next=new RoadGraph(snapshot());
        var definition=new RoadRegion(UUID.randomUUID(),kind,refs,0);
        var region=new RoadRegion(definition.id(),kind,definition.points(),definition.axis(),parameters,0);
        RoadRegionGeometry.build(region,next);next.regions.put(region.id(),region);next.touch(new LinkedHashSet<>(refs));apply(next);return region;
    }
    /** 原子替换区域规格及轮廓；解除轮廓引用保留公共点，轴点引用仍参与修订和强拆。 */
    public void editRegion(UUID id,List<UUID> contour,List<UUID> axis,RoadRegion.Parameters parameters,Map<UUID,Long> expected,Predicate<Point> allowed) {
        var region=regions.get(id);if(region==null)throw invalid();
        var smooth=new HashSet<>(region.smooth());smooth.retainAll(contour);editRegion(id,contour,axis,parameters,smooth,expected,allowed);
    }
    /** 轮廓增删和局部平滑共用事务；移出点仍保留世界身份及独立轴引用，旧、新全部引用参与冲突检查。 */
    public void editRegion(UUID id,List<UUID> contour,List<UUID> axis,RoadRegion.Parameters parameters,Set<UUID> smooth,Map<UUID,Long> expected,Predicate<Point> allowed) {
        var old=regions.get(id);if(old==null)throw invalid();var next=new RoadGraph(snapshot());
        var updated=new RoadRegion(id,old.kind(),contour,axis,parameters,null,smooth,old.revision()+1);
        var affected=new LinkedHashSet<>(old.refs());affected.addAll(updated.refs());check(affected,expected,allowed);
        RoadRegionGeometry.build(updated,next);next.regions.put(id,updated);next.touch(affected);apply(next);
    }
    /** 图形尺寸围绕原定位点改变，朝向与点间距离保持独立；修改全部引用修订以拒绝并发覆盖。 */
    public void editSymbol(UUID id,RoadArrows.Size size,Map<UUID,Long> expected,Predicate<Point> allowed) {
        var old=symbols.get(id);if(old==null)throw invalid();editSymbol(id,size,old.settings(),expected,allowed);
    }
    /** 独立图形的外框参数与箭头尺寸共同进入同一事务，原定位点和方向点保持不变。 */
    public void editSymbol(UUID id,RoadArrows.Size size,RoadGraphics.Settings settings,Map<UUID,Long> expected,Predicate<Point> allowed) {
        var old=symbols.get(id);if(old==null)throw invalid();check(List.of(old.anchor(),old.direction()),expected,allowed);
        var next=new RoadGraph(snapshot());var updated=new RoadSymbol(id,old.anchor(),old.direction(),old.kind(),size,old.graphic(),settings,old.revision()+1);
        RoadPolygon.validate(updated.outline(next));next.symbols.put(id,updated);next.touch(Set.of(old.anchor(),old.direction()));apply(next);
    }
    /** 三点定义行向与内部侧，成排生成各自独立的车位；相邻格只复用本次生成的实际角点。
     * support 由调用方依据原道路层计算，allowed 校验全部新旧角点，任一失败整行回滚。
     */
    public void addParking(RoadRegion.Kind kind,List<UUID> refs,RoadParking.Settings settings,RoadRegion.Parameters parameters,
            Map<UUID,Long> expected,Predicate<Point> allowed,java.util.function.ToLongFunction<RoadVector> support) {
        addParking(kind,refs,settings,parameters,expected,allowed,support,RoadVector::y);
    }
    /** 原生生成入口提供每个新角点的真实高度；缺口或无加载表面失败时整行保留原图，不生成浮空引用。 */
    public void addParking(RoadRegion.Kind kind,List<UUID> refs,RoadParking.Settings settings,RoadRegion.Parameters parameters,
            Map<UUID,Long> expected,Predicate<Point> allowed,java.util.function.ToLongFunction<RoadVector> support,java.util.function.ToDoubleFunction<RoadVector> height) {
        if(!kind.parking()||refs.size()!=3)throw invalid();check(refs,expected,allowed);var next=new RoadGraph(snapshot());
        var positions=RoadParking.layout(requirePoint(refs.get(0)).position,requirePoint(refs.get(1)).position,requirePoint(refs.get(2)).position,settings);
        var shared=new LinkedHashMap<RoadVector,UUID>();for(var id:refs)shared.put(requirePoint(id).position,id);
        for(var outline:positions) {
            var corners=new ArrayList<UUID>();
            for(var proposed:outline) {
                var position=grounded(proposed,height);
                var id=shared.get(position);
                if(id==null){var point=next.addPoint(position,support.applyAsLong(position));if(!allowed.test(point))throw denied();id=point.id;shared.put(position,id);}
                corners.add(id);
            }
            var region=new RoadRegion(UUID.randomUUID(),kind,corners,List.of(),parameters,new RoadParking.Settings(settings.width(),settings.length(),settings.angle(),1,settings.custom()),0);RoadRegionGeometry.build(region,next);next.regions.put(region.id(),region);
        }
        next.touch(new LinkedHashSet<>(shared.values()));apply(next);
    }
    /** 重复操作一次构造全部独立对象，再整体校验提交；不逐组写入，任一权限或预算失败整组回滚。 */
    public void repeat(RoadRepeat.Kind kind,RoadRepeat.Settings settings,List<UUID> refs,Map<UUID,Long> expected,Predicate<Point> allowed,java.util.function.ToLongFunction<RoadVector> support) {
        repeat(kind,settings,refs,expected,allowed,support,RoadVector::y);
    }
    /** 重复物品在原生路面创建定位点；生成全部独立对象前核验真实表面，不把间距放置的角点留在旧平面。 */
    public void repeat(RoadRepeat.Kind kind,RoadRepeat.Settings settings,List<UUID> refs,Map<UUID,Long> expected,Predicate<Point> allowed,java.util.function.ToLongFunction<RoadVector> support,java.util.function.ToDoubleFunction<RoadVector> height) {
        if(refs.size()!=2)throw invalid();check(refs,expected,allowed);var next=new RoadGraph(snapshot());var shared=new LinkedHashMap<RoadVector,UUID>();
        for(var id:refs)shared.put(requirePoint(id).position,id);
        for(var placement:RoadRepeat.layout(kind,settings,requirePoint(refs.get(0)).position,requirePoint(refs.get(1)).position)) {
            var ids=new ArrayList<UUID>();for(var proposed:List.of(placement.a(),placement.b())) {
                var position=grounded(proposed,height);
                var id=shared.get(position);if(id==null){var point=next.addPoint(position,support.applyAsLong(position));if(!allowed.test(point))throw denied();id=point.id;shared.put(position,id);}ids.add(id);
            }
            var id=UUID.randomUUID();
            if(placement.style()!=null)next.segments.put(id,new Segment(id,ids.get(0),ids.get(1),RoadCurve.line(next.point(ids.get(0)).position(),next.point(ids.get(1)).position()),placement.style(),0,0));
            else next.symbols.put(id,new RoadSymbol(id,ids.get(0),ids.get(1),null,RoadArrows.Size.THREE,placement.graphic(),RoadGraphics.Settings.defaults(placement.graphic()),0));
        }
        next.touch(new LinkedHashSet<>(shared.values()));apply(next);
    }
    /** 单格尺寸编辑固定入口中点及行向，移动到新位置的角点分离引用；不推移邻格或独立文字。
     * count 必须为一；旧角点保留，原本引用它们的相邻车位和独立图形不受影响。
     */
    public void resizeParking(UUID id,RoadParking.Settings settings,RoadRegion.Parameters parameters,Map<UUID,Long> expected,
            Predicate<Point> allowed,java.util.function.ToLongFunction<RoadVector> support) {
        resizeParking(id,settings,parameters,expected,allowed,support,RoadVector::y);
    }
    /** 原生单格编辑的新角点先贴到实际路面，旧共用点及独立文字不随尺寸设置移动。 */
    public void resizeParking(UUID id,RoadParking.Settings settings,RoadRegion.Parameters parameters,Map<UUID,Long> expected,
            Predicate<Point> allowed,java.util.function.ToLongFunction<RoadVector> support,java.util.function.ToDoubleFunction<RoadVector> height) {
        var old=regions.get(id);if(old==null||!old.kind().parking()||settings.count()!=1)throw invalid();check(old.refs(),expected,allowed);
        var next=new RoadGraph(snapshot());var outline=old.outline(this);
        var resized=RoadParking.layout(outline.get(0),outline.get(1),outline.get(3),settings).get(0);var refs=new ArrayList<UUID>();
        for(var proposed:resized) {
            var position=grounded(proposed,height);
            var same=old.refs().stream().filter(ref->requirePoint(ref).position.equals(position)).findFirst().orElse(null);
            if(same!=null)refs.add(same);else{var point=next.addPoint(position,support.applyAsLong(position));if(!allowed.test(point))throw denied();refs.add(point.id);}
        }
        var updated=new RoadRegion(id,old.kind(),refs,List.of(),parameters,settings,old.revision()+1);RoadRegionGeometry.build(updated,next);
        next.regions.put(id,updated);var affected=new LinkedHashSet<>(old.refs());affected.addAll(refs);next.touch(affected);apply(next);
    }
    /** 表面解析只影响新生成点的高度，水平米制图案保持；无表面整次失败，不猜测桥下层。 */
    private static RoadVector grounded(RoadVector proposed,java.util.function.ToDoubleFunction<RoadVector> height){double y=height.applyAsDouble(proposed);if(!Double.isFinite(y))throw new IllegalArgumentException("error.slcatcityfacilities.road_surface_conflict");return new RoadVector(proposed.x(),y,proposed.z());}
    /** 拆除完整区域而保留定义点及独立连接，不逐条删除自动生成的填充。 */
    public void removeRegion(UUID id,Map<UUID,Long> expected,Predicate<Point> allowed) {
        var region=regions.get(id);if(region==null)throw invalid();check(region.refs(),expected,allowed);
        var next=new RoadGraph(snapshot());next.regions.remove(id);next.touch(region.refs());apply(next);
    }
    /** 插点使用精确曲线分割，保留原样式和累计相位；旧端点不再直接相连。 */
    public Point insert(UUID segmentId, double t, long support, Map<UUID, Long> expected, Predicate<Point> allowed) {
        var segment=segments.get(segmentId);if(segment==null)throw invalid();
        return insert(segmentId,t,support,segment.curve.at(t).y(),expected,allowed);
    }
    /** 实际工具插点记录原生路面顶面，分割控制点及相位仍使用原曲线精确参数。 */
    public Point insert(UUID segmentId,double t,long support,double surfaceHeight,Map<UUID,Long> expected,Predicate<Point> allowed) {
        var old = Objects.requireNonNull(segments.get(segmentId)); check(List.of(old.from, old.to), expected, allowed);
        var halves = old.curve.split(t); var next = new RoadGraph(snapshot());
        var p = next.addPoint(halves.get(0).end(), support,surfaceHeight); if (!allowed.test(p)) throw denied();
        next.segments.remove(old.id); UUID second = UUID.randomUUID();
        next.segments.put(old.id, new Segment(old.id, old.from, p.id, halves.get(0), old.style, old.phase,old.stroke, old.revision + 1));
        next.segments.put(second, new Segment(second, p.id, old.to, halves.get(1), old.style, old.phase + halves.get(0).length(),old.stroke, 0));
        next.touch(Set.of(old.from, old.to, p.id)); apply(next); return points.get(p.id);
    }
    /** 查找无向点对对应的唯一段；反向选择不创建重叠副本。 */
    public Segment between(UUID a, UUID b) {
        return segments.values().stream().filter(s -> s.from.equals(a) && s.to.equals(b) || s.from.equals(b) && s.to.equals(a)).findFirst().orElse(null);
    }
    /** 根据点序与新段样式计算三次段；仅兼容方向类别的末端继承已存切向，不重塑任何旧段。 */
    private RoadCurve fitted(List<UUID> path, int i, RoadStyle style) {
        var a = requirePoint(path.get(i - 1)).position; var b = requirePoint(path.get(i)).position;
        var previous = i > 1 ? requirePoint(path.get(i - 2)).position : a;
        var following = i + 1 < path.size() ? requirePoint(path.get(i + 1)).position : b;
        double scale = a.distance(b) / 3;
        var first = tangent(a, previous, b, scale); var second = tangent(b, following, a, scale);
        if (i == 1) first = continuation(path.get(0), a, first, scale, style);
        if (i == path.size() - 1) second = continuation(path.get(i), b, second, scale, style);
        return new RoadCurve(a, first, second, b);
    }
    /** 单一旧段末端沿其向外方向延长；分支点及横纵类别交界使用新路径自身方向。
     * style 为待建段样式；不兼容时返回 fallback，允许停止线直接共用双黄线端点而不被拉弯。
     */
    private RoadVector continuation(UUID id, RoadVector p, RoadVector fallback, double scale, RoadStyle style) {
        var edges = segments.values().stream().filter(s -> s.from.equals(id) || s.to.equals(id)).toList();
        if (edges.size() != 1) return fallback;
        var s = edges.get(0); if (transverse(s.style) != transverse(style)) return fallback;
        var inner = s.from.equals(id) ? s.curve.first() : s.curve.second();
        return tangent(p, inner, p, scale);
    }
    /** 按连接器用途识别横向停止、让行与减速线，兼容自定义尺寸；不借用只负责遮盖的 lane 标志。 */
    private static boolean transverse(RoadStyle style) {
        return switch (style.id().replaceFirst("^custom_", "")) {
            case "stop_200", "stop_300", "stop_400", "stop_yield", "slow_yield", "transverse_slow", "toll_slow" -> true;
            default -> false;
        };
    }
    /** 以水平弧长归一化方向；退化方向直接拒绝，不能静默改变已有曲线。 */
    private static RoadVector tangent(RoadVector origin, RoadVector a, RoadVector b, double scale) {
        double length = a.distance(b); if (length < 0.000001) throw invalid();
        return origin.add((b.x() - a.x()) * scale / length, (b.y() - a.y()) * scale / length, (b.z() - a.z()) * scale / length);
    }
    /** 校验全部预览修订和权限，不要求此前逐次选过的远端仍在玩家手臂距离内。 */
    private void check(Collection<UUID> affected, Map<UUID, Long> expected, Predicate<Point> allowed) {
        if (affected.size() > 4096) throw invalid();
        for (var id : affected) {
            var p = requirePoint(id);
            if (!Objects.equals(expected.get(id), p.revision)) throw new IllegalArgumentException("error.slcatcityfacilities.config_changed");
            if (!allowed.test(p)) throw denied();
        }
    }
    /** 每个拓扑受影响点只增加一次修订，确保并发接入分支会使旧预览冲突。 */
    private void touch(Collection<UUID> ids) {
        for (var id : ids) { var p = requirePoint(id); points.put(id, new Point(id, p.position, p.support,p.surfaceHeight,p.offsetY, p.revision + 1)); }
    }
    /** 验证完整结果后一次替换，异常路径不污染原图。 */
    private void apply(RoadGraph next) { next.validate(); points = next.points; segments = next.segments; symbols = next.symbols;regions=next.regions;texts=next.texts;supports=next.supports; revision++; }
    /** 引用不存在视为非法请求或损坏存档，不创建默认点。 */
    private Point requirePoint(UUID id) { var p = points.get(id); if (p == null) throw invalid(); return p; }
    /** 全图验证身份、端点坐标及点对唯一性，防止损坏档案产生重叠段。 */
    private void validate() {
        RoadBudget.objects((long)points.size()+segments.size()+symbols.size()+regions.size()+texts.size());
        var identities=new HashSet<UUID>();
        for(var keys:List.of(points.keySet(),segments.keySet(),symbols.keySet(),regions.keySet(),texts.keySet()))for(var id:keys)if(!identities.add(id))throw invalid();
        var pairs = new HashSet<Set<UUID>>();
        for (var s : segments.values()) {
            RoadBudget.segment(s);
            if (!requirePoint(s.from).position.equals(s.curve.start()) || !requirePoint(s.to).position.equals(s.curve.end())
                    || !pairs.add(Set.of(s.from, s.to))) throw invalid();
        }
        for (var s : symbols.values()) {
            requirePoint(s.anchor()); requirePoint(s.direction()); RoadPolygon.validate(s.outline(this));
        }
        for(var r:regions.values()) {for(var id:r.refs())requirePoint(id);RoadRegionGeometry.build(r,this);}
        for(var t:texts.values()){requirePoint(t.anchor());requirePoint(t.direction());RoadPolygon.validate(t.outline(this));}
    }
    /** 返回可翻译的统一几何错误，不泄漏内部解析细节。 */
    private static IllegalArgumentException invalid() { return new IllegalArgumentException("error.slcatcityfacilities.road_geometry"); }
    /** 返回可翻译的权限错误；调用方保留原预览供调整。 */
    private static IllegalArgumentException denied() { return new IllegalArgumentException("error.slcatcityfacilities.road_denied"); }
}
