package de.spiasm.nachtgruft;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.Random;

/** Ein Gegenstand: Waffe, Rüstungsteil, Schmuck. */
public class Item implements Serializable {
    private static final long serialVersionUID = 1L;

    // Plätze am Körper
    public static final int WEAPON = 0, SHIELD = 1, HELM = 2, ARMOR = 3, GLOVES = 4, BOOTS = 5, BELT = 6, RING = 7, AMULET = 8, SLOTS = 9;
    public static final String[] SLOT_NAME = {"Waffe", "Schild", "Helm", "Rüstung", "Handschuhe", "Stiefel", "Gürtel", "Ring", "Amulett"};

    // Seltenheit
    public static final int NORMAL = 0, MAGIC = 1, RARE = 2, LEGEND = 3;
    public static final String[] RARITY_NAME = {"Gewöhnlich", "Magisch", "Selten", "Legendär"};

    // Eigenschaften (Affixe)
    public static final int A_STR = 0, A_DEX = 1, A_VIT = 2, A_ENE = 3, A_LIFE = 4, A_MANA = 5, A_DMGPCT = 6, A_FIRE = 7,
            A_ARMOR = 8, A_SPEED = 9, A_LEECH = 10, A_CRIT = 11, A_REGEN = 12, A_GOLD = 13, A_ARMORPCT = 14, A_RUN = 15,
            A_LIFEHIT = 16, A_COUNT = 17;

    public int slot, base, rarity, ilvl, req;
    public String name;
    public int dmgMin, dmgMax, armor;
    public float speed; // Angriffe pro Sekunde (nur Waffen)
    public int[] aff = new int[A_COUNT];
    public int style; // Aussehen (0..n)
    public long seed;

    // ---------- Grundtypen ----------
    // {Name, Stufe, Min, Max (Schaden) bzw. Rüstung, Tempo*100}
    static final Object[][] WEAPONS = {
            {"Kurzschwert", 1, 2, 6, 140},
            {"Keule", 1, 3, 7, 120},
            {"Handbeil", 3, 3, 9, 125},
            {"Breitschwert", 5, 5, 11, 125},
            {"Morgenstern", 7, 6, 14, 110},
            {"Streitaxt", 9, 8, 18, 100},
            {"Langschwert", 12, 9, 19, 125},
            {"Kriegshammer", 15, 13, 26, 90},
            {"Bastardschwert", 18, 14, 27, 115},
            {"Henkersbeil", 22, 18, 36, 95},
            {"Runenklinge", 27, 21, 38, 130},
            {"Grabesklinge", 33, 26, 48, 120},
    };
    static final Object[][] SHIELDS = {
            {"Holzschild", 1, 4}, {"Rundschild", 4, 8}, {"Buckler", 8, 12}, {"Wappenschild", 13, 18},
            {"Turmschild", 19, 26}, {"Knochenschild", 26, 34}, {"Grabplatte", 33, 44}};
    static final Object[][] HELMS = {
            {"Lederkappe", 1, 2}, {"Eisenhaube", 4, 5}, {"Helm", 8, 8}, {"Hörnerhelm", 13, 12},
            {"Großhelm", 19, 17}, {"Totenkopfhelm", 26, 23}, {"Krone der Gruft", 33, 30}};
    static final Object[][] ARMORS = {
            {"Gesteppter Wams", 1, 5}, {"Lederrüstung", 3, 9}, {"Beschlagenes Leder", 7, 14}, {"Kettenhemd", 11, 20},
            {"Schuppenpanzer", 16, 28}, {"Plattenpanzer", 22, 38}, {"Knochenharnisch", 28, 48}, {"Gruftpanzer", 34, 60}};
    static final Object[][] GLOVES_T = {
            {"Lederhandschuhe", 1, 2}, {"Kettenhandschuhe", 7, 4}, {"Panzerhandschuhe", 15, 7}, {"Knochenfäuste", 25, 11}};
    static final Object[][] BOOTS_T = {
            {"Lederstiefel", 1, 2}, {"Schwere Stiefel", 7, 4}, {"Panzerstiefel", 15, 7}, {"Grabwandler", 25, 11}};
    static final Object[][] BELTS_T = {
            {"Schärpe", 1, 1}, {"Ledergürtel", 6, 3}, {"Plattengürtel", 14, 5}, {"Knochengürtel", 24, 8}};
    static final Object[][] RINGS_T = {{"Ring", 1, 0}};
    static final Object[][] AMULETS_T = {{"Amulett", 1, 0}};

