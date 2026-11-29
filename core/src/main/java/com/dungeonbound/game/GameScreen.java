package com.dungeonbound.game;

import com.badlogic.gdx.Game;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input.Keys;
import com.badlogic.gdx.InputAdapter;
import com.badlogic.gdx.InputMultiplexer;
import com.badlogic.gdx.Screen;
import com.badlogic.gdx.assets.AssetManager;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.GlyphLayout;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureAtlas;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.graphics.g2d.freetype.FreeTypeFontGenerator;
import com.badlogic.gdx.graphics.g2d.freetype.FreeTypeFontGenerator.FreeTypeFontParameter;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.math.Rectangle;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;
import com.badlogic.gdx.utils.viewport.ExtendViewport;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.Set;

/**
 * Mga Nilalang — five-stage Filipino folklore dungeon gameplay screen.
 * Ported to libGDX using map.json, tile atlas, player strips, and enemy PNG atlases.
 */
public class GameScreen implements Screen {

    private static final int TILE = 16;
    private static final float VIEW_W = 960f;
    private static final float VIEW_H = 640f;

    // ---- boss fights: Tiyanak first, then Manananggal, Kapre and finally Tikbalang ----
    private static final String[] TYPES = {"Tiyanak", "Manananggal", "Kapre", "Tikbalang"};
    private static final String[] KEYS = {"tiyanak", "manananggal", "kapre", "tikbalang"};
    /** The boss rooms {tileX, tileY, width, height}. The room of the current boss is tinted gold. */
    private static final int[][] AREAS = {
        {22, 20, 11, 9},   // Tiyanak room
        {34, 18, 21, 12},  // Manananggal room
        {21, 30, 24, 17},  // Kapre room
        {47, 30, 22, 17}   // Tikbalang room
    };
    private static final int[] PLAYER_START = {15, 15};                       // upper-left room
    private static final int[][] BOSS_SPAWNS = {{27, 24}, {44, 25}, {32, 40}, {58, 40}};
    private static final float[] BOSS_HP = {220f, 300f, 400f, 360f};
    private static final float[] BOSS_DAMAGE = {10f, 12f, 15f, 13f};          // damage to the player per hit
    private static final float[] BOSS_SIZE = {56f, 92f, 118f, 96f};           // drawn size in pixels
    private static final float[] BOSS_REACH = {40f, 54f, 62f, 56f};           // how close a boss must be to hit
    private static final float[] BOSS_SPEED = {1.15f, 1.0f, 0.9f, 1.3f};     // 1 = normal enemy speed
    private static final float BOSS_HEAL = 40f;                               // HP given back when a boss falls

    // ---- small creatures (head only). They wake up when the player comes near their spot ----
    private static final String[] SMALL_KEYS = {"balbal", "berberoka", "amalanhig"};
    private static final float SMALL_TRIGGER = 150f;                          // wake-up distance in pixels
    private static final int WITH_BOSS_STAGE = 1;                             // Manananggal brings his own small creatures
    /** {tileX, tileY, type (index in SMALL_KEYS), room}; room -1 = upper hall, 0..3 = room of that boss stage. */
    private static final int[][] SMALL_SPAWNS = {
        {31, 10, 2, -1}, {34, 9, 0, -1}, {37, 11, 1, -1},      // upper hall
        {28, 23, 0, 0}, {30, 22, 0, 0},                        // Tiyanak room
        {41, 21, 1, 1}, {43, 22, 2, 1}, {41, 24, 0, 1},        // Manananggal room (appear with the boss)
        {37, 35, 2, 2}, {41, 34, 1, 2}, {39, 37, 2, 2},        // Kapre room
        {57, 34, 0, 3}, {59, 35, 1, 3}, {61, 36, 2, 3}         // Tikbalang room
    };

    private static class Tile {
        final int id, x, y;
        Tile(int id, int x, int y) {
            this.id = id;
            this.x = x;
            this.y = y;
        }
    }

    private static class Door {
        final float x, y, w, h;
        float open = 0f;
        boolean opening = false;

        Door(float x, float y, float w, float h) {
            this.x = x;
            this.y = y;
            this.w = w;
            this.h = h;
        }
    }

    private static class Enemy {
        final String type;
        float x, y, hp, maxHp;
        float animTime = 0f;
        float attackCooldown = 0f;
        float hitFlash = 0f;
        boolean dying = false;
        boolean dead = false;
        float deathTime = 0f;
        boolean facingLeft = true;
        TextureRegion[] walkR, walkL, attackR, attackL, die;
        String action = "walk";
        boolean alerted = false;
        float alertTime = 0f;
        boolean boss = false;
        String name = "";
        float size = 48f;        // drawn size in pixels
        float damage = 9f;       // damage to the player per hit
        float speed = 1f;        // 1 = normal enemy speed
        float reach = 34f;       // how close it must be to hit the player
        float appear = 0f;       // appear effect: time passed
        float appearTime = 0f;   // appear effect: total time (0 = no effect)

        Enemy(String type, float x, float y) {
            this.type = type;
            this.x = x;
            this.y = y;
            this.maxHp = this.hp = 85f;
        }

        /** True while the enemy is still fading in. It cannot hurt anyone or be hurt yet. */
        boolean isAppearing() {
            return appear < appearTime;
        }
    }

    private final Game game;
    private final AssetManager assets;
    private final List<Texture> ownedTextures = new ArrayList<>();
    private final SpriteBatch batch = new SpriteBatch();
    private final OrthographicCamera worldCam = new OrthographicCamera();
    private final ExtendViewport worldViewport = new ExtendViewport(VIEW_W, VIEW_H, worldCam);
    private final OrthographicCamera hudCam = new OrthographicCamera();
    private final ExtendViewport hudViewport = new ExtendViewport(VIEW_W, VIEW_H, hudCam);

    private Texture pixelTex;
    private BitmapFont hudFont;
    private BitmapFont smallFont;
    private BitmapFont bannerFont;
    private BitmapFont titleFont;
    private final GlyphLayout layout = new GlyphLayout();

    private Texture tileAtlas;
    private TextureAtlas enemyAtlas;
    private TextureAtlas ownedEnemyAtlas;
    private final Map<Integer, TextureRegion> tileRegions = new HashMap<>();
    private int mapWidth, mapHeight;
    private float worldHeight;
    private final List<Tile> drawTiles = new ArrayList<>();
    private boolean[][] wall;
    private boolean[][] floor;
    private final Set<Long> trapTiles = new HashSet<>();
    private float trapDamageCooldown = 0f;

    private TextureRegion[] doorFrames;
    private final List<Door> doors = new ArrayList<>();
    private final List<Enemy> enemies = new ArrayList<>();
    private final Map<String, TextureRegion[][]> smallAnims = new HashMap<>(); // type -> {walk, attack, die}
    private final boolean[] smallSpawned = new boolean[SMALL_SPAWNS.length];
    private final Map<String, TextureRegion[]> playerFrames = new HashMap<>();
    private final Map<String, TextureRegion[]> enemyAnimCache = new HashMap<>();
    private final Random random = new Random(412);

