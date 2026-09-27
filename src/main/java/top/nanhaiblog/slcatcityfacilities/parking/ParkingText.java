package top.nanhaiblog.slcatcityfacilities.parking;

import com.google.gson.*;
import java.util.*;
import java.util.regex.Pattern;

/** 四种状态的四行屏幕模板，只替换受支持参数，不执行命令或解释格式代码。 */
public final class ParkingText {
    public static final List<String> PARAMETERS = List.of("日期", "时间", "车牌", "车辆类型", "余位", "总容量", "方向", "原因");
    private static final Pattern TOKEN = Pattern.compile("\\{([^{}]*)}");
    private final String[][] lines = new String[4][4];
    private final int[][] colors = new int[4][4];
    /** 默认正文与现实识别器布局对应，顶部图标由模型保留。 */
    public ParkingText() {
        String[][] defaults = {{"{时间}", "车牌识别", "减速慢行", "余位{余位}"},
                {"{车牌}", "{车辆类型}", "欢迎通行", "余位{余位}"},
                {"{车牌}", "{车辆类型}", "禁止通行", "{原因}"},
                {"{车牌}", "{车辆类型}", "等待通行", "一车一杆"}};
        for (int s=0;s<4;s++) for (int i=0;i<4;i++) { lines[s][i]=defaults[s][i]; colors[s][i]=s==2 ? 0xFF5555 : s==1 ? 0x55FF88 : 0xFFCC55; }
    }
    /** 生成替换后的单行；不存在的当前车辆字段由调用方传空值。 */
    public String line(int state, int row, Map<String,String> values) {
        String text = lines[Math.max(0, Math.min(3,state))][row];
        var matcher = TOKEN.matcher(text); var out = new StringBuffer();
        while (matcher.find()) matcher.appendReplacement(out, java.util.regex.Matcher.quoteReplacement(values.getOrDefault(matcher.group(1), "")));
        matcher.appendTail(out); return out.toString();
    }
    /** 返回不透明 RGB，用户不能隐藏安全状态灯。 */
    public int color(int state, int row) { return 0xFF000000 | colors[Math.max(0,Math.min(3,state))][row]; }
    /** 编码十六行小配置，便于服务端原子替换及客户端预览。 */
    public JsonArray encode() {
        JsonArray all = new JsonArray();
        for (int s=0;s<4;s++) { JsonArray rows = new JsonArray(); for (int i=0;i<4;i++) {
            JsonObject row = new JsonObject(); row.addProperty("text",lines[s][i]); row.addProperty("color",colors[s][i]); rows.add(row);
        } all.add(rows); } return all;
    }
    /** 校验固定行数、文字上限、参数及 RGB，验证完成前不修改任何设备。 */
    public static ParkingText decode(JsonArray data) {
        ParkingText result = new ParkingText(); if (data.size()!=4) throw invalid();
        for (int s=0;s<4;s++) {
            JsonArray rows=data.get(s).getAsJsonArray(); if (rows.size()!=4) throw invalid();
            for (int i=0;i<4;i++) {
                JsonObject row=rows.get(i).getAsJsonObject(); String text=row.get("text").getAsString();
                int color=row.get("color").getAsBigDecimal().intValueExact();
                if (text.length()>128 || text.codePoints().anyMatch(Character::isISOControl) || color<0 || color>0xFFFFFF) throw invalid();
                var matcher=TOKEN.matcher(text); while(matcher.find()) if(!PARAMETERS.contains(matcher.group(1))) throw invalid();
                String literal=TOKEN.matcher(text).replaceAll(""); if(literal.contains("{") || literal.contains("}")) throw invalid();
                result.lines[s][i]=text; result.colors[s][i]=color;
            }
        } return result;
    }
    /** 返回模板校验错误键，界面保留原草稿。 */
    private static IllegalArgumentException invalid() { return new IllegalArgumentException("error.slcatcityfacilities.invalid_template"); }
}
