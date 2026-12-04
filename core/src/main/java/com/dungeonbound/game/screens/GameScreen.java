package com.dungeonbound.game.screens;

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
import com.badlogic.gdx.graphics.TextureData;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.GlyphLayout;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureAtlas;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.graphics.g2d.freetype.FreeTypeFontGenerator;
import com.badlogic.gdx.graphics.g2d.freetype.FreeTypeFontGenerator.FreeTypeFontParameter;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.math.Interpolation;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Rectangle;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.Json;
import com.dungeonbound.game.database.DatabaseManager;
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
import com.dungeonbound.game.ui.ActionButtons;
import com.dungeonbound.game.audio.AudioManager;
import com.dungeonbound.game.entities.BossType;
import com.dungeonbound.game.ui.CardUnlockModal;
import com.dungeonbound.game.world.DoorwayAssist;
import com.dungeonbound.game.world.DungeonMap;
import com.dungeonbound.game.world.StageConfig;
import com.dungeonbound.game.DungeonBound;
import com.dungeonbound.game.entities.Fireballs;
import com.dungeonbound.game.ui.HudStyle;
import com.dungeonbound.game.ui.InfoPanel;
import com.dungeonbound.game.ui.Inventory;
import com.dungeonbound.game.ui.Joystick;
import com.dungeonbound.game.ui.LevelUpWindow;
import com.dungeonbound.game.entities.Player;
import com.dungeonbound.game.ui.PlayerHud;
import com.dungeonbound.game.story.QuestState;
import com.dungeonbound.game.ai.SmallEnemyBrain;
import com.dungeonbound.game.entities.ArgonSprites;
import com.dungeonbound.game.entities.BossBolts;
import com.dungeonbound.game.entities.DarkOrb;
import com.dungeonbound.game.story.Lang;
import com.dungeonbound.game.ui.EndingCard;
import com.dungeonbound.game.world.BossArena;
import com.dungeonbound.game.story.StoryDirector;
import com.dungeonbound.game.story.TutorialManager;
import com.dungeonbound.game.story.WikiProgress;

/**
 * Mga Nilalang — five-stage Filipino folklore dungeon gameplay screen.
 * Ported to libGDX using map.json, tile atlas, player strips, and enemy PNG atlases.
 */
public class GameScreen implements Screen {

    /** Serializable account progress. Kept separate from transient combat/animation state. */
    public static class GameSaveData {
        public int dungeonStage, playerLevel, xp, maxHp, attack, magicAttack, coins, enemiesDefeated;
        public float hp, mp, playerX, playerY;
        public boolean tutorialMap, named, questReceived, questSeen, rewardClaimed, scrollGiven;
        public boolean followedGuide, exploredDungeon, firstEncounterReady, journeyStarted, journeyArea, journeyContinue;
        public boolean merchantStarted, merchantBought, merchantKills, merchantClaimed;
        public int merchantKillStart;
        public boolean hunterStarted, hunterKills, hunterBoss, hunterClaimed;
        public int hunterKillStart;
        public String playerName = "Bayani", difficulty = "Intermediate";
        public String[] itemNames;
        public int[] itemCounts;
    }

    private static final int TILE = 16;
    private static final float VIEW_W = 960f;
    private static final float VIEW_H = 640f;


    private static class Door {
        final float x, y, w, h;
        float open = 0f;
        boolean opening = false;
        float opacity = 1.0f;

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
        float homeX, homeY;      // spawn spot; bosses walk back here so they don't camp a bridge
        SmallEnemyBrain brain;   // only roaming small creatures have one (it decides how they move)
        boolean warn = false;    // shows the "!" while a dasher winds up for its lunge
        // ---- Final boss (Argon): 4-direction art, ranged volleys, enrage, and a fall-and-vanish ending ----
        boolean finalBoss = false;
        int dir = 1;                 // 0 up, 1 down, 2 left, 3 right
        boolean downed = false;      // lying on the ground: stays on screen while the ending speech plays
        boolean enraged = false;     // phase 2 (half HP)
        float specialTimer = 2.5f;   // counts down to the next volley
        float castTime = 0f;         // > 0 while it stands still casting
        int volleyCount = 0;
        boolean vanishing = false;   // fading away after the speech
        float vanish = 0f;           // 0..1
        float stuckTime = 0f;    // how long a roamer has been making almost no progress (for de-aggro)
        // Boss idle roam around home while not yet alerted
        float roamTx = x, roamTy = y;
        float roamWait = 0f;

        Enemy(String type, float x, float y) {
            this.type = type;
            this.x = x;
            this.y = y;
            this.homeX = x;
            this.homeY = y;
            this.roamTx = x;
            this.roamTy = y;
            this.maxHp = this.hp = 85f;
        }

        /** True while the enemy is still fading in. It cannot hurt anyone or be hurt yet. */
        boolean isAppearing() {
            return appear < appearTime;
        }

