package com.dungeonbound.game.world;

/**
 * Static layout data for the final battle arena (assets/map/boss_map.json + boss_tiles.png).
 * Tile coordinates are map tiles (16 px). Y grows downward, like everywhere else in GameScreen.
 */
public final class BossArena {

    private BossArena() {}

    public static final String MAP_JSON = "map/boss_map.json";
    public static final String TILES = "map/boss_tiles.png";

    /** Where the player appears when the portal drops them into the arena. */
    public static final int[] PLAYER_START = {15, 18};
    /** Where the black orb floats, and where Argon appears when the orb shatters. */
    public static final int[] ORB_TILE = {15, 11};
    public static final int[] BOSS_TILE = {15, 11};

    /** Floor rectangle {tileX, tileY, w, h} (used for the soft room tint). */
    public static final int[] AREA = {3, 4, 24, 17};

    /** The camera shows the walls but never the dark void around them: minX, minY, maxX, maxY (pixels). */
    public static final float[] CAMERA_BOUNDS = {2f * 16f, 3f * 16f, 28f * 16f, 22f * 16f};

    /** Fraction of max HP the player recovers when they step through the portal. */
    public static final float ENTER_HEAL_FRACTION = 0.40f;

    /** Tile ids in boss_tiles.png that are bushes / hedges (solid obstacles in the arena). */
    public static boolean isBush(int id) {
        return (id >= 49 && id <= 58) || id == 61 || id == 62 || id == 63;
    }
}