    private float px, py, playerAnimTime, playerAttackTime;
    private int facing = 3; // 0 up, 1 down, 2 left, 3 right
    private float playerHp = 100f;
    private int level = 0;
    private boolean inTutorialMap = true;
    private boolean tutorialBossDefeated = false;
    /**
     * The tutorial map is two rooms stacked vertically: the Tiyanak room on top (rows 0..21) and the
     * starting room below it. TUTORIAL_ROOM_SHIFT is how many rows the starting room was pushed down.
     * The starting room's top door (connect door) opens into the Tiyanak room; the Tiyanak room's own
     * top door (exit door) leads to the main dungeon once the Tiyanak is defeated.
     */
    private static final int TUTORIAL_ROOM_SHIFT = 19;
    private static final int[] TUTORIAL_PLAYER_START = {13, 15 + TUTORIAL_ROOM_SHIFT};  // starting room
    private static final int[] TUTORIAL_BOSS_START = {13, 10};                           // Tiyanak room
    private static final int[] TUTORIAL_AREA = {4, 4, 19, 17};                           // Tiyanak room (gold tint)
    private Door tutorialConnectDoor = null;   // starting room -> Tiyanak room
    private Door tutorialExitDoor = null;      // Tiyanak room -> main dungeon
    private boolean swingPending = false;      // a sword swing is in progress (counted for the tutorial when it ends)
    private float cameraX, cameraY, zoom = 1.0f;
    private float playerHurtTime = 0f;
    private float attackCooldown = 0f;
    private float stageBanner = 2.0f;
    private boolean gameWon = false;
    private boolean gameOver = false;
    private boolean disposed = false;
    // ---- Audio state ----
    private float footstepTimer = 0f;
    private static final float FOOTSTEP_INTERVAL = 0.3f;
    private boolean gameOverSoundPlayed = false;
    private boolean victorySoundPlayed = false;
    private float lowHpSfxCooldown = 0f;

    // ---- touch controls, profile HUD, inventory, fireballs ----
    private static final float FIRE_COOLDOWN = 0.7f;  // seconds between fireballs
    private static final float FIRE_MP_COST = 10f;
    private static final float FIRE_DAMAGE = 30f;     // the sword does 42
    private static final float MP_REGEN = 2f;         // MP per second

    private final ShapeRenderer shape = new ShapeRenderer();
    private final Joystick joystick = new Joystick();
    private ActionButtons buttons;
    private Fireballs fireballs;
    private Inventory inventory;
    private PlayerHud playerHud;
    private BitmapFont uiFont;          // font of the profile HUD and the inventory (has the peso sign)
    private TextureRegion portrait;     // face shown in the profile picture
    private float playerMp = 50f;
    private final float playerMaxMp = 50f;
    private static final int START_PESOS = 0;
    private int pesos = START_PESOS;            // money, shown as the peso sign in the HUD
    private float fireCooldown = 0f;
    private StoryDirector story;

    // ---- XP and level (rewards for defeating enemies) ----
    private int playerLevel = 1;
    private int playerXp = 0;
    private static final float DOOR_RANGE = 80f;                    // how close you must be to open a door
    private final Rectangle doorButton = new Rectangle();           // on-screen "OPEN DOOR" button
    private final Vector2 touchTmp = new Vector2();
    private Door promptDoor = null;                                 // closed door near the player (null = none)
    private float levelUpTime = 0f;                                  // "LEVEL UP!" message timer
    private final List<FloatText> floatTexts = new ArrayList<>();   // "+20 XP +P20" pop-ups above defeated enemies

    private static class FloatText {
        final float x, y;   // y = dungeon coordinates (grows downward)
        final String text;
        float time = 0f;

        FloatText(float x, float y, String text) {
            this.x = x;
            this.y = y;
            this.text = text;
        }
    }
    private float aimX = 1f, aimY = 0f; // direction the next fireball flies (y grows downward)

    /** Tells the fireballs about walls and enemies. */
    private final Fireballs.World fireWorld = new Fireballs.World() {
        @Override
        public boolean isBlocked(float x, float y) {
            return !canStand(x, y);
        }

        @Override
        public boolean hitEnemy(float x, float y) {
            for (Enemy e : enemies) {
                if (e.dead || e.dying || e.isAppearing()) continue;
                if (Math.hypot(e.x - x, e.y - y) < 20.0 + (e.boss ? 12.0 : 0.0)) {
                    damageEnemy(e, FIRE_DAMAGE);
                    return true;
                }
            }
            return false;
        }
    };

    public GameScreen(Game game, AssetManager assets) {
        this.game = game;
        this.assets = assets;
        init();
    }

    public GameScreen(Game game) {
        this(game, null);
    }

    private void init() {
        Pixmap pm = new Pixmap(1, 1, Pixmap.Format.RGBA8888);
        pm.setColor(Color.WHITE);
        pm.fill();
        pixelTex = new Texture(pm);
        pm.dispose();

        hudFont = createFont(15);
        smallFont = createFont(12);
        bannerFont = createFont(28);
        titleFont = createFont(40);

        tileAtlas = getTex(inTutorialMap ? "map/tutorial_tiles.png" : "map/tiles.png");
        doorFrames = splitStrip(getTex("map/DoorAnimation.png"), 9);
        if (assets != null && assets.isLoaded("enemies/enemies.atlas", TextureAtlas.class)) {
            enemyAtlas = assets.get("enemies/enemies.atlas", TextureAtlas.class);
        } else {
            ownedEnemyAtlas = new TextureAtlas(Gdx.files.internal("enemies/enemies.atlas"));
            enemyAtlas = ownedEnemyAtlas;
        }

        loadMap();
        loadPlayer();
        beginLevel(0);

        uiFont = HudStyle.createFont();
        playerHud = new PlayerHud(uiFont);
        inventory = new Inventory(uiFont);
        story = new StoryDirector(hudViewport, batch, inventory);
        int startTileX = inTutorialMap ? TUTORIAL_PLAYER_START[0] : PLAYER_START[0];
        int startTileY = inTutorialMap ? TUTORIAL_PLAYER_START[1] : PLAYER_START[1];
        int[] guideStart = nearestWalkable(startTileX + 2, startTileY);
        story.setGuide(guideStart[0] * TILE + 8f, guideStart[1] * TILE + 8f);
        if (inTutorialMap) {
            // Norsh leads the player to a spot just below the Tiyanak room's door (far enough not to wake the Tiyanak)
            int[] goal = nearestWalkable(13, 2 + TUTORIAL_ROOM_SHIFT + 6);
            story.setGuideGoal(goal[0] * TILE + 8f, goal[1] * TILE + 8f);
        }
        buttons = new ActionButtons(hudViewport);
        fireballs = new Fireballs();
        portrait = new TextureRegion(playerFrames.get("down")[0], 22, 28, 56, 56); // head and shoulders
    }

    private BitmapFont createFont(int size) {
        FreeTypeFontGenerator gen = new FreeTypeFontGenerator(Gdx.files.internal("fonts/font_body.ttf"));
        FreeTypeFontParameter p = new FreeTypeFontParameter();
        p.size = size;
        p.minFilter = Texture.TextureFilter.Linear;
        p.magFilter = Texture.TextureFilter.Linear;
        p.characters = FreeTypeFontGenerator.DEFAULT_CHARS;
        BitmapFont f = gen.generateFont(p);
        gen.dispose();
        return f;
    }

    private Texture getTex(String path) {
        if (assets != null && assets.isLoaded(path, Texture.class)) {
            return assets.get(path, Texture.class);
        }
        Texture t = new Texture(Gdx.files.internal(path));
        t.setFilter(Texture.TextureFilter.Nearest, Texture.TextureFilter.Nearest);
        ownedTextures.add(t);
        return t;
    }

    private TextureRegion[] splitStrip(Texture tex, int frames) {
        int cw = tex.getWidth() / frames;
        int ch = tex.getHeight();
        TextureRegion[] out = new TextureRegion[frames];
        for (int i = 0; i < frames; i++) {
            out[i] = new TextureRegion(tex, i * cw, 0, cw, ch);
        }
        return out;
    }

