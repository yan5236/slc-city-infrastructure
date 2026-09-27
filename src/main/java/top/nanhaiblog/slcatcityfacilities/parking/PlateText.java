package top.nanhaiblog.slcatcityfacilities.parking;

/** 车牌文字的统一边界校验；不施加现实省份或字母编号格式。 */
public final class PlateText {
    /** 无状态校验器不实例化。 */
    private PlateText() {}
    /** 去除首尾空白，要求一至十六个可见 Unicode 字符，拒绝控制及格式字符。 */
    public static String validate(String text) {
        String value = text.strip();
        if (value.isEmpty() || value.codePointCount(0, value.length()) > 16 || value.codePoints().anyMatch(c ->
                Character.isISOControl(c) || Character.getType(c) == Character.FORMAT || Character.getType(c) == Character.SURROGATE
                || Character.isWhitespace(c) || Character.isSpaceChar(c)))
            throw new IllegalArgumentException("error.slcatcityfacilities.invalid_plate");
        return value;
    }
}
