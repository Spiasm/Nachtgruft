package de.spiasm.nachtgruft;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.Random;

/** Der ganze Spielstand und die Spielregeln (ohne Android). */
public class Game implements Serializable {
    private static final long serialVersionUID = 1L;

    // Töne
    public static final int SND_SWING = 1, SND_HIT = 2, SND_BONE = 3, SND_DIE_UNDEAD = 4, SND_DIE_FLESH = 5, SND_HURT = 6,
            SND_GOLD = 7, SND_ITEM = 8, SND_POTION = 9, SND_LEVELUP = 10, SND_WHIRL = 11, SND_SHOUT = 12, SND_ARROW = 13,
            SND_FIREBALL = 14, SND_BREAK = 15, SND_CHEST = 16, SND_STAIRS = 17, SND_PORTAL = 18, SND_CLICK = 19,
            SND_BOSS = 20, SND_BLOCK = 21, SND_GROAN = 22, SND_EXPLODE = 23, SND_DEATH = 24, SND_BUY = 25, SND_ERROR = 26,
            SND_LEGEND = 27, SND_HURT_F = 30, SND_COUNT = 31;

    // Anfragen an die Oberfläche
    public static final int REQ_NONE = 0, REQ_WAYPOINT = 1, REQ_SHOP = 2;

    // Ziele zum Benutzen
    public static final int USE_DOWN = 1, USE_UP = 2, USE_NPC = 3, USE_PORTAL = 4, USE_WELL = 5;

    public static final float WHIRL_COST = 10, SHOUT_COST = 18;

    public final Hero hero = new Hero();
    public transient Level town;
    public Level level;
    public int depth; // 0 = Stadt
    public long seedBase;
    public final Random rng;
    public float time;

    // Stadtportal
    public Level portalLevel;
    public int portalDepth;
    public float portalX, portalY; // im Dungeon
    public static final float TOWN_PORTAL_X = 19.5f, TOWN_PORTAL_Y = 20.5f;

    public final ArrayList<Item> shop = new ArrayList<>();
    public boolean dead;
    public float deadT;
    public int request;
    public String bossName;
    public float bossT;

    // flüchtige Dinge
    public transient ArrayList<Fx> fx;
    public transient ArrayList<Integer> sounds;
    public transient ArrayList<Msg> msgs;
    public transient float revealT, shake;
    private transient int padTile = -1;

    public static class Msg {
        public String text;
        public int color;
        public float t;
    }

    public Game(long seed) {
        this(seed, false);
    }

    public Game(long seed, boolean female) {
        hero.female = female;
        hero.name = female ? "Kriegerin" : "Krieger";
        seedBase = seed;
        rng = new Random(seed);
        initTransient();
        town = Level.town();
        level = town;
        depth = 0;
        hero.x = town.startX + 0.5f;
        hero.y = town.startY + 0.5f;
        restockShop();
        msg("Willkommen in Rabenfurt. Unter dem Friedhof erwacht das Böse ...", 0xFFD8C8A0);
        msg("Tippe auf den Boden zum Laufen, auf Gegner zum Angreifen.", 0xFFB0B0B0);
    }

    public void initTransient() {
        fx = new ArrayList<>();
        sounds = new ArrayList<>();
        msgs = new ArrayList<>();
        if (town == null) town = Level.town();
        if (depth == 0) level = town;
    }

    // ===================================================================
    // Meldungen, Effekte
    // ===================================================================

    public void msg(String s, int color) {
        Msg m = new Msg();
        m.text = s;
        m.color = color;
        msgs.add(m);
        if (msgs.size() > 5) msgs.remove(0);
    }

    void snd(int id) {
        if (sounds.size() < 24) sounds.add(id);
    }

    Fx fx(int kind, float x, float y) {
        Fx f = new Fx();
        f.kind = kind;
        f.x = x;
        f.y = y;
        if (fx.size() < 400) fx.add(f);
        return f;
    }

    void text(float x, float y, String s, int color) {
        Fx f = fx(Fx.TEXT, x, y);
        f.text = s;
        f.color = color;
        f.life = 1.1f;
        f.z = 1.4f;
        f.vz = 1.2f;
        f.vx = (rng.nextFloat() - 0.5f) * 0.4f;
    }

    void burst(int kind, float x, float y, int n, int color) {
        for (int i = 0; i < n; i++) {
            Fx f = fx(kind, x, y);
            float a = rng.nextFloat() * 6.28f, s = 0.6f + rng.nextFloat() * 1.8f;
            f.vx = (float) Math.cos(a) * s;
            f.vy = (float) Math.sin(a) * s;
            f.z = 0.6f + rng.nextFloat() * 0.6f;
            f.vz = 1f + rng.nextFloat() * 2.5f;
            f.life = 0.5f + rng.nextFloat() * 0.6f;
            f.size = 0.6f + rng.nextFloat() * 0.8f;
            f.color = color;
        }
    }

    // ===================================================================
    // Befehle von der Oberfläche
    // ===================================================================

    void clearOrders() {
        hero.target = null;
        hero.propTarget = null;
        hero.lootTarget = null;
        hero.useTarget = -1;
    }

    public void cmdMove(float wx, float wy) {
        if (dead) return;
        clearOrders();
        int tx = (int) Math.floor(wx), ty = (int) Math.floor(wy);
        if (!level.in(tx, ty)) return;
        // Treppen / Portal / Brunnen / Händlerin direkt antippen
        byte t = level.tile(tx, ty);
        if (t == Level.DOWN) {
            useTarget(USE_DOWN, level.downX, level.downY);
            return;
        }
        if (t == Level.UP) {
            useTarget(USE_UP, level.upX, level.upY);
            return;
        }
        heroPath(tx, ty, true);
    }

    /** Gedrückt halten: nur das Ziel nachführen. */
    public void cmdHold(float wx, float wy) {
        if (dead || hero.target != null) return;
        int tx = (int) Math.floor(wx), ty = (int) Math.floor(wy);
        if (!level.in(tx, ty)) return;
        hero.propTarget = null;
        hero.lootTarget = null;
        hero.useTarget = -1;
        heroPath(tx, ty, true);
    }

    /** Held bleibt stehen (z. B. wenn ein Fenster geöffnet wird). */
    public void stopHero() {
        clearOrders();
        hero.path = null;
        hero.walking = false;
    }

