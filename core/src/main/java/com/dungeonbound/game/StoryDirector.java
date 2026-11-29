package com.dungeonbound.game;

import static com.dungeonbound.game.DialogueRunner.*;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.InputProcessor;
import com.badlogic.gdx.audio.Sound;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.math.Rectangle;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.scenes.scene2d.Stage;
import com.badlogic.gdx.utils.Disposable;
import com.badlogic.gdx.utils.viewport.Viewport;

/**
 * Runs the whole Chapter 1 tutorial on top of GameScreen:
 *   Guide dialogue -> Quest (NEW badge, unrolling panel, CLAIM) -> Scroll of Black Market -> teleport -> shop -> back,
 * plus XP / level-up. GameScreen only needs the hooks listed in README_INTEGRATION.md.
 * Everything draws on a Stage that uses the HUD viewport, so it lines up with PlayerHud / Inventory.
 */
public class StoryDirector implements PlayerStats.Listener, Disposable {
    public final QuestState state = new QuestState();
    public final PlayerStats stats = new PlayerStats();

    private final Viewport hud;
    private final Stage stage;
    private final BitmapFont stageFont;          // own copy of the HUD font (scale stays 1; Labels scale themselves)
    private final DialogueRunner dialogue;
    private final QuestPanel questPanel;
    private final ShopView shop;
    private final TeleportTransition teleport;
    private final StoryIcons icons;
    private final LevelUpEffect fx;
    private final Sound sfxNotify, sfxLevel, sfxVanish;
    private final Vector2 tmp = new Vector2();

    private static final int KEY_SCROLL = Input.Keys.X;   // Scroll of Black Market (change here if you want another key)
    private static final int KEY_QUEST = Input.Keys.Q;

    // Level-up pop-ups: how much max HP / MP goes up per level. TODO: use the real values from PlayerStats if it has them.
    private static final int HP_PER_LEVEL = 10, MP_PER_LEVEL = 5;
    // The player's sprite rectangle relative to (px, py), same as GameScreen draws it.
    private static final float PLAYER_W = 38f, PLAYER_H = 54f, PLAYER_OFF_X = -19f, PLAYER_OFF_Y = -7f;
    private static final float SUN_SIZE = 130f;

    private final Texture texNorsh, texPortraitNorsh, texPortraitLeo, texPortraitPlayer;
    private final Speaker norsh, leo, player, system, narrator;   // system = "SYSTEM" box without portrait, narrator = no name tab, no portrait

    private boolean inShop, shopOpened, backFromShop;
    private int shopVisits = 0;
    private boolean introStarted, introDone, escapeUsed, replayOnly;
    private boolean practicedMove, practicedAttack, practicedFire, practicedDoor;
    // Norsh leads the player to the Tiyanak's door: he walks to the goal, then waits until the player has walked up to him
    private float guideGoalX = -1f, guideGoalY = -1f;
    private boolean guideWalking, guideArrived, reachedGuide;
    private static final float GUIDE_SPEED = 90f;   // px / second (the player walks at about 140)
    private static final float GUIDE_REACH = 44f;   // how close the player must come to Norsh
    private static final float REMIND_AFTER = 10f;  // seconds without doing the asked thing before Norsh repeats it
    private boolean bagOpenedOnce, bagOpenNow;      // for the "open your Bag" practice
    private float guideX = -1f, guideY = -1f;    // top-down map coordinates, like px / py in GameScreen

    // Norsh's goodbye (after the first kill): he walks up to the player, glows, then fades out and the Quest System takes over
    private boolean farewellPending, farewellStarted, guideAura, guideLeaving, guideGone;
    private float farewellTimer = 0f, guideT = 0f, guideAlpha = 1f;
    private int areaLevel = 0;                   // dungeonLevel as last seen by renderWorld (for the 2nd quest)

    public StoryDirector(Viewport hudViewport, SpriteBatch batch, Inventory inventory) {
        this.hud = hudViewport;
        stageFont = HudStyle.createFont();
        stage = new Stage(hudViewport, batch);
        state.stats = stats;
        stats.setListener(this);

        sfxNotify = Gdx.audio.newSound(Gdx.files.internal("audio/sfx_quest_notif.wav"));
        sfxLevel = Gdx.audio.newSound(Gdx.files.internal("ui/story/sfx_levelup.wav"));
        sfxVanish = Gdx.audio.newSound(Gdx.files.internal("ui/story/sfx_teleport.wav"));             // placeholder for the "magic" sounds
        texNorsh = nearest(new Texture(Gdx.files.internal("ui/story/norsh.png")));                    // Norsh's world sprite (24x38)
        texPortraitNorsh = nearest(new Texture(Gdx.files.internal("ui/story/portraits/norsh.png")));  // placeholder crops of the sprites
        texPortraitLeo = nearest(new Texture(Gdx.files.internal("ui/story/portraits/leo.png")));
        texPortraitPlayer = nearest(new Texture(Gdx.files.internal("ui/story/portraits/player.png")));
        norsh = new Speaker("Norsh", new TextureRegion(texPortraitNorsh));
        leo = new Speaker("Leo", new TextureRegion(texPortraitLeo));
        player = new Speaker(() -> state.named ? state.playerName : "???", new TextureRegion(texPortraitPlayer));
        system = new Speaker("SYSTEM", null);
        narrator = new Speaker("", null);
        dialogue = new DialogueRunner(stageFont, () -> state.playerName);
        dialogue.setPlayer(player);
        questPanel = new QuestPanel(stageFont, state, null);
        shop = new ShopView(stageFont, state, inventory, this::useScroll);
        teleport = new TeleportTransition();
        icons = new StoryIcons();
        fx = new LevelUpEffect();

        // draw order: shop < quest panel < dialogue < teleport
        stage.addActor(shop.root);
        stage.addActor(questPanel.root);
        stage.addActor(dialogue.root);
        stage.addActor(teleport.root);
        buildScript();
    }

