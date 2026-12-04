package de.spiasm.nachtgruft;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.ArrayDeque;
import java.util.Random;

/** Eine Karte: die Stadt oder eine Ebene der Gruft. */
public class Level implements Serializable {
    private static final long serialVersionUID = 1L;

    public static final byte ROCK = 0, FLOOR = 1, GRASS = 2, ROAD = 3, HOUSE = 4, PALISADE = 5, DOWN = 6, UP = 7;
    public static final int T_TOWN = 0, T_CRYPT = 1, T_CATA = 2, T_HELL = 3;

    public final int w, h, depth, theme;
    public final byte[] tiles;
    public final byte[] var;      // Bodenvarianten
    public final boolean[] seen;  // schon entdeckt
    public final short[] propAt;  // Index+1 eines blockierenden Props
    public final ArrayList<Monster> monsters = new ArrayList<>();
    public final ArrayList<Prop> props = new ArrayList<>();
    public final ArrayList<Loot> loot = new ArrayList<>();
    public final ArrayList<Shot> shots = new ArrayList<>();
    public final ArrayList<int[]> torches = new ArrayList<>(); // x, y, Seite (0 = Wand oben links, 1 = oben rechts)
    public int startX, startY, downX = -1, downY = -1, upX = -1, upY = -1;
    public int npcX, npcY; // Händlerin in der Stadt
    public int bossRoom = -1;
    public boolean bossAlive;
    public final ArrayList<int[]> rooms = new ArrayList<>();
    public final long seed;

    public Level(int w, int h, int depth, long seed) {
        this.w = w;
        this.h = h;
        this.depth = depth;
        this.seed = seed;
        theme = depth == 0 ? T_TOWN : depth <= 5 ? T_CRYPT : depth <= 10 ? T_CATA : T_HELL;
        tiles = new byte[w * h];
        var = new byte[w * h];
        seen = new boolean[w * h];
        propAt = new short[w * h];
    }

    public boolean in(int x, int y) {
        return x >= 0 && y >= 0 && x < w && y < h;
    }

    public byte tile(int x, int y) {
        return in(x, y) ? tiles[y * w + x] : ROCK;
    }

    public boolean ground(int x, int y) {
        byte t = tile(x, y);
        return t == FLOOR || t == GRASS || t == ROAD || t == DOWN || t == UP;
    }

    public boolean walkable(int x, int y) {
        return ground(x, y) && propAt[y * w + x] == 0;
    }

    public boolean solid(int x, int y) {
        return !ground(x, y);
    }

    /** Ist eine Wand-Kachel neben Boden (wird also gezeichnet)? */
    public boolean wallVisible(int x, int y) {
        if (ground(x, y)) return false;
        for (int dy = -1; dy <= 1; dy++)
            for (int dx = -1; dx <= 1; dx++) if (ground(x + dx, y + dy)) return true;
        return false;
    }

    public boolean lineOfSight(float x0, float y0, float x1, float y1) {
        float dx = x1 - x0, dy = y1 - y0;
        float d = (float) Math.sqrt(dx * dx + dy * dy);
        int steps = (int) (d * 3) + 1;
        for (int i = 1; i < steps; i++) {
            float t = i / (float) steps;
            int tx = (int) Math.floor(x0 + dx * t), ty = (int) Math.floor(y0 + dy * t);
            if (solid(tx, ty)) return false;
        }
        return true;
    }

    public void addProp(Prop p) {
        props.add(p);
        if (p.blocks()) propAt[p.ty * w + p.tx] = (short) props.size();
    }

    public void refreshPropGrid() {
        java.util.Arrays.fill(propAt, (short) 0);
        for (int i = 0; i < props.size(); i++) {
            Prop p = props.get(i);
            if (p.blocks()) propAt[p.ty * w + p.tx] = (short) (i + 1);
        }
    }

    public Prop propAt(int x, int y) {
        for (Prop p : props) if (p.tx == x && p.ty == y) return p;
        return null;
    }

    // =====================================================================
    // Stadt
    // =====================================================================