    /** Steuerkreuz: Richtung in Welt-Koordinaten (Länge egal), active=false zum Loslassen. */
    public void cmdPad(boolean active, float wx, float wy) {
        Hero h = hero;
        if (dead || !active) {
            if (h.padActive) h.walking = false;
            h.padActive = false;
            return;
        }
        float d = (float) Math.sqrt(wx * wx + wy * wy);
        if (d < 0.001f) return;
        h.padActive = true;
        h.padX = wx / d * 2f;
        h.padY = wy / d * 2f;
    }

    public void cmdAttack(Monster m) {
        if (dead || m == null || !m.alive()) return;
        clearOrders();
        hero.target = m;
        hero.path = null;
    }

    public void cmdProp(Prop p) {
        if (dead) return;
        clearOrders();
        if (p.kind == Prop.WELL) {
            useTarget(USE_WELL, p.tx, p.ty);
            return;
        }
        if (p.kind == Prop.STALL) {
            useTarget(USE_NPC, level.npcX, level.npcY);
            return;
        }
        if (!p.usable()) {
            heroPath(p.tx, p.ty, true);
            return;
        }
        hero.propTarget = p;
        heroPath(p.tx, p.ty, true);
    }

    public void cmdLoot(Loot l) {
        if (dead) return;
        clearOrders();
        hero.lootTarget = l;
        heroPath((int) l.x, (int) l.y, true);
    }

    public void cmdNpc() {
        clearOrders();
        useTarget(USE_NPC, level.npcX, level.npcY);
    }

    public void cmdPortal() {
        clearOrders();
        useTarget(USE_PORTAL, (int) TOWN_PORTAL_X, (int) TOWN_PORTAL_Y);
    }

    private void useTarget(int what, int tx, int ty) {
        hero.useTarget = what;
        heroPath(tx, ty, true);
        if (hero.path == null && dist(hero.x, hero.y, tx + 0.5f, ty + 0.5f) < 1.6f) arrive();
    }

    private void heroPath(int tx, int ty, boolean allowBlocked) {
        int hx = (int) hero.x, hy = (int) hero.y;
        if (hx == tx && hy == ty) {
            hero.path = null;
            return;
        }
        hero.path = Path.find(level, hx, hy, tx, ty, 2500, allowBlocked);
    }

    public boolean cmdWhirl() {
        if (dead || depth == 0) return false;
        if (hero.mana < WHIRL_COST) {
            msg("Nicht genug Mana.", 0xFF8090FF);
            snd(SND_ERROR);
            return false;
        }
        if (hero.whirlT > 0) return false;
        hero.mana -= WHIRL_COST;
        hero.whirlT = 0.55f;
        snd(SND_WHIRL);
        int hits = 0;
        for (Monster m : level.monsters) {
            if (!m.alive()) continue;
            if (dist(hero.x, hero.y, m.x, m.y) <= 2.1f) {
                int d = Math.round(hero.rollDamage(rng) * 1.3f) + hero.fire;
                damageMonster(m, d, rng.nextInt(100) < hero.crit);
                hits++;
            }
        }
        Fx f = fx(Fx.RING, hero.x, hero.y);
        f.life = 0.45f;
        f.size = 2.1f;
        f.color = 0xFFE0E0FF;
        for (Prop p : level.props) if (p.usable() && (p.kind == Prop.BARREL || p.kind == Prop.URN) && dist(hero.x, hero.y, p.tx + 0.5f, p.ty + 0.5f) < 2.1f) useProp(p);
        return hits > 0;
    }

    public boolean cmdShout() {
        if (dead || depth == 0) return false;
        if (hero.mana < SHOUT_COST) {
            msg("Nicht genug Mana.", 0xFF8090FF);
            snd(SND_ERROR);
            return false;
        }
        hero.mana -= SHOUT_COST;
        hero.shoutBuff = 10f;
        snd(SND_SHOUT);
        shake = 0.35f;
        Fx f = fx(Fx.RING, hero.x, hero.y);
        f.life = 0.7f;
        f.size = 5f;
        f.color = 0xFFFFB040;
        for (Monster m : level.monsters) {
            if (!m.alive()) continue;
            if (dist(hero.x, hero.y, m.x, m.y) <= 5f) {
                m.stunT = m.boss ? 1f : 2.5f;
                m.aware = true;
                text(m.x, m.y, "Betäubt", 0xFFFFC060);
            }
        }
        return true;
    }

    public void cmdPotion(boolean life) {
        if (dead) return;
        if (hero.potionT > 0) return;
        if (life) {
            if (hero.hpPots <= 0) {
                msg("Keine Heiltränke mehr.", 0xFFFF8080);
                snd(SND_ERROR);
                return;
            }
            if (hero.life >= hero.maxLife) return;
            hero.hpPots--;
            hero.life = Math.min(hero.maxLife, hero.life + hero.maxLife * 0.45f + 10);
            burst(Fx.HEAL, hero.x, hero.y, 10, 0xFFFF5050);
        } else {
            if (hero.mpPots <= 0) {
                msg("Keine Manatränke mehr.", 0xFF8090FF);
                snd(SND_ERROR);
                return;
            }
            if (hero.mana >= hero.maxMana) return;
            hero.mpPots--;
            hero.mana = Math.min(hero.maxMana, hero.mana + hero.maxMana * 0.6f + 8);
            burst(Fx.HEAL, hero.x, hero.y, 10, 0xFF5070FF);
        }
        hero.potionT = 0.6f;
        snd(SND_POTION);
    }

    public void cmdTownPortal() {
        if (dead) return;
        if (depth == 0) {
            if (portalLevel != null) cmdPortal();
            else msg("Du bist schon in der Stadt.", 0xFFB0B0B0);
            return;
        }
        if (hero.portalT > 0) return;
        clearOrders();
        hero.path = null;
        hero.portalT = 1.6f;
        snd(SND_PORTAL);
    }

    public void travelWaypoint(int d) {
        request = REQ_NONE;
        if (d <= 0) return;
        enterDungeon(d);
    }

    // ===================================================================
    // Reisen
    // ===================================================================

    public void enterDungeon(int d) {
        depth = d;
        level = Level.dungeon(d, seedBase * 31 + d * 7919L + rng.nextInt(100000));
        hero.x = level.startX + 0.5f;
        hero.y = level.startY + 0.5f;
        if (d > hero.deepest) hero.deepest = d;
        msgs.clear();
        afterTravel();
        String nm = d <= 5 ? "Die Gruft" : d <= 10 ? "Die Katakomben" : "Das Blutgewölbe";
        msg(nm + " – Ebene " + d, 0xFFE0C080);
        if (d % 5 == 0) msg("Ein mächtiger Feind wartet auf dieser Ebene ...", 0xFFFF7050);
        snd(SND_STAIRS);
    }