    private void loadMap() {
        drawTiles.clear();
        doors.clear();
        trapTiles.clear();
        tileRegions.clear();
        tutorialConnectDoor = null;
        tutorialExitDoor = null;

        JsonValue root = new JsonReader().parse(Gdx.files.internal(inTutorialMap ? "map/tutorial_map.json" : "map/map.json"));
        mapWidth = root.getInt("mapWidth");
        mapHeight = root.getInt("mapHeight");
        worldHeight = mapHeight * TILE;
        wall = new boolean[mapWidth][mapHeight];
        floor = new boolean[mapWidth][mapHeight];

        List<List<Tile>> parsedLayers = new ArrayList<>();
        JsonValue layers = root.get("layers");
        for (JsonValue layer = layers.child; layer != null; layer = layer.next) {
            String name = layer.getString("name");
            List<Tile> layerTiles = new ArrayList<>();
            boolean solid = isSolidLayer(name);
            boolean isTraps = name.trim().equalsIgnoreCase("traps");
            boolean isBaseFloor = inTutorialMap ? name.equalsIgnoreCase("floor") : name.equalsIgnoreCase("New layer");
            boolean isDoorLayer = name.equalsIgnoreCase("door wall open");
            boolean isDoorDetailsLayer = name.trim().equalsIgnoreCase("details wall/ doors");

            JsonValue tiles = layer.get("tiles");
            for (JsonValue tile = tiles.child; tile != null; tile = tile.next) {
                int id = tile.getInt("id");
                int x = tile.getInt("x");
                int y = tile.getInt("y");
                boolean skipStaticDoorFrame = !inTutorialMap && (isDoorLayer || isDoorDetailsLayer) && isStaticDoorFrameTile(id);
                if (!skipStaticDoorFrame) {
                    layerTiles.add(new Tile(id, x, y));
                }

                if (x >= 0 && y >= 0 && x < mapWidth && y < mapHeight) {
                    if (solid) wall[x][y] = true;
                    if (isTraps) trapTiles.add((((long) y) << 32) | (x & 0xffffffffL));
                    if (isBaseFloor && (inTutorialMap ? id == 63 : (id == 0 || id == 1))) floor[x][y] = true;
                    if (isDoorLayer && id == 78) {
                        doors.add(new Door(x * TILE, y * TILE, 2 * TILE, 2 * TILE));
                    }
                }
            }
            parsedLayers.add(layerTiles);
        }

        // JSON layers are stored front-to-back; reverse order paints the floor first and walls/props above.
        for (int li = parsedLayers.size() - 1; li >= 0; li--) {
            drawTiles.addAll(parsedLayers.get(li));
        }

        if (inTutorialMap) {
            // Block the molten lava troughs along the top wall of both rooms
            for (int lx : new int[]{7, 8, 9, 17, 18, 19}) {
                if (lx < mapWidth && 4 < mapHeight) wall[lx][4] = true;
                if (lx < mapWidth && 4 + TUTORIAL_ROOM_SHIFT < mapHeight) wall[lx][4 + TUTORIAL_ROOM_SHIFT] = true;
            }
            // Door between the starting room and the Tiyanak room (top-center of the starting room)
            int connectY = 2 + TUTORIAL_ROOM_SHIFT;
            tutorialConnectDoor = new Door(12 * TILE, connectY * TILE, 2 * TILE, 2 * TILE);
            doors.add(tutorialConnectDoor);
            // Exit door at the top-center of the Tiyanak room, leading to the main dungeon
            tutorialExitDoor = new Door(12 * TILE, 2 * TILE, 2 * TILE, 2 * TILE);
            doors.add(tutorialExitDoor);
            for (int dx = 12; dx <= 13; dx++) {
                for (int dy = 2; dy <= 3; dy++) floor[dx][dy] = true;
                for (int dy = connectY; dy <= connectY + 1; dy++) floor[dx][dy] = true;
            }
        } else {
            // ---- Level 3 corridor runtime collision patch ----
            // Connect Level 3's exit above door (28,19) both LEFT (x=20..27 -> Level 1)
            // and RIGHT (x=30..39 -> Level 4 Manananggal chamber) along a 2-tile corridor (y=18..19).
            // Keeping y=17 and y=20 blocked prevents walking into the black void above/below.
            for (int bx = 20; bx <= 39; bx++) {
                for (int by = 18; by <= 19; by++) {
                    if (bx >= 0 && by >= 0 && bx < mapWidth && by < mapHeight) {
                        floor[bx][by] = true;
                        wall[bx][by] = false;
                    }
                }
            }

            // ---- Level 5 bridge runtime collision patch ----
            // Tiles (43,37) and (47,37) have decorative 'walls details' (id 61) over walkable floor,
            // which blocked the 1-tile bridge connecting the west and east chambers of Level 5.
            for (int bx = 43; bx <= 47; bx++) {
                if (bx < mapWidth && 37 < mapHeight) {
                    floor[bx][37] = true;
                    wall[bx][37] = false;
                }
            }
        }

        // Clear static wall collision on door cells; the Door objects handle blocking until opened.
        for (Door d : doors) {
            int x0 = (int) (d.x / TILE);
            int y0 = (int) (d.y / TILE);
            int doorHeightTiles = (int) Math.ceil(d.h / TILE);
            for (int x = x0; x < x0 + 2; x++) {
                for (int y = y0; y < y0 + doorHeightTiles; y++) {
                    if (x >= 0 && y >= 0 && x < mapWidth && y < mapHeight) {
                        wall[x][y] = false;
                    }
                }
            }
        }
    }

    private boolean isSolidLayer(String n) {
        String s = n.toLowerCase(Locale.ROOT);
        return s.equals("wall vertical")
            || s.equals("wall horizontal")
            || s.trim().equals("walls details")
            || s.trim().equals("details wall/ doors");
    }

    private static boolean isStaticDoorFrameTile(int id) {
        return id == 78 || id == 79 || id == 80 || id == 83 || id == 84 || id == 87 || id == 88
            || id == 162 || id == 163 || id == 164 || id == 165;
    }

    private void loadPlayer() {
        playerFrames.put("down", splitStrip(getTex("player/walk_down.png"), 8));
        playerFrames.put("up", splitStrip(getTex("player/walk_up.png"), 7));
        playerFrames.put("left", splitStrip(getTex("player/walk_left.png"), 8));
        playerFrames.put("right", splitStrip(getTex("player/walk_right.png"), 9));
        playerFrames.put("swordLeft", splitStrip(getTex("player/sword_left.png"), 6));
        playerFrames.put("swordRight", splitStrip(getTex("player/sword_right.png"), 6));
    }

    private TextureRegion[] getEnemyStrip(String type, String state) {
        String key = type + "_" + state;
        if (enemyAnimCache.containsKey(key)) {
            return enemyAnimCache.get(key);
        }
        Array<TextureAtlas.AtlasRegion> found = enemyAtlas.findRegions(key);
        if (found == null || found.size == 0) {
            enemyAnimCache.put(key, null);
            return null;
        }
        TextureRegion[] regions = found.toArray(TextureRegion.class);
        enemyAnimCache.put(key, regions);
        return regions;
    }

    private boolean isSmallType(String type) {
        for (String k : SMALL_KEYS) {
            if (k.equals(type)) return true;
        }
        return false;
    }

    /** Each small creature has one picture sheet: row 1 = walk (4), row 2 = attack (3), row 3 = die (4); frames are 32x32. */
    private TextureRegion[][] smallAnimations(String type) {
        TextureRegion[][] cached = smallAnims.get(type);
        if (cached != null) return cached;
        Texture tex = getTex("enemies/small/" + type + ".png");
        int[] counts = {4, 3, 4};
        TextureRegion[][] out = new TextureRegion[3][];
        for (int row = 0; row < 3; row++) {
            out[row] = new TextureRegion[counts[row]];
            for (int i = 0; i < counts[row]; i++) {
                out[row][i] = new TextureRegion(tex, i * 32, row * 32, 32, 32);
            }
        }
        smallAnims.put(type, out);
        return out;
    }

    private void loadEnemyAnimations(Enemy e) {
        if (isSmallType(e.type)) {
            TextureRegion[][] a = smallAnimations(e.type);
            e.walkR = a[0];
            e.walkL = a[0];   // the faces look at you, so left = right (the draw code mirrors it)
            e.attackR = a[1];
            e.attackL = a[1];
            e.die = a[2];
            return;
        }
        e.walkR = getEnemyStrip(e.type, "walkR");
        e.walkL = getEnemyStrip(e.type, "walkL");
        e.attackR = getEnemyStrip(e.type, "attackR");
        e.attackL = getEnemyStrip(e.type, "attackL");
        e.die = getEnemyStrip(e.type, "die");
        if (e.walkL == null) e.walkL = e.walkR;
        if (e.attackL == null) e.attackL = e.attackR;
    }