    private static Texture nearest(Texture t) { t.setFilter(Texture.TextureFilter.Nearest, Texture.TextureFilter.Nearest); return t; }

    // ------------------------------------------------------------------ helpers

    /** Returns the TL string if the game is in Tagalog, otherwise the EN string. */
    private static String tl(String tl, String en) { return Lang.isTL() ? tl : en; }

    // ------------------------------------------------------------------ script

    private void buildScript() {
        final Speaker N = norsh, L = leo, P = player, SYS = system, NAR = narrator;
        final DialogueRunner d = dialogue;
        // Markup in the text: {w}wave{/w}  {s}shake{/s}  {y}amber{/}  {r}red{/}  {b}blue{/}  {g}green{/}  {p} extra pause.
        // "Player_Name" becomes the player's name (amber) automatically.

        d.label("intro")
         // ---- Scene 1: awakening ----
         .line(P, tl("Anong... nangyari?", "What... happened?"))
         .line(N, tl("Kamusta? Nagising ka na rin.", "Hey! Looks like you finally woke up."))
         .options(
             opt(tl("Nasaan ako?",   "Where am I?"),   N, tl("Nasa loob ka ng isang Dungeon. Kalma lang, hindi ka nag-iisa.", "You're inside a Dungeon. Easy now, you're not alone.")),
             opt(tl("Sino ka?",      "Who are you?"),   N, tl("Hehe, sandali lang, magpapakilala ako.",                        "Hehe, give me a sec, let me introduce myself.")),
             opt(tl("Ahhhh!",        "Ahhhhh!"),        N, tl("Kalma lang, kalma! Hindi ako nangangagat.",                     "Whoa, whoa! I won't bite, calm down!")))
         .line(N, tl("Ako si {y}Norsh{/}, ang iyong Guide. Tutulungan at gagabayan kita sa Dungeon na ito.",
                      "I'm {y}Norsh{/}, your Guide. I'll help and guide you through this Dungeon."))
         // ---- name / nickname ----
         .line(N, tl("Bago ang lahat... {p}ano nga ba ang pangalan mo?",
                      "But first things first... {p}what's your name?"))
         .input(Lang.t("dlg.name_hint"), 12, "Bayani", v -> { state.playerName = v; state.named = true; })
         .line(N, tl("Player_Name, ha? Ang ganda! Yan ba ang gusto mong itawag ko sa iyo, o may palayaw ka?",
                      "Player_Name, huh? Nice name! Is that what I should call you, or do you have a nickname?"))
         .options(
             opt(tl("Player_Name na lang", "Just Player_Name")),
             optGoto(tl("May palayaw ako", "I have a nickname"), "nick"),
             optRun(tl("Bayani na lang",   "Call me Bayani"),    () -> state.playerName = "Bayani"))
         .jump("named")
         .label("nick")
         .input(Lang.t("dlg.nick_hint"), 12, "Bayani", v -> state.playerName = v)
         .label("named")
         .line(N, tl("Sige! Player_Name ang itatawag ko sa iyo.",
                      "Got it! I'll call you Player_Name from now on."))
         // ---- Scene 2: difficulty ----
         .line(N, tl("Ngayon, sabihin mo sa akin, Player_Name: gaano ka na kahasa sa paglalaro?",
                      "So, Player_Name — how experienced are you as a player?"))
         .options(
             optRunReply(tl("Baguhan lang ako",        "I'm a beginner"),      () -> state.difficulty = "Beginner",     N, tl("Walang problema! Dahan-dahan lang tayo.",              "No worries! We'll take it slow.")),
             optRunReply(tl("Sakto lang ang galing ko","Average skill"),        () -> state.difficulty = "Intermediate", N, tl("Sakto! Madali mong mauunawaan ito.",                  "Fair enough! This should click for you fast.")),
             optRunReply(tl("Sanay na sanay na ako!",  "I'm a pro!"),           () -> state.difficulty = "Hardcore",     N, tl("Ooh, ang yabang! Tingnan natin 'yan, hehe.",          "Ooh, confident! Let's see about that, hehe.")))
         .line(N, tl("Tutulungan kitang masanay sa mundong ito.",
                      "I'll help you get used to this world."))
         .line(P, tl("(Alahh, natrap ba ako sa laro? Paano na ako makakauwi >o<)",
                      "(Oh man... am I actually trapped in a game? How do I get out of here?)"))
         // ---- Scene 3: controls choice ----
         .label("controls_choice")
         .line(N, tl("Anong controls naman ang nakasanayan mong gamitin?",
                      "What controls are you most comfortable with?"))
         .options(
             optGotoRun("WASD + Space",
                 "controls", () -> DungeonBound.setControlSchemePref(DungeonBound.ControlScheme.WASD)),
             optGotoRun("Arrow Keys",
                 "controls", () -> DungeonBound.setControlSchemePref(DungeonBound.ControlScheme.ARROWS)),
             optGotoRun("Touch / Joystick",
                 "controls", () -> DungeonBound.setControlSchemePref(DungeonBound.ControlScheme.TOUCH)))
         .label("controls")
         .line(N, tl("Noted! Makikita mo ang lahat ng controls sa menu. Pindutin ang {y}ESC{/} para sa pause menu.",
                      "Got it! You can always check controls in the menu. Press {y}ESC{/} to open the pause menu."))
         // ---- More keys ----
         .line(N, tl("{y}I{/} ang Bag, {y}Q{/} ang Quest, at {y}X{/} ang Scroll ng Black Market.",
                      "{y}I{/} opens your Bag, {y}Q{/} your Quest log, and {y}X{/} the Scroll of the Black Market."))
         .line(N, tl("Ayos ka lang ba, Player_Name? Baka nahihirapan ka na?",
                      "You doing okay, Player_Name? Getting the hang of it?"))
         .options(
             optGoto(tl("Pwede bang pakiulit?", "Can you go over that again?"), "controls"),
             opt(tl("Gets na gets!",             "I totally get it!")),
             opt(tl("Ayos lang ako.",             "I'm fine.")))
         .line(N, tl("Magaling! Mukhang naiintindihan mo na. Maraming salamat sa pakikinig, Player_Name!",
                      "Excellent! Looks like you've got it down. Thanks for listening, Player_Name!"))
         // ---- Scene 4: pesos -> QUEST ----
         .line(N, tl("Marunong ka na! Ngayon, alam mo ba kung paano mag-ipon ng {y}pesos{/}?",
                      "You're set! Now, do you know how to earn {y}pesos{/}?"))
         .options(
             opt(tl("Para san ang pesos?",   "What are pesos for?"),    N, tl("Pambili ng armas at gamit sa shop! Ang {y}pesos{/} dito ay nakukuha mo sa mga quest at laban.", "To buy weapons and gear at the shop! You earn {y}pesos{/} from quests and battles.")),
             opt(tl("Syempre, Oo Naman!",    "Of course I do!"),        N, tl("Ayos! Pero iba ang pera sa mundong ito. Ang {y}pesos{/} dito ay nakukuha mo sa mga quest at laban.", "Sure! But currency works differently here. Earn {y}pesos{/} through quests and fights.")),
             opt(tl("Meron ako nun",          "I've got some already"), N, tl("Hindi mo magagamit ang pera mo sa mundong ito... Ang {y}pesos{/} dito ay nakukuha mo sa mga quest at laban.", "Your real money doesn't work here... You'll earn {y}pesos{/} through quests and battles.")))
         .line(P, tl("Ha? E paano ako makakakuha ng pesos?",
                      "Wait, so how do I actually get pesos?"))
         .line(N, tl("Diyan papasok ang {y}Quest{/}. Bibigyan kita ng una mong misyon, at may reward kang pesos pagkatapos.",
                      "That's where {y}Quests{/} come in. I'll give you your first mission, and you'll get pesos as a reward."))
         .action(() -> {
             state.followedGuide = true; state.exploredDungeon = true;
             state.receiveQuest();
             sfxNotify.play(0.8f);
         })
         .line(N, tl("Nakikita mo ba yung kumikinang na {r}NEW{/} sa tabi ng bag? Pindutin ang {y}Q{/} o i-click ang icon para buksan ang Quest!",
                      "See that glowing {r}NEW{/} badge by your bag? Press {y}Q{/} or tap the icon to open your Quest!"))
         .waitUntil(questPanel::isOpen)
         .line(N, tl("Natapos mo na ang unang dalawa! May reward ka na, pindutin ang {g}Claim{/}.",
                      "You've completed the first two already! Hit {g}Claim{/} to collect your reward."))
         .waitUntil(() -> state.rewardClaimed)
         .line(P, tl("Ahh, ganito pala gumagana ang Quest!", "Ohhh, so that's how quests work!"))
         .line(N, tl("Tama! Tuwing may bagong quest, lalabas ang {r}NEW{/} sa icon. Huwag mong kalimutang tingnan.",
                      "Exactly! Whenever there's a new quest, the {r}NEW{/} badge shows up. Keep an eye on it."))
         .options(
             opt(tl("Maraming Salamat talaga sa'yo!", "Thank you so much!"),          N, tl("Walang anuman, Player_Name!",                                              "Anytime, Player_Name!")),
             opt(tl("Paano ang mechanics nun?",        "How do the mechanics work?"), N, tl("Tapusin mo ang objectives, buksan ang Quest, tapos pindutin ang Claim.",   "Complete objectives, open the Quest panel, then press Claim.")),
             opt(tl("Paano ito Makakatulong?",         "How does this help me?"),    N, tl("Ang pesos ay pambili ng gamit sa shop. Doon ka kukuha ng pang-laban.",      "Pesos buy gear at the shop — that's where you'll power up.")))
         // ---- Scene 5: Scroll of Black Market ----
         .line(N, tl("Ngayong may {y}100 pesos{/} ka na, may ibibigay ako sa iyo.",
                      "Now that you have {y}100 pesos{/}, I have something to give you."))
         .action(() -> { state.scrollGiven = true; sfxNotify.play(0.8f); })
         .line(SYS, tl("Natanggap mo ang {b}Scroll of Black Market{/}!",
                        "You received the {b}Scroll of Black Market{/}!"))
         .line(N, tl("Dadalhin ka ng {b}Scroll of Black Market{/} sa shop. Pindutin ang {y}X{/} (o ang icon sa tabi ng Quest) para buksan ito. Gamitin mo lang kapag kailangan.",
                      "The {b}Scroll of Black Market{/} warps you to the shop. Press {y}X{/} (or tap the icon) to open it. Use it whenever you need gear."))
         .line(P, tl("(Astig naman nito...)", "(Whoa, this thing looks powerful...)"))
         .options(
             opt(tl("Anong pakinabahan ng Shop?",    "What's the shop good for?"),  N, tl("Doon ka makakabili ng armas at gamit na pang-laban.", "You can buy weapons and items to fight with.")),
             opt(tl("Naintindihan ko.",               "Understood.")),
             opt(tl("Maraming Salamat sa iyong gabay!", "Thanks for guiding me!"),  N, tl("Hehe, wala 'yon! Subukan mo na.",                     "Hehe, it's nothing! Give it a try.")))
         .line(N, tl("Sige, subukan mong gamitin ang Scroll of Black Market.",
                      "Go ahead — try using the Scroll of Black Market."))
         .waitUntil(() -> shopOpened)
         // ---- Leo's shop ----
         .line(P, tl("Whoa! Dito pala ako dadalhin ng scroll?!", "Whoa! So the scroll brings me here?!"))
         .line(L, tl("Hehe, may bagong customer! {y}Welcome{/} sa {y}Black Market{/}. Ako si {y}Leo{/}, {s}mura lang{/s} dito!",
                      "Hehe, a new customer! {y}Welcome{/} to the {y}Black Market{/}. I'm {y}Leo{/} — {s}great deals here!{/s}"))
         .line(L, tl("May {y}itak{/} akong ibebenta sa halagang {y}\u20B1100{/}... {p}sakto sa pera mo!",
                      "I've got an {y}itak{/} for just {y}\u20B1100{/}... {p}perfect for your budget!"))
         .line(L, tl("Kapag tapos ka na, pindutin mo ang {y}X{/}, ang {y}ESC{/}, o ang Bumalik sa kaliwang-ibaba.",
                      "When you're done, press {y}X{/}, {y}ESC{/}, or the Back button at the bottom-left."))
         .waitUntil(() -> backFromShop)
         // ---- Scene 6: first fight ----
         .line(N, tl("Welcome back, Player_Name! Sana nakabili ka ng {y}itak{/}, kakailanganin mo iyan.",
                      "Welcome back, Player_Name! Hope you grabbed that {y}itak{/} — you'll need it."))
         .line(N, tl("Tingnan natin ang itak mo. Buksan ang {y}Bag{/}: pindutin ang {y}I{/} (o i-tap ang bag icon), tapos isara mo ulit.",
                      "Let's check your itak. Open your {y}Bag{/}: press {y}I{/} (or tap the bag icon), then close it again."))
         .action(() -> bagOpenedOnce = false)
         .waitUntil(() -> bagOpenedOnce && !bagOpenNow, 14f, N,
                    tl("Pindutin ang {y}I{/} para buksan ang Bag. Kapag nakita mo na ang mga gamit mo, pindutin ulit ang {y}I{/} o {y}ESC{/} para isara.",
                       "Press {y}I{/} to open your Bag. Once you've looked inside, press {y}I{/} or {y}ESC{/} to close it."))
         .line(P, tl("Ayos, nandito pala lahat ng gamit ko!", "Nice, all my stuff is in here!"))
         .line(N, tl("Ngayon, kung ayos ka na sa lahat, handa ka na bang harapin ang mga pagsubok na naghihintay sa iyo?",
                      "Now that you're geared up, are you ready to face the challenges ahead?"))
         .line(N, tl("Kailangan mong talunin ang mga {r}mythological creature{/} na iyong makakaharap.",
                      "You'll need to defeat the {r}mythological creatures{/} lurking in this dungeon."))
         .line(P, tl("(Kakayanin ko ba toh?)", "(Can I actually do this?)"))
         .line(N, tl("Huwag kang mag-alala, sa paglelevel up mo ay malalagpasan mo ito. Gamitin mong gabay ang Quest para malaman kung handa ka na.",
                      "Don't worry — as you level up, you'll get stronger. Use the Quest log to track your progress."))
         // ---- Walk: follow Norsh to the Tiyanak's door ----
         .line(N, tl("Halika, may ipapakita ako sa iyo. {y}WASD{/} o ang joystick ang gagalaw sa iyo, sundan mo ako!",
                      "Come on, I want to show you something. Use {y}WASD{/} or the joystick to move, and follow me!"))
         .action(this::guideWalkToGoal)
         .waitUntil(() -> skipGuided() || guideArrived)
         .line(N, tl("Dito! {g}Lumakad{/} ka papunta rito, sa tabi ng pinto.",
                      "Over here! {g}Walk{/} up to me, next to the door."))
         .waitUntil(() -> skipGuided() || reachedGuide, REMIND_AFTER, N,
                    tl("Lumakad ka papunta sa akin, dito sa tabi ng pinto! Gamitin ang {y}WASD{/} o ang joystick.",
                       "Walk over to me, right here by the door! Use {y}WASD{/} or the joystick."))
         .line(P, tl("Ayan, nakarating din!", "Made it!"))
         .line(N, tl("Nasa likod ng pintong iyan ang una mong kalaban. Lumapit ka sa pinto at pindutin ang {y}E{/} para buksan ito.",
                      "Your first opponent is behind that door. Step up to it and press {y}E{/} to open it."))
         .waitUntil(() -> skipGuided() || practicedDoor, REMIND_AFTER, N,
                    tl("Lumapit ka sa pinto at pindutin ang {y}E{/} para buksan ito.",
                       "Step up to the door and press {y}E{/} to open it."))
         .line(NAR, tl("Biglang may maririnig na kakaibang ingay mula sa hindi kalayuan...",
                        "Suddenly, a strange sound echoes from somewhere nearby..."))
         .line(NAR, "{s}Uwaaa... uwaaa...{/s}")
         .line(P, tl("Sandali... Ano 'yon? May umiiyak na bata?",
                      "Wait... what's that? Is that a baby crying?"))
         .line(P, tl("(Baka may iba pa akong kasamahan dito...)",
                      "(Maybe there's someone else here with me...)"))
         .line(NAR, "{s}Hihihihi...{/s}")
         .line(P, tl("A-Ano 'yon?!", "W-What was that?!"))
         .line(N, tl("Hehe. Mukhang may bisita tayo. Panahon na para makilala mo ang una mong makakaharap na nilalang.",
                      "Hehe. Looks like we have a visitor. Time to meet the first creature you'll face."))
         .line(P, tl("{s}AHHHH! Totoong Tiyanak!!{/s}", "{s}AHHH! That's a real Tiyanak!!{/s}"))
         .line(N, tl("Hehe! Welcome to your first encounter, Player_Name!", "Hehe! Welcome to your first encounter, Player_Name!"))
         .line(P, tl("WELCOME?! Hindi ba dapat tinutulungan mo ako?",
                      "WELCOME?! Shouldn't you be HELPING me?!"))
         .line(N, tl("Huwag kang mag-alala, tuturuan kita. {y}SPACE{/} ang para sa itak (SWORD). {g}Subukan mo ang pag-atake!{/}",
                      "You'll be fine! {y}SPACE{/} swings your sword. {g}Try attacking now!{/}"))
         .waitUntil(() -> practicedAttack, REMIND_AFTER, N,
                    tl("Pindutin ang {y}SPACE{/} para ihampas ang itak. Kahit isang beses lang, subukan mo!",
                       "Press {y}SPACE{/} to swing your sword. Just once is enough, give it a try!"))
         .line(P, tl("Ayos, kaya ko yan!", "Nice, got that!"))
         .line(N, tl("Ngayon, pindutin ang {r}F{/} (FIRE) para mag-fireball. Gumagamit ito ng MP, kaya bantayan ang MP bar. Subukan mo!",
                      "Now press {r}F{/} (FIRE) for a fireball. It costs MP, so watch your MP bar. Give it a try!"))
         .waitUntil(() -> practicedFire, REMIND_AFTER, N,
                    tl("Pindutin ang {r}F{/} para mag-fireball! Gumagamit ito ng MP, kaya huwag mong kalimutan ang MP bar.",
                       "Press {r}F{/} to throw a fireball! It costs MP, so keep an eye on the MP bar."))
         .line(N, tl("Galing! Kaya mo 'yan, Player_Name!", "Nice! You've got this, Player_Name!"))
         .action(() -> introDone = true)
         .stop()
         // ---- press E near Norsh later ----
         .label("hint")
         .line(N, tl("{y}SPACE{/} ang pang-atake, {r}F{/} ang fireball, {y}E{/} ang pinto, {y}X{/} ang shop. Kaya mo 'yan, Player_Name!",
                      "{y}SPACE{/} to attack, {r}F{/} for fireball, {y}E{/} opens doors, {y}X{/} the shop. You've got this, Player_Name!"))
         .stop()
         // ---- back in the shop later (Leo greets again) ----
         .label("shop_return")
         .line(L, tl("Balik ka rin, Player_Name! Bili na, {s}mura lang{/s}, hehe.",
                      "Back again, Player_Name! Come on, buy something — {s}great prices!{/s}"))
         .stop()
         // ---- after the first kill: Wiki card -> Norsh says goodbye -> the Quest System takes over ----
         .label("farewell")
         .line(N, tl("Napakagaling, Player_Name! Lumalakas ka na!",
                      "Incredible, Player_Name! You're getting stronger!"))
         .action(() -> sfxNotify.play(0.8f))
         .line(SYS, "{y}Wiki Card Unlocked{/}")
         .line(P, tl("Anong tunog 'yon?", "What was that sound?"))
         .line(N, tl("Sa mundong ito, bawat {r}Mythological Creature{/} na matalo mo ay may katumbas na card. Nandoon ang mahahalagang detalye tungkol sa kanila.",
                      "In this world, every {r}Mythological Creature{/} you defeat has a corresponding card. It holds important details about them."))
         .line(N, tl("Tinatawag itong {y}Bestiary{/}, ang Wiki ng bawat Mythological Creature. Makikita mo ito sa menu screen.",
                      "It's called the {y}Bestiary{/} — a wiki of every Mythological Creature. You can find it in the menu."))
         .options(
             opt(tl("Astig naman!",             "That's so cool!"),           N, tl("Hehe, mas astig kapag kumpleto mo na silang lahat!", "Hehe, even cooler when you've caught them all!")),
             opt(tl("Paano nga ulit buksan?",   "How do I open it again?"),   N, tl("Buksan mo ang menu, tapos piliin ang {y}Bestiary{/}.",  "Open the menu, then select {y}Bestiary{/}.")),
             opt(tl("Marami pa ba akong makakalaban?", "Are there more to fight?"), N, tl("Marami! Makikilala mo sila habang ine-explore mo ang Dungeon.", "Many more! You'll meet them as you explore the Dungeon.")))
         .line(P, tl("Ang dami ko pa palang kailangang matutunan! Buti na lang nandiyan ka, Norsh.",
                      "There's still so much I need to learn! Good thing you're here, Norsh."))
         .line(N, tl("Hehe... Player_Name, may kailangan akong sabihin sa iyo.",
                      "Hehe... Player_Name, I need to tell you something."))
         .line(P, tl("Hmm? Bakit parang seryoso ka?", "Hmm? Why do you look so serious?"))
         .line(N, tl("Kailangan ko nang umalis. May isang mahalagang bagay akong kailangang asikasuhin.",
                      "I have to leave. There's something important I need to take care of."))
         .line(P, tl("Ha?! Umalis? Paano naman ako? Hindi ko pa nga alam ang lahat tungkol sa lugar na ito!",
                      "What?! Leave? What about me? I don't even know everything about this place yet!"))
         .line(N, tl("Alam ko... {p}at pasensya na kung iiwan kita nang ganito.",
                      "I know... {p}and I'm sorry for leaving you like this."))
         .line(P, tl("Sandali! Hindi ba ikaw ang Guide ko? Hindi ba trabaho mong samahan ako?",
                      "Wait! Aren't you my Guide? Isn't it your job to stay with me?"))
         .line(N, tl("May isang bagay kang dapat malaman... {p}{y}I am One with the Quest.{/}",
                      "There's something you need to know... {p}{y}I am One with the Quest.{/}"))
         .line(P, tl("One with the Quest? Ano'ng ibig mong sabihin?",
                      "One with the Quest? What does that mean?"))
         .line(N, tl("Bahagi ako ng {y}Quest System{/}. Kahit hindi mo na ako nakikita, magagabayan pa rin kita.",
                      "I am part of the {y}Quest System{/}. Even if you can't see me anymore, I'll still be guiding you."))
         .line(P, tl("Pero hindi iyon pareho! Mas madali sana kung nandito ka...",
                      "But it's not the same! It'd be so much easier if you were here..."))
         .line(N, tl("Huwag kang matakot sa mundong ito, Player_Name. Mas malakas ka kaysa sa inaakala mo.",
                      "Don't be afraid of this world, Player_Name. You're stronger than you think."))
         .line(P, tl("Pero... paano kung hindi ko kayanin?", "But... what if I can't do it?"))
         .line(N, tl("Then {y}find a way{/}. {p}I know you can.", "Then {y}find a way{/}. {p}I know you can."))
         .action(() -> { guideAura = true; sfxVanish.play(0.5f); })
         .line(P, tl("Teka! May isa pa akong gustong itanong! Bakit ako napunta rito? Paano ako makakauwi?!",
                      "Wait! I still have a question! Why am I here? How do I get home?!"))
         .line(N, tl("Ang sagot... {p}ay nasa dulo ng iyong paglalakbay.",
                      "The answer... {p}lies at the end of your journey."))
         .line(P, tl("Norsh?!", "Norsh?!"))
         .line(N, tl("Hanggang sa muli, Player_Name.", "Until we meet again, Player_Name."))
         .action(() -> { guideLeaving = true; sfxVanish.play(0.9f); })
         .waitUntil(() -> guideGone)
         .line(P, tl("...", "..."))
         .line(P, tl("Hayy... Ni hindi man lang ako nakapagpaalam nang maayos.",
                      "Sigh... I didn't even get to say a proper goodbye."))
         .action(() -> sfxNotify.play(0.8f))
         .line(SYS, tl("{b}SYSTEM NOTIFICATION{/}{p}  Quest System: {g}ONLINE{/}",
                        "{b}SYSTEM NOTIFICATION{/}{p}  Quest System: {g}ONLINE{/}"))
         .line(SYS, tl("{y}QUEST SYSTEM ACTIVATED{/}{p}  Guide Connection: {r}Suspended{/}",
                        "{y}QUEST SYSTEM ACTIVATED{/}{p}  Guide Connection: {r}Suspended{/}"))
         .line(SYS, tl("Ang iyong paglalakbay ay magpapatuloy nang mag-isa.",
                        "Your journey will now continue independently."))
         .line(P, tl("So... mag-isa na talaga ako?", "So... I'm really on my own now?"))
         .action(() -> { state.startJourney(); sfxNotify.play(0.8f); })
         .line(SYS, tl("{y}BAGONG QUEST{/}{p}  A Journey Without a Guide. Pindutin ang {y}Q{/} para makita.",
                        "{y}NEW QUEST{/}{p}  A Journey Without a Guide. Press {y}Q{/} to view it."))
         .line(P, tl("Sige, Norsh. Tatapusin ko ang nasimulan natin.",
                      "Alright, Norsh. I'll finish what we started."))
         .line(NAR, tl("Mula sa dilim ng pasilyo, may umalingawngaw na malayong ungol...",
                        "From the darkness of the corridor, a distant growl echoes..."))
         .line(P, tl("Pero sana... {p}magkita pa tayo ulit.", "But I hope... {p}we meet again someday."))
         .stop();
    }


