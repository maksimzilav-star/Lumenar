package dev.lumenar.gui;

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
import java.util.Locale;

/** Main Lumenar menu: sidebar with categories, module cards with settings. */
public class LumenarScreen extends Screen {
    private static final int GAP = 10;
    private static final int SIDE_W = 128;

    private enum Kind { CLOSE, CATEGORY, TOGGLE, BOOL, SLIDER, CHOICE, SWATCH }

    private static final class Hit {
        final Kind kind;
        final int x, y, w, h;
        final boolean clipped;
        String name;
        Modules.Mod mod;
        Modules.Setting setting;
        int index;

        Hit(Kind kind, int x, int y, int w, int h, boolean clipped) {
            this.kind = kind;
            this.x = x;
            this.y = y;
            this.w = w;
            this.h = h;
            this.clipped = clipped;
        }
    }

    private static final class Card {
        Modules.Mod m;
        int x, y, w, h;
    }

    private final List<Hit> hits = new ArrayList<>();
    private final List<Card> cards = new ArrayList<>();

    private String category = "All";
    private String query = "";
    private TextFieldWidget search;
    private float scroll, targetScroll;
    private int contentH;
    private Modules.Setting dragging;
    private int dragX, dragW;

    private int px, py, pw, ph;
    private int cx, cy, cw, chh;

    public LumenarScreen() {
        super(Text.literal("Lumenar"));
    }

    @Override
    protected void init() {
        pw = Math.min(width - 16, 780);
        ph = Math.min(height - 16, 440);
        px = (width - pw) / 2;
        py = (height - ph) / 2;
        cx = px + SIDE_W + 14;
        cw = pw - SIDE_W - 14 - 12;
        cy = py + 48;
        chh = ph - 48 - 12;

        search = new TextFieldWidget(textRenderer, cx + 14, py + 19, cw - 40 - 24, 10, Text.literal(""));
        search.setDrawsBackground(false);
        search.setChangedListener(s -> {
            query = s.toLowerCase(Locale.ROOT);
            scroll = 0;
            targetScroll = 0;
        });
        addDrawableChild(search);
    }

    // ------------------------------------------------------------ layout

    private final java.util.Map<String, List<String>> wrapCache = new java.util.HashMap<>();

    private List<String> wrap(String text, int maxW) {
        String key = maxW + "|" + text;
        List<String> cached = wrapCache.get(key);
        if (cached == null) {
            cached = wrapRaw(text, maxW);
            wrapCache.put(key, cached);
        }
        return cached;
    }

    private List<String> wrapRaw(String text, int maxW) {
        List<String> out = new ArrayList<>();
        StringBuilder cur = new StringBuilder();
        for (String word : text.split(" ")) {
            String test = cur.length() == 0 ? word : cur + " " + word;
            if (textRenderer.getWidth(test) > maxW && cur.length() > 0) {
                out.add(cur.toString());
                cur = new StringBuilder(word);
            } else {
                cur = new StringBuilder(test);
            }
        }
        if (cur.length() > 0) out.add(cur.toString());
        return out;
    }

    private List<Modules.Mod> filtered() {
        List<Modules.Mod> out = new ArrayList<>();
        for (Modules.Mod m : Modules.ALL) {
            if (!category.equals("All") && !m.category.equals(category)) continue;
            if (!query.isEmpty() && !m.name.toLowerCase(Locale.ROOT).contains(query)
                    && !m.desc.toLowerCase(Locale.ROOT).contains(query)) continue;
            out.add(m);
        }
        return out;
    }

    private int cardHeight(Modules.Mod m, int w) {
        int h = 32;
        h += wrap(m.desc, w - 24).size() * 10 + 6;
        for (Modules.Setting s : m.settings) {
            switch (s.type) {
                case BOOL:
                    h += 20;
                    break;
                case SLIDER:
                    h += 28;
                    break;
                default:
                    h += 38;
            }
        }
        return h + 8;
    }

    private void layout() {
        cards.clear();
        int cols = Math.max(1, Math.min(3, (cw + GAP) / (180 + GAP)));
        int colW = (cw - GAP * (cols - 1)) / cols;
        int[] heights = new int[cols];
        for (Modules.Mod m : filtered()) {
            int col = 0;
            for (int i = 1; i < cols; i++) if (heights[i] < heights[col]) col = i;
            Card c = new Card();
            c.m = m;
            c.w = colW;
            c.x = cx + col * (colW + GAP);
            c.y = heights[col];
            c.h = cardHeight(m, colW);
            heights[col] += c.h + GAP;
            cards.add(c);
        }
        contentH = 0;
        for (int hh : heights) contentH = Math.max(contentH, hh);
    }

