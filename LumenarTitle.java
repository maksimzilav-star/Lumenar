package dev.lumenar.gui;

import dev.lumenar.module.Accounts;
import dev.lumenar.module.Modules;
import dev.lumenar.render.Aurora;
import dev.lumenar.render.Draw;
import dev.lumenar.render.Scene;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.gui.screen.multiplayer.MultiplayerScreen;
import net.minecraft.client.gui.screen.option.OptionsScreen;
import net.minecraft.client.gui.screen.world.SelectWorldScreen;
import net.minecraft.text.Text;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

/** Lumenar main menu: full-screen winter night scene, big title, bottom navigation. */
public class LumenarTitle extends Screen {
    public static boolean useVanilla = false;

    private enum Kind { MULTI, SINGLE, OPTIONS, ACCOUNT, QUIT, CLASSIC, PROFILE }

    private static final class Hit {
        final Kind kind;
        final int x, y, w, h;

        Hit(Kind kind, int x, int y, int w, int h) {
            this.kind = kind;
            this.x = x;
            this.y = y;
            this.w = w;
            this.h = h;
        }
    }

    private static final int WHITE = 0xFFF4F7FF;
    private static final int DIM = 0xFFAEB8D0;

    private final List<Hit> hits = new ArrayList<>();
    private final long openMs = System.currentTimeMillis();

