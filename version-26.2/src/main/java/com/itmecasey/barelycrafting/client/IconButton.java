package com.itmecasey.barelycrafting.client;

import com.itmecasey.barelycore.api.client.Canvas;
import com.itmecasey.barelycore.api.client.CoreButton;
import com.itmecasey.barelycore.api.client.Panels;
import com.itmecasey.barelycore.api.client.widget.GlyphButton;
import com.itmecasey.barelycore.api.gui.Glyph;
import com.itmecasey.barelycore.api.theme.Theme.Color;
import java.util.function.BooleanSupplier;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;

/**
 * A square Barely Core button with one of this mod's glyphs. A button whose action would do nothing right now is drawn
 * dimmed and ignores clicks.
 */
final class IconButton extends CoreButton {
    static final int SIZE = GlyphButton.SIZE;
    private final Glyph glyph;
    private final java.util.function.Consumer<Boolean> action;
    private final BooleanSupplier usable;

    IconButton(int x, int y, Glyph glyph, Component tip, BooleanSupplier usable, java.util.function.Consumer<Boolean> action) {
        super(x, y, SIZE, SIZE, tip);
        this.glyph = glyph;
        this.action = action;
        this.usable = usable;
        setTooltip(Tooltip.create(tip));
    }

    @Override
    protected void press() {
        if (usable.getAsBoolean()) {
            action.accept(false);
        }
    }

    @Override
    public void onPress(net.minecraft.client.input.InputWithModifiers input) {
        if (usable.getAsBoolean()) action.accept(input.hasShiftDown());
    }

    @Override
    protected void draw(Canvas canvas, int mouseX, int mouseY, float partialTick) {
        boolean on = usable.getAsBoolean();
        Panels.button(canvas, getX(), getY(), SIZE, SIZE, on && isHovered(), false);
        int color = canvas.color(Color.TEXT);
        canvas.glyphIn(glyph, getX(), getY(), SIZE, SIZE, on ? color : color & 0x00FFFFFF | 0x66000000);
    }
}