    /** Starts (or restarts) the game: the player stands in the first room and only the Tiyanak boss is waiting. */
    private void beginLevel(int n) {
        level = n;
        tutorialBossDefeated = false;
        if (fireballs != null) fireballs.clear();
        enemies.clear();
        for (int i = 0; i < smallSpawned.length; i++) smallSpawned[i] = false;
        for (Door d : doors) {
            d.open = 0f;
            d.opening = false;
        }
        int startTileX = inTutorialMap ? TUTORIAL_PLAYER_START[0] : PLAYER_START[0];
        int startTileY = inTutorialMap ? TUTORIAL_PLAYER_START[1] : PLAYER_START[1];
        int[] playerStart = nearestWalkable(startTileX, startTileY);
        px = playerStart[0] * TILE + 8f;
        py = playerStart[1] * TILE + 8f;

        spawnBoss(level, false);
        stageBanner = 2.6f;
        gameOver = false;
        updateCamera(true);
    }

    /** Transitions out of the tutorial room into the main dungeon (map/map.json). */
    private void enterMainDungeon() {
        if (!inTutorialMap) return;
        inTutorialMap = false;
        tileAtlas = getTex("map/tiles.png");
        loadMap();
        beginLevel(tutorialBossDefeated ? 1 : 0);
        if (level == WITH_BOSS_STAGE) spawnStageSmalls(level);
    }

    /** Puts the boss of this stage in its room. withEffect = it fades in (used when the previous boss was beaten). */
    private void spawnBoss(int stage, boolean withEffect) {
        int bx = (inTutorialMap && stage == 0) ? TUTORIAL_BOSS_START[0] : BOSS_SPAWNS[stage][0];
        int by = (inTutorialMap && stage == 0) ? TUTORIAL_BOSS_START[1] : BOSS_SPAWNS[stage][1];
        int[] safe = nearestWalkable(bx, by, 7f);
        Enemy boss = new Enemy(KEYS[stage], safe[0] * TILE + 8f, safe[1] * TILE + 8f);
        boss.boss = true;
        boss.name = TYPES[stage];
        boss.maxHp = boss.hp = BOSS_HP[stage];
        boss.damage = BOSS_DAMAGE[stage];
        boss.size = BOSS_SIZE[stage];
        boss.reach = BOSS_REACH[stage];
        boss.speed = BOSS_SPEED[stage];
        loadEnemyAnimations(boss);
        if (withEffect) {
            boss.appearTime = 1.2f;
            AudioManager.getInstance().playEnemyAlert();
        }
        enemies.add(boss);
    }

    /** Wakes up one small creature at its spot (SMALL_SPAWNS[index]). */
    private void spawnSmall(int index) {
        int[] sp = SMALL_SPAWNS[index];
        smallSpawned[index] = true;
        int[] safe = nearestWalkable(sp[0], sp[1], 7f);
        String type = SMALL_KEYS[sp[2]];
        Enemy e = new Enemy(type, safe[0] * TILE + 8f, safe[1] * TILE + 8f);
        e.name = type;
        e.maxHp = e.hp = type.equals("berberoka") ? 55f : (type.equals("amalanhig") ? 46f : 38f);
        e.damage = 6f;
        e.size = 30f;
        e.speed = 1.25f;
        e.reach = 22f;
        e.appearTime = 0.5f;
        e.alerted = true;      // they go straight for the player
        e.alertTime = 0.4f;
        loadEnemyAnimations(e);
        enemies.add(e);
    }

    /** Wakes up all small creatures that belong to a boss room at once (the Manananggal's three). */
    private void spawnStageSmalls(int stage) {
        for (int i = 0; i < SMALL_SPAWNS.length; i++) {
            if (SMALL_SPAWNS[i][3] == stage && !smallSpawned[i]) spawnSmall(i);
        }
    }

    private boolean inDoor(float x, float y) {
        for (Door d : doors) {
            if (d.open < 0.96f && x + 6f > d.x && x - 6f < d.x + d.w && y + 3f > d.y && y - 5f < d.y + d.h) {
                return true;
            }
        }
        return false;
    }

    private boolean isWalkablePoint(float x, float y) {
        int tx = (int) Math.floor(x / TILE);
        int ty = (int) Math.floor(y / TILE);
        if (tx < 0 || ty < 0 || tx >= mapWidth || ty >= mapHeight) return false;
        if (!floor[tx][ty] || wall[tx][ty]) return false;
        return !inDoor(x, y);
    }

    private boolean canStand(float x, float y) {
        return canStand(x, y, 4.5f);
    }

    private boolean canStand(float x, float y, float r) {
        return isWalkablePoint(x - r, y - r)
            && isWalkablePoint(x + r, y - r)
            && isWalkablePoint(x - r, y + r)
            && isWalkablePoint(x + r, y + r);
    }

    private int[] nearestWalkable(int tx, int ty) {
        return nearestWalkable(tx, ty, 4.5f);
    }

    private int[] nearestWalkable(int tx, int ty, float radius) {
        int bestX = tx, bestY = ty;
        double best = Double.MAX_VALUE;
        int minX = Math.max(0, tx - 12);
        int maxX = Math.min(mapWidth - 1, tx + 12);
        int minY = Math.max(0, ty - 12);
        int maxY = Math.min(mapHeight - 1, ty + 12);
        for (int y = minY; y <= maxY; y++) {
            for (int x = minX; x <= maxX; x++) {
                float cx = x * TILE + 8f;
                float cy = y * TILE + 8f;
                if (canStand(cx, cy, radius)) {
                    double d = (x - tx) * (double) (x - tx) + (y - ty) * (double) (y - ty);
                    if (d < best) {
                        best = d;
                        bestX = x;
                        bestY = y;
                    }
                }
            }
        }
        return new int[]{bestX, bestY};
    }

    private void setZoom(float value) {
        zoom = Math.max(0.65f, Math.min(2.25f, value));
        updateCamera(false);
    }

    private void updateCamera(boolean snap) {
        float visibleW = worldViewport.getWorldWidth() / zoom;
        float visibleH = worldViewport.getWorldHeight() / zoom;
        float targetX = px - visibleW / 2f;
        float targetY = py - visibleH / 2f;
        targetX = Math.max(0f, Math.min(Math.max(0f, mapWidth * TILE - visibleW), targetX));
        targetY = Math.max(0f, Math.min(Math.max(0f, mapHeight * TILE - visibleH), targetY));
        if (snap) {
            cameraX = targetX;
            cameraY = targetY;
        } else {
            cameraX += (targetX - cameraX) * 0.22f;
            cameraY += (targetY - cameraY) * 0.22f;
        }
        worldCam.zoom = 1f / zoom;
        worldCam.position.set(cameraX + visibleW / 2f, worldHeight - (cameraY + visibleH / 2f), 0f);
        worldCam.update();
    }

    private float toWorldY(float topY, float h) {
        return worldHeight - topY - h;
    }