        /** Applies one hit. Returns true only on the blow that starts the death animation. */
        boolean takeDamage(float dmg) {
            if (dead || dying || isAppearing() || (finalBoss && !alerted)) return false;   // Argon is untouchable until the speech ends
            hp = Math.max(0f, hp - dmg);
            hitFlash = 7f / 60f;
            if (hp <= 0f) {
                dying = true;
                deathTime = 0f;
                action = "die";
                return true;
            }
            return false;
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

    private final DungeonMap dungeonMap = new DungeonMap();
    private int mapWidth, mapHeight;
    private TextureAtlas enemyAtlas;
    private TextureAtlas ownedEnemyAtlas;
    private float worldHeight;
    private float trapDamageCooldown = 0f;

    private TextureRegion[] doorFrames;
    private final List<Door> doors = new ArrayList<>();
    private final List<Enemy> enemies = new ArrayList<>();
    private final Map<String, TextureRegion[][]> smallAnims = new HashMap<>(); // type -> {walk, attack, die}
    private final boolean[] smallSpawned = new boolean[StageConfig.SMALL_SPAWNS.length];
    private final Map<String, TextureRegion[]> playerFrames = new HashMap<>();
    /** Equipped-weapon swing overlays: key = "itak_left", "itak_right", ... */
    private final Map<String, TextureRegion[]> weaponFrames = new HashMap<>();
    /** Per-weapon frame durations in seconds (from assets/player/weapons/timing.txt). */
    private final Map<String, float[]> weaponFrameSecs = new HashMap<>();
    /** Per-weapon total attack length in seconds (sum of frame durations). */
    private final Map<String, Float> weaponAttackSecs = new HashMap<>();
    private final Map<String, TextureRegion[]> enemyAnimCache = new HashMap<>();
    private final Random random = new Random(412);

    private float px, py, playerAnimTime, playerAttackTime;
    /** Total length of the current swing (so elapsed = playerAttackDuration - playerAttackTime). */
    private float playerAttackDuration = 0.42f;
    private float playerIdleTime;          // seconds since the feet last actually moved
    private boolean playerMoving;          // true when the last update displaced the player
    private int facing = 3; // 0 up, 1 down, 2 left, 3 right
    private TextureRegion drawnPlayerFrame;
    private float drawnPlayerW = 34f, drawnPlayerH = 46f;

    // ---- consumable eat/drink animation (258x180 strips under items/consumables/) ----
    private final Map<String, TextureRegion[]> consumeFrames = new HashMap<>();
    private final Map<String, float[]> consumeFrameSecs = new HashMap<>();
    private final Map<String, Float> consumeTotalSecs = new HashMap<>();
    private float consumeAnimTime = 0f;   // countdown; > 0 while playing
    private float consumeAnimDuration = 0f;
    private String consumeAnimKey = null; // e.g. "balot", "potion_red"
    private final List<int[]> depthOrder = new ArrayList<>();

    /** Planted frames (index in each walk strip) + keys, used when the character stands still. */
    private static final int[] IDLE_FRAME = {1, 1, 1, 1};                 // up, down, left, right (feet together)
    private static final String[] WALK_KEY = {"up", "down", "left", "right"};
    private static final int BASE_HP = 100;       // starting stats; the level-up window raises them
    private static final int BASE_ATK = 42;        // sword damage
    private static final int BASE_MATK = 30;       // fireball damage
    private float playerHp = BASE_HP;
    private int playerMaxHp = BASE_HP;
    private int playerAtk = BASE_ATK;
    private int playerMatk = BASE_MATK;
    private int level = 0;
    private boolean inTutorialMap = true;
    /** Story reveal: lids open over the live game world (intro dialogue / tutorial room). */
    private float storyEyeOpen = 0f;           // 0 = closed black, 1 = fully open
    private static final float STORY_EYE_TIME = 3.6f; // longer so multi-blink is visible
    private boolean storyEyeDone = false;
    private boolean tutorialBossDefeated = false;

    // ---- Final battle: portal in the Tikbalang chamber -> Boss_Map arena -> dark orb -> Argon -> ending ----
    private enum FinalPhase { NONE, ORB, SPAWNING, INTRO, FIGHT, OUTRO, FADING, ENDING }
    private static final float ARGON_SCALE = 0.46f;   // Argon's art is large; this makes him about twice the player's height
    private FinalPhase finalPhase = FinalPhase.NONE;
    private boolean inBossArena = false;
    private float finalPortalOpen = 0f, finalPortalX, finalPortalY;   // portal: open amount 0..1, top-down map coords
    private boolean finalPortalArmed = false;         // true once the player stepped away from it (no accidental entry)
    private boolean finalTransition = false;          // fading through the portal: the world waits
    private float fade = 0f, fadeTarget = 0f, fadeSpeed = 1.8f;      // black overlay
    private Runnable fadeDone = null;
    private float flashAlpha = 0f;                    // white flash when the orb shatters
    private float endingDelay = 0f;
    private String bannerText = null;                 // replaces the "BOSS n - NAME" banner when set
    private DarkOrb orb;
    private final BossBolts bolts = new BossBolts();
    private ArgonSprites argon;
    private Texture arenaAtlas;                       // boss_tiles.png, loaded once (the arena can be retried)
    private final EndingCard endingCard = new EndingCard();
    private Enemy finalBossRef;
    private boolean finalEnded = false;               // the ending card is showing
    /**
     * The tutorial map is two rooms stacked vertically: the Tiyanak room on top (rows 0..21) and the
     * starting room below it. TUTORIAL_ROOM_SHIFT is how many rows the starting room was pushed down.
     * The starting room's top door (connect door) opens into the Tiyanak room; the portal at the top of the
     * Tiyanak room leads to the main dungeon once the Tiyanak is defeated and Norsh has said goodbye.
     */
    private static final int TUTORIAL_ROOM_SHIFT = 19;
    private static final int[] TUTORIAL_PLAYER_START = {13, 15 + TUTORIAL_ROOM_SHIFT};  // starting room
    private static final int[] TUTORIAL_BOSS_START = {13, 10};                           // Tiyanak room
    private static final int[] TUTORIAL_AREA = {4, 4, 19, 17};                           // Tiyanak room (gold tint)
    private Door tutorialConnectDoor = null;   // starting room -> Tiyanak room
    // The way out of the tutorial is a portal at the top of the Tiyanak room. It opens after Norsh's goodbye.
    private float portalOpen = 0f, portalAnim = 0f;
    private static final float PORTAL_X = 13f * 16f, PORTAL_Y = 6f * 16f + 8f;   // top-down map coordinates
    private boolean swingPending = false;      // a sword swing is in progress (counted for the tutorial when it ends)
    private float cameraX, cameraY, zoom = 1.0f;
    private float playerHurtTime = 0f;
    private float attackCooldown = 0f;
    private float stageBanner = 2.0f;
    private boolean gameWon = false;
    private boolean gameOver = false;
    private boolean disposed = false;
    private float progressSaveTimer = 0f;
    private boolean progressSaveRunning = false;
    private GameSaveData loadedProgress;
    // ---- Audio state ----
    private float footstepTimer = 0f;
    private static final float FOOTSTEP_INTERVAL = 0.3f;
    private boolean gameOverSoundPlayed = false;
    private boolean victorySoundPlayed = false;
    private float lowHpSfxCooldown = 0f;

    // ---- touch controls, profile HUD, inventory, fireballs ----
    private static final float FIRE_COOLDOWN = 0.7f;  // seconds between fireballs
    private static final float FIRE_MP_COST = 10f;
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
    // Pesos live in story.state.coins (the quest reward and the shop use the same wallet; it starts at 0)
    private static final int START_PESOS = 0;
    private int pesos = START_PESOS;            // money, shown as the peso sign in the HUD
    private float fireCooldown = 0f;
   

    // ---- XP and level (rewards for defeating enemies) ----
    // Level and XP live in story.stats (same 100 / 150 / 200 ... curve; quest rewards add XP there too)
    private int knownLevel = 1;                                      // last level seen in story.stats, to open the LEVEL UP! window
    private static final float DOOR_RANGE = 80f;                    // how close you must be to open a door
    private final Rectangle doorButton = new Rectangle();           // on-screen "OPEN DOOR" button
    private final Vector2 touchTmp = new Vector2();
    private Door promptDoor = null;                                 // closed door near the player (null = none)
    private LevelUpWindow levelUpWindow;                             // pick a stat every time the player levels up
    private final InfoPanel infoPanel = new InfoPanel();            // top-right info panel (boss portrait, stats, remaining count)
    private final CardUnlockModal cardUnlockModal = new CardUnlockModal(); // creature card unlock visual modal
    private float levelUpDelay = 0f;                                 // brief star burst flourish before opening 3 cards
    private StoryDirector story;                                     // Chapter 1 story flow: Norsh's dialogue, quest, scroll, Leo's shop
    private TutorialManager tutorial;                                // "learn by doing" key prompts, shown after the intro dialogue
    private int pendingLevelUps = 0;                                 // level-ups that still wait for a choice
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
    private static final float PLAYER_BODY_R = 9.0f;
    private static final float SMALL_BODY_R = 12.0f;
    private static final float GUIDE_BODY_R = 11.0f;
    private static final float ENEMY_WALL_R = 5.5f;
    private final DoorwayAssist.Floor standCheck = this::canStand;   // lets fireballs check walls
    private final DoorwayAssist.Floor playerStandCheck = this::canPlayerStandAt;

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
                    damageEnemy(e, playerMatk);
                    return true;
                }
            }
            return false;
        }
    };

    /** Tells the dark bolts about walls and the player. */
    private final BossBolts.World boltWorld = new BossBolts.World() {
        @Override
        public boolean isBlocked(float x, float y) {
            return !dungeonMap.isWalkablePixel(x, y + 20f);   // bolts fly at chest height; test the floor below them
        }

        @Override
        public boolean touchesPlayer(float x, float y, float radius) {
            return Math.hypot(px - x, (py - 8f) - y) < PLAYER_BODY_R + radius;
        }

        @Override
        public void damagePlayer(float damage) {
            hurtPlayer(damage);
        }
    };
    private final DarkOrb.Shooter orbShooter = this::orbShoot;

    public GameScreen(Game game, AssetManager assets) {
        this.game = game;
        this.assets = assets;
        init();
    }

    public GameScreen(Game game) {
        this(game, null);
    }

    private void init() {
        // Load this account's saved data before choosing which map/stage to construct.
        try {
            String savedJson = DatabaseManager.loadPlayerProgress();
            if (savedJson != null && !savedJson.trim().isEmpty()) {
                loadedProgress = new Json().fromJson(GameSaveData.class, savedJson);
            }

            // Keep tutorial completion separately from the autosaved game snapshot.
            // An older background autosave must never send a completed account back
            // into the tutorial by writing tutorialMap=true over newer progress.
            boolean tutorialCompleted = DatabaseManager.isTutorialCompleted();
            if (loadedProgress != null) {
                inTutorialMap = loadedProgress.tutorialMap && !tutorialCompleted;
                if (!loadedProgress.tutorialMap) {
                    DatabaseManager.markTutorialCompleted();
                }
            } else {
                inTutorialMap = !tutorialCompleted;
            }
        } catch (Exception e) {
            Gdx.app.error("GameScreen", "Could not read saved progress; starting a fresh session.", e);
            loadedProgress = null;
        }

        Pixmap pm = new Pixmap(1, 1, Pixmap.Format.RGBA8888);
        pm.setColor(Color.WHITE);
        pm.fill();
        pixelTex = new Texture(pm);
        pm.dispose();

        hudFont = createFont(15);
        smallFont = createFont(12);
        bannerFont = createFont(28);
        titleFont = createFont(40);

        doorFrames = splitStrip(getTex("map/DoorAnimation.png"), 9);
        if (assets != null && assets.isLoaded("enemies/enemies.atlas", TextureAtlas.class)) {
            enemyAtlas = assets.get("enemies/enemies.atlas", TextureAtlas.class);
        } else {
            ownedEnemyAtlas = new TextureAtlas(Gdx.files.internal("enemies/enemies.atlas"));
            enemyAtlas = ownedEnemyAtlas;
        }

        loadMap();
        loadPlayer();
        beginLevel(loadedProgress != null ? Math.max(0, Math.min(loadedProgress.dungeonStage, StageConfig.AREAS.length - 1)) : 0);

        uiFont = HudStyle.createFont();
        playerHud = new PlayerHud(uiFont);
        levelUpWindow = new LevelUpWindow(uiFont);
        inventory = new Inventory(uiFont);
        inventory.setItemListener(new Inventory.ItemListener() {
            @Override public void onConsume(String itemName, int healHp, int healMp) {
                if (healHp > 0) {
                    playerHp = Math.min(playerMaxHp, playerHp + healHp);
                    floatTexts.add(new FloatText(px, py - 20f, "+" + healHp + " HP"));
                }
                if (healMp > 0) {
                    playerMp = Math.min(playerMaxMp, playerMp + healMp);
                    floatTexts.add(new FloatText(px, py - 32f, "+" + healMp + " MP"));
                }
                startConsumeAnim(itemName);
            }
            @Override public void onEquip(String itemName, int atkBonus) {
                playerAtk = getBaseAtk() + atkBonus;
                floatTexts.add(new FloatText(px, py - 20f, itemName + " +" + atkBonus + " ATK"));
            }
            @Override public void onUnequip(String itemName) {
                playerAtk = getBaseAtk();
                floatTexts.add(new FloatText(px, py - 20f, "Unequipped"));
            }
        });
        story = new StoryDirector(hudViewport, batch, inventory);
        story.setCardUnlockHandler(
            () -> cardUnlockModal.open("tiyanak"),
            () -> !cardUnlockModal.isOpen()
        );
        story.setDifficultyHandler(this::applyDifficulty);
        tutorial = new TutorialManager();
        int startTileX = inTutorialMap ? TUTORIAL_PLAYER_START[0] : StageConfig.PLAYER_START[0];
        int startTileY = inTutorialMap ? TUTORIAL_PLAYER_START[1] : StageConfig.PLAYER_START[1];
        int[] guideStart = nearestWalkable(startTileX + 2, startTileY);
        story.setGuide(guideStart[0] * TILE + 8f, guideStart[1] * TILE + 8f);
        if (inTutorialMap) {
            // Norsh leads the player to a spot just below the Tiyanak room's door (far enough not to wake the Tiyanak)
            int[] goal = nearestWalkable(13, 2 + TUTORIAL_ROOM_SHIFT + 6);
            story.setGuideGoal(goal[0] * TILE + 8f, goal[1] * TILE + 8f);
            // ...and first walks a lap round the starting room (the player follows him); tile coordinates of the room
            int[][] lap = {{19, 11}, {19, 19}, {7, 19}, {7, 11}};
            float[][] tour = new float[lap.length][];
            for (int i = 0; i < lap.length; i++) {
                int[] t = nearestWalkable(lap[i][0], lap[i][1] + TUTORIAL_ROOM_SHIFT);
                tour[i] = new float[]{t[0] * TILE + 8f, t[1] * TILE + 8f};
            }
            story.setGuideTour(tour);
        }
        if (loadedProgress != null) applySavedProgress(loadedProgress);
        buttons = new ActionButtons(hudViewport);
        fireballs = new Fireballs();
        portrait = new TextureRegion(playerFrames.get("downDetail")[0], 22, 28, 56, 56); // head and shoulders
    }

    private BitmapFont createFont(int size) {
        FreeTypeFontGenerator gen = new FreeTypeFontGenerator(Gdx.files.internal("fonts/font_body.ttf"));
        FreeTypeFontParameter p = new FreeTypeFontParameter();
        p.size = size;
        p.minFilter = Texture.TextureFilter.Linear;
        p.magFilter = Texture.TextureFilter.Linear;
        // Include space, peso, and common punctuation so banners/menus never show tofu boxes.
        p.characters = FreeTypeFontGenerator.DEFAULT_CHARS + " \u20B1—–…•·₱";
        BitmapFont f = gen.generateFont(p);
        // Some TTF builds give space a zero advance; force a readable gap.
        if (f.getData().spaceXadvance < 2f) {
            f.getData().spaceXadvance = Math.max(size * 0.35f, 4f);
        }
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
        doors.clear();
        tutorialConnectDoor = null;

        Texture atlas = getTex(inTutorialMap ? "map/tutorial_tiles.png" : "map/tiles.png");
        dungeonMap.setTileAtlas(atlas);
        java.util.List<DungeonMap.DoorSpawn> spawns = dungeonMap.load(inTutorialMap, TUTORIAL_ROOM_SHIFT);
        mapWidth = dungeonMap.getMapWidth();
        mapHeight = dungeonMap.getMapHeight();
        worldHeight = mapHeight * TILE;

        for (DungeonMap.DoorSpawn s : spawns) {
            Door d = new Door(s.x, s.y, s.w, s.h);
            doors.add(d);
            if (s.tutorialConnect) tutorialConnectDoor = d;
        }
    }

    private void loadPlayer() {
        // The front view is built from the same small sprite as up/left/right (same body, same palette),
        // so the character keeps its look when it turns. 7 frames, matching walk_up.
        playerFrames.put("down", splitStrip(getTex("player/walk_down_game.png"), 7));
        // ...while the detailed front art is kept for the portrait / level-up.
        playerFrames.put("downDetail", splitStrip(getTex("player/walk_down.png"), 8));
        playerFrames.put("up", splitStrip(getTex("player/walk_up.png"), 7));
        playerFrames.put("left", splitStrip(getTex("player/walk_left.png"), 8));
        playerFrames.put("right", splitStrip(getTex("player/walk_right.png"), 9));
        playerFrames.put("swordLeft", splitStrip(getTex("player/sword_left.png"), 6));
        playerFrames.put("swordRight", splitStrip(getTex("player/sword_right.png"), 6));
        // Equipped weapon attack strips (full body + weapon, 6 frames @ 258x180 each)
        // left file is the default path; right file is the facing-right strip
        loadWeaponStrip("itak", "player/weapons/itak.png", 6, "player/weapons/itak_right.png", 6);
        loadWeaponStrip("balisong", "player/weapons/balisong.png", 6, "player/weapons/balisong_right.png", 6);
        loadWeaponStrip("kalis", "player/weapons/kalis.png", 6, "player/weapons/kalis_right.png", 6);
        loadWeaponStrip("kampilan", "player/weapons/kampilan.png", 6, "player/weapons/kampilan_right.png", 6);
        loadWeaponStrip("sibat", "player/weapons/sibat.png", 6, "player/weapons/sibat_right.png", 6);
        // Frame timings from assets/player/weapons/timing.txt (ms → seconds)
        registerWeaponTiming("itak", 220, 100, 120, 160, 70, 200);
        registerWeaponTiming("kalis", 200, 130, 130, 60, 90, 180);
        registerWeaponTiming("balisong", 150, 80, 60, 60, 60, 140);
        registerWeaponTiming("kampilan", 260, 180, 180, 260, 70, 340);
        registerWeaponTiming("sibat", 220, 140, 240, 60, 160, 180);
        loadConsumeAnims();
        alignPlayerFeet();
    }

    /** Loads eat/drink strips from items/consumables/ (258x180, same feet anchor as weapon sheets). */
    private void loadConsumeAnims() {
        // 12-frame foods
        loadConsumeStrip("balot", "items/consumables/consume_balot.png", 12,
                250, 120, 160, 180, 130, 180, 130, 180, 140, 140, 140, 300);
        loadConsumeStrip("buns", "items/consumables/consume_buns.png", 12,
                250, 120, 160, 180, 130, 180, 130, 180, 140, 140, 140, 300);
        loadConsumeStrip("siopao", "items/consumables/consume_siopao.png", 12,
                250, 120, 160, 180, 130, 180, 130, 180, 140, 140, 140, 300);
        loadConsumeStrip("skyflakes", "items/consumables/consume_skyflakes.png", 12,
                250, 120, 160, 180, 130, 180, 130, 180, 140, 140, 140, 300);
        // 11-frame drinks / potions
        loadConsumeStrip("kape", "items/consumables/consume_kape.png", 11,
                250, 130, 110, 220, 160, 160, 220, 180, 140, 140, 300);
        loadConsumeStrip("potion_red", "items/consumables/consume_potion_red.png", 11,
                250, 130, 110, 220, 160, 160, 220, 180, 140, 140, 300);
        loadConsumeStrip("potion_green", "items/consumables/consume_potion_green.png", 11,
                250, 130, 110, 220, 160, 160, 220, 180, 140, 140, 300);
        loadConsumeStrip("potion_yellow", "items/consumables/consume_potion_yellow.png", 11,
                250, 130, 110, 220, 160, 160, 220, 180, 140, 140, 300);
    }

    private void loadConsumeStrip(String key, String path, int frames, int... ms) {
        if (!Gdx.files.internal(path).exists()) {
            Gdx.app.log("Consume", "Missing strip: " + path);
            return;
        }
        consumeFrames.put(key, splitStrip(getTex(path), frames));
        float[] secs = new float[ms.length];
        float total = 0f;
        for (int i = 0; i < ms.length; i++) {
            secs[i] = ms[i] / 1000f;
            total += secs[i];
        }
        consumeFrameSecs.put(key, secs);
        consumeTotalSecs.put(key, total);
    }

    /** Map inventory item name → consume strip key. */
    private static String consumeKeyFor(String itemName) {
        if (itemName == null) return null;
        String n = itemName.trim().toLowerCase(Locale.ROOT);
        switch (n) {
            case "balot": return "balot";
            case "buns": return "buns";
            case "siopao": return "siopao";
            case "skyflakes": return "skyflakes";
            case "kape": return "kape";
            case "red potion": return "potion_red";
            case "green potion": return "potion_green";
            case "yellow potion": return "potion_yellow";
            default: return null;
        }
    }

    private int consumeFrameAt(String key, float elapsed) {
        float[] secs = consumeFrameSecs.get(key);
        if (secs == null || secs.length == 0) return 0;
        float t = Math.max(0f, elapsed);
        float acc = 0f;
        for (int i = 0; i < secs.length; i++) {
            acc += secs[i];
            if (t < acc) return i;
        }
        return secs.length - 1;
    }

    private void startConsumeAnim(String itemName) {
        String key = consumeKeyFor(itemName);
        if (key == null || !consumeFrames.containsKey(key)) return;
        Float total = consumeTotalSecs.get(key);
        if (total == null || total <= 0f) return;
        consumeAnimKey = key;
        consumeAnimDuration = total;
        consumeAnimTime = total;
        // Close bag so the player can see the eat/drink animation
        if (inventory != null && inventory.isOpen()) inventory.closePanel();
    }

    /** Stores per-frame durations (ms) and total attack length for a weapon id. */
    private void registerWeaponTiming(String id, int... ms) {
        float[] secs = new float[ms.length];
        float total = 0f;
        for (int i = 0; i < ms.length; i++) {
            secs[i] = ms[i] / 1000f;
            total += secs[i];
        }
        weaponFrameSecs.put(id, secs);
        weaponAttackSecs.put(id, total);
    }

    /** Total swing length for the currently equipped weapon, or the default sword duration. */
    private float currentAttackDuration() {
        if (inventory == null) return 0.42f;
        String wpn = inventory.getEquippedWeapon();
        if (wpn == null) return 0.42f;
        Float d = weaponAttackSecs.get(wpn.trim().toLowerCase(Locale.ROOT));
        return d != null ? d : 0.42f;
    }

    /**
     * Picks the frame index for an equipped-weapon attack using per-frame timings.
     * elapsed is seconds since the swing started.
     */
    private int weaponFrameAt(String id, float elapsed) {
        float[] secs = weaponFrameSecs.get(id);
        if (secs == null || secs.length == 0) return 0;
        float t = Math.max(0f, elapsed);
        float acc = 0f;
        for (int i = 0; i < secs.length; i++) {
            acc += secs[i];
            if (t < acc) return i;
        }
        return secs.length - 1;
    }

    /** Loads left/right weapon swing strips. If rightPath is null, left frames are mirrored for right. */
    private void loadWeaponStrip(String id, String leftPath, int leftFrames, String rightPath, int rightFrames) {
        try {
            TextureRegion[] left = splitStrip(getTex(leftPath), leftFrames);
            weaponFrames.put(id + "_left", left);
            if (rightPath != null) {
                weaponFrames.put(id + "_right", splitStrip(getTex(rightPath), rightFrames));
            } else {
                weaponFrames.put(id + "_right", left); // draw mirrored in drawPlayerSprite
            }
        } catch (Exception e) {
            Gdx.app.error("GameScreen", "Weapon sprites missing for " + id + ": " + e.getMessage());
        }
    }

    // ---- feet alignment: every walk frame (and every direction) is drawn so the feet touch the same spot ----
    private static final float PLAYER_DRAW_W = 34f, PLAYER_DRAW_H = 46f;
    private final Map<String, float[]> feetShiftY = new HashMap<>(); // per frame: extra y so the feet stay on the ground
    private final Map<String, Float> feetShiftX = new HashMap<>();   // per direction: extra x so the feet stay centred

    private static class FeetInfo {
        float[] gap;   // space (game pixels) between the feet and the bottom edge of the frame
        float idleX;   // x of the feet centre in the standing frame (game pixels)
    }

    /** Reads the strip's pixels and finds the lowest opaque row (the feet) of every frame. */
    private FeetInfo measureFeet(String path, int frames, int idleFrame) {
        Texture tex = getTex(path);
        TextureData td = tex.getTextureData();
        if (!td.isPrepared()) td.prepare();
        Pixmap pm = td.consumePixmap();
        int cw = pm.getWidth() / frames, ch = pm.getHeight();
        FeetInfo fi = new FeetInfo();
        fi.gap = new float[frames];
        for (int f = 0; f < frames; f++) {
            int bottom = -1;
            for (int y = ch - 1; y >= 0 && bottom < 0; y--) {
                for (int x = 0; x < cw; x++) {
                    if ((pm.getPixel(f * cw + x, y) & 0xff) != 0) { bottom = y; break; }
                }
            }
            if (bottom < 0) bottom = ch - 1;
            fi.gap[f] = (ch - 1 - bottom) * PLAYER_DRAW_H / ch;
            if (f == idleFrame) {
                int min = cw, max = -1;
                for (int y = Math.max(0, bottom - 5); y <= bottom; y++) {
                    for (int x = 0; x < cw; x++) {
                        if ((pm.getPixel(f * cw + x, y) & 0xff) != 0) { min = Math.min(min, x); max = Math.max(max, x); }
                    }
                }
                fi.idleX = max < 0 ? PLAYER_DRAW_W / 2f : (min + max) / 2f / cw * PLAYER_DRAW_W;
            }
        }
        if (td.disposePixmap()) pm.dispose();
        return fi;
    }

    private void alignPlayerFeet() {
        feetShiftY.clear();
        feetShiftX.clear();
        try {
            FeetInfo down = measureFeet("player/walk_down_game.png", 7, IDLE_FRAME[1]);
            float targetGap = down.gap[Math.min(IDLE_FRAME[1], down.gap.length - 1)];
            float targetX = down.idleX;
            String[] keys = {"up", "down", "left", "right"};
            String[] files = {"player/walk_up.png", "player/walk_down_game.png", "player/walk_left.png", "player/walk_right.png"};
            int[] frames = {7, 7, 8, 9};
            for (int i = 0; i < keys.length; i++) {
                FeetInfo fi = measureFeet(files[i], frames[i], IDLE_FRAME[i]);
                float[] sy = new float[fi.gap.length];
                for (int f = 0; f < sy.length; f++) sy[f] = targetGap - fi.gap[f];
                feetShiftY.put(keys[i], sy);
                feetShiftX.put(keys[i], targetX - fi.idleX);
            }
        } catch (Exception ex) {
            feetShiftY.clear(); // if anything goes wrong, draw like before
            feetShiftX.clear();
        }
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
        for (String k : StageConfig.SMALL_KEYS) {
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
        leaveBossArena();   // a restart after the final battle returns to the dungeon map first
        level = n;
        tutorialBossDefeated = false;
        if (fireballs != null) fireballs.clear();
        enemies.clear();
        for (int i = 0; i < smallSpawned.length; i++) smallSpawned[i] = false;
        for (Door d : doors) {
            d.open = 0f;
            d.opening = false;
        }
        int startTileX = inTutorialMap ? TUTORIAL_PLAYER_START[0] : StageConfig.PLAYER_START[0];
        int startTileY = inTutorialMap ? TUTORIAL_PLAYER_START[1] : StageConfig.PLAYER_START[1];
        int[] playerStart = nearestWalkable(startTileX, startTileY);
        px = playerStart[0] * TILE + 8f;
        py = playerStart[1] * TILE + 8f;

        portalOpen = 0f;
        spawnBoss(level, false);
        spawnRoamers();
        // Player = small room (PLAYER_START). Aswang = left-top near it (BossType). Separate rooms — do not merge.
        // No "BOSS n - NAME" banner inside the tutorial room (Tiyanak is story, not a numbered stage boss).
        stageBanner = inTutorialMap ? 0f : 2.6f;
        bannerText = null;
        gameOver = false;
        updateCamera(true);
    }

    /**
     * Tutorial door into the Tiyanak room: locked until Norsh tells the player to open it
     * (StoryDirector.doorUnlockAllowed). Interactive TutorialManager is skipped on the tutorial map,
     * so we do NOT use TutorialManager.Step for this.
     */
    private boolean isTutorialDoorUnlocked() {
        if (!inTutorialMap || tutorialConnectDoor == null) return true;
        if (story == null) return false;
        return story.isDoorUnlockAllowed();
    }

    /** Transitions out of the tutorial room into the main dungeon (map/map.json). */
    private void enterMainDungeon() {
        if (!inTutorialMap) return;
        inTutorialMap = false;
        // Persist completion in its own account-level record so normal autosaves
        // cannot accidentally restore tutorialMap=true later.
        DatabaseManager.markTutorialCompleted();
        story.dismissGuide();
        zoom = 1.0f;          // the tutorial forces a close-up camera; the main dungeon starts at the normal zoom
        portalOpen = 0f;
        loadMap();
        // Always stage 0 = Aswang. Never skip to Manananggal after the tutorial.
        beginLevel(0);
        // Player small room + Aswang left-top (separate) already set by beginLevel / BossType
        if (level == StageConfig.WITH_BOSS_STAGE) spawnStageSmalls(level);
        // Also update the full save snapshot immediately after leaving the tutorial.
        saveProgressNow();
    }

    /**
     * Hard-locks player + Aswang into the SAME chamber, next to each other.
     * Uses the open floor of StageConfig.AREAS[0] (tiles ~23..30, 23..26).
     */
    private void forceAswangRoomSpawn() {
        // Upper-left chamber (same room on the left side of the map) — player + Aswang together
        final int playerTileX = 14;
        final int playerTileY = 17;
        final int bossTileX = 17;   // right of player, same room
        final int bossTileY = 17;

        float ppx = playerTileX * TILE + 8f;
        float ppy = playerTileY * TILE + 8f;
        // Soft check only — still force coords even if mask is picky
        // Walkable search limited to the upper-left chamber (approx tiles 11..20, 15..20)
        final int[] leftRoom = {11, 15, 10, 6};
        if (!canStand(ppx, ppy, 2f)) {
            int[] safe = nearestWalkableInRoom(playerTileX, playerTileY, leftRoom, 2f);
            ppx = safe[0] * TILE + 8f;
            ppy = safe[1] * TILE + 8f;
        }
        px = ppx;
        py = ppy;

        // Always ensure an Aswang boss exists and is the only boss
        enemies.removeIf(e -> e.boss);
        spawnBoss(0, false);
        Enemy boss = null;
        for (Enemy e : enemies) {
            if (e.boss && !e.dead) { boss = e; break; }
        }
        if (boss == null) {
            // Last resort: manual construct
            BossType kind = BossType.ASWANG;
            boss = new Enemy(kind.key, ppx + 32f, ppy);
            boss.boss = true;
            boss.name = kind.displayName;
            boss.maxHp = boss.hp = kind.hp * getEnemyHpMultiplier();
            boss.damage = kind.damage * getEnemyDamageMultiplier();
            boss.size = Math.max(96f, kind.size);
            boss.reach = kind.reach;
            boss.speed = kind.speed;
            loadEnemyAnimations(boss);
            enemies.add(boss);
        }

        float bx = bossTileX * TILE + 8f;
        float by = bossTileY * TILE + 8f;
        if (!canStand(bx, by, 2f)) {
            // Stand immediately to the right of the player in the same room
            bx = px + 40f;
            by = py;
            if (!canStand(bx, by, 2f)) {
                int[] safe = nearestWalkableInRoom(bossTileX, bossTileY, leftRoom, 2f);
                bx = safe[0] * TILE + 8f;
                by = safe[1] * TILE + 8f;
            }
        }
        // Absolute last resort: same tile offset from player
        if (Math.hypot(bx - px, by - py) > 120.0) {
            bx = px + 40f;
            by = py;
        }

        boss.x = bx;
        boss.y = by;
        boss.homeX = bx;
        boss.homeY = by;
        boss.roamTx = bx;
        boss.roamTy = by;
        boss.appear = 0f;
        boss.appearTime = 0f;
        boss.alerted = false;
        boss.dead = false;
        boss.dying = false;
        boss.name = "Aswang";
        if (boss.size < 90f) boss.size = 96f;
        loadEnemyAnimations(boss);

        updateCamera(true);
        Gdx.app.log("SPAWN", "Aswang SAME ROOM: player=(" + (int)px + "," + (int)py
            + ") boss=(" + (int)boss.x + "," + (int)boss.y + ") dist="
            + (int) Math.hypot(px - boss.x, py - boss.y));
    }

    /** nearestWalkable restricted to a room rect {tileX, tileY, w, h}. */
    private int[] nearestWalkableInRoom(int tx, int ty, int[] room, float radius) {
        int x0 = room[0], y0 = room[1], x1 = room[0] + room[2] - 1, y1 = room[1] + room[3] - 1;
        int bestX = Math.max(x0, Math.min(x1, tx));
        int bestY = Math.max(y0, Math.min(y1, ty));
        float bestD = Float.MAX_VALUE;
        for (int y = y0; y <= y1; y++) {
            for (int x = x0; x <= x1; x++) {
                float wx = x * TILE + 8f, wy = y * TILE + 8f;
                if (!canStand(wx, wy, radius)) continue;
                float d = (x - tx) * (x - tx) + (y - ty) * (y - ty);
                if (d < bestD) {
                    bestD = d;
                    bestX = x;
                    bestY = y;
                }
            }
        }
        return new int[]{bestX, bestY};
    }

    public int getBaseMaxHp() {
        String diff = story != null && story.state != null ? story.state.difficulty : DungeonBound.getDifficultyPref();
        if ("Beginner".equalsIgnoreCase(diff)) return 150;
        return BASE_HP;
    }

    public int getBaseAtk() {
        String diff = story != null && story.state != null ? story.state.difficulty : DungeonBound.getDifficultyPref();
        if ("Beginner".equalsIgnoreCase(diff)) return 48;
        if ("Hardcore".equalsIgnoreCase(diff)) return 40;
        return BASE_ATK;
    }

    public int getBaseMatk() {
        String diff = story != null && story.state != null ? story.state.difficulty : DungeonBound.getDifficultyPref();
        if ("Beginner".equalsIgnoreCase(diff)) return 36;
        if ("Hardcore".equalsIgnoreCase(diff)) return 28;
        return BASE_MATK;
    }

    public float getEnemyHpMultiplier() {
        String diff = story != null && story.state != null ? story.state.difficulty : DungeonBound.getDifficultyPref();
        if ("Beginner".equalsIgnoreCase(diff)) return 0.80f;
        if ("Hardcore".equalsIgnoreCase(diff)) return 1.45f;
        return 1.15f;
    }

    public float getEnemyDamageMultiplier() {
        String diff = story != null && story.state != null ? story.state.difficulty : DungeonBound.getDifficultyPref();
        if ("Beginner".equalsIgnoreCase(diff)) return 0.75f;
        if ("Hardcore".equalsIgnoreCase(diff)) return 1.45f;
        return 1.15f;
    }

    public void applyDifficulty(String difficulty) {
        playerMaxHp = getBaseMaxHp();
        playerHp = playerMaxHp;
        playerAtk = getBaseAtk();
        playerMatk = getBaseMatk();

        // Update active enemies with the new difficulty stats
        for (Enemy e : enemies) {
            if (e.dead) continue;
            if (e.boss) {
                BossType kind = BossType.byKey(e.type);
                if (kind == null) kind = BossType.ofStage(level);
                e.maxHp = kind.hp * getEnemyHpMultiplier();
                e.hp = e.maxHp;
                e.damage = kind.damage * getEnemyDamageMultiplier();
            } else {
                float baseHp = e.type.equals("berberoka") ? 55f : (e.type.equals("amalanhig") ? 46f : 38f);
                e.maxHp = baseHp * getEnemyHpMultiplier();
                e.hp = e.maxHp;
                e.damage = 6f * getEnemyDamageMultiplier();
            }
        }
    }

    /** Puts the boss of this stage in its room. withEffect = it fades in (used when the previous boss was beaten). */
    private void spawnBoss(int stage, boolean withEffect) {
        // Tutorial always uses Tiyanak; main dungeon stages use BossType.ofStage (Aswang first).
        BossType kind = inTutorialMap ? BossType.TIYANAK : BossType.ofStage(stage);
        int bx = inTutorialMap ? TUTORIAL_BOSS_START[0] : kind.spawnTileX;
        int by = inTutorialMap ? TUTORIAL_BOSS_START[1] : kind.spawnTileY;
        int[] safe = nearestWalkable(bx, by, 7f);
        Enemy boss = new Enemy(kind.key, safe[0] * TILE + 8f, safe[1] * TILE + 8f);
        boss.boss = true;
        boss.name = kind.displayName;
        boss.maxHp = boss.hp = kind.hp * getEnemyHpMultiplier();
        boss.damage = kind.damage * getEnemyDamageMultiplier();
        boss.size = kind.size;
        boss.reach = kind.reach;
        boss.speed = kind.speed;
        loadEnemyAnimations(boss);
        if (withEffect) {
            boss.appearTime = 1.2f;
            AudioManager.getInstance().playEnemyAlert();
        }
        enemies.add(boss);
    }

    /** Wakes up one small creature at its spot (StageConfig.SMALL_SPAWNS[index]). */
    private void spawnSmall(int index) {
        int[] sp = StageConfig.SMALL_SPAWNS[index];
        smallSpawned[index] = true;
        int[] safe = nearestWalkable(sp[0], sp[1], 7f);
        Enemy e = createSmall(StageConfig.SMALL_KEYS[sp[2]], safe[0] * TILE + 8f, safe[1] * TILE + 8f);
        e.appearTime = 0.5f;
        e.alerted = true;      // they go straight for the player
        e.alertTime = 0.8f;   // short "!" like the roamers / normal alert window
        // Give every small creature the same roaming brain variety used by the map roamers,
        // so chase style matches the game's designed movement norms instead of pure direct.
        SmallEnemyBrain.Idle idle = SmallEnemyBrain.Idle.WANDER;
        SmallEnemyBrain.Chase chase = SmallEnemyBrain.Chase.values()[index % SmallEnemyBrain.Chase.values().length];
        e.brain = new SmallEnemyBrain(idle, chase, e.x, e.y, 36f, random.nextLong());
        enemies.add(e);
    }

    /** A small creature with the usual small-creature stats (used for the wake-up ones and the roaming ones). */
    private Enemy createSmall(String type, float x, float y) {
        Enemy e = new Enemy(type, x, y);
        e.name = type;
        float baseHp = type.equals("berberoka") ? 55f : (type.equals("amalanhig") ? 46f : 38f);
        e.maxHp = e.hp = baseHp * getEnemyHpMultiplier();
        e.damage = 6f * getEnemyDamageMultiplier();
        e.size = 30f;
        e.speed = 1.25f;
        e.reach = 22f;
        loadEnemyAnimations(e);
        return e;
    }

    /** True when a tile sits inside the boss room of the given stage (StageConfig.AREAS index). */
    private boolean isInArea(int tileX, int tileY, int stage) {
        int[] a = StageConfig.AREAS[stage];
        return tileX >= a[0] && tileX < a[0] + a[2]
            && tileY >= a[1] && tileY < a[1] + a[3];
    }

    /** True when the player is inside that boss room, or within marginPx of its edge. */
    private boolean isPlayerNearArea(int stage, float marginPx) {
        int[] a = StageConfig.AREAS[stage];
        float minX = a[0] * TILE - marginPx;
        float minY = a[1] * TILE - marginPx;
        float maxX = (a[0] + a[2]) * TILE + marginPx;
        float maxY = (a[1] + a[3]) * TILE + marginPx;
        return px >= minX && px <= maxX && py >= minY && py <= maxY;
    }

    /** Boss room that contains this roamer's spawn, or -1 if it lives in a hall. */
    private int roomOf(Enemy e) {
        int tx = (int) (e.homeX / TILE);
        int ty = (int) (e.homeY / TILE);
        for (int s = 0; s < StageConfig.AREAS.length; s++) {
            if (isInArea(tx, ty, s)) return s;
        }
        return -1;
    }

    /** A walkable pixel inside the boss room, used as the next roam target. */
    private float[] randomPointInArea(int stage) {
        int[] a = StageConfig.AREAS[stage];
        for (int n = 0; n < 24; n++) {
            int tx = a[0] + 1 + random.nextInt(Math.max(1, a[2] - 2));
            int ty = a[1] + 1 + random.nextInt(Math.max(1, a[3] - 2));
            float x = tx * TILE + 8f;
            float y = ty * TILE + 8f;
            if (canStand(x, y, 4.5f)) return new float[] {x, y};
        }
        float x = (a[0] + a[2] / 2f) * TILE;
        float y = (a[1] + a[3] / 2f) * TILE;
        return new float[] {x, y};
    }

    /** Scatters the roaming small creatures over the map. They are awake from the start and move on their own. */
    private void spawnRoamers() {
        if (inTutorialMap) return;   // the tutorial has no small creatures
        for (int[] r : StageConfig.ROAMERS) {
            spawnRoamer(r, false);
        }
    }

    private void spawnRoamer(int[] r, boolean withEffect) {
        int[] safe = nearestWalkable(r[0], r[1], 7f);
        Enemy e = createSmall(StageConfig.SMALL_KEYS[r[2]], safe[0] * TILE + 8f, safe[1] * TILE + 8f);
        e.brain = new SmallEnemyBrain(SmallEnemyBrain.Idle.values()[r[3]], SmallEnemyBrain.Chase.values()[r[4]],
            e.x, e.y, r[5], random.nextLong());
        e.facingLeft = random.nextBoolean();
        if (withEffect) e.appearTime = 0.5f;
        enemies.add(e);
    }

    /** After Kapre falls, the Tikbalang room's small creatures come back with the next boss. */
    private void respawnTikbalangCreatures() {
        if (inTutorialMap) return;

        enemies.removeIf(e -> !e.boss
            && isInArea((int) (e.homeX / TILE), (int) (e.homeY / TILE), 3));

        for (int[] r : StageConfig.ROAMERS) {
            if (isInArea(r[0], r[1], 3)) {
                spawnRoamer(r, true);
            }
        }

        for (int i = 0; i < StageConfig.SMALL_SPAWNS.length; i++) {
            if (StageConfig.SMALL_SPAWNS[i][3] == 3) {
                smallSpawned[i] = false;
                spawnSmall(i);
            }
        }
    }

    /** Wakes up all small creatures that belong to a boss room at once (the Manananggal's three). */
    private void spawnStageSmalls(int stage) {
        for (int i = 0; i < StageConfig.SMALL_SPAWNS.length; i++) {
            if (StageConfig.SMALL_SPAWNS[i][3] == stage && !smallSpawned[i]) spawnSmall(i);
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

    private boolean isPlayerUnderDoor(Door d) {
        return (d.open > 0f || d.opening)
            && px >= d.x - 12f && px <= d.x + d.w + 12f
            && py >= d.y - 14f && py <= d.y + d.h + 8f;
    }

    private void renderDoor(Door d) {
        int idx = Math.min(doorFrames.length - 1, (int) (d.open * (doorFrames.length - 1) + 0.0001f));
        float dw = 56f;
        float dh = dw * (113f / 95f);
        float dx = d.x + TILE - dw / 2f;
        float dyTop = d.y - dh * (18f / 113f);
        if (d.opacity < 0.999f) {
            batch.setColor(1f, 1f, 1f, d.opacity);
        }
        batch.draw(doorFrames[idx], dx, toWorldY(dyTop, dh), dw, dh);
        if (d.opacity < 0.999f) {
            batch.setColor(Color.WHITE);
        }
    }

    private boolean isWalkablePoint(float x, float y) {
        if (!dungeonMap.isWalkablePixel(x, y)) return false;
        return !inDoor(x, y);
    }

    private boolean canStand(float x, float y) {
        return canStand(x, y, 4.5f);
    }

    private boolean canStand(float x, float y, float r) {
        return dungeonMap.canStand(x, y, r, (cx, cy) -> !inDoor(cx, cy));
    }

    private int[] nearestWalkable(int tx, int ty) {
        return nearestWalkable(tx, ty, 4.5f);
    }

    private int[] nearestWalkable(int tx, int ty, float radius) {
        return dungeonMap.nearestWalkable(tx, ty, radius, (cx, cy) -> canStand(cx, cy, radius));
    }

    /** The part of the map the camera may show (top-down pixels): minX, minY, maxX, maxY. The tutorial hides the black border around its rooms. */
    private float[] cameraBounds() {
        if (inBossArena) return BossArena.CAMERA_BOUNDS;   // the arena is one small room: hide the dark void around it
        if (inTutorialMap) {
            return new float[]{3f * TILE, 2f * TILE, 24f * TILE, 42f * TILE};   // both rooms' walls, nothing outside them
        }
        return new float[]{0f, 0f, mapWidth * TILE, mapHeight * TILE};
    }

    /** Smallest zoom at which the camera view fits inside the bounds (the tutorial never zooms out past this; 0 = no limit). */
    private float fitZoom() {
        if (!inTutorialMap && !inBossArena) return 0f;
        float[] b = cameraBounds();
        return Math.max(worldViewport.getWorldWidth() / (b[2] - b[0]), worldViewport.getWorldHeight() / (b[3] - b[1]));
    }

    private void setZoom(float value) {
        float fit = fitZoom();
        zoom = Math.max(Math.max(0.65f, fit), Math.min(Math.max(2.25f, fit * 1.6f), value));
        updateCamera(false);
    }

    private void updateCamera(boolean snap) {
        float fit = fitZoom();
        if (zoom < fit) zoom = fit;     // tutorial: full close-up, the black outside of the map is never visible
        float[] b = cameraBounds();
        float visibleW = worldViewport.getWorldWidth() / zoom;
        float visibleH = worldViewport.getWorldHeight() / zoom;
        float targetX = px - visibleW / 2f;
        float targetY = py - visibleH / 2f;
        targetX = Math.max(b[0], Math.min(Math.max(b[0], b[2] - visibleW), targetX));
        targetY = Math.max(b[1], Math.min(Math.max(b[1], b[3] - visibleH), targetY));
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
        // Any early return (dialogue, level-up window, inventory, pause) must not leave the walk cycle running.
        playerMoving = false;
        playerIdleTime += dt;
        updateFade(dt);
        endingCard.update(dt);
        if (gameOver || gameWon) {
            if (Gdx.input.isKeyJustPressed(Keys.ESCAPE)) {
                openPauseMenu();
                return;
            }
            if (gameOver && inBossArena && !finalEnded && Gdx.input.isKeyJustPressed(Keys.R)) {
                retryFinalBattle();     // lost to the orb or Argon: retry the final battle, not the whole dungeon
                return;
            }
            if (finalEnded && !endingCard.isReadyForInput()) return;   // let the ending play out first
            if (Gdx.input.isKeyJustPressed(Keys.R)) {
                // Death restart: keep story/quest/level progress. Do NOT send the player back to Norsh.
                // Restart from the current stage's first boss room (or stage 0 if still in tutorial map).
                playerHp = playerMaxHp;
                playerMp = playerMaxMp;
                fireCooldown = 0f;
                pendingLevelUps = 0;
                levelUpWindow.close();
                floatTexts.clear();
                fireballs.clear();
                gameWon = false;
                gameOver = false;
                gameOverSoundPlayed = false;
                victorySoundPlayed = false;
                lowHpSfxCooldown = 0f;
                // Ensure Norsh stays gone once the tutorial/guide has finished.
                if (story != null && !inTutorialMap) {
                    story.dismissGuide();
                }
                AudioManager.getInstance().playMusic("audio/bgm_battle.wav", true, 0.65f);
                // Stay on the current dungeon stage; only fall back to 0 if we were still in the tutorial map.
                int restartStage = inTutorialMap ? 0 : Math.max(0, level);
                beginLevel(restartStage);
            }
            return;
        }

        // story flow: intro dialogue, quest panel, scroll / shop trip. The level-up window counts as an open window.
        // Only start the opening scene for a first-time player in the tutorial.
        // Never replay it in the main dungeon, after death, or for a saved / already-named player.
        // (Replay Tutorial is handled separately via DungeonBound.consumeTutorialReplay.)
        if (inTutorialMap && !story.state.named && (loadedProgress == null || !loadedProgress.named)) {
            story.startIntroOnce();
        }
        story.setDeathScenePlaying(anyEnemyDying());   // Norsh's goodbye waits until the death animation is over
        story.update(dt, inventory.isOpen() || levelUpWindow.isOpen(), px, py);
        pesos = story.state.coins;
        syncLevelUps();   // quest rewards give XP too
        if (finalTransition) {          // fading through the portal: the world waits
            buttons.pollSword();
            buttons.pollFire();
            return;
        }

        // LEVEL UP! window: let the star burst play for ~0.65s first, then freeze and open cards
        if (levelUpDelay > 0f) {
            levelUpDelay -= dt;
            buttons.pollSword();
            buttons.pollFire();
            return;
        }

        if (pendingLevelUps > 0 && !levelUpWindow.isOpen() && !story.blocksGame()) {
            levelUpWindow.open(story.stats.level - pendingLevelUps + 1, playerAtk, playerMatk, playerMaxHp, pendingLevelUps - 1);
        }
        if (levelUpWindow.isOpen()) {
            buttons.pollSword();   // throw away taps made on the buttons meanwhile
            buttons.pollFire();
            LevelUpWindow.Choice choice = levelUpWindow.update(hudViewport, dt);
            if (choice != null) applyLevelUpChoice(choice);
            return;
        }
        if (cardUnlockModal.isOpen()) {
            buttons.pollSword();
            buttons.pollFire();
            cardUnlockModal.update(dt);
            return;
        }

        boolean inventoryWasOpen = inventory.isOpen();
        if (Gdx.input.isKeyJustPressed(Keys.H)) infoPanel.toggleHidden();
        if (!story.blocksGame()) inventory.update(hudViewport);  // I / tap the bag opens it; ESC closes it (not during a dialogue, the quest panel or the shop)
        if (Gdx.input.isKeyJustPressed(Keys.ESCAPE) && !inventoryWasOpen && !story.escapeUsed()) {   // ESC may just have closed the quest panel / shop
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
            advanceDeathScenes(dt);      // a dying enemy finishes its death animation even while a dialogue is open
            settleDeaths();
            tickTutorial(dt, 0f, 0f, false, false, false);   // the "open your bag" step is done here
            return;
        }
        if (story.blocksGame()) { // a dialogue, the quest panel, the shop or the teleport is on screen: the world waits
            buttons.pollSword();
            buttons.pollFire();
            return;
        }

        if (stageBanner > 0f) stageBanner = Math.max(0f, stageBanner - dt);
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
        if (consumeAnimTime > 0f) {
            consumeAnimTime = Math.max(0f, consumeAnimTime - dt);
            if (consumeAnimTime <= 0f) {
                consumeAnimKey = null;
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
        // Stand still while eating / drinking
        if (consumeAnimTime > 0f) {
            dx = 0f;
            dy = 0f;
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
        }

        // Walk animation and footsteps follow the feet, not the key: pushing a wall keeps the sprite calm.
        float oldPx = px, oldPy = py;
        float speed = 2.35f * 60f * dt;
        movePlayer(dx * speed, dy * speed);
        resolveActorCollisions(); // separate player from enemies/NPC right after the step
        playerMoving = Math.abs(px - oldPx) > 0.001f || Math.abs(py - oldPy) > 0.001f;

        if (playerMoving) {
            playerAnimTime += dt;
            playerIdleTime = 0f;
            // Footstep SFX every FOOTSTEP_INTERVAL seconds while actually moving
            footstepTimer -= dt;
            if (footstepTimer <= 0f) {
                AudioManager.getInstance().playFootstep();
                footstepTimer = FOOTSTEP_INTERVAL;
            }
        } else {
            footstepTimer = 0f; // reset so the next step fires immediately
        }

        int playerTileX = (int) Math.floor(px / TILE);
        int playerTileY = (int) Math.floor(py / TILE);
        long playerTileKey = (((long) playerTileY) << 32) | (playerTileX & 0xffffffffL);
        if (dungeonMap.isTrapKey(playerTileKey) && trapDamageCooldown <= 0f) {
            trapDamageCooldown = 48f / 60f;
            hurtPlayer(8f);
        }

        boolean swordPressed = false;
        boolean firePressed = false;
         scheme = DungeonBound.getControlSchemePref();
        if (scheme == DungeonBound.ControlScheme.WASD) {
            swordPressed = Gdx.input.isKeyPressed(Keys.SPACE) | buttons.pollSword();
            firePressed = Gdx.input.isKeyJustPressed(Keys.F) | buttons.pollFire();
        } else if (scheme == DungeonBound.ControlScheme.ARROWS) {
            swordPressed = Gdx.input.isKeyPressed(Keys.SPACE)
                || Gdx.input.isButtonJustPressed(com.badlogic.gdx.Input.Buttons.LEFT)
                || buttons.pollSword();
            firePressed = (Gdx.input.isButtonJustPressed(com.badlogic.gdx.Input.Buttons.RIGHT) || Gdx.input.isKeyJustPressed(Keys.F)) | buttons.pollFire();
        } else {
            swordPressed = buttons.pollSword();
            firePressed = buttons.pollFire();
        }
        boolean swung = false, cast = false, openedDoor = false;   // told to the tutorial at the end of the frame

        if (swordPressed && attackCooldown <= 0f && consumeAnimTime <= 0f) {
            swingPending = true;
            swung = true;
            playerAttackDuration = currentAttackDuration();
            playerAttackTime = playerAttackDuration;
            // Cooldown at least covers the swing so the animation is not cut off
            attackCooldown = Math.max(28f / 60f, playerAttackDuration * 0.85f);
            AudioManager.getInstance().playSwordSwing();
            for (Enemy e : enemies) {
                if (!e.dead && !e.dying && !e.isAppearing() && Math.hypot(e.x - px, e.y - py) < 57.0 + (e.boss ? 20.0 : 0.0)) {
                    damageEnemy(e, playerAtk);
                }
            }
        }

        // fireball: costs MP, then has a short cooldown
        if (fireCooldown > 0f) fireCooldown = Math.max(0f, fireCooldown - dt);
        playerMp = Math.min(playerMaxMp, playerMp + MP_REGEN * dt);
        if (firePressed && fireCooldown <= 0f && playerMp >= FIRE_MP_COST && consumeAnimTime <= 0f) {
            story.markFired();
            playerMp -= FIRE_MP_COST;
            cast = true;
            fireCooldown = FIRE_COOLDOWN;
            fireballs.shoot(px, py, aimX, aimY);
        }
        fireballs.update(dt, fireWorld);

        // doors: press E, or tap the OPEN DOOR button that shows up when a closed door is near
        Door nearest = null;
        double best = DOOR_RANGE;
        for (Door d : doors) {
            double dist = Math.hypot(d.x + d.w / 2f - px, d.y + d.h / 2f - py);
            if (dist < best && !d.opening && d.open < 1f) {
                best = dist;
                nearest = d;
            }
        }
        // Tutorial connect door stays locked until the OPEN_DOOR tutorial step (or tutorial finished/skipped)
        if (nearest == tutorialConnectDoor && !isTutorialDoorUnlocked()) {
            nearest = null;
        }
        promptDoor = nearest;
        boolean openPressed = Gdx.input.isKeyJustPressed(Keys.E);
        if (nearest != null && Gdx.input.justTouched()) {
            Vector2 tap = hudViewport.unproject(touchTmp.set(Gdx.input.getX(), Gdx.input.getY()));
            if (doorButton.contains(tap.x, tap.y)) openPressed = true;
        }
        if (openPressed && nearest != null) {
            openedDoor = true;
            nearest.opening = true;
            if (nearest == tutorialConnectDoor) story.markDoorOpened();
            AudioManager.getInstance().playDoorOpen();
        }

        for (Door d : doors) {
            // Keep the Tiyanak connect door forced shut until Norsh unlocks it
            if (d == tutorialConnectDoor && !isTutorialDoorUnlocked()) {
                d.opening = false;
                d.open = 0f;
            } else if (d.opening) {
                d.open = Math.min(1f, d.open + dt / 0.78f);
            }
            // Door opacity: lower opacity when entering (like in standard dungeon/RPG games)
            boolean nearDoorway = px >= d.x - 12f && px <= d.x + d.w + 12f
                && py >= d.y - 16f && py <= d.y + d.h + 20f;
            boolean entering = (d.open > 0f || d.opening) && nearDoorway;
            float targetOpacity = entering ? 0.35f : 1.0f;
            d.opacity += (targetOpacity - d.opacity) * Math.min(1f, dt * 8f);
        }

        // The exit portal opens once the Tiyanak is down and Norsh has said goodbye; walking into it enters the main dungeon
        if (inTutorialMap) {
            portalAnim += dt;
            if (tutorialBossDefeated && story.isFarewellDone()) {
                if (portalOpen <= 0f) AudioManager.getInstance().playDoorOpen();
                portalOpen = Math.min(1f, portalOpen + dt / 1.2f);
            }
            if (portalOpen >= 1f && Math.hypot(px - PORTAL_X, py - PORTAL_Y) < 14.0) {
                enterMainDungeon();
                return;
            }
        }

        updateFinalPortal(dt);
        if (finalTransition) return;    // the portal just took the player

        // small creatures wake up when the player comes near their spot (main dungeon only)
        if (!inTutorialMap && !inBossArena) {
            for (int i = 0; i < StageConfig.SMALL_SPAWNS.length; i++) {
                if (smallSpawned[i] || StageConfig.SMALL_SPAWNS[i][3] == StageConfig.WITH_BOSS_STAGE) continue; // those come with their boss
                float sx = StageConfig.SMALL_SPAWNS[i][0] * TILE + 8f;
                float sy = StageConfig.SMALL_SPAWNS[i][1] * TILE + 8f;
                if (Math.hypot(px - sx, py - sy) < StageConfig.SMALL_TRIGGER && hasLineOfSight(px, py, sx, sy)) spawnSmall(i);
            }
        }

        updateFinalSequence(dt);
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
                if (e.finalBoss) {      // Argon falls and stays down for the ending speech
                    updateFinalBossEnding(e, dt);
                    continue;
                }
                int dieLen = e.die == null ? 0 : e.die.length;
                if (dieLen == 0 || e.deathTime > Math.max(0.65f, dieLen * 0.075f)) {
                    e.dead = true;
                }
                continue;
            }

            double dist = Math.hypot(px - e.x, py - e.y);
            if (e.finalBoss) {          // Argon has his own brain
                updateFinalBoss(e, dt, dist);
                continue;
            }
            if (e.brain != null) {      // roaming small creature: it has its own way of moving
                updateRoamer(e, dt, dist);
                continue;
            }
            if (!e.alerted && dist < (e.boss ? 215.0 : 190.0) && hasLineOfSight(e.x, e.y, px, py)) {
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
                float wallR = enemyWallRadius(e);
                double minBodyDist = PLAYER_BODY_R + enemyBodyRadius(e);
                if (dist > attackRange) {
                    e.action = "walk";
                    float vx = (px - e.x) / (float) dist;
                    float vy = (py - e.y) / (float) dist;
                    float step = enemySpeed * e.speed;
                    float nx = e.x + vx * step;
                    float ny = e.y + vy * step;
                    if (Math.hypot(px - nx, py - ny) >= minBodyDist) {
                        if (canStand(nx, ny, wallR)) {
                            e.x = nx;
                            e.y = ny;
                        } else if (canStand(nx, e.y, wallR)) {
                            e.x = nx;
                        } else if (canStand(e.x, ny, wallR)) {
                            e.y = ny;
                        }
                    }
                    if (!canStand(e.x, e.y, wallR)) {
                        int[] safe = nearestWalkable((int) (e.x / TILE), (int) (e.y / TILE), wallR);
                        e.x = safe[0] * TILE + 8f;
                        e.y = safe[1] * TILE + 8f;
                    }
                } else {
                    e.action = "attack";
                    hurtPlayer(e);
                }
            } else if (e.alerted) {
                walkHome(e, enemySpeed);
            } else if (e.boss) {
                updateBossIdleRoam(e, enemySpeed * 0.45f, dt);
            } else {
                e.action = "walk";
            }
        }

        resolveActorCollisions();
        settleDeaths();

        tickTutorial(dt, dx, dy, swung, cast, openedDoor);
        updateCamera(false);
    }

    /** Enemies that are dying keep playing their death animation even while a dialogue or window pauses the world. */
    private void advanceDeathScenes(float dt) {
        for (Enemy e : enemies) {
            if (e.dead || !e.dying) continue;
            e.animTime += dt;
            e.deathTime += dt;
            if (e.finalBoss) {
                updateFinalBossEnding(e, dt);
                continue;
            }
            int dieLen = e.die == null ? 0 : e.die.length;
            if (dieLen == 0 || e.deathTime > Math.max(0.65f, dieLen * 0.075f)) e.dead = true;
        }
    }

    private boolean anyEnemyDying() {
        for (Enemy e : enemies) if (e.dying && !e.dead) return true;
        return false;
    }

    /** Removes the enemies whose death scene is over and handles a fallen boss (reward, next boss). */
    private void settleDeaths() {
        boolean bossDown = false;
        float lastBossX = 0f, lastBossY = 0f;
        for (Enemy e : enemies) {
            if (e.dead && e.boss && !e.finalBoss) {   // Argon is handled by the final sequence, not here
                bossDown = true;
                lastBossX = e.x;
                lastBossY = e.y;
            }
        }
        enemies.removeIf(e -> e.dead);
        if (bossDown && !gameOver) {
            // reward: some HP back and full MP, then the next boss appears
            playerHp = Math.min(playerMaxHp, playerHp + StageConfig.BOSS_HEAL);
            playerMp = playerMaxMp;
            if (inTutorialMap) {
                tutorialBossDefeated = true;
                AudioManager.getInstance().playLevelUp();
            } else if (level < BossType.count() - 1) {
                level++;
                AudioManager.getInstance().playLevelUp();
                spawnBoss(level, true);
                if (level == 3) respawnTikbalangCreatures();
                if (level == StageConfig.WITH_BOSS_STAGE) spawnStageSmalls(level);
                stageBanner = 2.8f;
            } else {
                // The last dungeon boss (Tikbalang) is down: a portal to the final battle opens.
                openFinalPortal(lastBossX, lastBossY);
            }
        }
    }

    /** Level-ups can come from kills or from quest rewards (both add XP in story.stats): queue the stat-choice window for each. */
    private void syncLevelUps() {
        if (story.stats.level > knownLevel) {
            pendingLevelUps += story.stats.level - knownLevel;
            knownLevel = story.stats.level;
            levelUpDelay = 0.65f; // let the star / sun flourish establish first
        }
    }

    /** Feeds the interactive tutorial. It starts only after the intro dialogue, and TAB skips it. */
    private void tickTutorial(float dt, float dirX, float dirY, boolean attacked, boolean castFire, boolean doorOpened) {
        if (inTutorialMap) {                       // Norsh's script already teaches every step in order; the key prompts would repeat it
            if (tutorial.isActive()) tutorial.skip();
            return;
        }
        if (!story.isIntroDone()) return;
        tutorial.update(dt, dirX, dirY, attacked, castFire, inventory.isOpen(), doorOpened, story.nearGuide(px, py));
    }

    /** The player's move for this frame. Checks walls, closed doors, NPC (Norsh), and enemies. */
    private void movePlayer(float mx, float my) {
        if (mx != 0f) {
            if (canPlayerStandAt(px + mx, py)) px += mx;
            else if (my == 0f) py += DoorwayAssist.slide(playerStandCheck, px, py, mx, 0f);
        }
        if (my != 0f) {
            if (canPlayerStandAt(px, py + my)) py += my;
            else if (mx == 0f) px += DoorwayAssist.slide(playerStandCheck, px, py, 0f, my);
        }
    }

    private float enemyBodyRadius(Enemy e) {
        // Bosses are drawn much larger than their feet; use a bigger fraction of size so the player can't walk through the sprite.
        return e.boss ? Math.min(38f, Math.max(16f, e.size * 0.32f)) : SMALL_BODY_R;
    }

    private float enemyWallRadius(Enemy e) {
        return e.boss ? 7f : ENEMY_WALL_R;
    }

    private boolean canPlayerStandAt(float x, float y) {
        if (!canStand(x, y)) return false;
        // Hard body collision: never allow the player center inside another actor's body.
        if (story != null && story.isGuideSolid() && !story.isGuideWalking()) {
            float minD = PLAYER_BODY_R + GUIDE_BODY_R;
            float dx = x - story.getGuideX();
            float dy = y - story.getGuideY();
            if (dx * dx + dy * dy < minD * minD) return false;
        }
        for (Enemy e : enemies) {
            if (e.dead || e.dying || e.isAppearing()) continue;
            // A one-tile bridge (Tikbalang–Kapre) cannot fit two bodies. Let the player through.
            if (sharesNarrowPassage(x, y, e.x, e.y)) continue;
            float minD = PLAYER_BODY_R + enemyBodyRadius(e);
            float dx = x - e.x;
            float dy = y - e.y;
            if (dx * dx + dy * dy < minD * minD) return false;
        }
        return true;
    }

    /** True on a one-tile corridor or bridge: open along one axis, walls on both sides of the other. */
    private boolean isNarrow(float x, float y) {
        boolean left = canStand(x - 11f, y);
        boolean right = canStand(x + 11f, y);
        boolean up = canStand(x, y - 11f);
        boolean down = canStand(x, y + 11f);
        boolean horiz = (left || right) && !up && !down;
        boolean vert = (up || down) && !left && !right;
        return horiz || vert;
    }

    /** The player is trying to use a bridge that an enemy is standing on or guarding. */
    private boolean sharesNarrowPassage(float x, float y, float ex, float ey) {
        if (isNarrow(x, y) || isNarrow(ex, ey)) return true;
        return isNarrow((x + ex) * 0.5f, (y + ey) * 0.5f);
    }

    /** Boss / stationed enemy walks back to its spawn so it does not camp the bridge. */
    private void walkHome(Enemy e, float enemySpeed) {
        float dx = e.homeX - e.x;
        float dy = e.homeY - e.y;
        float d = (float) Math.hypot(dx, dy);
        if (d <= 14f) {
            e.alerted = false;
            e.x = e.homeX;
            e.y = e.homeY;
            e.action = "walk";
            return;
        }
        e.action = "walk";
        e.facingLeft = e.homeX < e.x;
        float step = enemySpeed * e.speed;
        float vx = dx / d;
        float vy = dy / d;
        float wallR = enemyWallRadius(e);
        float nx = e.x + vx * step;
        float ny = e.y + vy * step;
        if (canStand(nx, ny, wallR)) {
            e.x = nx;
            e.y = ny;
        } else if (canStand(nx, e.y, wallR)) {
            e.x = nx;
        } else if (canStand(e.x, ny, wallR)) {
            e.y = ny;
        }
    }

    /** Slow idle wander for bosses while they have not noticed the player yet. */
    private void updateBossIdleRoam(Enemy e, float stepSpeed, float dt) {
        e.action = "walk";
        if (e.roamWait > 0f) {
            e.roamWait -= dt;
            e.facingLeft = e.roamTx < e.x;
            return;
        }
        float dx = e.roamTx - e.x;
        float dy = e.roamTy - e.y;
        float d = (float) Math.hypot(dx, dy);
        if (d <= 10f) {
            e.roamWait = 0.7f + random.nextFloat() * 1.2f;
            // Stay inside the boss's own patch of floor — do not wander into the next room.
            float radius = 18f + random.nextFloat() * 22f;
            float angle = random.nextFloat() * (float) (Math.PI * 2);
            float tx = e.homeX + (float) Math.cos(angle) * radius;
            float ty = e.homeY + (float) Math.sin(angle) * radius;
            float maxR = 46f;
            if (Math.hypot(tx - e.homeX, ty - e.homeY) <= maxR && canStand(tx, ty, 4.5f)) {
                e.roamTx = tx;
                e.roamTy = ty;
            } else {
                e.roamTx = e.homeX;
                e.roamTy = e.homeY;
            }
            return;
        }
        // Leash: if a step would leave the home patch, walk back instead of into a wall or the player room.
        if (Math.hypot(e.x - e.homeX, e.y - e.homeY) > 52f) {
            e.roamTx = e.homeX;
            e.roamTy = e.homeY;
        }
        e.facingLeft = e.roamTx < e.x;
        float vx = dx / d;
        float vy = dy / d;
        float wallR = enemyWallRadius(e);
        float nx = e.x + vx * stepSpeed * e.speed;
        float ny = e.y + vy * stepSpeed * e.speed;
        if (canStand(nx, ny, wallR)) {
            e.x = nx;
            e.y = ny;
        } else if (canStand(nx, e.y, wallR)) {
            e.x = nx;
        } else if (canStand(e.x, ny, wallR)) {
            e.y = ny;
        } else {
            e.roamWait = 0.2f;
            e.roamTx = e.homeX;
            e.roamTy = e.homeY;
        }
    }

    private boolean hasLineOfSight(float x1, float y1, float x2, float y2) {
        float dx = x2 - x1;
        float dy = y2 - y1;
        float dist = (float) Math.hypot(dx, dy);
        int steps = Math.max(1, (int) Math.ceil(dist / 4f));
        for (int i = 1; i < steps; i++) {
            float t = (float) i / steps;
            if (!isWalkablePoint(x1 + dx * t, y1 + dy * t)) return false;
        }
        return true;
    }

    /** Separates overlapping Player-NPC, Player-Enemy, and Enemy-Enemy pairs without pushing anyone into walls. */
    private void resolveActorCollisions() {
        // 1. Player <-> Norsh (NPC)
        if (story != null && story.isGuideSolid()) {
            float gx = story.getGuideX();
            float gy = story.getGuideY();
            float dx = px - gx;
            float dy = py - gy;
            float d = (float) Math.hypot(dx, dy);
            float minD = PLAYER_BODY_R + GUIDE_BODY_R;
            if (d < minD) {
                float ux = d < 0.001f ? 0f : dx / d;
                float uy = d < 0.001f ? 1f : dy / d;
                float push = minD - d;
                float nx = px + ux * push;
                float ny = py + uy * push;
                if (canStand(nx, ny)) {
                    px = nx;
                    py = ny;
                } else if (canStand(nx, py)) {
                    px = nx;
                } else if (canStand(px, ny)) {
                    py = ny;
                }
            }
        }

        // 2. Player <-> Enemies (push both out so neither tunnels through the other)
        for (Enemy e : enemies) {
            if (e.dead || e.dying || e.isAppearing()) continue;
            if (sharesNarrowPassage(px, py, e.x, e.y)) continue;
            float dx = px - e.x;
            float dy = py - e.y;
            float d = (float) Math.hypot(dx, dy);
            float minD = PLAYER_BODY_R + enemyBodyRadius(e);
            if (d < minD) {
                float ux = d < 0.001f ? 1f : dx / d;
                float uy = d < 0.001f ? 0f : dy / d;
                float overlap = minD - d + 0.5f; // small extra so they don't stick
                float pShift = overlap * 0.5f;
                float eShift = overlap * 0.5f;
                float wallR = enemyWallRadius(e);

                float enx = e.x - ux * eShift;
                float eny = e.y - uy * eShift;
                if (canStand(enx, eny, wallR)) {
                    e.x = enx;
                    e.y = eny;
                } else {
                    pShift = overlap; // enemy can't move, push player fully out
                }

                float pnx = px + ux * pShift;
                float pny = py + uy * pShift;
                if (canStand(pnx, pny)) {
                    px = pnx;
                    py = pny;
                } else if (canStand(pnx, py)) {
                    px = pnx;
                } else if (canStand(px, pny)) {
                    py = pny;
                }
            }
        }

        // 3. Enemy <-> Enemy
        for (int i = 0; i < enemies.size(); i++) {
            Enemy a = enemies.get(i);
            if (a.dead || a.dying || a.isAppearing()) continue;
            for (int j = i + 1; j < enemies.size(); j++) {
                Enemy b = enemies.get(j);
                if (b.dead || b.dying || b.isAppearing()) continue;
                float dx = a.x - b.x;
                float dy = a.y - b.y;
                float d = (float) Math.hypot(dx, dy);
                float minD = enemyBodyRadius(a) + enemyBodyRadius(b);
                if (d < minD) {
                    float ux = d < 0.001f ? ((i % 2 == 0) ? 1f : -1f) : dx / d;
                    float uy = d < 0.001f ? 0f : dy / d;
                    float half = (minD - d) * 0.5f;
                    float rA = enemyWallRadius(a);
                    float rB = enemyWallRadius(b);
                    if (canStand(a.x + ux * half, a.y + uy * half, rA)) {
                        a.x += ux * half;
                        a.y += uy * half;
                    }
                    if (canStand(b.x - ux * half, b.y - uy * half, rB)) {
                        b.x -= ux * half;
                        b.y -= uy * half;
                    }
                }
            }
        }
    }

    /** An enemy that is close enough hits the player (once per attack cooldown). */
    private void hurtPlayer(Enemy e) {
        if (e.attackCooldown > 0f) return;
        playerHp -= e.damage;
        e.attackCooldown = 58f / 60f;
        playerHurtTime = 12f / 60f;
        AudioManager.getInstance().playPlayerHurt();
        if (playerHp <= 0f) {
            playerHp = 0f;
            gameOver = true;
            if (!gameOverSoundPlayed) {
                AudioManager.getInstance().playGameOver();
                gameOverSoundPlayed = true;
            }
        }
    }

    /** One frame of a roaming small creature: it patrols / wanders / circles until it notices you, then chases in its own style. */
    private void updateRoamer(Enemy e, float dt, double dist) {
        SmallEnemyBrain brain = e.brain;
        int room = roomOf(e);
        boolean playerNearRoom = room < 0 || isPlayerNearArea(room, 16f);

        if (!playerNearRoom) {
            if (e.alerted) {
                e.alerted = false;
                e.alertTime = 0f;
                e.stuckTime = 0f;
                brain.calm();
            }
        } else if (!e.alerted && dist < StageConfig.ROAM_AGGRO && hasLineOfSight(e.x, e.y, px, py)) {
            e.alerted = true;
            e.alertTime = 0.5f;
            e.stuckTime = 0f;
            AudioManager.getInstance().playEnemyAlert();
        } else if (e.alerted && dist > StageConfig.ROAM_LEASH) {
            e.alerted = false;
            e.alertTime = 0f;
            e.stuckTime = 0f;
            brain.calm();
        }
        e.warn = false;
        float speed = 0.72f * 60f * e.speed;

        if (e.alerted && e.alertTime > 0f) {
            e.alertTime = Math.max(0f, e.alertTime - dt);
            e.action = "walk";
            e.facingLeft = px < e.x;
        } else if (e.alerted) {
            e.facingLeft = px < e.x;
            if (dist > e.reach) {
                e.action = "walk";
                brain.chase(dt, e.x, e.y, px, py, (float) dist, speed);
                e.warn = brain.isWindingUp();
                moveRoamer(e, dt);
                if (e.stuckTime > 1.2f && !hasLineOfSight(e.x, e.y, px, py)) {
                    e.alerted = false;
                    e.alertTime = 0f;
                    e.stuckTime = 0f;
                    brain.calm();
                }
            } else {
                e.action = "attack";
                e.stuckTime = 0f;
                hurtPlayer(e);
            }
        } else {
            e.action = "walk";
            if (room >= 0 && !brain.isReturning() && !brain.hasWaypoint()) {
                float[] spot = randomPointInArea(room);
                brain.setWaypoint(spot[0], spot[1]);
            }
            brain.idle(dt, e.x, e.y, speed);
            moveRoamer(e, dt);
            if (e.stuckTime > 1.0f) {
                brain.blocked();
                e.stuckTime = 0f;
            }
            if (brain.getMoveX() < -0.01f) e.facingLeft = true;
            else if (brain.getMoveX() > 0.01f) e.facingLeft = false;
        }
    }

    /** Moves a roaming creature where its brain wants to go, sliding along walls and respecting player collision. */
    private void moveRoamer(Enemy e, float dt) {
        float mx = e.brain.getMoveX();
        float my = e.brain.getMoveY();
        if (mx == 0f && my == 0f) {
            e.stuckTime = 0f;
            return;
        }
        float wallR = enemyWallRadius(e);
        float minPlayerD = PLAYER_BODY_R + enemyBodyRadius(e);
        float ox = e.x;
        float oy = e.y;
        float nx = e.x + mx;
        float ny = e.y + my;

        boolean hitsPlayer = Math.hypot(px - nx, py - ny) < minPlayerD
            && Math.hypot(px - nx, py - ny) < Math.hypot(px - ox, py - oy);

        if (hitsPlayer) {
            if (e.alerted) hurtPlayer(e);
            e.brain.blocked();
            e.stuckTime = 0f;
            return;
        }

        if (canStand(nx, ny, wallR)) {
            e.x = nx;
            e.y = ny;
        } else if (canStand(nx, e.y, wallR)) {
            e.x = nx;
        } else if (canStand(e.x, ny, wallR)) {
            e.y = ny;
        }

        double intended = Math.hypot(mx, my);
        double actual = Math.hypot(e.x - ox, e.y - oy);
        if (intended > 0.01 && actual < intended * 0.25) {
            e.brain.blocked();
            e.stuckTime += dt;
        } else {
            e.stuckTime = 0f;
        }

        if (!canStand(e.x, e.y, wallR)) {
            int[] safe = nearestWalkable((int) (e.x / TILE), (int) (e.y / TILE), wallR);
            e.x = safe[0] * TILE + 8f;
            e.y = safe[1] * TILE + 8f;
        }
    }

    /** XP and pesos: small creatures 20; each boss carries its own reward on BossType. */
    private int rewardFor(Enemy e) {
        if (!e.boss) return 20;
        BossType kind = BossType.byKey(e.type);
        return kind == null ? 20 : kind.reward;
    }

    private void giveReward(Enemy e) {
        int amount = rewardFor(e);
        story.state.coins += amount;
        pesos = story.state.coins;
        floatTexts.add(new FloatText(e.x, e.y - e.size * 0.9f, "+" + amount + " XP  +\u20B1" + amount));
        story.stats.addXp(amount, "kill");   // level 1 -> 2: 100 XP, 2 -> 3: 150 ... ; the story plays the level-up sound + sun burst
        syncLevelUps();                      // the LEVEL UP! window opens on the next frame
    }

    /** The player picked a stat in the LEVEL UP! window. */
    private void applyLevelUpChoice(LevelUpWindow.Choice choice) {
        String text;
        switch (choice) {
            case PHYSICAL_ATTACK:
                playerAtk += LevelUpWindow.ATK_BONUS;
                text = "+" + LevelUpWindow.ATK_BONUS + " ATK";
                break;
            case MANA_ATTACK:
                playerMatk += LevelUpWindow.MATK_BONUS;
                text = "+" + LevelUpWindow.MATK_BONUS + " MATK";
                break;
            default:
                playerMaxHp += LevelUpWindow.HP_BONUS;
                playerHp = Math.min(playerMaxHp, playerHp + LevelUpWindow.HP_BONUS);   // the new HP is filled in too
                text = "+" + LevelUpWindow.HP_BONUS + " HP";
                break;
        }
        pendingLevelUps = Math.max(0, pendingLevelUps - 1);
        levelUpWindow.close();   // if more level-ups are waiting, the window opens again next frame
        floatTexts.add(new FloatText(px, py - 36f, text));
        AudioManager.getInstance().playBtnSelect();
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
        boolean killed = e.takeDamage(damage);
        if (e.brain != null && !e.alerted && !e.dead && !e.isAppearing()) e.alerted = true;
        if (e.dead || e.isAppearing()) return;
        story.onEnemyHit();
        if (killed) {
            // Bosses and the small folklore creatures (balbal, berberoka, amalanhig)
            // all have Bestiary entries; unlock the card the first time each one falls.
            boolean newly = !e.finalBoss && WikiProgress.unlock(e.type);   // Argon has no Bestiary card
            if (newly && !inTutorialMap) {
                cardUnlockModal.open(e.type);
            }
            if (!e.finalBoss) giveReward(e);   // no XP / level-up window popping up in the middle of the ending
            story.onEnemyKilled(e.type);     // quest objectives, Norsh's goodbye after the first Tiyanak, "continue your journey"
            // 4th quest: any main-dungeon boss counts (not the tutorial Tiyanak)
            if (e.boss && !inTutorialMap && !e.finalBoss) {
                story.state.onBossDefeatedForQuests();
            }
            if (e.boss) tutorial.skip();     // the player is past the tutorial now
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
                () -> {
                    story.notifyBestiaryOpened();
                    db.setScreen(new WikiMenuScreen(db, 0, this::openPauseMenu));
                },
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
        return dungeonMap.getTileRegion(id);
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

    private static final String[] SAVED_ITEM_NAMES = {
        "Yellow Potion", "Itak", "Sibat", "SkyFlakes", "Buns", "Kape", "Siopao",
        "Balot", "Red Potion", "Green Potion", "Balisong", "Kalis", "Kampilan"
    };

    private GameSaveData createSaveData() {
        if (story == null || inventory == null) return null;
        GameSaveData data = new GameSaveData();
        data.dungeonStage = level; data.tutorialMap = inTutorialMap;
        data.playerLevel = story.stats.level; data.xp = story.stats.xp;
        data.hp = playerHp; data.maxHp = playerMaxHp; data.mp = playerMp;
        // The final-boss arena is its own map: its coordinates mean nothing in the dungeon, so no position is
        // stored there (0 = applySavedProgress keeps the normal spawn point).
        boolean inFinalBattle = inBossArena || finalPhase != FinalPhase.NONE;
        data.playerX = inFinalBattle ? 0f : px; data.playerY = inFinalBattle ? 0f : py;
        data.attack = playerAtk; data.magicAttack = playerMatk;
        data.coins = story.state.coins; data.enemiesDefeated = story.state.enemiesDefeated;
        data.playerName = story.state.playerName; data.named = story.state.named;
        data.difficulty = story.state.difficulty;
        data.questReceived = story.state.questReceived; data.questSeen = story.state.questSeen;
        data.rewardClaimed = story.state.rewardClaimed; data.scrollGiven = story.state.scrollGiven;
        data.followedGuide = story.state.followedGuide; data.exploredDungeon = story.state.exploredDungeon;
        data.firstEncounterReady = story.state.firstEncounterReady;
        data.journeyStarted = story.state.journeyStarted; data.journeyArea = story.state.journeyArea;
        data.journeyContinue = story.state.journeyContinue;
        data.merchantStarted = story.state.merchantStarted;
        data.merchantBought = story.state.merchantBought;
        data.merchantKills = story.state.merchantKills;
        data.merchantClaimed = story.state.merchantClaimed;
        data.merchantKillStart = story.state.merchantKillStart;
        data.hunterStarted = story.state.hunterStarted;
        data.hunterKills = story.state.hunterKills;
        data.hunterBoss = story.state.hunterBoss;
        data.hunterClaimed = story.state.hunterClaimed;
        data.hunterKillStart = story.state.hunterKillStart;
        data.itemNames = SAVED_ITEM_NAMES.clone(); data.itemCounts = new int[SAVED_ITEM_NAMES.length];
        for (int i = 0; i < SAVED_ITEM_NAMES.length; i++) data.itemCounts[i] = inventory.getCount(SAVED_ITEM_NAMES[i]);
        return data;
    }

    private void applySavedProgress(GameSaveData data) {
        if (data == null || story == null || inventory == null) return;
        story.stats.level = Math.max(1, data.playerLevel); story.stats.xp = Math.max(0, data.xp);
        knownLevel = story.stats.level;
        playerMaxHp = Math.max(BASE_HP, data.maxHp); playerHp = Math.max(0f, Math.min(playerMaxHp, data.hp));
        playerMp = Math.max(0f, Math.min(playerMaxMp, data.mp));
        if (data.playerX > 0f && data.playerY > 0f) { px = data.playerX; py = data.playerY; updateCamera(true); }
        playerAtk = Math.max(BASE_ATK, data.attack); playerMatk = Math.max(BASE_MATK, data.magicAttack);
        story.state.coins = Math.max(0, data.coins); pesos = story.state.coins;
        story.state.enemiesDefeated = Math.max(0, data.enemiesDefeated);
        if (data.playerName != null) story.state.playerName = data.playerName;
        story.state.named = data.named; if (data.difficulty != null) story.state.difficulty = data.difficulty;
        story.state.questReceived = data.questReceived; story.state.questSeen = data.questSeen;
        story.state.rewardClaimed = data.rewardClaimed; story.state.scrollGiven = data.scrollGiven;
        story.state.followedGuide = data.followedGuide; story.state.exploredDungeon = data.exploredDungeon;
        story.state.firstEncounterReady = data.firstEncounterReady;
        story.state.journeyStarted = data.journeyStarted; story.state.journeyArea = data.journeyArea;
        story.state.journeyContinue = data.journeyContinue;
        story.state.merchantStarted = data.merchantStarted;
        story.state.merchantBought = data.merchantBought;
        story.state.merchantKills = data.merchantKills;
        story.state.merchantClaimed = data.merchantClaimed;
        story.state.merchantKillStart = Math.max(0, data.merchantKillStart);
        story.state.hunterStarted = data.hunterStarted;
        story.state.hunterKills = data.hunterKills;
        story.state.hunterBoss = data.hunterBoss;
        story.state.hunterClaimed = data.hunterClaimed;
        story.state.hunterKillStart = Math.max(0, data.hunterKillStart);
        if (data.itemNames != null && data.itemCounts != null) {
            for (int i = 0; i < Math.min(data.itemNames.length, data.itemCounts.length); i++) {
                String name = data.itemNames[i]; int target = Math.max(0, data.itemCounts[i]);
                int current = inventory.getCount(name);
                if (target > current) inventory.addItem(name, target - current);
                else if (current > target) inventory.removeItem(name, current - target);
            }
        }
    }

    private void saveProgressAsync() {
        if (progressSaveRunning || DatabaseManager.getActiveUsername() == null) return;
        final GameSaveData data = createSaveData();
        if (data == null) return;
        final String json = new Json().toJson(data);
        progressSaveRunning = true;
        Thread thread = new Thread(() -> {
            DatabaseManager.savePlayerProgress(json);
            Gdx.app.postRunnable(() -> progressSaveRunning = false);
        }, "DungeonBound-Progress-Save");
        thread.setDaemon(true); thread.start();
    }

    private void saveProgressNow() {
        if (DatabaseManager.getActiveUsername() == null) return;
        GameSaveData data = createSaveData();
        if (data != null) DatabaseManager.savePlayerProgress(new Json().toJson(data));
    }

    @Override
    public void show() {
        InputMultiplexer input = new InputMultiplexer();
        input.addProcessor(story.input()); // dialogue, quest panel and shop (first, so they get the taps)
        input.addProcessor(buttons); // sword / fireball buttons
        input.addProcessor(new InputAdapter() {
            @Override
            public boolean scrolled(float amountX, float amountY) {
                setZoom(zoom * (amountY < 0f ? 1.12f : 1f / 1.12f));
                return true;
            }
        });
        Gdx.input.setInputProcessor(input);
        if (DungeonBound.consumeGameReset()) {
            story.state.difficulty = DungeonBound.getDifficultyPref();
            playerMaxHp = getBaseMaxHp();
            playerHp = playerMaxHp;
            playerAtk = getBaseAtk();
            playerMatk = getBaseMatk();
            playerMp = playerMaxMp;
            fireCooldown = 0f;
            story.stats.level = 1;
            story.stats.xp = 0;
            knownLevel = 1;
            story.state.coins = 0;
            pesos = 0;
            pendingLevelUps = 0;
            levelUpWindow.close();
            floatTexts.clear();
            fireballs.clear();
            gameWon = false;
            gameOver = false;
            gameOverSoundPlayed = false;
            victorySoundPlayed = false;
            lowHpSfxCooldown = 0f;
            tutorialBossDefeated = false;
            beginLevel(0);
            if (!inTutorialMap && level == StageConfig.WITH_BOSS_STAGE) spawnStageSmalls(level);
        }
        if (DungeonBound.consumeTutorialReplay()) {
            story.replayTutorial();
        } else if (inTutorialMap && (loadedProgress == null || !loadedProgress.named)) {
            story.startIntroOnce();
        }
        // Start battle BGM + ambience when entering GameScreen
        AudioManager.getInstance().playMusic("audio/bgm_battle.wav", true, 0.65f);
        AudioManager.getInstance().playAmbience("audio/amb_crickets.wav", true, 0.4f);
    }

    /** Draw enemies, the player, and Norsh from back to front (smaller feet-y first). */
    private void renderActorsByDepth() {
        depthOrder.clear();
        for (int i = 0; i < enemies.size(); i++) {
            if (!enemies.get(i).dead) depthOrder.add(new int[]{0, i});
        }
        depthOrder.add(new int[]{1, 0});
        if (story.isGuideDrawable(level)) depthOrder.add(new int[]{2, 0});
        depthOrder.sort((a, b) -> Float.compare(depthFeetY(a), depthFeetY(b)));
        for (int[] o : depthOrder) {
            if (o[0] == 0) drawEnemySprite(enemies.get(o[1]));
            else if (o[0] == 1) drawPlayerSprite();
            else story.drawGuide(batch, worldHeight, smallFont, px, py, level);
        }
    }

    private float depthFeetY(int[] o) {
        if (o[0] == 0) return enemies.get(o[1]).y;
        if (o[0] == 1) return py;
        return story.getGuideY();
    }

    private void drawEnemySprite(Enemy e) {
        if (e.finalBoss) {
            drawArgon(e);
            return;
        }
        boolean flip = e.facingLeft;
        TextureRegion[] anim;
        if (e.dying) anim = e.die;
        else if (e.action.equals("attack")) anim = flip ? e.attackL : e.attackR;
        else anim = flip ? e.walkL : e.walkR;

        TextureRegion im = getAnimFrame(anim, e.dying ? e.deathTime : e.animTime, e.dying ? 13f : 11f);
        float size = e.size;
        float fade = e.isAppearing() ? e.appear / e.appearTime : 1f;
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
        float dy = toWorldY(e.y - drawH + 7f, drawH) - (1f - fade) * 10f;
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

        // Boss HP is only on the top InfoPanel — no floating bar above the boss (avoids double HUD).
        // Small enemies keep their world-space HP bars.
        if (!e.dying && !e.isAppearing() && !e.boss) {
            float barW = e.size * 0.9f;
            float barX = e.x - barW / 2f;
            float barY = dy + drawH + 2f;
            drawRect(barX, barY, barW, 5f, new Color(25f / 255f, 15f / 255f, 15f / 255f, 1f));
            drawRect(barX, barY, barW * Math.max(0f, e.hp / e.maxHp), 5f,
                new Color(190f / 255f, 45f / 255f, 38f / 255f, 1f));
            if ((e.alerted && e.alertTime > 0f) || e.warn) {
                smallFont.setColor(new Color(1f, 220f / 255f, 90f / 255f, 1f));
                smallFont.draw(batch, "!", e.x - 2f, dy + drawH + 17f);
            }
        } else if (!e.dying && !e.isAppearing() && e.boss && ((e.alerted && e.alertTime > 0f) || e.warn)) {
            // Keep the "!" alert only for bosses
            smallFont.setColor(new Color(1f, 220f / 255f, 90f / 255f, 1f));
            smallFont.draw(batch, "!", e.x - 2f, dy + drawH + 17f);
        }
    }

    private void drawPlayerSprite() {
        boolean consuming = consumeAnimTime > 0f && consumeAnimKey != null
                && consumeFrames.containsKey(consumeAnimKey);
        boolean idle = !consuming && playerAttackTime <= 0f && !playerMoving;
        boolean customWeapon = inventory != null && inventory.getEquippedWeapon() != null;
        boolean weaponAttack = !consuming && playerAttackTime > 0f && customWeapon;

        // ---- Consumable eat/drink animation (same 258x180 / feet anchor as weapon sheets) ----
        if (consuming) {
            TextureRegion[] cAnim = consumeFrames.get(consumeAnimKey);
            float elapsed = Math.max(0f, consumeAnimDuration - consumeAnimTime);
            int cIdx = Math.min(cAnim.length - 1, consumeFrameAt(consumeAnimKey, elapsed));
            TextureRegion cFrame = cAnim[cIdx];
            float ph = 58f;
            float pw = ph * (258f / 180f);
            drawnPlayerFrame = cFrame;
            drawnPlayerW = pw;
            drawnPlayerH = ph;
            story.renderWorldBehindPlayer(batch, worldHeight, px, py);
            if (cFrame != null) {
                float drawX = px - pw / 2f;
                float drawY = toWorldY(py - ph + 7f, ph);
                batch.draw(cFrame, drawX, drawY, pw, ph);
            }
            return;
        }

        // Resolve equipped weapon attack strip (full body + weapon, 258x180 frames)
        TextureRegion[] weaponAnim = null;
        boolean mirrorWeapon = false;
        if (customWeapon) {
            String id = inventory.getEquippedWeapon().trim().toLowerCase(Locale.ROOT);
            boolean faceLeft = facing == 2;
            weaponAnim = weaponFrames.get(id + (faceLeft ? "_left" : "_right"));
            if (weaponAnim == null) {
                weaponAnim = weaponFrames.get(id + "_left");
                mirrorWeapon = !faceLeft;
            }
        }

        TextureRegion[] pAnim;
        if (playerAttackTime > 0f && !customWeapon) {
            pAnim = playerFrames.get(facing == 2 ? "swordLeft" : "swordRight");
        } else if (weaponAttack && weaponAnim != null && weaponAnim.length > 0) {
            pAnim = weaponAnim;
        } else {
            pAnim = playerFrames.get(WALK_KEY[facing]);
        }

        // Elapsed time into the current swing (uses the swing's own total duration)
        float pTime = playerAttackTime > 0f
            ? Math.max(0f, playerAttackDuration - playerAttackTime)
            : playerAnimTime;
        float pFps = playerAttackTime > 0f ? 14f : 10f;
        TextureRegion pFrame;
        int pIdx = 0;
        float idleShade = 1f;
        if (idle) {
            TextureRegion[] idleFrames = playerFrames.get(WALK_KEY[facing]);
            pIdx = Math.min(IDLE_FRAME[facing], idleFrames.length - 1);
            pFrame = idleFrames[pIdx];
            idleShade = 1f - 0.10f * (0.5f - 0.5f * (float) Math.cos(playerIdleTime * 2.2f));
        } else if (weaponAttack && weaponAnim != null && weaponAnim.length > 0) {
            // Full-body weapon attack strip — frame from per-weapon timing table
            String wid = inventory.getEquippedWeapon().trim().toLowerCase(Locale.ROOT);
            pIdx = Math.min(weaponAnim.length - 1, weaponFrameAt(wid, pTime));
            pFrame = weaponAnim[pIdx];
        } else {
            pFrame = getAnimFrame(pAnim, pTime, pFps);
            if (pAnim != null && pAnim.length > 0) pIdx = ((int) (pTime * pFps)) % pAnim.length;
        }

        float feetOffX = 0f, feetOffY = 0f;
        if (!(playerAttackTime > 0f && !customWeapon) && !weaponAttack) {
            float[] sy = feetShiftY.get(WALK_KEY[facing]);
            Float sx = feetShiftX.get(WALK_KEY[facing]);
            if (sy != null && pIdx < sy.length) feetOffY = sy[pIdx];
            if (sx != null) feetOffX = sx;
        }

        // Weapon attack strips are 258x180 (feet near y=155). Scale so body height
        // roughly matches the normal 46px walk sprite while preserving aspect.
        float pw, ph;
        if (weaponAttack) {
            ph = 58f;
            pw = ph * (258f / 180f); // ~83 world units wide
        } else if (playerAttackTime > 0f && !customWeapon) {
            pw = 50f;
            ph = 50f;
        } else {
            pw = 34f;
            ph = 46f;
        }

        drawnPlayerFrame = pFrame;
        drawnPlayerW = pw;
        drawnPlayerH = ph;
        story.renderWorldBehindPlayer(batch, worldHeight, px, py);
        if (pFrame != null) {
            if (playerHurtTime > 0f) batch.setColor(1f, 0.55f, 0.55f, 1f);
            else if (idleShade < 1f) batch.setColor(idleShade, idleShade, idleShade, 1f);
            float drawX = px - pw / 2f + feetOffX;
            float drawY = toWorldY(py - ph + 7f, ph) + feetOffY;
            if (weaponAttack && mirrorWeapon) {
                batch.draw(pFrame, drawX + pw, drawY, -pw, ph);
            } else {
                batch.draw(pFrame, drawX, drawY, pw, ph);
            }
            batch.setColor(Color.WHITE);
        }

        // Idle/walk: no separate weapon overlay. These sheets are full-body attack
        // animations (character + weapon). Showing frame 0 scaled down would draw a
        // miniature character in the hand. Attack visuals come from the strip above.
    }

    @Override
    public void render(float delta) {
        float dt = Math.min(delta, 1f / 30f);
        AudioManager.getInstance().update(dt);
        updateGame(dt);
        progressSaveTimer += dt;
        if (progressSaveTimer >= 12f) {
            progressSaveTimer = 0f;
            saveProgressAsync();
        }

        // Story eye-open: world + intro dialogue are already running underneath the lids
        if (!storyEyeDone) {
            storyEyeOpen = Math.min(1f, storyEyeOpen + dt / STORY_EYE_TIME);
            if (storyEyeOpen >= 0.999f) {
                storyEyeOpen = 1f;
                storyEyeDone = true;
            }
        }

        Gdx.gl.glClearColor(0f, 0f, 0f, 1f);
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT);

        // ---- World pass
        worldViewport.apply();
        batch.setProjectionMatrix(worldCam.combined);
        batch.begin();
        batch.setColor(Color.WHITE);   // scene2d (the story Stage) leaves the batch tinted; the closed quest banner is alpha 0 and made the map vanish

        dungeonMap.render(batch, this::toWorldY);

        int[] area = inBossArena ? BossArena.AREA : (inTutorialMap ? TUTORIAL_AREA : StageConfig.AREAS[level]);
        drawRect(area[0] * TILE, toWorldY((area[1] + area[3]) * TILE, 0f),
            area[2] * TILE, area[3] * TILE, new Color(230f / 255f, 180f / 255f, 80f / 255f, 18f / 255f));

        for (Door d : doors) {
            if (!isPlayerUnderDoor(d)) {
                renderDoor(d);
            }
        }

        // Feet y (larger = closer to the camera). Whoever is in front is drawn last,
        // so a tall sprite behind you no longer paints over your head, and you no longer paint over a boss's face.
        renderActorsByDepth();

        for (Door d : doors) {
            if (isPlayerUnderDoor(d)) {
                renderDoor(d);
            }
        }

        for (FloatText ft : floatTexts) {
            float a = Math.max(0f, 1f - ft.time / 1.4f);
            HudStyle.setPx(uiFont, 12f);
            HudStyle.drawCentered(batch, uiFont, ft.text, ft.x, worldHeight - ft.y + ft.time * 22f,
                new Color(1f, 0.86f, 0.40f, a));
        }

        fireballs.render(batch, worldHeight);

        TextureRegion[] downFrames = playerFrames.get("down");
        TextureRegion flashFrame = drawnPlayerFrame != null ? drawnPlayerFrame
            : (downFrames != null && downFrames.length > 0 ? downFrames[0] : null);
        // Level-up flash on the player. Norsh is drawn inside renderActorsByDepth, in feet order.
        story.renderWorld(batch, worldHeight, flashFrame, smallFont, px, py, level, drawnPlayerW, drawnPlayerH);

        batch.end();

        if (inTutorialMap && portalOpen > 0f) drawPortal(PORTAL_X, PORTAL_Y, portalOpen);
        if (!inBossArena && finalPortalOpen > 0f) drawPortal(finalPortalX, finalPortalY, finalPortalOpen);
        if (inBossArena) drawFinalEffects();

        // interactive tutorial in the world: key-cap above the player, arrow on Norsh / the door
        if (story.isIntroDone() && !story.blocksGame() && tutorial.isActive()) {
            shape.setProjectionMatrix(worldCam.combined);
            tutorial.renderWorldPrompt(shape, batch, uiFont, px, worldHeight - py + 52f);
            if (tutorial.wantsGuideMarker() && story.getGuideX() >= 0f) {
                tutorial.renderMarker(shape, story.getGuideX(), worldHeight - story.getGuideY() + 72f);
            } else if (tutorial.wantsDoorMarker()) {
                Door target = null;   // the closed door nearest to the current boss room
                double bestD = Double.MAX_VALUE;
                float roomX = (StageConfig.AREAS[level][0] + StageConfig.AREAS[level][2] / 2f) * TILE;
                float roomY = (StageConfig.AREAS[level][1] + StageConfig.AREAS[level][3] / 2f) * TILE;
                for (Door d : doors) {
                    if (d.open >= 1f) continue;
                    double dd = Math.hypot(d.x + d.w / 2f - roomX, d.y + d.h / 2f - roomY);
                    if (dd < bestD) { bestD = dd; target = d; }
                }
                if (target != null) tutorial.renderMarker(shape, target.x + target.w / 2f, worldHeight - target.y + 14f);
            }
        }

        // ---- HUD pass
        hudViewport.apply();
        batch.setProjectionMatrix(hudCam.combined);
        shape.setProjectionMatrix(hudCam.combined);
        float hw = hudViewport.getWorldWidth();
        float hh = hudViewport.getWorldHeight();

        if (!inTutorialMap && (!inBossArena || finalBossRef != null)) {
            boolean bossAwake = false;
            for (Enemy e : enemies) {
                if (!e.boss || e.dead || e.isAppearing()) continue;
                if (e.alerted || Math.hypot(px - e.x, py - e.y) <= 330.0) {
                    bossAwake = true;
                    break;
                }
            }
            int remaining = 0;
            for (Enemy e : enemies) {
                if (!e.dead && !e.dying) remaining++;
            }
            String currentBoss = inBossArena ? BossType.ARGON.displayName
                : (level < BossType.count() ? BossType.ofStage(level).displayName : "Boss");
            String bKey = level < BossType.count() ? BossType.ofStage(level).key : "aswang";
            TextureRegion bossPortrait = inBossArena
                ? (argon != null ? argon.walk[ArgonSprites.DOWN][0] : null)
                : (enemyAtlas != null ? enemyAtlas.findRegion(bKey + "_walkL") : null);
            if (bossPortrait == null && enemyAtlas != null) {
                bossPortrait = enemyAtlas.findRegion(bKey + "_walkR");
            }
            infoPanel.update(delta, bossAwake, hw, hh);
            infoPanel.render(shape, batch, hudFont, smallFont, currentBoss, bossPortrait, playerAtk, playerMatk, remaining);
        }

        if (DungeonBound.getControlSchemePref() == DungeonBound.ControlScheme.TOUCH) {
            joystick.render(shape);                                              // bottom left
            buttons.render(shape, batch, attackCooldown > 0f, fireCooldown / FIRE_COOLDOWN); // bottom right
        }
        // Difficulty badge only after the player actually picks Easy/Normal/Hard
        String hudDiff = (story != null && story.isDifficultyChosen()) ? story.state.difficulty : null;
        playerHud.render(shape, batch, portrait, Math.round(playerHp), playerMaxHp,
            Math.round(playerMp), Math.round(playerMaxMp), story.state.coins,
            story.stats.level, story.stats.xp, story.stats.xpToNext(), hudDiff);      // upper left
        inventory.render(shape, batch, hw, hh);                              // bag icon below the profile
        story.renderHud(shape, batch, uiFont);

        batch.begin();
        drawOverlays();    // level banner, game over / win screen
        batch.end();

        if (story.isIntroDone() && !story.blocksGame()) tutorial.render(shape, batch, uiFont, hudViewport);   // step banner (top centre)
        story.renderStage();                                                 // dialogue, quest panel, shop, teleport
        story.renderControlsOverlay(shape, batch, uiFont); // controls card ON TOP of dialogue stage
        batch.setColor(Color.WHITE);                                         // undo the tint scene2d leaves behind

        levelUpWindow.render(shape, batch);                                  // LEVEL UP! window, on top of everything
        cardUnlockModal.render(shape, batch, titleFont, hudFont, hw, hh);    // Creature card unlock visual modal on top

        // Pikit-mulat over the live story world (not the loading art)
        drawStoryEyelids(hw, hh);
        drawFinalOverlays(hw, hh);                                           // fade to black, orb flash, ending card
    }

    /**
     * Black lids that pull apart so the player "wakes into" the story room + intro dialogue.
     * Drawn last so it covers world, HUD, and dialogue while opening.
     */
    private void drawStoryEyelids(float hw, float hh) {
        if (storyEyeDone || storyEyeOpen >= 0.995f) return;

        // Multi-blink: close → open → close → open → fully open (pikit-mulat-pikit-mulat)
        float t = storyEyeOpen; // 0..1 over STORY_EYE_TIME
        float closed;
        if (t < 0.12f) {                          // start closed, first open
            closed = 1f - (t / 0.12f);
        } else if (t < 0.22f) {                    // blink shut
            closed = (t - 0.12f) / 0.10f;
        } else if (t < 0.38f) {                    // open
            closed = 1f - (t - 0.22f) / 0.16f;
        } else if (t < 0.50f) {                    // second blink shut
            closed = (t - 0.38f) / 0.12f;
        } else {                                   // final open
            float u = (t - 0.50f) / 0.50f;
            closed = 1f - Interpolation.pow2Out.apply(Math.min(1f, u));
        }
        closed = MathUtils.clamp(closed, 0f, 1f);
        float lidH = hh * 0.55f * closed;
        if (lidH < 0.5f) return;

        hudViewport.apply();
        shape.setProjectionMatrix(hudCam.combined);
        Gdx.gl.glEnable(GL20.GL_BLEND);
        Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
        shape.begin(ShapeRenderer.ShapeType.Filled);
        shape.setColor(0f, 0f, 0f, 1f);
        shape.rect(0f, hh - lidH, hw, lidH + 2f);
        shape.rect(0f, 0f, hw, lidH + 2f);
        float band = Math.min(40f, Math.max(10f, lidH * 0.4f));
        if (band > 1f) {
            shape.setColor(0f, 0f, 0f, 0.6f);
            shape.rect(0f, hh - lidH - band, hw, band);
            shape.rect(0f, lidH, hw, band);
            shape.setColor(0f, 0f, 0f, 0.28f);
            float band2 = band * 0.7f;
            shape.rect(0f, hh - lidH - band - band2, hw, band2);
            shape.rect(0f, lidH + band, hw, band2);
        }
        shape.end();
        shape.setColor(Color.WHITE);
    }


    // =====================================================================================
    //  FINAL BATTLE:  portal (Tikbalang chamber) -> Boss_Map arena -> dark orb -> Argon -> ending
    // =====================================================================================

    /** The last dungeon boss (Tikbalang) fell: a portal to the final battle opens where it stood. */
    private void openFinalPortal(float bossX, float bossY) {
        int[] safe = nearestWalkable((int) (bossX / TILE), (int) (bossY / TILE), 8f);
        finalPortalX = safe[0] * TILE + 8f;
        finalPortalY = safe[1] * TILE + 8f;
        finalPortalOpen = 0.01f;
        finalPortalArmed = false;
        portalAnim = 0f;
        bannerText = Lang.isTL() ? "BUMUKAS ANG PORTAL" : "A PORTAL HAS OPENED";
        stageBanner = 3.2f;
        AudioManager.getInstance().playLevelUp();
        AudioManager.getInstance().playDoorOpen();
    }

    /** Per-frame work of the portal: it grows open, arms itself once the player steps away, then swallows the player. */
    private void updateFinalPortal(float dt) {
        if (finalPortalOpen <= 0f || inBossArena) return;
        portalAnim += dt;
        finalPortalOpen = Math.min(1f, finalPortalOpen + dt / 1.2f);
        double d = Math.hypot(px - finalPortalX, py - finalPortalY);
        if (finalPortalOpen >= 1f && d > 40.0) finalPortalArmed = true;   // never triggers while the player is still standing on it
        if (finalPortalArmed && d < 14.0 && !finalTransition) {
            finalTransition = true;
            AudioManager.getInstance().playEnemyAlert();
            fadeTo(1f, 1.3f, () -> {
                enterBossArena();
                fadeTo(0f, 1.0f, () -> finalTransition = false);
            });
        }
    }

    private void fadeTo(float target, float speed, Runnable done) {
        fadeTarget = target;
        fadeSpeed = speed;
        fadeDone = done;
    }

    private void updateFade(float dt) {
        if (fade != fadeTarget) {
            float step = fadeSpeed * dt;
            fade = fade < fadeTarget ? Math.min(fadeTarget, fade + step) : Math.max(fadeTarget, fade - step);
            if (fade == fadeTarget && fadeDone != null) {
                Runnable r = fadeDone;
                fadeDone = null;
                r.run();                      // may start the next fade
            }
        }
        if (flashAlpha > 0f) flashAlpha = Math.max(0f, flashAlpha - dt * 1.1f);
    }

    /** Switches to the Boss_Map arena: new map, player at the south end, and the black orb starts to float. */
    private void enterBossArena() {
        inBossArena = true;
        finalPortalOpen = 0f;
        finalPortalArmed = false;
        if (argon == null) argon = new ArgonSprites();
        if (arenaAtlas == null) arenaAtlas = getTex(BossArena.TILES);
        dungeonMap.setTileAtlas(arenaAtlas);
        dungeonMap.loadBossArena();
        mapWidth = dungeonMap.getMapWidth();
        mapHeight = dungeonMap.getMapHeight();
        worldHeight = mapHeight * TILE;
        doors.clear();
        promptDoor = null;
        enemies.clear();
        fireballs.clear();
        bolts.clear();
        floatTexts.clear();
        gameOver = false;
        gameOverSoundPlayed = false;
        gameWon = false;
        finalEnded = false;
        finalBossRef = null;
        bannerText = null;
        stageBanner = 0f;
        int[] start = nearestWalkable(BossArena.PLAYER_START[0], BossArena.PLAYER_START[1], PLAYER_BODY_R);
        px = start[0] * TILE + 8f;
        py = start[1] * TILE + 8f;
        facing = 0;                                   // looking up, toward the orb
        playerHp = Math.min(playerMaxHp, playerHp + playerMaxHp * BossArena.ENTER_HEAL_FRACTION);
        playerMp = playerMaxMp;
        zoom = 1.0f;                                  // updateCamera pushes it up to the arena's close-up fit
        int[] orbTile = nearestWalkable(BossArena.ORB_TILE[0], BossArena.ORB_TILE[1], 8f);
        orb = new DarkOrb(orbTile[0] * TILE + 8f, orbTile[1] * TILE + 8f, random);
        finalPhase = FinalPhase.ORB;
        updateCamera(true);
    }

    /** After a game over inside the arena: back to full HP and the beginning of the final battle (not the whole dungeon). */
    private void retryFinalBattle() {
        playerHp = playerMaxHp;
        playerMp = playerMaxMp;
        fireCooldown = 0f;
        fade = 0f;
        fadeTarget = 0f;
        fadeDone = null;
        finalTransition = false;
        AudioManager.getInstance().playMusic("audio/bgm_battle.wav", true, 0.65f);
        enterBossArena();
    }

    /** Back to the main dungeon map (the whole game restarts after the final battle). */
    private void leaveBossArena() {
        if (!inBossArena && finalPhase == FinalPhase.NONE && finalPortalOpen <= 0f) return;
        boolean wasInArena = inBossArena;
        inBossArena = false;
        finalPhase = FinalPhase.NONE;
        finalPortalOpen = 0f;
        finalPortalArmed = false;
        finalTransition = false;
        fade = 0f;
        fadeTarget = 0f;
        fadeDone = null;
        flashAlpha = 0f;
        bannerText = null;
        orb = null;
        bolts.clear();
        finalBossRef = null;
        finalEnded = false;
        endingCard.reset();
        if (wasInArena) {
            zoom = 1.0f;
            loadMap();                                // the arena replaced the dungeon map: load it again
        }
    }

    /** The orb's shots become real bolts aimed at the player. */
    private void orbShoot(float fromX, float fromY, boolean triple) {
        float ang = (float) Math.atan2((py - 8f) - fromY, px - fromX);
        float dmg = 5f * getEnemyDamageMultiplier();
        bolts.spawn(fromX, fromY, ang, 120f, dmg);
        if (triple) {
            bolts.spawn(fromX, fromY, ang + 0.35f, 120f, dmg);
            bolts.spawn(fromX, fromY, ang - 0.35f, 120f, dmg);
        }
    }

    /** Argon steps out of the shattered orb (he fades in; the dialogue starts when he is fully there). */
    private void spawnFinalBoss() {
        BossType kind = BossType.ARGON;
        int[] safe = nearestWalkable(BossArena.BOSS_TILE[0], BossArena.BOSS_TILE[1], 7f);
        Enemy boss = new Enemy(kind.key, safe[0] * TILE + 8f, safe[1] * TILE + 8f);
        boss.boss = true;
        boss.finalBoss = true;
        boss.name = kind.displayName;
        boss.maxHp = boss.hp = kind.hp * getEnemyHpMultiplier();
        boss.damage = kind.damage * getEnemyDamageMultiplier();
        boss.size = kind.size;
        boss.reach = kind.reach;
        boss.speed = kind.speed;
        boss.appearTime = 1.6f;
        boss.alerted = false;               // waits (and cannot be hurt) until the speech is over
        boss.dir = ArgonSprites.DOWN;
        enemies.add(boss);
        finalBossRef = boss;
    }

    /** Drives the final battle from the orb to the ending card. Runs every unpaused frame while in the arena. */
    private void updateFinalSequence(float dt) {
        if (!inBossArena) return;
        bolts.update(dt, boltWorld);
        switch (finalPhase) {
            case ORB:
                orb.update(dt, px, py, orbShooter);
                if (orb.pollShatterBurst()) {          // the sphere bursts: flash, and Argon appears from it
                    flashAlpha = 1f;
                    AudioManager.getInstance().playEnemyAlert();
                    spawnFinalBoss();
                    finalPhase = FinalPhase.SPAWNING;
                }
                break;
            case SPAWNING:
                orb.update(dt, px, py, orbShooter);    // the shards keep flying
                if (finalBossRef != null && !finalBossRef.isAppearing()) {
                    story.startFinalIntro();
                    finalPhase = FinalPhase.INTRO;
                }
                break;
            case INTRO:
                orb.update(dt, px, py, orbShooter);
                if (story.isFinalIntroDone()) {        // "[BOSS BATTLE BEGINS]"
                    finalPhase = FinalPhase.FIGHT;
                    finalBossRef.alerted = true;
                    finalBossRef.alertTime = 0.5f;
                    bannerText = Lang.isTL() ? "SIMULA NA ANG LABAN SA BOSS" : "BOSS BATTLE BEGINS";
                    stageBanner = 2.6f;
                }
                break;
            case FIGHT:
                if (finalBossRef != null && finalBossRef.dying && finalBossRef.downed) {
                    bolts.clear();
                    if (!victorySoundPlayed) {
                        AudioManager.getInstance().playVictory();
                        victorySoundPlayed = true;
                    }
                    story.startFinalOutro();
                    finalPhase = FinalPhase.OUTRO;
                }
                break;
            case OUTRO:
                if (story.isFinalBossVanishing() && finalBossRef != null) finalBossRef.vanishing = true;
                if (story.isFinalOutroDone()) {        // silence, then the screen slowly fades to black
                    finalPhase = FinalPhase.FADING;
                    endingDelay = 1.6f;
                }
                break;
            case FADING:
                endingDelay -= dt;
                if (endingDelay <= 0f && fadeTarget != 1f) {
                    fadeTo(1f, 0.4f, () -> {
                        finalPhase = FinalPhase.ENDING;
                        finalEnded = true;
                        gameWon = true;                // the usual R / ESC handling takes over after the ending card
                        endingCard.start();
                    });
                }
                break;
            default:
                break;
        }
    }

    /** Argon's brain: waits during the speech, then chases, hits in melee, fires volleys, and enrages at half HP. */
    private void updateFinalBoss(Enemy e, float dt, double dist) {
        if (!e.alerted) {                       // standing still until the dialogue is over
            e.action = "walk";
            return;
        }
        float ddx = px - e.x, ddy = py - e.y;
        e.facingLeft = ddx < 0f;
        e.dir = Math.abs(ddx) > Math.abs(ddy)
            ? (ddx < 0f ? ArgonSprites.LEFT : ArgonSprites.RIGHT)
            : (ddy < 0f ? ArgonSprites.UP : ArgonSprites.DOWN);

        if (!e.enraged && e.hp <= e.maxHp * 0.5f) {      // phase 2
            e.enraged = true;
            e.speed *= 1.3f;
            e.damage *= 1.2f;
            e.specialTimer = 0.6f;
            bannerText = Lang.isTL() ? "GALIT NA GALIT NA SI ARGON!" : "ARGON IS ENRAGED!";
            stageBanner = 2.4f;
            AudioManager.getInstance().playEnemyAlert();
        }
        if (e.alertTime > 0f) {                 // short "!" before the fight starts
            e.alertTime = Math.max(0f, e.alertTime - dt);
            e.action = "walk";
            return;
        }
        if (e.castTime > 0f) {                  // stands still while casting a volley
            e.castTime -= dt;
            e.action = "attack";
            return;
        }
        e.specialTimer -= dt;
        if (e.specialTimer <= 0f) {
            castVolley(e);
            return;
        }

        float wallR = enemyWallRadius(e);
        double minBodyDist = PLAYER_BODY_R + enemyBodyRadius(e);
        if (dist > e.reach) {
            e.action = "walk";
            float vx = (px - e.x) / (float) dist;
            float vy = (py - e.y) / (float) dist;
            float step = 0.72f * 60f * dt * e.speed;
            float nx = e.x + vx * step;
            float ny = e.y + vy * step;
            if (Math.hypot(px - nx, py - ny) >= minBodyDist) {
                if (canStand(nx, ny, wallR)) {
                    e.x = nx;
                    e.y = ny;
                } else if (canStand(nx, e.y, wallR)) {
                    e.x = nx;
                } else if (canStand(e.x, ny, wallR)) {
                    e.y = ny;
                }
            }
            if (!canStand(e.x, e.y, wallR)) {
                int[] safe = nearestWalkable((int) (e.x / TILE), (int) (e.y / TILE), wallR);
                e.x = safe[0] * TILE + 8f;
                e.y = safe[1] * TILE + 8f;
            }
        } else {
            e.action = "attack";
            hurtPlayer(e);
        }
    }

    /** A fan of dark bolts at the player; once enraged it is wider and every other cast adds a ring. */
    private void castVolley(Enemy e) {
        e.volleyCount++;
        e.castTime = 0.55f;
        e.specialTimer = e.enraged ? 2.4f : 3.6f;
        e.action = "attack";
        float sx = e.x, sy = e.y - 28f;                       // from the chest
        float speed = 150f;
        float dmg = 6f * getEnemyDamageMultiplier() * (e.enraged ? 1.2f : 1f);
        float base = (float) Math.atan2((py - 8f) - sy, px - sx);
        int shots = e.enraged ? 5 : 3;
        for (int i = 0; i < shots; i++) {
            bolts.spawn(sx, sy, base + (i - (shots - 1) / 2f) * 0.28f, speed, dmg);
        }
        if (e.enraged && e.volleyCount % 2 == 0) {
            for (int i = 0; i < 8; i++) bolts.spawn(sx, sy, 0.2f + i * (MathUtils.PI2 / 8f), speed * 0.8f, dmg);
        }
        AudioManager.getInstance().playEnemyAlert();
    }

    /** Argon after the last hit: falls to the ground, stays there during the speech, then fades away. */
    private void updateFinalBossEnding(Enemy e, float dt) {
        if (e.deathTime > 0.65f) e.downed = true;
        if (e.vanishing) {
            e.vanish = Math.min(1f, e.vanish + dt / 1.6f);
            if (e.vanish >= 1f) {
                e.dead = true;
                story.notifyFinalBossGone();
            }
        }
    }

    /** Draws Argon (4-direction walk / attack art, fall-down art, fade-in and fade-out). */
    private void drawArgon(Enemy e) {
        if (argon == null) return;
        float s = ARGON_SCALE;
        float alpha = e.isAppearing() ? e.appear / e.appearTime : 1f;
        if (e.vanishing) alpha = Math.max(0f, 1f - e.vanish);
        float feetY = worldHeight - e.y - 8f;                  // world y of the feet
        TextureRegion frame;
        float drawW, drawH, dx, dy;
        if (e.dying) {
            int idx = Math.min(ArgonSprites.DIE_FRAMES - 1, (int) (e.deathTime * 10f));
            frame = argon.die[idx];
            drawW = ArgonSprites.DIE_W * s;
            drawH = ArgonSprites.DIE_H * s;
            dx = e.x - ArgonSprites.DIE_PIVOT_X * s;
            dy = feetY - (ArgonSprites.DIE_H - ArgonSprites.DIE_PIVOT_Y) * s;
        } else {
            boolean atk = e.action.equals("attack");
            TextureRegion[] anim = atk ? argon.attack[e.dir] : argon.walk[e.dir];
            boolean moving = atk || e.alerted;
            int idx = moving ? ((int) (e.animTime * (atk ? 9f : 7f))) % anim.length : 0;
            frame = anim[idx];
            drawW = ArgonSprites.CELL_W * s;
            drawH = ArgonSprites.CELL_H * s;
            dx = e.x - drawW / 2f;
            dy = feetY - ArgonSprites.PIVOT_FROM_BOTTOM * s - (1f - alpha) * 10f;
        }
        if (e.hitFlash > 0f && !e.dying) batch.setColor(1f, 0.7f, 0.7f, alpha);
        else if (e.enraged && !e.dying) batch.setColor(1f, 0.80f, 0.80f, alpha);
        else batch.setColor(1f, 1f, 1f, alpha);
        batch.draw(frame, dx, dy, drawW, drawH);
        batch.setColor(Color.WHITE);
        if (!e.dying && !e.isAppearing() && e.alertTime > 0f) {
            smallFont.setColor(new Color(1f, 220f / 255f, 90f / 255f, 1f));
            smallFont.draw(batch, "!", e.x - 2f, feetY + 108f);
        }
    }

    /** The orb and the dark bolts (shapes, drawn over the sprites). */
    private void drawFinalEffects() {
        shape.setProjectionMatrix(worldCam.combined);
        Gdx.gl.glEnable(GL20.GL_BLEND);
        Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
        if (orb != null) orb.render(shape, worldHeight);
        bolts.render(shape, worldHeight);
        Gdx.gl.glDisable(GL20.GL_BLEND);
    }

    /** Black fade, white flash of the shattering orb, and the ending card: drawn on top of everything. */
    private void drawFinalOverlays(float hw, float hh) {
        if (fade <= 0f && flashAlpha <= 0f && !endingCard.isActive()) return;
        hudViewport.apply();
        shape.setProjectionMatrix(hudCam.combined);
        Gdx.gl.glEnable(GL20.GL_BLEND);
        Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
        shape.begin(ShapeRenderer.ShapeType.Filled);
        if (fade > 0f) {
            shape.setColor(0f, 0f, 0f, fade);
            shape.rect(0f, 0f, hw, hh);
        }
        if (flashAlpha > 0f) {
            shape.setColor(0.9f, 0.8f, 1f, flashAlpha * 0.85f);
            shape.rect(0f, 0f, hw, hh);
        }
        shape.end();
        shape.setColor(Color.WHITE);
        if (endingCard.isActive()) {
            batch.setProjectionMatrix(hudCam.combined);
            batch.begin();
            endingCard.render(batch, titleFont, bannerFont, hudFont, layout, hw, hh);
            batch.end();
        }
    }

    /** A swirling portal, drawn with shapes (no sprite needed). It grows while it opens. Used by the tutorial exit and the final portal. */
    private void drawPortal(float topX, float topY, float openAmount) {
        float cx = topX, cy = worldHeight - topY;
        float o = openAmount, t = portalAnim;
        float rw = 15f * o, rh = 21f * o;
        shape.setProjectionMatrix(worldCam.combined);
        Gdx.gl.glEnable(GL20.GL_BLEND);
        shape.begin(ShapeRenderer.ShapeType.Filled);
        for (int i = 4; i >= 1; i--) {                                   // soft glow
            float g = 1f + i * 0.22f;
            shape.setColor(0.45f, 0.30f, 1f, 0.10f * o);
            shape.ellipse(cx - rw * g, cy - rh * g, 2f * rw * g, 2f * rh * g);
        }
        shape.setColor(0.35f, 0.55f, 1f, 0.95f * o);                      // rim
        shape.ellipse(cx - rw, cy - rh, 2f * rw, 2f * rh);
        shape.setColor(0.08f, 0.03f, 0.22f, 1f * o);                      // dark middle
        shape.ellipse(cx - rw * 0.8f, cy - rh * 0.8f, 1.6f * rw, 1.6f * rh);
        for (int i = 0; i < 12; i++) {                                   // spiralling sparks
            float f = (i / 12f + t * 0.35f) % 1f;
            float a = t * 2.4f + i * 0.9f;
            float r = 1f - f;
            shape.setColor(0.75f, 0.85f, 1f, (0.25f + 0.75f * f) * o);
            shape.circle(cx + (float) Math.cos(a) * rw * 0.75f * r, cy + (float) Math.sin(a) * rh * 0.75f * r, 1.4f + 1.2f * f);
        }
        float pulse = 0.8f + 0.2f * (float) Math.sin(t * 5f);
        shape.setColor(1f, 1f, 1f, 0.85f * o);                            // bright core
        shape.ellipse(cx - 3.5f * pulse * o, cy - 5f * pulse * o, 7f * pulse * o, 10f * pulse * o);
        shape.end();
        Gdx.gl.glDisable(GL20.GL_BLEND);
    }

    private void drawOverlays() {
        float hh = hudViewport.getWorldHeight();
        float hw = hudViewport.getWorldWidth();

        if (promptDoor != null && !inventory.isOpen() && !gameOver && !gameWon && !story.blocksGame()) {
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

        // Stage banner: never show the numbered "BOSS n - NAME" line on the tutorial map.
        if (stageBanner > 0f && !inTutorialMap) {
            String bMsg = bannerText != null ? bannerText
                : "BOSS " + (level + 1) + " - " + BossType.ofStage(level).displayName.toUpperCase(Locale.ROOT);
            layout.setText(bannerFont, bMsg);
            float bannerW = Math.max(340f, layout.width + 40f);
            drawRect(hw / 2f - bannerW / 2f, hh - 118f, bannerW, 56f, new Color(0f, 0f, 0f, 175f / 255f));
            bannerFont.setColor(new Color(1f, 222f / 255f, 160f / 255f, 1f));
            bannerFont.draw(batch, bMsg, (hw - layout.width) / 2f, hh - 78f);
        }

        if (gameOver || gameWon) {
            drawRect(0f, 0f, hw, hh, new Color(0f, 0f, 0f, 210f / 255f));
            String msg = gameWon ? "DUNGEON CLEARED" : "YOU HAVE FALLEN";
            titleFont.setColor(Color.WHITE);
            layout.setText(titleFont, msg);
            titleFont.draw(batch, msg, (hw - layout.width) / 2f, hh / 2f + 40f);

            String sub = gameWon
                ? "You defeated all four bosses. Press R to play again."
                : (inBossArena ? "Press R to retry the final battle." : "Press R to restart from the first boss.");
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
        infoPanel.layout(hw, hh);                                   // upper right
        levelUpWindow.layout(hw, hh);                               // centre
        inventory.layout(hw, hh, playerHud.getProfileRect());       // icon right below the profile
        story.layout(hw, hh, inventory.getIconRect());              // Quest / Scroll icons sit in the bag's row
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
        saveProgressNow();
        if (levelUpWindow != null) {
            levelUpWindow.dispose();
        }
        cardUnlockModal.dispose();
        batch.dispose();
        shape.dispose();
        story.dispose();
        inventory.dispose();
        buttons.dispose();
        fireballs.dispose();
        if (argon != null) argon.dispose();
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
