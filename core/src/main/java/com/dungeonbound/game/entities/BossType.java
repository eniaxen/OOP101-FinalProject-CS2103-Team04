package com.dungeonbound.game.entities;

/**
 * Boss definitions. {@link #ofStage(int)} follows main-dungeon order:
 * Aswang, Manananggal, Kapre, Tikbalang. {@link #TIYANAK} is tutorial-only and
 * {@link #ARGON} is the final boss of the Boss_Map arena.
 */
public enum BossType {
    /** Tutorial chamber only; not part of the main stage sequence. */
    TIYANAK("Tiyanak", "tiyanak", 27, 24, 220f, 10f, 56f, 40f, 1.15f, 50),
    /** Left side of Aswang chamber near small player room (separate, walkable). */
    ASWANG("Aswang", "aswang", 16, 21, 260f, 11f, 96f, 52f, 1.1f, 60),
    MANANANGGAL("Manananggal", "manananggal", 44, 25, 300f, 12f, 92f, 54f, 1.0f, 70),
    KAPRE("Kapre", "kapre", 32, 40, 400f, 15f, 118f, 62f, 0.9f, 120),
    TIKBALANG("Tikbalang", "tikbalang", 58, 40, 360f, 13f, 96f, 56f, 1.3f, 100),
    /** Final boss: fought only in the Boss_Map arena after the dungeon (not part of the stage order). */
    ARGON("Argon", "argon", 15, 11, 520f, 16f, 80f, 52f, 1.25f, 300);

    /** Main dungeon stage order (excludes tutorial Tiyanak). */
    private static final BossType[] STAGES = {
        ASWANG, MANANANGGAL, KAPRE, TIKBALANG
    };

    public final String displayName;
    public final String key;
    public final int spawnTileX;
    public final int spawnTileY;
    public final float hp;
    public final float damage;
    public final float size;
    public final float reach;
    public final float speed;
    public final int reward;

    BossType(String displayName, String key, int spawnTileX, int spawnTileY,
             float hp, float damage, float size, float reach, float speed, int reward) {
        this.displayName = displayName;
        this.key = key;
        this.spawnTileX = spawnTileX;
        this.spawnTileY = spawnTileY;
        this.hp = hp;
        this.damage = damage;
        this.size = size;
        this.reach = reach;
        this.speed = speed;
        this.reward = reward;
    }

    /** Number of main-dungeon boss stages (not including the tutorial Tiyanak). */
    public static int count() {
        return STAGES.length;
    }

    public static BossType ofStage(int stage) {
        if (stage < 0 || stage >= STAGES.length) return STAGES[0];
        return STAGES[stage];
    }

    public static BossType byKey(String key) {
        if (key == null) return null;
        for (BossType type : values()) {
            if (type.key.equals(key)) return type;
        }
        return null;
    }
}