    private void updateGame(float dt) {
        if (gameOver || gameWon) {
            if (Gdx.input.isKeyJustPressed(Keys.ESCAPE)) {
                openPauseMenu();
                return;
            }
            if (Gdx.input.isKeyJustPressed(Keys.R)) {
                playerHp = 100f;
                playerMp = playerMaxMp;
                fireCooldown = 0f;
                playerLevel = 1;
                playerXp = 0;
                pesos = START_PESOS;
                levelUpTime = 0f;
                floatTexts.clear();
                fireballs.clear();
                gameWon = false;
                gameOver = false;
                gameOverSoundPlayed = false;
                victorySoundPlayed = false;
                lowHpSfxCooldown = 0f;
                AudioManager.getInstance().playMusic("audio/bgm_battle.wav", true, 0.65f);
                beginLevel(0);
            }
            return;
        }

        story.update(dt, inventory.isOpen(), px, py);
        pesos = story.state.coins;
        if (story.stats.level > playerLevel) {
            levelUpTime = 2.5f;
        }
        playerLevel = story.stats.level;
        playerXp = story.stats.xp;

        boolean inventoryWasOpen = inventory.isOpen();
        if (!story.blocksGame()) {
            inventory.update(hudViewport);  // I / tap the bag opens it; ESC closes it
        }
        if (Gdx.input.isKeyJustPressed(Keys.ESCAPE) && !inventoryWasOpen && !story.escapeUsed()) {
            openPauseMenu();
            return;
        }
        if (Gdx.input.isKeyJustPressed(Keys.EQUALS) || Gdx.input.isKeyJustPressed(Keys.PLUS)
            || Gdx.input.isKeyJustPressed(Keys.NUMPAD_ADD)) {
            setZoom(zoom * 1.12f);
        }
        if (Gdx.input.isKeyJustPressed(Keys.MINUS) || Gdx.input.isKeyJustPressed(Keys.NUMPAD_SUBTRACT)) {
            setZoom(zoom / 1.12f);
        }

        if (story.blocksGame() || inventory.isOpen()) { // pause gameplay while story UI or inventory panel is open
            buttons.pollSword();   // throw away taps made on the buttons meanwhile
            buttons.pollFire();
            return;
        }

        if (stageBanner > 0f) stageBanner = Math.max(0f, stageBanner - dt);
        if (levelUpTime > 0f) levelUpTime = Math.max(0f, levelUpTime - dt);
        for (int i = floatTexts.size() - 1; i >= 0; i--) {
            FloatText ft = floatTexts.get(i);
            ft.time += dt;
            if (ft.time > 1.4f) floatTexts.remove(i);
        }
        if (playerHurtTime > 0f) playerHurtTime = Math.max(0f, playerHurtTime - dt);
        if (lowHpSfxCooldown > 0f) lowHpSfxCooldown = Math.max(0f, lowHpSfxCooldown - dt);
        if (attackCooldown > 0f) attackCooldown = Math.max(0f, attackCooldown - dt);
        if (playerAttackTime > 0f) {
            playerAttackTime = Math.max(0f, playerAttackTime - dt);
            if (playerAttackTime <= 0f && swingPending) { // one full swing is enough for the sword practice
                swingPending = false;
                story.markAttacked();
            }
        }
        if (trapDamageCooldown > 0f) trapDamageCooldown = Math.max(0f, trapDamageCooldown - dt);

        DungeonBound.ControlScheme scheme = DungeonBound.getControlSchemePref();
        boolean up = false, down = false, left = false, right = false;
        if (scheme == DungeonBound.ControlScheme.WASD) {
            up = Gdx.input.isKeyPressed(Keys.W);
            down = Gdx.input.isKeyPressed(Keys.S);
            left = Gdx.input.isKeyPressed(Keys.A);
            right = Gdx.input.isKeyPressed(Keys.D);
        } else if (scheme == DungeonBound.ControlScheme.ARROWS) {
            up = Gdx.input.isKeyPressed(Keys.UP);
            down = Gdx.input.isKeyPressed(Keys.DOWN);
            left = Gdx.input.isKeyPressed(Keys.LEFT);
            right = Gdx.input.isKeyPressed(Keys.RIGHT);
        }

        float dx = (right ? 1f : 0f) - (left ? 1f : 0f);
        float dy = (down ? 1f : 0f) - (up ? 1f : 0f);
        if (scheme == DungeonBound.ControlScheme.TOUCH) {
            Vector2 stick = joystick.update(hudViewport);
            dx += stick.x;
            dy -= stick.y; // the joystick's y points up, the dungeon's y points down
        }
        float len = (float) Math.hypot(dx, dy);
        if (len > 0f) {
            story.markMoved();
            dx /= len;
            dy /= len;
            aimX = dx; // fireballs fly where the player last walked
            aimY = dy;
            if (Math.abs(dx) > Math.abs(dy)) {
                facing = dx < 0f ? 2 : 3;
            } else {
                facing = dy < 0f ? 0 : 1;
            }
            playerAnimTime += dt;
            // Footstep SFX every FOOTSTEP_INTERVAL seconds while moving
            footstepTimer -= dt;
            if (footstepTimer <= 0f) {
                AudioManager.getInstance().playFootstep();
                footstepTimer = FOOTSTEP_INTERVAL;
            }
        } else {
            footstepTimer = 0f; // reset so next step fires immediately
        }

        float speed = 2.35f * 60f * dt;
        if (canStand(px + dx * speed, py)) px += dx * speed;
        if (canStand(px, py + dy * speed)) py += dy * speed;

        int playerTileX = (int) Math.floor(px / TILE);
        int playerTileY = (int) Math.floor(py / TILE);
        long playerTileKey = (((long) playerTileY) << 32) | (playerTileX & 0xffffffffL);
        if (trapTiles.contains(playerTileKey) && trapDamageCooldown <= 0f) {
            trapDamageCooldown = 48f / 60f;
            hurtPlayer(8f);
        }

        boolean swordPressed = false;
        boolean firePressed = false;
        if (scheme == DungeonBound.ControlScheme.WASD) {
            swordPressed = Gdx.input.isKeyPressed(Keys.SPACE);
            firePressed = Gdx.input.isKeyJustPressed(Keys.F);
            buttons.pollSword();
            buttons.pollFire();
        } else if (scheme == DungeonBound.ControlScheme.ARROWS) {
            swordPressed = Gdx.input.isButtonJustPressed(com.badlogic.gdx.Input.Buttons.LEFT);
            firePressed = Gdx.input.isButtonJustPressed(com.badlogic.gdx.Input.Buttons.RIGHT) || Gdx.input.isKeyJustPressed(Keys.F);
            buttons.pollSword();
            buttons.pollFire();
        } else {
            swordPressed = buttons.pollSword();
            firePressed = buttons.pollFire();
        }

        if (swordPressed && attackCooldown <= 0f) {
            swingPending = true;
            attackCooldown = 28f / 60f;
            playerAttackTime = 0.42f;
            AudioManager.getInstance().playSwordSwing();
            for (Enemy e : enemies) {
                if (!e.dead && !e.dying && !e.isAppearing() && Math.hypot(e.x - px, e.y - py) < 57.0 + (e.boss ? 20.0 : 0.0)) {
                    damageEnemy(e, 42f);
                }
            }
        }

        // fireball: costs MP, then has a short cooldown
        if (fireCooldown > 0f) fireCooldown = Math.max(0f, fireCooldown - dt);
        playerMp = Math.min(playerMaxMp, playerMp + MP_REGEN * dt);
        if (firePressed && fireCooldown <= 0f && playerMp >= FIRE_MP_COST) {
            story.markFired();
            playerMp -= FIRE_MP_COST;
            fireCooldown = FIRE_COOLDOWN;
            fireballs.shoot(px, py, aimX, aimY);
        }
        fireballs.update(dt, fireWorld);

        // doors: press E, or tap the OPEN DOOR button that shows up when a closed door is near
        Door nearest = null;
        double best = DOOR_RANGE;
        for (Door d : doors) {
            // the tutorial exit door stays shut until the Tiyanak has been defeated
            if (inTutorialMap && d == tutorialExitDoor && !tutorialBossDefeated) continue;
            double dist = Math.hypot(d.x + d.w / 2f - px, d.y + d.h / 2f - py);
            if (dist < best && !d.opening && d.open < 1f) {
                best = dist;
                nearest = d;
            }
        }
        promptDoor = nearest;
        boolean openPressed = Gdx.input.isKeyJustPressed(Keys.E);
        if (nearest != null && Gdx.input.justTouched()) {
            Vector2 tap = hudViewport.unproject(touchTmp.set(Gdx.input.getX(), Gdx.input.getY()));
            if (doorButton.contains(tap.x, tap.y)) openPressed = true;
        }
        if (openPressed && nearest != null) {
            nearest.opening = true;
            if (nearest == tutorialConnectDoor) story.markDoorOpened();
            AudioManager.getInstance().playDoorOpen();
        }

        for (Door d : doors) {
            if (d.opening) {
                d.open = Math.min(1f, d.open + dt / 0.78f);
            }
        }

        // Stepping through the opened exit door at the top of the Tiyanak room enters the main dungeon
        if (inTutorialMap && tutorialExitDoor != null) {
            Door exitDoor = tutorialExitDoor;
            if (exitDoor.open >= 0.8f && px >= 12 * TILE && px <= 14 * TILE && py <= 3.9f * TILE) {
                enterMainDungeon();
                return;
            }
        }

        // small creatures wake up when the player comes near their spot (main dungeon only)
        if (!inTutorialMap) {
            for (int i = 0; i < SMALL_SPAWNS.length; i++) {
                if (smallSpawned[i] || SMALL_SPAWNS[i][3] == WITH_BOSS_STAGE) continue; // those come with their boss
                float sx = SMALL_SPAWNS[i][0] * TILE + 8f;
                float sy = SMALL_SPAWNS[i][1] * TILE + 8f;
                if (Math.hypot(px - sx, py - sy) < SMALL_TRIGGER) spawnSmall(i);
            }
        }

        float enemySpeed = 0.72f * 60f * dt;
        for (Enemy e : enemies) {
            if (e.dead) continue;
            e.animTime += dt;
            if (e.isAppearing()) {
                e.appear += dt;
                continue;
            }
            if (e.hitFlash > 0f) e.hitFlash = Math.max(0f, e.hitFlash - dt);
            if (e.attackCooldown > 0f) e.attackCooldown = Math.max(0f, e.attackCooldown - dt);

            if (e.dying) {
                e.deathTime += dt;
                int dieLen = e.die == null ? 0 : e.die.length;
                if (dieLen == 0 || e.deathTime > Math.max(0.65f, dieLen * 0.075f)) {
                    e.dead = true;
                }
                continue;
            }

            double dist = Math.hypot(px - e.x, py - e.y);
            if (!e.alerted && dist < (e.boss ? 215.0 : 190.0)) {
                e.alerted = true;
                e.alertTime = 2.0f;
                AudioManager.getInstance().playEnemyAlert();
            }
            if (e.alerted && e.alertTime > 0f) {
                e.alertTime = Math.max(0f, e.alertTime - dt);
                e.action = "walk";
                e.facingLeft = px < e.x;
            } else if (e.alerted && dist < (e.boss ? 320.0 : 230.0)) {
                e.facingLeft = px < e.x;
                double attackRange = e.reach;
                if (dist > attackRange) {
                    e.action = "walk";
                    float vx = (px - e.x) / (float) dist;
                    float vy = (py - e.y) / (float) dist;
                    float step = enemySpeed * e.speed;
                    float nx = e.x + vx * step;
                    float ny = e.y + vy * step;
                    if (canStand(nx, ny, 7f)) {
                        // Full diagonal move is clear
                        e.x = nx;
                        e.y = ny;
                    } else if (canStand(nx, e.y, 7f)) {
                        // Wall-slide: horizontal only
                        e.x = nx;
                    } else if (canStand(e.x, ny, 7f)) {
                        // Wall-slide: vertical only
                        e.y = ny;
                    }
                    // Safety: if enemy somehow drifted into a non-walkable tile, nudge back
                    if (!canStand(e.x, e.y, 6f)) {
                        int[] safe = nearestWalkable((int)(e.x / TILE), (int)(e.y / TILE), 7f);
                        e.x = safe[0] * TILE + 8f;
                        e.y = safe[1] * TILE + 8f;
                    }
                } else {
                    e.action = "attack";
                    if (e.attackCooldown <= 0f) {
                        e.attackCooldown = 58f / 60f;
                        hurtPlayer(e.damage);
                    }
                }
            } else {
                e.action = "walk";
            }
        }

        boolean bossDown = false;
        for (Enemy e : enemies) {
            if (e.dead && e.boss) bossDown = true;
        }
        enemies.removeIf(e -> e.dead);
        if (bossDown && !gameOver) {
            // reward: some HP back and full MP, then the next boss appears
            playerHp = Math.min(100f, playerHp + BOSS_HEAL);
            playerMp = playerMaxMp;
            if (inTutorialMap) {
                tutorialBossDefeated = true;
                AudioManager.getInstance().playLevelUp();
            } else if (level < TYPES.length - 1) {
                level++;
                AudioManager.getInstance().playLevelUp();
                spawnBoss(level, true);
                if (level == WITH_BOSS_STAGE) spawnStageSmalls(level);
                stageBanner = 2.8f;
            } else {
                gameWon = true;
                if (!victorySoundPlayed) {
                    AudioManager.getInstance().playVictory();
                    victorySoundPlayed = true;
                }
            }
        }

        updateCamera(false);
    }

