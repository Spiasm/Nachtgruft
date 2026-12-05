package de.spiasm.nachtgruft;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;

import java.util.ArrayList;
import java.util.Collections;

/** Zeichnet die Welt schräg von oben, mit Licht und Dunkelheit. */
public class Renderer {
    public final Art art = new Art();
    public int viewW, viewH;
    public float zoom = 1f, userZoom = 1f;
    public float camX, camY; // Basis-Koordinaten der Kamera-Mitte
    private boolean camInit;

    private final Paint bmp = new Paint(Paint.FILTER_BITMAP_FLAG);
    private final Paint fade = new Paint(Paint.FILTER_BITMAP_FLAG);
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint txt = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint lightPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint glow = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rf = new RectF();
    private final Rect src = new Rect(), dst = new Rect();
    private Bitmap dark;
    private Canvas darkC;
    private Bitmap mini;
    private Level miniLevel;
    private float miniT;

    // Treffer-Flächen für das Antippen
    public final ArrayList<Object> hitObj = new ArrayList<>();
    public final ArrayList<RectF> hitRect = new ArrayList<>();

    private final ArrayList<float[]> order = new ArrayList<>();
    private final ArrayList<Object> orderObj = new ArrayList<>();
    private final ArrayList<Integer> idx = new ArrayList<>();
    private final ArrayList<RectF> labels = new ArrayList<>();

