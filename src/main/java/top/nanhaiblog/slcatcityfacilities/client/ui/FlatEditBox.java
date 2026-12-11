package top.nanhaiblog.slcatcityfacilities.client.ui;

import static top.nanhaiblog.slcatcityfacilities.client.UiText.text;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;

/** 原生输入框的统一背景，字符输入、选择和中文输入法仍由游戏处理。 */
public final class FlatEditBox extends EditBox {
    /** 高度与按钮统一，保留原生文字内边距，只定制控件视觉。 */
    public FlatEditBox(Font font, int x, int y, int width) { super(font, x, y, width, Theme.CONTROL_HEIGHT, text("input")); }
    /** 数字框只接受十进制字符，其他输入框继续使用原生中文输入流程。 */
    public void digitsOnly() {
        //? if >=26.1 && fabric {
        /*numeric = true;
        *///?} else {
        setFilter(text -> text.matches("[0-9]*"));
        //?}
    }
    //? if >=26.1 && fabric {
    /*private boolean numeric;
    private int characterLimit = 32;
    // 记录原生长度上限，用于在触发响应之前检查实际会插入的字符。
    @Override public void setMaxLength(int length) {
        super.setMaxLength(length);
        characterLimit = length;
    }
    // 直接赋值沿用旧版过滤次序，拒绝非法内容时不改变光标和业务状态。
    @Override public void setValue(String value) {
        if (!numeric || value.matches("[0-9]*")) super.setValue(value);
    }
    // 先按原生规则清理并裁剪粘贴文本，再校验；选区替换仍交由原生处理。
    @Override public void insertText(String value) {
        if (numeric) {
            int available = characterLimit - getValue().length() + getHighlighted().length();
            if (available <= 0) return;
            String inserted = net.minecraft.util.StringUtil.filterText(value);
            if (inserted.length() > available) {
                if (Character.isHighSurrogate(inserted.charAt(available - 1))) available--;
                inserted = inserted.substring(0, available);
            }
            if (!inserted.matches("[0-9]*")) return;
        }
        super.insertText(value);
    }
    *///?}
    /** 背景先绘制为凹陷圆角输入槽，聚焦时主色描边，再由原生无边框输入渲染选择与光标。 */
    @Override public void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        Theme.soft(g, getX(), getY(), getWidth(), getHeight(), isFocused() ? Theme.CANVAS : 0xFF151A21);
        Theme.outline(g, getX(), getY(), getWidth(), getHeight(), isFocused() ? Theme.ACCENT : isHovered() ? Theme.CONTROL_HOVER : Theme.BORDER);
        int x = getX(), y = getY(), width = getWidth();
        setBordered(false); setX(x + 5); setY(y + (getHeight() - 8) / 2); setWidth(width - 10);
        super.renderWidget(g, mouseX, mouseY, partialTick);
        setX(x); setY(y); setWidth(width); setBordered(true);
    }
}