    /** XP and pesos for defeating this enemy: small creatures 20, Tiyanak 50, Manananggal 70, Tikbalang 100, Kapre 120. */
    private int rewardFor(Enemy e) {
        if (!e.boss) return 20;
        switch (e.type) {
            case "tiyanak": return 50;
            case "manananggal": return 70;
            case "tikbalang": return 100;
            case "kapre": return 120;
            default: return 20;
        }
    }

    /** XP needed to go from this level to the next one. */
    private int xpToNext(int lvl) {
        return 50 + 50 * lvl;   // level 1 -> 2: 100, 2 -> 3: 150, 3 -> 4: 200 ...
    }

    private void giveReward(Enemy e) {
        int amount = rewardFor(e);
        story.state.coins += amount;
        pesos = story.state.coins;
        floatTexts.add(new FloatText(e.x, e.y - e.size * 0.9f, "+" + PlayerStats.XP_PER_KILL + " XP  +\u20B1" + amount));
    }

    private void hurtPlayer(float dmg) {
        playerHp = Math.max(0f, playerHp - dmg);
        playerHurtTime = 12f / 60f;
        AudioManager.getInstance().playPlayerHurt();
        if (playerHp <= 0f) {
            gameOver = true;
            if (!gameOverSoundPlayed) {
                AudioManager.getInstance().stopMusic();
                AudioManager.getInstance().playGameOver();
                gameOverSoundPlayed = true;
            }
        } else if (playerHp <= 30f && lowHpSfxCooldown <= 0f) {
            AudioManager.getInstance().playLowHp();
            lowHpSfxCooldown = 3.5f;
        }
    }

    /** Hurts an enemy (sword or fireball). When its HP is gone it starts dying. */
    private void damageEnemy(Enemy e, float damage) {
        e.hp -= damage;
        e.hitFlash = 7f / 60f;
        story.onEnemyHit();
        if (e.hp <= 0f && !e.dying) {
            e.dying = true;
            e.deathTime = 0f;
            e.action = "die";
            if (e.boss) WikiProgress.unlock(e.type);
            giveReward(e);
            story.onEnemyKilled(e.type);
            AudioManager.getInstance().playEnemyDie();
        } else {
            AudioManager.getInstance().playEnemyHit();
        }
    }

    private void openPauseMenu() {
        if (game instanceof DungeonBound) {
            DungeonBound db = (DungeonBound) game;
            db.setScreen(PauseMenuScreen.create(
                db,
                () -> db.setScreen(this, false),
                () -> { // "Items": back to the game with the inventory open
                    inventory.openPanel();
                    db.setScreen(this, false);
                },
                () -> db.setScreen(new WikiMenuScreen(db, 0, this::openPauseMenu)),
                () -> {
                    dispose();
                    db.setScreen(new StartMenuScreen(db));
                }
            ), false);
        } else {
            game.setScreen(new StartMenuScreen(game));
            dispose();
        }
    }