    public void toTown(boolean viaPortal) {
        depth = 0;
        level = town;
        if (viaPortal) {
            hero.x = TOWN_PORTAL_X;
            hero.y = TOWN_PORTAL_Y + 1;
        } else {
            hero.x = town.downX + 0.5f;
            hero.y = town.downY + 1.5f;
        }
        afterTravel();
        restockShop();
        snd(viaPortal ? SND_PORTAL : SND_STAIRS);
    }

    void afterTravel() {
        clearOrders();
        hero.path = null;
        hero.portalT = 0;
        fx.clear();
        level.reveal(hero.x, hero.y, 9);
        bossName = null;
    }

    public void restockShop() {
        shop.clear();
        Random r = new Random(rng.nextLong());
        int tries = 0;
        while (shop.size() < 10 && tries++ < 200) {
            int slot = shop.size() < 2 ? Item.WEAPON : -1;
            Item it = Item.random(r, hero.level + r.nextInt(2), Item.NORMAL, slot);
            if (it.rarity > Item.MAGIC || it.req > hero.level + 1) continue;
            shop.add(it);
        }
    }

    public int potionPrice(boolean life) {
        return (life ? 20 : 25) + hero.level * 2;
    }

    public int buyPrice(Item it) {
        return it.value();
    }

    public boolean buyPotion(boolean life) {
        int p = potionPrice(life);
        if (hero.gold < p) {
            snd(SND_ERROR);
            return false;
        }
        if ((life ? hero.hpPots : hero.mpPots) >= Hero.BELT_MAX) {
            msg("Dein Gürtel ist voll.", 0xFFB0B0B0);
            snd(SND_ERROR);
            return false;
        }
        hero.gold -= p;
        if (life) hero.hpPots++;
        else hero.mpPots++;
        snd(SND_BUY);
        return true;
    }

    public boolean buyItem(int i) {
        if (i < 0 || i >= shop.size()) return false;
        Item it = shop.get(i);
        int p = buyPrice(it);
        if (hero.gold < p) {
            msg("Nicht genug Gold.", 0xFFFFD070);
            snd(SND_ERROR);
            return false;
        }
        int f = hero.freeBagSlot();
        if (f < 0) {
            msg("Deine Tasche ist voll.", 0xFFB0B0B0);
            snd(SND_ERROR);
            return false;
        }
        hero.gold -= p;
        hero.bag[f] = it;
        shop.remove(i);
        snd(SND_BUY);
        return true;
    }

    public void sell(int bagIndex) {
        Item it = hero.bag[bagIndex];
        if (it == null) return;
        hero.gold += it.sellPrice();
        hero.bag[bagIndex] = null;
        shop.add(it);
        if (shop.size() > 16) shop.remove(0);
        snd(SND_GOLD);
    }

    public void drop(int bagIndex) {
        Item it = hero.bag[bagIndex];
        if (it == null) return;
        hero.bag[bagIndex] = null;
        Loot l = new Loot(Loot.ITEM, hero.x, hero.y + 0.3f);
        l.item = it;
        l.dropT = 0.5f;
        level.loot.add(l);
        snd(SND_ITEM);
    }

    public void respawn() {
        dead = false;
        deadT = 0;
        hero.life = hero.maxLife;
        hero.mana = hero.maxMana;
        portalLevel = null;
        toTown(false);
        hero.x = town.startX + 0.5f;
        hero.y = town.startY + 0.5f;
    }

    // ===================================================================
    // Hauptschleife
    // ===================================================================

    public void update(float dt) {
        time += dt;
        if (shake > 0) shake -= dt;
        for (int i = msgs.size() - 1; i >= 0; i--) {
            msgs.get(i).t += dt;
            if (msgs.get(i).t > 6f) msgs.remove(i);
        }
        updateFx(dt);
        if (dead) {
            deadT += dt;
            updateMonsters(dt);
            updateShots(dt);
            return;
        }
        updateHero(dt);
        updateMonsters(dt);
        updateShots(dt);
        updateLoot(dt);
        revealT -= dt;
        if (revealT <= 0) {
            revealT = 0.15f;
            level.reveal(hero.x, hero.y, 8);
        }
        if (bossT > 0) bossT -= dt;
    }

    private void updateFx(float dt) {
        for (int i = fx.size() - 1; i >= 0; i--) {
            Fx f = fx.get(i);
            f.t += dt;
            if (f.t >= f.life) {
                fx.remove(i);
                continue;
            }
            f.x += f.vx * dt;
            f.y += f.vy * dt;
            f.z += f.vz * dt;
            if (f.kind != Fx.TEXT && f.kind != Fx.RING && f.kind != Fx.LEVEL && f.kind != Fx.SOUL) {
                f.vz -= 9f * dt;
                if (f.z < 0) {
                    f.z = 0;
                    f.vz = 0;
                    f.vx *= 0.5f;
                    f.vy *= 0.5f;
                }
            }
        }
    }

