package de.spiasm.nachtgruft;

import java.io.Serializable;
import java.util.ArrayList;

/** Der Held (Stufe 1: Krieger). */
public class Hero implements Serializable {
    private static final long serialVersionUID = 1L;
    public static final int BAG = 40, BELT_MAX = 12;

    public String name = "Krieger";
    public int level = 1;
    public long xp;
    public int str = 25, dex = 20, vit = 25, ene = 10, points;
    public int gold = 50;
    public float life, mana;
    public int hpPots = 4, mpPots = 2;
    public final Item[] equip = new Item[Item.SLOTS];
    public final Item[] bag = new Item[BAG];
    public int kills, deaths, deepest = 0;

    // Position und Bewegung (Kachel-Koordinaten)
    public float x, y, dir = 1.2f;
    public transient ArrayList<int[]> path;
    public transient Monster target;
    public transient Prop propTarget;
    public transient Loot lootTarget;
    public transient int useTarget = -1; // Ausgang, NPC usw.
    public float attackT, swingT, hurtT, whirlT, shoutBuff, potionT, regenAcc, portalT;
    public boolean walking;
    public boolean female;
    public transient boolean padActive;
    public transient float padX, padY;
    public float walkPhase;

    // abgeleitete Werte
    public int maxLife, maxMana, armorTotal, dmgMin, dmgMax, fire, crit, leech, lifeHit, goldPct;
    public float atkSpeed, runSpeed, regen;
    public int tStr, tDex, tVit, tEne;

    public Hero() {
        Item sword = new Item();
        sword.slot = Item.WEAPON;
        sword.base = 0;
        sword.name = "Rostiges Kurzschwert";
        sword.dmgMin = 2;
        sword.dmgMax = 5;
        sword.speed = 1.4f;
        sword.req = 1;
        sword.ilvl = 1;
        equip[Item.WEAPON] = sword;
        Item sh = new Item();
        sh.slot = Item.SHIELD;
        sh.name = "Holzschild";
        sh.armor = 3;
        sh.req = 1;
        sh.ilvl = 1;
        equip[Item.SHIELD] = sh;
        recalc();
        life = maxLife;
        mana = maxMana;
    }

    public static long xpFor(int lvl) {
        // Erfahrung, die für Stufe lvl+1 insgesamt nötig ist
        long t = 0;
        for (int i = 1; i <= lvl; i++) t += (long) (80 * Math.pow(i, 1.75));
        return t;
    }

    public void recalc() {
        int[] a = new int[Item.A_COUNT];
        int arm = 0;
        for (Item it : equip) {
            if (it == null) continue;
            for (int i = 0; i < Item.A_COUNT; i++) a[i] += it.aff[i];
            arm += it.effArmor();
        }
        tStr = str + a[Item.A_STR];
        tDex = dex + a[Item.A_DEX];
        tVit = vit + a[Item.A_VIT];
        tEne = ene + a[Item.A_ENE];
        maxLife = 30 + tVit * 3 + level * 3 + a[Item.A_LIFE];
        maxMana = 10 + tEne * 2 + level + a[Item.A_MANA];
        armorTotal = arm + a[Item.A_ARMOR] + tDex / 5;
        Item w = equip[Item.WEAPON];
        float bonus = 1f + tStr / 100f;
        if (w != null) {
            dmgMin = Math.max(1, Math.round(w.effMin() * bonus));
            dmgMax = Math.max(dmgMin, Math.round(w.effMax() * bonus));
            atkSpeed = w.speed * (1f + a[Item.A_SPEED] / 100f);
        } else {
            dmgMin = Math.max(1, Math.round(1 * bonus));
            dmgMax = Math.max(dmgMin, Math.round(3 * bonus));
            atkSpeed = 1.5f * (1f + a[Item.A_SPEED] / 100f);
        }
        if (w != null) atkSpeed = w.speed * (1f + a[Item.A_SPEED] / 100f);
        fire = a[Item.A_FIRE];
        crit = 5 + tDex / 10 + a[Item.A_CRIT];
        leech = a[Item.A_LEECH];
        lifeHit = a[Item.A_LIFEHIT];
        goldPct = a[Item.A_GOLD];
        runSpeed = 3.4f * (1f + a[Item.A_RUN] / 100f);
        regen = 0.4f + a[Item.A_REGEN] + level * 0.05f;
        if (life > maxLife) life = maxLife;
        if (mana > maxMana) mana = maxMana;
    }

    public long xpNeeded() {
        return xpFor(level);
    }

    public long xpPrev() {
        return level <= 1 ? 0 : xpFor(level - 1);
    }

    /** Gibt true zurück, wenn eine Stufe erreicht wurde. */
    public boolean addXp(long v) {
        if (level >= 60) return false;
        xp += v;
        boolean up = false;
        while (level < 60 && xp >= xpNeeded()) {
            level++;
            points += 5;
            up = true;
        }
        if (up) {
            recalc();
            life = maxLife;
            mana = maxMana;
        }
        return up;
    }

    public int freeBagSlot() {
        for (int i = 0; i < BAG; i++) if (bag[i] == null) return i;
        return -1;
    }

    public boolean canWear(Item it) {
        return it.req <= level;
    }

    /** Gegenstand aus der Tasche anlegen; vorheriges kommt an seine Stelle. */
    public void wear(int bagIndex) {
        Item it = bag[bagIndex];
        if (it == null || !canWear(it)) return;
        Item old = equip[it.slot];
        equip[it.slot] = it;
        bag[bagIndex] = old;
        recalc();
    }

    public boolean unwear(int slot) {
        if (equip[slot] == null) return false;
        int f = freeBagSlot();
        if (f < 0) return false;
        bag[f] = equip[slot];
        equip[slot] = null;
        recalc();
        return true;
    }

    /** Grobe Kampfkraft: Schaden pro Sekunde mal Haltbarkeit. */
    public float power() {
        float dps = ((dmgMin + dmgMax) / 2f + fire) * atkSpeed * (1f + crit / 100f) * (1f + leech / 50f);
        float ehp = (maxLife + lifeHit * 3 + regen * 10) * (1f + armorTotal / 120f) + maxMana * 0.3f;
        return dps * ehp * (1f + (runSpeed - 3.4f) * 0.05f) * (1f + goldPct / 400f);
    }

    /** Wäre dieser Gegenstand besser als das, was gerade an seinem Platz getragen wird? */
    public boolean isBetter(Item it) {
        if (it == null) return false;
        Item cur = equip[it.slot];
        if (cur == it) return false;
        if (cur == null) return true;
        float life0 = life, mana0 = mana;
        float before = power();
        equip[it.slot] = it;
        recalc();
        float after = power();
        equip[it.slot] = cur;
        recalc();
        life = life0;
        mana = mana0;
        return after > before * 1.005f;
    }

    public int rollDamage(java.util.Random r) {
        return dmgMin + r.nextInt(dmgMax - dmgMin + 1);
    }

    public float armorReduction(int monsterLevel) {
        return armorTotal / (armorTotal + 40f + monsterLevel * 12f);
    }
}
