package de.spiasm.nachtgruft;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;

import java.util.Random;

/** Erzeugt alle Bilder rechnerisch: Böden, Wände, Figuren, Gegenstände. */
public class Art {
    public static final int TW = 128, TH = 64, WH = 92, HOUSE_H = 118;
    public static final int BW = TW + 2, BH_FLOOR = TH + 2;

    private final Bitmap[][] floors = new Bitmap[4][8];
    private final Bitmap[][] walls = new Bitmap[4][4];
    private final Bitmap[] grass = new Bitmap[8], road = new Bitmap[8];
    private Bitmap house, houseWin, mausoleum, palisade;
    private final Bitmap[] down = new Bitmap[4], up = new Bitmap[4];

    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint ps = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final RectF rf = new RectF();

    public Art() {
        ps.setStyle(Paint.Style.STROKE);
        ps.setStrokeCap(Paint.Cap.ROUND);
        ps.setStrokeJoin(Paint.Join.ROUND);
    }

    // =====================================================================
    // Kacheln
    // =====================================================================

    static final int[][] FLOOR_COL = {
            {0xFF3A4A2C, 0xFF000000}, // Stadt (nicht benutzt)
            {0xFF4C463C, 0xFF2A2620}, // Gruft
            {0xFF3E4652, 0xFF22262E}, // Katakomben
            {0xFF4E2C26, 0xFF2A1410}, // Blutgewölbe
    };
    static final int[][] WALL_COL = {
            {0xFF5A5040, 0xFF3A3428, 0xFF262018},
            {0xFF5E574C, 0xFF3E3930, 0xFF1E1B16},
            {0xFF525C6A, 0xFF343C48, 0xFF181C24},
            {0xFF5E3028, 0xFF3C1C16, 0xFF1C0C08},
    };

    public Bitmap floor(int theme, int v) {
        if (theme == 0) return grass(v);
        Bitmap b = floors[theme][v & 7];
        if (b == null) b = floors[theme][v & 7] = makeFloor(theme, v & 7);
        return b;
    }

    public Bitmap grass(int v) {
        Bitmap b = grass[v & 7];
        if (b == null) b = grass[v & 7] = makeGrass(v & 7);
        return b;
    }

    public Bitmap road(int v) {
        Bitmap b = road[v & 7];
        if (b == null) b = road[v & 7] = makeRoad(v & 7);
        return b;
    }

    public Bitmap wall(int theme, int v) {
        if (theme == 0) return palisade();
        Bitmap b = walls[theme][v & 3];
        if (b == null) b = walls[theme][v & 3] = makeWall(theme, v & 3);
        return b;
    }

    public Bitmap house(int kind) {
        if (kind == 2) {
            if (mausoleum == null) mausoleum = makeHouse(2);
            return mausoleum;
        }
        if (kind == 1) {
            if (houseWin == null) houseWin = makeHouse(1);
            return houseWin;
        }
        if (house == null) house = makeHouse(0);
        return house;
    }

    public Bitmap palisade() {
        if (palisade == null) palisade = makePalisade();
        return palisade;
    }

    public Bitmap stairs(int theme, boolean isDown) {
        Bitmap[] arr = isDown ? down : up;
        if (arr[theme] == null) arr[theme] = makeStairs(theme, isDown);
        return arr[theme];
    }

    /** Punkt im Kachel-Bitmap aus (u,v) 0..1. */
    private static float fx(float u, float v) {
        return (u - v) * TW / 2f + BW / 2f;
    }

    private static float fy(float u, float v, float top) {
        return (u + v) * TH / 2f + top;
    }

    private void diamond(Path pa, float top) {
        pa.reset();
        pa.moveTo(fx(0, 0), fy(0, 0, top) - 0.6f);
        pa.lineTo(fx(1, 0) + 0.8f, fy(1, 0, top));
        pa.lineTo(fx(1, 1), fy(1, 1, top) + 0.6f);
        pa.lineTo(fx(0, 1) - 0.8f, fy(0, 1, top));
        pa.close();
    }

    private void quad(Path pa, float u0, float v0, float u1, float v1, float top, float inset) {
        pa.reset();
        pa.moveTo(fx(u0 + inset, v0 + inset), fy(u0 + inset, v0 + inset, top));
        pa.lineTo(fx(u1 - inset, v0 + inset), fy(u1 - inset, v0 + inset, top));
        pa.lineTo(fx(u1 - inset, v1 - inset), fy(u1 - inset, v1 - inset, top));
        pa.lineTo(fx(u0 + inset, v1 - inset), fy(u0 + inset, v1 - inset, top));
        pa.close();
    }

    static int shade(int c, float f) {
        int r = Math.max(0, Math.min(255, (int) (Color.red(c) * f)));
        int g = Math.max(0, Math.min(255, (int) (Color.green(c) * f)));
        int b = Math.max(0, Math.min(255, (int) (Color.blue(c) * f)));
        return Color.argb(Color.alpha(c), r, g, b);
    }

    static int mix(int a, int b, float t) {
        return Color.argb(255, (int) (Color.red(a) + (Color.red(b) - Color.red(a)) * t),
                (int) (Color.green(a) + (Color.green(b) - Color.green(a)) * t),
                (int) (Color.blue(a) + (Color.blue(b) - Color.blue(a)) * t));
    }