    // ------------------------------------------------------------------ hooks for GameScreen

    /** Put this in GameScreen's InputMultiplexer (first). */
    public InputProcessor input() { return stage; }

    /** Call from resize() after inventory.layout(...). bag = inventory.getIconRect(). */
    public void layout(float hw, float hh, Rectangle bag) {
        float s = Math.max(1f, hh / 540f);
        dialogue.layout(hw, hh);
        teleport.layout(hw, hh);
        shop.layout(hw, hh);
        questPanel.layout(bag, s);
        icons.layout(hh, bag);
    }

    /** Where the Guide stands, in GameScreen's top-down map coordinates (tile * TILE + 8). */
    public void setGuide(float x, float y) { guideX = x; guideY = y; }

    /** Where Norsh leads the player (top-down map coordinates). Leave unset (-1) to skip the walk / door steps. */
    public void setGuideGoal(float x, float y) { guideGoalX = x; guideGoalY = y; }
    private void guideWalkToGoal() {
        if (guideGoalX >= 0f && guideX >= 0f) { guideWalking = true; return; }
        // GameScreen must call story.setGuideGoal(...) (and story.markDoorOpened() when the door opens); without it the walk steps are skipped
        Gdx.app.log("STORY", "Guided walk skipped: guideGoal=(" + guideGoalX + "," + guideGoalY + ") guide=(" + guideX + "," + guideY + ") replayOnly=" + replayOnly);
    }
    /** The guided walk / door steps are skipped when replaying the tutorial or when there is no guide or goal. */
    private boolean skipGuided() { return replayOnly || guideGoalX < 0f || guideX < 0f; }

