package dev.lumenar.gui;

import dev.lumenar.config.LumenarConfig;
import dev.lumenar.module.Accounts;
import dev.lumenar.module.Modules;
import dev.lumenar.render.Aurora;
import dev.lumenar.render.Draw;
import dev.lumenar.render.Ui;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.List;

/** Change your nickname right in the game (offline account). */
public class AccountScreen extends Screen {
    private enum Kind { APPLY, RANDOM, ORIGINAL, RECENT, REMOVE, DONE, INPUT }

    private static final class Hit {
        final Kind kind;
        final int x, y, w, h;
        int index;

        Hit(Kind kind, int x, int y, int w, int h) {
            this.kind = kind;
            this.x = x;
            this.y = y;
            this.w = w;
            this.h = h;
        }
    }

    private static final int CARD_W = 310, CARD_H = 268;

    private final Screen parent;
    private final List<Hit> hits = new ArrayList<>();
    private TextFieldWidget field;
    private String status = "";
    private boolean statusOk = true;
    private int cx, cy;

    public AccountScreen(Screen parent) {
        super(Text.literal("Account"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        cx = (width - CARD_W) / 2;
        cy = Math.max(8, (height - CARD_H) / 2);
        field = new TextFieldWidget(textRenderer, cx + 30, cy + 87, CARD_W - 60, 10, Text.literal(""));
        field.setDrawsBackground(false);
        field.setMaxLength(16);
        field.setTextPredicate(s -> s.matches("[A-Za-z0-9_]{0,16}"));
        field.setText(Accounts.current(client));
        addDrawableChild(field);
        setInitialFocus(field);
    }

    @Override
    public void close() {
        client.setScreen(parent);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    @Override
    public void render(DrawContext c, int mx, int my, float delta) {
        Modules.sync();
        hits.clear();
        float t = Aurora.time();
        int accent = Aurora.at(t, 255);

        c.fillGradient(0, 0, width, height, 0xFF03050F, 0xFF0A1530);
        Draw.stars(c, width, height);
        Draw.orbs(c, width, height);
        Draw.aurora(c, width, height, 0.9f, 4);
        Draw.vignette(c, width, height);

        Draw.glass(c, cx, cy, CARD_W, CARD_H, 12, 0x98, true);

        Draw.rrect(c, cx + 20, cy + 20, 4, 4, 2, accent);
        Draw.gradientText(c, textRenderer, "Account", cx + 30, cy + 18, 0f, false);
        c.drawText(textRenderer, "Change your nickname without the launcher", cx + 20, cy + 34, Ui.DIM, false);

        String cur = Accounts.current(client);
        c.drawText(textRenderer, "Playing as", cx + 20, cy + 56, Ui.DIM, false);
        int cw = textRenderer.getWidth(cur) + 14;
        Draw.glass(c, cx + CARD_W - 20 - cw, cy + 52, cw, 16, 6, 0x70, false);
        c.drawText(textRenderer, cur, cx + CARD_W - 20 - cw + 7, cy + 56, accent, false);

        c.drawText(textRenderer, "Nickname", cx + 20, cy + 74, Ui.DIM, false);
        Draw.glass(c, cx + 20, cy + 82, CARD_W - 40, 20, 7, 0x58, false);
        hits.add(new Hit(Kind.INPUT, cx + 20, cy + 82, CARD_W - 40, 20));

        int bw = (CARD_W - 40 - 12) / 3;
        int by = cy + 112;
        button(c, mx, my, Kind.APPLY, "Apply", cx + 20, by, bw, 22, true);
        button(c, mx, my, Kind.RANDOM, "Random", cx + 20 + bw + 6, by, bw, 22, false);
        button(c, mx, my, Kind.ORIGINAL, "Original", cx + 20 + (bw + 6) * 2, by, bw, 22, false);

        if (!status.isEmpty()) {
            String shown = textRenderer.trimToWidth(status, CARD_W - 40);
            c.drawText(textRenderer, shown, cx + 20, cy + 142, statusOk ? accent : 0xFFFF7A7A, false);
        }

        c.drawText(textRenderer, "Recent", cx + 20, cy + 160, Ui.DIM, false);
        List<String> recent = LumenarConfig.get().accounts;
        int ry = cy + 174;
        for (int i = 0; i < Math.min(3, recent.size()); i++) {
            String n = recent.get(i);
            boolean hov = mx >= cx + 20 && mx < cx + CARD_W - 50 && my >= ry && my < ry + 20;
            Draw.glass(c, cx + 20, ry, CARD_W - 40, 20, 7, hov ? 0x80 : 0x48, false);
            c.drawText(textRenderer, n, cx + 30, ry + 6, Ui.TEXT, false);
            c.drawText(textRenderer, "x", cx + CARD_W - 32, ry + 6, Ui.DIM, false);
            Hit h = new Hit(Kind.RECENT, cx + 20, ry, CARD_W - 70, 20);
            h.index = i;
            hits.add(h);
            Hit r = new Hit(Kind.REMOVE, cx + CARD_W - 44, ry, 24, 20);
            r.index = i;
            hits.add(r);
            ry += 24;
        }
        if (recent.isEmpty()) {
            c.drawText(textRenderer, "Nothing yet - apply a nickname to save it here.", cx + 20, ry + 4, Ui.DIM, false);
        }

        String note = "Works on servers without license check (offline-mode).";
        c.drawText(textRenderer, textRenderer.trimToWidth(note, CARD_W - 40), cx + 20, cy + CARD_H - 56, Ui.DIM, false);
        button(c, mx, my, Kind.DONE, "Done", cx + (CARD_W - 120) / 2, cy + CARD_H - 38, 120, 24, false);

        field.render(c, mx, my, delta);
    }

    private void button(DrawContext c, int mx, int my, Kind kind, String label, int x, int y, int w, int h, boolean primary) {
        boolean hov = mx >= x && mx < x + w && my >= y && my < y + h;
        float t = Aurora.time();
        if (primary) {
            Draw.rrect(c, x, y, w, h, 8, Aurora.at(t, hov ? 255 : 210));
        } else {
            Draw.glass(c, x, y, w, h, 8, hov ? 0x90 : 0x5A, false);
        }
        int lw = textRenderer.getWidth(label);
        c.drawText(textRenderer, label, x + (w - lw) / 2, y + (h - 8) / 2,
                primary ? 0xFF0B0E17 : Ui.TEXT, false);
        hits.add(new Hit(kind, x, y, w, h));
    }

    private void doApply() {
        String nick = field.getText().trim();
        String err = Accounts.apply(client, nick);
        if (err == null) {
            status = "Now playing as " + nick;
            statusOk = true;
        } else {
            status = err;
            statusOk = false;
        }
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        if (click.button() == 0) {
            double mx = click.x(), my = click.y();
            for (int i = hits.size() - 1; i >= 0; i--) {
                Hit h = hits.get(i);
                if (mx >= h.x && mx < h.x + h.w && my >= h.y && my < h.y + h.h) {
                    switch (h.kind) {
                        case APPLY:
                            doApply();
                            break;
                        case RANDOM:
                            field.setText(Accounts.randomNick());
                            status = "";
                            break;
                        case ORIGINAL: {
                            String err = Accounts.restore(client);
                            if (err == null) {
                                field.setText(Accounts.current(client));
                                status = "Launcher account restored";
                                statusOk = true;
                            } else {
                                status = err;
                                statusOk = false;
                            }
                            break;
                        }
                        case RECENT: {
                            List<String> recent = LumenarConfig.get().accounts;
                            if (h.index < recent.size()) {
                                field.setText(recent.get(h.index));
                                doApply();
                            }
                            break;
                        }
                        case REMOVE: {
                            List<String> recent = LumenarConfig.get().accounts;
                            if (h.index < recent.size()) {
                                recent.remove(h.index);
                                LumenarConfig.save();
                            }
                            break;
                        }
                        case INPUT:
                            setFocused(field);
                            break;
                        default:
                            close();
                            break;
                    }
                    return true;
                }
            }
        }
        return super.mouseClicked(click, doubled);
    }
}