    public static Level town() {
        Level L = new Level(34, 34, 0, 77);
        Random r = new Random(77);
        int W = L.w, H = L.h;
        for (int y = 0; y < H; y++)
            for (int x = 0; x < W; x++) {
                byte t = GRASS;
                if (x <= 1 || y <= 1 || x >= W - 2 || y >= H - 2) t = PALISADE;
                L.tiles[y * W + x] = t;
                L.var[y * W + x] = (byte) r.nextInt(8);
            }
        // Wege: Kreuz durch die Mitte und zum Gruft-Eingang oben
        for (int i = 2; i < W - 2; i++) {
            L.set(i, 17, ROAD);
            L.set(i, 18, ROAD);
            L.set(16, i, ROAD);
            L.set(17, i, ROAD);
        }
        // Platz um den Brunnen
        for (int y = 14; y <= 21; y++) for (int x = 13; x <= 20; x++) L.set(x, y, ROAD);
        // Häuser
        L.house(4, 4, 6, 5);
        L.house(23, 4, 6, 6);
        L.house(4, 23, 7, 5);
        L.house(24, 24, 5, 5);
        L.house(5, 12, 4, 4);
        // Gruft-Eingang oben in der Mitte (Friedhof)
        for (int y = 2; y <= 8; y++) for (int x = 12; x <= 21; x++) L.set(x, y, GRASS);
        for (int y = 3; y <= 5; y++) for (int x = 15; x <= 18; x++) L.set(x, y, HOUSE);
        L.set(16, 6, DOWN);
        L.set(17, 6, DOWN);
        L.downX = 16;
        L.downY = 7;
        for (int x = 15; x <= 18; x++) L.set(x, 7, ROAD);
        // Gräber
        int[][] graves = {{12, 3}, {13, 5}, {12, 7}, {20, 3}, {21, 5}, {20, 7}, {13, 8}, {21, 8}};
        for (int[] g : graves) L.addProp(new Prop(Prop.GRAVE, g[0], g[1], r.nextInt(3)));
        // Brunnen, Händlerin, Lagerfeuer
        L.addProp(new Prop(Prop.WELL, 16, 17, 0));
        L.addProp(new Prop(Prop.STALL, 22, 14, 0));
        L.addProp(new Prop(Prop.STALL, 23, 14, 1));
        L.npcX = 22;
        L.npcY = 15;
        L.addProp(new Prop(Prop.CAMPFIRE, 12, 20, 0));
        L.addProp(new Prop(Prop.CART, 22, 20, 0));
        L.addProp(new Prop(Prop.CRATE, 21, 21, 0));
        L.addProp(new Prop(Prop.CRATE, 23, 20, 1));
        L.addProp(new Prop(Prop.CRATE, 11, 15, 2));
        // Bäume
        for (int i = 0; i < 40; i++) {
            int x = 3 + r.nextInt(W - 6), y = 3 + r.nextInt(H - 6);
            if (L.tile(x, y) != GRASS || L.propAt[y * W + x] != 0) continue;
            if (Math.abs(x - 16.5f) < 4 && Math.abs(y - 17.5f) < 5) continue;
            if (x >= 11 && x <= 22 && y <= 9) continue;
            boolean nearRoad = false;
            for (int dy = -1; dy <= 1; dy++) for (int dx = -1; dx <= 1; dx++) if (L.tile(x + dx, y + dy) == ROAD || L.tile(x + dx, y + dy) == HOUSE) nearRoad = true;
            if (nearRoad) continue;
            L.addProp(new Prop(Prop.TREE, x, y, r.nextInt(3)));
        }
        L.startX = 16;
        L.startY = 20;
        // Fackeln an den Häusern
        L.torches.add(new int[]{14, 5, 1});
        L.torches.add(new int[]{19, 5, 1});
        java.util.Arrays.fill(L.seen, true);
        return L;
    }

    private Prop addPropRet(Prop p) {
        addProp(p);
        return p;
    }