    private float maxScroll() {
        return Math.max(0, contentH - chh);
    }

    // ------------------------------------------------------------ drawing

    @Override
    public void renderBackground(DrawContext ctx, int mx, int my, float delta) {
        super.renderBackground(ctx, mx, my, delta);
        Modules.sync();
        hits.clear();
        layout();
        targetScroll = Math.max(0, Math.min(maxScroll(), targetScroll));
        scroll += (targetScroll - scroll) * 0.25f;

        float t = Aurora.time();
        int accent = Aurora.at(t, 255);

        ctx.fill(0, 0, width, height, 0x80050810);
        Draw.orbs(ctx, width, height);
        Draw.aurora(ctx, width, height, 0.5f, 6);

        // glass panel + glass sidebar
        Draw.glass(ctx, px, py, pw, ph, 12, 0xA8, true);
        Draw.glass(ctx, px + 8, py + 8, SIDE_W - 2, ph - 16, 9, 0x70, false);
        Draw.rrect(ctx, px + 18, py + 18, 4, 4, 2, accent);
        Draw.gradientText(ctx, textRenderer, "Lumenar", px + 28, py + 17, 0f, false);
        ctx.drawText(textRenderer, "Client Categories", px + 18, py + 40, Ui.DIM, false);

        String[] cats = new String[Modules.CATEGORIES.length + 1];
        cats[0] = "All";
        System.arraycopy(Modules.CATEGORIES, 0, cats, 1, Modules.CATEGORIES.length);
        int iy = py + 56;
        for (String cat : cats) {
            int ix = px + 14, iw = SIDE_W - 14, ih = 24;
            boolean sel = cat.equals(category);
            boolean hov = mx >= ix && mx < ix + iw && my >= iy && my < iy + ih;
            if (sel) Draw.rrect(ctx, ix, iy, iw, ih, 6, 0x30FFFFFF);
            else if (hov) Draw.rrect(ctx, ix, iy, iw, ih, 6, 0x18FFFFFF);
            Draw.icon(ctx, Draw.iconId(cat), ix + 8, iy + 8, sel ? accent : Ui.DIM);
            ctx.drawText(textRenderer, cat, ix + 24, iy + 8, sel ? Ui.TEXT : Ui.DIM, false);

            int count = 0;
            for (Modules.Mod m : Modules.ALL) if (cat.equals("All") || m.category.equals(cat)) count++;
            String cs = String.valueOf(count);
            int bw = textRenderer.getWidth(cs) + 10;
            Draw.rrect(ctx, ix + iw - bw - 5, iy + 5, bw, 14, 7, sel ? accent : 0x40FFFFFF);
            ctx.drawText(textRenderer, cs, ix + iw - bw, iy + 8, sel ? 0xFF0B0E17 : Ui.DIM, false);

            Hit h = new Hit(Kind.CATEGORY, ix, iy, iw, ih, false);
            h.name = cat;
            hits.add(h);
            iy += 27;
        }
        ctx.drawText(textRenderer, "Esc - close", px + 18, py + ph - 22, Ui.DIM, false);

        // top bar
        int barW = cw - 34;
        Draw.glass(ctx, cx, py + 10, barW, 26, 8, 0x58, false);
        if (query.isEmpty() && !search.isFocused()) {
            ctx.drawText(textRenderer, "Search modules...", cx + 14, py + 19, Ui.DIM, false);
        }
        int closeX = cx + cw - 28, closeY = py + 10;
        boolean closeHov = mx >= closeX && mx < closeX + 28 && my >= closeY && my < closeY + 26;
        Draw.glass(ctx, closeX, closeY, 28, 26, 8, closeHov ? 0x90 : 0x58, false);
        ctx.drawText(textRenderer, "x", closeX + 12, closeY + 9, Ui.TEXT, false);
        hits.add(new Hit(Kind.CLOSE, closeX, closeY, 28, 26, false));

        // cards
        ctx.enableScissor(cx, cy, cx + cw + 4, cy + chh);
        for (Card c : cards) {
            int y = cy + c.y - (int) scroll;
            if (y + c.h < cy || y > cy + chh) continue;
            drawCard(ctx, c, y, t, mx, my);
        }
        ctx.disableScissor();

        if (maxScroll() > 0) {
            int thumbH = Math.max(20, (int) (chh * (chh / (float) contentH)));
            int thumbY = cy + (int) ((chh - thumbH) * (scroll / maxScroll()));
            Draw.rrect(ctx, cx + cw + 5, thumbY, 3, thumbH, 1, Aurora.at(t, 0xAA));
        }
    }