    public LumenarTitle() {
        super(Text.literal("Lumenar"));
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return false;
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    // ------------------------------------------------------------ helpers

    private int tw(String s, float scale) {
        return (int) (textRenderer.getWidth(s) * scale);
    }

    private void text(DrawContext c, String s, int x, int y, float scale, int color, boolean shadow) {
        c.getMatrices().pushMatrix();
        c.getMatrices().translate((float) x, (float) y);
        c.getMatrices().scale(scale, scale);
        c.drawText(textRenderer, s, 0, 0, color, shadow);
        c.getMatrices().popMatrix();
    }

    private void bigTitle(DrawContext c, String s, int cx, int y, float scale, float fade) {
        float t = Aurora.time();
        int total = tw(s, scale);
        int x = cx - total / 2;
        int a = Math.max(8, (int) (255 * fade));
        c.getMatrices().pushMatrix();
        c.getMatrices().translate((float) x, (float) y);
        c.getMatrices().scale(scale, scale);
        int px = 0;
        for (int i = 0; i < s.length(); i++) {
            String ch = String.valueOf(s.charAt(i));
            int base = Aurora.mix(0xFFFFFFFF, Aurora.at(t + i * 0.05f, 255), 0.22f);
            c.drawText(textRenderer, ch, px, 0, (a << 24) | (base & 0xFFFFFF), true);
            px += textRenderer.getWidth(ch);
        }
        c.getMatrices().popMatrix();
    }

    private static int clockIcon(DrawContext c, int x, int y, int color) {
        // tiny clock: ring + hands
        for (int i = 0; i < 12; i++) {
            double a = i * Math.PI * 2 / 12;
            int px = x + 6 + (int) Math.round(Math.cos(a) * 5);
            int py = y + 6 + (int) Math.round(Math.sin(a) * 5);
            c.fill(px, py, px + 1, py + 1, color);
        }
        c.fill(x + 6, y + 3, x + 7, y + 7, color);
        c.fill(x + 6, y + 6, x + 9, y + 7, color);
        return 13;
    }

    // ------------------------------------------------------------ render

    @Override
    public void render(DrawContext c, int mx, int my, float delta) {
        Modules.sync();
        hits.clear();
        long now = System.currentTimeMillis();
        float fi = Math.min(1f, (now - openMs) / 800f);
        float ease = 1f - (1f - fi) * (1f - fi);
        int accent = Aurora.at(Aurora.time(), 255);
        int w = width, h = height;

        Scene.render(c, w, h, mx, my);

        // readability gradients
        c.fillGradient(0, 0, w, (int) (h * 0.30), 0xB4000000, 0x00000000);
        c.fillGradient(0, (int) (h * 0.62), w, h, 0x00000000, 0xD0000000);

        int margin = Math.max(20, w / 28);

        // ---- top-left: logo
        int lx = margin, ly = Math.max(14, h / 22);
        Draw.rrect(c, lx, ly, 18, 18, 5, accent);
        c.fill(lx + 6, ly + 4, lx + 8, ly + 14, 0xFF0B0E17);
        c.fill(lx + 6, ly + 12, lx + 13, ly + 14, 0xFF0B0E17);
        text(c, "Lumenar", lx + 26, ly + 4, 1.25f, WHITE, false);

        // ---- top-right: profile
        String name = Accounts.current(client);
        float ns = 1.1f;
        int nameW = tw(name, ns);
        int avX = w - margin - 20, avY = ly - 1;
        int nameX = avX - 10 - nameW;
        boolean pHov = mx >= nameX - 6 && mx < w - margin + 4 && my >= avY - 3 && my < avY + 24;
        text(c, name, nameX, ly + 4, ns, pHov ? 0xFFFFFFFF : WHITE, false);
        Draw.rrect(c, avX, avY, 20, 20, 6, Aurora.at(Aurora.time() + 0.3f, 255));
        String ini = name.isEmpty() ? "?" : name.substring(0, 1).toUpperCase();
        c.drawText(textRenderer, ini, avX + 10 - textRenderer.getWidth(ini) / 2, avY + 6, 0xFF0B0E17, false);
        hits.add(new Hit(Kind.PROFILE, nameX - 6, avY - 3, w - margin - nameX + 10, 27));

        // ---- big title
        String title = "Lumenar 1.21.11";
        float scale = Math.max(2f, Math.min(5f, (w * 0.72f) / Math.max(1, textRenderer.getWidth(title))));
        int ty = (int) (h * 0.13f) + (int) ((1f - ease) * 14f);
        bigTitle(c, title, w / 2, ty, scale, ease);

        // ---- bottom navigation
        int by = h - Math.max(46, h / 8);
        int x0 = margin;

        String multi = "Сетевая игра";
        float ms = 1.1f;
        int pw = tw(multi, ms) + 24 + 32;
        int ph = 30;
        boolean mHov = mx >= x0 && mx < x0 + pw && my >= by && my < by + ph;
        Draw.rrect(c, x0 - 1, by - 1, pw + 2, ph + 2, 10, 0x30FFFFFF);
        Draw.rrect(c, x0, by, pw, ph, 9, mHov ? 0xFFFFFFFF : 0xF0EEF2FA);
        text(c, multi, x0 + 14, by + 10, ms, 0xFF0B0E17, false);
        c.fill(x0 + pw - 32, by + 7, x0 + pw - 31, by + ph - 7, 0x30000000);
        clockIcon(c, x0 + pw - 24, by + 9, 0xFF3A4256);
        hits.add(new Hit(Kind.MULTI, x0, by, pw, ph));

        String[] links = {"Одиночная игра", "Настройки", "Аккаунт", "Выйти"};
        Kind[] kinds = {Kind.SINGLE, Kind.OPTIONS, Kind.ACCOUNT, Kind.QUIT};
        float ls = 1.1f;
        int lx2 = x0 + pw + 26;
        for (int i = 0; i < links.length; i++) {
            int lw = tw(links[i], ls);
            boolean hov = mx >= lx2 - 4 && mx < lx2 + lw + 4 && my >= by && my < by + ph;
            text(c, links[i], lx2, by + 10, ls, hov ? 0xFFFFFFFF : DIM, false);
            if (hov) c.fill(lx2, by + 22, lx2 + lw, by + 23, accent);
            hits.add(new Hit(kinds[i], lx2 - 4, by, lw + 8, ph));
            lx2 += lw + 26;
        }

        // ---- bottom-right: new year countdown
        LocalDate today = LocalDate.now();
        LocalDate ny = LocalDate.of(today.getYear() + 1, 1, 1);
        long days = ChronoUnit.DAYS.between(today, ny);
        String cd = "До Нового года · " + days + " д.";
        int cdw = tw(cd, 1.0f);
        int cdx = w - margin - cdw;
        text(c, cd, cdx, by + 11, 1.0f, DIM, false);
        int dots = 14;
        int filled = (int) Math.round(dots * (1.0 - days / 365.0));
        int dx = cdx - 14 - dots * 8;
        for (int i = 0; i < dots; i++) {
            c.fill(dx + i * 8, by + 13, dx + i * 8 + 6, by + 16, i < filled ? 0xFFFFA23D : 0x33FFFFFF);
        }

        // ---- footer
        text(c, "all rights Lumenar 2026", margin, h - 16, 0.85f, 0x77AEB8D0, false);
        String classic = "Классическое меню";
        int cw2 = tw(classic, 0.9f);
        int cx2 = w - margin - cw2;
        boolean chov = mx >= cx2 - 4 && mx < cx2 + cw2 + 4 && my >= h - 20 && my < h - 6;
        text(c, classic, cx2, h - 16, 0.9f, chov ? 0xFFFFFFFF : 0x77AEB8D0, false);
        hits.add(new Hit(Kind.CLASSIC, cx2 - 4, h - 20, cw2 + 8, 14));

        // fade in from black
        if (fi < 1f) c.fill(0, 0, w, h, ((int) ((1f - ease) * 255) << 24));
    }

    // ------------------------------------------------------------ input

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        if (click.button() == 0) {
            double mx = click.x(), my = click.y();
            for (Hit hit : hits) {
                if (mx >= hit.x && mx < hit.x + hit.w && my >= hit.y && my < hit.y + hit.h) {
                    switch (hit.kind) {
                        case MULTI:
                            client.setScreen(new MultiplayerScreen(this));
                            break;
                        case SINGLE:
                            client.setScreen(new SelectWorldScreen(this));
                            break;
                        case OPTIONS:
                            client.setScreen(new OptionsScreen(this, client.options));
                            break;
                        case ACCOUNT:
                        case PROFILE:
                            client.setScreen(new AccountScreen(this));
                            break;
                        case QUIT:
                            client.scheduleStop();
                            break;
                        default:
                            useVanilla = true;
                            client.setScreen(new TitleScreen());
                            break;
                    }
                    return true;
                }
            }
        }
        return super.mouseClicked(click, doubled);
    }
}