    static Object[][] table(int slot) {
        switch (slot) {
            case WEAPON: return WEAPONS;
            case SHIELD: return SHIELDS;
            case HELM: return HELMS;
            case ARMOR: return ARMORS;
            case GLOVES: return GLOVES_T;
            case BOOTS: return BOOTS_T;
            case BELT: return BELTS_T;
            case RING: return RINGS_T;
            default: return AMULETS_T;
        }
    }

    // ---------- Namen ----------
    static final String[][] PREFIX = {
            {"Kräftige", "Starke", "Gewaltige", "Titanische"},           // STR
            {"Flinke", "Geschickte", "Behände", "Meisterhafte"},          // DEX
            {"Zähe", "Robuste", "Unverwüstliche", "Ewige"},               // VIT
            {"Weise", "Kluge", "Erleuchtete", "Allwissende"},             // ENE
            {"Rote", "Blutige", "Lebensvolle", "Unsterbliche"},           // LIFE
            {"Blaue", "Sternen-", "Arkane", "Mystische"},                 // MANA
            {"Scharfe", "Grausame", "Brutale", "Gnadenlose"},             // DMG%
            {"Glühende", "Brennende", "Lodernde", "Höllische"},           // FIRE
            {"Feste", "Eiserne", "Stählerne", "Unbezwingbare"},           // ARMOR
            {"Schnelle", "Rasende", "Wirbelnde", "Blitzartige"},          // SPEED
            {"Durstige", "Saugende", "Vampirische", "Blutgierige"},       // LEECH
            {"Tückische", "Tödliche", "Vernichtende", "Henkers-"},        // CRIT
            {"Heilende", "Erholsame", "Erneuernde", "Wiedergeborene"},    // REGEN
            {"Glückliche", "Reiche", "Goldene", "Königliche"},            // GOLD
            {"Gehärtete", "Gepanzerte", "Gesegnete", "Heilige"},          // ARMOR%
            {"Leichte", "Eilende", "Windschnelle", "Geisterhafte"},       // RUN
            {"Hungrige", "Zehrende", "Seelenfressende", "Verschlingende"},// LIFEHIT
    };
    static final String[] SUFFIX = {"des Bären", "der Katze", "des Ochsen", "des Gelehrten", "des Lebens", "der Sterne",
            "des Schlächters", "der Flamme", "der Festung", "des Sturms", "des Vampirs", "des Henkers", "der Heilung",
            "des Glücks", "des Bollwerks", "des Windes", "des Ghuls"};
    static final String[] RARE_A = {"Seelen", "Grab", "Blut", "Nacht", "Toten", "Knochen", "Schatten", "Asche", "Raben", "Dornen", "Fluch", "Gram", "Moder", "Eisen", "Sturm", "Wolfs"};
    static final String[] RARE_B = {"biss", "fang", "schrei", "wacht", "ruf", "dorn", "zorn", "hauch", "griff", "klaue", "kuss", "stich", "brecher", "schwur", "mal", "sang"};