    public void markMoved() { practicedMove = true; }
    /** Call when the player opens the tutorial door with E. */
    public void markDoorOpened() { practicedDoor = true; }
    public void markAttacked() { practicedAttack = true; }
    public void markFired() { practicedFire = true; }

    /** Starts the intro dialogue the first time only. */
    public void startIntroOnce() {
        if (introStarted) return;
        introStarted = true;
        replayOnly = false;
        buildScript();
        dialogue.startAt("intro");
    }

    /** Replays the control choice and practice tutorial (from Settings). */
    public void replayTutorial() {
        introStarted = true;
        replayOnly = introDone;
        practicedMove = false;
        practicedAttack = false;
        practicedFire = false;
        practicedDoor = false;
        guideWalking = guideArrived = reachedGuide = false;
        buildScript();
        dialogue.startAt("controls_choice");
    }

    /** True while a dialogue, the quest panel, the shop or the teleport is on screen: GameScreen should pause the world. */
    // Uses isBoxVisible(), not isRunning(): during a waitUntil step the dialogue is still "running" but its UI is hidden,
    // and the player must be free to walk / fire / attack to finish the step (otherwise the tutorial soft-locks).
    public boolean blocksGame() { return dialogue.isBoxVisible() || questPanel.isOpen() || inShop || teleport.isBusy(); }