    private void drawCard(DrawContext ctx, Card c, int y, float t, int mx, int my) {
        Modules.Mod m = c.m;
        int x = c.x, w = c.w;
        int accent = Aurora.at(t, 255);
        m.anim += ((m.enabled ? 1f : 0f) - m.anim) * 0.25f;

        Draw.glass(ctx, x, y, w, c.h, 8, m.enabled ? 0x70 : 0x58, false);
        if (m.enabled) Draw.hLine(ctx, x + 8, y, w - 16, 1);

        Draw.icon(ctx, Draw.iconId(m.category), x + 12, y + 11, m.enabled ? accent : Ui.DIM);
        ctx.drawText(textRenderer, m.name, x + 28, y + 12, Ui.TEXT, false);

        if (!m.name.equals("Interface")) {
            int tw = 28, th = 14;
            int tx = x + w - tw - 12, ty = y + 9;
            Draw.rrect(ctx, tx, ty, tw, th, 7, Aurora.mix(0x55FFFFFF, accent, m.anim));
            int kx = tx + 2 + (int) (m.anim * (tw - th));
            Draw.rrect(ctx, kx, ty + 2, th - 4, th - 4, 5, 0xFFFFFFFF);
            Hit h = new Hit(Kind.TOGGLE, tx - 4, ty - 4, tw + 8, th + 8, true);
            h.mod = m;
            hits.add(h);
        }

        int yy = y + 32;
        for (String line : wrap(m.desc, w - 24)) {
            ctx.drawText(textRenderer, line, x + 12, yy, Ui.DIM, false);
            yy += 10;
        }
        yy += 6;

        for (Modules.Setting s : m.settings) {
            switch (s.type) {
                case BOOL: {
                    ctx.drawText(textRenderer, s.name, x + 12, yy + 4, Ui.TEXT, false);
                    int bx = x + w - 26, by = yy + 2;
                    Draw.rrect(ctx, bx, by, 14, 14, 4, s.asBool() ? accent : 0x44FFFFFF);
                    if (s.asBool()) Draw.rrect(ctx, bx + 4, by + 4, 6, 6, 2, 0xFF0B0E17);
                    Hit h = new Hit(Kind.BOOL, x + 6, yy, w - 12, 18, true);
                    h.setting = s;
                    hits.add(h);
                    yy += 20;
                    break;
                }
                case SLIDER: {
                    ctx.drawText(textRenderer, s.name, x + 12, yy + 3, Ui.TEXT, false);
                    String val = s.display();
                    int vw = textRenderer.getWidth(val) + 10;
                    Draw.rrect(ctx, x + w - 12 - vw, yy, vw, 14, 7, 0x40FFFFFF);
                    ctx.drawText(textRenderer, val, x + w - 12 - vw + 5, yy + 3, Ui.TEXT, false);
                    int tx = x + 12, tw = w - 24, ty = yy + 19;
                    float frac = (s.value - s.min) / Math.max(0.0001f, s.max - s.min);
                    Draw.rrect(ctx, tx, ty, tw, 4, 2, 0x44FFFFFF);
                    Draw.rrect(ctx, tx, ty, Math.max(4, (int) (tw * frac)), 4, 2, accent);
                    Draw.rrect(ctx, tx + (int) (tw * frac) - 4, ty - 2, 8, 8, 4, 0xFFFFFFFF);
                    Hit h = new Hit(Kind.SLIDER, tx - 4, ty - 6, tw + 8, 16, true);
                    h.setting = s;
                    hits.add(h);
                    yy += 28;
                    break;
                }
                case CHOICE: {
                    ctx.drawText(textRenderer, s.name, x + 12, yy + 2, Ui.TEXT, false);
                    int n = s.options.length;
                    int bx = x + 12, bw = w - 24, by = yy + 15, bh = 18;
                    Draw.rrect(ctx, bx, by, bw, bh, 5, 0x40000000);
                    int segW = bw / n;
                    for (int i = 0; i < n; i++) {
                        int sx = bx + i * segW;
                        boolean sel = Math.round(s.value) == i;
                        if (sel) Draw.rrect(ctx, sx + 1, by + 1, segW - 2, bh - 2, 4, 0x40FFFFFF);
                        String label = textRenderer.trimToWidth(s.options[i], segW - 4);
                        int lw = textRenderer.getWidth(label);
                        ctx.drawText(textRenderer, label, sx + (segW - lw) / 2, by + 5,
                                sel ? accent : Ui.DIM, false);
                        Hit h = new Hit(Kind.CHOICE, sx, by, segW, bh, true);
                        h.setting = s;
                        h.index = i;
                        hits.add(h);
                    }
                    yy += 38;
                    break;
                }
                default: { // SWATCH
                    ctx.drawText(textRenderer, s.name, x + 12, yy + 2, Ui.TEXT, false);
                    String cur = s.display();
                    ctx.drawText(textRenderer, cur, x + w - 12 - textRenderer.getWidth(cur), yy + 2, Ui.DIM, false);
                    for (int i = 0; i < s.options.length; i++) {
                        int sx = x + 14 + i * 22, sy = yy + 17;
                        boolean sel = Math.round(s.value) == i;
                        if (sel) Draw.rrect(ctx, sx - 2, sy - 2, 18, 18, 6, 0xFFFFFFFF);
                        if (i == 0) {
                            for (int k = 0; k < 14; k++) {
                                int col = 0xFF000000 | Aurora.PALETTE[Math.min(4, k * 5 / 14)];
                                ctx.fill(sx + k, sy, sx + k + 1, sy + 14, col);
                            }
                        } else {
                            Draw.rrect(ctx, sx, sy, 14, 14, 5, 0xFF000000 | Aurora.PALETTE[i - 1]);
                        }
                        Hit h = new Hit(Kind.SWATCH, sx - 2, sy - 2, 18, 18, true);
                        h.setting = s;
                        h.index = i;
                        hits.add(h);
                    }
                    yy += 38;
                    break;
                }
            }
        }
    }

