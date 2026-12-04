package de.spiasm.nachtgruft;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.PriorityQueue;

/** Wegsuche (A*) auf dem Kachelraster, 8 Richtungen. */
public final class Path {
    private Path() {
    }

    public static ArrayList<int[]> find(Level lv, int sx, int sy, int gx, int gy, int maxNodes, boolean allowBlockedGoal) {
        int w = lv.w, h = lv.h;
        if (gx < 0 || gy < 0 || gx >= w || gy >= h) return null;
        if (!allowBlockedGoal && !lv.walkable(gx, gy)) return null;
        int n = w * h;
        float[] g = new float[n];
        int[] from = new int[n];
        boolean[] closed = new boolean[n];
        Arrays.fill(g, Float.MAX_VALUE);
        Arrays.fill(from, -1);
        int start = sy * w + sx, goal = gy * w + gx;
        g[start] = 0;
        PriorityQueue<float[]> open = new PriorityQueue<>((a, b) -> Float.compare(a[0], b[0]));
        open.add(new float[]{heur(sx, sy, gx, gy), start});
        int count = 0;
        int best = start;
        float bestH = heur(sx, sy, gx, gy);
        while (!open.isEmpty()) {
            float[] cur = open.poll();
            int c = (int) cur[1];
            if (closed[c]) continue;
            closed[c] = true;
            if (c == goal) break;
            if (++count > maxNodes) break;
            int cx = c % w, cy = c / w;
            float hh = heur(cx, cy, gx, gy);
            if (hh < bestH) {
                bestH = hh;
                best = c;
            }
            for (int dy = -1; dy <= 1; dy++)
                for (int dx = -1; dx <= 1; dx++) {
                    if (dx == 0 && dy == 0) continue;
                    int nx = cx + dx, ny = cy + dy;
                    if (nx < 0 || ny < 0 || nx >= w || ny >= h) continue;
                    int ni = ny * w + nx;
                    boolean isGoal = ni == goal;
                    if (!lv.walkable(nx, ny) && !(isGoal && allowBlockedGoal)) continue;
                    if (dx != 0 && dy != 0 && (!lv.walkable(cx + dx, cy) || !lv.walkable(cx, cy + dy))) continue;
                    float ng = g[c] + (dx != 0 && dy != 0 ? 1.414f : 1f);
                    if (ng < g[ni]) {
                        g[ni] = ng;
                        from[ni] = c;
                        open.add(new float[]{ng + heur(nx, ny, gx, gy), ni});
                    }
                }
        }
        int end = closed[goal] ? goal : best;
        if (end == start) return null;
        ArrayList<int[]> p = new ArrayList<>();
        int c = end;
        while (c != start && c != -1) {
            p.add(0, new int[]{c % w, c / w});
            c = from[c];
        }
        if (allowBlockedGoal && !p.isEmpty() && end == goal && !lv.walkable(gx, gy)) p.remove(p.size() - 1);
        return p;
    }

    private static float heur(int x, int y, int gx, int gy) {
        int dx = Math.abs(x - gx), dy = Math.abs(y - gy);
        return Math.max(dx, dy) + 0.414f * Math.min(dx, dy);
    }
}
