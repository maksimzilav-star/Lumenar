package dev.lumenar.gui;

import dev.lumenar.render.Aurora;
import dev.lumenar.render.Draw;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.gui.screen.multiplayer.MultiplayerScreen;
import net.minecraft.client.gui.screen.option.OptionsScreen;
import net.minecraft.client.gui.screen.world.SelectWorldScreen;
import net.minecraft.text.Text;

/** Lumenar main menu with an aurora sky. */
public class LumenarTitle extends Screen {
    public static boolean useVanilla = false;

    private static final String[] LABELS = {"Singleplayer", "Multiplayer", "Options", "Quit Game"};
    private static final int BW = 180, BH = 22, GAP = 6;

    private int bx, by;

    public LumenarTitle() {
        super(Text.literal("Lumenar"));
    }

    @Override
    protected void init() {
        bx = (width - BW) / 2;
        by = height / 2 - 10;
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
        float t = Aurora.time();
        int accent = Aurora.at(t, 255);

        c.fillGradient(0, 0, width, height, 0xFF04071A, 0xFF0D1B33);
        Draw.stars(c, width, height);
        Draw.curtains(c, width, height);

        int px = Math.max(2, Math.min(6, (width - 40) / 42));
        int tw = Draw.pixelWidth("LUMENAR", px);
        int ty = Math.max(10, by - 7 * px - 34);
        Draw.pixelText(c, "LUMENAR", (width - tw) / 2, ty, px);

        String sub = "A U R O R A   C L I E N T";
        c.drawText(textRenderer, sub, (width - textRenderer.getWidth(sub)) / 2, ty + 7 * px + 8,
                Aurora.TEXT_DIM, true);

        for (int i = 0; i < LABELS.length; i++) {
            int y = by + i * (BH + GAP);
            boolean hov = mx >= bx && mx < bx + BW && my >= y && my < y + BH;
            Draw.rrect(c, bx, y, BW, BH, 6, hov ? 0xE0182444 : 0xB00E1526);
            if (hov) c.fillGradient(bx, y + 4, bx + 2, y + BH - 4, accent, Aurora.at(t + 0.3f, 255));
            int lw = textRenderer.getWidth(LABELS[i]);
            c.drawText(textRenderer, LABELS[i], bx + (BW - lw) / 2, y + 7, hov ? accent : Aurora.TEXT, true);
        }

        String classic = "Classic menu";
        boolean ch = mx >= classicX() && mx < classicX() + textRenderer.getWidth(classic)
                && my >= classicY() - 2 && my < classicY() + 10;
        c.drawText(textRenderer, classic, classicX(), classicY(), ch ? accent : Aurora.TEXT_DIM, true);
        c.drawText(textRenderer, "Minecraft 1.21.11  |  Lumenar 1.0.0", 8, height - 18, Aurora.TEXT_DIM, true);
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