    private Bitmap makeFloor(int theme, int v) {
        Bitmap b = Bitmap.createBitmap(BW, BH_FLOOR, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        Random r = new Random(theme * 100 + v);
        int base = FLOOR_COL[theme][0], joint = FLOOR_COL[theme][1];
        diamond(path, 1);
        p.setShader(null);
        p.setStyle(Paint.Style.FILL);
        p.setColor(joint);
        c.drawPath(path, p);
        int n = v < 3 ? 2 : v < 6 ? 3 : 2;
        boolean offset = v == 6 || v == 7;
        for (int i = 0; i < n; i++)
            for (int j = 0; j < n; j++) {
                float u0 = i / (float) n, u1 = (i + 1) / (float) n;
                float v0 = j / (float) n, v1 = (j + 1) / (float) n;
                if (offset && j % 2 == 1) {
                    u0 += 0.5f / n;
                    u1 += 0.5f / n;
                    if (u1 > 1.001f) u1 = 1;
                }
                quad(path, u0, v0, u1, v1, 1, 0.025f);
                p.setColor(shade(base, 0.82f + r.nextFloat() * 0.3f));
                c.drawPath(path, p);
                // Lichtkante oben
                ps.setStrokeWidth(1.2f);
                ps.setColor(shade(base, 1.25f));
                ps.setAlpha(70);
                c.drawLine(fx(u0 + 0.03f, v0 + 0.03f), fy(u0 + 0.03f, v0 + 0.03f, 1), fx(u1 - 0.03f, v0 + 0.03f), fy(u1 - 0.03f, v0 + 0.03f, 1), ps);
            }
        // Körnung
        c.save();
        diamond(path, 1);
        c.clipPath(path);
        for (int k = 0; k < 90; k++) {
            float u = r.nextFloat(), w = r.nextFloat();
            p.setColor(r.nextBoolean() ? 0x22000000 : 0x14FFFFFF);
            c.drawCircle(fx(u, w), fy(u, w, 1), 0.6f + r.nextFloat() * 1.4f, p);
        }
        // Risse
        if (r.nextFloat() < 0.5f) {
            ps.setColor(0x66000000);
            ps.setStrokeWidth(1.2f);
            float u = 0.2f + r.nextFloat() * 0.6f, w = 0.2f + r.nextFloat() * 0.6f;
            path.reset();
            path.moveTo(fx(u, w), fy(u, w, 1));
            for (int k = 0; k < 4; k++) {
                u += (r.nextFloat() - 0.5f) * 0.2f;
                w += (r.nextFloat() - 0.3f) * 0.15f;
                path.lineTo(fx(u, w), fy(u, w, 1));
            }
            c.drawPath(path, ps);
        }
        // Moos / Blutflecken
        if (r.nextFloat() < 0.3f) {
            p.setColor(theme == 3 ? 0x40600000 : theme == 2 ? 0x2840A0A0 : 0x30405020);
            float u = r.nextFloat(), w = r.nextFloat();
            c.drawOval(new RectF(fx(u, w) - 14, fy(u, w, 1) - 6, fx(u, w) + 14, fy(u, w, 1) + 6), p);
        }
        c.restore();
        return b;
    }

    private Bitmap makeGrass(int v) {
        Bitmap b = Bitmap.createBitmap(BW, BH_FLOOR, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        Random r = new Random(500 + v);
        diamond(path, 1);
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xFF27321E);
        c.drawPath(path, p);
        c.save();
        c.clipPath(path);
        for (int k = 0; k < 14; k++) {
            float u = r.nextFloat(), w = r.nextFloat();
            p.setColor(r.nextBoolean() ? 0x30182010 : 0x203A4A28);
            c.drawOval(new RectF(fx(u, w) - 16, fy(u, w, 1) - 7, fx(u, w) + 16, fy(u, w, 1) + 7), p);
        }
        ps.setStrokeWidth(1.2f);
        for (int k = 0; k < 120; k++) {
            float u = r.nextFloat(), w = r.nextFloat();
            float x = fx(u, w), y = fy(u, w, 1);
            ps.setColor(r.nextBoolean() ? 0xFF3A4A2A : 0xFF1E2816);
            c.drawLine(x, y, x + (r.nextFloat() - 0.5f) * 3, y - 2 - r.nextFloat() * 4, ps);
        }
        if (v == 3 || v == 6) {
            // kleine Steine / Blümchen
            for (int k = 0; k < 3; k++) {
                float u = r.nextFloat(), w = r.nextFloat();
                p.setColor(v == 3 ? 0xFF6A665A : 0xFF8A8AA8);
                c.drawCircle(fx(u, w), fy(u, w, 1), 1.8f, p);
            }
        }
        c.restore();
        return b;
    }

    private Bitmap makeRoad(int v) {
        Bitmap b = Bitmap.createBitmap(BW, BH_FLOOR, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        Random r = new Random(700 + v);
        diamond(path, 1);
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xFF2E2A22);
        c.drawPath(path, p);
        c.save();
        c.clipPath(path);
        for (int i = 0; i < 6; i++)
            for (int j = 0; j < 6; j++) {
                float u = (i + 0.5f + (r.nextFloat() - 0.5f) * 0.3f) / 6f, w = (j + 0.5f + (r.nextFloat() - 0.5f) * 0.3f) / 6f;
                float x = fx(u, w), y = fy(u, w, 1);
                p.setColor(shade(0xFF5A5446, 0.7f + r.nextFloat() * 0.45f));
                c.drawOval(new RectF(x - 8, y - 4, x + 8, y + 4), p);
                p.setColor(0x18FFFFFF);
                c.drawOval(new RectF(x - 6, y - 4, x + 4, y + 1), p);
            }
        c.restore();
        return b;
    }

    /** Block-Bitmap: oben die Deckfläche, darunter linke und rechte Seite. */
    private Bitmap makeWall(int theme, int v) {
        int H = WH;
        Bitmap b = Bitmap.createBitmap(BW, BH_FLOOR + H, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        Random r = new Random(theme * 31 + v);
        int[] col = WALL_COL[theme];
        float top = 1;
        float Tx = fx(0, 0), Ty = fy(0, 0, top);
        float Rx = fx(1, 0), Ry = fy(1, 0, top);
        float Bx = fx(1, 1), By = fy(1, 1, top);
        float Lx = fx(0, 1), Ly = fy(0, 1, top);
        // linke Seite (Südwest)
        path.reset();
        path.moveTo(Lx, Ly);
        path.lineTo(Bx, By);
        path.lineTo(Bx, By + H);
        path.lineTo(Lx, Ly + H);
        path.close();
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xFFFFFFFF);
        p.setShader(new LinearGradient(0, Ly, 0, Ly + H, col[0], shade(col[0], 0.65f), Shader.TileMode.CLAMP));
        c.drawPath(path, p);
        p.setShader(null);
        bricks(c, Lx, Ly, Bx, By, H, col[0], r, v);
        // rechte Seite (Südost)
        path.reset();
        path.moveTo(Bx, By);
        path.lineTo(Rx, Ry);
        path.lineTo(Rx, Ry + H);
        path.lineTo(Bx, By + H);
        path.close();
        p.setColor(0xFFFFFFFF);
        p.setShader(new LinearGradient(0, Ry, 0, Ry + H, col[1], shade(col[1], 0.6f), Shader.TileMode.CLAMP));
        c.drawPath(path, p);
        p.setShader(null);
        bricks(c, Bx, By, Rx, Ry, H, col[1], r, v + 7);
        // Deckfläche
        diamond(path, top);
        p.setColor(col[2]);
        c.drawPath(path, p);
        c.save();
        c.clipPath(path);
        for (int k = 0; k < 30; k++) {
            float u = r.nextFloat(), w = r.nextFloat();
            p.setColor(r.nextBoolean() ? 0x30000000 : 0x18FFFFFF);
            c.drawCircle(fx(u, w), fy(u, w, top), 1 + r.nextFloat() * 3, p);
        }
        c.restore();
        // Kanten
        ps.setStrokeWidth(1.5f);
        ps.setColor(shade(col[0], 1.35f));
        ps.setAlpha(150);
        c.drawLine(Lx, Ly, Bx, By, ps);
        ps.setColor(shade(col[1], 1.3f));
        ps.setAlpha(110);
        c.drawLine(Bx, By, Rx, Ry, ps);
        ps.setColor(0x60000000);
        c.drawLine(Bx, By, Bx, By + H, ps);
        // Fuß dunkel
        p.setColor(0xFFFFFFFF);
        p.setShader(new LinearGradient(0, By + H - 14, 0, By + H, 0x00000000, 0x90000000, Shader.TileMode.CLAMP));
        path.reset();
        path.moveTo(Lx, Ly + H - 14);
        path.lineTo(Bx, By + H - 14);
        path.lineTo(Rx, Ry + H - 14);
        path.lineTo(Rx, Ry + H);
        path.lineTo(Bx, By + H);
        path.lineTo(Lx, Ly + H);
        path.close();
        c.drawPath(path, p);
        p.setShader(null);
        return b;
    }

    /** Ziegelreihen auf einer schrägen Fläche von (x0,y0) nach (x1,y1), Höhe h. */
    private void bricks(Canvas c, float x0, float y0, float x1, float y1, float h, int col, Random r, int v) {
        int rows = 6;
        float rh = h / rows;
        ps.setStrokeWidth(1.3f);
        for (int j = 0; j < rows; j++) {
            float oy = j * rh;
            // einzelne Steine leicht unterschiedlich
            int cols = 3;
            for (int i = 0; i < cols; i++) {
                float t0 = (i + ((j + v) % 2) * 0.5f) / cols, t1 = (i + 1 + ((j + v) % 2) * 0.5f) / cols;
                t0 = Math.max(0, Math.min(1, t0));
                t1 = Math.max(0, Math.min(1, t1));
                if (t1 - t0 < 0.02f) continue;
                path.reset();
                float ax = x0 + (x1 - x0) * t0, ay = y0 + (y1 - y0) * t0 + oy;
                float bx = x0 + (x1 - x0) * t1, by = y0 + (y1 - y0) * t1 + oy;
                path.moveTo(ax + 1, ay + 1);
                path.lineTo(bx - 1, by + 1);
                path.lineTo(bx - 1, by + rh - 1);
                path.lineTo(ax + 1, ay + rh - 1);
                path.close();
                p.setColor(r.nextBoolean() ? 0x1C000000 : 0x12FFFFFF);
                if (r.nextFloat() < 0.15f) p.setColor(0x30000000);
                c.drawPath(path, p);
                // senkrechte Fuge
                ps.setColor(0x70000000);
                c.drawLine(ax, ay, ax, ay + rh, ps);
            }
            ps.setColor(0x80000000);
            c.drawLine(x0, y0 + oy, x1, y1 + oy, ps);
            ps.setColor(0x22FFFFFF);
            c.drawLine(x0, y0 + oy + 1.5f, x1, y1 + oy + 1.5f, ps);
        }
    }

    private Bitmap makeHouse(int kind) {
        int H = kind == 2 ? WH + 10 : HOUSE_H;
        Bitmap b = Bitmap.createBitmap(BW, BH_FLOOR + H, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        Random r = new Random(900 + kind);
        float top = 1;
        float Rx = fx(1, 0), Ry = fy(1, 0, top);
        float Bx = fx(1, 1), By = fy(1, 1, top);
        float Lx = fx(0, 1), Ly = fy(0, 1, top);
        int left = kind == 2 ? 0xFF6A665E : 0xFF8A7E66;
        int right = kind == 2 ? 0xFF4A4740 : 0xFF625844;
        // Seiten
        path.reset();
        path.moveTo(Lx, Ly);
        path.lineTo(Bx, By);
        path.lineTo(Bx, By + H);
        path.lineTo(Lx, Ly + H);
        path.close();
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xFFFFFFFF);
        p.setShader(new LinearGradient(0, Ly, 0, Ly + H, left, shade(left, 0.6f), Shader.TileMode.CLAMP));
        c.drawPath(path, p);
        path.reset();
        path.moveTo(Bx, By);
        path.lineTo(Rx, Ry);
        path.lineTo(Rx, Ry + H);
        path.lineTo(Bx, By + H);
        path.close();
        p.setColor(0xFFFFFFFF);
        p.setShader(new LinearGradient(0, Ry, 0, Ry + H, right, shade(right, 0.6f), Shader.TileMode.CLAMP));
        c.drawPath(path, p);
        p.setShader(null);
        if (kind == 2) {
            bricks(c, Lx, Ly, Bx, By, H, left, r, 0);
            bricks(c, Bx, By, Rx, Ry, H, right, r, 1);
        } else {
            // Fachwerk
            ps.setStrokeWidth(5);
            ps.setColor(0xFF2C2014);
            float[][] faces = {{Lx, Ly, Bx, By}, {Bx, By, Rx, Ry}};
            for (float[] f : faces) {
                c.drawLine(f[0], f[1] + 3, f[2], f[3] + 3, ps);
                c.drawLine(f[0], f[1] + H * 0.5f, f[2], f[3] + H * 0.5f, ps);
                c.drawLine(f[0], f[1] + H - 3, f[2], f[3] + H - 3, ps);
                c.drawLine((f[0] + f[2]) / 2, (f[1] + f[3]) / 2, (f[0] + f[2]) / 2, (f[1] + f[3]) / 2 + H, ps);
                c.drawLine(f[0] + 3, f[1], f[0] + 3, f[1] + H, ps);
                c.drawLine(f[0], f[1] + H * 0.5f, (f[0] + f[2]) / 2, (f[1] + f[3]) / 2 + 4, ps);
            }
            if (kind == 1) {
                // erleuchtetes Fenster
                float wx = (Lx + Bx) / 2 - 16, wy = (Ly + By) / 2 + H * 0.62f;
                path.reset();
                path.moveTo(wx, wy - 4);
                path.lineTo(wx + 14, wy + 3);
                path.lineTo(wx + 14, wy + 21);
                path.lineTo(wx, wy + 14);
                path.close();
                p.setColor(0xFFFFC860);
                c.drawPath(path, p);
                ps.setStrokeWidth(2);
                ps.setColor(0xFF2C2014);
                c.drawPath(path, ps);
                c.drawLine(wx + 7, wy - 0.5f, wx + 7, wy + 17.5f, ps);
            }
        }
        // Dach / Deckfläche
        diamond(path, top);
        p.setColor(kind == 2 ? 0xFF2A2824 : 0xFF3A2620);
        c.drawPath(path, p);
        c.save();
        c.clipPath(path);
        ps.setStrokeWidth(1.5f);
        ps.setColor(kind == 2 ? 0x40000000 : 0x60180C08);
        for (int i = 1; i < 8; i++) {
            float u = i / 8f;
            c.drawLine(fx(u, 0), fy(u, 0, top), fx(u, 1), fy(u, 1, top), ps);
        }
        c.restore();
        ps.setStrokeWidth(1.5f);
        ps.setColor(0x50FFFFFF);
        c.drawLine(Lx, Ly, Bx, By, ps);
        return b;
    }

    private Bitmap makePalisade() {
        int H = WH - 10;
        Bitmap b = Bitmap.createBitmap(BW, BH_FLOOR + H + 14, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        Random r = new Random(1234);
        float top = 15;
        // Pfähle entlang der Diagonale durch die Kachel
        p.setStyle(Paint.Style.FILL);
        for (int i = 0; i < 9; i++) {
            float u = i / 8f;
            float x = fx(u, 1 - u), y = fy(u, 1 - u, top) + H;
            float w = 7;
            int col = shade(0xFF5A4028, 0.75f + r.nextFloat() * 0.4f);
            rf.set(x - w, y - H, x + w, y);
            p.setColor(col);
            c.drawRect(rf, p);
            path.reset();
            path.moveTo(x - w, y - H);
            path.lineTo(x, y - H - 12);
            path.lineTo(x + w, y - H);
            path.close();
            c.drawPath(path, p);
            p.setColor(0x40000000);
            c.drawRect(x + 2, y - H, x + w, y, p);
        }
        ps.setStrokeWidth(4);
        ps.setColor(0xFF2E2418);
        c.drawLine(fx(0, 1), fy(0, 1, top) + H * 0.3f, fx(1, 0), fy(1, 0, top) + H * 0.3f, ps);
        c.drawLine(fx(0, 1), fy(0, 1, top) + H * 0.75f, fx(1, 0), fy(1, 0, top) + H * 0.75f, ps);
        return b;
    }

    private Bitmap makeStairs(int theme, boolean isDown) {
        Bitmap b = Bitmap.createBitmap(BW, BH_FLOOR, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        int base = theme == 0 ? 0xFF5A564C : FLOOR_COL[theme][0];
        diamond(path, 1);
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xFF050404);
        c.drawPath(path, p);
        int n = 6;
        for (int i = 0; i < n; i++) {
            // Stufen von vorne (v=1) nach hinten (v=0)
            float v1 = 1f - i / (float) n, v0 = 1f - (i + 1) / (float) n;
            float f = isDown ? 1f - i / (float) n * 0.9f : 0.6f + i / (float) n * 0.6f;
            quad(path, 0.04f, v0, 0.96f, v1, 1, 0.0f);
            p.setColor(shade(base, f));
            c.drawPath(path, p);
            ps.setStrokeWidth(1.6f);
            ps.setColor(isDown ? 0xA0000000 : 0x60FFFFFF);
            c.drawLine(fx(0.04f, v0), fy(0.04f, v0, 1), fx(0.96f, v0), fy(0.96f, v0, 1), ps);
        }
        if (isDown) {
            diamond(path, 1);
            p.setColor(0xFFFFFFFF);
            p.setShader(new LinearGradient(fx(0.5f, 1), fy(0.5f, 1, 1), fx(0.5f, 0), fy(0.5f, 0, 1), 0x00000000, 0xE0000000, Shader.TileMode.CLAMP));
            c.drawPath(path, p);
            p.setShader(null);
        }
        return b;
    }

    // =====================================================================
    // Figuren
    // =====================================================================

    private void fill(int col) {
        p.setShader(null);
        p.setStyle(Paint.Style.FILL);
        p.setColor(col);
    }

    private void stroke(int col, float w) {
        ps.setShader(null);
        ps.setColor(col);
        ps.setStrokeWidth(w);
    }

    public void shadow(Canvas c, float size) {
        fill(0x70000000);
        rf.set(-26 * size, -9 * size, 26 * size, 9 * size);
        c.drawOval(rf, p);
    }

    /** Bildschirm-Richtung aus Welt-Richtung: [0] = nach rechts?, [1] = nach vorne? */
    static boolean faceRight(float dir) {
        return Math.cos(dir) - Math.sin(dir) >= 0;
    }

    static boolean faceFront(float dir) {
        return Math.cos(dir) + Math.sin(dir) >= -0.2f;
    }

    private void limb(Canvas c, float x0, float y0, float x1, float y1, float w, int col) {
        stroke(col, w);
        c.drawLine(x0, y0, x1, y1, ps);
    }

    /** Held: Krieger, ausführlich gezeichnet und animiert. Ursprung = Füße. */
    public void hero(Canvas c, Hero h, float t) {
        boolean right = faceRight(h.dir), front = faceFront(h.dir);
        fem = h.female;
        Item arm = h.equip[Item.ARMOR], helm = h.equip[Item.HELM], sh = h.equip[Item.SHIELD], wp = h.equip[Item.WEAPON];
        Item gl = h.equip[Item.GLOVES], bo = h.equip[Item.BOOTS], belt = h.equip[Item.BELT];
        c.save();
        if (!right) c.scale(-1, 1);

        // ---- Bewegung ----
        float ph = h.walkPhase * 2.2f;
        float walk = h.walking ? (float) Math.sin(ph) : 0;
        float walkC = h.walking ? (float) Math.cos(ph) : 0;
        float breathe = (float) Math.sin(t * 2.2f);
        float bob = h.walking ? Math.abs(walkC) * 3.2f - 1.5f : breathe * 0.7f;
        float atk = h.swingT > 0 ? 1f - h.swingT / 0.35f : -1f; // 0..1
        float lunge = atk >= 0 ? (float) Math.sin(atk * Math.PI) * 5 : 0;
        float lean = h.walking ? 5f : 0;
        if (atk >= 0) lean += (atk < 0.35f ? -6 : 10) * (float) Math.sin(atk * Math.PI);
        if (h.hurtT > 0) lean -= h.hurtT * 25;
        boolean casting = h.portalT > 0;

        int armorCol = arm == null ? 0xFF7A5A3A : armorColor(arm);
        boolean metal = arm != null && arm.base >= 3;
        boolean plate = arm != null && arm.base >= 5;
        int tabard = 0xFF7A1418;
        int pants = 0xFF3A3028;
        int bootCol = bo == null ? 0xFF4A3424 : bo.base >= 2 ? 0xFF8A8E94 : bo.base == 1 ? 0xFF3A2C22 : 0xFF5A4030;
        int gloveCol = gl == null ? 0xFFD0A07C : gl.base >= 1 ? 0xFF8A8E94 : 0xFF5A4030;
        int skin = 0xFFD9A884, skinDark = 0xFFB07A58;

        float hipY = -46 + bob;
        float hipX = lunge * 0.6f;

        // ---- Umhang (hinter dem Körper, wenn wir von vorn schauen) ----
        if (front) cape(c, hipX, hipY, walk, t, h.walking, false);

        // ---- Schildarm hinten (von vorn gesehen ist der linke Arm hinten) ----
        float shX = hipX - 9, shY = hipY - 31;
        if (!front) {
            float a1 = 0.25f - walk * 0.35f;
            arm2(c, shX, shY, a1, 0.5f, Art.shade(armorCol, 0.7f), Art.shade(gloveCol, 0.75f), metal);
            if (sh != null) shield(c, shX - 6, shY + 16, sh, 0.75f);
        }

        // ---- Beine ----
        leg(c, hipX - 3, hipY, walk, walkC, false, pants, bootCol, plate, bo);
        leg(c, hipX + 4, hipY, walk, walkC, true, pants, bootCol, plate, bo);

        // ---- Rumpf ----
        c.save();
        c.translate(hipX, hipY);
        c.rotate(lean);
        float sc = 1f + breathe * 0.012f;
        // Rock / Kettenschurz
        fill(metal ? 0xFF6A6E74 : Art.shade(armorCol, 0.8f));
        path.reset();
        path.moveTo(-12, -4);
        path.lineTo(12, -4);
        path.lineTo(15 + walk * 1.5f, 10);
        path.lineTo(-15 + walk * 1.5f, 10);
        path.close();
        c.drawPath(path, p);
        if (metal) {
            stroke(0x50000000, 1);
            for (int i = 0; i < 3; i++) c.drawLine(-13, -1 + i * 4, 13, -1 + i * 4, ps);
        }
        // Wappenrock-Streifen
        fill(tabard);
        path.reset();
        path.moveTo(-5, -30);
        path.lineTo(5, -30);
        path.lineTo(6, 12 + walk * 1.5f);
        path.lineTo(0, 15 + walk * 1.5f);
        path.lineTo(-6, 12 + walk * 1.5f);
        path.close();
        c.drawPath(path, p);
        // Brustpanzer
        p.setColor(0xFFFFFFFF);
        p.setShader(new LinearGradient(-14, -38, 14, -4, Art.shade(armorCol, 1.35f), Art.shade(armorCol, 0.6f), Shader.TileMode.CLAMP));
        path.reset();
        float sw2 = fem ? 13 : 15, ww = fem ? 10 : 12;
        path.moveTo(-sw2 * sc, -36);
        path.quadTo(0, -40 * sc, sw2 * sc, -36);
        if (fem) path.quadTo(ww + 2, -20, ww, -6);
        else path.lineTo(ww, -6);
        path.quadTo(0, -2, -ww, -6);
        path.close();
        c.drawPath(path, p);
        p.setShader(null);
        if (plate) {
            stroke(0x60000000, 1.3f);
            c.drawLine(0, -37, 0, -6, ps);
            rf.set(-12, -34, 12, -14);
            c.drawArc(rf, 20, 140, false, ps);
            stroke(0x50FFFFFF, 1.2f);
            c.drawLine(-9, -33, -3, -20, ps);
        } else if (metal) {
            fill(0x30000000);
            for (int yy = -34; yy < -6; yy += 3)
                for (int xx = -12 + (yy & 2); xx < 12; xx += 4) c.drawCircle(xx, yy, 0.8f, p);
        } else {
            stroke(0x60301808, 1);
            c.drawLine(-10, -30, -9, -8, ps);
            c.drawLine(10, -30, 9, -8, ps);
            stroke(0x40000000, 0.8f);
            for (int i = 0; i < 5; i++) c.drawLine(-3, -30 + i * 5, 3, -30 + i * 5, ps);
        }
        // Wappen auf der Brust (Rabe)
        if (front) {
            fill(tabard);
            rf.set(-5, -30, 5, -18);
            c.drawRoundRect(rf, 2, 2, p);
            fill(0xFF1A1414);
            path.reset();
            path.moveTo(-3, -22);
            path.lineTo(0, -27);
            path.lineTo(3, -22);
            path.lineTo(0, -24);
            path.close();
            c.drawPath(path, p);
        }
        // Gürtel mit Schnalle und Tasche
        fill(belt != null && belt.base >= 2 ? 0xFF5A5650 : 0xFF3A2414);
        rf.set(-13, -9, 13, -3);
        c.drawRect(rf, p);
        fill(0xFFD0A840);
        rf.set(-2.5f, -9.5f, 2.5f, -2.5f);
        c.drawRect(rf, p);
        fill(0xFF3A2414);
        rf.set(-1, -8, 1, -4);
        c.drawRect(rf, p);
        fill(0xFF5A3A20);
        rf.set(7, -5, 13, 3);
        c.drawRoundRect(rf, 2, 2, p);
        // Hals
        fill(skinDark);
        rf.set(-3.5f, -44, 3.5f, -36);
        c.drawRect(rf, p);
        // Schulterstücke
        for (int s = -1; s <= 1; s += 2) {
            if (s == -1 && !front) continue;
            int pc = metal ? Art.shade(armorCol, 1.15f) : Art.shade(armorCol, 0.9f);
            fill(pc);
            rf.set(s * 13 - 8, -41, s * 13 + 8, -29);
            c.drawArc(rf, 180, 180, true, p);
            if (metal) {
                stroke(0x60000000, 1);
                rf.set(s * 13 - 6, -38, s * 13 + 6, -31);
                c.drawArc(rf, 180, 180, false, ps);
                fill(0xFFD0C080);
                c.drawCircle(s * 13, -36, 1.3f, p);
            }
        }
        // ---- Kopf ----
        head(c, 1, -52, front, helm, skin, skinDark, t);
        c.restore();

        // Umhang von hinten über den Rücken
        if (!front) {
            cape(c, hipX, hipY, walk, t, h.walking, true);
            if (fem && (helm == null || helm.base < 4)) braid(c, hipX + 1, hipY - 46 + 6, walk, t);
        }

        // ---- Waffenarm ----
        c.save();
        c.translate(hipX, hipY);
        c.rotate(lean);
        float ax = 12, ay = -33;
        if (casting) {
            arm2(c, ax, ay, -2.6f, -0.3f, armorCol, gloveCol, metal);
            fill(Color.argb(150 + (int) (Math.sin(t * 12) * 60), 120, 170, 255));
            c.drawCircle(ax + 4, ay - 34, 7, p);
        } else if (h.whirlT > 0) {
            float k = (0.55f - h.whirlT) / 0.55f;
            float ang = k * 6.28f * 2;
            fill(0x28C8D0FF);
            rf.set(-62, -20, 62, 22);
            c.drawOval(rf, p);
            stroke(0x60E0E8FF, 3);
            rf.set(-56, -16, 56, 18);
            c.drawArc(rf, (float) Math.toDegrees(ang) - 120, 110, false, ps);
            float hx = (float) Math.cos(ang) * 16, hy = (float) Math.sin(ang) * 6;
            limb(c, ax, ay, hx, ay + 10 + hy, 7, armorCol);
            fill(gloveCol);
            c.drawCircle(hx, ay + 10 + hy, 4.5f, p);
            weapon(c, hx, ay + 10 + hy, (float) Math.atan2(hy * 3, hx), wp);
        } else {
            // Schulterwinkel: hängt locker, schwingt beim Gehen, holt beim Schlag aus
            float sa, ea;
            if (atk >= 0) {
                if (atk < 0.3f) {
                    float k = atk / 0.3f;
                    sa = 0.3f - k * 2.9f;
                    ea = 0.4f + k * 0.6f;
                } else {
                    float k = (atk - 0.3f) / 0.7f;
                    k = 1 - (1 - k) * (1 - k);
                    sa = -2.6f + k * 4.0f;
                    ea = 1.0f - k * 0.9f;
                }
            } else {
                sa = 0.25f + walk * 0.35f;
                ea = 0.55f;
            }
            float ex = ax + (float) Math.sin(sa) * 13, ey = ay + (float) Math.cos(sa) * 13;
            float hx = ex + (float) Math.sin(sa + ea) * 12, hy = ey + (float) Math.cos(sa + ea) * 12;
            // Schwungspur
            if (atk >= 0.3f && atk < 0.95f) {
                stroke(Color.argb((int) (120 * (1 - atk)), 230, 235, 255), 10);
                rf.set(ax - 44, ay - 44, ax + 44, ay + 44);
                c.drawArc(rf, -115, 155 * Math.min(1, (atk - 0.3f) / 0.5f), false, ps);
            }
            limb(c, ax, ay, ex, ey, 7.5f, Art.shade(armorCol, metal ? 1.05f : 0.95f));
            if (metal) {
                fill(Art.shade(armorCol, 1.2f));
                c.drawCircle(ex, ey, 3.8f, p);
            }
            limb(c, ex, ey, hx, hy, 6.5f, gl != null ? gloveCol : Art.shade(armorCol, 0.9f));
            fill(gloveCol);
            c.drawCircle(hx, hy, 4.2f, p);
            float off = -1.9f;
            if (atk >= 0.3f) off = -1.9f + Math.min(1f, (atk - 0.3f) / 0.5f) * 1.6f;
            weapon(c, hx, hy, (float) (Math.PI / 2 - sa) + off, wp);
        }
        c.restore();

        // ---- Schildarm vorne ----
        if (front) {
            float a1 = 0.35f - walk * 0.35f;
            arm2(c, shX + hipX * 0, shY, a1, 0.7f, Art.shade(armorCol, 0.92f), gloveCol, metal);
            if (sh != null) shield(c, shX - 3, shY + 17, sh, 1f);
        }
        c.restore();
    }

    private void cape(Canvas c, float hx, float hy, float walk, float t, boolean walking, boolean overBack) {
        float wave = (float) Math.sin(t * 3) * 2 + (walking ? walk * 3 : 0);
        float flow = walking ? 8 : 2;
        p.setColor(0xFFFFFFFF);
        p.setShader(new LinearGradient(0, hy - 36, 0, hy + 30, overBack ? 0xFF8A1A1A : 0xFF5A0C0C, 0xFF3A0808, Shader.TileMode.CLAMP));
        path.reset();
        path.moveTo(hx - 12, hy - 37);
        path.lineTo(hx + 12, hy - 37);
        path.quadTo(hx + 14 - flow, hy - 5, hx + 8 - flow * 1.6f + wave, hy + 30);
        path.lineTo(hx + 2 - flow * 1.6f + wave * 0.5f, hy + 27);
        path.lineTo(hx - 5 - flow * 1.6f + wave, hy + 31);
        path.lineTo(hx - 12 - flow * 1.6f, hy + 26 + wave * 0.5f);
        path.quadTo(hx - 16 - flow * 0.5f, hy - 5, hx - 12, hy - 37);
        path.close();
        c.drawPath(path, p);
        p.setShader(null);
        stroke(0x40000000, 1.2f);
        c.drawLine(hx - 2, hy - 34, hx - 4 - flow + wave * 0.6f, hy + 26, ps);
        c.drawLine(hx + 6, hy - 34, hx + 3 - flow + wave * 0.6f, hy + 26, ps);
        if (overBack) {
            fill(0xFFD0A840);
            c.drawCircle(hx - 9, hy - 35, 2, p);
            c.drawCircle(hx + 9, hy - 35, 2, p);
        }
    }

    /** Bein mit Knie: Oberschenkel, Unterschenkel, Stiefel. */
    private void leg(Canvas c, float hx, float hy, float walk, float walkC, boolean frontLeg, int pants, int boot, boolean plate, Item bo) {
        float sgn = frontLeg ? 1 : -1;
        float thigh = walk * 0.55f * sgn;
        float bend = Math.max(0, (float) Math.sin(Math.asin(Math.max(-1, Math.min(1, walk))) * sgn + 1.3f)) * 0.0f;
        bend = Math.max(0, -walkC * sgn) * 0.9f + 0.05f;
        float kx = hx + (float) Math.sin(thigh) * 22, ky = hy + (float) Math.cos(thigh) * 22;
        float sa = thigh - bend;
        float fx = kx + (float) Math.sin(sa) * 22, fy = ky + (float) Math.cos(sa) * 22;
        float f = frontLeg ? 1f : 0.72f;
        limb(c, hx, hy, kx, ky, 8.5f, Art.shade(pants, f));
        limb(c, kx, ky, fx, fy - 4, 7.5f, Art.shade(plate ? 0xFF8A8E94 : boot, f));
        if (plate || (bo != null && bo.base >= 2)) {
            fill(Art.shade(0xFFA0A4AA, f));
            c.drawCircle(kx, ky, 4.6f, p);
        }
        // Stiefel
        fill(Art.shade(boot, f));
        path.reset();
        path.moveTo(fx - 4.5f, fy - 9);
        path.lineTo(fx + 3.5f, fy - 9);
        path.lineTo(fx + 4, fy - 4);
        path.quadTo(fx + 11, fy - 3, fx + 11, fy + 0.5f);
        path.lineTo(fx - 5, fy + 0.5f);
        path.close();
        c.drawPath(path, p);
        fill(0xFF1A1410);
        rf.set(fx - 5, fy - 0.5f, fx + 11.5f, fy + 1.5f);
        c.drawRect(rf, p);
        stroke(Art.shade(boot, f * 0.7f), 1.5f);
        c.drawLine(fx - 5, fy - 8, fx + 4, fy - 8, ps);
    }

    /** Arm mit Ellbogen. sa = Schulterwinkel, ea = Ellbogenbeugung. */
    private void arm2(Canvas c, float sx, float sy, float sa, float ea, int sleeve, int hand, boolean metal) {
        float ex = sx + (float) Math.sin(sa) * 13, ey = sy + (float) Math.cos(sa) * 13;
        float hx = ex + (float) Math.sin(sa + ea) * 12, hy = ey + (float) Math.cos(sa + ea) * 12;
        limb(c, sx, sy, ex, ey, 7.5f, sleeve);
        if (metal) {
            fill(Art.shade(sleeve, 1.2f));
            c.drawCircle(ex, ey, 3.6f, p);
        }
        limb(c, ex, ey, hx, hy, 6.5f, Art.shade(sleeve, 0.9f));
        fill(hand);
        c.drawCircle(hx, hy, 4.2f, p);
    }

    private boolean fem;

    private void head(Canvas c, float x, float y, boolean front, Item helm, int skin, int skinDark, float t) {
        int hair = fem ? 0xFF6A2A12 : 0xFF3A2414;
        // Haare hinten
        fill(hair);
        c.drawCircle(x - 1, y - 1, 11.5f, p);
        if (fem) {
            // lange Haare bis auf die Schultern
            path.reset();
            path.moveTo(x - 11, y - 4);
            path.quadTo(x - 15, y + 12, x - 10, y + 20);
            path.lineTo(x - 2, y + 16);
            path.lineTo(x - 2, y);
            path.close();
            c.drawPath(path, p);
        }
        // Gesicht
        p.setColor(0xFFFFFFFF);
        p.setShader(new LinearGradient(x - 8, y - 10, x + 10, y + 10, Art.shade(skin, 1.08f), skinDark, Shader.TileMode.CLAMP));
        if (front) {
            if (fem) rf.set(x - 8, y - 10.5f, x + 10.5f, y + 10);
            else rf.set(x - 9, y - 11, x + 11, y + 11);
            c.drawOval(rf, p);
        } else {
            rf.set(x - 10, y - 11, x + 8, y + 10);
            c.drawOval(rf, p);
        }
        p.setShader(null);
        if (front) {
            // Ohr
            fill(skinDark);
            rf.set(x - 9, y - 3, x - 4, y + 4);
            c.drawOval(rf, p);
            // Auge mit Brauen
            fill(0xFFF0E8E0);
            rf.set(x + 3, y - 3.5f, x + 8.5f, y);
            c.drawOval(rf, p);
            fill(fem ? 0xFF3A6A3A : 0xFF2A3A5A);
            c.drawCircle(x + 6.3f, y - 1.7f, 1.5f, p);
            fill(0xFF101010);
            c.drawCircle(x + 6.5f, y - 1.7f, 0.7f, p);
            if (fem) {
                stroke(0xFF1A1010, 1.2f);
                c.drawLine(x + 2.8f, y - 3.6f, x + 9, y - 3.4f, ps);
                c.drawLine(x + 8.6f, y - 3.5f, x + 10.2f, y - 4.8f, ps);
                stroke(hair, 1.2f);
                c.drawLine(x + 3, y - 6, x + 8.5f, y - 5.8f, ps);
            } else {
                stroke(0xFF3A2414, 1.8f);
                c.drawLine(x + 2.5f, y - 5.5f, x + 9, y - 4.5f, ps);
            }
            // Nase
            fill(skinDark);
            path.reset();
            path.moveTo(x + 9, y - 2);
            path.lineTo(fem ? x + 11.2f : x + 12.5f, y + 3);
            path.lineTo(x + 9, y + 3.5f);
            path.close();
            c.drawPath(path, p);
            if (fem) {
                // Lippen und Wange
                fill(0xFFA8483C);
                rf.set(x + 5, y + 5.5f, x + 9.5f, y + 7.8f);
                c.drawOval(rf, p);
                fill(0x30E06060);
                c.drawCircle(x + 4, y + 2.5f, 2.6f, p);
            } else {
                // Bart
                fill(0xFF4A2E18);
                path.reset();
                path.moveTo(x - 4, y + 2);
                path.quadTo(x + 2, y + 5, x + 11, y + 5);
                path.quadTo(x + 11, y + 13, x + 4, y + 15);
                path.quadTo(x - 4, y + 14, x - 6, y + 6);
                path.close();
                c.drawPath(path, p);
                fill(0xFF6A2A20);
                rf.set(x + 4, y + 6.5f, x + 9, y + 8.5f);
                c.drawRect(rf, p);
                // Narbe
                stroke(0x90A05040, 1);
                c.drawLine(x + 2, y - 7, x + 5, y + 1, ps);
            }
        } else {
            fill(hair);
            rf.set(x - 11, y - 12, x + 9, y + 10);
            c.drawOval(rf, p);
            stroke(0x40000000, 1);
            for (int i = 0; i < 4; i++) c.drawLine(x - 6 + i * 3.5f, y - 10, x - 7 + i * 3.5f, y + 7, ps);
            fill(skinDark);
            rf.set(x + 6, y - 3, x + 10, y + 4);
            c.drawOval(rf, p);
        }
        if (helm != null) helmet(c, x, y, helm, front);
        else if (front) {
            fill(hair);
            rf.set(x - 10, y - 13, x + 11, y - 3);
            c.drawArc(rf, 180, 180, true, p);
            path.reset();
            path.moveTo(x - 10, y - 8);
            path.lineTo(x - 11, y + 6);
            path.lineTo(x - 6, y - 4);
            path.close();
            c.drawPath(path, p);
            if (fem) {
                // Pony
                path.reset();
                path.moveTo(x - 2, y - 12);
                path.quadTo(x + 9, y - 12, x + 11, y - 5);
                path.lineTo(x + 4, y - 7);
                path.close();
                c.drawPath(path, p);
            }
        }
    }

    /** Zopf über dem Rücken (Kriegerin von hinten). */
    private void braid(Canvas c, float x, float y, float walk, float t) {
        int hair = 0xFF6A2A12;
        float sway = (float) Math.sin(t * 2.5f) * 1.5f + walk * 2;
        for (int i = 0; i < 7; i++) {
            float yy = y + i * 5.2f, xx = x + sway * i / 6f;
            fill(Art.shade(hair, i % 2 == 0 ? 1f : 0.8f));
            rf.set(xx - 3.6f + i * 0.2f, yy - 3, xx + 3.6f - i * 0.2f, yy + 3.4f);
            c.drawOval(rf, p);
        }
        fill(0xFFD0A840);
        c.drawCircle(x + sway, y + 37, 2, p);
    }

    static int armorColor(Item a) {
        switch (a.base) {
            case 0: return 0xFF7A6448;
            case 1: return 0xFF6A4A30;
            case 2: return 0xFF5A4028;
            case 3: return 0xFF7A7E84;
            case 4: return 0xFF8A8268;
            case 5: return 0xFFA0A4AC;
            case 6: return 0xFFC8BCA0;
            default: return 0xFF3A3440;
        }
    }

    private void helmet(Canvas c, float x, float y, Item helm, boolean front) {
        int col = helm.base <= 0 ? 0xFF5A4030 : helm.base == 5 ? 0xFFD8D0B8 : helm.base >= 6 ? 0xFFB09040 : 0xFF8A8E94;
        fill(col);
        rf.set(x - 11, y - 13, x + 11, y + 3);
        c.drawArc(rf, 180, 180, true, p);
        rf.set(x - 11, y - 6, x + 11, y + 1);
        c.drawRect(rf, p);
        if (helm.base >= 2 && front) {
            fill(0xFF101010);
            rf.set(x + 1, y - 4, x + 10, y - 1);
            c.drawRect(rf, p);
        }
        if (helm.base == 3 || helm.base == 5) {
            // Hörner
            fill(0xFFE8DCC0);
            path.reset();
            path.moveTo(x - 9, y - 8);
            path.quadTo(x - 22, y - 14, x - 18, y - 26);
            path.quadTo(x - 14, y - 16, x - 4, y - 11);
            path.close();
            c.drawPath(path, p);
            path.reset();
            path.moveTo(x + 9, y - 8);
            path.quadTo(x + 22, y - 14, x + 18, y - 26);
            path.quadTo(x + 14, y - 16, x + 4, y - 11);
            path.close();
            c.drawPath(path, p);
        }
        if (helm.base >= 6) {
            // Krone
            fill(0xFFE0B040);
            path.reset();
            path.moveTo(x - 10, y - 10);
            path.lineTo(x - 8, y - 20);
            path.lineTo(x - 4, y - 13);
            path.lineTo(x, y - 22);
            path.lineTo(x + 4, y - 13);
            path.lineTo(x + 8, y - 20);
            path.lineTo(x + 10, y - 10);
            path.close();
            c.drawPath(path, p);
        }
        if (helm.rarity >= Item.RARE) {
            fill(helm.rarity == Item.LEGEND ? 0xFFFF9030 : 0xFFFFE060);
            c.drawCircle(x, y - 9, 2, p);
        }
    }

    private void shield(Canvas c, float x, float y, Item sh, float a) {
        int col = sh.base == 0 ? 0xFF6A4A2A : sh.base == 5 ? 0xFFD0C8B0 : sh.base == 6 ? 0xFF5A5650 : 0xFF6A7078;
        fill(shade(col, a));
        path.reset();
        path.moveTo(x - 11, y - 16);
        path.lineTo(x + 11, y - 16);
        path.lineTo(x + 11, y + 4);
        path.quadTo(x + 11, y + 16, x, y + 22);
        path.quadTo(x - 11, y + 16, x - 11, y + 4);
        path.close();
        if (sh.base == 1 || sh.base == 2) {
            path.reset();
            c.drawCircle(x, y, 15, p);
            stroke(0xFF3A3A3A, 2.5f);
            c.drawCircle(x, y, 14, ps);
            fill(0xFFB0B4B8);
            c.drawCircle(x, y, 4, p);
            return;
        }
        c.drawPath(path, p);
        stroke(shade(col, 0.5f), 2.5f);
        c.drawPath(path, ps);
        if (sh.base == 3) {
            fill(0xFF8A1A1A);
            rf.set(x - 3, y - 12, x + 3, y + 14);
            c.drawRect(rf, p);
            rf.set(x - 9, y - 4, x + 9, y + 2);
            c.drawRect(rf, p);
        }
        if (sh.base == 5) {
            fill(0xFF202020);
            c.drawCircle(x - 4, y - 3, 2.5f, p);
            c.drawCircle(x + 4, y - 3, 2.5f, p);
        }
    }

    /** Waffe in der Hand bei (x,y), zeigt in Richtung ang. */
    private void weapon(Canvas c, float x, float y, float ang, Item w) {
        c.save();
        c.translate(x, y);
        c.rotate((float) Math.toDegrees(ang));
        int base = w == null ? -1 : w.base;
        int blade = w != null && w.rarity == Item.LEGEND ? 0xFFFFD080 : w != null && w.base >= 10 ? 0xFFB0C8FF : 0xFFC8CCD0;
        if (w == null) {
            c.restore();
            return;
        }
        boolean rusty = w.name != null && w.name.startsWith("Rostig");
        if (rusty) blade = 0xFF9A7A5A;
        // Griff
        stroke(0xFF4A3020, 4);
        c.drawLine(-6, 0, 6, 0, ps);
        if (base == 1 || base == 4 || base == 7) {
            // Keule / Morgenstern / Hammer
            stroke(0xFF5A3A20, 5);
            c.drawLine(0, 0, 38, 0, ps);
            fill(base == 1 ? 0xFF5A3A20 : 0xFF7A7E84);
            if (base == 7) {
                rf.set(32, -10, 48, 10);
                c.drawRect(rf, p);
            } else {
                c.drawCircle(40, 0, base == 4 ? 8 : 7, p);
                if (base == 4) {
                    stroke(0xFFA0A4A8, 2);
                    for (int i = 0; i < 6; i++) {
                        double a = i * Math.PI / 3;
                        c.drawLine(40, 0, 40 + (float) Math.cos(a) * 13, (float) Math.sin(a) * 13, ps);
                    }
                }
            }
        } else if (base == 2 || base == 5 || base == 9) {
            // Axt
            stroke(0xFF5A3A20, 5);
            c.drawLine(0, 0, 40, 0, ps);
            fill(blade);
            path.reset();
            path.moveTo(30, -2);
            path.quadTo(36, -18, 46, -16 - (base == 9 ? 6 : 0));
            path.quadTo(42, 0, 46, 14 + (base == 9 ? 6 : 0));
            path.quadTo(36, 14, 30, 4);
            path.close();
            c.drawPath(path, p);
        } else {
            // Schwert
            float len = base == 0 ? 34 : base == 3 ? 40 : base == 6 ? 46 : base == 8 ? 52 : 50;
            stroke(0xFF8A7040, 4);
            c.drawLine(6, -8, 6, 8, ps);
            fill(blade);
            path.reset();
            path.moveTo(6, -3.5f);
            path.lineTo(6 + len, -2);
            path.lineTo(10 + len, 0);
            path.lineTo(6 + len, 2);
            path.lineTo(6, 3.5f);
            path.close();
            c.drawPath(path, p);
            stroke(0x60FFFFFF, 1);
            c.drawLine(8, -1, 4 + len, -0.5f, ps);
            if (w.aff[Item.A_FIRE] > 0) {
                fill(0x60FF6020);
                rf.set(6, -7, 10 + len, 7);
                c.drawOval(rf, p);
            }
        }
        c.restore();
    }

    // ---------- Gegner ----------

    public void monster(Canvas c, Monster m, float t) {
        float s = m.size();
        c.save();
        if (!m.alive()) {
            corpse(c, m, t);
            c.restore();
            return;
        }
        boolean right = faceRight(m.dir), front = faceFront(m.dir);
        c.scale(right ? s : -s, s);
        float walk = (float) Math.sin(m.walkPhase * 2.4f);
        float atk = m.swingT > 0 ? 1f - m.swingT / 0.35f : -1;
        if (m.elite || m.boss) {
            fill(m.boss ? 0x50A040FF : 0x404080FF);
            rf.set(-32, -10, 32, 10);
            c.drawOval(rf, p);
        }
        switch (m.look) {
            case Monster.L_SKEL: case Monster.L_ARCHER: skeleton(c, m, walk, atk, front, t); break;
            case Monster.L_ZOMBIE: zombie(c, m, walk, atk, front, t, 0xFF6A7A5A, 0xFF3A3A44); break;
            case Monster.L_GHOUL: ghoul(c, m, walk, atk, front, t); break;
            case Monster.L_BAT: bat(c, m, t); break;
            case Monster.L_SPIDER: spider(c, m, walk, t); break;
            case Monster.L_CULTIST: robed(c, m, walk, atk, front, t, 0xFF6A1010, true); break;
            case Monster.L_BANDIT: bandit(c, m, walk, atk, front, t); break;
            case Monster.L_GHOST: ghost(c, m, atk, front, t); break;
            case Monster.L_KNIGHT: knight(c, m, walk, atk, front, t, false); break;
            case Monster.L_HOUND: hound(c, m, walk, atk, t); break;
            default: knight(c, m, walk, atk, front, t, true); break;
        }
        if (m.hurtT > 0) {
            fill(Color.argb((int) (m.hurtT * 400), 255, 255, 255));
            rf.set(-14, -80, 14, -6);
        }
        if (m.stunT > 0) {
            fill(0xFFFFE070);
            for (int i = 0; i < 3; i++) {
                double a = t * 4 + i * 2.1;
                c.drawCircle((float) Math.cos(a) * 12, -96 + (float) Math.sin(a) * 4, 2.5f, p);
            }
        }
        c.restore();
    }

    private void eyes(Canvas c, float x, float y, int col, boolean front) {
        if (!front) return;
        fill(col);
        c.drawCircle(x, y, 2.2f, p);
        c.drawCircle(x + 6, y, 2.2f, p);
        fill(Color.argb(60, Color.red(col), Color.green(col), Color.blue(col)));
        c.drawCircle(x + 3, y, 8, p);
    }

    private void skeleton(Canvas c, Monster m, float walk, float atk, boolean front, float t) {
        int bone = m.elite ? 0xFFD8E0FF : 0xFFE0D8C0;
        int dark = shade(bone, 0.6f);
        float hip = -42 + Math.abs(walk) * 2;
        limb(c, -4, hip, -4 - walk * 10, -2, 4, dark);
        limb(c, 5, hip, 5 + walk * 10, -2, 4, bone);
        // Becken
        fill(bone);
        rf.set(-9, hip - 4, 9, hip + 3);
        c.drawRoundRect(rf, 3, 3, p);
        // Wirbelsäule und Rippen
        limb(c, 0, hip, 0, hip - 34, 3.5f, bone);
        stroke(bone, 2.5f);
        for (int i = 0; i < 4; i++) {
            float y = hip - 14 - i * 6;
            rf.set(-10, y - 3, 10, y + 5);
            c.drawArc(rf, 200, 140, false, ps);
        }
        // Schädel
        float hy = hip - 44;
        fill(bone);
        c.drawCircle(2, hy, 9, p);
        rf.set(-2, hy + 3, 9, hy + 10);
        c.drawRoundRect(rf, 2, 2, p);
        if (front) {
            fill(0xFF100808);
            c.drawCircle(-1, hy - 1, 2.6f, p);
            c.drawCircle(6, hy - 1, 2.6f, p);
            fill(m.elite ? 0xFF60A0FF : 0xFFFF4020);
            c.drawCircle(-1, hy - 1, 1, p);
            c.drawCircle(6, hy - 1, 1, p);
        }
        // Arme
        if (m.look == Monster.L_ARCHER) {
            limb(c, 8, hip - 30, 22, hip - 26, 3, bone);
            limb(c, -6, hip - 30, 8, hip - 24, 3, bone);
            stroke(0xFF6A4A2A, 3);
            rf.set(14, hip - 48, 34, hip - 4);
            c.drawArc(rf, -80, 160, false, ps);
            stroke(0xFFC0C0C0, 1);
            float pull = atk > 0 ? (1 - atk) * 8 : 0;
            c.drawLine(24 + 9 * 0.17f, hip - 46, 22 - pull, hip - 26, ps);
            c.drawLine(22 - pull, hip - 26, 24 + 9 * 0.17f, hip - 6, ps);
        } else {
            float sw = atk >= 0 ? -2.3f + atk * 3.4f : 0.4f + walk * 0.3f;
            float ax = 8 + (float) Math.sin(sw) * 16, ay = hip - 30 + (float) Math.cos(sw) * 16;
            limb(c, 8, hip - 30, ax, ay, 3, bone);
            limb(c, -8, hip - 30, -12 - walk * 4, hip - 12, 3, dark);
            stroke(0xFF8A6A4A, 3.5f);
            float wx = (float) Math.cos(sw - 1.37f), wy = (float) Math.sin(sw - 1.37f);
            c.drawLine(ax, ay, ax + wx * 30, ay + wy * 30, ps);
        }
    }

    private void zombie(Canvas c, Monster m, float walk, float atk, boolean front, float t, int skin, int cloth) {
        float sway = (float) Math.sin(t * 1.6f + m.x) * 3;
        float hip = -40;
        limb(c, -4, hip, -4 - walk * 8, -2, 8, shade(cloth, 0.8f));
        limb(c, 5, hip, 5 + walk * 8, -2, 8, cloth);
        c.save();
        c.rotate(8 + sway);
        fill(cloth);
        rf.set(-13, hip - 34, 12, hip + 4);
        c.drawRoundRect(rf, 5, 5, p);
        fill(0x30000000);
        path.reset();
        path.moveTo(-13, hip);
        path.lineTo(-6, hip - 10);
        path.lineTo(0, hip + 2);
        path.lineTo(6, hip - 8);
        path.lineTo(12, hip + 2);
        path.lineTo(12, hip + 4);
        path.lineTo(-13, hip + 4);
        path.close();
        c.drawPath(path, p);
        // Arme nach vorne
        float reach = atk >= 0 ? (float) Math.sin(atk * Math.PI) * 10 : 0;
        limb(c, 6, hip - 30, 28 + reach, hip - 30 + (float) Math.sin(t * 2) * 2, 6, skin);
        limb(c, -4, hip - 28, 22 + reach, hip - 24, 6, shade(skin, 0.8f));
        float hy = hip - 44;
        fill(skin);
        c.drawCircle(4, hy, 10, p);
        if (front) {
            fill(0xFF101010);
            c.drawCircle(2, hy - 1, 2, p);
            c.drawCircle(9, hy - 2, 1.6f, p);
            fill(0xFF401010);
            rf.set(3, hy + 3, 11, hy + 7);
            c.drawOval(rf, p);
        }
        c.restore();
    }

    private void ghoul(Canvas c, Monster m, float walk, float atk, boolean front, float t) {
        int skin = m.elite ? 0xFF8A9AB8 : 0xFF8A9478;
        float hip = -34;
        limb(c, -6, hip, -10 - walk * 10, -2, 7, shade(skin, 0.7f));
        limb(c, 4, hip, 6 + walk * 10, -2, 7, skin);
        c.save();
        c.rotate(14);
        fill(skin);
        rf.set(-12, hip - 30, 14, hip + 4);
        c.drawRoundRect(rf, 8, 8, p);
        stroke(0x40000000, 1.5f);
        for (int i = 0; i < 3; i++) c.drawLine(-6, hip - 20 + i * 6, 8, hip - 20 + i * 6, ps);
        float hy = hip - 36;
        fill(skin);
        c.drawCircle(6, hy, 9, p);
        eyes(c, 3, hy - 1, 0xFFE0FF40, front);
        if (front) {
            fill(0xFF200808);
            rf.set(4, hy + 2, 14, hy + 8);
            c.drawRect(rf, p);
            stroke(0xFFE0E0C0, 1.2f);
            for (int i = 0; i < 4; i++) c.drawLine(5 + i * 2.5f, hy + 2, 5 + i * 2.5f, hy + 5, ps);
        }
        c.restore();
        float sw = atk >= 0 ? -1.8f + atk * 3f : 0.6f + walk * 0.4f;
        float ax = 10 + (float) Math.sin(sw) * 22, ay = hip - 18 + (float) Math.cos(sw) * 22;
        limb(c, 10, hip - 18, ax, ay, 5, skin);
        stroke(0xFFE8E0C8, 1.8f);
        for (int i = -1; i <= 1; i++) c.drawLine(ax, ay, ax + 8, ay + i * 4 + 4, ps);
        limb(c, -4, hip - 20, -2 + walk * 6, hip + 4, 5, shade(skin, 0.75f));
    }

    private void bat(Canvas c, Monster m, float t) {
        float fly = -50 + (float) Math.sin(t * 6 + m.x * 3) * 6;
        float flap = (float) Math.sin(t * 22 + m.y * 5);
        int body = m.elite ? 0xFF3A3A6A : 0xFF2A2020;
        fill(body);
        for (int sgn = -1; sgn <= 1; sgn += 2) {
            path.reset();
            path.moveTo(0, fly);
            path.lineTo(sgn * 14, fly - 10 - flap * 12);
            path.lineTo(sgn * 30, fly - 4 - flap * 16);
            path.lineTo(sgn * 24, fly + 2 - flap * 6);
            path.lineTo(sgn * 18, fly - 2 - flap * 4);
            path.lineTo(sgn * 12, fly + 4);
            path.close();
            c.drawPath(path, p);
        }
        rf.set(-6, fly - 7, 6, fly + 8);
        c.drawOval(rf, p);
        path.reset();
        path.moveTo(-5, fly - 5);
        path.lineTo(-4, fly - 12);
        path.lineTo(-1, fly - 6);
        path.lineTo(1, fly - 6);
        path.lineTo(4, fly - 12);
        path.lineTo(5, fly - 5);
        path.close();
        c.drawPath(path, p);
        fill(0xFFFF2020);
        c.drawCircle(-2, fly - 2, 1.3f, p);
        c.drawCircle(2, fly - 2, 1.3f, p);
    }

    private void spider(Canvas c, Monster m, float walk, float t) {
        int body = m.elite ? 0xFF303060 : 0xFF2A2420;
        float y = -16;
        stroke(shade(body, 1.3f), 2.5f);
        for (int i = 0; i < 4; i++) {
            float ph = (float) Math.sin(m.walkPhase * 3 + i * 1.7f) * 4;
            float lx = -10 + i * 7;
            c.drawLine(lx, y, lx - 8, y - 12 + ph, ps);
            c.drawLine(lx - 8, y - 12 + ph, lx - 12, -1, ps);
            c.drawLine(lx, y, lx + 6, y - 10 - ph, ps);
            c.drawLine(lx + 6, y - 10 - ph, lx + 10, 0, ps);
        }
        fill(body);
        rf.set(-26, y - 14, 0, y + 8);
        c.drawOval(rf, p);
        fill(0xFF5A1010);
        rf.set(-20, y - 10, -8, y - 4);
        c.drawOval(rf, p);
        fill(body);
        c.drawCircle(6, y - 2, 8, p);
        fill(0xFFFF3030);
        c.drawCircle(9, y - 5, 1.4f, p);
        c.drawCircle(12, y - 3, 1.4f, p);
        c.drawCircle(8, y - 1, 1.1f, p);
    }

    private void robed(Canvas c, Monster m, float walk, float atk, boolean front, float t, int robe, boolean caster) {
        if (m.elite) robe = 0xFF2A2A6A;
        float hip = -40;
        fill(robe);
        path.reset();
        path.moveTo(-10, hip - 32);
        path.lineTo(10, hip - 32);
        path.lineTo(16 + walk * 2, 0);
        path.lineTo(-16 + walk * 2, 0);
        path.close();
        c.drawPath(path, p);
        fill(0x30000000);
        rf.set(-2, hip - 30, 3, 0);
        c.drawRect(rf, p);
        // Kapuze
        float hy = hip - 42;
        fill(shade(robe, 0.8f));
        path.reset();
        path.moveTo(-11, hy + 10);
        path.quadTo(-12, hy - 14, 2, hy - 14);
        path.quadTo(14, hy - 12, 12, hy + 10);
        path.close();
        c.drawPath(path, p);
        if (front) {
            fill(0xFF080404);
            c.drawCircle(4, hy + 1, 7, p);
            eyes(c, 1, hy, 0xFFFFA020, true);
        }
        // Arme / Zauber
        float raise = atk >= 0 ? 1 : 0;
        limb(c, 6, hip - 26, 20, hip - 26 - raise * 16, 6, robe);
        if (caster) {
            float glow = 4 + (float) Math.sin(t * 8) * 1.5f + raise * 5;
            fill(0x80FF6020);
            c.drawCircle(21, hip - 27 - raise * 16, glow + 4, p);
            fill(0xFFFFC040);
            c.drawCircle(21, hip - 27 - raise * 16, glow * 0.5f, p);
        }
    }

    private void bandit(Canvas c, Monster m, float walk, float atk, boolean front, float t) {
        int leather = m.elite ? 0xFF3A3A6A : 0xFF4A3828;
        float hip = -44 + Math.abs(walk) * 2;
        limb(c, -4, hip, -4 - walk * 11, -2, 8, 0xFF2A2018);
        limb(c, 5, hip, 5 + walk * 11, -2, 8, 0xFF3A2A1C);
        fill(leather);
        rf.set(-12, hip - 34, 12, hip + 3);
        c.drawRoundRect(rf, 6, 6, p);
        float hy = hip - 44;
        fill(0xFFC89878);
        c.drawCircle(2, hy, 9, p);
        fill(0xFF2A2018);
        path.reset();
        path.moveTo(-10, hy + 6);
        path.quadTo(-10, hy - 13, 3, hy - 12);
        path.quadTo(13, hy - 10, 11, hy - 2);
        path.lineTo(-4, hy - 2);
        path.lineTo(-6, hy + 8);
        path.close();
        c.drawPath(path, p);
        if (front) {
            fill(0xFF100808);
            c.drawCircle(6, hy, 1.6f, p);
            fill(0xFF303030);
            rf.set(-2, hy + 3, 11, hy + 9);
            c.drawRect(rf, p);
        }
        float sw = atk >= 0 ? -2.2f + atk * 3.4f : 0.4f + walk * 0.3f;
        float ax = 8 + (float) Math.sin(sw) * 18, ay = hip - 28 + (float) Math.cos(sw) * 18;
        limb(c, 8, hip - 28, ax, ay, 6, leather);
        stroke(0xFFB0B4B8, 3);
        float wx = (float) Math.cos(sw - 1.37f), wy = (float) Math.sin(sw - 1.37f);
        c.drawLine(ax, ay, ax + wx * 22, ay + wy * 22, ps);
        limb(c, -8, hip - 28, -10 - walk * 4, hip - 8, 6, shade(leather, 0.8f));
    }

    private void ghost(Canvas c, Monster m, float atk, boolean front, float t) {
        float fl = -14 + (float) Math.sin(t * 2.5f + m.x) * 5;
        int a = 150 + (int) (Math.sin(t * 3 + m.y) * 40);
        int col = m.elite ? Color.argb(a, 140, 160, 255) : Color.argb(a, 170, 210, 230);
        fill(col);
        path.reset();
        path.moveTo(-14, fl - 40);
        path.quadTo(0, fl - 66, 14, fl - 40);
        path.lineTo(16, fl - 6);
        for (int i = 0; i < 5; i++) {
            float x = 16 - (i + 1) * 6.4f;
            float wv = (float) Math.sin(t * 6 + i) * 4;
            path.lineTo(x + 3.2f, fl + 6 + wv);
            path.lineTo(x, fl - 2);
        }
        path.close();
        c.drawPath(path, p);
        float reach = atk >= 0 ? (float) Math.sin(atk * Math.PI) * 14 : 0;
        stroke(col, 6);
        c.drawLine(8, fl - 34, 24 + reach, fl - 28, ps);
        if (front) {
            fill(0xFF0A1020);
            rf.set(-6, fl - 50, 0, fl - 42);
            c.drawOval(rf, p);
            rf.set(4, fl - 50, 10, fl - 42);
            c.drawOval(rf, p);
            rf.set(-1, fl - 38, 6, fl - 30);
            c.drawOval(rf, p);
        }
    }

    private void knight(Canvas c, Monster m, float walk, float atk, boolean front, float t, boolean boss) {
        int plate = boss ? 0xFF3A2A44 : m.elite ? 0xFF3A4470 : 0xFF3E3C40;
        int trim = boss ? 0xFFB08A30 : 0xFF6A5A3A;
        float hip = -46 + Math.abs(walk) * 2;
        if (boss) {
            // Knochenumhang
            fill(0xFF2A1A30);
            path.reset();
            path.moveTo(-12, hip - 36);
            path.lineTo(12, hip - 36);
            path.lineTo(20, hip + 12);
            path.lineTo(-24, hip + 12);
            path.close();
            c.drawPath(path, p);
            fill(0xFFE0D8C0);
            for (int i = 0; i < 5; i++) c.drawCircle(-20 + i * 9, hip + 10, 3, p);
        }
        limb(c, -5, hip, -5 - walk * 10, -2, 10, shade(plate, 0.7f));
        limb(c, 6, hip, 6 + walk * 10, -2, 10, plate);
        fill(plate);
        rf.set(-15, hip - 38, 15, hip + 4);
        c.drawRoundRect(rf, 6, 6, p);
        stroke(trim, 2);
        c.drawLine(-14, hip - 2, 14, hip - 2, ps);
        c.drawLine(0, hip - 36, 0, hip - 4, ps);
        // Schulterplatten
        fill(shade(plate, 1.2f));
        c.drawCircle(-13, hip - 34, 7, p);
        c.drawCircle(13, hip - 34, 7, p);
        // Kopf: Helm mit glühenden Augen
        float hy = hip - 48;
        fill(shade(plate, 1.1f));
        rf.set(-10, hy - 12, 12, hy + 10);
        c.drawRoundRect(rf, 6, 6, p);
        if (front) {
            fill(0xFF050505);
            rf.set(-6, hy - 3, 10, hy + 1);
            c.drawRect(rf, p);
            eyes(c, -2, hy - 1, boss ? 0xFFC060FF : 0xFF40E0FF, true);
        }
        if (boss) {
            fill(0xFFD0A030);
            path.reset();
            path.moveTo(-11, hy - 10);
            path.lineTo(-9, hy - 24);
            path.lineTo(-4, hy - 15);
            path.lineTo(1, hy - 28);
            path.lineTo(6, hy - 15);
            path.lineTo(11, hy - 24);
            path.lineTo(13, hy - 10);
            path.close();
            c.drawPath(path, p);
        }
        float sw = atk >= 0 ? -2.5f + atk * 3.6f : 0.45f + walk * 0.25f;
        float ax = 12 + (float) Math.sin(sw) * 20, ay = hip - 30 + (float) Math.cos(sw) * 20;
        limb(c, 12, hip - 30, ax, ay, 8, plate);
        c.save();
        c.translate(ax, ay);
        c.rotate((float) Math.toDegrees(sw - 1.37f));
        stroke(0xFF4A3020, 4);
        c.drawLine(-6, 0, 6, 0, ps);
        stroke(trim, 4);
        c.drawLine(6, -9, 6, 9, ps);
        fill(boss ? 0xFFC8B0E8 : 0xFF9AA0A8);
        float len = boss ? 64 : 52;
        path.reset();
        path.moveTo(6, -4.5f);
        path.lineTo(6 + len, -3);
        path.lineTo(12 + len, 0);
        path.lineTo(6 + len, 3);
        path.lineTo(6, 4.5f);
        path.close();
        c.drawPath(path, p);
        c.restore();
        limb(c, -12, hip - 30, -16 - walk * 4, hip - 8, 8, shade(plate, 0.8f));
        if (boss) {
            fill(Color.argb(40 + (int) (Math.sin(t * 3) * 20), 160, 80, 255));
            c.drawCircle(0, hip - 30, 46, p);
        }
    }

    private void hound(Canvas c, Monster m, float walk, float atk, float t) {
        int body = m.elite ? 0xFF4A2A6A : 0xFF5A1A10;
        float y = -26;
        float lunge = atk >= 0 ? (float) Math.sin(atk * Math.PI) * 8 : 0;
        c.translate(lunge, 0);
        limb(c, -14, y + 4, -18 - walk * 8, -1, 5, shade(body, 0.7f));
        limb(c, 12, y + 4, 14 + walk * 8, -1, 5, shade(body, 0.7f));
        limb(c, -10, y + 4, -8 + walk * 8, -1, 6, body);
        limb(c, 16, y + 4, 20 - walk * 8, -1, 6, body);
        fill(body);
        rf.set(-22, y - 10, 22, y + 8);
        c.drawOval(rf, p);
        // Kopf
        path.reset();
        path.moveTo(16, y - 6);
        path.lineTo(34, y - 10);
        path.lineTo(40, y - 2);
        path.lineTo(30, y + 4);
        path.lineTo(16, y + 4);
        path.close();
        c.drawPath(path, p);
        path.reset();
        path.moveTo(20, y - 8);
        path.lineTo(22, y - 20);
        path.lineTo(27, y - 9);
        path.close();
        c.drawPath(path, p);
        fill(0xFFFFD020);
        c.drawCircle(30, y - 6, 2, p);
        // Schwanz und Glut
        stroke(body, 4);
        c.drawLine(-20, y - 4, -32, y - 14 + (float) Math.sin(t * 8) * 4, ps);
        fill(Color.argb(120 + (int) (Math.sin(t * 10) * 60), 255, 120, 20));
        c.drawCircle(40, y - 1, 3 + atk * 3, p);
        fill(0x40FF6010);
        rf.set(-18, y - 12, 18, y - 4);
        c.drawOval(rf, p);
    }

    private void corpse(Canvas c, Monster m, float t) {
        float a = Math.max(0, 1f - Math.max(0, m.deadT - 25f) / 15f);
        float s = m.size();
        c.scale(s, s);
        if (m.undead && (m.look == Monster.L_SKEL || m.look == Monster.L_ARCHER || m.look == Monster.L_KNIGHT || m.look == Monster.L_BOSS)) {
            // Knochenhaufen
            int bone = (m.look == Monster.L_KNIGHT || m.look == Monster.L_BOSS) ? 0xFF4A4648 : 0xFFD8D0B8;
            stroke(Color.argb((int) (255 * a), Color.red(bone), Color.green(bone), Color.blue(bone)), 3);
            Random r = new Random((long) (m.x * 1000 + m.y));
            for (int i = 0; i < 7; i++) {
                float x = (r.nextFloat() - 0.5f) * 34, y = (r.nextFloat() - 0.5f) * 10 - 2;
                float an = r.nextFloat() * 3.14f;
                c.drawLine(x, y, x + (float) Math.cos(an) * 10, y + (float) Math.sin(an) * 4, ps);
            }
            fill(Color.argb((int) (255 * a), 0xE0, 0xD8, 0xC0));
            c.drawCircle(8, -3, 6, p);
            fill(Color.argb((int) (255 * a), 20, 10, 10));
            c.drawCircle(7, -4, 1.5f, p);
            c.drawCircle(10, -4, 1.5f, p);
            return;
        }
        if (m.look == Monster.L_GHOST) return;
        // Blutlache + liegender Körper
        fill(Color.argb((int) (150 * a), 90, 6, 6));
        rf.set(-26, -8, 26, 8);
        c.drawOval(rf, p);
        int col;
        switch (m.look) {
            case Monster.L_ZOMBIE: col = 0xFF4A5040; break;
            case Monster.L_GHOUL: col = 0xFF6A7460; break;
            case Monster.L_BAT: col = 0xFF2A2020; break;
            case Monster.L_SPIDER: col = 0xFF2A2420; break;
            case Monster.L_CULTIST: col = 0xFF5A1010; break;
            case Monster.L_HOUND: col = 0xFF4A1A10; break;
            default: col = 0xFF4A3828; break;
        }
        fill(Color.argb((int) (255 * a), Color.red(col), Color.green(col), Color.blue(col)));
        rf.set(-20, -9, 16, 1);
        c.drawRoundRect(rf, 5, 5, p);
        c.drawCircle(18, -5, 6, p);
    }

    // =====================================================================
    // Gegenstände in der Welt
    // =====================================================================

    public void prop(Canvas c, Prop pr, int theme, float t) {
        float sh = pr.shakeT > 0 ? (float) Math.sin(t * 60) * 2 : 0;
        c.translate(sh, 0);
        switch (pr.kind) {
            case Prop.BARREL:
                if (pr.open) {
                    debris(c, 0xFF5A3A20, pr);
                    break;
                }
                shadow(c, 0.6f);
                fill(0xFF6A4628);
                rf.set(-14, -36, 14, 0);
                c.drawRoundRect(rf, 6, 6, p);
                fill(0x30000000);
                rf.set(2, -36, 14, 0);
                c.drawRoundRect(rf, 6, 6, p);
                stroke(0xFF2A2A2A, 2.5f);
                c.drawLine(-14, -28, 14, -28, ps);
                c.drawLine(-14, -8, 14, -8, ps);
                fill(0xFF4A3018);
                rf.set(-13, -40, 13, -32);
                c.drawOval(rf, p);
                break;
            case Prop.URN:
                if (pr.open) {
                    debris(c, 0xFF8A7A60, pr);
                    break;
                }
                shadow(c, 0.5f);
                fill(0xFF8A7A60);
                path.reset();
                path.moveTo(-6, -34);
                path.lineTo(6, -34);
                path.quadTo(16, -22, 10, -2);
                path.lineTo(-10, -2);
                path.quadTo(-16, -22, -6, -34);
                path.close();
                c.drawPath(path, p);
                fill(0x30000000);
                rf.set(0, -30, 12, -2);
                c.drawRect(rf, p);
                stroke(0xFF4A3A2A, 1.5f);
                c.drawLine(-11, -20, 11, -20, ps);
                break;
            case Prop.CHEST:
                shadow(c, 0.8f);
                fill(0xFF5A3A1A);
                rf.set(-20, -22, 20, 0);
                c.drawRect(rf, p);
                fill(0x30000000);
                rf.set(4, -22, 20, 0);
                c.drawRect(rf, p);
                stroke(0xFFC0A040, 2.5f);
                c.drawLine(-20, -12, 20, -12, ps);
                c.drawLine(-12, -22, -12, 0, ps);
                c.drawLine(12, -22, 12, 0, ps);
                if (pr.open) {
                    fill(0xFF4A2A10);
                    path.reset();
                    path.moveTo(-20, -22);
                    path.lineTo(20, -22);
                    path.lineTo(16, -40);
                    path.lineTo(-24, -40);
                    path.close();
                    c.drawPath(path, p);
                    fill(0xFF100808);
                    rf.set(-18, -24, 18, -20);
                    c.drawRect(rf, p);
                } else {
                    fill(0xFF6A4420);
                    rf.set(-20, -32, 20, -18);
                    c.drawArc(rf, 180, 180, true, p);
                    fill(0xFFE0C050);
                    rf.set(-3, -18, 3, -10);
                    c.drawRect(rf, p);
                }
                break;
            case Prop.SARCOPH: {
                shadow(c, 1.2f);
                int stone = theme == 3 ? 0xFF5A3A34 : theme == 2 ? 0xFF5A6270 : 0xFF6A665E;
                fill(stone);
                path.reset();
                path.moveTo(-34, -12);
                path.lineTo(2, -30);
                path.lineTo(34, -14);
                path.lineTo(34, 0);
                path.lineTo(-2, 18);
                path.lineTo(-34, 2);
                path.close();
                c.drawPath(path, p);
                fill(shade(stone, 0.7f));
                path.reset();
                path.moveTo(-2, 4);
                path.lineTo(34, -14);
                path.lineTo(34, 0);
                path.lineTo(-2, 18);
                path.close();
                c.drawPath(path, p);
                fill(shade(stone, 1.2f));
                float off = pr.open ? 14 : 0;
                path.reset();
                path.moveTo(-34 + off, -14 - off * 0.3f);
                path.lineTo(2 + off, -32 - off * 0.3f);
                path.lineTo(34 + off, -16 - off * 0.3f);
                path.lineTo(-2 + off, 2 - off * 0.3f);
                path.close();
                c.drawPath(path, p);
                if (pr.open) {
                    fill(0xFF0A0808);
                    path.reset();
                    path.moveTo(-30, -12);
                    path.lineTo(-16, -19);
                    path.lineTo(-2, -12);
                    path.lineTo(-16, -5);
                    path.close();
                    c.drawPath(path, p);
                }
                stroke(0x50000000, 1.5f);
                c.drawLine(-16, -22 + (pr.open ? -4 : 0), 16, -6 + (pr.open ? -4 : 0), ps);
                break;
            }
            case Prop.PILLAR: {
                int stone = theme == 3 ? 0xFF5A342C : theme == 2 ? 0xFF56606C : 0xFF625C52;
                shadow(c, 0.9f);
                p.setColor(0xFFFFFFFF);
                p.setShader(new LinearGradient(-16, 0, 16, 0, shade(stone, 1.2f), shade(stone, 0.55f), Shader.TileMode.CLAMP));
                p.setStyle(Paint.Style.FILL);
                rf.set(-14, -150, 14, 0);
                c.drawRect(rf, p);
                p.setShader(null);
                fill(shade(stone, 1.1f));
                rf.set(-20, -160, 20, -146);
                c.drawRect(rf, p);
                rf.set(-20, -8, 20, 4);
                c.drawRect(rf, p);
                stroke(0x30000000, 1.5f);
                for (int i = 1; i < 6; i++) c.drawLine(-14, -146 + i * 24, 14, -146 + i * 24, ps);
                break;
            }
            case Prop.CANDLES:
                for (int i = 0; i < 3; i++) {
                    float x = -10 + i * 9, hh = 12 + (i * 7) % 10;
                    fill(0xFFE8E0C8);
                    rf.set(x - 2.5f, -hh, x + 2.5f, 0);
                    c.drawRect(rf, p);
                    float fl = (float) Math.sin(t * 13 + i * 2) * 1.2f;
                    fill(0xFFFFB030);
                    rf.set(x - 2.5f, -hh - 9 + fl, x + 2.5f, -hh);
                    c.drawOval(rf, p);
                    fill(0xFFFFF0A0);
                    rf.set(x - 1.2f, -hh - 5 + fl, x + 1.2f, -hh);
                    c.drawOval(rf, p);
                }
                break;
            case Prop.BONES:
                stroke(0xFFC8C0A8, 2.5f);
                c.drawLine(-12, -2, 8, 3, ps);
                c.drawLine(-4, 4, 10, -4, ps);
                if (pr.variant % 2 == 0) c.drawLine(-14, 4, -4, -3, ps);
                break;
            case Prop.SKULL:
                fill(0xFFD8D0B8);
                c.drawCircle(0, -5, 6, p);
                fill(0xFF100808);
                c.drawCircle(-2, -6, 1.6f, p);
                c.drawCircle(2.5f, -6, 1.6f, p);
                break;
            case Prop.BLOOD:
                fill(0x90600808);
                rf.set(-22, -8, 18, 6);
                c.drawOval(rf, p);
                rf.set(8, -2, 26, 8);
                c.drawOval(rf, p);
                break;
            case Prop.RUBBLE:
                fill(theme == 3 ? 0xFF4A2A24 : 0xFF4A463E);
                c.drawCircle(-8, -2, 5, p);
                c.drawCircle(4, 1, 4, p);
                c.drawCircle(10, -3, 3, p);
                fill(0x30FFFFFF);
                c.drawCircle(-9, -4, 2, p);
                break;
            case Prop.COBWEB:
                stroke(0x60D0D0D0, 1);
                for (int i = 0; i < 5; i++) {
                    double a = Math.PI + i * Math.PI / 8;
                    c.drawLine(0, -60, (float) Math.cos(a) * 40, -60 + (float) Math.sin(a) * -40 + 20, ps);
                }
                for (int k = 1; k <= 3; k++) {
                    rf.set(-k * 12, -60 - k * 8, k * 12, -60 + k * 8);
                    c.drawArc(rf, 160, 100, false, ps);
                }
                break;
            case Prop.WELL:
                shadow(c, 1.3f);
                fill(0xFF5A5650);
                rf.set(-32, -26, 32, 6);
                c.drawRoundRect(rf, 14, 10, p);
                fill(0xFF0A1420);
                rf.set(-24, -24, 24, -10);
                c.drawOval(rf, p);
                fill(0x5080A0FF);
                rf.set(-16, -21, 16, -13);
                c.drawOval(rf, p);
                stroke(0xFF3A2A1A, 4);
                c.drawLine(-26, -16, -26, -80, ps);
                c.drawLine(26, -16, 26, -80, ps);
                fill(0xFF3A2620);
                path.reset();
                path.moveTo(-36, -76);
                path.lineTo(0, -98);
                path.lineTo(36, -76);
                path.close();
                c.drawPath(path, p);
                stroke(0xFF8A7A5A, 1.5f);
                c.drawLine(0, -76, 0, -40, ps);
                break;
            case Prop.STALL:
                if (pr.variant == 0) {
                    shadow(c, 1.2f);
                    fill(0xFF5A3E24);
                    rf.set(-30, -26, 30, -16);
                    c.drawRect(rf, p);
                    stroke(0xFF3A2614, 3);
                    c.drawLine(-26, -16, -26, 0, ps);
                    c.drawLine(26, -16, 26, 0, ps);
                    c.drawLine(-30, -26, -30, -80, ps);
                    c.drawLine(30, -26, 30, -80, ps);
                    // Markise
                    for (int i = 0; i < 6; i++) {
                        fill(i % 2 == 0 ? 0xFF7A2020 : 0xFFC8B890);
                        rf.set(-34 + i * 11.3f, -86, -34 + (i + 1) * 11.3f, -70);
                        c.drawRect(rf, p);
                    }
                    // Waren
                    fill(0xFFB02020);
                    c.drawCircle(-14, -30, 4, p);
                    fill(0xFF2040C0);
                    c.drawCircle(-4, -30, 4, p);
                    fill(0xFFB02020);
                    c.drawCircle(6, -30, 4, p);
                    fill(0xFFA0A4A8);
                    rf.set(12, -36, 26, -27);
                    c.drawRect(rf, p);
                } else {
                    // Kisten mit Waffen
                    fill(0xFF5A3E24);
                    rf.set(-18, -22, 18, 0);
                    c.drawRect(rf, p);
                    stroke(0xFFB0B4B8, 2.5f);
                    c.drawLine(-8, -22, -12, -54, ps);
                    c.drawLine(0, -22, 2, -58, ps);
                    c.drawLine(8, -22, 14, -50, ps);
                }
                break;
            case Prop.CAMPFIRE: {
                shadow(c, 0.9f);
                stroke(0xFF3A2414, 5);
                c.drawLine(-16, -2, 14, -8, ps);
                c.drawLine(-14, -8, 16, -2, ps);
                fill(0xFF5A5650);
                for (int i = 0; i < 8; i++) {
                    double a = i * Math.PI / 4;
                    c.drawCircle((float) Math.cos(a) * 20, (float) Math.sin(a) * 8 - 3, 4, p);
                }
                fire(c, 0, -6, 1.2f, t);
                break;
            }
            case Prop.TREE: {
                shadow(c, 1.4f);
                stroke(0xFF2A1E14, 7);
                c.drawLine(0, 0, 0, -50, ps);
                int[] cols = {0xFF1A2A1A, 0xFF223322, 0xFF1C2A20};
                for (int i = 0; i < 4; i++) {
                    fill(shade(cols[pr.variant % 3], 1f - i * 0.08f + 0.2f));
                    path.reset();
                    float y0 = -30 - i * 26, wdt = 40 - i * 8;
                    path.moveTo(-wdt, y0);
                    path.lineTo(0, y0 - 50);
                    path.lineTo(wdt, y0);
                    path.close();
                    c.drawPath(path, p);
                }
                break;
            }
            case Prop.CART:
                shadow(c, 1.2f);
                fill(0xFF5A3E24);
                path.reset();
                path.moveTo(-34, -30);
                path.lineTo(20, -40);
                path.lineTo(30, -20);
                path.lineTo(-24, -10);
                path.close();
                c.drawPath(path, p);
                stroke(0xFF2A1E14, 4);
                c.drawCircle(-14, -8, 12, ps);
                c.drawCircle(18, -14, 12, ps);
                c.drawLine(30, -20, 54, -12, ps);
                break;
            case Prop.CRATE:
                shadow(c, 0.7f);
                fill(0xFF6A4A2A);
                rf.set(-15, -28, 15, 0);
                c.drawRect(rf, p);
                stroke(0xFF3A2614, 2);
                c.drawRect(rf, ps);
                c.drawLine(-15, -28, 15, 0, ps);
                break;
            case Prop.GRAVE:
                fill(0x40000000);
                rf.set(-16, -4, 22, 10);
                c.drawOval(rf, p);
                if (pr.variant == 0) {
                    stroke(0xFF6A665E, 5);
                    c.drawLine(0, 0, 0, -40, ps);
                    c.drawLine(-12, -28, 12, -28, ps);
                } else {
                    fill(pr.variant == 1 ? 0xFF6A665E : 0xFF5A5650);
                    path.reset();
                    path.moveTo(-12, 0);
                    path.lineTo(-12, -26);
                    path.quadTo(0, -40, 12, -26);
                    path.lineTo(12, 0);
                    path.close();
                    c.drawPath(path, p);
                    stroke(0x60000000, 1.5f);
                    c.drawLine(-5, -22, 5, -22, ps);
                    c.drawLine(-5, -16, 5, -16, ps);
                }
                fill(0xFF3A3020);
                rf.set(-8, 2, 20, 10);
                c.drawOval(rf, p);
                break;
            default:
                break;
        }
    }

    private void debris(Canvas c, int col, Prop pr) {
        Random r = new Random(pr.tx * 77 + pr.ty);
        fill(col);
        for (int i = 0; i < 6; i++) {
            float x = (r.nextFloat() - 0.5f) * 30, y = (r.nextFloat() - 0.5f) * 12;
            rf.set(x - 5, y - 2, x + 5, y + 2);
            c.drawRect(rf, p);
        }
    }

    public void fire(Canvas c, float x, float y, float s, float t) {
        for (int i = 0; i < 5; i++) {
            float ph = t * 9 + i * 1.3f;
            float fh = (18 + (float) Math.sin(ph) * 6) * s;
            float fx = x + (i - 2) * 5 * s;
            fill(i % 2 == 0 ? 0xD0FF6010 : 0xD0FFA020);
            path.reset();
            path.moveTo(fx - 5 * s, y);
            path.quadTo(fx - 4 * s, y - fh * 0.6f, fx + (float) Math.sin(ph * 1.3f) * 3 * s, y - fh);
            path.quadTo(fx + 4 * s, y - fh * 0.6f, fx + 5 * s, y);
            path.close();
            c.drawPath(path, p);
        }
        fill(0xE0FFF0A0);
        rf.set(x - 6 * s, y - 10 * s, x + 6 * s, y);
        c.drawOval(rf, p);
    }

    public void torch(Canvas c, float t, int seed) {
        stroke(0xFF3A2A1A, 4);
        c.drawLine(0, 0, 4, -14, ps);
        fill(0xFF5A5650);
        rf.set(-4, -2, 8, 4);
        c.drawRect(rf, p);
        fire(c, 4, -14, 0.55f, t + seed);
    }

    public void portal(Canvas c, float t) {
        for (int i = 0; i < 4; i++) {
            int a = 90 - i * 18;
            fill(Color.argb(a, 60 + i * 30, 120 + i * 20, 255));
            float wob = (float) Math.sin(t * 3 + i) * 3;
            rf.set(-22 + i * 4 - wob, -96 + i * 6, 22 - i * 4 + wob, -4 - i * 2);
            c.drawOval(rf, p);
        }
        stroke(0xC0A0D0FF, 3);
        rf.set(-24, -98, 24, -2);
        c.drawOval(rf, ps);
        for (int i = 0; i < 6; i++) {
            double a = t * 2 + i * Math.PI / 3;
            fill(0xC0E0F0FF);
            c.drawCircle((float) Math.cos(a) * 16, -50 + (float) Math.sin(a) * 38, 2, p);
        }
    }

    /** Händlerin Hilde. */
    public void merchant(Canvas c, float t) {
        shadow(c, 0.8f);
        float hip = -44;
        fill(0xFF4A3A5A);
        path.reset();
        path.moveTo(-12, hip - 30);
        path.lineTo(12, hip - 30);
        path.lineTo(18, 0);
        path.lineTo(-18, 0);
        path.close();
        c.drawPath(path, p);
        fill(0xFFC8B890);
        rf.set(-8, hip - 20, 10, -4);
        c.drawRect(rf, p);
        float hy = hip - 40;
        fill(0xFFD8A882);
        c.drawCircle(1, hy, 10, p);
        fill(0xFF8A2A2A);
        path.reset();
        path.moveTo(-11, hy + 2);
        path.quadTo(-12, hy - 14, 1, hy - 13);
        path.quadTo(14, hy - 13, 12, hy + 2);
        path.close();
        c.drawPath(path, p);
        fill(0xFF201010);
        c.drawCircle(-2, hy, 1.4f, p);
        c.drawCircle(4, hy, 1.4f, p);
        float wave = (float) Math.sin(t * 1.5f) * 0.3f;
        limb(c, 8, hip - 24, 18, hip - 10 + wave * 10, 6, 0xFF4A3A5A);
        limb(c, -8, hip - 24, -14, hip - 8, 6, 0xFF4A3A5A);
    }

    // =====================================================================
    // Beute
    // =====================================================================

    public static int rarityColor(int r) {
        switch (r) {
            case Item.MAGIC: return 0xFF6890FF;
            case Item.RARE: return 0xFFFFE050;
            case Item.LEGEND: return 0xFFFF9030;
            default: return 0xFFE8E8E8;
        }
    }

    public void lootOnGround(Canvas c, Loot l, float t) {
        switch (l.kind) {
            case Loot.GOLD:
                fill(0xFFB08A20);
                c.drawCircle(-5, -3, 4, p);
                c.drawCircle(4, -2, 4, p);
                fill(0xFFFFD040);
                c.drawCircle(0, -6, 4, p);
                c.drawCircle(-3, -1, 3, p);
                fill(0xFFFFF0A0);
                c.drawCircle(-1, -7, 1.3f, p);
                break;
            case Loot.HP:
            case Loot.MP:
                potion(c, 0, -2, 0.8f, l.kind == Loot.HP);
                break;
            default:
                icon(c, l.item, 0, -10, 0.55f);
                if (l.item.rarity >= Item.RARE) {
                    int col = rarityColor(l.item.rarity);
                    fill(Color.argb(60 + (int) (Math.sin(t * 4) * 40), Color.red(col), Color.green(col), Color.blue(col)));
                    c.drawCircle(0, -10, 18, p);
                }
                break;
        }
    }

    public void potion(Canvas c, float x, float y, float s, boolean life) {
        fill(life ? 0xFFC01818 : 0xFF2040D0);
        c.drawCircle(x, y - 8 * s, 8 * s, p);
        rf.set(x - 3 * s, y - 22 * s, x + 3 * s, y - 13 * s);
        fill(0xFFB8C8D0);
        c.drawRect(rf, p);
        fill(0xFF6A4A2A);
        rf.set(x - 3.5f * s, y - 25 * s, x + 3.5f * s, y - 21 * s);
        c.drawRect(rf, p);
        fill(0x70FFFFFF);
        c.drawCircle(x - 3 * s, y - 11 * s, 2.5f * s, p);
    }

    /** Symbol eines Gegenstands (für Tasche und Boden), Mitte bei (x,y), Größe ~ 60*s. */
    public void icon(Canvas c, Item it, float x, float y, float s) {
        c.save();
        c.translate(x, y);
        c.scale(s, s);
        int rc = rarityColor(it.rarity);
        switch (it.slot) {
            case Item.WEAPON:
                c.rotate(-45);
                weapon(c, -26, 0, 0, it);
                break;
            case Item.SHIELD:
                shield(c, 0, -2, it, 1.2f);
                break;
            case Item.HELM:
                c.scale(1.6f, 1.6f);
                fill(0xFFD8A882);
                helmet(c, 0, 6, it, true);
                break;
            case Item.ARMOR: {
                fill(armorColor(it));
                path.reset();
                path.moveTo(-14, -22);
                path.lineTo(-26, -14);
                path.lineTo(-20, 0);
                path.lineTo(-14, -4);
                path.lineTo(-14, 22);
                path.lineTo(14, 22);
                path.lineTo(14, -4);
                path.lineTo(20, 0);
                path.lineTo(26, -14);
                path.lineTo(14, -22);
                path.lineTo(6, -18);
                path.lineTo(-6, -18);
                path.close();
                c.drawPath(path, p);
                stroke(0x50000000, 2);
                c.drawPath(path, ps);
                if (it.base >= 3) {
                    for (int i = 0; i < 4; i++) c.drawLine(-12, -8 + i * 7, 12, -8 + i * 7, ps);
                }
                break;
            }
            case Item.GLOVES: {
                int col = it.base >= 1 ? 0xFF8A8E94 : 0xFF6A4A30;
                fill(col);
                rf.set(-14, -10, 6, 18);
                c.drawRoundRect(rf, 6, 6, p);
                for (int i = 0; i < 4; i++) {
                    rf.set(-13 + i * 5, -22, -9 + i * 5, -6);
                    c.drawRoundRect(rf, 2, 2, p);
                }
                rf.set(4, -6, 14, 2);
                c.drawRoundRect(rf, 3, 3, p);
                break;
            }
            case Item.BOOTS: {
                int col = it.base >= 2 ? 0xFF8A8E94 : 0xFF5A4030;
                fill(col);
                rf.set(-12, -22, 4, 12);
                c.drawRect(rf, p);
                rf.set(-12, 4, 18, 16);
                c.drawRoundRect(rf, 6, 6, p);
                fill(0x40000000);
                rf.set(-12, 12, 18, 16);
                c.drawRect(rf, p);
                break;
            }
            case Item.BELT:
                fill(0xFF5A3A20);
                rf.set(-24, -6, 24, 6);
                c.drawRect(rf, p);
                stroke(0xFFC0A040, 3);
                rf.set(-6, -9, 6, 9);
                c.drawRect(rf, ps);
                break;
            case Item.RING:
                stroke(it.rarity == Item.LEGEND ? 0xFFFFB040 : 0xFFD8C060, 5);
                c.drawCircle(0, 4, 12, ps);
                fill(rc);
                c.drawCircle(0, -10, 6, p);
                fill(0x90FFFFFF);
                c.drawCircle(-2, -12, 2, p);
                break;
            default:
                stroke(0xFFD8C060, 2);
                path.reset();
                path.moveTo(-14, -24);
                path.quadTo(0, 6, 14, -24);
                c.drawPath(path, ps);
                fill(0xFFD8C060);
                c.drawCircle(0, 0, 10, p);
                fill(rc);
                c.drawCircle(0, 0, 6, p);
                break;
        }
        c.restore();
    }

    // =====================================================================
    // Effekte
    // =====================================================================

    public static Paint glowPaint(float r, int inner) {
        Paint g = new Paint(Paint.ANTI_ALIAS_FLAG);
        g.setShader(new RadialGradient(0, 0, r, inner, inner & 0x00FFFFFF, Shader.TileMode.CLAMP));
        return g;
    }
}