    private void updateHero(float dt) {
        Hero h = hero;
        h.attackT -= dt;
        if (h.swingT > 0) h.swingT -= dt;
        if (h.hurtT > 0) h.hurtT -= dt;
        if (h.whirlT > 0) h.whirlT -= dt;
        if (h.potionT > 0) h.potionT -= dt;
        if (h.shoutBuff > 0) h.shoutBuff -= dt;
        // Regeneration
        h.life = Math.min(h.maxLife, h.life + h.regen * dt);
        h.mana = Math.min(h.maxMana, h.mana + (0.6f + h.tEne * 0.03f) * dt);
        if (depth == 0) {
            h.life = Math.min(h.maxLife, h.life + h.maxLife * 0.05f * dt);
            h.mana = Math.min(h.maxMana, h.mana + h.maxMana * 0.05f * dt);
        }

        // Stadtportal wird gewirkt
        if (h.portalT > 0) {
            h.portalT -= dt;
            if (rng.nextFloat() < 0.6f) {
                Fx f = fx(Fx.PORTAL, h.x + (rng.nextFloat() - 0.5f), h.y + (rng.nextFloat() - 0.5f));
                f.vz = 1.5f;
                f.life = 0.8f;
            }
            if (h.portalT <= 0) {
                portalLevel = level;
                portalDepth = depth;
                portalX = h.x;
                portalY = h.y;
                toTown(true);
                msg("Ein Portal zurück in die Tiefe steht neben dem Brunnen.", 0xFF80B0FF);
            }
            return;
        }

        // Steuerkreuz: direkt in die gedrückte Richtung laufen
        if (h.padActive) {
            clearOrders();
            h.path = null;
            if (padInteract(dt)) return;
            moveToward(h.x, h.y, h.x + h.padX, h.y + h.padY, dt);
            int tileNow = (int) h.y * level.w + (int) h.x;
            if (tileNow != padTile) {
                padTile = tileNow;
                byte tt = level.tile((int) h.x, (int) h.y);
                if (tt == Level.DOWN) {
                    h.useTarget = USE_DOWN;
                    arrive();
                } else if (tt == Level.UP) {
                    h.useTarget = USE_UP;
                    arrive();
                }
            }
            return;
        }

        // Selbstverteidigung: steht der Held untätig herum und ist ein wacher Gegner nahe, greift er von selbst an
        if (depth > 0 && h.target == null && h.propTarget == null && h.lootTarget == null && h.useTarget < 0
                && (h.path == null || h.path.isEmpty())) {
            Monster best = null;
            float bd = 4.0f;
            for (Monster m : level.monsters) {
                if (!m.alive() || !m.aware) continue;
                float d = dist(h.x, h.y, m.x, m.y);
                if (d < bd && level.lineOfSight(h.x, h.y, m.x, m.y)) {
                    bd = d;
                    best = m;
                }
            }
            if (best != null) h.target = best;
        }

        float reach = 1.15f;
        // Gegner angreifen
        if (h.target != null) {
            Monster m = h.target;
            if (!m.alive() || !level.monsters.contains(m)) {
                h.target = null;
            } else {
                float d = dist(h.x, h.y, m.x, m.y);
                if (d <= reach + m.size() * 0.25f) {
                    h.path = null;
                    h.walking = false;
                    h.dir = (float) Math.atan2(m.y - h.y, m.x - h.x);
                    if (h.attackT <= 0) {
                        h.attackT = 1f / Math.max(0.4f, h.atkSpeed);
                        h.swingT = Math.min(0.35f, h.attackT * 0.8f);
                        snd(SND_SWING);
                        boolean crit = rng.nextInt(100) < h.crit;
                        int dmg = h.rollDamage(rng) + h.fire;
                        // Trefferchance
                        int hit = 80 + h.tDex / 4 - m.lvl;
                        if (rng.nextInt(100) < Math.max(55, Math.min(97, hit))) damageMonster(m, dmg, crit);
                        else text(m.x, m.y, "Daneben", 0xFFA0A0A0);
                    }
                    return;
                } else {
                    // hinlaufen
                    if (h.path == null || h.path.isEmpty() || (time * 10) % 3 < dt * 10) {
                        if (level.lineOfSight(h.x, h.y, m.x, m.y) && d < 2.5f) h.path = null;
                        else heroPath((int) m.x, (int) m.y, true);
                    }
                    if (h.path == null || h.path.isEmpty()) {
                        moveToward(h.x, h.y, m.x, m.y, dt);
                        return;
                    }
                }
            }
        }
        // Fass / Truhe
        if (h.propTarget != null) {
            Prop p = h.propTarget;
            if (dist(h.x, h.y, p.tx + 0.5f, p.ty + 0.5f) < 1.5f) {
                h.dir = (float) Math.atan2(p.ty + 0.5f - h.y, p.tx + 0.5f - h.x);
                if (p.kind == Prop.BARREL || p.kind == Prop.URN) {
                    h.swingT = 0.3f;
                    snd(SND_SWING);
                }
                useProp(p);
                h.propTarget = null;
                h.path = null;
                h.walking = false;
                return;
            }
        }
        // Beute
        if (h.lootTarget != null) {
            Loot l = h.lootTarget;
            if (!level.loot.contains(l)) h.lootTarget = null;
            else if (dist(h.x, h.y, l.x, l.y) < 1.0f) {
                pickup(l);
                h.lootTarget = null;
                h.path = null;
                h.walking = false;
                return;
            }
        }
        // Treppen usw.
        if (h.useTarget > 0) {
            float tx, ty;
            switch (h.useTarget) {
                case USE_DOWN: tx = level.downX + 0.5f; ty = level.downY + 0.5f; break;
                case USE_UP: tx = level.upX + 0.5f; ty = level.upY + 0.5f; break;
                case USE_NPC: tx = level.npcX + 0.5f; ty = level.npcY + 0.5f; break;
                case USE_PORTAL: tx = depth == 0 ? TOWN_PORTAL_X : portalX; ty = depth == 0 ? TOWN_PORTAL_Y : portalY; break;
                default: tx = 16.5f; ty = 17.5f; break;
            }
            if (dist(h.x, h.y, tx, ty) < 1.6f) {
                arrive();
                return;
            }
        }
        followPath(dt);
    }

    /** Steuerkreuz: Fässer/Truhen in Laufrichtung öffnen, Gegner davor angreifen, Beute aufheben. */
    private boolean padInteract(float dt) {
        Hero h = hero;
        float len = (float) Math.sqrt(h.padX * h.padX + h.padY * h.padY);
        float dx = h.padX / len, dy = h.padY / len;
        // Beute unter den Füßen (auch Gegenstände)
        for (int i = level.loot.size() - 1; i >= 0; i--) {
            Loot l = level.loot.get(i);
            if (l.kind == Loot.ITEM && l.dropT <= 0 && dist(h.x, h.y, l.x, l.y) < 0.8f) pickup(l);
        }
        // Gegner in Laufrichtung angreifen
        Monster best = null;
        float bd = 1.6f;
        for (Monster m : level.monsters) {
            if (!m.alive()) continue;
            float mx = m.x - h.x, my = m.y - h.y, d = (float) Math.sqrt(mx * mx + my * my);
            if (d < 0.01f || d > bd) continue;
            if ((mx * dx + my * dy) / d < 0.45f) continue;
            bd = d;
            best = m;
        }
        if (best != null) {
            h.dir = (float) Math.atan2(best.y - h.y, best.x - h.x);
            h.walking = false;
            if (h.attackT <= 0) {
                h.attackT = 1f / Math.max(0.4f, h.atkSpeed);
                h.swingT = Math.min(0.35f, h.attackT * 0.8f);
                snd(SND_SWING);
                boolean crit = rng.nextInt(100) < h.crit;
                int hit = 80 + h.tDex / 4 - best.lvl;
                if (rng.nextInt(100) < Math.max(55, Math.min(97, hit))) damageMonster(best, h.rollDamage(rng) + h.fire, crit);
                else text(best.x, best.y, "Daneben", 0xFFA0A0A0);
            }
            return true;
        }
        // Fässer, Urnen, Truhen, Sarkophage in Laufrichtung
        for (Prop pr : level.props) {
            if (!pr.usable()) continue;
            float px = pr.tx + 0.5f - h.x, py = pr.ty + 0.5f - h.y, d = (float) Math.sqrt(px * px + py * py);
            if (d > 1.45f || d < 0.01f) continue;
            if ((px * dx + py * dy) / d < 0.5f) continue;
            h.dir = (float) Math.atan2(py, px);
            h.walking = false;
            if (pr.kind == Prop.BARREL || pr.kind == Prop.URN) {
                if (h.attackT > 0) return true;
                h.attackT = 1f / Math.max(0.4f, h.atkSpeed);
                h.swingT = 0.3f;
                snd(SND_SWING);
            }
            useProp(pr);
            return true;
        }
        return false;
    }