    public Renderer() {
        txt.setTypeface(Typeface.create(Typeface.SERIF, Typeface.BOLD));
        txt.setTextAlign(Paint.Align.CENTER);
        lightPaint.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_OUT));
        glow.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.ADD));
    }

    public float baseScale() {
        return viewH / (Art.TW * 6.4f);
    }

    public static float bx(float x, float y) {
        return (x - y) * Art.TW / 2f;
    }

    public static float by(float x, float y) {
        return (x + y) * Art.TH / 2f;
    }

    public float sx(float x, float y) {
        return (bx(x, y) - camX) * zoom + viewW / 2f;
    }

    public float sy(float x, float y) {
        return (by(x, y) - camY) * zoom + viewH / 2f;
    }

    /** Bildschirm -> Welt. */
    public float[] toWorld(float px, float py) {
        float X = (px - viewW / 2f) / zoom + camX, Y = (py - viewH / 2f) / zoom + camY;
        float a = 2 * X / Art.TW, b = 2 * Y / Art.TH;
        return new float[]{(a + b) / 2f, (b - a) / 2f};
    }

    public void snapCamera(Game g) {
        camX = bx(g.hero.x, g.hero.y);
        camY = by(g.hero.x, g.hero.y) - 40;
        camInit = true;
    }

    // =====================================================================

    public void draw(Canvas c, Game g, float t, float dt) {
        zoom = baseScale() * userZoom;
        Level L = g.level;
        Hero h = g.hero;
        float tx = bx(h.x, h.y), ty = by(h.x, h.y) - 40;
        if (!camInit) snapCamera(g);
        float k = Math.min(1f, dt * 10f);
        camX += (tx - camX) * k;
        camY += (ty - camY) * k;
        if (Math.abs(tx - camX) > 400 || Math.abs(ty - camY) > 400) {
            camX = tx;
            camY = ty;
        }
        c.drawColor(0xFF000000);
        hitObj.clear();
        hitRect.clear();

        float shake = g.shake > 0 ? (float) Math.sin(t * 70) * g.shake * 14 : 0;
        // sichtbarer Bereich
        float[] w0 = toWorld(0, 0), w1 = toWorld(viewW, 0), w2 = toWorld(0, viewH), w3 = toWorld(viewW, viewH);
        int minX = (int) Math.floor(Math.min(Math.min(w0[0], w1[0]), Math.min(w2[0], w3[0]))) - 2;
        int maxX = (int) Math.ceil(Math.max(Math.max(w0[0], w1[0]), Math.max(w2[0], w3[0]))) + 3;
        int minY = (int) Math.floor(Math.min(Math.min(w0[1], w1[1]), Math.min(w2[1], w3[1]))) - 2;
        int maxY = (int) Math.ceil(Math.max(Math.max(w0[1], w1[1]), Math.max(w2[1], w3[1]))) + 3;
        minX = Math.max(0, minX);
        minY = Math.max(0, minY);
        maxX = Math.min(L.w - 1, maxX);
        maxY = Math.min(L.h - 1, maxY);

        c.save();
        c.translate(viewW / 2f + shake, viewH / 2f);
        c.scale(zoom, zoom);
        c.translate(-camX, -camY);

        // ---- Böden ----
        for (int y = minY; y <= maxY; y++)
            for (int x = minX; x <= maxX; x++) {
                int i = y * L.w + x;
                if (!L.seen[i]) continue;
                byte tt = L.tiles[i];
                Bitmap b;
                if (tt == Level.FLOOR) b = art.floor(L.theme, L.var[i]);
                else if (tt == Level.GRASS) b = art.grass(L.var[i]);
                else if (tt == Level.ROAD) b = art.road(L.var[i]);
                else if (tt == Level.DOWN) b = art.stairs(L.theme, true);
                else if (tt == Level.UP) b = art.stairs(L.theme, false);
                else continue;
                c.drawBitmap(b, bx(x, y) - Art.BW / 2f, by(x, y) - 1, bmp);
            }

        // ---- flache Dinge: Deko, Leichen, Beute ----
        for (Prop pr : L.props) {
            if (pr.kind < Prop.BONES || pr.kind >= Prop.WELL) continue;
            if (!visibleTile(L, pr.tx, pr.ty, minX, maxX, minY, maxY)) continue;
            if (pr.kind == Prop.COBWEB) continue;
            c.save();
            c.translate(bx(pr.tx + 0.5f, pr.ty + 0.5f), by(pr.tx + 0.5f, pr.ty + 0.5f));
            art.prop(c, pr, L.theme, t);
            c.restore();
        }
        for (Monster m : L.monsters) {
            if (m.alive()) continue;
            if (!visibleTile(L, (int) m.x, (int) m.y, minX, maxX, minY, maxY)) continue;
            c.save();
            c.translate(bx(m.x, m.y), by(m.x, m.y));
            art.monster(c, m, t);
            c.restore();
        }
        for (Loot l : L.loot) {
            if (!visibleTile(L, (int) l.x, (int) l.y, minX, maxX, minY, maxY)) continue;
            c.save();
            float drop = l.dropT > 0 ? (float) Math.sin(l.dropT / 0.5f * Math.PI) * 30 : 0;
            c.translate(bx(l.x, l.y), by(l.x, l.y) - drop);
            art.lootOnGround(c, l, t);
            c.restore();
        }

        // ---- stehende Dinge sortieren ----
        order.clear();
        orderObj.clear();
        for (int y = minY; y <= maxY; y++)
            for (int x = minX; x <= maxX; x++) {
                int i = y * L.w + x;
                if (!L.seen[i] || !L.wallVisible(x, y)) continue;
                add(x + y + 1f, new int[]{x, y});
            }
        for (Prop pr : L.props) {
            if (pr.kind >= Prop.BONES && pr.kind < Prop.WELL && pr.kind != Prop.COBWEB) continue;
            if (!visibleTile(L, pr.tx, pr.ty, minX, maxX, minY, maxY)) continue;
            add(pr.tx + pr.ty + 1f + (pr.kind == Prop.COBWEB ? -0.6f : 0), pr);
        }
        for (Monster m : L.monsters) {
            if (!m.alive()) continue;
            if (!visibleTile(L, (int) m.x, (int) m.y, minX, maxX, minY, maxY)) continue;
            if (Game.dist(m.x, m.y, h.x, h.y) > 11f) continue;
            add(m.x + m.y, m);
        }
        for (Shot s : L.shots) add(s.x + s.y, s);
        add(h.x + h.y, h);
        if (L.depth == 0) {
            add(L.npcX + L.npcY + 1f, "npc");
            if (g.portalLevel != null) add(Game.TOWN_PORTAL_X + Game.TOWN_PORTAL_Y, "portal");
        }
        for (int[] tor : L.torches) {
            if (!L.seen[tor[1] * L.w + tor[0]]) continue;
            add(tor[0] + tor[1] + 1.05f, tor);
        }
        idx.clear();
        for (int i = 0; i < order.size(); i++) idx.add(i);
        Collections.sort(idx, (a, b) -> Float.compare(order.get(a)[0], order.get(b)[0]));
        float hk = h.x + h.y, hd = h.x - h.y;
        for (int ii : idx) {
            Object o = orderObj.get(ii);
            if (o instanceof int[]) {
                int[] a = (int[]) o;
                if (a.length == 2) drawWall(c, L, a[0], a[1], hk, hd);
                else drawTorch(c, a, t);
            } else if (o instanceof Prop) {
                Prop pr = (Prop) o;
                float px = pr.tx + 0.5f, py = pr.ty + 0.5f;
                c.save();
                c.translate(bx(px, py), by(px, py));
                boolean tall = pr.kind == Prop.PILLAR || pr.kind == Prop.TREE;
                if (tall && px + py > hk && px + py - hk < 4 && Math.abs((px - py) - hd) < 2.5f) {
                    c.saveLayerAlpha(-80, -220, 80, 20, 90);
                    art.prop(c, pr, L.theme, t);
                    c.restore();
                } else art.prop(c, pr, L.theme, t);
                c.restore();
                if (pr.shakeT > 0) pr.shakeT -= dt;
                if (pr.usable()) hit(pr, bx(px, py), by(px, py) - 20, 34);
                if (pr.kind == Prop.WELL || pr.kind == Prop.STALL) hit(pr, bx(px, py), by(px, py) - 30, 46);
            } else if (o instanceof Monster) {
                Monster m = (Monster) o;
                c.save();
                c.translate(bx(m.x, m.y), by(m.x, m.y));
                art.shadow(c, 0.8f * m.size());
                art.monster(c, m, t);
                c.restore();
                hit(m, bx(m.x, m.y), by(m.x, m.y) - 40 * m.size(), 42 * m.size());
            } else if (o instanceof Hero) {
                c.save();
                c.translate(bx(h.x, h.y), by(h.x, h.y));
                art.shadow(c, 0.95f);
                c.scale(1.15f, 1.15f);
                if (!g.dead) art.hero(c, h, t);
                else {
                    c.rotate(80);
                    art.hero(c, h, t);
                }
                c.restore();
            } else if (o instanceof Shot) {
                drawShot(c, (Shot) o, t);
            } else if ("npc".equals(o)) {
                float nx = L.npcX + 0.5f, ny = L.npcY + 0.5f;
                c.save();
                c.translate(bx(nx, ny), by(nx, ny));
                art.merchant(c, t);
                c.restore();
                hit("npc", bx(nx, ny), by(nx, ny) - 40, 44);
            } else if ("portal".equals(o)) {
                float nx = Game.TOWN_PORTAL_X, ny = Game.TOWN_PORTAL_Y;
                c.save();
                c.translate(bx(nx, ny), by(nx, ny));
                art.portal(c, t);
                c.restore();
                hit("portal", bx(nx, ny), by(nx, ny) - 50, 50);
            }
        }
        // ---- Partikel ----
        for (Fx f : g.fx) {
            if (f.kind == Fx.TEXT) continue;
            drawFx(c, f, t);
        }
        // Portal-Glühen beim Wirken
        c.restore();

        // ---- Licht und Dunkelheit ----
        drawLight(c, g, t);

        // ---- Schrift über allem ----
        labels.clear();
        float lightR = 7.5f;
        for (Loot l : L.loot) {
            if (l.kind == Loot.GOLD && Game.dist(l.x, l.y, h.x, h.y) > 3f) continue;
            if (Game.dist(l.x, l.y, h.x, h.y) > lightR) continue;
            String s = l.label();
            int col = l.kind == Loot.ITEM ? Art.rarityColor(l.item.rarity) : l.kind == Loot.GOLD ? 0xFFFFD040 : 0xFFE0E0E0;
            float ts = Math.max(11f, 15f * zoom);
            txt.setTextSize(ts);
            float w = txt.measureText(s) + ts * 0.8f;
            float x = sx(l.x, l.y), y = sy(l.x, l.y) - 26 * zoom;
            rf.set(x - w / 2, y - ts * 1.15f, x + w / 2, y + ts * 0.3f);
            for (int tries = 0; tries < 8; tries++) {
                boolean clash = false;
                for (RectF o : labels) if (RectF.intersects(o, rf)) clash = true;
                if (!clash) break;
                rf.offset(0, -ts * 1.5f);
            }
            labels.add(new RectF(rf));
            p.setColor(0xC0000000);
            c.drawRect(rf, p);
            txt.setColor(col);
            c.drawText(s, rf.centerX(), rf.bottom - ts * 0.35f, txt);
            hitObj.add(l);
            hitRect.add(new RectF(rf.left - 6, rf.top - 6, rf.right + 6, rf.bottom + 6));
        }
        // Schwebende Zahlen
        for (Fx f : g.fx) {
            if (f.kind != Fx.TEXT) continue;
            float a = 1f - f.t / f.life;
            float ts = Math.max(12f, 20f * zoom) * (f.text.endsWith("!") ? 1.3f : 1f);
            txt.setTextSize(ts);
            float x = sx(f.x, f.y), y = sy(f.x, f.y) - (f.z * 50) * zoom;
            txt.setColor(0xFF000000);
            txt.setAlpha((int) (a * 200));
            c.drawText(f.text, x + 2, y + 2, txt);
            txt.setColor(f.color);
            txt.setAlpha((int) (a * 255));
            c.drawText(f.text, x, y, txt);
        }
        txt.setAlpha(255);
        // Namen in der Stadt
        if (L.depth == 0) {
            float ts = Math.max(11f, 14f * zoom);
            txt.setTextSize(ts);
            txt.setColor(0xFFD8C8A0);
            float nx = L.npcX + 0.5f, ny = L.npcY + 0.5f;
            if (Game.dist(nx, ny, h.x, h.y) < 8) c.drawText("Hilde, Händlerin", sx(nx, ny), sy(nx, ny) - 100 * zoom, txt);
            if (Game.dist(L.downX, L.downY, h.x, h.y) < 8) c.drawText("Eingang zur Gruft", sx(L.downX + 1, L.downY - 1), sy(L.downX + 1, L.downY - 1) - 30 * zoom, txt);
            if (Game.dist(16.5f, 17.5f, h.x, h.y) < 6) c.drawText("Brunnen", sx(16.5f, 17.5f), sy(16.5f, 17.5f) - 105 * zoom, txt);
            if (g.portalLevel != null && Game.dist(Game.TOWN_PORTAL_X, Game.TOWN_PORTAL_Y, h.x, h.y) < 8) {
                txt.setColor(0xFF90C0FF);
                c.drawText("Portal – Ebene " + g.portalDepth, sx(Game.TOWN_PORTAL_X, Game.TOWN_PORTAL_Y), sy(Game.TOWN_PORTAL_X, Game.TOWN_PORTAL_Y) - 110 * zoom, txt);
            }
        } else if (L.downX >= 0 && Game.dist(L.downX, L.downY, h.x, h.y) < 6 && L.seen[(L.downY - 1) * L.w + L.downX]) {
            float ts = Math.max(11f, 14f * zoom);
            txt.setTextSize(ts);
            txt.setColor(L.bossAlive ? 0xFFFF6040 : 0xFFD8C8A0);
            c.drawText(L.bossAlive ? "Abgang (versiegelt)" : "Abgang zur Ebene " + (L.depth + 1), sx(L.downX + 1, L.downY - 0.5f), sy(L.downX + 1, L.downY - 0.5f) - 20 * zoom, txt);
        }
        if (L.depth > 0 && Game.dist(L.upX, L.upY, h.x, h.y) < 5) {
            float ts = Math.max(11f, 14f * zoom);
            txt.setTextSize(ts);
            txt.setColor(0xFFD8C8A0);
            c.drawText("Aufgang nach Rabenfurt", sx(L.upX + 1, L.upY - 0.5f), sy(L.upX + 1, L.upY - 0.5f) - 20 * zoom, txt);
        }
        // Elite-Namen
        for (Monster m : L.monsters) {
            if (!m.alive() || !(m.elite || m.boss) || Game.dist(m.x, m.y, h.x, h.y) > 6.5f) continue;
            float ts = Math.max(10f, 13f * zoom);
            txt.setTextSize(ts);
            txt.setColor(m.boss ? 0xFFFF9030 : 0xFF8AA8FF);
            c.drawText(m.name, sx(m.x, m.y), sy(m.x, m.y) - (m.size() * 100 + 10) * zoom, txt);
        }
    }

    private void add(float key, Object o) {
        order.add(new float[]{key});
        orderObj.add(o);
    }

    private boolean visibleTile(Level L, int x, int y, int minX, int maxX, int minY, int maxY) {
        if (x < minX || x > maxX || y < minY || y > maxY) return false;
        return L.seen[y * L.w + x];
    }

    private void hit(Object o, float bxc, float byc, float r) {
        float x = (bxc - camX) * zoom + viewW / 2f, y = (byc - camY) * zoom + viewH / 2f;
        float rr = Math.max(r * zoom, viewH * 0.045f);
        hitObj.add(o);
        hitRect.add(new RectF(x - rr, y - rr * 1.2f, x + rr, y + rr * 1.2f));
    }

    private void drawWall(Canvas c, Level L, int x, int y, float hk, float hd) {
        byte t = L.tiles[y * L.w + x];
        Bitmap b;
        int hgt;
        if (t == Level.HOUSE) {
            boolean maus = L.depth == 0 && y <= 5 && x >= 15 && x <= 18;
            b = art.house(maus ? 2 : ((x * 7 + y * 3) % 5 == 0 ? 1 : 0));
            hgt = maus ? Art.WH + 10 : Art.HOUSE_H;
        } else if (t == Level.PALISADE) {
            b = art.palisade();
            hgt = Art.WH - 10 + 14;
        } else {
            b = art.wall(L.theme, (x * 3 + y * 5) & 3);
            hgt = Art.WH;
        }
        float left = bx(x, y) - Art.BW / 2f, top = by(x, y) - 1 - hgt;
        float key = x + y + 1;
        float d = (x + 0.5f) - (y + 0.5f);
        if (key > hk + 0.2f && key - hk < 4.5f && Math.abs(d - hd) < 3.2f) {
            fade.setAlpha(70);
            c.drawBitmap(b, left, top, fade);
        } else c.drawBitmap(b, left, top, bmp);
    }

    private void drawTorch(Canvas c, int[] tor, float t) {
        float wx, wy;
        if (tor[2] == 1) {
            wx = tor[0] + 0.5f;
            wy = tor[1] + 1f;
        } else {
            wx = tor[0] + 1f;
            wy = tor[1] + 0.5f;
        }
        c.save();
        c.translate(bx(wx, wy), by(wx, wy) - Art.WH * 0.5f);
        art.torch(c, t, tor[0] * 3 + tor[1]);
        c.restore();
    }

    private void drawShot(Canvas c, Shot s, float t) {
        float x = bx(s.x, s.y), y = by(s.x, s.y) - 45;
        float vx = bx(s.vx, s.vy), vy = by(s.vx, s.vy);
        float len = (float) Math.sqrt(vx * vx + vy * vy);
        vx /= len;
        vy /= len;
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeCap(Paint.Cap.ROUND);
        if (s.kind == Shot.ARROW) {
            p.setStrokeWidth(2.5f);
            p.setColor(0xFF8A6A40);
            c.drawLine(x - vx * 24, y - vy * 24, x, y, p);
            p.setColor(0xFFD0D0D0);
            c.drawLine(x, y, x + vx * 6, y + vy * 6, p);
        } else if (s.kind == Shot.BONE) {
            p.setStrokeWidth(6);
            p.setColor(0xFFE8E0C8);
            c.drawLine(x - vx * 28, y - vy * 28, x + vx * 8, y + vy * 8, p);
            p.setStyle(Paint.Style.FILL);
            p.setColor(0x60C080FF);
            c.drawCircle(x, y, 14, p);
        } else {
            p.setStyle(Paint.Style.FILL);
            p.setColor(0x80FF4010);
            c.drawCircle(x, y, 16, p);
            p.setColor(0xFFFF9020);
            c.drawCircle(x, y, 9, p);
            p.setColor(0xFFFFF0A0);
            c.drawCircle(x, y, 4, p);
        }
        p.setStyle(Paint.Style.FILL);
    }

    private void drawFx(Canvas c, Fx f, float t) {
        float a = 1f - f.t / f.life;
        float x = bx(f.x, f.y), y = by(f.x, f.y) - f.z * 50;
        p.setStyle(Paint.Style.FILL);
        switch (f.kind) {
            case Fx.RING: {
                float r = f.size * (0.3f + 0.7f * f.t / f.life);
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(6);
                p.setColor(f.color);
                p.setAlpha((int) (a * 200));
                rf.set(bx(f.x, f.y) - r * 90, by(f.x, f.y) - r * 45 - 20, bx(f.x, f.y) + r * 90, by(f.x, f.y) + r * 45 - 20);
                c.drawOval(rf, p);
                p.setStyle(Paint.Style.FILL);
                break;
            }
            case Fx.LEVEL: {
                float r = 30 + f.t * 60;
                p.setColor(Color.argb((int) (a * 160), 255, 220, 100));
                rf.set(x - r, y - r * 2.4f - 60, x + r, y);
                c.drawOval(rf, p);
                for (int i = 0; i < 8; i++) {
                    double an = i * Math.PI / 4 + f.t * 3;
                    p.setColor(Color.argb((int) (a * 255), 255, 240, 160));
                    c.drawCircle(x + (float) Math.cos(an) * r, y - 50 - f.t * 80 + (float) Math.sin(an) * r * 0.4f, 4, p);
                }
                break;
            }
            case Fx.SOUL:
                p.setColor(Color.argb((int) (a * 180), 180, 220, 255));
                c.drawCircle(x, y - 40, 10 + f.t * 10, p);
                break;
            case Fx.PORTAL:
                p.setColor(Color.argb((int) (a * 255), 120, 180, 255));
                c.drawCircle(x, y - 30, 4, p);
                break;
            case Fx.HEAL:
                p.setColor(f.color);
                p.setAlpha((int) (a * 255));
                c.drawCircle(x, y - 40, 3 * f.size + 1, p);
                break;
            case Fx.FIRE:
                p.setColor(Color.argb((int) (a * 220), 255, (int) (120 + a * 100), 30));
                c.drawCircle(x, y, 6 * f.size + 2, p);
                break;
            default:
                p.setColor(f.color);
                p.setAlpha((int) (Math.min(1f, a * 2) * 255));
                float s = f.kind == Fx.BONE ? 2.6f : f.kind == Fx.DUST ? 3.5f : 2.2f;
                c.drawCircle(x, y, s * (f.size + 0.4f), p);
                break;
        }
        p.setAlpha(255);
    }

    // =====================================================================
    // Licht
    // =====================================================================

    private void drawLight(Canvas c, Game g, float t) {
        int dw = Math.max(1, viewW / 4), dh = Math.max(1, viewH / 4);
        if (dark == null || dark.getWidth() != dw || dark.getHeight() != dh) {
            dark = Bitmap.createBitmap(dw, dh, Bitmap.Config.ARGB_8888);
            darkC = new Canvas(dark);
        }
        Level L = g.level;
        int base = L.depth == 0 ? 175 : 248;
        dark.eraseColor(Color.argb(base, 0, 0, 0));
        Hero h = g.hero;
        float flick = 1f + (float) Math.sin(t * 7) * 0.02f + (float) Math.sin(t * 13.3f) * 0.015f;
        float heroR = (L.depth == 0 ? 9f : 5.4f) * flick;
        light(h.x, h.y, heroR, 1f);
        for (int[] tor : L.torches) {
            float lx = tor[2] == 1 ? tor[0] + 0.5f : tor[0] + 1.4f, ly = tor[2] == 1 ? tor[1] + 1.4f : tor[1] + 0.5f;
            if (!L.seen[tor[1] * L.w + tor[0]]) continue;
            float f = 1f + (float) Math.sin(t * 9 + tor[0]) * 0.06f;
            light(lx, ly, 3.6f * f, 0.85f);
            warm(c, lx, ly, 3.2f * f, 70);
        }
        for (Prop pr : L.props) {
            if (pr.kind == Prop.CANDLES || pr.kind == Prop.CAMPFIRE) {
                if (!L.seen[pr.ty * L.w + pr.tx]) continue;
                float f = 1f + (float) Math.sin(t * 11 + pr.tx) * 0.07f;
                float r = pr.kind == Prop.CAMPFIRE ? 5f : 2.4f;
                light(pr.tx + 0.5f, pr.ty + 0.5f, r * f, 0.9f);
                warm(c, pr.tx + 0.5f, pr.ty + 0.5f, r * 0.9f * f, 80);
            }
        }
        for (Shot s : L.shots) if (s.kind != Shot.ARROW) {
            light(s.x, s.y, 2.2f, 0.8f);
            warm(c, s.x, s.y, 1.8f, 120);
        }
        if (L.depth == 0 && g.portalLevel != null) light(Game.TOWN_PORTAL_X, Game.TOWN_PORTAL_Y, 3f, 0.8f);
        if (L.depth == 0) {
            // erleuchtete Fenster und Mausoleum-Fackeln
            light(16.5f, 8f, 3f, 0.6f);
        }
        if (L.depth > 0 && L.downX >= 0 && L.seen[L.downY * L.w + L.downX]) light(L.downX + 1, L.downY, 1.8f, 0.5f);
        src.set(0, 0, dw, dh);
        dst.set(0, 0, viewW, viewH);
        c.drawBitmap(dark, src, dst, bmp);
        // Vignette
        if (L.depth > 0) {
            p.setColor(0xFFFFFFFF);
            p.setShader(new RadialGradient(viewW / 2f, viewH / 2f, Math.max(viewW, viewH) * 0.7f, 0x00000000, 0x90000000, Shader.TileMode.CLAMP));
            c.drawRect(0, 0, viewW, viewH, p);
            p.setShader(null);
        }
        if (g.dead) {
            p.setColor(Color.argb((int) Math.min(150, g.deadT * 80), 80, 0, 0));
            c.drawRect(0, 0, viewW, viewH, p);
        }
        if (h.hurtT > 0) {
            p.setColor(0xFFFFFFFF);
            p.setShader(new RadialGradient(viewW / 2f, viewH / 2f, Math.max(viewW, viewH) * 0.65f, 0x00000000, Color.argb((int) (h.hurtT * 300), 160, 0, 0), Shader.TileMode.CLAMP));
            c.drawRect(0, 0, viewW, viewH, p);
            p.setShader(null);
        }
        if (h.life < h.maxLife * 0.25f && !g.dead) {
            int a = (int) (60 + Math.sin(t * 6) * 40);
            p.setColor(0xFFFFFFFF);
            p.setShader(new RadialGradient(viewW / 2f, viewH / 2f, Math.max(viewW, viewH) * 0.6f, 0x00000000, Color.argb(a, 160, 0, 0), Shader.TileMode.CLAMP));
            c.drawRect(0, 0, viewW, viewH, p);
            p.setShader(null);
        }
    }

    /** Ein Loch in die Dunkelheit schneiden (elliptisch wegen der Schrägansicht). */
    private void light(float wx, float wy, float radiusTiles, float strength) {
        float x = sx(wx, wy) / 4f, y = (sy(wx, wy) - 30 * zoom) / 4f;
        float r = radiusTiles * 90.5f * zoom / 4f;
        if (x + r < 0 || y + r * 0.5f < 0 || x - r > dark.getWidth() || y - r * 0.5f > dark.getHeight()) return;
        int a = (int) (255 * strength);
        lightPaint.setShader(new RadialGradient(0, 0, r, new int[]{Color.argb(a, 0, 0, 0), Color.argb((int) (a * 0.75f), 0, 0, 0), 0x00000000}, new float[]{0f, 0.45f, 1f}, Shader.TileMode.CLAMP));
        darkC.save();
        darkC.translate(x, y);
        darkC.scale(1f, 0.55f);
        darkC.drawCircle(0, 0, r, lightPaint);
        darkC.restore();
    }

    private void warm(Canvas c, float wx, float wy, float radiusTiles, int alpha) {
        float x = sx(wx, wy), y = sy(wx, wy) - 30 * zoom;
        float r = radiusTiles * 90.5f * zoom;
        if (x + r < 0 || x - r > viewW || y + r < 0 || y - r > viewH) return;
        glow.setShader(new RadialGradient(0, 0, r, Color.argb(alpha, 255, 130, 40), 0x00000000, Shader.TileMode.CLAMP));
        c.save();
        c.translate(x, y);
        c.scale(1f, 0.55f);
        c.drawCircle(0, 0, r, glow);
        c.restore();
    }

    // =====================================================================
    // Karte
    // =====================================================================

    public void drawMap(Canvas c, Game g, float cx, float cy, float size, boolean big, float dt) {
        Level L = g.level;
        miniT -= dt;
        if (mini == null || miniLevel != L || mini.getWidth() != L.w || miniT <= 0) {
            if (mini == null || mini.getWidth() != L.w || mini.getHeight() != L.h) mini = Bitmap.createBitmap(L.w, L.h, Bitmap.Config.ARGB_8888);
            int[] px = new int[L.w * L.h];
            for (int i = 0; i < px.length; i++) {
                if (!L.seen[i]) continue;
                byte t = L.tiles[i];
                int x = i % L.w, y = i / L.w;
                if (t == Level.DOWN || t == Level.UP) px[i] = 0xFFFFD050;
                else if (L.ground(x, y)) px[i] = L.depth == 0 ? (t == Level.ROAD ? 0xA0807060 : 0x80405030) : 0x90706050;
                else if (L.wallVisible(x, y)) px[i] = t == Level.HOUSE ? 0xF0A08060 : 0xF0C8B890;
            }
            mini.setPixels(px, 0, L.w, 0, 0, L.w, L.h);
            miniLevel = L;
            miniT = 0.5f;
        }
        c.save();
        c.translate(cx, cy);
        if (!big) {
            p.setColor(0xA0000000);
            rf.set(-size * 0.75f, -size * 0.42f, size * 0.75f, size * 0.42f);
            c.drawRoundRect(rf, 12, 12, p);
            c.clipRect(rf);
        }
        float scale = big ? size / Math.max(L.w, L.h) * 1.4f : size / 26f;
        c.scale(1f, 0.5f);
        c.rotate(45);
        float hx = g.hero.x, hy = g.hero.y;
        if (big) {
            hx = L.w / 2f;
            hy = L.h / 2f;
        }
        c.scale(scale, scale);
        c.translate(-hx, -hy);
        src.set(0, 0, L.w, L.h);
        rf.set(0, 0, L.w, L.h);
        Paint mp = new Paint();
        mp.setFilterBitmap(false);
        c.drawBitmap(mini, src, rf, mp);
        p.setColor(0xFFFF3030);
        c.drawCircle(g.hero.x, g.hero.y, Math.max(0.7f, 5f / scale), p);
        if (L.depth == 0 && g.portalLevel != null) {
            p.setColor(0xFF60A0FF);
            c.drawCircle(Game.TOWN_PORTAL_X, Game.TOWN_PORTAL_Y, Math.max(0.6f, 4f / scale), p);
        }
        c.restore();
    }
}
