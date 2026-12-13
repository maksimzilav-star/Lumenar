package dev.lumenar.gui;

import dev.lumenar.render.Aurora;
import dev.lumenar.render.Draw;
import dev.lumenar.render.Ui;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.gui.screen.multiplayer.MultiplayerScreen;
import net.minecraft.client.gui.screen.option.OptionsScreen;
import net.minecraft.client.gui.screen.world.SelectWorldScreen;
import net.minecraft.text.Text;

/** Lumenar main menu: aurora sky, glass card with buttons. */
public class LumenarTitle extends Screen {
    public static boolean useVanilla = false;

    private static final String[] LABELS = {"Singleplayer", "Multiplayer", "Options", "Quit Game"};
    private static final int CARD_W = 236, BW = 204, BH = 26, GAP = 6;

    private int cardX, cardY, cardH, bx, by;

    public LumenarTitle() {
        super(Text.literal("Lumenar"));
    }

    @Override
    protected void init() {
        cardH = 20 + LABELS.length * (BH + GAP) - GAP + 20;
        cardX = (width - CARD_W) / 2;
        cardY = Math.max(60, height / 2 - cardH / 2 + 30);
        bx = (width - BW) / 2;
        by = cardY + 20;
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return false;
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    private int classicX() {
        return width - textRenderer.getWidth("Classic menu") - 14;
    }

    private int classicY() {
        return height - 18;
    }

    @Override
    public void render(DrawContext c, int mx, int my, float delta) {
        Aurora.theme = dev.lumenar.module.Modules.get("Interface").idx("Theme");
        float t = Aurora.time();
        int accent = Aurora.at(t, 255);

        c.fillGradient(0, 0, width, height, 0xFF03050F, 0xFF0B1730);
        Draw.stars(c, width, height);
        Draw.aurora(c, width, height, 1.0f);
        Draw.vignette(c, width, height);

        // logo
        int px = Math.max(2, Math.min(5, (width - 40) / 42));
        int tw = Draw.pixelWidth("LUMENAR", px);
        int ty = Math.max(12, cardY - 7 * px - 40);
        Draw.pixelText(c, "LUMENAR", (width - tw) / 2, ty, px);
        String sub = "A U R O R A   C L I E N T";
        c.drawText(textRenderer, sub, (width - textRenderer.getWidth(sub)) / 2, ty + 7 * px + 10, Ui.DIM, false);

        // glass card
        Draw.border(c, cardX, cardY, CARD_W, cardH, 10, Aurora.at(t, 0x66));
        Draw.rrect(c, cardX, cardY, CARD_W, cardH, 10, 0xE00A0D16);

        for (int i = 0; i < LABELS.length; i++) {
            int y = by + i * (BH + GAP);
            boolean hov = mx >= bx && mx < bx + BW && my >= y && my < y + BH;
            Draw.rrect(c, bx, y, BW, BH, 7, hov ? 0xFF1A2030 : 0xFF11141D);
            if (hov) Draw.rrect(c, bx, y + 5, 3, BH - 10, 1, accent);
            int lw = textRenderer.getWidth(LABELS[i]);
            c.drawText(textRenderer, LABELS[i], bx + (BW - lw) / 2, y + 9, hov ? accent : Ui.TEXT, false);
        }

        String classic = "Classic menu";
        boolean ch = mx >= classicX() && mx < classicX() + textRenderer.getWidth(classic)
                && my >= classicY() - 2 && my < classicY() + 10;
        c.drawText(textRenderer, classic, classicX(), classicY(), ch ? accent : Ui.DIM, false);
        c.drawText(textRenderer, "Minecraft 1.21.11   Lumenar 1.0.0", 10, height - 18, Ui.DIM, false);
        String hint = "Right Shift in game - settings";
        c.drawText(textRenderer, hint, (width - textRenderer.getWidth(hint)) / 2, height - 18, Ui.DIM, false);
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        if (click.button() == 0) {
            double mx = click.x(), my = click.y();
            for (int i = 0; i < LABELS.length; i++) {
                int y = by + i * (BH + GAP);
                if (mx >= bx && mx < bx + BW && my >= y && my < y + BH) {
                    switch (i) {
                        case 0:
                            client.setScreen(new SelectWorldScreen(this));
                            break;
                        case 1:
                            client.setScreen(new MultiplayerScreen(this));
                            break;
                        case 2:
                            client.setScreen(new OptionsScreen(this, client.options));
                            break;
                        default:
                            client.scheduleStop();
                            break;
                    }
                    return true;
                }
            }
            String classic = "Classic menu";
            if (mx >= classicX() && mx < classicX() + textRenderer.getWidth(classic)
                    && my >= classicY() - 2 && my < classicY() + 10) {
                useVanilla = true;
                client.setScreen(new TitleScreen());
                return true;
            }
        }
        return super.mouseClicked(click, doubled);
    }
}
