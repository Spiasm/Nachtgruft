package de.spiasm.nachtgruft;

import android.app.Activity;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.View;
import android.view.WindowManager;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;

public class MainActivity extends Activity implements Hud.Host, GameView.Host {
    private GameView view;
    private Sound sound;
    private SharedPreferences prefs;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        prefs = getSharedPreferences("nachtgruft", MODE_PRIVATE);
        sound = new Sound(this);
        view = new GameView(this, this, this);
        view.hud.fxVol = prefs.getInt("fx", 8);
        view.hud.ambVol = prefs.getInt("amb", 5);
        view.ren.userZoom = prefs.getFloat("zoom", 1f);
        sound.setVolumes(view.hud.fxVol, view.hud.ambVol);
        view.hud.title = true;
        setContentView(view);
        hideBars();
    }

    private void hideBars() {
        view.setSystemUiVisibility(View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY | View.SYSTEM_UI_FLAG_FULLSCREEN
                | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN);
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) hideBars();
    }

    @Override
    protected void onPause() {
        super.onPause();
        save();
        prefs.edit().putFloat("zoom", view.ren.userZoom).apply();
        sound.pause();
    }

    @Override
    protected void onResume() {
        super.onResume();
        sound.resume();
        hideBars();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        sound.release();
    }

    @Override
    public void onBackPressed() {
        Hud h = view.hud;
        if (h.title) {
            if (h.confirmNew || h.chooseHero) h.confirmNew = h.chooseHero = false;
            else super.onBackPressed();
            return;
        }
        if (h.menuOpen || h.helpOpen || h.confirmNew || h.chooseHero) {
            h.menuOpen = h.helpOpen = h.confirmNew = h.chooseHero = false;
            return;
        }
        if (view.game != null && view.game.request == Game.REQ_WAYPOINT) {
            view.game.request = Game.REQ_NONE;
            return;
        }
        if (h.panelsOpen()) {
            h.closeAll();
            return;
        }
        h.menuOpen = true;
    }

    private File file() {
        return new File(getFilesDir(), "spielstand.dat");
    }

    // ---------- Hud.Host ----------

    @Override
    public void save() {
        Game g = view.game;
        if (g == null) return;
        File tmp = new File(getFilesDir(), "spielstand.tmp");
        try (ObjectOutputStream out = new ObjectOutputStream(new BufferedOutputStream(new FileOutputStream(tmp)))) {
            out.writeObject(g);
        } catch (Exception e) {
            return;
        }
        File f = file();
        if (f.exists() && !f.delete()) return;
        tmp.renameTo(f);
    }

    @Override
    public void newGame(boolean female) {
        Game g = new Game(System.currentTimeMillis(), female);
        view.setGame(g);
        view.hud.title = false;
        view.hud.closeAll();
        if (!prefs.getBoolean("helpSeen", false)) {
            view.hud.helpOpen = true;
            prefs.edit().putBoolean("helpSeen", true).apply();
        }
        save();
    }

    @Override
    public void continueGame() {
        Game g = null;
        try (ObjectInputStream in = new ObjectInputStream(new BufferedInputStream(new FileInputStream(file())))) {
            g = (Game) in.readObject();
            g.initTransient();
            g.hero.recalc();
        } catch (Exception e) {
            g = null;
        }
        if (g == null) {
            view.hud.chooseHero = true;
            return;
        }
        view.setGame(g);
        view.hud.title = false;
        view.hud.closeAll();
    }

    @Override
    public void quit() {
        save();
        prefs.edit().putFloat("zoom", view.ren.userZoom).apply();
        finishAndRemoveTask();
    }

    @Override
    public boolean hasSave() {
        return file().exists();
    }

    @Override
    public void volumes(int fx, int amb) {
        sound.setVolumes(fx, amb);
        prefs.edit().putInt("fx", fx).putInt("amb", amb).apply();
    }

    @Override
    public void click() {
        sound.play(Game.SND_CLICK);
    }

    // ---------- GameView.Host ----------

    @Override
    public void frame(Game g, float dt) {
        if (dt < 0) {
            save();
            return;
        }
        sound.frame(g, dt);
    }
}