    private void set(int x, int y, byte t) {
        if (in(x, y)) tiles[y * w + x] = t;
    }

    private void house(int x0, int y0, int ww, int hh) {
        for (int y = y0; y < y0 + hh; y++) for (int x = x0; x < x0 + ww; x++) set(x, y, HOUSE);
    }

    // =====================================================================
    // Gruft
    // =====================================================================

    public static Level dungeon(int depth, long seed) {
        Random r = new Random(seed);
        int size = Math.min(76, 54 + depth * 2);
        Level L = new Level(size, size, depth, seed);
        boolean bossLevel = depth % 5 == 0;
        // Räume
        int tries = 0;
        int wanted = 13 + Math.min(8, depth);
        while (L.rooms.size() < wanted && tries++ < 600) {
            int rw = 5 + r.nextInt(7), rh = 5 + r.nextInt(7);
            if (L.rooms.size() == 0) {
                rw = 7;
                rh = 7;
            }
            if (bossLevel && L.rooms.size() == 1) {
                rw = 13;
                rh = 13;
            }
            int rx = 2 + r.nextInt(size - rw - 4), ry = 2 + r.nextInt(size - rh - 4);
            boolean ok = true;
            for (int[] o : L.rooms)
                if (rx < o[0] + o[2] + 3 && rx + rw + 3 > o[0] && ry < o[1] + o[3] + 3 && ry + rh + 3 > o[1]) {
                    ok = false;
                    break;
                }
            if (!ok) continue;
            L.rooms.add(new int[]{rx, ry, rw, rh});
        }
        for (int[] rm : L.rooms) L.carve(rm[0], rm[1], rm[2], rm[3]);
        // Gänge: jeden Raum mit dem nächsten schon verbundenen verbinden
        for (int i = 1; i < L.rooms.size(); i++) {
            int[] a = L.rooms.get(i);
            int best = 0;
            float bd = Float.MAX_VALUE;
            for (int j = 0; j < i; j++) {
                int[] b = L.rooms.get(j);
                float d = dist(cx(a), cy(a), cx(b), cy(b));
                if (d < bd) {
                    bd = d;
                    best = j;
                }
            }
            L.corridor(cx(a), cy(a), cx(L.rooms.get(best)), cy(L.rooms.get(best)), r);
        }
        for (int i = 0; i < 3; i++) {
            int a = r.nextInt(L.rooms.size()), b = r.nextInt(L.rooms.size());
            if (a != b) L.corridor(cx(L.rooms.get(a)), cy(L.rooms.get(a)), cx(L.rooms.get(b)), cy(L.rooms.get(b)), r);
        }
        for (int i = 0; i < L.tiles.length; i++) L.var[i] = (byte) r.nextInt(8);

        // Start
        int[] s = L.rooms.get(0);
        L.startX = cx(s);
        L.startY = cy(s);
        L.upX = s[0] + 1;
        L.upY = s[1];
        L.tiles[(s[1] - 1) * L.w + s[0] + 1] = UP;
        L.tiles[(s[1] - 1) * L.w + s[0] + 2] = UP;
        L.upY = s[1];

        // Entfernungen vom Start -> Abgang im entferntesten Raum
        int[] dist = L.bfs(L.startX, L.startY);
        int far = 1;
        int fd = -1;
        for (int i = 1; i < L.rooms.size(); i++) {
            int[] rm = L.rooms.get(i);
            int d = dist[cy(rm) * L.w + cx(rm)];
            if (d > fd) {
                fd = d;
                far = i;
            }
        }
        int stairRoom = bossLevel ? 1 : far;
        if (bossLevel) {
            // sicherstellen, dass der Boss-Raum nicht zu nah am Start liegt -> sonst entferntesten nehmen
            int[] b = L.rooms.get(1);
            if (dist[cy(b) * L.w + cx(b)] < fd / 2) stairRoom = far;
            L.bossRoom = stairRoom;
        }
        int[] sr = L.rooms.get(stairRoom);
        int sx = sr[0] + sr[2] / 2, sy = sr[1];
        L.tiles[(sy - 1) * L.w + sx] = DOWN;
        L.tiles[(sy - 1) * L.w + sx + 1] = DOWN;
        L.downX = sx;
        L.downY = sy;

        // Säulen in großen Räumen
        for (int i = 0; i < L.rooms.size(); i++) {
            int[] rm = L.rooms.get(i);
            if (rm[2] >= 9 && rm[3] >= 9 && r.nextFloat() < 0.8f) {
                int px0 = rm[0] + 2, px1 = rm[0] + rm[2] - 3, py0 = rm[1] + 2, py1 = rm[1] + rm[3] - 3;
                L.addProp(new Prop(Prop.PILLAR, px0, py0, 0));
                L.addProp(new Prop(Prop.PILLAR, px1, py0, 0));
                L.addProp(new Prop(Prop.PILLAR, px0, py1, 0));
                L.addProp(new Prop(Prop.PILLAR, px1, py1, 0));
            }
        }
        // Fackeln
        for (int i = 0; i < L.rooms.size(); i++) {
            int[] rm = L.rooms.get(i);
            int n = 1 + r.nextInt(2);
            for (int k = 0; k < n; k++) {
                if (r.nextBoolean()) {
                    int tx = rm[0] + 1 + r.nextInt(rm[2] - 2);
                    if (L.solid(tx, rm[1] - 1) && L.tile(tx, rm[1] - 1) == ROCK) L.torches.add(new int[]{tx, rm[1] - 1, 1});
                } else {
                    int ty = rm[1] + 1 + r.nextInt(rm[3] - 2);
                    if (L.solid(rm[0] - 1, ty)) L.torches.add(new int[]{rm[0] - 1, ty, 0});
                }
            }
        }
        // Deko und Behälter
        for (int i = 0; i < L.rooms.size(); i++) {
            int[] rm = L.rooms.get(i);
            int n = 2 + r.nextInt(4);
            for (int k = 0; k < n; k++) {
                int[] p = L.edgeSpot(rm, r);
                if (p == null) continue;
                int kind = r.nextFloat() < 0.6f ? Prop.BARREL : Prop.URN;
                L.addProp(new Prop(kind, p[0], p[1], r.nextInt(3)));
            }
            if (i > 0 && r.nextFloat() < 0.22f) {
                int[] p = L.edgeSpot(rm, r);
                if (p != null) L.addProp(new Prop(Prop.CHEST, p[0], p[1], r.nextInt(2)));
            }
            if (i > 0 && r.nextFloat() < 0.25f && rm[2] >= 7) {
                int x = cx(rm) + r.nextInt(3) - 1, y = cy(rm) + r.nextInt(3) - 1;
                if (L.walkable(x, y) && L.free(x, y)) L.addProp(new Prop(Prop.SARCOPH, x, y, r.nextInt(2)));
            }
            if (r.nextFloat() < 0.3f) {
                int[] p = L.edgeSpot(rm, r);
                if (p != null) L.addProp(new Prop(Prop.CANDLES, p[0], p[1], 0));
            }
            int deco = 3 + r.nextInt(6);
            for (int k = 0; k < deco; k++) {
                int x = rm[0] + r.nextInt(rm[2]), y = rm[1] + r.nextInt(rm[3]);
                if (!L.walkable(x, y) || L.propAt(x, y) != null) continue;
                int[] kinds = {Prop.BONES, Prop.SKULL, Prop.BLOOD, Prop.RUBBLE, Prop.BONES};
                L.addProp(new Prop(kinds[r.nextInt(kinds.length)], x, y, r.nextInt(4)));
            }
            // Spinnweben in Ecken
            if (r.nextFloat() < 0.5f) L.addProp(new Prop(Prop.COBWEB, rm[0], rm[1], 0));
        }
        // Monster
        L.populate(r, depth, bossLevel);
        return L;
    }