    // ------------------------------------------------------------ input

    private void setSlider(double mx) {
        if (dragging == null) return;
        double tt = Math.max(0, Math.min(1, (mx - dragX) / Math.max(1, dragW)));
        double v = dragging.min + tt * (dragging.max - dragging.min);
        if (dragging.step > 0) v = Math.round(v / dragging.step) * dragging.step;
        dragging.value = (float) Math.max(dragging.min, Math.min(dragging.max, v));
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        if (click.button() == 0) {
            double mx = click.x(), my = click.y();
            for (int i = hits.size() - 1; i >= 0; i--) {
                Hit h = hits.get(i);
                if (mx >= h.x && mx < h.x + h.w && my >= h.y && my < h.y + h.h) {
                    if (h.clipped && (my < cy || my >= cy + chh)) continue;
                    switch (h.kind) {
                        case CLOSE:
                            close();
                            break;
                        case CATEGORY:
                            category = h.name;
                            scroll = 0;
                            targetScroll = 0;
                            break;
                        case TOGGLE:
                            h.mod.enabled = !h.mod.enabled;
                            break;
                        case BOOL:
                            h.setting.value = h.setting.asBool() ? 0 : 1;
                            break;
                        case SLIDER:
                            dragging = h.setting;
                            dragX = h.x + 4;
                            dragW = h.w - 8;
                            setSlider(mx);
                            break;
                        default: // CHOICE, SWATCH
                            h.setting.value = h.index;
                            Modules.sync();
                            break;
                    }
                    return true;
                }
            }
        }
        return super.mouseClicked(click, doubled);
    }

    @Override
    public boolean mouseDragged(Click click, double offsetX, double offsetY) {
        if (dragging != null) {
            setSlider(click.x());
            return true;
        }
        return super.mouseDragged(click, offsetX, offsetY);
    }

    @Override
    public boolean mouseReleased(Click click) {
        if (dragging != null) {
            dragging = null;
            return true;
        }
        return super.mouseReleased(click);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        targetScroll = (float) Math.max(0, Math.min(maxScroll(), targetScroll - verticalAmount * 30));
        return true;
    }

    @Override
    public void removed() {
        Modules.save();
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
