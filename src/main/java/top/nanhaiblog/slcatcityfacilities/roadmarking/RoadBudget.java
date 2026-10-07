package top.nanhaiblog.slcatcityfacilities.roadmarking;

/** 服务端保存前限制对象、图案和采样工作量，客户端使用同一规则，不以崩溃或截断处理超限。 */
public final class RoadBudget {
    public static final int OBJECTS=100000,PAINTS=32768;
    /** 普通线带单片最长十六米，使最宽自定义斜线也落在贴地半格预算内。 */
    public static final int PAINT_LENGTH=16;
    /** 预算工具不保存世界或缓存。 */
    private RoadBudget() {}
    /** 快照与立即建点共用对象总预算；超过上界必须在改写集合之前失败。 */
    public static void objects(long count){if(count>OBJECTS)throw exceeded();}
    /** 用控制多边形长度上界计入长度分片和虚实分界；保存与生成共用预算，超限在分配涂料片前拒绝。 */
    public static void segment(RoadGraph.Segment segment) {
        var c=segment.curve();double length=c.start().distance(c.first())+c.first().distance(c.second())+c.second().distance(c.end());
        double total=0;
        for(var band:segment.style().bands())total+=(c.isLine()?Math.ceil(length/PAINT_LENGTH):Math.ceil(length*32))+(band.dash()==0?0:Math.ceil(length*1000/(band.dash()+band.gap()))*2);
        if(total>PAINTS)throw exceeded();
    }
    /** 对外返回可翻译预算错误，任何调用方不得提交部分图案。 */
    public static IllegalArgumentException exceeded(){return new IllegalArgumentException("error.slcatcityfacilities.editor_budget");}
}