    private void arrive() {
        int u = hero.useTarget;
        hero.useTarget = -1;
        hero.path = null;
        hero.walking = false;
        switch (u) {
            case USE_DOWN:
                if (depth == 0) {
                    request = REQ_WAYPOINT;
                    snd(SND_CLICK);
                } else if (level.bossAlive) {
                    msg("Der Abgang ist versiegelt, solange " + bossOf() + " lebt.", 0xFFFF7050);
                    snd(SND_ERROR);
                } else enterDungeon(depth + 1);
                break;
            case USE_UP:
                toTown(false);
                msg("Zurück in Rabenfurt.", 0xFFD8C8A0);
                break;
            case USE_NPC:
                request = REQ_SHOP;
                snd(SND_CLICK);
                break;
            case USE_PORTAL:
                if (depth == 0 && portalLevel != null) {
                    Level l = portalLevel;
                    depth = portalDepth;
                    level = l;
                    hero.x = portalX;
                    hero.y = portalY;
                    portalLevel = null;
                    afterTravel();
                    snd(SND_PORTAL);
                    msg("Zurück in der Tiefe – Ebene " + depth, 0xFFE0C080);
                }
                break;
            case USE_WELL:
                hero.life = hero.maxLife;
                hero.mana = hero.maxMana;
                burst(Fx.HEAL, hero.x, hero.y, 14, 0xFF80C0FF);
                msg("Das kühle Wasser stärkt dich.", 0xFF80C0FF);
                snd(SND_POTION);
                break;
        }
    }

    private String bossOf() {
        for (Monster m : level.monsters) if (m.boss && m.alive()) return m.name;
        return "der Wächter";
    }

    private void followPath(float dt) {
        Hero h = hero;
        if (h.path == null || h.path.isEmpty()) {
            h.walking = false;
            return;
        }
        int[] n = h.path.get(0);
        float tx = n[0] + 0.5f, ty = n[1] + 0.5f;
        if (h.path.size() == 1 && !level.walkable(n[0], n[1])) {
            h.path.clear();
            return;
        }
        float d = dist(h.x, h.y, tx, ty);
        float step = h.runSpeed * dt;
        if (d <= step) {
            h.x = tx;
            h.y = ty;
            h.path.remove(0);
        } else {
            moveToward(h.x, h.y, tx, ty, dt);
        }
    }

    private void moveToward(float x, float y, float tx, float ty, float dt) {
        Hero h = hero;
        float dx = tx - x, dy = ty - y, d = (float) Math.sqrt(dx * dx + dy * dy);
        if (d < 0.01f) return;
        float step = Math.min(d, h.runSpeed * dt);
        float nx = x + dx / d * step, ny = y + dy / d * step;
        if (canStand(nx, ny, 0.25f)) {
            h.x = nx;
            h.y = ny;
        } else if (canStand(nx, y, 0.25f)) h.x = nx;
        else if (canStand(x, ny, 0.25f)) h.y = ny;
        h.dir = (float) Math.atan2(dy, dx);
        h.walking = true;
        h.walkPhase += step * 3.2f;
    }

    boolean canStand(float x, float y, float r) {
        return level.walkable((int) Math.floor(x - r), (int) Math.floor(y - r)) && level.walkable((int) Math.floor(x + r), (int) Math.floor(y - r))
                && level.walkable((int) Math.floor(x - r), (int) Math.floor(y + r)) && level.walkable((int) Math.floor(x + r), (int) Math.floor(y + r));
    }

    // ===================================================================
    // Kampf
    // ===================================================================

    void damageMonster(Monster m, int dmg, boolean crit) {
        if (!m.alive()) return;
        if (crit) dmg *= 2;
        if (m.stunT > 0) dmg = Math.round(dmg * 1.25f);
        m.hp -= dmg;
        m.hurtT = 0.25f;
        m.aware = true;
        text(m.x, m.y, crit ? dmg + "!" : String.valueOf(dmg), crit ? 0xFFFFE040 : 0xFFFFFFFF);
        burst(m.undead ? Fx.BONE : Fx.BLOOD, m.x, m.y, crit ? 8 : 4, m.undead ? (m.look == Monster.L_GHOST ? 0xFFA0E0FF : 0xFFE8E0C8) : 0xFFA01010);
        snd(m.undead ? SND_BONE : SND_HIT);
        if (hero.leech > 0) hero.life = Math.min(hero.maxLife, hero.life + dmg * hero.leech / 100f);
        if (hero.lifeHit > 0) hero.life = Math.min(hero.maxLife, hero.life + hero.lifeHit);
        alertAround(m.x, m.y, 6f);
        if (m.boss) {
            bossName = m.name;
            bossT = 8f;
        }
        if (m.hp <= 0) killMonster(m);
    }

    void alertAround(float x, float y, float r) {
        for (Monster o : level.monsters) if (o.alive() && !o.aware && dist(o.x, o.y, x, y) < r) o.aware = true;
    }

