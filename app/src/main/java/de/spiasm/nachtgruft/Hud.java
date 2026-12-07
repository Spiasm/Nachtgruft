package de.spiasm.nachtgruft;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;

import java.util.ArrayList;
import java.util.Locale;
import java.util.Random;

/** Alles, was über dem Spiel liegt: Kugeln, Knöpfe, Tasche, Händlerin, Menüs, Titelbild. */
public class Hud {
    public interface Host {
        void save();

        void newGame(boolean female);

        void quit();

        void continueGame();

        boolean hasSave();

        void volumes(int fx, int amb);

        void click();
    }

    // Knöpfe
    static final int B_BLOCK = 0, B_BAG = 1, B_CHAR = 2, B_MAP = 3, B_MENU = 4, B_HP = 5, B_MP = 6, B_WHIRL = 7, B_SHOUT = 8,
            B_PORTAL = 9, B_EQUIP = 10, B_BAGITEM = 11, B_SHOPITEM = 12, B_BUYHP = 13, B_BUYMP = 14, B_STAT = 15,
            B_DET_WEAR = 16, B_DET_DROP = 17, B_DET_SELL = 18, B_DET_BUY = 19, B_DET_UNWEAR = 20, B_DET_CLOSE = 21,
            B_WP = 22, B_WP_CANCEL = 23, B_RESUME = 24, B_FXM = 25, B_FXP = 26, B_AMBM = 27, B_AMBP = 28, B_NEW = 29,
            B_NEW_YES = 30, B_NEW_NO = 31, B_T_CONT = 32, B_T_NEW = 33, B_RESPAWN = 34, B_CLOSE = 35, B_HELP = 36,
            B_ZOOMM = 37, B_ZOOMP = 38, B_HELP_CLOSE = 39, B_SHOP_CLOSE = 40,
            B_PICK_M = 41, B_PICK_F = 42, B_QUIT = 43, B_PICK_BACK = 44;

    static class Btn {
        RectF r;
        int id, arg;
    }

    private final ArrayList<Btn> btns = new ArrayList<>();
    private int btnCount;

    public Game g;
    private final Renderer ren;
    private final Host host;
    public int W, H;
    private float u;

