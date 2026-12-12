package dev.lumenar.gui;

import dev.lumenar.module.Modules;
import dev.lumenar.render.Aurora;
import dev.lumenar.render.Draw;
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
    private static final int GAP = 8;
    private static final int SIDE_W = 122;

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

    private int px, py, pw, ph;   // panel
    private int cx, cy, cw, chh;  // content area

    public LumenarScreen() {
        super(Text.literal("Lumenar"));
    }

    @Override
    protected void init() {
        pw = Math.min(width - 20, 740);
        ph = Math.min(height - 20, 420);
        px = (width - pw) / 2;
        py = (height - ph) / 2;
        cx = px + SIDE_W + 8;
        cw = pw - SIDE_W - 16;
        cy = py + 42;
        chh = ph - 42 - 10;

        search = new TextFieldWidget(textRenderer, cx + 10, py + 14, cw - 34 - 20, 10, Text.literal(""));
        search.setDrawsBackground(false);
        search.setChangedListener(s -> {
            query = s.toLowerCase(Locale.ROOT);
            scroll = 0;
            targetScroll = 0;
        });
        addDrawableChild(search);
    }

    // ------------------------------------------------------------ layout

    private List<String> wrap(String text, int maxW) {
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
        int h = 26;
        h += wrap(m.desc, w - 20).size() * 10 + 4;
        for (Modules.Setting s : m.settings) {
            switch (s.type) {
                case BOOL:
                    h += 18;
                    break;
                case SLIDER:
                    h += 26;
                    break;
                default:
                    h += 34;
            }
        }
        return h + 6;
    }

    private void layout() {
        cards.clear();
        int cols = Math.max(1, Math.min(3, (cw + GAP) / (170 + GAP)));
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

        ctx.fill(0, 0, width, height, 0x80060A14);
        Draw.curtains(ctx, width, height);

        // panel
        Draw.rrect(ctx, px - 1, py - 1, pw + 2, ph + 2, 9, Aurora.at(t, 0x55));
        Draw.rrect(ctx, px, py, pw, ph, 8, 0xF00A0F1E);

        // sidebar
        Draw.rrect(ctx, px + 6, py + 6, SIDE_W - 4, ph - 12, 6, 0xCC0E1526);
        Draw.gradientText(ctx, textRenderer, "Lumenar", px + 16, py + 16, 0f);
        ctx.drawText(textRenderer, "aurora client", px + 16, py + 28, Aurora.TEXT_DIM, true);
        ctx.drawText(textRenderer, "Categories", px + 16, py + 48, Aurora.TEXT_DIM, true);

        String[] cats = new String[Modules.CATEGORIES.length + 1];
        cats[0] = "All";
        System.arraycopy(Modules.CATEGORIES, 0, cats, 1, Modules.CATEGORIES.length);
        int iy = py + 62;
        for (String cat : cats) {
            int ix = px + 10, iw = SIDE_W - 12, ih = 20;
            boolean sel = cat.equals(category);
            boolean hov = mx >= ix && mx < ix + iw && my >= iy && my < iy + ih;
            if (sel) Draw.rrect(ctx, ix, iy, iw, ih, 5, 0xFF1A2540);
            else if (hov) Draw.rrect(ctx, ix, iy, iw, ih, 5, 0xFF141D33);
            if (sel) ctx.fillGradient(ix, iy + 3, ix + 2, iy + ih - 3, accent, Aurora.at(t + 0.3f, 255));
            ctx.drawText(textRenderer, cat, ix + 10, iy + 6, sel ? Aurora.TEXT : Aurora.TEXT_DIM, true);

            int count = 0;
            for (Modules.Mod m : Modules.ALL) if (cat.equals("All") || m.category.equals(cat)) count++;
            String cs = String.valueOf(count);
            int bw = textRenderer.getWidth(cs) + 8;
            Draw.rrect(ctx, ix + iw - bw - 4, iy + 4, bw, 12, 5, sel ? accent : 0xFF1E2842);
            ctx.drawText(textRenderer, cs, ix + iw - bw, iy + 6, sel ? 0xFF0B1020 : Aurora.TEXT_DIM, false);

            Hit h = new Hit(Kind.CATEGORY, ix, iy, iw, ih, false);
            h.name = cat;
            hits.add(h);
            iy += 24;
        }
        ctx.drawText(textRenderer, "Esc - close", px + 16, py + ph - 20, Aurora.TEXT_DIM, true);

        // top bar
        int barW = cw - 34;
        Draw.rrect(ctx, cx, py + 8, barW, 22, 6, 0xCC0E1526);
        if (query.isEmpty() && !search.isFocused()) {
            ctx.drawText(textRenderer, "Search modules...", cx + 10, py + 14, Aurora.TEXT_DIM, true);
        }
        int closeX = cx + cw - 26, closeY = py + 8;
        boolean closeHov = mx >= closeX && mx < closeX + 22 && my >= closeY && my < closeY + 22;
        Draw.rrect(ctx, closeX, closeY, 22, 22, 6, closeHov ? 0xFF3A2030 : 0xCC0E1526);
        ctx.drawText(textRenderer, "x", closeX + 8, closeY + 7, Aurora.TEXT, true);
        hits.add(new Hit(Kind.CLOSE, closeX, closeY, 22, 22, false));

        // cards
        ctx.enableScissor(cx, cy, cx + cw, cy + chh);
        for (Card c : cards) {
            int y = cy + c.y - (int) scroll;
            if (y + c.h < cy || y > cy + chh) continue;
            drawCard(ctx, c, y, t);
        }
        ctx.disableScissor();

        // scrollbar
        if (maxScroll() > 0) {
            int trackH = chh;
            int thumbH = Math.max(20, (int) (trackH * (chh / (float) contentH)));
            int thumbY = cy + (int) ((trackH - thumbH) * (scroll / maxScroll()));
            Draw.rrect(ctx, cx + cw + 1, thumbY, 3, thumbH, 1, Aurora.at(t, 0xAA));
        }
    }

    private void drawCard(DrawContext ctx, Card c, int y, float t) {
        Modules.Mod m = c.m;
        int x = c.x, w = c.w;
        int accent = Aurora.at(t, 255);
        m.anim += ((m.enabled ? 1f : 0f) - m.anim) * 0.25f;

        Draw.rrect(ctx, x, y, w, c.h, 6, 0xDD101828);
        if (m.enabled) Draw.hLine(ctx, x + 6, y, w - 12, 1);

        ctx.drawText(textRenderer, m.name, x + 10, y + 9, Aurora.TEXT, true);

        if (!m.name.equals("Interface")) {
            int tx = x + w - 36, ty = y + 8, tw = 26, th = 12;
            Draw.rrect(ctx, tx, ty, tw, th, 6, Aurora.mix(0xFF2A3350, accent, m.anim));
            int kx = tx + 1 + (int) (m.anim * (tw - th));
            Draw.rrect(ctx, kx, ty + 1, th - 2, th - 2, 5, 0xFFFFFFFF);
            Hit h = new Hit(Kind.TOGGLE, tx - 4, ty - 4, tw + 8, th + 8, true);
            h.mod = m;
            hits.add(h);
        }

        int yy = y + 26;
        for (String line : wrap(m.desc, w - 20)) {
            ctx.drawText(textRenderer, line, x + 10, yy, Aurora.TEXT_DIM, true);
            yy += 10;
        }
        yy += 4;

        for (Modules.Setting s : m.settings) {
            switch (s.type) {
                case BOOL: {
                    ctx.drawText(textRenderer, s.name, x + 10, yy + 3, Aurora.TEXT, true);
                    int bx = x + w - 22, by = yy + 1;
                    Draw.rrect(ctx, bx, by, 12, 12, 3, s.asBool() ? accent : 0xFF2A3350);
                    if (s.asBool()) Draw.rrect(ctx, bx + 3, by + 3, 6, 6, 2, 0xFF0B1020);
                    Hit h = new Hit(Kind.BOOL, x + 6, yy - 1, w - 12, 16, true);
                    h.setting = s;
                    hits.add(h);
                    yy += 18;
                    break;
                }
                case SLIDER: {
                    ctx.drawText(textRenderer, s.name, x + 10, yy + 2, Aurora.TEXT, true);
                    String val = s.display();
                    ctx.drawText(textRenderer, val, x + w - 10 - textRenderer.getWidth(val), yy + 2, Aurora.TEXT_DIM, true);
                    int tx = x + 10, tw = w - 20, ty = yy + 15;
                    float frac = (s.value - s.min) / Math.max(0.0001f, s.max - s.min);
                    Draw.rrect(ctx, tx, ty, tw, 4, 2, 0xFF2A3350);
                    Draw.rrect(ctx, tx, ty, Math.max(4, (int) (tw * frac)), 4, 2, accent);
                    Draw.rrect(ctx, tx + (int) (tw * frac) - 3, ty - 2, 6, 8, 3, 0xFFFFFFFF);
                    Hit h = new Hit(Kind.SLIDER, tx - 3, ty - 5, tw + 6, 14, true);
                    h.setting = s;
                    hits.add(h);
                    yy += 26;
                    break;
                }
                case CHOICE: {
                    ctx.drawText(textRenderer, s.name, x + 10, yy + 2, Aurora.TEXT, true);
                    int n = s.options.length;
                    int bx = x + 10, bw = w - 20, by = yy + 14, bh = 16;
                    Draw.rrect(ctx, bx, by, bw, bh, 4, 0xFF18223A);
                    int segW = bw / n;
                    for (int i = 0; i < n; i++) {
                        int sx = bx + i * segW;
                        boolean sel = Math.round(s.value) == i;
                        if (sel) Draw.rrect(ctx, sx + 1, by + 1, segW - 2, bh - 2, 3, Aurora.mix(0xFF18223A, accent, 0.45f));
                        String label = textRenderer.trimToWidth(s.options[i], segW - 4);
                        int lw = textRenderer.getWidth(label);
                        ctx.drawText(textRenderer, label, sx + (segW - lw) / 2, by + 4,
                                sel ? Aurora.TEXT : Aurora.TEXT_DIM, true);
                        Hit h = new Hit(Kind.CHOICE, sx, by, segW, bh, true);
                        h.setting = s;
                        h.index = i;
                        hits.add(h);
                    }
                    yy += 34;
                    break;
                }
                default: { // SWATCH
                    ctx.drawText(textRenderer, s.name + ": " + s.display(), x + 10, yy + 2, Aurora.TEXT, true);
                    for (int i = 0; i < s.options.length; i++) {
                        int sx = x + 12 + i * 20, sy = yy + 15;
                        boolean sel = Math.round(s.value) == i;
                        if (sel) Draw.rrect(ctx, sx - 2, sy - 2, 18, 18, 5, 0xFFFFFFFF);
                        if (i == 0) {
                            for (int k = 0; k < 14; k++) {
                                int col = 0xFF000000 | Aurora.PALETTE[Math.min(4, k * 5 / 14)];
                                ctx.fill(sx + k, sy, sx + k + 1, sy + 14, col);
                            }
                        } else {
                            Draw.rrect(ctx, sx, sy, 14, 14, 4, 0xFF000000 | Aurora.PALETTE[i - 1]);
                        }
                        Hit h = new Hit(Kind.SWATCH, sx - 2, sy - 2, 18, 18, true);
                        h.setting = s;
                        h.index = i;
                        hits.add(h);
                    }
                    yy += 34;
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
                            dragX = h.x + 3;
                            dragW = h.w - 6;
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