    void killMonster(Monster m) {
        m.hp = 0;
        m.state = 2;
        m.deadT = 0;
        hero.kills++;
        snd(m.undead ? SND_DIE_UNDEAD : SND_DIE_FLESH);
        burst(m.undead ? Fx.BONE : Fx.BLOOD, m.x, m.y, 12, m.undead ? 0xFFE8E0C8 : 0xFF900808);
        if (m.look == Monster.L_GHOST || m.look == Monster.L_BOSS) {
            Fx f = fx(Fx.SOUL, m.x, m.y);
            f.life = 1.5f;
            f.vz = 1.2f;
        }
        // Erfahrung (weniger, wenn der Held viel stärker ist)
        long xp = m.xp;
        int diff = hero.level - m.lvl;
        if (diff > 5) xp = Math.max(1, xp * Math.max(10, 100 - (diff - 5) * 15) / 100);
        if (hero.addXp(xp)) {
            snd(SND_LEVELUP);
            msg("Stufe " + hero.level + " erreicht! Du hast 5 Punkte zum Verteilen.", 0xFFFFE070);
            Fx f = fx(Fx.LEVEL, hero.x, hero.y);
            f.life = 1.6f;
        }
        // Beute
        int ilvl = m.lvl;
        if (m.boss) {
            for (int i = 0; i < 4; i++) dropItem(m.x, m.y, Item.random(rng, ilvl + 2, i == 0 ? Item.RARE : Item.MAGIC, -1));
            dropGold(m.x, m.y, 60 + m.lvl * 25);
            dropGold(m.x, m.y, 60 + m.lvl * 25);
            level.bossAlive = false;
            msg(m.name + " ist gefallen! Der Abgang ist frei.", 0xFFFFC040);
            snd(SND_BOSS);
            shake = 0.6f;
            bossName = null;
        } else if (m.elite) {
            dropItem(m.x, m.y, Item.random(rng, ilvl + 1, Item.MAGIC, -1));
            if (rng.nextFloat() < 0.5f) dropItem(m.x, m.y, Item.random(rng, ilvl + 1, Item.MAGIC, -1));
            dropGold(m.x, m.y, 20 + m.lvl * 8);
        } else {
            if (rng.nextFloat() < 0.38f) dropGold(m.x, m.y, 2 + m.lvl * 2 + rng.nextInt(4 + m.lvl * 3));
            float pf = rng.nextFloat();
            if (pf < 0.09f) drop(Loot.HP, m.x, m.y);
            else if (pf < 0.14f) drop(Loot.MP, m.x, m.y);
            if (rng.nextFloat() < (m.minion ? 0.2f : 0.11f)) dropItem(m.x, m.y, Item.random(rng, ilvl, Item.NORMAL, -1));
        }
    }

    void dropGold(float x, float y, int amount) {
        Loot l = drop(Loot.GOLD, x, y);
        l.amount = Math.max(1, amount + amount * hero.goldPct / 100);
    }

    void dropItem(float x, float y, Item it) {
        Loot l = drop(Loot.ITEM, x, y);
        l.item = it;
        if (it.rarity == Item.LEGEND) {
            snd(SND_LEGEND);
            msg("Ein legendärer Gegenstand: " + it.name + "!", 0xFFFF9030);
        }
    }

    Loot drop(int kind, float x, float y) {
        Loot l = new Loot(kind, x, y);
        for (int t = 0; t < 12; t++) {
            float nx = x + (rng.nextFloat() - 0.5f) * 1.8f, ny = y + (rng.nextFloat() - 0.5f) * 1.8f;
            if (level.walkable((int) nx, (int) ny)) {
                l.x = nx;
                l.y = ny;
                break;
            }
        }
        if (!level.walkable((int) l.x, (int) l.y)) {
            l.x = hero.x;
            l.y = hero.y;
        }
        l.dropT = 0.5f;
        level.loot.add(l);
        if (kind == Loot.ITEM) snd(SND_ITEM);
        return l;
    }

    void useProp(Prop p) {
        if (!p.usable()) return;
        p.open = true;
        p.shakeT = 0.3f;
        level.refreshPropGrid();
        float x = p.tx + 0.5f, y = p.ty + 0.5f;
        int il = Math.max(1, depth * 2);
        switch (p.kind) {
            case Prop.BARREL:
            case Prop.URN:
                snd(SND_BREAK);
                burst(Fx.DUST, x, y, 10, p.kind == Prop.URN ? 0xFF9A8A70 : 0xFF6A4A2A);
                float f = rng.nextFloat();
                if (f < 0.32f) dropGold(x, y, 1 + il + rng.nextInt(3 + il * 2));
                else if (f < 0.40f) drop(Loot.HP, x, y);
                else if (f < 0.44f) drop(Loot.MP, x, y);
                else if (f < 0.48f) dropItem(x, y, Item.random(rng, il, Item.NORMAL, -1));
                else if (f < 0.52f && depth > 1) {
                    // Überraschung!
                    Monster m = Monster.make(Monster.T_BAT, depth, rng);
                    m.x = x;
                    m.y = y;
                    m.aware = true;
                    level.monsters.add(m);
                }
                break;
            case Prop.CHEST:
                snd(SND_CHEST);
                dropGold(x, y, 10 + il * 6);
                dropItem(x, y, Item.random(rng, il + 1, Item.MAGIC, -1));
                if (rng.nextFloat() < 0.5f) dropItem(x, y, Item.random(rng, il, Item.NORMAL, -1));
                if (rng.nextFloat() < 0.4f) drop(Loot.HP, x, y);
                break;
            case Prop.SARCOPH:
                snd(SND_CHEST);
                burst(Fx.DUST, x, y, 12, 0xFF808080);
                if (rng.nextFloat() < 0.5f) {
                    Monster m = Monster.make(depth >= 6 ? Monster.T_KNIGHT : Monster.T_SKEL, depth, rng);
                    if (level.spawnNear(m, p.tx, p.ty + 1, rng)) {
                        m.aware = true;
                        msg("Etwas erhebt sich aus dem Sarkophag!", 0xFFC0C0C0);
                        snd(SND_GROAN);
                    }
                }
                dropItem(x, y, Item.random(rng, il + 1, Item.NORMAL, -1));
                if (rng.nextFloat() < 0.6f) dropGold(x, y, 5 + il * 4);
                break;
        }
    }

    void pickup(Loot l) {
        Hero h = hero;
        switch (l.kind) {
            case Loot.GOLD:
                h.gold += l.amount;
                snd(SND_GOLD);
                text(l.x, l.y, "+" + l.amount + " Gold", 0xFFFFD040);
                break;
            case Loot.HP:
                if (h.hpPots >= Hero.BELT_MAX) {
                    msg("Dein Gürtel ist voll.", 0xFFB0B0B0);
                    return;
                }
                h.hpPots++;
                snd(SND_ITEM);
                break;
            case Loot.MP:
                if (h.mpPots >= Hero.BELT_MAX) {
                    msg("Dein Gürtel ist voll.", 0xFFB0B0B0);
                    return;
                }
                h.mpPots++;
                snd(SND_ITEM);
                break;
            default:
                int f = h.freeBagSlot();
                if (f < 0) {
                    msg("Deine Tasche ist voll.", 0xFFB0B0B0);
                    snd(SND_ERROR);
                    return;
                }
                h.bag[f] = l.item;
                snd(SND_ITEM);
                break;
        }
        level.loot.remove(l);
    }