    /** True if ESC was used this frame to close the quest panel / leave the shop (so GameScreen should not open the pause menu). */
    public boolean escapeUsed() { return escapeUsed; }

    private boolean nearGuide(float px, float py) {
        return guideX >= 0f && Math.hypot(px - guideX, py - guideY) < 40.0;
    }

    /** Call every frame at the top of updateGame (before blocksGame()). */
    public void update(float dt, boolean inventoryOpen, float px, float py) {
        escapeUsed = false;
        fx.update(dt);
        icons.update(dt, state);
        stage.act(dt);
        dialogue.update(dt);
        questPanel.update();
        if (inShop) { shop.update(dt); shop.setControlsVisible(!dialogue.isBoxVisible() && !teleport.isBusy()); }

        // 2nd quest: "Explore the next Dungeon Area" is done once the player is past the first area
        if (state.journeyStarted && areaLevel > 0) state.completeJourney(0);

        // Norsh's goodbye: glow, then fade out (runs while the dialogue waits on guideGone)
        guideT += dt;
        bagOpenNow = inventoryOpen;
        if (inventoryOpen) bagOpenedOnce = true;
        // Norsh walks to the door spot, then we wait for the player to walk up to him
        if (guideWalking) {
            float gx = guideGoalX - guideX, gy = guideGoalY - guideY;
            float d = (float) Math.hypot(gx, gy), step = GUIDE_SPEED * dt;
            if (d <= step) { guideX = guideGoalX; guideY = guideGoalY; guideWalking = false; guideArrived = true; }
            else { guideX += gx / d * step; guideY += gy / d * step; }
        }
        if (guideArrived && !reachedGuide && Math.hypot(px - guideX, py - guideY) < GUIDE_REACH) reachedGuide = true;
        if (guideLeaving && !guideGone) {
            guideAlpha = Math.max(0f, guideAlpha - dt / 1.2f);
            if (guideAlpha <= 0f) { guideGone = true; guideX = -1f; }
        }
        // first kill -> after the death animation, Norsh walks up to the player and says goodbye
        if (farewellPending) {
            farewellTimer -= dt;
            if (farewellTimer <= 0f && !dialogue.isRunning() && !inShop && !questPanel.isOpen() && !teleport.isBusy() && !inventoryOpen) {
                farewellPending = false; farewellStarted = true;
                guideX = px + 44f; guideY = py; guideAlpha = 1f;
                dialogue.startAt("farewell");
            }
        }

        boolean free = !inventoryOpen && !dialogue.isBoxVisible() && !teleport.isBusy();
        if (!free) return;

        if (Gdx.input.isKeyJustPressed(KEY_QUEST) && state.questReceived && !inShop) questPanel.toggle();
        if (Gdx.input.isKeyJustPressed(KEY_SCROLL) && state.scrollGiven && !questPanel.isOpen()) useScroll();

        if (Gdx.input.justTouched() && !inShop) {
            Vector2 p = hud.unproject(tmp.set(Gdx.input.getX(), Gdx.input.getY()));
            if (icons.questHit(p) && state.questReceived) questPanel.toggle();
            else if (icons.shopHit(p) && state.scrollGiven && !questPanel.isOpen()) useScroll();
        }

        if (Gdx.input.isKeyJustPressed(Input.Keys.ESCAPE)) {
            if (questPanel.isOpen()) { questPanel.close(); escapeUsed = true; }
            else if (inShop) { useScroll(); escapeUsed = true; }
        }

        if (introDone && !inShop && !questPanel.isOpen() && !dialogue.isRunning()
                && nearGuide(px, py) && Gdx.input.isKeyJustPressed(Input.Keys.E)) {
            dialogue.startAt("hint");
        }
    }