    public boolean title = true;
    public boolean invOpen, charOpen, shopOpen, menuOpen, confirmNew, helpOpen, chooseHero;
    public int mapMode = 1;
    // Detailansicht: Quelle 0 = Tasche, 1 = angelegt, 2 = Händler
    private int detSrc = -1, detIdx = -1;
    public int fxVol = 8, ambVol = 5;
    private float titleT;

    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint ps = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint tp = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rf = new RectF();
    private final Path path = new Path();
    private final Typeface serif = Typeface.create(Typeface.SERIF, Typeface.BOLD);
    private final Typeface sans = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL);

    static final int GOLD = 0xFFC8A060, BG = 0xF0140F0C, BORDER = 0xFF6A5030, TEXT = 0xFFE0D4B8, DIM = 0xFF9A8E78;

    public Hud(Renderer ren, Host host) {
        this.ren = ren;
        this.host = host;
        ps.setStyle(Paint.Style.STROKE);
    }

    public boolean modal() {
        return title || menuOpen || confirmNew || helpOpen || chooseHero || (g != null && (g.request == Game.REQ_WAYPOINT || g.dead));
    }

    /** Große Fenster offen: Spiel steht still, der Held reagiert nicht. */
    public boolean bigWindow() {
        return invOpen || charOpen || shopOpen || mapMode == 2;
    }

    public boolean panelsOpen() {
        return invOpen || charOpen || shopOpen;
    }

    public void closeAll() {
        invOpen = charOpen = shopOpen = menuOpen = confirmNew = helpOpen = chooseHero = false;
        detSrc = -1;
    }

    // =====================================================================
    // Zeichnen
    // =====================================================================

    public void draw(Canvas c, float t, float dt) {
        W = c.getWidth();
        H = c.getHeight();
        u = H / 100f;
        btnCount = 0;
        if (title || g == null) {
            drawTitle(c, t, dt);
            return;
        }
        if (g.request == Game.REQ_SHOP) {
            g.request = Game.REQ_NONE;
            shopOpen = true;
            invOpen = true;
            charOpen = false;
            g.stopHero();
        }
        if (shopOpen && (g.depth != 0 || Game.dist(g.hero.x, g.hero.y, g.level.npcX + 0.5f, g.level.npcY + 0.5f) > 3.5f)) {
            shopOpen = false;
            if (detSrc == 2) detSrc = -1;
        }
        drawTopInfo(c, t);
        drawBar(c, t);
        if (mapMode == 2) ren.drawMap(c, g, W / 2f, H / 2f, H * 0.9f, true, dt);
        else if (mapMode == 1 && !invOpen) ren.drawMap(c, g, W - 17 * u, 27 * u, 22 * u, false, dt);
        drawMessages(c, t);
        if (charOpen) drawChar(c);
        if (shopOpen) drawShop(c);
        if (invOpen) drawInv(c);
        if (detSrc >= 0) drawDetail(c);
        if (g.request == Game.REQ_WAYPOINT) drawWaypoint(c);
        if (g.dead && g.deadT > 1.2f) drawDeath(c, t);
        if (menuOpen) drawMenu(c);
        if (confirmNew) drawConfirm(c);
        if (helpOpen) drawHelp(c);
        if (chooseHero) drawChoose(c, t);
    }

    private void btn(RectF r, int id, int arg) {
        Btn b;
        if (btnCount < btns.size()) b = btns.get(btnCount);
        else {
            b = new Btn();
            b.r = new RectF();
            btns.add(b);
        }
        b.r.set(r);
        b.id = id;
        b.arg = arg;
        btnCount++;
    }

    private void text(Canvas c, String s, float x, float y, float size, int col, Paint.Align al, boolean bold) {
        tp.setTypeface(bold ? serif : sans);
        tp.setTextSize(size);
        tp.setTextAlign(al);
        tp.setColor(0xC0000000);
        c.drawText(s, x + size * 0.07f, y + size * 0.07f, tp);
        tp.setColor(col);
        c.drawText(s, x, y, tp);
    }

    private float tw(String s, float size, boolean bold) {
        tp.setTypeface(bold ? serif : sans);
        tp.setTextSize(size);
        return tp.measureText(s);
    }

    private void panel(Canvas c, RectF r) {
        p.setColor(0xFFFFFFFF);
        p.setShader(new LinearGradient(0, r.top, 0, r.bottom, 0xFF201812, 0xFF0C0806, Shader.TileMode.CLAMP));
        c.drawRoundRect(r, 1.5f * u, 1.5f * u, p);
        p.setShader(null);
        ps.setStrokeWidth(0.45f * u);
        ps.setColor(BORDER);
        c.drawRoundRect(r, 1.5f * u, 1.5f * u, ps);
        ps.setStrokeWidth(0.15f * u);
        ps.setColor(0x60C8A060);
        rf.set(r.left + 0.8f * u, r.top + 0.8f * u, r.right - 0.8f * u, r.bottom - 0.8f * u);
        c.drawRoundRect(rf, u, u, ps);
        btn(r, B_BLOCK, 0);
    }

    private void button(Canvas c, RectF r, String label, int id, int arg, boolean enabled) {
        p.setColor(0xFFFFFFFF);
        p.setShader(new LinearGradient(0, r.top, 0, r.bottom, enabled ? 0xFF3A2A1C : 0xFF221C16, enabled ? 0xFF1C140E : 0xFF14100C, Shader.TileMode.CLAMP));
        c.drawRoundRect(r, u, u, p);
        p.setShader(null);
        ps.setStrokeWidth(0.3f * u);
        ps.setColor(enabled ? 0xFF8A6A3A : 0xFF4A3A2A);
        c.drawRoundRect(r, u, u, ps);
        float size = Math.min(r.height() * 0.45f, 4.2f * u);
        while (tw(label, size, true) > r.width() * 0.9f && size > 2 * u) size *= 0.92f;
        text(c, label, r.centerX(), r.centerY() + size * 0.36f, size, enabled ? TEXT : 0xFF6A6050, Paint.Align.CENTER, true);
        if (enabled) btn(r, id, arg);
    }

    // ---------- obere Anzeige ----------

    private void drawTopInfo(Canvas c, float t) {
        String where = g.depth == 0 ? "Rabenfurt" : (g.depth <= 5 ? "Die Gruft" : g.depth <= 10 ? "Die Katakomben" : "Das Blutgewölbe") + " – Ebene " + g.depth;
        text(c, where, 2 * u, 5 * u, 3.6f * u, 0xFFD8C090, Paint.Align.LEFT, true);
        text(c, "Stufe " + g.hero.level + " " + g.hero.name, 2 * u, 9.5f * u, 2.8f * u, DIM, Paint.Align.LEFT, false);
        // Knöpfe oben rechts
        float s = 10 * u, y = 1.5f * u;
        String[] names = {"☰", "Karte", "Held", "Tasche"};
        int[] ids = {B_MENU, B_MAP, B_CHAR, B_BAG};
        for (int i = 0; i < 4; i++) {
            float x = W - (i + 1) * (s + 1.2f * u) - 0.5f * u;
            rf.set(x, y, x + s, y + s);
            p.setColor(0xC0140F0C);
            c.drawRoundRect(rf, u, u, p);
            boolean on = (ids[i] == B_BAG && invOpen) || (ids[i] == B_CHAR && charOpen) || (ids[i] == B_MAP && mapMode > 0);
            ps.setStrokeWidth(0.3f * u);
            ps.setColor(on ? 0xFFE0B060 : BORDER);
            c.drawRoundRect(rf, u, u, ps);
            RectF box = new RectF(rf);
            drawTopIcon(c, ids[i], box.centerX(), box.centerY(), s);
            rf.set(box);
            text(c, names[i].equals("☰") ? "Menü" : names[i], rf.centerX(), rf.bottom + 2.8f * u, 2.2f * u, DIM, Paint.Align.CENTER, false);
            if (ids[i] == B_CHAR && g.hero.points > 0) {
                p.setColor(0xFFD03020);
                c.drawCircle(rf.right - u, rf.top + u, 2 * u, p);
                text(c, "+", rf.right - u, rf.top + 2 * u, 3 * u, 0xFFFFFFFF, Paint.Align.CENTER, true);
            }
            RectF hit = new RectF(rf.left - u, rf.top - u, rf.right + u, rf.bottom + 4 * u);
            btn(hit, ids[i], 0);
        }
        // Ziel / Boss
        Monster m = g.hero.target;
        Monster boss = null;
        if (g.bossName != null && g.bossT > 0) for (Monster o : g.level.monsters) if (o.boss && o.alive()) boss = o;
        if (boss != null) bar(c, boss, W / 2f, 4 * u, 46 * u, true);
        else if (m != null && m.alive()) bar(c, m, W / 2f, 4 * u, 34 * u, false);
    }

    private void drawTopIcon(Canvas c, int id, float x, float y, float s) {
        ps.setColor(TEXT);
        ps.setStrokeWidth(0.45f * u);
        p.setColor(TEXT);
        float k = s / 10f;
        switch (id) {
            case B_MENU:
                for (int i = -1; i <= 1; i++) c.drawLine(x - 3 * k, y + i * 2.2f * k, x + 3 * k, y + i * 2.2f * k, ps);
                break;
            case B_MAP:
                path.reset();
                path.moveTo(x - 3.5f * k, y - 2.5f * k);
                path.lineTo(x - 1.2f * k, y - 3.2f * k);
                path.lineTo(x + 1.2f * k, y - 2.5f * k);
                path.lineTo(x + 3.5f * k, y - 3.2f * k);
                path.lineTo(x + 3.5f * k, y + 2.8f * k);
                path.lineTo(x + 1.2f * k, y + 3.5f * k);
                path.lineTo(x - 1.2f * k, y + 2.8f * k);
                path.lineTo(x - 3.5f * k, y + 3.5f * k);
                path.close();
                c.drawPath(path, ps);
                break;
            case B_CHAR:
                c.drawCircle(x, y - 1.8f * k, 1.5f * k, p);
                rf.set(x - 3 * k, y, x + 3 * k, y + 5 * k);
                c.drawArc(rf, 180, 180, true, p);
                break;
            default:
                rf.set(x - 3 * k, y - 1.5f * k, x + 3 * k, y + 3.5f * k);
                c.drawRoundRect(rf, k, k, p);
                rf.set(x - 1.5f * k, y - 3.5f * k, x + 1.5f * k, y - 0.5f * k);
                c.drawArc(rf, 180, 180, false, ps);
                break;
        }
    }

    private void bar(Canvas c, Monster m, float cx, float y, float w, boolean big) {
        float h = big ? 3.4f * u : 2.6f * u;
        rf.set(cx - w / 2, y, cx + w / 2, y + h);
        p.setColor(0xD0100808);
        c.drawRect(rf, p);
        float f = Math.max(0, m.hp / (float) m.maxHp);
        rf.set(cx - w / 2, y, cx - w / 2 + w * f, y + h);
        p.setColor(0xFFFFFFFF);
        p.setShader(new LinearGradient(0, y, 0, y + h, 0xFFB02018, 0xFF601008, Shader.TileMode.CLAMP));
        c.drawRect(rf, p);
        p.setShader(null);
        rf.set(cx - w / 2, y, cx + w / 2, y + h);
        ps.setStrokeWidth(0.25f * u);
        ps.setColor(big ? 0xFFC08030 : BORDER);
        c.drawRect(rf, ps);
        int col = m.boss ? 0xFFFF9030 : m.elite ? 0xFF8AA8FF : TEXT;
        String nm = m.name + (m.undead ? "" : "");
        text(c, nm, cx, y + h * 0.78f, h * 0.8f, col, Paint.Align.CENTER, true);
        if (m.elite || m.boss) text(c, m.boss ? "Wächter der Ebene" : "Elite", cx, y + h + 2.6f * u, 2.2f * u, DIM, Paint.Align.CENTER, false);
    }

    private void drawMessages(Canvas c, float t) {
        float y = 15 * u;
        for (Game.Msg m : g.msgs) {
            float a = m.t < 4.5f ? 1f : Math.max(0, 1f - (m.t - 4.5f) / 1.5f);
            int col = (m.color & 0x00FFFFFF) | ((int) (a * 255) << 24);
            float size = 3f * u;
            float w = tw(m.text, size, true);
            if (w > W * 0.55f) size *= W * 0.55f / w;
            text(c, m.text, W / 2f, y, size, col, Paint.Align.CENTER, true);
            y += size * 1.35f;
        }
    }

    // ---------- untere Leiste ----------

    // Steuerkreuz
    public float padCx, padCy, padR, padDx, padDy;
    public boolean padVisible, padDown;

    public boolean padHit(float x, float y) {
        if (!padVisible) return false;
        float dx = x - padCx, dy = y - padCy;
        return dx * dx + dy * dy <= padR * padR * 1.05f;
    }

    /** Fingerposition auf dem Steuerkreuz -> Richtung (8 Richtungen). */
    public void padTouch(float x, float y) {
        float dx = x - padCx, dy = y - padCy;
        float d = (float) Math.sqrt(dx * dx + dy * dy);
        if (d < padR * 0.15f) {
            padDx = padDy = 0;
            return;
        }
        double a = Math.atan2(dy, dx);
        a = Math.round(a / (Math.PI / 4)) * (Math.PI / 4);
        padDx = (float) Math.cos(a);
        padDy = (float) Math.sin(a);
    }

    private void drawBar(Canvas c, float t) {
        Hero h = g.hero;
        float r = 10.5f * u, mr = 8.5f * u;
        float ly = H - r - 1.5f * u;
        boolean leftFree = !(charOpen || shopOpen);
        if (leftFree) {
            orb(c, r + 1.5f * u, ly, r, h.life / h.maxLife, 0xFFD02018, 0xFF5A0806, (int) Math.ceil(h.life) + "/" + h.maxLife, t);
            orb(c, 2 * r + 3 * u + mr, H - mr - 1.5f * u, mr, h.mana / h.maxMana, 0xFF2848E0, 0xFF0A1450, (int) h.mana + "/" + h.maxMana, t);
        }
        float bx = 2 * r + 2 * mr + 10 * u; // erster Knopf nach den Kugeln
        // Erfahrung
        float x0 = bx - 5 * u, x1 = W - 64 * u;
        if (!(charOpen || shopOpen || invOpen)) {
            float xy = H - 2.2f * u;
            rf.set(x0, xy, x1, xy + 1.2f * u);
            p.setColor(0xC0100C08);
            c.drawRect(rf, p);
            long need = h.xpNeeded() - h.xpPrev(), have = h.xp - h.xpPrev();
            float f = need > 0 ? Math.min(1f, have / (float) need) : 1f;
            rf.set(x0, xy, x0 + (x1 - x0) * f, xy + 1.2f * u);
            p.setColor(0xFFC8A040);
            c.drawRect(rf, p);
        }
        if (leftFree) {
            // Tränke und Portal
            float y = H - 9.5f * u;
            roundBtn(c, bx, y, 6.2f * u, B_HP, "", 0xFF7A1010, t);
            ren.art.potion(c, bx, H - 6 * u, 0.32f * u, true);
            text(c, String.valueOf(h.hpPots), bx + 4.5f * u, H - 4.5f * u, 3.2f * u, 0xFFFFFFFF, Paint.Align.CENTER, true);
            roundBtn(c, bx + 15 * u, y, 6.2f * u, B_MP, "", 0xFF101A7A, t);
            ren.art.potion(c, bx + 15 * u, H - 6 * u, 0.32f * u, false);
            text(c, String.valueOf(h.mpPots), bx + 19.5f * u, H - 4.5f * u, 3.2f * u, 0xFFFFFFFF, Paint.Align.CENTER, true);
            roundBtn(c, bx + 30 * u, y, 6.2f * u, B_PORTAL, "", 0xFF1A2A5A, t);
            portalIcon(c, bx + 30 * u, y, 3.6f * u, t, h.portalT > 0);
            text(c, "Portal", bx + 30 * u, H - 1.2f * u, 2.2f * u, DIM, Paint.Align.CENTER, false);
        }
        padVisible = !invOpen && !g.dead;
        if (!invOpen) {
            // Steuerkreuz rechts unten
            padR = 15 * u;
            padCx = W - padR - 2 * u;
            padCy = H - padR - 2 * u;
            drawPad(c);
            // Fähigkeiten im Bogen um das Steuerkreuz
            // mit großem Abstand zum Steuerkreuz, damit man sie nicht aus Versehen drückt
            float sr = 7f * u;
            float sx1 = padCx - padR - sr - 13 * u, sy1 = padCy + u;
            float sx2 = padCx + u, sy2 = padCy - padR - sr - 13 * u;
            boolean town = g.depth == 0;
            roundBtn(c, sx1, sy1, sr, B_WHIRL, "", town ? 0xFF2A2A2A : 0xFF4A3020, t);
            whirlIcon(c, sx1, sy1, sr * 0.6f, t);
            text(c, "Wirbel", sx1, sy1 + sr + 2.6f * u, 2.2f * u, h.mana >= Game.WHIRL_COST && !town ? TEXT : 0xFF806050, Paint.Align.CENTER, false);
            roundBtn(c, sx2, sy2, sr, B_SHOUT, "", town ? 0xFF2A2A2A : 0xFF4A2A10, t);
            shoutIcon(c, sx2, sy2, sr * 0.6f);
            text(c, "Schrei", sx2, sy2 + sr + 2.6f * u, 2.2f * u, h.mana >= Game.SHOUT_COST && !town ? TEXT : 0xFF806050, Paint.Align.CENTER, false);
            if (h.shoutBuff > 0) {
                ps.setColor(0xFFFFB040);
                ps.setStrokeWidth(0.5f * u);
                rf.set(sx2 - sr, sy2 - sr, sx2 + sr, sy2 + sr);
                c.drawArc(rf, -90, 360 * h.shoutBuff / 10f, false, ps);
            }
        }
    }

    private void drawPad(Canvas c) {
        float R = padR, x = padCx, y = padCy;
        p.setColor(0x70100C08);
        c.drawCircle(x, y, R, p);
        ps.setStrokeWidth(0.35f * u);
        ps.setColor(0xA08A6A3A);
        c.drawCircle(x, y, R, ps);
        float w = R * 0.36f, L = R * 0.86f;
        // Kreuz
        p.setColor(0xD02A2018);
        rf.set(x - w, y - L, x + w, y + L);
        c.drawRoundRect(rf, w * 0.4f, w * 0.4f, p);
        rf.set(x - L, y - w, x + L, y + w);
        c.drawRoundRect(rf, w * 0.4f, w * 0.4f, p);
        ps.setColor(0xFF6A5030);
        ps.setStrokeWidth(0.25f * u);
        rf.set(x - w, y - L, x + w, y + L);
        c.drawRoundRect(rf, w * 0.4f, w * 0.4f, ps);
        rf.set(x - L, y - w, x + L, y + w);
        c.drawRoundRect(rf, w * 0.4f, w * 0.4f, ps);
        // Pfeile
        for (int i = 0; i < 4; i++) {
            double a = i * Math.PI / 2;
            float cx = x + (float) Math.cos(a) * L * 0.62f, cy = y + (float) Math.sin(a) * L * 0.62f;
            boolean on = padDown && (padDx * Math.cos(a) + padDy * Math.sin(a)) > 0.5f;
            p.setColor(on ? 0xFFFFD070 : 0xFFC8B090);
            path.reset();
            float s = w * 0.55f;
            path.moveTo(cx + (float) Math.cos(a) * s, cy + (float) Math.sin(a) * s);
            path.lineTo(cx + (float) Math.cos(a + 2.3) * s, cy + (float) Math.sin(a + 2.3) * s);
            path.lineTo(cx + (float) Math.cos(a - 2.3) * s, cy + (float) Math.sin(a - 2.3) * s);
            path.close();
            c.drawPath(path, p);
        }
        p.setColor(0xFF1A140E);
        c.drawCircle(x, y, w * 0.55f, p);
        if (padDown && (padDx != 0 || padDy != 0)) {
            p.setColor(0x60FFD070);
            c.drawCircle(x + padDx * L * 0.6f, y + padDy * L * 0.6f, w * 0.9f, p);
        }
    }

    private void orb(Canvas c, float x, float y, float r, float f, int col, int dark, String label, float t) {
        f = Math.max(0, Math.min(1, f));
        p.setColor(0xFF0A0606);
        c.drawCircle(x, y, r, p);
        c.save();
        rf.set(x - r, y + r - 2 * r * f, x + r, y + r);
        c.clipRect(rf);
        p.setColor(0xFFFFFFFF);
        p.setShader(new RadialGradient(x - r * 0.3f, y - r * 0.3f, r * 1.3f, col, dark, Shader.TileMode.CLAMP));
        c.drawCircle(x, y, r * 0.97f, p);
        p.setShader(null);
        // Wellen
        p.setColor(0x30FFFFFF);
        float wy = y + r - 2 * r * f;
        rf.set(x - r, wy - 0.6f * u + (float) Math.sin(t * 2) * 0.3f * u, x + r, wy + 0.6f * u);
        c.drawOval(rf, p);
        c.restore();
        p.setColor(0x40FFFFFF);
        rf.set(x - r * 0.6f, y - r * 0.8f, x + r * 0.1f, y - r * 0.3f);
        c.drawOval(rf, p);
        ps.setStrokeWidth(0.8f * u);
        ps.setColor(0xFF4A3A24);
        c.drawCircle(x, y, r, ps);
        ps.setStrokeWidth(0.25f * u);
        ps.setColor(0xFFA08050);
        c.drawCircle(x, y, r + 0.5f * u, ps);
        text(c, label, x, y + 1.2f * u, 2.6f * u, 0xFFFFFFFF, Paint.Align.CENTER, true);
        rf.set(x - r, y - r, x + r, y + r);
        btn(rf, B_BLOCK, 0);
    }

    private void roundBtn(Canvas c, float x, float y, float r, int id, String label, int col, float t) {
        p.setColor(0xFFFFFFFF);
        p.setShader(new RadialGradient(x, y - r * 0.3f, r * 1.2f, Art.shade(col, 1.5f), Art.shade(col, 0.5f), Shader.TileMode.CLAMP));
        c.drawCircle(x, y, r, p);
        p.setShader(null);
        ps.setStrokeWidth(0.4f * u);
        ps.setColor(0xFF8A6A3A);
        c.drawCircle(x, y, r, ps);
        rf.set(x - r * 1.1f, y - r * 1.1f, x + r * 1.1f, y + r * 1.5f);
        btn(rf, id, 0);
    }

    private void portalIcon(Canvas c, float x, float y, float r, float t, boolean active) {
        for (int i = 0; i < 3; i++) {
            p.setColor(Color.argb(160 - i * 40, 90 + i * 40, 150 + i * 30, 255));
            rf.set(x - r * (0.6f - i * 0.15f), y - r * (1f - i * 0.2f), x + r * (0.6f - i * 0.15f), y + r * (1f - i * 0.2f));
            c.drawOval(rf, p);
        }
        if (active) {
            ps.setColor(0xFFFFFFFF);
            ps.setStrokeWidth(0.4f * u);
            rf.set(x - r * 1.4f, y - r * 1.4f, x + r * 1.4f, y + r * 1.4f);
            c.drawArc(rf, -90, 360 * (1f - g.hero.portalT / 1.6f), false, ps);
        }
    }

    private void whirlIcon(Canvas c, float x, float y, float r, float t) {
        ps.setColor(0xFFE0E0FF);
        ps.setStrokeWidth(0.5f * u);
        for (int i = 0; i < 3; i++) {
            rf.set(x - r * (1 - i * 0.25f), y - r * (1 - i * 0.25f) * 0.6f, x + r * (1 - i * 0.25f), y + r * (1 - i * 0.25f) * 0.6f);
            c.drawArc(rf, i * 120, 250, false, ps);
        }
        ps.setColor(0xFFC8CCD0);
        ps.setStrokeWidth(0.7f * u);
        c.drawLine(x - r * 0.2f, y + r * 0.5f, x + r * 0.7f, y - r * 0.7f, ps);
    }

    private void shoutIcon(Canvas c, float x, float y, float r) {
        p.setColor(0xFFE0B080);
        c.drawCircle(x - r * 0.3f, y, r * 0.45f, p);
        p.setColor(0xFF201008);
        rf.set(x - r * 0.15f, y - r * 0.1f, x + r * 0.15f, y + r * 0.25f);
        c.drawOval(rf, p);
        ps.setColor(0xFFFFC060);
        ps.setStrokeWidth(0.4f * u);
        for (int i = 1; i <= 3; i++) {
            rf.set(x - r * 0.3f - r * 0.35f * i, y - r * 0.35f * i, x - r * 0.3f + r * 0.35f * i + r * 0.3f, y + r * 0.35f * i);
            c.drawArc(rf, -35, 70, false, ps);
        }
    }

    // ---------- Tasche ----------

    private RectF invRect() {
        float pw = Math.min(W * 0.48f, 94 * u);
        return new RectF(W - pw - u, 14.5f * u, W - u, H - 1.5f * u);
    }

    private static final int[][] EQUIP_POS = {
            {1, 1}, // Waffe
            {3, 1}, // Schild
            {2, 0}, // Helm
            {2, 1}, // Rüstung
            {1, 2}, // Handschuhe
            {3, 2}, // Stiefel
            {2, 2}, // Gürtel
            {1, 0}, // Ring
            {3, 0}, // Amulett
    };

    private static final String[] SHORT = {"Waffe", "Schild", "Helm", "Rüstung", "Hände", "Stiefel", "Gürtel", "Ring", "Amulett"};

    private void drawInv(Canvas c) {
        RectF P = invRect();
        panel(c, P);
        Hero h = g.hero;
        text(c, "Ausrüstung", P.left + 3 * u, P.top + 6 * u, 3.6f * u, 0xFFE0C080, Paint.Align.LEFT, true);
        text(c, h.gold + " Gold", P.right - 3 * u, P.top + 6 * u, 3.2f * u, 0xFFFFD040, Paint.Align.RIGHT, true);
        rf.set(P.right - 9 * u, P.top + 0.5f * u, P.right, P.top + 8 * u);
        // Ausrüstung
        float e = 9.2f * u;
        float ex0 = P.centerX() - 2.5f * e - u, ey0 = P.top + 8 * u;
        for (int s = 0; s < Item.SLOTS; s++) {
            float x = ex0 + EQUIP_POS[s][0] * (e + u) + u, y = ey0 + EQUIP_POS[s][1] * (e + u);
            RectF r = new RectF(x, y, x + e, y + e);
            cell(c, r, h.equip[s], detSrc == 1 && detIdx == s);
            if (h.equip[s] == null) text(c, SHORT[s], r.centerX(), r.centerY() + u * 0.7f, 2f * u, 0xFF5A5040, Paint.Align.CENTER, false);
            btn(r, B_EQUIP, s);
        }
        // Werte links/rechts
        float vx = P.left + 3 * u, vy = ey0 + 2 * u;
        text(c, "Schaden", vx, vy, 2.3f * u, DIM, Paint.Align.LEFT, false);
        text(c, h.dmgMin + "–" + h.dmgMax, vx, vy + 3.5f * u, 3.2f * u, TEXT, Paint.Align.LEFT, true);
        text(c, "Rüstung", vx, vy + 9 * u, 2.3f * u, DIM, Paint.Align.LEFT, false);
        text(c, String.valueOf(h.armorTotal), vx, vy + 12.5f * u, 3.2f * u, TEXT, Paint.Align.LEFT, true);
        text(c, "Leben", vx, vy + 18 * u, 2.3f * u, DIM, Paint.Align.LEFT, false);
        text(c, String.valueOf(h.maxLife), vx, vy + 21.5f * u, 3.2f * u, 0xFFFF7060, Paint.Align.LEFT, true);
        float rx = P.right - 3 * u;
        text(c, "Gürtel", rx, vy, 2.3f * u, DIM, Paint.Align.RIGHT, false);
        text(c, h.hpPots + " rot · " + h.mpPots + " blau", rx, vy + 3.5f * u, 2.6f * u, TEXT, Paint.Align.RIGHT, true);
        text(c, "Tempo", rx, vy + 9 * u, 2.3f * u, DIM, Paint.Align.RIGHT, false);
        text(c, String.format(Locale.GERMANY, "%.2f /s", h.atkSpeed), rx, vy + 12.5f * u, 3f * u, TEXT, Paint.Align.RIGHT, true);
        text(c, "Kritisch", rx, vy + 18 * u, 2.3f * u, DIM, Paint.Align.RIGHT, false);
        text(c, h.crit + " %", rx, vy + 21.5f * u, 3f * u, TEXT, Paint.Align.RIGHT, true);
        // Tasche
        float top = ey0 + 3 * (e + u) + 3.2f * u;
        float cell = Math.min((P.width() - 5 * u) / 10f, (P.bottom - top - 2 * u) / 4f);
        float bx0 = P.centerX() - cell * 5;
        text(c, shopOpen ? "Tasche – antippen zum Verkaufen" : "Tasche", P.left + 3 * u, top - 0.6f * u, 2.6f * u, DIM, Paint.Align.LEFT, false);
        for (int i = 0; i < Hero.BAG; i++) {
            float x = bx0 + (i % 10) * cell, y = top + 0.4f * u + (i / 10) * cell;
            RectF r = new RectF(x + 0.25f * u, y + 0.25f * u, x + cell - 0.25f * u, y + cell - 0.25f * u);
            cell(c, r, h.bag[i], detSrc == 0 && detIdx == i);
            btn(r, B_BAGITEM, i);
        }
        // Schließen
        rf.set(P.right - 8 * u, P.bottom - 0.5f * u, P.right, P.bottom + 0.5f * u);
    }

    private void cell(Canvas c, RectF r, Item it, boolean sel) {
        p.setColor(0xFF0E0A08);
        c.drawRect(r, p);
        if (it != null) {
            int rc = Art.rarityColor(it.rarity);
            if (it.rarity > Item.NORMAL) {
                p.setColor(Color.argb(45, Color.red(rc), Color.green(rc), Color.blue(rc)));
                c.drawRect(r, p);
            }
            boolean better = g.hero.isBetter(it);
            boolean wearable = g.hero.canWear(it);
            if (better && wearable) {
                p.setColor(0x5030C030);
                c.drawRect(r, p);
            }
            if (!g.hero.canWear(it)) {
                p.setColor(0x50C00000);
                c.drawRect(r, p);
            }
            ren.art.icon(c, it, r.centerX(), r.centerY(), r.width() / 70f);
            if (better) {
                // grüner Pfeil nach oben
                float a = r.width() * 0.16f, ax = r.left + a * 1.1f, ay = r.top + a * 1.2f;
                path.reset();
                path.moveTo(ax, ay - a);
                path.lineTo(ax + a, ay + a * 0.2f);
                path.lineTo(ax + a * 0.35f, ay + a * 0.2f);
                path.lineTo(ax + a * 0.35f, ay + a);
                path.lineTo(ax - a * 0.35f, ay + a);
                path.lineTo(ax - a * 0.35f, ay + a * 0.2f);
                path.lineTo(ax - a, ay + a * 0.2f);
                path.close();
                p.setColor(wearable ? 0xFF40E040 : 0xFF90A090);
                c.drawPath(path, p);
                if (wearable) {
                    ps.setStrokeWidth(0.4f * u);
                    ps.setColor(0xFF40E040);
                    c.drawRect(r, ps);
                }
            }
        }
        ps.setStrokeWidth(sel ? 0.5f * u : 0.18f * u);
        ps.setColor(sel ? 0xFFFFE080 : 0xFF4A3A28);
        c.drawRect(r, ps);
    }

    // ---------- Detailansicht ----------

    private Item detItem() {
        if (detSrc == 0) return detIdx >= 0 && detIdx < Hero.BAG ? g.hero.bag[detIdx] : null;
        if (detSrc == 1) return g.hero.equip[detIdx];
        if (detSrc == 2) return detIdx < g.shop.size() ? g.shop.get(detIdx) : null;
        return null;
    }

    private void drawDetail(Canvas c) {
        Item it = detItem();
        if (it == null) {
            detSrc = -1;
            return;
        }
        Hero h = g.hero;
        ArrayList<String> lines = it.lines();
        Item cur = detSrc != 1 ? h.equip[it.slot] : null;
        ArrayList<String> cmp = new ArrayList<>();
        ArrayList<Integer> cmpCol = new ArrayList<>();
        if (cur != null) {
            if (it.slot == Item.WEAPON) {
                int d = (it.effMin() + it.effMax()) - (cur.effMin() + cur.effMax());
                cmp.add((d >= 0 ? "+" : "") + d / 2f + " Schaden (Mittel)");
                cmpCol.add(d >= 0 ? 0xFF60E060 : 0xFFFF6050);
            } else {
                int d = (it.effArmor() + it.aff[Item.A_ARMOR]) - (cur.effArmor() + cur.aff[Item.A_ARMOR]);
                if (d != 0) {
                    cmp.add((d >= 0 ? "+" : "") + d + " Rüstung insgesamt");
                    cmpCol.add(d >= 0 ? 0xFF60E060 : 0xFFFF6050);
                }
            }
            for (int a = 0; a < Item.A_COUNT; a++) {
                int d = it.aff[a] - cur.aff[a];
                if (d == 0 || (it.slot != Item.WEAPON && (a == Item.A_ARMOR || a == Item.A_ARMORPCT)) || (it.slot == Item.WEAPON && a == Item.A_DMGPCT)) continue;
                cmp.add((d > 0 ? "" : "–") + Item.affText(a, Math.abs(d)).replace("+", d > 0 ? "+" : ""));
                cmpCol.add(d > 0 ? 0xFF60E060 : 0xFFFF6050);
            }
        }
        float w = Math.min(W * 0.46f, 88 * u);
        float lh = 3.6f * u;
        float hgt = 9 * u + lines.size() * lh + (cmp.isEmpty() ? 0 : 5 * u + cmp.size() * lh * 0.9f) + 12 * u;
        float x0 = invOpen ? invRect().left - w - u : W / 2f - w / 2;
        if (x0 < u) x0 = u;
        float y0 = Math.max(2 * u, H / 2f - hgt / 2);
        RectF P = new RectF(x0, y0, x0 + w, Math.min(H - 2 * u, y0 + hgt));
        panel(c, P);
        float size = 3.6f * u;
        while (tw(it.name, size, true) > w - 6 * u) size *= 0.92f;
        text(c, it.name, P.centerX(), P.top + 6 * u, size, Art.rarityColor(it.rarity), Paint.Align.CENTER, true);
        float y = P.top + 10.5f * u;
        for (int i = 0; i < lines.size(); i++) {
            String s = lines.get(i);
            int col = i == 0 ? DIM : s.startsWith("Benötigt") ? (h.canWear(it) ? DIM : 0xFFFF5040) : (s.startsWith("Schaden") || s.startsWith("Rüstung:") || s.startsWith("Angriffe")) ? TEXT : 0xFF8AA8FF;
            text(c, s, P.centerX(), y, 2.9f * u, col, Paint.Align.CENTER, false);
            y += lh;
        }
        if (!cmp.isEmpty()) {
            y += u;
            text(c, "Im Vergleich zu: " + cur.name, P.centerX(), y, 2.4f * u, DIM, Paint.Align.CENTER, false);
            y += lh * 0.95f;
            for (int i = 0; i < cmp.size(); i++) {
                text(c, cmp.get(i), P.centerX(), y, 2.6f * u, cmpCol.get(i), Paint.Align.CENTER, false);
                y += lh * 0.9f;
            }
        }
        // Knöpfe
        float bh = 8 * u, by0 = P.bottom - bh - 2 * u;
        ArrayList<Object[]> bs = new ArrayList<>();
        if (detSrc == 0) {
            bs.add(new Object[]{"Anlegen", B_DET_WEAR, h.canWear(it)});
            if (shopOpen) bs.add(new Object[]{"Verkaufen " + it.sellPrice(), B_DET_SELL, true});
            else bs.add(new Object[]{"Wegwerfen", B_DET_DROP, true});
        } else if (detSrc == 1) {
            bs.add(new Object[]{"Ablegen", B_DET_UNWEAR, h.freeBagSlot() >= 0});
        } else {
            bs.add(new Object[]{"Kaufen " + g.buyPrice(it), B_DET_BUY, h.gold >= g.buyPrice(it)});
        }
        bs.add(new Object[]{"Zurück", B_DET_CLOSE, true});
        float bw = (w - 4 * u - (bs.size() - 1) * 2 * u) / bs.size();
        for (int i = 0; i < bs.size(); i++) {
            rf.set(P.left + 2 * u + i * (bw + 2 * u), by0, P.left + 2 * u + i * (bw + 2 * u) + bw, by0 + bh);
            button(c, new RectF(rf), (String) bs.get(i)[0], (int) bs.get(i)[1], 0, (boolean) bs.get(i)[2]);
        }
    }

    // ---------- Held ----------

    private void drawChar(Canvas c) {
        float pw = Math.min(W * 0.46f, 90 * u);
        RectF P = new RectF(u, 14.5f * u, u + pw, H - 1.5f * u);
        panel(c, P);
        Hero h = g.hero;
        text(c, h.name + " – Stufe " + h.level, P.left + 3 * u, P.top + 6.5f * u, 3.8f * u, 0xFFE0C080, Paint.Align.LEFT, true);
        long need = h.xpNeeded();
        text(c, "Erfahrung: " + h.xp + " / " + need, P.left + 3 * u, P.top + 10.5f * u, 2.6f * u, DIM, Paint.Align.LEFT, false);
        float y = P.top + 16 * u;
        if (h.points > 0) {
            text(c, h.points + " Punkte zu verteilen", P.left + 3 * u, y, 3f * u, 0xFFFFE070, Paint.Align.LEFT, true);
        }
        y += 3 * u;
        String[] names = {"Stärke", "Geschick", "Vitalität", "Energie"};
        String[] help = {"+1 % Schaden je Punkt", "Treffen, Blocken, Ausweichen", "+3 Leben je Punkt", "+2 Mana je Punkt"};
        int[] base = {h.str, h.dex, h.vit, h.ene}, tot = {h.tStr, h.tDex, h.tVit, h.tEne};
        for (int i = 0; i < 4; i++) {
            float ry = y + i * 9 * u;
            text(c, names[i], P.left + 3 * u, ry + 4 * u, 3.2f * u, TEXT, Paint.Align.LEFT, true);
            text(c, help[i], P.left + 3 * u, ry + 7.3f * u, 2.1f * u, DIM, Paint.Align.LEFT, false);
            String v = tot[i] == base[i] ? String.valueOf(base[i]) : tot[i] + " (" + base[i] + ")";
            text(c, v, P.left + pw * 0.62f, ry + 5 * u, 3.4f * u, tot[i] > base[i] ? 0xFF8AA8FF : TEXT, Paint.Align.CENTER, true);
            if (h.points > 0) {
                rf.set(P.right - 11 * u, ry + 0.5f * u, P.right - 3 * u, ry + 8 * u);
                button(c, new RectF(rf), "+", B_STAT, i, true);
            }
        }
        y += 38 * u;
        p.setColor(0x40C8A060);
        c.drawRect(P.left + 3 * u, y - 2 * u, P.right - 3 * u, y - 1.8f * u, p);
        String[][] vals = {
                {"Leben", h.maxLife + ""}, {"Mana", h.maxMana + ""},
                {"Schaden", h.dmgMin + "–" + h.dmgMax + (h.fire > 0 ? " +" + h.fire + " Feuer" : "")},
                {"Angriffe pro Sek.", String.format(Locale.GERMANY, "%.2f", h.atkSpeed)},
                {"Rüstung", h.armorTotal + ""}, {"Kritisch", h.crit + " %"},
                {"Blocken", (h.equip[Item.SHIELD] != null ? Math.min(40, 12 + h.tDex / 6) : 0) + " %"},
                {"Lebensraub", h.leech + " %"},
                {"Besiegte Feinde", h.kills + ""}, {"Tiefste Ebene", h.deepest + ""},
        };
        float colW = (pw - 6 * u) / 2f;
        for (int i = 0; i < vals.length; i++) {
            float x = P.left + 3 * u + (i % 2) * colW, yy = y + (i / 2) * 5 * u + 2 * u;
            text(c, vals[i][0], x, yy, 2.4f * u, DIM, Paint.Align.LEFT, false);
            text(c, vals[i][1], x + colW - 2 * u, yy, 2.7f * u, TEXT, Paint.Align.RIGHT, true);
        }
        float sy = y + 27 * u;
        if (sy < P.bottom - 12 * u) {
            text(c, "Wirbelschlag (" + (int) Game.WHIRL_COST + " Mana): trifft alle Feinde rundherum.", P.left + 3 * u, sy, 2.3f * u, 0xFFC0B090, Paint.Align.LEFT, false);
            text(c, "Kriegsschrei (" + (int) Game.SHOUT_COST + " Mana): betäubt Feinde, mehr Schutz.", P.left + 3 * u, sy + 3.5f * u, 2.3f * u, 0xFFC0B090, Paint.Align.LEFT, false);
        }
    }

    // ---------- Händlerin ----------

    private void drawShop(Canvas c) {
        float pw = Math.min(W * 0.46f, 90 * u);
        RectF P = new RectF(u, 14.5f * u, u + pw, H - 1.5f * u);
        panel(c, P);
        text(c, "Hilde – Händlerin", P.left + 3 * u, P.top + 6.5f * u, 3.8f * u, 0xFFE0C080, Paint.Align.LEFT, true);
        text(c, "\"Was darf's sein, Fremder?\"", P.left + 3 * u, P.top + 10.5f * u, 2.6f * u, DIM, Paint.Align.LEFT, false);
        rf.set(P.right - 9 * u, P.top + 2 * u, P.right - 2 * u, P.top + 9 * u);
        button(c, new RectF(rf), "X", B_SHOP_CLOSE, 0, true);
        float y = P.top + 14 * u;
        float bw = (pw - 8 * u) / 2f;
        rf.set(P.left + 3 * u, y, P.left + 3 * u + bw, y + 9 * u);
        button(c, new RectF(rf), "Heiltrank " + g.potionPrice(true) + " G", B_BUYHP, 0, g.hero.gold >= g.potionPrice(true));
        rf.set(P.left + 5 * u + bw, y, P.left + 5 * u + 2 * bw, y + 9 * u);
        button(c, new RectF(rf), "Manatrank " + g.potionPrice(false) + " G", B_BUYMP, 0, g.hero.gold >= g.potionPrice(false));
        y += 13 * u;
        text(c, "Waren – antippen zum Ansehen", P.left + 3 * u, y, 2.6f * u, DIM, Paint.Align.LEFT, false);
        y += 2 * u;
        int cols = 5;
        float cell = Math.min((pw - 6 * u) / cols, (P.bottom - y - 3 * u) / 4f);
        for (int i = 0; i < g.shop.size() && i < 20; i++) {
            float x = P.left + 3 * u + (i % cols) * cell, yy = y + (i / cols) * cell;
            RectF r = new RectF(x + 0.3f * u, yy + 0.3f * u, x + cell - 0.3f * u, yy + cell - 0.3f * u);
            cell(c, r, g.shop.get(i), detSrc == 2 && detIdx == i);
            Item it = g.shop.get(i);
            text(c, String.valueOf(g.buyPrice(it)), r.right - 0.6f * u, r.bottom - 0.8f * u, 2f * u, g.hero.gold >= g.buyPrice(it) ? 0xFFFFD040 : 0xFF905040, Paint.Align.RIGHT, true);
            btn(r, B_SHOPITEM, i);
        }
    }

    // ---------- Dialoge ----------

    private RectF dialog(Canvas c, float w, float h) {
        p.setColor(0x90000000);
        c.drawRect(0, 0, W, H, p);
        RectF P = new RectF(W / 2f - w / 2, H / 2f - h / 2, W / 2f + w / 2, H / 2f + h / 2);
        btn(new RectF(0, 0, W, H), B_BLOCK, 0);
        panel(c, P);
        return P;
    }

    private void drawWaypoint(Canvas c) {
        int n = Math.max(1, g.hero.deepest);
        int cols = Math.min(5, n);
        int rows = (n + cols - 1) / cols;
        float bw = 16 * u, bh = 9 * u;
        float w = Math.max(70 * u, cols * (bw + 2 * u) + 6 * u), h = 24 * u + rows * (bh + 2 * u);
        if (h > H - 4 * u) h = H - 4 * u;
        RectF P = dialog(c, w, h);
        text(c, "Hinab in die Gruft", P.centerX(), P.top + 7 * u, 4f * u, 0xFFE0C080, Paint.Align.CENTER, true);
        text(c, "Wähle eine Ebene, die du schon erreicht hast.", P.centerX(), P.top + 11.5f * u, 2.6f * u, DIM, Paint.Align.CENTER, false);
        float x0 = P.centerX() - (cols * (bw + 2 * u) - 2 * u) / 2f;
        for (int i = 0; i < n; i++) {
            int d = i + 1;
            float x = x0 + (i % cols) * (bw + 2 * u), y = P.top + 14 * u + (i / cols) * (bh + 2 * u);
            if (y + bh > P.bottom - 10 * u) break;
            rf.set(x, y, x + bw, y + bh);
            button(c, new RectF(rf), "Ebene " + d + (d % 5 == 0 ? " ☠" : ""), B_WP, d, true);
        }
        rf.set(P.centerX() - 14 * u, P.bottom - 10 * u, P.centerX() + 14 * u, P.bottom - 2 * u);
        button(c, new RectF(rf), "Abbrechen", B_WP_CANCEL, 0, true);
    }

    private void drawDeath(Canvas c, float t) {
        p.setColor(0x80000000);
        c.drawRect(0, 0, W, H, p);
        btn(new RectF(0, 0, W, H), B_BLOCK, 0);
        float a = Math.min(1f, (g.deadT - 1.2f) / 1.2f);
        int col = Color.argb((int) (a * 255), 200, 20, 10);
        text(c, "DU BIST GESTORBEN", W / 2f, H * 0.42f, 10 * u, col, Paint.Align.CENTER, true);
        if (g.deadT > 2.2f) {
            rf.set(W / 2f - 22 * u, H * 0.55f, W / 2f + 22 * u, H * 0.55f + 10 * u);
            button(c, new RectF(rf), "In Rabenfurt erwachen", B_RESPAWN, 0, true);
        }
    }

    private void drawMenu(Canvas c) {
        RectF P = dialog(c, 70 * u, 94 * u);
        text(c, "Pause", P.centerX(), P.top + 8 * u, 4.4f * u, 0xFFE0C080, Paint.Align.CENTER, true);
        float y = P.top + 12 * u, bw = 54 * u, bh = 7.6f * u;
        rf.set(P.centerX() - bw / 2, y, P.centerX() + bw / 2, y + bh);
        button(c, new RectF(rf), "Weiterspielen", B_RESUME, 0, true);
        y += bh + 3 * u;
        y = slider(c, P, y, "Töne", fxVol, B_FXM, B_FXP);
        y = slider(c, P, y, "Umgebung", ambVol, B_AMBM, B_AMBP);
        y = slider(c, P, y, "Zoom", Math.round(ren.userZoom * 10), B_ZOOMM, B_ZOOMP);
        rf.set(P.centerX() - bw / 2, y, P.centerX() + bw / 2, y + bh);
        button(c, new RectF(rf), "Hilfe", B_HELP, 0, true);
        y += bh + 2 * u;
        rf.set(P.centerX() - bw / 2, y, P.centerX() + bw / 2, y + bh);
        button(c, new RectF(rf), "Neues Spiel", B_NEW, 0, true);
        y += bh + 2 * u;
        rf.set(P.centerX() - bw / 2, y, P.centerX() + bw / 2, y + bh);
        button(c, new RectF(rf), "Speichern & Beenden", B_QUIT, 0, true);
        text(c, "Das Spiel speichert automatisch.", P.centerX(), P.bottom - 3 * u, 2.3f * u, DIM, Paint.Align.CENTER, false);
    }

    private float slider(Canvas c, RectF P, float y, String name, int v, int minus, int plus) {
        text(c, name, P.left + 7 * u, y + 5.5f * u, 3.2f * u, TEXT, Paint.Align.LEFT, true);
        rf.set(P.right - 33 * u, y, P.right - 25 * u, y + 8 * u);
        button(c, new RectF(rf), "–", minus, 0, true);
        text(c, String.valueOf(v), P.right - 20f * u, y + 5.5f * u, 3.4f * u, TEXT, Paint.Align.CENTER, true);
        rf.set(P.right - 10 * u - 0, y, P.right - 2 * u - 0, y + 8 * u);
        rf.offset(-5 * u, 0);
        button(c, new RectF(rf), "+", plus, 0, true);
        return y + 9.5f * u;
    }

    private void drawConfirm(Canvas c) {
        RectF P = dialog(c, 76 * u, 36 * u);
        text(c, "Wirklich neu anfangen?", P.centerX(), P.top + 9 * u, 4f * u, 0xFFE0C080, Paint.Align.CENTER, true);
        text(c, "Dein jetziger Held geht dabei verloren.", P.centerX(), P.top + 15 * u, 2.8f * u, DIM, Paint.Align.CENTER, false);
        rf.set(P.left + 5 * u, P.bottom - 13 * u, P.centerX() - 2 * u, P.bottom - 4 * u);
        button(c, new RectF(rf), "Ja, neu", B_NEW_YES, 0, true);
        rf.set(P.centerX() + 2 * u, P.bottom - 13 * u, P.right - 5 * u, P.bottom - 4 * u);
        button(c, new RectF(rf), "Nein", B_NEW_NO, 0, true);
    }

    private void drawHelp(Canvas c) {
        RectF P = dialog(c, Math.min(W - 6 * u, 150 * u), 88 * u);
        text(c, "So wird gespielt", P.centerX(), P.top + 8 * u, 4.2f * u, 0xFFE0C080, Paint.Align.CENTER, true);
        String[] l = {
                "Auf den Boden tippen: dorthin laufen. Finger halten: der Held folgt dem Finger.",
                "Auf einen Gegner tippen: angreifen, bis er fällt.",
                "Fässer, Urnen, Truhen und Särge antippen: aufbrechen und plündern.",
                "Gold und Tränke sammelt der Held im Vorbeilaufen. Gegenstände: Namen antippen.",
                "Rote Kugel = Leben, blaue Kugel = Mana. Tränke unten links.",
                "Wirbel: Schlag gegen alle rundherum. Schrei: Feinde betäuben, mehr Schutz.",
                "Portal: zurück nach Rabenfurt – und durch das Portal wieder an dieselbe Stelle.",
                "In Rabenfurt: Hilde kauft und verkauft, der Brunnen heilt.",
                "Jede 5. Ebene bewacht ein Fürst der Gruft den Abgang.",
                "Zoomen: mit zwei Fingern. Neue Stufe: unter \"Held\" Punkte verteilen.",
        };
        float y = P.top + 15 * u;
        for (String s : l) {
            float size = 2.8f * u;
            while (tw(s, size, false) > P.width() - 8 * u) size *= 0.95f;
            text(c, "• " + s, P.left + 4 * u, y, size, TEXT, Paint.Align.LEFT, false);
            y += 6 * u;
        }
        rf.set(P.centerX() - 14 * u, P.bottom - 11 * u, P.centerX() + 14 * u, P.bottom - 3 * u);
        button(c, new RectF(rf), "Verstanden", B_HELP_CLOSE, 0, true);
    }

    // ---------- Titelbild ----------

    private final float[] fog = new float[24];
    private boolean fogInit;

    private void drawTitle(Canvas c, float t, float dt) {
        titleT += dt;
        p.setColor(0xFFFFFFFF);
        p.setShader(new LinearGradient(0, 0, 0, H * 0.75f, 0xFF1C2440, 0xFF06070C, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, W, H, p);
        p.setShader(null);
        // Mond
        float mx = W * 0.78f, my = H * 0.22f;
        p.setColor(0xFFFFFFFF);
        p.setShader(new RadialGradient(mx, my, 30 * u, 0x40C0D0FF, 0x00000000, Shader.TileMode.CLAMP));
        c.drawCircle(mx, my, 30 * u, p);
        p.setShader(null);
        p.setColor(0xFFD8DCE8);
        c.drawCircle(mx, my, 9 * u, p);
        p.setColor(0xFF18203A);
        c.drawCircle(mx + 3 * u, my - 1.5f * u, 8 * u, p);
        // Sterne
        Random r = new Random(5);
        for (int i = 0; i < 80; i++) {
            float x = r.nextFloat() * W, y = r.nextFloat() * H * 0.55f;
            int a = (int) (80 + 80 * Math.sin(t * (1 + r.nextFloat() * 2) + i));
            p.setColor(Color.argb(Math.max(0, a), 220, 220, 255));
            c.drawCircle(x, y, 0.25f * u + r.nextFloat() * 0.2f * u, p);
        }
        // Silhouette: Hügel, Gruft, Gräber, kahle Bäume
        p.setColor(0xFF05060A);
        path.reset();
        path.moveTo(0, H * 0.72f);
        path.quadTo(W * 0.25f, H * 0.62f, W * 0.5f, H * 0.7f);
        path.quadTo(W * 0.75f, H * 0.76f, W, H * 0.66f);
        path.lineTo(W, H);
        path.lineTo(0, H);
        path.close();
        c.drawPath(path, p);
        float gx = W * 0.5f, gy = H * 0.7f;
        rf.set(gx - 14 * u, gy - 22 * u, gx + 14 * u, gy + 2 * u);
        c.drawRect(rf, p);
        path.reset();
        path.moveTo(gx - 17 * u, gy - 22 * u);
        path.lineTo(gx, gy - 34 * u);
        path.lineTo(gx + 17 * u, gy - 22 * u);
        path.close();
        c.drawPath(path, p);
        rf.set(gx - 1 * u, gy - 44 * u, gx + 1 * u, gy - 32 * u);
        c.drawRect(rf, p);
        rf.set(gx - 4 * u, gy - 41 * u, gx + 4 * u, gy - 39 * u);
        c.drawRect(rf, p);
        // Tür glüht
        p.setColor(Color.argb((int) (150 + Math.sin(t * 3) * 60), 200, 60, 20));
        rf.set(gx - 4 * u, gy - 12 * u, gx + 4 * u, gy + 2 * u);
        c.drawRoundRect(rf, 4 * u, 4 * u, p);
        p.setColor(0xFF05060A);
        for (int i = 0; i < 9; i++) {
            float x = W * (0.08f + i * 0.11f), y = H * (0.7f + (float) Math.sin(i * 1.7) * 0.03f);
            if (Math.abs(x - gx) < 18 * u) continue;
            if (i % 3 == 0) {
                rf.set(x - 0.6f * u, y - 7 * u, x + 0.6f * u, y);
                c.drawRect(rf, p);
                rf.set(x - 2.5f * u, y - 5.5f * u, x + 2.5f * u, y - 4.3f * u);
                c.drawRect(rf, p);
            } else {
                rf.set(x - 2 * u, y - 5 * u, x + 2 * u, y + u);
                c.drawRoundRect(rf, 2 * u, 2 * u, p);
            }
        }
        ps.setColor(0xFF05060A);
        ps.setStrokeWidth(1.2f * u);
        ps.setStrokeCap(Paint.Cap.ROUND);
        tree(c, W * 0.12f, H * 0.68f, 30 * u, -1.57f, 5);
        tree(c, W * 0.9f, H * 0.66f, 26 * u, -1.57f, 5);
        // Nebel
        if (!fogInit) {
            Random fr = new Random(9);
            for (int i = 0; i < fog.length; i++) fog[i] = fr.nextFloat();
            fogInit = true;
        }
        for (int i = 0; i < 12; i++) {
            float x = ((fog[i] * W + t * (10 + i * 3) * u) % (W + 60 * u)) - 30 * u;
            float y = H * (0.68f + fog[i + 12] * 0.25f);
            p.setColor(0xFFFFFFFF);
            p.setShader(new RadialGradient(x, y, 30 * u, 0x30A0A8C0, 0x00000000, Shader.TileMode.CLAMP));
            c.drawCircle(x, y, 30 * u, p);
        }
        p.setShader(null);
        // Titel
        float a = Math.min(1f, titleT / 1.5f);
        float ts = 16 * u;
        tp.setTypeface(serif);
        tp.setTextSize(ts);
        tp.setTextAlign(Paint.Align.CENTER);
        tp.setLetterSpacing(0.12f);
        tp.setColor(Color.argb((int) (a * 120), 255, 40, 10));
        for (int i = 0; i < 3; i++) c.drawText("NACHTGRUFT", W / 2f + (i - 1) * 0.4f * u, H * 0.22f + (float) Math.sin(t * 2 + i) * 0.3f * u, tp);
        tp.setShader(new LinearGradient(0, H * 0.22f - ts, 0, H * 0.22f, 0xFFE0D0C0, 0xFF8A1A10, Shader.TileMode.CLAMP));
        tp.setAlpha((int) (a * 255));
        c.drawText("NACHTGRUFT", W / 2f, H * 0.22f, tp);
        tp.setShader(null);
        tp.setLetterSpacing(0);
        text(c, "Die Toten erwachen unter Rabenfurt", W / 2f, H * 0.3f, 3.6f * u, Color.argb((int) (a * 255), 200, 180, 150), Paint.Align.CENTER, false);
        if (titleT > 0.8f) {
            float bw = 44 * u, bh = 10 * u, y = H * 0.74f;
            if (host.hasSave()) {
                rf.set(W / 2f - bw - 2 * u, y, W / 2f - 2 * u, y + bh);
                button(c, new RectF(rf), "Weiterspielen", B_T_CONT, 0, true);
                rf.set(W / 2f + 2 * u, y, W / 2f + bw + 2 * u, y + bh);
            } else rf.set(W / 2f - bw / 2, y, W / 2f + bw / 2, y + bh);
            button(c, new RectF(rf), "Neues Spiel", B_T_NEW, 0, true);
            rf.set(W / 2f - 14 * u, y + bh + 2.5f * u, W / 2f + 14 * u, y + bh + 9.5f * u);
            button(c, new RectF(rf), "Beenden", B_QUIT, 0, true);
        }
        text(c, "Stufe 1", W - 2 * u, H - 2 * u, 2.4f * u, 0xFF5A5040, Paint.Align.RIGHT, false);
        if (confirmNew) drawConfirm(c);
        if (chooseHero) drawChoose(c, t);
    }

    private Hero demoM, demoF;

    private void drawChoose(Canvas c, float t) {
        if (demoM == null) {
            demoM = new Hero();
            demoF = new Hero();
            demoF.female = true;
            demoM.dir = demoF.dir = 0.6f;
        }
        RectF P = dialog(c, Math.min(W - 8 * u, 120 * u), 80 * u);
        text(c, "Wähle deinen Helden", P.centerX(), P.top + 8 * u, 4.4f * u, 0xFFE0C080, Paint.Align.CENTER, true);
        float cw = (P.width() - 15 * u) / 2f, ch = P.height() - 28 * u;
        for (int i = 0; i < 2; i++) {
            RectF r = new RectF(P.left + 5 * u + i * (cw + 5 * u), P.top + 12 * u, P.left + 5 * u + i * (cw + 5 * u) + cw, P.top + 12 * u + ch);
            p.setColor(0xFF0E0A08);
            c.drawRoundRect(r, u, u, p);
            p.setColor(0xFFFFFFFF);
            p.setShader(new RadialGradient(r.centerX(), r.centerY(), cw * 0.6f, 0x50FF8030, 0x00000000, Shader.TileMode.CLAMP));
            c.drawRect(r, p);
            p.setShader(null);
            ps.setStrokeWidth(0.35f * u);
            ps.setColor(0xFF8A6A3A);
            c.drawRoundRect(r, u, u, ps);
            Hero dh = i == 0 ? demoM : demoF;
            dh.walking = false;
            c.save();
            c.translate(r.centerX(), r.bottom - 10 * u);
            float sc = ch * 0.55f / 120f;
            c.scale(sc, sc);
            ren.art.shadow(c, 0.9f);
            ren.art.hero(c, dh, t);
            c.restore();
            text(c, i == 0 ? "Krieger" : "Kriegerin", r.centerX(), r.bottom - 3 * u, 3.6f * u, TEXT, Paint.Align.CENTER, true);
            btn(r, i == 0 ? B_PICK_M : B_PICK_F, 0);
        }
        rf.set(P.centerX() - 14 * u, P.bottom - 12 * u, P.centerX() + 14 * u, P.bottom - 4 * u);
        button(c, new RectF(rf), "Zurück", B_PICK_BACK, 0, true);
    }

    private void tree(Canvas c, float x, float y, float len, float ang, int depth) {
        if (depth == 0 || len < u) return;
        float x2 = x + (float) Math.cos(ang) * len, y2 = y + (float) Math.sin(ang) * len;
        ps.setStrokeWidth(depth * 0.35f * u);
        c.drawLine(x, y, x2, y2, ps);
        tree(c, x2, y2, len * 0.68f, ang - 0.5f, depth - 1);
        tree(c, x2, y2, len * 0.62f, ang + 0.45f, depth - 1);
    }

    // =====================================================================
    // Eingabe
    // =====================================================================

    /** Gibt true zurück, wenn der Druck auf der Oberfläche landete. */
    public boolean press(float x, float y) {
        for (int i = btnCount - 1; i >= 0; i--) {
            Btn b = btns.get(i);
            if (b.r.contains(x, y)) {
                handle(b.id, b.arg);
                return true;
            }
        }
        return title || modal();
    }

    public boolean over(float x, float y) {
        for (int i = btnCount - 1; i >= 0; i--) if (btns.get(i).r.contains(x, y)) return true;
        return title || modal();
    }

    private void handle(int id, int arg) {
        if (id == B_BLOCK) {
            // Tippen auf leere Fläche eines Fensters schließt die Detailansicht
            return;
        }
        host.click();
        Hero h = g != null ? g.hero : null;
        if (g != null && (id == B_BAG || id == B_CHAR || id == B_MAP)) g.stopHero();
        switch (id) {
            case B_T_CONT:
                host.continueGame();
                break;
            case B_T_NEW:
                if (host.hasSave()) confirmNew = true;
                else chooseHero = true;
                break;
            case B_BAG:
                invOpen = !invOpen;
                if (!invOpen) {
                    shopOpen = false;
                    detSrc = -1;
                }
                break;
            case B_CHAR:
                charOpen = !charOpen;
                if (charOpen) shopOpen = false;
                break;
            case B_MAP:
                mapMode = (mapMode + 1) % 3;
                break;
            case B_MENU:
                menuOpen = true;
                break;
            case B_HP:
                g.cmdPotion(true);
                break;
            case B_MP:
                g.cmdPotion(false);
                break;
            case B_WHIRL:
                g.cmdWhirl();
                break;
            case B_SHOUT:
                g.cmdShout();
                break;
            case B_PORTAL:
                g.cmdTownPortal();
                break;
            case B_EQUIP:
                if (h.equip[arg] != null) {
                    detSrc = 1;
                    detIdx = arg;
                }
                break;
            case B_BAGITEM:
                if (h.bag[arg] != null) {
                    if (detSrc == 0 && detIdx == arg && !shopOpen && h.canWear(h.bag[arg])) {
                        // zweimal antippen = anlegen
                        h.wear(arg);
                        detSrc = -1;
                    } else {
                        detSrc = 0;
                        detIdx = arg;
                    }
                } else detSrc = -1;
                break;
            case B_SHOPITEM:
                detSrc = 2;
                detIdx = arg;
                break;
            case B_BUYHP:
                g.buyPotion(true);
                break;
            case B_BUYMP:
                g.buyPotion(false);
                break;
            case B_STAT:
                if (h.points > 0) {
                    h.points--;
                    if (arg == 0) h.str++;
                    else if (arg == 1) h.dex++;
                    else if (arg == 2) {
                        h.vit++;
                        h.life += 3;
                    } else {
                        h.ene++;
                        h.mana += 2;
                    }
                    h.recalc();
                }
                break;
            case B_DET_WEAR:
                h.wear(detIdx);
                detSrc = -1;
                break;
            case B_DET_UNWEAR:
                h.unwear(detIdx);
                detSrc = -1;
                break;
            case B_DET_DROP:
                g.drop(detIdx);
                detSrc = -1;
                break;
            case B_DET_SELL:
                g.sell(detIdx);
                detSrc = -1;
                break;
            case B_DET_BUY:
                g.buyItem(detIdx);
                detSrc = -1;
                break;
            case B_DET_CLOSE:
                detSrc = -1;
                break;
            case B_SHOP_CLOSE:
                shopOpen = false;
                invOpen = false;
                detSrc = -1;
                break;
            case B_WP:
                closeAll();
                g.travelWaypoint(arg);
                break;
            case B_WP_CANCEL:
                g.request = Game.REQ_NONE;
                break;
            case B_RESPAWN:
                g.respawn();
                closeAll();
                host.save();
                break;
            case B_RESUME:
                menuOpen = false;
                break;
            case B_FXM:
                fxVol = Math.max(0, fxVol - 1);
                host.volumes(fxVol, ambVol);
                break;
            case B_FXP:
                fxVol = Math.min(10, fxVol + 1);
                host.volumes(fxVol, ambVol);
                break;
            case B_AMBM:
                ambVol = Math.max(0, ambVol - 1);
                host.volumes(fxVol, ambVol);
                break;
            case B_AMBP:
                ambVol = Math.min(10, ambVol + 1);
                host.volumes(fxVol, ambVol);
                break;
            case B_ZOOMM:
                ren.userZoom = Math.max(0.6f, ren.userZoom - 0.1f);
                break;
            case B_ZOOMP:
                ren.userZoom = Math.min(1.6f, ren.userZoom + 0.1f);
                break;
            case B_HELP:
                menuOpen = false;
                helpOpen = true;
                break;
            case B_HELP_CLOSE:
                helpOpen = false;
                break;
            case B_NEW:
                menuOpen = false;
                confirmNew = true;
                break;
            case B_NEW_YES:
                confirmNew = false;
                closeAll();
                chooseHero = true;
                break;
            case B_PICK_M:
            case B_PICK_F:
                chooseHero = false;
                host.newGame(id == B_PICK_F);
                break;
            case B_PICK_BACK:
                chooseHero = false;
                break;
            case B_QUIT:
                host.quit();
                break;
            case B_NEW_NO:
                confirmNew = false;
                break;
        }
    }
}
