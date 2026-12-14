package dev.lumenar.gui;

import dev.lumenar.module.Accounts;
import dev.lumenar.module.Modules;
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

/** Lumenar main menu: aurora night sky and a frosted-glass card. */
public class LumenarTitle extends Screen {
    public static boolean useVanilla = false;

    private static final String[] LABELS = {"Singleplayer", "Multiplayer", "Options", "Account", "Quit Game"};
    private static final int CARD_W = 244, BW = 210, BH = 26, GAP = 6;

    private int cardX, cardY, cardH, bx, by;

    public LumenarTitle() {
        super(Text.literal("Lumenar"));
    }

    @Override
    protected void init() {
        cardH = 22 + LABELS.length * (BH + GAP) - GAP + 22;
        cardX = (width - CARD_W) / 2;
        cardY = Math.max(70, height / 2 - cardH / 2 + 34);
        bx = (width - BW) / 2;
        by = cardY + 22;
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

    private int chipW() {
        return textRenderer.getWidth(Accounts.current(client)) + 44;
    }

    @Override
    public void render(DrawContext c, int mx, int my, float delta) {
        Modules.sync();
        float t = Aurora.time();
        int accent = Aurora.at(t, 255);

        c.fillGradient(0, 0, width, height, 0xFF03050F, 0xFF0A1530);
        Draw.stars(c, width, height);
        Draw.orbs(c, width, height);
        Draw.aurora(c, width, height, 1.0f, 4);
        Draw.vignette(c, width, height);

        // logo
        int px = Math.max(2, Math.min(4, (width - 40) / 42));
        int tw = Draw.pixelWidth("LUMENAR", px);
        int ty = Math.max(14, cardY - 7 * px - 44);
        Draw.pixelText(c, "LUMENAR", (width - tw) / 2, ty, px);
        String sub = "A U R O R A   C L I E N T";
        c.drawText(textRenderer, sub, (width - textRenderer.getWidth(sub)) / 2, ty + 7 * px + 10, Ui.DIM, false);

        // glass card
        Draw.glass(c, cardX, cardY, CARD_W, cardH, 12, 0x90, true);

        for (int i = 0; i < LABELS.length; i++) {
            int y = by + i * (BH + GAP);
            boolean hov = mx >= bx && mx < bx + BW && my >= y && my < y + BH;
            Draw.glass(c, bx, y, BW, BH, 8, hov ? 0x88 : 0x4A, false);
            if (hov) Draw.rrect(c, bx + 1, y + 6, 3, BH - 12, 1, accent);
            int lw = textRenderer.getWidth(LABELS[i]);
            c.drawText(textRenderer, LABELS[i], bx + (BW - lw) / 2, y + 9, hov ? accent : Ui.TEXT, false);
        }

        // account chip (top-left)
        String name = Accounts.current(client);
        int cw = chipW();
        boolean chov = mx >= 10 && mx < 10 + cw && my >= 10 && my < 32;
        Draw.glass(c, 10, 10, cw, 22, 8, chov ? 0x90 : 0x60, true);
        Draw.rrect(c, 20, 18, 6, 6, 3, accent);
        c.drawText(textRenderer, name, 32, 17, Ui.TEXT, false);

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
                        case 3:
                            client.setScreen(new AccountScreen(this));
                            break;
                        default:
                            client.scheduleStop();
                            break;
                    }
                    return true;
                }
            }
            if (mx >= 10 && mx < 10 + chipW() && my >= 10 && my < 32) {
                client.setScreen(new AccountScreen(this));
                return true;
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