    /** Legendäre Stücke: Name, Slot, Affixe (Paare id/Wert-Faktor). */
    static final Object[][] LEGENDS = {
            {"Mondsichel des Totengräbers", WEAPON, new int[]{A_DMGPCT, 3, A_LEECH, 2, A_SPEED, 2, A_STR, 2}},
            {"Hammer von Rabenfurt", WEAPON, new int[]{A_DMGPCT, 4, A_FIRE, 3, A_CRIT, 2, A_VIT, 1}},
            {"Grimmklinge", WEAPON, new int[]{A_DMGPCT, 3, A_CRIT, 3, A_LIFEHIT, 2, A_DEX, 2}},
            {"Sargdeckel", SHIELD, new int[]{A_ARMORPCT, 4, A_VIT, 3, A_LIFE, 2, A_REGEN, 2}},
            {"Schädel des Wächters", HELM, new int[]{A_ARMORPCT, 3, A_LIFE, 3, A_MANA, 2, A_CRIT, 1}},
            {"Leichentuch", ARMOR, new int[]{A_ARMORPCT, 4, A_VIT, 3, A_REGEN, 2, A_RUN, 2}},
            {"Würgegriff", GLOVES, new int[]{A_STR, 3, A_SPEED, 3, A_LEECH, 2, A_ARMOR, 2}},
            {"Pfad der Verdammten", BOOTS, new int[]{A_RUN, 4, A_DEX, 3, A_LIFE, 2, A_GOLD, 2}},
            {"Kette des Henkers", BELT, new int[]{A_STR, 3, A_LIFE, 3, A_ARMOR, 2, A_LIFEHIT, 2}},
            {"Siegel der Nacht", RING, new int[]{A_DMGPCT, 2, A_LEECH, 2, A_MANA, 3, A_CRIT, 2}},
            {"Auge des Raben", AMULET, new int[]{A_STR, 2, A_DEX, 2, A_VIT, 2, A_ENE, 2, A_LIFE, 2}},
            {"Herz der Gruft", AMULET, new int[]{A_LIFE, 4, A_REGEN, 3, A_FIRE, 2, A_ARMORPCT, 2}},
    };

    // ---------- Erzeugen ----------

    /** Wert eines Affixes je Gegenstandsstufe und Stärke (1..4). */
    static int affValue(int a, int ilvl, int tier, Random r) {
        float s = 1f + ilvl / 6f;
        float v;
        switch (a) {
            case A_STR: case A_DEX: case A_VIT: case A_ENE: v = 2 + s * 1.6f; break;
            case A_LIFE: v = 6 + s * 5f; break;
            case A_MANA: v = 4 + s * 3f; break;
            case A_DMGPCT: v = 12 + s * 7f; break;
            case A_FIRE: v = 2 + s * 2.2f; break;
            case A_ARMOR: v = 4 + s * 4f; break;
            case A_SPEED: v = 6 + s * 1.5f; if (v > 30) v = 30; break;
            case A_LEECH: v = 2 + s * 0.4f; if (v > 8) v = 8; break;
            case A_CRIT: v = 2 + s * 0.6f; if (v > 12) v = 12; break;
            case A_REGEN: v = 1 + s * 0.6f; break;
            case A_GOLD: v = 15 + s * 6f; break;
            case A_ARMORPCT: v = 15 + s * 8f; break;
            case A_RUN: v = 6 + s * 1.5f; if (v > 30) v = 30; break;
            default: v = 1 + s * 0.8f; break; // LIFEHIT
        }
        v *= 0.6f + 0.25f * tier + r.nextFloat() * 0.3f;
        return Math.max(1, Math.round(v));
    }

    /** Welche Affixe passen zu welchem Platz. */
    static boolean allowed(int slot, int a) {
        switch (a) {
            case A_DMGPCT: return slot == WEAPON || slot == RING || slot == AMULET || slot == GLOVES;
            case A_FIRE: return slot == WEAPON || slot == RING || slot == AMULET;
            case A_SPEED: return slot == WEAPON || slot == GLOVES;
            case A_LEECH: return slot == WEAPON || slot == RING || slot == GLOVES;
            case A_CRIT: return slot == WEAPON || slot == RING || slot == AMULET || slot == HELM || slot == GLOVES;
            case A_ARMORPCT: return slot == SHIELD || slot == HELM || slot == ARMOR || slot == GLOVES || slot == BOOTS || slot == BELT;
            case A_ARMOR: return slot != WEAPON;
            case A_RUN: return slot == BOOTS || slot == AMULET || slot == ARMOR;
            case A_LIFEHIT: return slot == WEAPON || slot == RING || slot == AMULET || slot == GLOVES;
            default: return true;
        }
    }