    private boolean free(int x, int y) {
        if (x == startX && y == startY) return false;
        if (Math.abs(x - downX) <= 1 && Math.abs(y - downY) <= 1) return false;
        if (Math.abs(x - upX) <= 2 && Math.abs(y - upY) <= 1) return false;
        for (Prop p : props) if (p.tx == x && p.ty == y) return false;
        return true;
    }

    /** Freier Platz am Rand eines Raumes, der keinen Durchgang versperrt. */
    private int[] edgeSpot(int[] rm, Random r) {
        for (int t = 0; t < 20; t++) {
            int x, y;
            switch (r.nextInt(4)) {
                case 0: x = rm[0]; y = rm[1] + r.nextInt(rm[3]); break;
                case 1: x = rm[0] + rm[2] - 1; y = rm[1] + r.nextInt(rm[3]); break;
                case 2: x = rm[0] + r.nextInt(rm[2]); y = rm[1]; break;
                default: x = rm[0] + r.nextInt(rm[2]); y = rm[1] + rm[3] - 1; break;
            }
            if (!walkable(x, y) || !free(x, y)) continue;
            // nicht vor einen Gang stellen: alle 4 Nachbarn außerhalb des Raums müssen Fels sein
            boolean door = false;
            int[][] d4 = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
            for (int[] d : d4) {
                int nx = x + d[0], ny = y + d[1];
                boolean inside = nx >= rm[0] && nx < rm[0] + rm[2] && ny >= rm[1] && ny < rm[1] + rm[3];
                if (!inside && ground(nx, ny)) door = true;
            }
            if (door) continue;
            return new int[]{x, y};
        }
        return null;
    }