    /** Scroll icon / P / ESC / "Bumalik": teleport to the shop and back. */
    private void useScroll() {
        if (!state.scrollGiven || teleport.isBusy()) return;
        final boolean toShop = !inShop;
        Vector2 from = icons.shopCenter();
        teleport.play(from.x, from.y,
            () -> {                                   // screen fully covered -> swap scenes
                inShop = toShop;
                questPanel.close();
                if (toShop) shop.show(); else shop.hide();
            },
            () -> {                                   // portal closed -> let the dialogue continue
                if (toShop) {
                    shopOpened = true;
                    if (shopVisits++ > 0 && !dialogue.isRunning()) dialogue.startAt("shop_return");   // Leo greets again
                } else backFromShop = true;
            });
    }

    // ------------------------------------------------------------------ drawing

    /** World pass, call right BEFORE drawing the player sprite: the level-up sun behind the player. */
    public void renderWorldBehindPlayer(SpriteBatch batch, float worldHeight, float px, float py) {
        float cy = worldHeight - py + PLAYER_OFF_Y + PLAYER_H / 2f;
        fx.renderBehind(batch, px, cy, SUN_SIZE);
    }

    /**
     * World pass (batch already begun), call AFTER the player sprite: Norsh (the Guide), the "E: Talk" prompt,
     * and the level-up flash / "LEVEL UP!" text / +HP +MP pop-ups.
     * px / py are GameScreen's player position (top-down). frame = e.g. playerFrames.get("down")[0].
     */
    public void renderWorld(SpriteBatch batch, float worldHeight, TextureRegion frame, BitmapFont tagFont,
                            float px, float py, int dungeonLevel) {
        areaLevel = dungeonLevel;
        if (dungeonLevel == 0 && guideX >= 0f) {
            float a = guideAlpha;
            if (guideAura && !guideLeaving) a *= 0.7f + 0.3f * (float) Math.sin(guideT * 14f);        // magical energy: flickers
            float lift = (1f - guideAlpha) * 18f;                                                       // rises a little while fading out
            batch.setColor(1f, 1f, 1f, a);
            batch.draw(texNorsh, guideX - 12f, worldHeight - guideY - 4f + lift, 24f, 38f);   // Norsh's own sprite (1.0x scale)
            batch.setColor(Color.WHITE);
            tagFont.setColor(1f, 0.86f, 0.35f, a);
            tagFont.draw(batch, "Norsh", guideX - 14f, worldHeight - guideY + 42f + lift);
            if (introDone && !dialogue.isRunning() && nearGuide(px, py)) tagFont.draw(batch, Lang.t("npc.talk"), guideX - 22f, worldHeight - guideY + 54f);
            tagFont.setColor(Color.WHITE);
        }
        fx.renderFront(batch, tagFont, frame,
                px + PLAYER_OFF_X, worldHeight - py + PLAYER_OFF_Y, PLAYER_W, PLAYER_H);
    }