    private TextureRegion getTileRegion(int id) {
        TextureRegion r = tileRegions.get(id);
        if (r != null) return r;
        int sx = (id % 8) * TILE;
        int sy = (id / 8) * TILE;
        if (sx + TILE <= tileAtlas.getWidth() && sy + TILE <= tileAtlas.getHeight()) {
            r = new TextureRegion(tileAtlas, sx, sy, TILE, TILE);
            tileRegions.put(id, r);
            return r;
        }
        return null;
    }

    private TextureRegion getAnimFrame(TextureRegion[] frames, float time, float fps) {
        if (frames == null || frames.length == 0) return null;
        int idx = ((int) (time * fps)) % frames.length;
        return frames[idx];
    }

    private void drawRect(float x, float y, float w, float h, Color color) {
        batch.setColor(color);
        batch.draw(pixelTex, x, y, w, h);
        batch.setColor(Color.WHITE);
    }

    @Override
    public void show() {
        InputMultiplexer input = new InputMultiplexer();
        input.addProcessor(story.input());
        input.addProcessor(buttons); // sword / fireball buttons
        input.addProcessor(new InputAdapter() {
            @Override
            public boolean scrolled(float amountX, float amountY) {
                setZoom(zoom * (amountY < 0f ? 1.12f : 1f / 1.12f));
                return true;
            }
        });
        Gdx.input.setInputProcessor(input);
        if (DungeonBound.consumeTutorialReplay()) {
            story.replayTutorial();
        } else {
            story.startIntroOnce();
        }
        // Start battle BGM + ambience when entering GameScreen
        AudioManager.getInstance().playMusic("audio/bgm_battle.wav", true, 0.65f);
        AudioManager.getInstance().playAmbience("audio/amb_crickets.wav", true, 0.4f);
    }

    @Override
    public void render(float delta) {
        float dt = Math.min(delta, 1f / 30f);
        AudioManager.getInstance().update(dt);
        updateGame(dt);

        Gdx.gl.glClearColor(0f, 0f, 0f, 1f);
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT);

        // ---- World pass
        worldViewport.apply();
        batch.setProjectionMatrix(worldCam.combined);
        batch.begin();
        batch.setColor(Color.WHITE);

        for (Tile t : drawTiles) {
            TextureRegion r = getTileRegion(t.id);
            if (r != null) {
                batch.draw(r, t.x * TILE, toWorldY(t.y * TILE, TILE), TILE, TILE);
            }
        }

        int[] area = inTutorialMap ? TUTORIAL_AREA : AREAS[level];
        drawRect(area[0] * TILE, toWorldY((area[1] + area[3]) * TILE, 0f),
            area[2] * TILE, area[3] * TILE, new Color(230f / 255f, 180f / 255f, 80f / 255f, 18f / 255f));

        for (Door d : doors) {
            int idx = Math.min(doorFrames.length - 1, (int) (d.open * (doorFrames.length - 1) + 0.0001f));
            float dw = 56f;
            float dh = dw * (113f / 95f);
            float dx = d.x + TILE - dw / 2f;
            float dyTop = d.y - dh * (18f / 113f);
            batch.draw(doorFrames[idx], dx, toWorldY(dyTop, dh), dw, dh);
        }

        for (Enemy e : enemies) {
            if (e.dead) continue;
            boolean flip = e.facingLeft;
            TextureRegion[] anim;
            if (e.dying) anim = e.die;
            else if (e.action.equals("attack")) anim = flip ? e.attackL : e.attackR;
            else anim = flip ? e.walkL : e.walkR;

            TextureRegion im = getAnimFrame(anim, e.dying ? e.deathTime : e.animTime, e.dying ? 13f : 11f);
            float size = e.size;
            float fade = e.isAppearing() ? e.appear / e.appearTime : 1f; // fade-in while appearing
            float drawW = size;
            float drawH = size;
            if (im != null) {
                float ratio = (float) im.getRegionWidth() / Math.max(1, im.getRegionHeight());
                drawW = size * Math.max(0.7f, Math.min(1.35f, ratio));
            }
            if (e.hitFlash > 0f && !e.dying) {
                batch.setColor(1f, 0.7f, 0.7f, 1f);
            } else if (fade < 1f) {
                batch.setColor(1f, 1f, 1f, fade);
            }
            float dy = toWorldY(e.y - drawH + 7f, drawH) - (1f - fade) * 10f; // rises up while appearing
            if (im != null) {
                boolean mirror = flip && (anim == e.walkR || anim == e.attackR);
                float dx = e.x - drawW / 2f;
                if (mirror) {
                    batch.draw(im, dx + drawW, dy, -drawW, drawH);
                } else {
                    batch.draw(im, dx, dy, drawW, drawH);
                }
            }
            batch.setColor(Color.WHITE);

            if (!e.dying && !e.isAppearing()) {
                float barW = e.size * (e.boss ? 0.55f : 0.9f);
                float barX = e.x - barW / 2f;
                float barY = dy + drawH + 2f;
                drawRect(barX, barY, barW, 5f, new Color(25f / 255f, 15f / 255f, 15f / 255f, 1f));
                drawRect(barX, barY, barW * Math.max(0f, e.hp / e.maxHp), 5f,
                    new Color(190f / 255f, 45f / 255f, 38f / 255f, 1f));
                if (e.alerted && e.alertTime > 0f) {
                    smallFont.setColor(new Color(1f, 220f / 255f, 90f / 255f, 1f));
                    smallFont.draw(batch, "!", e.x - 2f, dy + drawH + 17f);
                }
            }
        }

        TextureRegion[] pAnim = playerAttackTime > 0f
            ? playerFrames.get(facing == 2 ? "swordLeft" : "swordRight")
            : playerFrames.get(facing == 0 ? "up" : facing == 1 ? "down" : facing == 2 ? "left" : "right");
        float pTime = playerAttackTime > 0f ? Math.max(0f, 0.42f - playerAttackTime) : playerAnimTime;
        float pFps = playerAttackTime > 0f ? 14f : 10f;
        TextureRegion pFrame = getAnimFrame(pAnim, pTime, pFps);
        story.renderWorldBehindPlayer(batch, worldHeight, px, py);
        if (pFrame != null) {
            float pw = playerAttackTime > 0f ? 50f : (facing == 1 ? 38f : 34f);
            float ph = playerAttackTime > 0f ? 50f : (facing == 1 ? 54f : 46f);
            if (playerHurtTime > 0f) batch.setColor(1f, 0.55f, 0.55f, 1f);
            batch.draw(pFrame, px - pw / 2f, toWorldY(py - ph + 7f, ph), pw, ph);
            batch.setColor(Color.WHITE);
        }

        for (FloatText ft : floatTexts) {
            float a = Math.max(0f, 1f - ft.time / 1.4f);
            HudStyle.setPx(uiFont, 12f);
            HudStyle.drawCentered(batch, uiFont, ft.text, ft.x, worldHeight - ft.y + ft.time * 22f,
                new Color(1f, 0.86f, 0.40f, a));
        }

        fireballs.render(batch, worldHeight);

        TextureRegion[] downFrames = playerFrames.get("down");
        TextureRegion flashFrame = pFrame != null ? pFrame
            : (downFrames != null && downFrames.length > 0 ? downFrames[0] : null);
        story.renderWorld(batch, worldHeight, flashFrame, smallFont, px, py, level);

        batch.end();

        // ---- HUD pass
        hudViewport.apply();
        batch.setProjectionMatrix(hudCam.combined);
        shape.setProjectionMatrix(hudCam.combined);
        float hw = hudViewport.getWorldWidth();
        float hh = hudViewport.getWorldHeight();

        batch.begin();
        drawInfoPanel();   // level / enemies / controls: bottom, next to the joystick
        batch.end();