    private void populate(Random r, int depth, boolean bossLevel) {
        ArrayList<Integer> pool = new ArrayList<>();
        for (int t = 0; t < Monster.TYPES.length; t++) if ((int) Monster.TYPES[t][8] <= depth) pool.add(t);
        float density = 1f + Math.min(1.2f, depth * 0.08f);
        for (int i = 1; i < rooms.size(); i++) {
            int[] rm = rooms.get(i);
            if (bossLevel && i == bossRoom) {
                Monster b = Monster.makeBoss(depth, r);
                b.x = cx(rm) + 0.5f;
                b.y = cy(rm) + 0.5f;
                monsters.add(b);
                bossAlive = true;
                for (int k = 0; k < 4; k++) spawnNear(Monster.make(Monster.T_SKEL, depth, r), cx(rm), cy(rm), r);
                continue;
            }
            if (r.nextFloat() < 0.15f) continue; // ab und zu ein leerer Raum
            // neuere Gegnerarten etwas bevorzugen
            int type = pool.get(Math.max(0, pool.size() - 1 - (int) (Math.abs(r.nextGaussian()) * 3)));
            int n = (int) ((2 + r.nextInt(3)) * density);
            if (type == Monster.T_BAT) n += 2;
            if (type == Monster.T_KNIGHT || type == Monster.T_HOUND) n = Math.max(2, n - 1);
            boolean elite = r.nextFloat() < 0.12f + depth * 0.01f;
            for (int k = 0; k < n; k++) {
                int tp = type;
                if (type == Monster.T_ARCHER && k % 2 == 1) tp = Monster.T_SKEL;
                if (type == Monster.T_CULTIST && k % 3 == 2 && depth >= 2) tp = Monster.T_BANDIT;
                Monster m = Monster.make(tp, depth, r);
                if (elite && k == 0) m.makeElite(r);
                else if (elite) {
                    m.minion = true;
                    m.maxHp = Math.round(m.maxHp * 1.4f);
                    m.hp = m.maxHp;
                    m.xp = Math.round(m.xp * 1.5f);
                }
                spawnNear(m, rm[0] + r.nextInt(rm[2]), rm[1] + r.nextInt(rm[3]), r);
            }
        }
        // ein paar Streuner in Gängen
        int extra = 3 + depth / 2;
        for (int k = 0; k < extra; k++) {
            for (int t = 0; t < 30; t++) {
                int x = r.nextInt(w), y = r.nextInt(h);
                if (!walkable(x, y) || dist(x, y, startX, startY) < 12) continue;
                Monster m = Monster.make(pool.get(r.nextInt(pool.size())), depth, r);
                m.x = x + 0.5f;
                m.y = y + 0.5f;
                monsters.add(m);
                break;
            }
        }
    }