    private void updateLoot(float dt) {
        for (int i = level.loot.size() - 1; i >= 0; i--) {
            Loot l = level.loot.get(i);
            if (l.dropT > 0) l.dropT -= dt;
            if (l.kind != Loot.ITEM && l.dropT <= 0 && dist(hero.x, hero.y, l.x, l.y) < 0.75f) {
                if (l.kind == Loot.HP && hero.hpPots >= Hero.BELT_MAX) continue;
                if (l.kind == Loot.MP && hero.mpPots >= Hero.BELT_MAX) continue;
                pickup(l);
            }
        }
    }

    void hurtHero(int dmg, int mlvl, Monster src) {
        if (dead) return;
        Hero h = hero;
        // Blocken mit Schild
        if (h.equip[Item.SHIELD] != null && src != null) {
            int block = Math.min(40, 12 + h.tDex / 6);
            if (rng.nextInt(100) < block) {
                text(h.x, h.y, "Geblockt", 0xFFC0C0FF);
                snd(SND_BLOCK);
                return;
            }
        }
        float red = h.armorReduction(mlvl);
        if (h.shoutBuff > 0) red = Math.min(0.85f, red + 0.25f);
        int d = Math.max(1, Math.round(dmg * (1f - red)));
        h.life -= d;
        h.hurtT = 0.3f;
        h.portalT = 0;
        text(h.x, h.y, String.valueOf(d), 0xFFFF4040);
        burst(Fx.BLOOD, h.x, h.y, 3, 0xFFB01010);
        snd(hero.female ? SND_HURT_F : SND_HURT);
        if (h.life <= 0) {
            h.life = 0;
            dead = true;
            deadT = 0;
            h.deaths++;
            int lost = h.gold / 10;
            h.gold -= lost;
            clearOrders();
            h.path = null;
            snd(SND_DEATH);
            msg("Du bist gestorben." + (lost > 0 ? " " + lost + " Gold verloren." : ""), 0xFFFF3030);
        }
    }

    private void updateMonsters(float dt) {
        ArrayList<Monster> list = level.monsters;
        int minions = 0;
        for (Monster m : list) if (m.alive() && m.boss == false && m.minion) minions++;
        for (int i = list.size() - 1; i >= 0; i--) {
            Monster m = list.get(i);
            if (!m.alive()) {
                m.deadT += dt;
                if (m.deadT > 40f && list.size() > 40) list.remove(i);
                continue;
            }
            if (m.hurtT > 0) m.hurtT -= dt;
            if (m.swingT > 0) m.swingT -= dt;
            m.atkT -= dt;
            if (m.stunT > 0) {
                m.stunT -= dt;
                continue;
            }
            float d = dist(m.x, m.y, hero.x, hero.y);
            if (!m.aware) {
                if (d < 7.5f && !dead && level.lineOfSight(m.x, m.y, hero.x, hero.y)) {
                    m.aware = true;
                    alertAround(m.x, m.y, 5f);
                    if (m.look == Monster.L_ZOMBIE || m.look == Monster.L_GHOUL) snd(SND_GROAN);
                    if (m.boss) {
                        snd(SND_BOSS);
                        msg(m.name + ": \"Du störst meine ewige Ruhe!\"", 0xFFFF6040);
                        bossName = m.name;
                        bossT = 8f;
                    }
                } else {
                    // leicht herumschlurfen
                    if (rng.nextFloat() < dt * 0.3f) m.dir = rng.nextFloat() * 6.28f;
                    continue;
                }
            }
            if (dead) {
                m.aware = false;
                continue;
            }
            if (m.boss) {
                bossT = Math.max(bossT, 2f);
                bossName = m.name;
                m.castT -= dt;
                m.summonT -= dt;
                if (m.summonT <= 0) {
                    m.summonT = 11f;
                    int alive = 0;
                    for (Monster o : list) if (o.alive() && o.minion) alive++;
                    if (alive < 6) {
                        for (int k = 0; k < 3; k++) {
                            Monster s = Monster.make(Monster.T_SKEL, depth, rng);
                            s.minion = true;
                            s.aware = true;
                            if (level.spawnNear(s, (int) m.x, (int) m.y, rng)) burst(Fx.BONE, s.x, s.y, 6, 0xFFE8E0C8);
                        }
                        msg(m.name + " ruft die Toten!", 0xFFFF7050);
                        snd(SND_GROAN);
                    }
                }
                if (m.castT <= 0 && d < 9 && level.lineOfSight(m.x, m.y, hero.x, hero.y)) {
                    m.castT = 4.5f;
                    float base = (float) Math.atan2(hero.y - m.y, hero.x - m.x);
                    for (int k = -1; k <= 1; k++) shoot(m, Shot.BONE, base + k * 0.25f, 6.5f);
                }
            }
            float reach = m.range + 0.25f;
            boolean los = d < 12 && level.lineOfSight(m.x, m.y, hero.x, hero.y);
            if (m.kind == Monster.MELEE || m.boss) {
                if (d <= reach) {
                    m.dir = (float) Math.atan2(hero.y - m.y, hero.x - m.x);
                    if (m.atkT <= 0) {
                        m.atkT = m.atkCd;
                        m.swingT = 0.35f;
                        int dmg = m.dmgMin + rng.nextInt(m.dmgMax - m.dmgMin + 1);
                        int chance = 70 + m.lvl - hero.tDex / 5;
                        if (rng.nextInt(100) < Math.max(40, Math.min(95, chance))) {
                            hurtHero(dmg, m.lvl, m);
                            if (m.look == Monster.L_GHOST) hero.mana = Math.max(0, hero.mana - dmg);
                        } else text(hero.x, hero.y, "Ausgewichen", 0xFFA0A0A0);
                    }
                } else {
                    chase(m, d, los, dt);
                }
            } else {
                // Fernkämpfer
                if (d < 2.6f) {
                    // zurückweichen
                    float a = (float) Math.atan2(m.y - hero.y, m.x - hero.x);
                    stepMonster(m, m.x + (float) Math.cos(a), m.y + (float) Math.sin(a), dt * 0.9f);
                } else if (d <= m.range && los) {
                    m.dir = (float) Math.atan2(hero.y - m.y, hero.x - m.x);
                    m.walkPhase = 0;
                    if (m.atkT <= 0) {
                        m.atkT = m.atkCd;
                        m.swingT = 0.4f;
                        float a = m.dir + (rng.nextFloat() - 0.5f) * 0.12f;
                        shoot(m, m.kind == Monster.ARCHER ? Shot.ARROW : Shot.FIRE, a, m.kind == Monster.ARCHER ? 9f : 5.5f);
                    }
                } else {
                    chase(m, d, los, dt);
                }
            }
        }
        // Gegner schieben sich auseinander
        for (int i = 0; i < list.size(); i++) {
            Monster a = list.get(i);
            if (!a.alive()) continue;
            for (int j = i + 1; j < list.size(); j++) {
                Monster b = list.get(j);
                if (!b.alive()) continue;
                float dx = b.x - a.x, dy = b.y - a.y;
                if (Math.abs(dx) > 0.8f || Math.abs(dy) > 0.8f) continue;
                float dd = (float) Math.sqrt(dx * dx + dy * dy);
                float min = 0.55f * (a.size() + b.size()) / 2f;
                if (dd < min && dd > 0.001f) {
                    float push = (min - dd) * 0.5f;
                    float px = dx / dd * push, py = dy / dd * push;
                    if (canStandM(b.x + px, b.y + py)) {
                        b.x += px;
                        b.y += py;
                    }
                    if (canStandM(a.x - px, a.y - py)) {
                        a.x -= px;
                        a.y -= py;
                    }
                } else if (dd <= 0.001f) {
                    a.x += 0.05f;
                }
            }
            // nicht in den Helden laufen
            float dx = a.x - hero.x, dy = a.y - hero.y;
            float dd = (float) Math.sqrt(dx * dx + dy * dy);
            if (dd < 0.5f && dd > 0.001f && !dead) {
                float px = dx / dd * (0.5f - dd);
                float py = dy / dd * (0.5f - dd);
                if (canStandM(a.x + px, a.y + py)) {
                    a.x += px;
                    a.y += py;
                }
            }
        }
    }

