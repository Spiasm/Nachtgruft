package de.spiasm.nachtgruft;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.RectF;
import android.view.MotionEvent;
import android.view.View;

/** Spielschleife und Bedienung per Finger. */
public class GameView extends View {
    public interface Host {
        void frame(Game g, float dt);
    }

    public final Renderer ren = new Renderer();
    public final Hud hud;
    public Game game;
    private final Host host;
    private long last;
    private float clock, saveT;

    // Finger
    private boolean uiTouch, holding, pinching;
    private float downX, downY, curX, curY, holdT, holdRepeat, startDist, startZoom;

    public GameView(Context ctx, Hud.Host hudHost, Host host) {
        super(ctx);
        this.host = host;
        hud = new Hud(ren, hudHost);
    }

    public void setGame(Game g) {
        game = g;
        hud.g = g;
        if (g != null && ren.viewW > 0) ren.snapCamera(g);
    }

    @Override
    protected void onSizeChanged(int w, int h, int ow, int oh) {
        ren.viewW = w;
        ren.viewH = h;
        if (game != null) ren.snapCamera(game);
    }

    @Override
    protected void onDraw(Canvas c) {
        long now = System.nanoTime();
        float dt = last == 0 ? 0 : (now - last) / 1e9f;
        last = now;
        if (dt > 0.1f) dt = 0.1f;
        clock += dt;
        Game g = game;
        if (g != null && !hud.title) {
            boolean paused = hud.menuOpen || hud.helpOpen || hud.confirmNew || g.request == Game.REQ_WAYPOINT || hud.bigWindow();
            if (paused) holding = false;
            if (!paused) {
                // Finger gehalten: Ziel nachführen
                if (holding && !uiTouch && !pinching) {
                    holdT += dt;
                    holdRepeat -= dt;
                    if (holdT > 0.22f && holdRepeat <= 0) {
                        holdRepeat = 0.12f;
                        float[] w = ren.toWorld(curX, curY);
                        g.cmdHold(w[0], w[1]);
                    }
                }
                float left = dt;
                while (left > 0) {
                    float step = Math.min(0.034f, left);
                    g.update(step);
                    left -= step;
                }
            }
            ren.draw(c, g, clock, dt);
            hud.draw(c, clock, dt);
            saveT += dt;
            if (saveT > 30f) {
                saveT = 0;
                host.frame(g, -1);
            }
            host.frame(g, dt);
        } else {
            hud.draw(c, clock, dt);
            if (g != null) host.frame(g, dt);
        }
        postInvalidateOnAnimation();
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN: {
                downX = curX = e.getX();
                downY = curY = e.getY();
                holding = false;
                pinching = false;
                holdT = 0;
                holdRepeat = 0;
                uiTouch = hud.press(downX, downY);
                if (!uiTouch && game != null && !hud.title) {
                    if (hud.mapMode == 2 && !hud.panelsOpen()) hud.mapMode = 1; // Tippen schließt die große Karte
                    else if (!hud.bigWindow()) worldTap(downX, downY);
                }
                break;
            }
            case MotionEvent.ACTION_POINTER_DOWN:
                if (e.getPointerCount() == 2 && !uiTouch) {
                    pinching = true;
                    holding = false;
                    startDist = spread(e);
                    startZoom = ren.userZoom;
                }
                break;
            case MotionEvent.ACTION_MOVE:
                curX = e.getX();
                curY = e.getY();
                if (pinching && e.getPointerCount() >= 2) {
                    float d = spread(e);
                    if (startDist > 10) ren.userZoom = Math.max(0.6f, Math.min(1.6f, startZoom * d / startDist));
                }
                break;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                holding = false;
                pinching = false;
                break;
        }
        return true;
    }

    private void worldTap(float x, float y) {
        Game g = game;
        if (g.dead) return;
        Object best = null;
        float bd = Float.MAX_VALUE;
        // Schriftzüge von Beute zuerst (liegen oben)
        for (int i = ren.hitObj.size() - 1; i >= 0; i--) {
            RectF r = ren.hitRect.get(i);
            if (!r.contains(x, y)) continue;
            Object o = ren.hitObj.get(i);
            float d = Math.abs(r.centerX() - x) + Math.abs(r.centerY() - y);
            if (o instanceof Loot) d -= 10000; // Beschriftungen haben Vorrang
            else if (o instanceof Monster) d -= 5000;
            if (d < bd) {
                bd = d;
                best = o;
            }
        }
        if (best instanceof Monster) {
            g.cmdAttack((Monster) best);
            return;
        }
        if (best instanceof Loot) {
            g.cmdLoot((Loot) best);
            return;
        }
        if (best instanceof Prop) {
            g.cmdProp((Prop) best);
            return;
        }
        if ("npc".equals(best)) {
            g.cmdNpc();
            return;
        }
        if ("portal".equals(best)) {
            g.cmdPortal();
            return;
        }
        float[] w = ren.toWorld(x, y);
        g.cmdMove(w[0], w[1]);
        holding = true;
    }

    private static float spread(MotionEvent e) {
        float dx = e.getX(0) - e.getX(1), dy = e.getY(0) - e.getY(1);
        return (float) Math.sqrt(dx * dx + dy * dy);
    }
}