    public boolean spawnNear(Monster m, int x, int y, Random r) {
        for (int rad = 0; rad < 5; rad++)
            for (int t = 0; t < 12; t++) {
                int nx = x + r.nextInt(rad * 2 + 1) - rad, ny = y + r.nextInt(rad * 2 + 1) - rad;
                if (!walkable(nx, ny)) continue;
                if (dist(nx, ny, startX, startY) < 6) continue;
                boolean taken = false;
                for (Monster o : monsters) if ((int) o.x == nx && (int) o.y == ny) taken = true;
                if (taken) continue;
                m.x = nx + 0.5f;
                m.y = ny + 0.5f;
                monsters.add(m);
                return true;
            }
        return false;
    }

    private void carve(int x0, int y0, int ww, int hh) {
        for (int y = y0; y < y0 + hh; y++) for (int x = x0; x < x0 + ww; x++) set(x, y, FLOOR);
    }

    private void corridor(int x0, int y0, int x1, int y1, Random r) {
        boolean hFirst = r.nextBoolean();
        if (hFirst) {
            hline(x0, x1, y0);
            vline(y0, y1, x1);
        } else {
            vline(y0, y1, x0);
            hline(x0, x1, y1);
        }
    }

    private void hline(int x0, int x1, int y) {
        for (int x = Math.min(x0, x1); x <= Math.max(x0, x1); x++) {
            set(x, y, FLOOR);
            set(x, y + 1, FLOOR);
        }
    }

    private void vline(int y0, int y1, int x) {
        for (int y = Math.min(y0, y1); y <= Math.max(y0, y1) + 1; y++) {
            set(x, y, FLOOR);
            set(x + 1, y, FLOOR);
        }
    }

    public int[] bfs(int sx, int sy) {
        int[] d = new int[w * h];
        java.util.Arrays.fill(d, Integer.MAX_VALUE);
        ArrayDeque<Integer> q = new ArrayDeque<>();
        d[sy * w + sx] = 0;
        q.add(sy * w + sx);
        while (!q.isEmpty()) {
            int c = q.poll();
            int x = c % w, y = c / w;
            int[][] d4 = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
            for (int[] o : d4) {
                int nx = x + o[0], ny = y + o[1];
                if (!ground(nx, ny)) continue;
                int ni = ny * w + nx;
                if (d[ni] != Integer.MAX_VALUE) continue;
                d[ni] = d[c] + 1;
                q.add(ni);
            }
        }
        return d;
    }

    static int cx(int[] r) {
        return r[0] + r[2] / 2;
    }

    static int cy(int[] r) {
        return r[1] + r[3] / 2;
    }

    static float dist(float ax, float ay, float bx, float by) {
        float dx = ax - bx, dy = ay - by;
        return (float) Math.sqrt(dx * dx + dy * dy);
    }

    /** Entdecken rund um den Helden (mit Sichtlinie). */
    public void reveal(float hx, float hy, int rad) {
        int cx = (int) hx, cy = (int) hy;
        for (int y = cy - rad; y <= cy + rad; y++)
            for (int x = cx - rad; x <= cx + rad; x++) {
                if (!in(x, y) || seen[y * w + x]) continue;
                if ((x - cx) * (x - cx) + (y - cy) * (y - cy) > rad * rad) continue;
                // Wände sind sichtbar, wenn ein Nachbar-Boden sichtbar ist
                if (lineOfSight(hx, hy, x + 0.5f, y + 0.5f)) {
                    seen[y * w + x] = true;
                    if (!ground(x, y)) continue;
                    for (int dy = -1; dy <= 1; dy++) for (int dx = -1; dx <= 1; dx++) if (in(x + dx, y + dy) && solid(x + dx, y + dy)) seen[(y + dy) * w + x + dx] = true;
                }
            }
    }
}
