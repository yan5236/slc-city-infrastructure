package top.nanhaiblog.slcatcityfacilities.client.ui;

/** 界面统一图标集；全部为十一像素单色位图，配合文字提示使用，颜色由控件状态决定。 */
public final class Icons {
    /** 常量集合无需实例。 */
    private Icons() {}

    /** 左向弯箭头：撤销。 */
    public static final Icon UNDO = Icon.rows(
            "...#.......",
            "..##.......",
            ".#######...",
            "########...",
            ".##....##..",
            "..#.....##.",
            ".........##",
            ".........##",
            "........##.",
            "....#####..",
            "....####...");
    /** 右向弯箭头：重做。 */
    public static final Icon REDO = UNDO.mirror();
    /** 衬线 T：文字图层。 */
    public static final Icon TEXT = Icon.of(p -> p.fill(1, 1, 9, 2).fill(4, 1, 3, 9).fill(3, 9, 5, 1).dot(1, 3).dot(9, 3));
    /** 折线：连续线段图层。 */
    public static final Icon POLYLINE = Icon.of(p -> p.line(1, 9, 4, 3).line(4, 3, 7, 7).line(7, 7, 9, 1).fill(0, 8, 2, 2).fill(3, 2, 2, 2).fill(6, 6, 2, 2).fill(8, 0, 2, 2));
    /** 曲线：二次贝塞尔图层。 */
    public static final Icon CURVE = Icon.of(p -> p.curve(1, 9, 2, 0, 5, 5).curve(5, 5, 8, 10, 9, 1).fill(0, 8, 2, 2).fill(8, 0, 2, 2));
    /** 四角框：画布适配视图。 */
    public static final Icon FIT = Icon.of(p -> p.fill(0, 0, 4, 1).fill(0, 0, 1, 4).fill(7, 0, 4, 1).fill(10, 0, 1, 4)
            .fill(0, 10, 4, 1).fill(0, 7, 1, 4).fill(7, 10, 4, 1).fill(10, 7, 1, 4).rect(3, 3, 5, 5));
    /** 上箭头：图层上移。 */
    public static final Icon UP = Icon.of(p -> p.fill(5, 2, 1, 8).line(1, 6, 5, 2).line(9, 6, 5, 2).line(2, 6, 5, 3).line(8, 6, 5, 3));
    /** 下箭头：图层下移。 */
    public static final Icon DOWN = UP.flip();
    /** 叠放的两页：复制。 */
    public static final Icon COPY = Icon.of(p -> p.rect(3, 3, 7, 7).fill(1, 1, 6, 1).fill(1, 1, 1, 6));
    /** 垃圾桶：删除。 */
    public static final Icon TRASH = Icon.of(p -> p.fill(0, 2, 11, 1).fill(4, 0, 3, 1).dot(3, 1).dot(7, 1).rect(1, 3, 9, 8).fill(4, 5, 1, 4).fill(6, 5, 1, 4));
    /** 眼睛：图层可见。 */
    public static final Icon EYE = Icon.of(p -> p.curve(0, 5, 5, -1, 10, 5).curve(0, 5, 5, 11, 10, 5).disc(5, 5, 1));
    /** 带斜线的眼睛：图层隐藏。 */
    public static final Icon EYE_OFF = Icon.of(p -> p.curve(0, 5, 5, -1, 10, 5).curve(0, 5, 5, 11, 10, 5).disc(5, 5, 1).line(1, 10, 10, 0).line(0, 10, 9, 0));
    /** 闭合挂锁：图层锁定。 */
    public static final Icon LOCK = Icon.of(p -> p.fill(1, 5, 9, 6).fill(3, 1, 1, 4).fill(7, 1, 1, 4).fill(4, 0, 3, 1).clear(5, 7).clear(5, 8));
    /** 打开挂锁：图层可编辑。 */
    public static final Icon UNLOCK = Icon.of(p -> p.fill(1, 5, 9, 6).fill(7, 1, 1, 4).fill(4, 0, 3, 1).fill(3, 1, 1, 2).clear(5, 7).clear(5, 8));
    /** 虚线框内两个实心块：组合。 */
    public static final Icon GROUP = Icon.of(p -> p.dashed(0, 0, 11, 11).fill(2, 2, 4, 3).fill(5, 6, 4, 3));
    /** 两个分离方块：解组。 */
    public static final Icon UNGROUP = Icon.of(p -> p.rect(0, 0, 5, 5).rect(6, 6, 5, 5).fill(2, 2, 1, 1).fill(8, 8, 1, 1));
    /** 虚线框内对勾：全选。 */
    public static final Icon SELECT_ALL = Icon.of(p -> p.dashed(0, 0, 11, 11).line(3, 5, 5, 7).line(5, 7, 8, 3));
    /** 左对齐：左边线与两条不等长横条。 */
    public static final Icon ALIGN_LEFT = Icon.of(p -> p.fill(0, 0, 1, 11).fill(2, 2, 7, 2).fill(2, 7, 4, 2));
    /** 右对齐。 */
    public static final Icon ALIGN_RIGHT = ALIGN_LEFT.mirror();
    /** 水平居中：中线贯穿两条横条。 */
    public static final Icon ALIGN_CENTER = Icon.of(p -> p.fill(5, 0, 1, 11).fill(1, 2, 9, 2).fill(3, 7, 5, 2));
    /** 顶部对齐。 */
    public static final Icon ALIGN_TOP = ALIGN_LEFT.transpose();
    /** 底部对齐。 */
    public static final Icon ALIGN_BOTTOM = ALIGN_TOP.flip();
    /** 垂直居中。 */
    public static final Icon ALIGN_MIDDLE = ALIGN_CENTER.transpose();
    /** 固定两端的三个矩形与间隔线，表示水平等间距。 */
    public static final Icon SPACE_HORIZONTAL = Icon.of(p -> p.rect(0,1,2,9).rect(4,3,3,5).rect(9,1,2,9).line(2,5,3,5).line(7,5,8,5));
    /** 水平等间距图标转置为垂直等间距。 */
    public static final Icon SPACE_VERTICAL = SPACE_HORIZONTAL.transpose();
    /** 版面文件：模板库。 */
    public static final Icon TEMPLATE = Icon.of(p -> p.rect(0, 0, 11, 11).fill(0, 3, 11, 1).fill(3, 3, 1, 8));
    /** 山与太阳的相框：素材库。 */
    public static final Icon IMAGE = Icon.of(p -> p.rect(0, 1, 11, 9).line(1, 8, 4, 5).line(4, 5, 6, 7).line(6, 7, 7, 6).line(7, 6, 9, 8).fill(7, 3, 2, 2));
    /** 对勾：保存、确认。 */
    public static final Icon CHECK = Icon.of(p -> p.line(1, 5, 4, 8).line(4, 8, 9, 2).line(1, 6, 4, 9).line(4, 9, 9, 3));
    /** 叉号：取消、关闭。 */
    public static final Icon CLOSE = Icon.of(p -> p.line(1, 1, 9, 9).line(9, 1, 1, 9).line(2, 1, 9, 8).line(8, 1, 1, 8));
    /** 放大镜：搜索。 */
    public static final Icon SEARCH = Icon.of(p -> p.circle(4, 4, 3).line(7, 7, 10, 10).line(6, 7, 9, 10));
    /** 四宫格：照片网格视图。 */
    public static final Icon GRID = Icon.of(p -> p.fill(0, 0, 5, 5).fill(6, 0, 5, 5).fill(0, 6, 5, 5).fill(6, 6, 5, 5));
    /** 三行列表：紧凑列表视图。 */
    public static final Icon LIST = Icon.of(p -> p.fill(0, 1, 2, 2).fill(3, 1, 8, 2).fill(0, 5, 2, 2).fill(3, 5, 8, 2).fill(0, 9, 2, 2).fill(3, 9, 8, 2));
    /** 加号：新增。 */
    public static final Icon PLUS = Icon.of(p -> p.fill(4, 1, 2, 9).fill(1, 4, 9, 2));
    /** 减号：移除。 */
    public static final Icon MINUS = Icon.of(p -> p.fill(1, 4, 9, 2));
    /** 节点编辑：路径上带方形手柄。 */
    public static final Icon NODES = Icon.of(p -> p.line(1, 9, 9, 1).rect(0, 7, 4, 4).rect(7, 0, 4, 4).rect(4, 4, 3, 3));
    /** 添加节点。 */
    public static final Icon NODE_ADD = Icon.of(p -> p.line(0, 10, 6, 4).rect(4, 2, 3, 3).fill(8, 6, 1, 5).fill(6, 8, 5, 1));
    /** 删除末节点。 */
    public static final Icon NODE_REMOVE = Icon.of(p -> p.line(0, 10, 6, 4).rect(4, 2, 3, 3).fill(6, 8, 5, 1));
    /** 线端箭头。 */
    public static final Icon ARROW_END = Icon.of(p -> p.fill(0, 5, 8, 1).line(10, 5, 6, 1).line(10, 5, 6, 9).line(9, 5, 6, 2).line(9, 5, 6, 8));
    /** 虚线样式。 */
    public static final Icon DASHED = Icon.of(p -> p.fill(0, 4, 3, 3).fill(4, 4, 3, 3).fill(8, 4, 3, 3));
    /** 实线样式。 */
    public static final Icon SOLID = Icon.of(p -> p.fill(0, 4, 11, 3));
    /** 实心矩形。 */
    public static final Icon FILLED = Icon.of(p -> p.fill(1, 2, 9, 7));
    /** 描边矩形。 */
    public static final Icon OUTLINE = Icon.of(p -> p.rect(1, 2, 9, 7).rect(2, 3, 7, 5));
    /** 磁铁：角度吸附。 */
    public static final Icon MAGNET = Icon.rows(
            "###.....###",
            "...........",
            "###.....###",
            "###.....###",
            "###.....###",
            "###.....###",
            "####...####",
            ".#########.",
            "..#######..",
            "...#####...",
            "...........");
    /** 左尖括号：返回、上一页。 */
    public static final Icon CHEVRON_LEFT = Icon.of(p -> p.line(7, 1, 3, 5).line(3, 5, 7, 9).line(8, 1, 4, 5).line(4, 5, 8, 9));
    /** 右尖括号：下一页。 */
    public static final Icon CHEVRON_RIGHT = CHEVRON_LEFT.mirror();
    /** 环形箭头：刷新。 */
    public static final Icon REFRESH = Icon.rows(
            "...####.#..",
            "..#....###.",
            ".#....####.",
            "#..........",
            "#..........",
            "#.........#",
            "#.........#",
            ".#.......#.",
            "..#.....#..",
            "...#####...",
            "...........");
    /** 文件夹。 */
    public static final Icon FOLDER = Icon.of(p -> p.fill(0, 1, 4, 1).fill(0, 2, 11, 1).rect(0, 2, 11, 8));
    /** 齿轮：设置。 */
    public static final Icon GEAR = Icon.of(p -> p.disc(5, 5, 3).clear(5, 5).fill(4, 0, 3, 2).fill(4, 9, 3, 2).fill(0, 4, 2, 3).fill(9, 4, 2, 3).dot(1, 1).dot(9, 1).dot(1, 9).dot(9, 9));
    /** 移动：四向箭头。 */
    public static final Icon MOVE = Icon.of(p -> p.fill(5, 0, 1, 11).fill(0, 5, 11, 1).line(3, 2, 5, 0).line(7, 2, 5, 0).line(3, 8, 5, 10).line(7, 8, 5, 10)
            .line(2, 3, 0, 5).line(2, 7, 0, 5).line(8, 3, 10, 5).line(8, 7, 10, 5));
    /** 铅笔：改名。 */
    public static final Icon EDIT = Icon.of(p -> p.line(1, 9, 8, 2).line(2, 9, 9, 2).line(1, 10, 9, 2).fill(8, 0, 3, 1).fill(10, 0, 1, 3).fill(0, 9, 2, 2));
    /** 插入：带向下箭头的托盘。 */
    public static final Icon INSERT = Icon.of(p -> p.fill(5, 0, 1, 7).line(2, 4, 5, 7).line(8, 4, 5, 7).fill(0, 8, 1, 3).fill(10, 8, 1, 3).fill(0, 10, 11, 1));
    /** 播放三角：运行。 */
    public static final Icon PLAY = Icon.of(p -> { for (int i = 0; i < 5; i++) p.fill(2 + i, 1 + i, 1, 9 - 2 * i); });
    /** 闪电：闪烁设置。 */
    public static final Icon FLASH = Icon.of(p -> p.line(7, 0, 3, 5).fill(3, 5, 5, 1).line(7, 5, 3, 10).line(6, 0, 2, 5).line(8, 5, 4, 10));
    /** 交通信号灯。 */
    public static final Icon SIGNAL = Icon.of(p -> p.rect(2, 0, 7, 11).fill(4, 2, 3, 2).fill(4, 5, 3, 1).fill(4, 8, 3, 1));
    /** 信息圆点：提示。 */
    public static final Icon INFO = Icon.of(p -> p.circle(5, 5, 5).fill(5, 2, 1, 1).fill(5, 4, 1, 5));
    /** 卡片：读卡与发卡。 */
    public static final Icon CARD = Icon.of(p -> p.rect(0, 2, 11, 8).fill(0, 4, 11, 2).fill(2, 7, 3, 1));
    /** 硬币：收费。 */
    public static final Icon COIN = Icon.of(p -> p.circle(5, 5, 5).fill(4, 2, 3, 1).fill(3, 3, 1, 2).fill(4, 5, 3, 1).fill(7, 6, 1, 2).fill(4, 8, 3, 1));
    /** 时钟：日志。 */
    public static final Icon CLOCK = Icon.of(p -> p.circle(5, 5, 5).fill(5, 2, 1, 4).fill(5, 5, 3, 1));
    /** 汽车：在场车辆。 */
    public static final Icon CAR = Icon.of(p -> p.fill(2, 2, 7, 1).fill(1, 3, 9, 1).fill(0, 4, 11, 4).dot(1, 3).dot(9, 3).fill(1, 8, 2, 2).fill(8, 8, 2, 2).clear(2, 5).clear(8, 5));
    /** 人像：常驻名单与所有者。 */
    public static final Icon USER = Icon.of(p -> p.disc(5, 3, 2).fill(1, 8, 9, 3).fill(2, 7, 7, 1));
    /** 定位靶：区域选择。 */
    public static final Icon TARGET = Icon.of(p -> p.circle(5, 5, 4).fill(5, 0, 1, 3).fill(5, 8, 1, 3).fill(0, 5, 3, 1).fill(8, 5, 3, 1).dot(5, 5));
    /** 叠放的三层：图层面板。 */
    public static final Icon LAYERS = Icon.rows(
            ".....#.....",
            "...##.##...",
            ".##.....##.",
            "#.........#",
            ".##.....##.",
            "#..##.##..#",
            ".##..#..##.",
            "#..##.##..#",
            ".##.....##.",
            "...##.##...",
            ".....#.....");
    /** 三条滑杆：属性面板。 */
    public static final Icon SLIDERS = Icon.of(p -> p.fill(0, 1, 11, 1).fill(0, 5, 11, 1).fill(0, 9, 11, 1).fill(2, 0, 2, 3).fill(7, 4, 2, 3).fill(4, 8, 2, 3));
    /** 圆角牌面：底板图层。 */
    public static final Icon BOARD = Icon.rows(
            ".#########.",
            "#.........#",
            "#.#######.#",
            "#.#.....#.#",
            "#.#.....#.#",
            "#.#.....#.#",
            "#.#######.#",
            "#.........#",
            ".#########.",
            ".....#.....",
            ".....#.....");
    /** 基础形状：圆、方组合。 */
    public static final Icon SHAPES = Icon.of(p -> p.circle(3, 3, 3).fill(5, 5, 6, 6));
    /** 画笔色块：颜色属性。 */
    public static final Icon PALETTE = Icon.of(p -> p.circle(5, 5, 5).fill(3, 3, 2, 2).fill(6, 2, 2, 2).fill(7, 5, 2, 2).fill(3, 7, 3, 2));
    /** 星号：内置模板。 */
    public static final Icon STAR = Icon.rows(
            ".....#.....",
            ".....#.....",
            "....###....",
            "###########",
            ".#########.",
            "..#######..",
            "...#####...",
            "..###.###..",
            "..##...##..",
            ".##.....##.",
            ".#.......#.");
}
