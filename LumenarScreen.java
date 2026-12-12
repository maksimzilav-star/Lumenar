package dev.lumenar.gui;

import dev.lumenar.config.LumenarConfig;
import dev.lumenar.render.Aurora;
import dev.lumenar.render.Draw;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;

import java.util.function.BooleanSupplier;

public class LumenarScreen extends Screen {
    private static final int PANEL_W = 220;
    private static final int BTN_W = 190;
    private static final int BTN_H = 20;
    private static final int GAP = 4;

    private int panelX, panelY, panelH;

    public LumenarScreen() {
        super(Text.literal("Lumenar"));
    }

    @Override
    protected void init() {
        LumenarConfig cfg = LumenarConfig.get();
        int rows = 7;
        panelH = 46 + rows * (BTN_H + GAP) + 8;
        panelX = width / 2 - PANEL_W / 2;
        panelY = height / 2 - panelH / 2;

        int x = width / 2 - BTN_W / 2;
        int y = panelY + 42;

        addDrawableChild(new ToggleButton(x, y, "Watermark", () -> cfg.watermark, () -> cfg.watermark = !cfg.watermark));
        y += BTN_H + GAP;
        addDrawableChild(new ToggleButton(x, y, "FPS", () -> cfg.fps, () -> cfg.fps = !cfg.fps));
        y += BTN_H + GAP;
        addDrawableChild(new ToggleButton(x, y, "Ping", () -> cfg.ping, () -> cfg.ping = !cfg.ping));
        y += BTN_H + GAP;
        addDrawableChild(new ToggleButton(x, y, "Coordinates", () -> cfg.coords, () -> cfg.coords = !cfg.coords));
        y += BTN_H + GAP;
        addDrawableChild(new ToggleButton(x, y, "CPS", () -> cfg.cps, () -> cfg.cps = !cfg.cps));
        y += BTN_H + GAP;
        addDrawableChild(new ToggleButton(x, y, "Keystrokes", () -> cfg.keystrokes, () -> cfg.keystrokes = !cfg.keystrokes));
        y += BTN_H + GAP;
        addDrawableChild(new ToggleButton(x, y, "Done", null, this::close));
    }

    @Override
    public void renderBackground(DrawContext c, int mouseX, int mouseY, float delta) {
        super.renderBackground(c, mouseX, mouseY, delta);
        c.fill(0, 0, width, height, 0x990A0F1E);
        Draw.curtains(c, width, height);

        c.fill(panelX, panelY, panelX + PANEL_W, panelY + panelH, 0xE00B1020);
        Draw.hLine(c, panelX, panelY, PANEL_W, 2);
        Draw.hLine(c, panelX, panelY + panelH - 2, PANEL_W, 2);

        TextRenderer tr = textRenderer;
        int tw = tr.getWidth("Lumenar");
        Draw.gradientText(c, tr, "Lumenar", width / 2 - tw / 2, panelY + 12, 0f);
        String hint = "Right Shift - open / close";
        c.drawText(tr, hint, width / 2 - tr.getWidth(hint) / 2, panelY + 26, Aurora.TEXT_DIM, true);
    }

    @Override
    public void removed() {
        LumenarConfig.save();
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    /** Flat aurora-styled toggle button. */
    private static final class ToggleButton extends ButtonWidget {
        private final String name;
        private final BooleanSupplier state;

        ToggleButton(int x, int y, String name, BooleanSupplier state, Runnable action) {
            super(x, y, BTN_W, BTN_H, Text.literal(name), b -> action.run(), DEFAULT_NARRATION_SUPPLIER);
            this.name = name;
            this.state = state;
        }

        @Override
        protected void renderWidget(DrawContext c, int mouseX, int mouseY, float delta) {
            boolean on = state != null && state.getAsBoolean();
            float t = Aurora.time();
            int x = getX(), y = getY(), w = getWidth(), h = getHeight();

            c.fill(x, y, x + w, y + h, isHovered() ? 0xD0182444 : 0xC0101A30);
            if (on) {
                c.fillGradient(x, y, x + 3, y + h, Aurora.at(t, 255), Aurora.at(t + 0.3f, 255));
            } else {
                c.fill(x, y, x + 3, y + h, 0xFF3A4766);
            }

            String label = state == null ? name : name + (on ? "  ON" : "  OFF");
            TextRenderer tr = MinecraftClient.getInstance().textRenderer;
            int tw = tr.getWidth(label);
            c.drawText(tr, label, x + (w - tw) / 2, y + (h - 8) / 2,
                    on ? Aurora.at(t + 0.1f, 255) : Aurora.TEXT, true);
        }
    }
}