    public static Item random(Random r, int ilvl, int minRarity, int forceSlot) {
        Item it = new Item();
        it.ilvl = Math.max(1, ilvl);
        it.seed = r.nextLong();
        int rar;
        float f = r.nextFloat();
        if (f < 0.012f + ilvl * 0.0006f) rar = LEGEND;
        else if (f < 0.10f + ilvl * 0.002f) rar = RARE;
        else if (f < 0.42f) rar = MAGIC;
        else rar = NORMAL;
        if (rar < minRarity) rar = minRarity;

        int slot = forceSlot;
        if (slot < 0) {
            int[] weights = {22, 10, 10, 12, 9, 9, 7, 7, 5};
            int sum = 0;
            for (int w : weights) sum += w;
            int x = r.nextInt(sum);
            slot = 0;
            while (x >= weights[slot]) x -= weights[slot++];
        }
        if ((slot == RING || slot == AMULET) && rar == NORMAL) rar = MAGIC;

        if (rar == LEGEND) {
            ArrayList<Object[]> pool = new ArrayList<>();
            for (Object[] l : LEGENDS) if (forceSlot < 0 || (int) l[1] == slot) pool.add(l);
            if (pool.isEmpty()) rar = RARE;
            else {
                Object[] l = pool.get(r.nextInt(pool.size()));
                slot = (int) l[1];
                it.slot = slot;
                it.rarity = LEGEND;
                it.pickBase(r);
                it.name = (String) l[0];
                int[] a = (int[]) l[2];
                for (int i = 0; i < a.length; i += 2) it.aff[a[i]] = affValue(a[i], it.ilvl + 4, 2 + a[i + 1] / 2, r) + a[i + 1];
                it.finish();
                return it;
            }
        }
        it.slot = slot;
        it.rarity = rar;
        it.pickBase(r);
        String baseName = (String) table(slot)[it.base][0];
        if (rar == NORMAL) {
            it.name = baseName;
        } else if (rar == MAGIC) {
            int n = 1 + r.nextInt(2);
            int a1 = rollAff(r, it), a2 = -1;
            it.aff[a1] = affValue(a1, it.ilvl, 1 + r.nextInt(2), r);
            if (n == 2) {
                a2 = rollAff(r, it);
                it.aff[a2] = affValue(a2, it.ilvl, 1 + r.nextInt(2), r);
            }
            String pre = PREFIX[a1][Math.min(3, it.ilvl / 9)];
            it.name = adj(pre, baseName) + (a2 >= 0 ? " " + SUFFIX[a2] : "");
        } else {
            int n = 3 + r.nextInt(3);
            for (int i = 0; i < n; i++) {
                int a = rollAff(r, it);
                it.aff[a] = affValue(a, it.ilvl, 2 + r.nextInt(2), r);
            }
            String w = RARE_A[r.nextInt(RARE_A.length)] + RARE_B[r.nextInt(RARE_B.length)];
            it.name = w + " (" + baseName + ")";
        }
        it.finish();
        return it;
    }

    /** Adjektiv an den Grundnamen anpassen (ganz grob: der/die/das). */
    static String adj(String pre, String base) {
        if (pre.endsWith("-")) return pre + base;
        String stem = pre.substring(0, pre.length() - 1); // "Kräftige" -> "Kräftig"
        String b = base.toLowerCase();
        boolean fem = b.endsWith("keule") || b.endsWith("axt") || b.endsWith("rüstung") || b.endsWith("haube")
                || b.endsWith("kappe") || b.endsWith("klinge") || b.endsWith("schärpe") || b.endsWith("krone der gruft")
                || b.endsWith("grabplatte") || b.endsWith("mondsichel");
        boolean neu = b.endsWith("schwert") || b.endsWith("beil") || b.endsWith("schild") || b.endsWith("hemd")
                || b.endsWith("leder") || b.endsWith("amulett") || b.endsWith("wams") || b.endsWith("buckler");
        boolean plural = b.endsWith("handschuhe") || b.endsWith("stiefel") || b.endsWith("fäuste") || b.endsWith("grabwandler");
        if (b.endsWith("wams") || b.endsWith("buckler")) neu = false;
        if (plural || fem) return stem + "e " + base;
        if (neu) return stem + "es " + base;
        return stem + "er " + base;
    }

    static int rollAff(Random r, Item it) {
        for (int t = 0; t < 50; t++) {
            int a = r.nextInt(A_COUNT);
            if (it.aff[a] == 0 && allowed(it.slot, a)) return a;
        }
        return A_LIFE;
    }