    private boolean canStandM(float x, float y) {
        return level.walkable((int) Math.floor(x), (int) Math.floor(y));
    }

    private void chase(Monster m, float d, boolean los, float dt) {
        if (d > 18f) {
            m.aware = false;
            return;
        }
        if (los && d < 6f) {
            m.path = null;
            float tx = hero.x, ty = hero.y;
            if (m.look == Monster.L_BAT) {
                tx += (float) Math.sin(time * 5 + m.x) * 1.2f;
                ty += (float) Math.cos(time * 4 + m.y) * 1.2f;
            }
            stepMonster(m, tx, ty, dt);
            return;
        }
        m.pathT -= dt;
        if (m.path == null || m.path.isEmpty() || m.pathT <= 0) {
            m.pathT = 0.6f + rng.nextFloat() * 0.4f;
            m.path = Path.find(level, (int) m.x, (int) m.y, (int) hero.x, (int) hero.y, 700, true);
        }
        if (m.path != null && !m.path.isEmpty()) {
            int[] n = m.path.get(0);
            float tx = n[0] + 0.5f, ty = n[1] + 0.5f;
            if (dist(m.x, m.y, tx, ty) < 0.15f) m.path.remove(0);
            else stepMonster(m, tx, ty, dt);
        }
    }

    private void stepMonster(Monster m, float tx, float ty, float dt) {
        float dx = tx - m.x, dy = ty - m.y, d = (float) Math.sqrt(dx * dx + dy * dy);
        if (d < 0.01f) return;
        float sp = m.speed * (m.hurtT > 0 ? 0.6f : 1f);
        float step = Math.min(d, sp * dt);
        float nx = m.x + dx / d * step, ny = m.y + dy / d * step;
        if (canStandM(nx, ny)) {
            m.x = nx;
            m.y = ny;
        } else if (canStandM(nx, m.y)) m.x = nx;
        else if (canStandM(m.x, ny)) m.y = ny;
        m.dir = (float) Math.atan2(dy, dx);
        m.walkPhase += step * 3f;
    }

    private void shoot(Monster m, int kind, float angle, float speed) {
        Shot s = new Shot();
        s.kind = kind;
        s.x = m.x + (float) Math.cos(angle) * 0.4f;
        s.y = m.y + (float) Math.sin(angle) * 0.4f;
        s.vx = (float) Math.cos(angle) * speed;
        s.vy = (float) Math.sin(angle) * speed;
        s.life = 3f;
        s.dmg = m.dmgMin + rng.nextInt(m.dmgMax - m.dmgMin + 1);
        if (kind == Shot.BONE) s.dmg = Math.round(s.dmg * 0.8f);
        s.lvl = m.lvl;
        level.shots.add(s);
        snd(kind == Shot.ARROW ? SND_ARROW : SND_FIREBALL);
    }

    private void updateShots(float dt) {
        for (int i = level.shots.size() - 1; i >= 0; i--) {
            Shot s = level.shots.get(i);
            s.life -= dt;
            s.x += s.vx * dt;
            s.y += s.vy * dt;
            if (s.kind == Shot.FIRE && rng.nextFloat() < 0.7f) {
                Fx f = fx(Fx.FIRE, s.x, s.y);
                f.z = 0.9f;
                f.vz = 0.5f;
                f.life = 0.35f;
                f.size = 0.6f + rng.nextFloat() * 0.5f;
            }
            boolean hit = false;
            if (level.solid((int) Math.floor(s.x), (int) Math.floor(s.y)) || s.life <= 0) hit = true;
            else if (!dead && dist(s.x, s.y, hero.x, hero.y) < 0.45f) {
                hurtHero(s.dmg, s.lvl, null);
                hit = true;
            }
            if (hit) {
                if (s.kind == Shot.FIRE) {
                    burst(Fx.FIRE, s.x, s.y, 10, 0xFFFF8020);
                    snd(SND_EXPLODE);
                } else burst(Fx.SPARK, s.x, s.y, 4, 0xFFE0D0B0);
                level.shots.remove(i);
            }
        }
    }

    static float dist(float ax, float ay, float bx, float by) {
        float dx = ax - bx, dy = ay - by;
        return (float) Math.sqrt(dx * dx + dy * dy);
    }
}