        if (DungeonBound.getControlSchemePref() == DungeonBound.ControlScheme.TOUCH) {
            joystick.render(shape);                                              // bottom left
            buttons.render(shape, batch, attackCooldown > 0f, fireCooldown / FIRE_COOLDOWN); // bottom right
        }
        playerHud.render(shape, batch, portrait, Math.round(playerHp), 100,
            Math.round(playerMp), Math.round(playerMaxMp), story.state.coins,
            story.stats.level, story.stats.xp, story.stats.xpToNext());      // upper left
        inventory.render(shape, batch, hw, hh);                              // bag icon below the profile
        story.renderHud(shape, batch, uiFont);

        batch.begin();
        drawOverlays();    // level banner, game over / win screen
        batch.end();

        story.renderStage();
    }

    /** The text that used to fill the upper-left corner. Now it sits at the bottom, level with the joystick. */
    private void drawInfoPanel() {
        float jr = joystick.getRadius();
        float panelW = 340f;
        float panelH = 108f;
        float panelX = joystick.getCenterX() + jr + 18f;      // right of the joystick
        float panelY = joystick.getCenterY() - panelH / 2f;   // same height as the joystick
        float top = panelY + panelH;

        drawRect(panelX, panelY, panelW, panelH, new Color(12f / 255f, 10f / 255f, 12f / 255f, 200f / 255f));

        hudFont.setColor(new Color(1f, 225f / 255f, 180f / 255f, 1f));
        hudFont.draw(batch, "MGA NILALANG  •  BOSS " + (level + 1) + " / 4  •  " + TYPES[level], panelX + 12f, top - 10f);

        hudFont.setColor(Color.WHITE);
        hudFont.draw(batch, "Enemies: " + enemies.size(), panelX + 12f, top - 32f);

        hudFont.setColor(new Color(230f / 255f, 205f / 255f, 150f / 255f, 1f));
        hudFont.draw(batch, "Small creatures wake up when you get close", panelX + 12f, top - 54f);

        smallFont.setColor(new Color(245f / 255f, 235f / 255f, 215f / 255f, 1f));
        DungeonBound.ControlScheme scheme = DungeonBound.getControlSchemePref();
        String ctrlLine = scheme == DungeonBound.ControlScheme.WASD
                ? "WASD: Move   SPACE: Attack   F: Fireball   E: Door"
                : scheme == DungeonBound.ControlScheme.ARROWS
                ? "Arrows: Move   L-Click: Attack   R-Click/F: Fireball   E: Door"
                : "Joystick: Move   Sword/Fire Buttons   Tap: Door";
        smallFont.draw(batch, ctrlLine, panelX + 12f, top - 78f);
        smallFont.draw(batch, "I: Items   Wheel / +/-: Zoom   ESC: Pause", panelX + 12f, top - 94f);
    }

    private void drawOverlays() {
        float hh = hudViewport.getWorldHeight();
        float hw = hudViewport.getWorldWidth();

        if (promptDoor != null && !inventory.isOpen() && !gameOver && !gameWon) {
            drawRect(doorButton.x - 2f, doorButton.y - 2f, doorButton.width + 4f, doorButton.height + 4f,
                new Color(0.98f, 0.78f, 0.25f, 1f));
            drawRect(doorButton.x, doorButton.y, doorButton.width, doorButton.height, new Color(0.25f, 0.16f, 0.12f, 1f));
            String label = "OPEN DOOR  (E)";
            hudFont.setColor(new Color(1f, 0.89f, 0.63f, 1f));
            layout.setText(hudFont, label);
            hudFont.draw(batch, label, doorButton.x + (doorButton.width - layout.width) / 2f,
                doorButton.y + (doorButton.height + layout.height) / 2f);
        }

        // boss health bar (top centre) once the boss is awake or close
        for (Enemy e : enemies) {
            if (!e.boss || e.dead || e.isAppearing()) continue;
            if (!e.alerted && Math.hypot(px - e.x, py - e.y) > 330.0) continue;
            float bw = 380f;
            float bx = (hw - bw) / 2f;
            float by = hh - 44f;
            drawRect(bx - 3f, by - 3f, bw + 6f, 20f, new Color(0f, 0f, 0f, 200f / 255f));
            drawRect(bx, by, bw * Math.max(0f, e.hp / e.maxHp), 14f, new Color(190f / 255f, 45f / 255f, 38f / 255f, 1f));
            String bossName = e.name.toUpperCase(Locale.ROOT);
            hudFont.setColor(new Color(1f, 222f / 255f, 160f / 255f, 1f));
            layout.setText(hudFont, bossName);
            hudFont.draw(batch, bossName, (hw - layout.width) / 2f, hh - 10f);
        }

        if (stageBanner > 0f) {
            drawRect(hw / 2f - 170f, hh - 118f, 340f, 56f, new Color(0f, 0f, 0f, 175f / 255f));
            String bMsg = "BOSS " + (level + 1) + " — " + TYPES[level].toUpperCase(Locale.ROOT);
            bannerFont.setColor(new Color(1f, 222f / 255f, 160f / 255f, 1f));
            layout.setText(bannerFont, bMsg);
            bannerFont.draw(batch, bMsg, (hw - layout.width) / 2f, hh - 78f);
        }

        if (levelUpTime > 0f) {
            drawRect(hw / 2f - 150f, hh - 176f, 300f, 46f, new Color(0f, 0f, 0f, 175f / 255f));
            String up = "LEVEL UP!  Lv " + playerLevel;
            bannerFont.setColor(new Color(0.78f, 0.62f, 1f, 1f));
            layout.setText(bannerFont, up);
            bannerFont.draw(batch, up, (hw - layout.width) / 2f, hh - 140f);
        }

        if (gameOver || gameWon) {
            drawRect(0f, 0f, hw, hh, new Color(0f, 0f, 0f, 210f / 255f));
            String msg = gameWon ? "DUNGEON CLEARED" : "YOU HAVE FALLEN";
            titleFont.setColor(Color.WHITE);
            layout.setText(titleFont, msg);
            titleFont.draw(batch, msg, (hw - layout.width) / 2f, hh / 2f + 40f);

            String sub = gameWon
                ? "You defeated all four bosses. Press R to play again."
                : "Press R to restart from the first boss.";
            hudFont.setColor(Color.WHITE);
            layout.setText(hudFont, sub);
            hudFont.draw(batch, sub, (hw - layout.width) / 2f, hh / 2f - 10f);
        }
    }

    @Override
    public void resize(int w, int h) {
        worldViewport.update(w, h, false);
        hudViewport.update(w, h, true);
        float hw = hudViewport.getWorldWidth();
        float hh = hudViewport.getWorldHeight();
        joystick.layout(hh);                                        // bottom left
        // "OPEN DOOR" button: just above the info panel (which is 108 high and centred on the joystick)
        doorButton.set(joystick.getCenterX() + joystick.getRadius() + 18f, joystick.getCenterY() + 54f + 10f, 190f, 40f);
        buttons.layout(hw, hh);                                     // bottom right
        playerHud.layout(hw, hh);                                   // upper left
        inventory.layout(hw, hh, playerHud.getProfileRect());       // icon right below the profile
        story.layout(hw, hh, inventory.getIconRect());
        updateCamera(true);
    }

    @Override public void pause() {}
    @Override public void resume() {}

    @Override
    public void hide() {
        Gdx.input.setInputProcessor(null);
    }

    @Override
    public void dispose() {
        if (disposed) return;
        disposed = true;
        batch.dispose();
        shape.dispose();
        story.dispose();
        inventory.dispose();
        buttons.dispose();
        fireballs.dispose();
        uiFont.dispose();
        pixelTex.dispose();
        hudFont.dispose();
        smallFont.dispose();
        bannerFont.dispose();
        titleFont.dispose();
        for (Texture t : ownedTextures) {
            t.dispose();
        }
        ownedTextures.clear();
        if (ownedEnemyAtlas != null) {
            ownedEnemyAtlas.dispose();
            ownedEnemyAtlas = null;
        }
        if (assets != null) {
            assets.dispose();
        }
    }
}