    void pickBase(Random r) {
        Object[][] t = table(slot);
        int best = 0;
        ArrayList<Integer> ok = new ArrayList<>();
        for (int i = 0; i < t.length; i++) if ((int) t[i][1] <= ilvl + 1) ok.add(i);
        if (ok.isEmpty()) ok.add(0);
        // neuere Stücke etwas häufiger
        best = ok.get(ok.size() - 1 - Math.min(ok.size() - 1, (int) (Math.abs(r.nextGaussian()) * 1.4)));
        base = best;
        Object[] b = t[base];
        req = (int) b[1];
        if (slot == WEAPON) {
            dmgMin = (int) b[2];
            dmgMax = (int) b[3];
            speed = (int) b[4] / 100f;
        } else {
            armor = (int) b[2];
            if (armor > 0) armor += r.nextInt(Math.max(1, armor / 4 + 1));
        }
        style = base;
    }

    void finish() {
        if (rarity == RARE) req = Math.max(req, ilvl - 3);
        if (rarity == LEGEND) req = Math.max(req, ilvl - 2);
        if (rarity == MAGIC) req = Math.max(req, ilvl / 2);
        req = Math.max(1, req);
    }

    // ---------- Werte ----------

    public int effArmor() {
        return armor + armor * aff[A_ARMORPCT] / 100;
    }

    public int effMin() {
        return dmgMin + dmgMin * aff[A_DMGPCT] / 100;
    }

    public int effMax() {
        return dmgMax + dmgMax * aff[A_DMGPCT] / 100;
    }

    public float effSpeed() {
        return speed * (1f + aff[A_SPEED] / 100f);
    }

    public int value() {
        int v = 5 + ilvl * 3;
        if (slot == WEAPON) v += (dmgMin + dmgMax) * 2;
        v += armor * 2;
        int n = 0;
        for (int a : aff) if (a > 0) n++;
        v += n * (8 + ilvl * 2);
        v *= rarity == LEGEND ? 6 : rarity == RARE ? 3 : 1;
        return v;
    }

    public int sellPrice() {
        return Math.max(1, value() / 4);
    }

    /** Text-Zeilen für die Detailansicht. */
    public ArrayList<String> lines() {
        ArrayList<String> l = new ArrayList<>();
        if (rarity != NORMAL) l.add(RARITY_NAME[rarity] + " · " + SLOT_NAME[slot]);
        else l.add(SLOT_NAME[slot]);
        if (slot == WEAPON) {
            l.add("Schaden: " + effMin() + "–" + effMax());
            l.add(String.format(java.util.Locale.GERMANY, "Angriffe pro Sekunde: %.2f", effSpeed()));
        } else if (armor > 0) {
            l.add("Rüstung: " + effArmor());
        }
        for (int a = 0; a < A_COUNT; a++) if (aff[a] > 0) l.add(affText(a, aff[a]));
        l.add("Benötigt Stufe " + req);
        return l;
    }

    public static String affText(int a, int v) {
        switch (a) {
            case A_STR: return "+" + v + " Stärke";
            case A_DEX: return "+" + v + " Geschick";
            case A_VIT: return "+" + v + " Vitalität";
            case A_ENE: return "+" + v + " Energie";
            case A_LIFE: return "+" + v + " Leben";
            case A_MANA: return "+" + v + " Mana";
            case A_DMGPCT: return "+" + v + " % Schaden";
            case A_FIRE: return "+" + v + " Feuerschaden";
            case A_ARMOR: return "+" + v + " Rüstung";
            case A_SPEED: return "+" + v + " % Angriffstempo";
            case A_LEECH: return v + " % Lebensraub";
            case A_CRIT: return "+" + v + " % kritische Treffer";
            case A_REGEN: return "+" + v + " Leben pro Sekunde";
            case A_GOLD: return "+" + v + " % mehr Gold";
            case A_ARMORPCT: return "+" + v + " % Rüstung";
            case A_RUN: return "+" + v + " % Laufgeschwindigkeit";
            default: return "+" + v + " Leben pro Treffer";
        }
    }
}