    /** HUD pass, before the stage: the Quest [Q] and Scroll [X] icons + "LV / XP". */
    public void renderHud(ShapeRenderer shape, SpriteBatch batch, BitmapFont uiFont) {
        icons.render(shape, batch, uiFont, state, stats, questPanel.isOpen());
    }

    /** HUD pass: dialogue, quest panel, shop, teleport (call when the batch is NOT between begin/end). */
    public void renderStage() {
        stage.draw();
        stage.getBatch().setColor(Color.WHITE);
    }

    // ------------------------------------------------------------------ combat hooks

    public void onEnemyHit() { stats.onEnemyHit(); }

    public void onEnemyKilled(String enemyType) {
        state.enemiesDefeated++;
        stats.onEnemyKilled();
        boolean isTiyanak = enemyType == null || "tiyanak".equalsIgnoreCase(enemyType);
        if (isTiyanak) {
            state.completeObjective(2);          // "Win your first fight" (only counts Tiyanak)
            // If the Tiyanak falls before the intro script finished (e.g. it was still waiting for the fireball step),
            // end the intro now; otherwise Norsh's goodbye would never start and the dialogue would stay stuck.
            if (!introDone) { dialogue.stopNow(); introDone = true; }
            if (!farewellStarted && !farewellPending) { farewellPending = true; farewellTimer = 1.4f; }
        }
        else if (state.journeyStarted && areaLevel > 0) state.completeJourney(1);                                    // "Continue your journey"
    }

    /** Backwards-compatible overload: defaults to tiyanak. */
    public void onEnemyKilled() { onEnemyKilled("tiyanak"); }

    // ------------------------------------------------------------------ PlayerStats.Listener

    @Override public void onXpGained(int amount, String source) { }

    @Override public void onLevelUp(int newLevel) {
        sfxLevel.play(0.9f);
        fx.start(newLevel, HP_PER_LEVEL, MP_PER_LEVEL);
    }

    @Override public void dispose() {
        stage.dispose();
        stageFont.dispose();
        dialogue.dispose(); questPanel.dispose(); shop.dispose(); teleport.dispose();
        icons.dispose(); fx.dispose(); sfxNotify.dispose(); sfxLevel.dispose(); sfxVanish.dispose();
        texNorsh.dispose(); texPortraitNorsh.dispose(); texPortraitLeo.dispose(); texPortraitPlayer.dispose();
    }
}
