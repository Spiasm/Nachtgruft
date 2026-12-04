package de.spiasm.nachtgruft;

import java.io.Serializable;
import java.util.ArrayList;

/** Ein Gegner – lebendig, tot oder untot. */
public class Monster implements Serializable {
    private static final long serialVersionUID = 1L;

    // Aussehen
    public static final int L_SKEL = 0, L_ZOMBIE = 1, L_BAT = 2, L_ARCHER = 3, L_SPIDER = 4, L_GHOUL = 5, L_CULTIST = 6,
            L_GHOST = 7, L_BANDIT = 8, L_KNIGHT = 9, L_HOUND = 10, L_BOSS = 11;
    // Art des Kampfes
    public static final int MELEE = 0, ARCHER = 1, CASTER = 2;

    /** Name, Leben, MinSchaden, MaxSchaden, Tempo*10, Angriffspause*10, Reichweite*10, EP, ab Ebene, Kampfart, untot(1/0), Aussehen */
    public static final Object[][] TYPES = {
            {"Skelett", 14, 2, 5, 22, 13, 11, 12, 1, MELEE, 1, L_SKEL},
            {"Zombie", 28, 3, 7, 11, 18, 11, 16, 1, MELEE, 1, L_ZOMBIE},
            {"Gruftfledermaus", 8, 1, 4, 38, 9, 9, 9, 1, MELEE, 0, L_BAT},
            {"Skelett-Bogenschütze", 12, 2, 5, 20, 20, 65, 15, 2, ARCHER, 1, L_ARCHER},
            {"Riesenspinne", 18, 3, 6, 32, 10, 10, 16, 2, MELEE, 0, L_SPIDER},
            {"Grabräuber", 24, 4, 8, 27, 12, 11, 20, 2, MELEE, 0, L_BANDIT},
            {"Ghul", 32, 4, 9, 29, 11, 11, 24, 3, MELEE, 1, L_GHOUL},
            {"Kultist", 20, 4, 8, 20, 24, 60, 22, 3, CASTER, 0, L_CULTIST},
            {"Gruftgeist", 22, 3, 7, 25, 13, 11, 22, 4, MELEE, 1, L_GHOST},
            {"Wiedergänger", 48, 6, 12, 22, 14, 12, 40, 6, MELEE, 1, L_KNIGHT},
            {"Höllenhund", 40, 6, 11, 40, 10, 11, 38, 7, MELEE, 0, L_HOUND},
    };
    public static final int T_SKEL = 0, T_ZOMBIE = 1, T_BAT = 2, T_ARCHER = 3, T_SPIDER = 4, T_BANDIT = 5, T_GHOUL = 6,
            T_CULTIST = 7, T_GHOST = 8, T_KNIGHT = 9, T_HOUND = 10, T_BOSS = 99;

    static final String[] ELITE_A = {"Grimm", "Moder", "Knochen", "Blut", "Faul", "Schatten", "Gram", "Eiter", "Dorn", "Aschen", "Raben", "Kalt"};
    static final String[] ELITE_B = {"zahn", "kralle", "fresser", "brecher", "schlund", "bart", "auge", "faust", "hauer", "schädel"};
    static final String[] ELITE_C = {"der Verfluchte", "der Hungrige", "der Uralte", "der Wütende", "der Verdorbene", "der Rasende", "der Grausame", "der Ruhelose"};
    static final String[] BOSS_NAMES = {"Vargoth der Knochenfürst", "Morduin, Herr der Gruft", "Die Aschenkönigin", "Kardak der Schlächter", "Ulgrim, der Seelenfresser", "Nekrath der Ewige"};

    public int type, look, kind, lvl;
    public String name;
    public boolean undead, elite, boss, minion;
    public float x, y, dir;
    public int hp, maxHp, dmgMin, dmgMax, xp;
    public float speed, atkCd, range;
    public int state; // 0 ruht, 1 jagt, 2 tot
    public float atkT, swingT, hurtT, stunT, deadT, walkPhase, pathT, castT, summonT, fleeT;
    public transient ArrayList<int[]> path;
    public boolean aware;
    public int fireDmg;

    public static Monster make(int type, int depth, java.util.Random r) {
        Monster m = new Monster();
        Object[] t = TYPES[type];
        m.type = type;
        m.name = (String) t[0];
        float f = 1f + (depth - 1) * 0.42f + (depth > 5 ? (depth - 5) * 0.15f : 0);
        float fd = 1f + (depth - 1) * 0.28f;
        m.maxHp = Math.round((int) t[1] * f);
        m.dmgMin = Math.round((int) t[2] * fd);
        m.dmgMax = Math.round((int) t[3] * fd);
        m.speed = (int) t[4] / 10f;
        m.atkCd = (int) t[5] / 10f;
        m.range = (int) t[6] / 10f;
        m.xp = Math.round((int) t[7] * (1f + (depth - 1) * 0.35f));
        m.kind = (int) t[9];
        m.undead = (int) t[10] == 1;
        m.look = (int) t[11];
        m.lvl = depth * 2;
        m.hp = m.maxHp;
        m.dir = r.nextFloat() * 6.28f;
        m.atkT = r.nextFloat();
        return m;
    }

    public void makeElite(java.util.Random r) {
        elite = true;
        name = ELITE_A[r.nextInt(ELITE_A.length)] + ELITE_B[r.nextInt(ELITE_B.length)] + " " + ELITE_C[r.nextInt(ELITE_C.length)];
        maxHp = maxHp * 3;
        hp = maxHp;
        dmgMin = Math.round(dmgMin * 1.5f);
        dmgMax = Math.round(dmgMax * 1.5f);
        xp *= 4;
        speed *= 1.1f;
        lvl += 2;
    }

    public static Monster makeBoss(int depth, java.util.Random r) {
        Monster m = make(T_KNIGHT, depth, r);
        m.type = T_BOSS;
        m.look = L_BOSS;
        m.boss = true;
        m.name = BOSS_NAMES[(depth / 5 - 1) % BOSS_NAMES.length];
        m.maxHp = Math.round(m.maxHp * 7f);
        m.hp = m.maxHp;
        m.dmgMin = Math.round(m.dmgMin * 1.4f);
        m.dmgMax = Math.round(m.dmgMax * 1.5f);
        m.xp *= 15;
        m.speed = 2.3f;
        m.range = 1.4f;
        m.atkCd = 1.5f;
        m.lvl += 4;
        m.summonT = 6f;
        m.castT = 3f;
        return m;
    }

    public boolean alive() {
        return state != 2;
    }

    public float size() {
        if (boss) return 1.5f;
        if (look == L_BAT) return 0.7f;
        if (look == L_KNIGHT || look == L_HOUND || look == L_GHOUL) return 1.1f;
        return elite ? 1.12f : 1f;
    }
}
