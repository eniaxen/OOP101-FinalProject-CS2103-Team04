package com.dungeonbound.game.screens;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.InputAdapter;
import com.badlogic.gdx.ScreenAdapter;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.NinePatch;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.utils.ScreenUtils;

import java.util.ArrayList;
import java.util.List;
import com.dungeonbound.game.audio.AudioManager;
import com.dungeonbound.game.DungeonBound;
import com.dungeonbound.game.ui.GameControls;
import com.dungeonbound.game.story.Lang;
import com.dungeonbound.game.ui.PixelViewport;
import com.dungeonbound.game.ui.Ui;

/**
 * Settings screen (640x360, y pababa gaya ng Ui). Apat na tab: Account, Gameplay Layout, Audio, Language.
 *
 * 9-slice:
 *  - Malaking board  -> ui.board(...)  (frame_clean.png, hiwa 8/8/15/15)
 *  - Content panel   -> sariling NinePatch mula sa parehong frame_clean.png
 *
 * Kontrol: W/S o ↑/↓ = lipat, D/→ = pasok sa content / dagdag, A/← = labas / bawas,
 *          Enter/Space = piliin, Esc = atras. (Susunod ang GameControls bindings, pero laging gumagana ang arrows/Esc.)
 */
public final class SettingsScreen extends ScreenAdapter {

    /** Koneksyon sa account system. Palitan ng SQLite-backed na implementasyon sa susunod. */
    public interface AccountService {
        /** Pangalan ng naka-login, o null kung bisita. */
        String username();
        void logout();
    }

    /** Isang tawag lang para buksan ang Settings. Palitan ang AccountService kapag handa na ang SQLite. */
    public static void open(final DungeonBound game, Runnable onBack) {
        game.setScreen(new SettingsScreen(game, new AccountService() {
            @Override public String username() { return null; } // TODO: SQLite
            @Override public void logout() { game.setScreen(new LoginScreen(game)); }
        }, onBack));
    }

    // ---- layout (640x360, y pababa) — lahat dapat kasya sa loob ng board/panel
    private static final int BX = 28, BY = 22, BW = 584, BH = 328;               // outer board
    private static final int TAB_X = 48, TAB_Y = 86, TAB_W = 130, TAB_H = 24, TAB_STEP = 28;
    private static final int BACK_Y = 300;
    private static final int PX = 192, PY = 86, PW = 396, PH = 244;              // content panel
    private static final int ROW_X = PX + 12, ROW_W = PW - 24, ROW_H = 22, ROW_STEP = 26, ROW_Y0 = 134;
    private static final int TRACK_X = ROW_X + 148, TRACK_W = 110;               // slider
    private static final int TAB_COUNT = 5, LEFT_COUNT = 6;                      // 5 tab + Back

    private static final Color[] SHADOW = {
            Color.valueOf("462104"), Color.valueOf("3f2214"), Color.valueOf("5e4133")
    };

    private final DungeonBound game;
    private final AccountService account;
    private final Runnable onBack;
    private final Ui ui;
    private final PixelViewport view = new PixelViewport();
    private final Texture panelTex;
    private final NinePatch panel;
    private final Vector2 tmp = new Vector2();
    private final List<List<Row>> rows = new ArrayList<>();

    private boolean tl = true;          // kasalukuyang wika (TL = Tagalog)
    private int leftSel = 0;            // 0..3 = tab, 4 = Back
    private int tab = 0;
    private int row = 0;
    private boolean inContent = false;
    private boolean dragging = false;
    private GameControls.Action listening = null;
    private String toast = "";
    private float toastTimer = 0f;
    private String pendingDiff = null;
    private String stagedDiff = null;   // ←/→ preview; Enter opens the confirm
    private int confirmSel = 1;         // 0 = Oo/I-reset, 1 = Kanselahin

    public SettingsScreen(DungeonBound game, AccountService account, Runnable onBack) {
        this.game = game;
        this.account = account;
        this.onBack = onBack;
        this.ui = game.getUi();

        panelTex = new Texture(Gdx.files.internal("ui/frame_clean.png"));
        panelTex.setFilter(Texture.TextureFilter.Nearest, Texture.TextureFilter.Nearest);
        panel = new NinePatch(panelTex, 8, 8, 15, 15);

        buildRows();
    }

    // ------------------------------------------------------------- rows

    private String text(String tagalog, String english) {
        return tl ? tagalog : english;
    }

    private abstract class Row {
        abstract String label();
        String value() { return ""; }
        float slider() { return -1f; }          // -1 = hindi slider
        boolean checked() { return false; }
        void adjust(int dir) {}
        void setSlider(float v) {}
        void activate() {}
    }

    private final class SimpleRow extends Row {
        private final String t, e;
        private final Runnable action;
        SimpleRow(String t, String e, Runnable action) { this.t = t; this.e = e; this.action = action; }
        @Override String label() { return text(t, e); }
        @Override void activate() { action.run(); }
    }

    private final class VolumeRow extends Row {
        private final int kind; // 0 music, 1 ambience, 2 sfx
        private final String t, e;
        VolumeRow(int kind, String t, String e) { this.kind = kind; this.t = t; this.e = e; }

        private float get() {
            AudioManager a = AudioManager.getInstance();
            return kind == 0 ? a.getMusicVolume() : kind == 1 ? a.getAmbienceVolume() : a.getSfxVolume();
        }
        private void set(float v) {
            AudioManager a = AudioManager.getInstance();
            if (kind == 0) a.setMusicVolume(v);
            else if (kind == 1) a.setAmbienceVolume(v);
            else a.setSfxVolume(v);
        }
        @Override String label() { return text(t, e); }
        @Override String value() { return Math.round(get() * 100f) + "%"; }
        @Override float slider() { return get(); }
        @Override void adjust(int dir) {
            set(MathUtils.clamp(Math.round(get() * 10f) / 10f + dir * 0.1f, 0f, 1f));
        }
        @Override void setSlider(float v) { set(MathUtils.clamp(Math.round(v * 20f) / 20f, 0f, 1f)); }
    }

    private final class KeyRow extends Row {
        private final GameControls.Action action;
        private final String t, e;
        KeyRow(GameControls.Action action, String t, String e) { this.action = action; this.t = t; this.e = e; }
        @Override String label() { return text(t, e); }
        @Override String value() {
            if (listening == action) return "...";
            StringBuilder sb = new StringBuilder();
            for (int k : GameControls.get(action)) {
                if (sb.length() > 0) sb.append(" / ");
                sb.append(Input.Keys.toString(k));
            }
            return sb.toString();
        }
        @Override void activate() { listening = action; }
    }

    private final class LangRow extends Row {
        private final Lang lang;
        private final String name;
        LangRow(Lang lang, String name) { this.lang = lang; this.name = name; }
        @Override String label() { return name; }
        @Override boolean checked() { return game.getSelectedLanguage() == lang; }
        @Override void activate() { game.setLanguage(lang); }
    }

    /** One difficulty option drawn as a radio-style toggle (checked when active). */
    private final class DiffRow extends Row {
        private final String modeKey;   // "Beginner" | "Intermediate" | "Hardcore"
        private final String labelTl;
        private final String labelEn;
        DiffRow(String modeKey, String labelTl, String labelEn) {
            this.modeKey = modeKey;
            this.labelTl = labelTl;
            this.labelEn = labelEn;
        }
        @Override String label() { return text(labelTl, labelEn); }
        @Override boolean checked() {
            String cur = pendingDiff != null ? pendingDiff
                    : (stagedDiff != null ? stagedDiff : DungeonBound.getDifficultyPref());
            return modeKey.equalsIgnoreCase(cur);
        }
        @Override void activate() {
            String current = DungeonBound.getDifficultyPref();
            if (modeKey.equalsIgnoreCase(current)) {
                showToast(text("Pareho pa rin ang hirap", "Difficulty unchanged"));
                return;
            }
            // Open confirm dialog (changing difficulty resets the run)
            pendingDiff = modeKey;
            stagedDiff = modeKey;
            confirmSel = 1;
            AudioManager.getInstance().playSettingsClick();
        }
    }

    private void buildRows() {
        // 0: Account
        List<Row> acc = new ArrayList<>();
        acc.add(new SimpleRow("Palitan ang Password", "Change Password", () ->
                showToast(text("Susunod: SQLite", "Coming soon: SQLite")))); // TODO: SQLite
        acc.add(new SimpleRow("Mag-logout", "Log out", account::logout));
        rows.add(acc);

        // 1: Gameplay Layout (control scheme, key bindings, tutorial)
        List<Row> gp = new ArrayList<>();
        // Difficulty as radio-style toggles (Easy / Normal / Hard) — same UX as Language / Fullscreen
        gp.add(new DiffRow("Beginner", "MADALI (Easy)", "EASY"));
        gp.add(new DiffRow("Intermediate", "NORMAL", "NORMAL"));
        gp.add(new DiffRow("Hardcore", "MAHIRAP (Hard)", "HARD"));
        gp.add(new Row() {
            @Override String label() { return text("Kontrol sa Laro", "Control Mode"); }
            @Override String value() { return DungeonBound.getControlSchemePref().label; }
            @Override void adjust(int dir) {
                DungeonBound.ControlScheme[] vals = DungeonBound.ControlScheme.values();
                int next = (DungeonBound.getControlSchemePref().ordinal() + dir + vals.length) % vals.length;
                DungeonBound.setControlSchemePref(vals[next]);
            }
            @Override void activate() { adjust(1); }
        });
        gp.add(new KeyRow(GameControls.Action.LEFT, "Pakaliwa", "Move Left"));
        gp.add(new KeyRow(GameControls.Action.RIGHT, "Pakanan", "Move Right"));
        gp.add(new KeyRow(GameControls.Action.SELECT, "Piliin", "Select"));
        gp.add(new KeyRow(GameControls.Action.BACK, "Bumalik", "Back"));
        gp.add(new SimpleRow("Ulitin ang Tutorial", "Replay Tutorial", () -> {
            DungeonBound.requestTutorialReplay();
            showToast(text("Uulitin ang tutorial pagbalik", "Tutorial will replay on resume"));
        }));
        gp.add(new SimpleRow("I-reset sa Default", "Reset to Default", () -> {
            for (GameControls.Action a : GameControls.Action.values()) GameControls.set(a, a.defaults);
            DungeonBound.setControlSchemePref(DungeonBound.ControlScheme.WASD);
            showToast(text("Naibalik na ang default", "Defaults restored"));
        }));
        rows.add(gp);

        // 2: Audio
        List<Row> au = new ArrayList<>();
        au.add(new VolumeRow(0, "Musika", "Music"));
        au.add(new VolumeRow(1, "Paligid", "Ambience"));
        au.add(new VolumeRow(2, "Epekto (SFX)", "Effects (SFX)"));
        rows.add(au);

        // 3: Display
        List<Row> dp = new ArrayList<>();
        dp.add(new Row() {
            @Override String label() { return text("Buong Screen", "Fullscreen"); }
            @Override boolean checked() { return game.getDisplayMode() == DungeonBound.DisplayModeOption.FULLSCREEN; }
            @Override void activate() { game.changeDisplayModeWithLoading(DungeonBound.DisplayModeOption.FULLSCREEN, SettingsScreen.this); }
        });
        dp.add(new Row() {
            @Override String label() { return "Windowed"; }
            @Override boolean checked() { return game.getDisplayMode() == DungeonBound.DisplayModeOption.WINDOWED; }
            @Override void activate() { game.changeDisplayModeWithLoading(DungeonBound.DisplayModeOption.WINDOWED, SettingsScreen.this); }
        });
        dp.add(new Row() {
            @Override String label() { return text("Resolusyon (Windowed)", "Resolution (Windowed)"); }
            @Override String value() {
                int[] res = DungeonBound.WINDOW_RESOLUTIONS[game.getWindowResolutionIndex()];
                return res[0] + "x" + res[1];
            }
            @Override void adjust(int dir) {
                int next = (game.getWindowResolutionIndex() + dir + DungeonBound.WINDOW_RESOLUTIONS.length) % DungeonBound.WINDOW_RESOLUTIONS.length;
                game.changeWindowResolutionWithLoading(next, SettingsScreen.this);
            }
            @Override void activate() {
                int next = (game.getWindowResolutionIndex() + 1) % DungeonBound.WINDOW_RESOLUTIONS.length;
                game.changeWindowResolutionWithLoading(next, SettingsScreen.this);
            }
        });
        dp.add(new Row() {
            @Override String label() { return "VSync"; }
            @Override boolean checked() { return game.isVsyncEnabled(); }
            @Override void adjust(int dir) { game.toggleVsync(); }
            @Override void activate() { game.toggleVsync(); }
        });
        rows.add(dp);

        // 4: Language
        List<Row> lg = new ArrayList<>();
        lg.add(new LangRow(Lang.TL, "Tagalog"));
        lg.add(new LangRow(Lang.EN, "English"));
        rows.add(lg);
    }

    private List<Row> curRows() { return rows.get(tab); }

    private void showToast(String s) {
        toast = s;
        toastTimer = 2f;
    }

    /** Called when the player confirms the difficulty reset dialog. */
    private void applyConfirm() {
        if (confirmSel == 0 && pendingDiff != null) {
            String chosen = pendingDiff;
            DungeonBound.setDifficultyPref(chosen);
            // I-reset ang run para talagang mag-apply ang bagong hirap (stats, enemies, progress)
            DungeonBound.requestGameReset();
            pendingDiff = null;
            stagedDiff = null;
            AudioManager.getInstance().playSettingsClick();
            showToast(text("Hirap: " + difficultyLabel(chosen) + " - nire-reset...",
                           "Difficulty: " + difficultyLabel(chosen) + " - resetting..."));
            onBack.run();
        } else {
            // Kanselahin — walang binago
            pendingDiff = null;
            stagedDiff = null;
            AudioManager.getInstance().playSettingsClick();
        }
    }

    private String difficultyLabel(String d) {
        if ("Beginner".equalsIgnoreCase(d))  return tl ? "MADALI (Easy)"   : "EASY";
        if ("Hardcore".equalsIgnoreCase(d))  return tl ? "MAHIRAP (Hard)"  : "HARD";
        return "NORMAL";
    }

    // ------------------------------------------------------------- navigation

    private void move(int d) {
        if (!inContent) {
            int old = leftSel;
            leftSel = (leftSel + d + LEFT_COUNT) % LEFT_COUNT;
            if (leftSel < TAB_COUNT) { tab = leftSel; row = 0; }
            if (old != leftSel) AudioManager.getInstance().playSettingsHover();
        } else {
            int n = curRows().size();
            int old = row;
            row = (row + d + n) % n;
            if (old != row) AudioManager.getInstance().playSettingsHover();
        }
    }

    private void enterContent() {
        if (leftSel < TAB_COUNT) {
            inContent = true;
            row = 0;
            AudioManager.getInstance().playSettingsClick();
        }
    }

    private void leaveContent() {
        inContent = false;
        AudioManager.getInstance().playBtnDeselect();
    }

    private static boolean isUp(int k) { return k == Input.Keys.UP || k == Input.Keys.W; }
    private static boolean isDown(int k) { return k == Input.Keys.DOWN || k == Input.Keys.S; }
    private static boolean isLeft(int k) { return k == Input.Keys.LEFT || GameControls.is(GameControls.Action.LEFT, k); }
    private static boolean isRight(int k) { return k == Input.Keys.RIGHT || GameControls.is(GameControls.Action.RIGHT, k); }
    private static boolean isSelect(int k) { return k == Input.Keys.ENTER || GameControls.is(GameControls.Action.SELECT, k); }
    private static boolean isBack(int k) { return k == Input.Keys.ESCAPE || GameControls.is(GameControls.Action.BACK, k); }

    // ------------------------------------------------------------- hit tests (640x360, y pababa)

    private static int leftY(int i) { return i < TAB_COUNT ? TAB_Y + i * TAB_STEP : BACK_Y; }

    private int leftHit(float x, float y) {
        for (int i = 0; i < LEFT_COUNT; i++) {
            int by = leftY(i);
            if (x >= TAB_X && x < TAB_X + TAB_W && y >= by && y < by + TAB_H) return i;
        }
        return -1;
    }

    private int rowHit(float x, float y) {
        List<Row> list = curRows();
        for (int i = 0; i < list.size(); i++) {
            int by = ROW_Y0 + i * ROW_STEP;
            if (x >= ROW_X && x < ROW_X + ROW_W && y >= by && y < by + ROW_H) return i;
        }
        return -1;
    }

    private Vector2 toUi(int sx, int sy) {
        view.unproject(tmp.set(sx, sy));
        tmp.y = PixelViewport.H - tmp.y;
        return tmp;
    }

    private void dragSlider(float x) {
        Row r = curRows().get(row);
        if (r.slider() >= 0f) r.setSlider((x - TRACK_X) / TRACK_W);
    }

    // ------------------------------------------------------------- input

    private final InputAdapter input = new InputAdapter() {
        @Override
        public boolean keyDown(int k) {
            if (listening != null) {
                if (k != Input.Keys.ESCAPE) {
                    int[] keys = GameControls.get(listening).clone();
                    if (keys.length == 0) keys = new int[]{k}; else keys[0] = k;
                    GameControls.set(listening, keys);
                }
                listening = null;
                return true;
            }
            // confirm dialog intercepts all input
            if (pendingDiff != null) {
                if (isLeft(k) || isRight(k) || isUp(k) || isDown(k)) {
                    confirmSel = 1 - confirmSel;   // toggle between 0 and 1
                    AudioManager.getInstance().playSettingsHover();
                    return true;
                }
                if (isSelect(k)) {
                    applyConfirm();
                    return true;
                }
                if (isBack(k)) {
                    pendingDiff = null;
                    stagedDiff = null;
                    return true;
                }
                return true;
            }
            if (isUp(k)) { move(-1); return true; }
            if (isDown(k)) { move(1); return true; }
            if (isRight(k)) {
                if (!inContent) enterContent();
                else {
                    curRows().get(row).adjust(1);
                    AudioManager.getInstance().playSettingsClick();
                }
                return true;
            }
            if (isLeft(k)) {
                if (inContent) {
                    Row r = curRows().get(row);
                    if (r.slider() >= 0f) {
                        r.adjust(-1);
                        AudioManager.getInstance().playSettingsClick();
                    } else leaveContent();
                }
                return true;
            }
            if (isSelect(k)) {
                if (!inContent) {
                    if (leftSel == TAB_COUNT) {
                        AudioManager.getInstance().playBtnDeselect();
                        onBack.run();
                    } else enterContent();
                } else {
                    AudioManager.getInstance().playSettingsClick();
                    curRows().get(row).activate();
                }
                return true;
            }
            if (isBack(k)) {
                if (inContent) leaveContent();
                else {
                    AudioManager.getInstance().playBtnDeselect();
                    onBack.run();
                }
                return true;
            }
            return false;
        }

        @Override
        public boolean mouseMoved(int sx, int sy) {
            if (listening != null) return false;
            Vector2 p = toUi(sx, sy);
            int l = leftHit(p.x, p.y);
            if (l >= 0) {
                if (inContent || leftSel != l) {
                    AudioManager.getInstance().playSettingsHover();
                }
                leftSel = l;
                if (l < TAB_COUNT) { tab = l; row = 0; }
                inContent = false;
                return true;
            }
            int r = rowHit(p.x, p.y);
            if (r >= 0) {
                if (!inContent || row != r) {
                    AudioManager.getInstance().playSettingsHover();
                }
                inContent = true;
                row = r;
                return true;
            }
            return false;
        }

        @Override
        public boolean touchDown(int sx, int sy, int pointer, int button) {
            if (listening != null) { listening = null; return true; }
            // confirm dialog intercepts touch
            if (pendingDiff != null) {
                Vector2 p = toUi(sx, sy);
                int pw = 310, ph = 130;
                int dlgX = (640 - pw) / 2, dlgY = (360 - ph) / 2;
                int bw = 120, bh = 26, gap = 10;
                int bTotalW = bw * 2 + gap;
                int bx0 = dlgX + (pw - bTotalW) / 2;
                int bx1 = bx0 + bw + gap;
                int bby = dlgY + 14;
                if (p.x >= bx0 && p.x < bx0 + bw && p.y >= bby && p.y < bby + bh) {
                    confirmSel = 0; applyConfirm();
                } else if (p.x >= bx1 && p.x < bx1 + bw && p.y >= bby && p.y < bby + bh) {
                    pendingDiff = null;
                    stagedDiff = null;
                }
                return true;
            }
            Vector2 p = toUi(sx, sy);
            int l = leftHit(p.x, p.y);
            if (l >= 0) {
                leftSel = l;
                inContent = false;
                if (l == TAB_COUNT) {
                    AudioManager.getInstance().playBtnDeselect();
                    onBack.run();
                } else {
                    AudioManager.getInstance().playSettingsClick();
                    tab = l;
                    row = 0;
                }
                return true;
            }
            int r = rowHit(p.x, p.y);
            if (r >= 0) {
                inContent = true;
                row = r;
                Row rw = curRows().get(r);
                AudioManager.getInstance().playSettingsClick();
                if (rw.slider() >= 0f) { dragging = true; dragSlider(p.x); }
                else rw.activate();
                return true;
            }
            return false;
        }

        @Override
        public boolean touchDragged(int sx, int sy, int pointer) {
            if (!dragging) return false;
            dragSlider(toUi(sx, sy).x);
            return true;
        }

        @Override
        public boolean touchUp(int sx, int sy, int pointer, int button) {
            boolean was = dragging;
            dragging = false;
            return was;
        }
    };

    // ------------------------------------------------------------- Screen

    @Override
    public void show() {
        Gdx.input.setInputProcessor(input);
        AudioManager.getInstance().cancelFade();
        if (!AudioManager.getInstance().isMusicPlaying()) {
            AudioManager.getInstance().playTitleMusic();
        }
    }

    @Override
    public void hide() {
        Gdx.input.setInputProcessor(null);
        AudioManager.getInstance().saveSettings();
    }

    @Override
    public void resize(int width, int height) {
        view.update(width, height, true);
    }

    @Override
    public void render(float delta) {
        tl = Lang.isTL();
        if (toastTimer > 0f) toastTimer -= delta;
        AudioManager.getInstance().update(delta);

        ScreenUtils.clear(Ui.BG);
        view.apply(true);
        ui.batch.setProjectionMatrix(view.getCamera().combined);
        ui.batch.begin();

        // malaking 9-slice board + scroll sa gilid + fleur sa taas
        ui.board(BX, BY, BW, BH, true);
        // Title + subtitle inside the board (pushed a bit lower so they clear the top edge)
        ui.text(ui.title, text("Mga Setting", "Settings"), BX + 20, BY + 52, Ui.CREAM);
        ui.textRight(ui.body, text("ENTER = Piliin   ESC = Bumalik", "ENTER = Select   ESC = Back"),
                BX + BW - 18, BY + 52, Ui.SUB);
        ui.rect(BX + 16, BY + 62, BW - 32, 1, Ui.EDGE);

        drawTabs();

        // content panel (9-slice) — text only drawn inside this box
        panel.draw(ui.batch, PX, Ui.up(PY, PH), PW, PH);
        drawContent();

        ui.batch.end();

        // ---- confirm dialog para sa difficulty reset ----
        if (pendingDiff != null) {
            drawConfirmDialog();
        }
    }

    /** Semi-transparent overlay + warning panel para sa difficulty reset confirm. */
    private void drawConfirmDialog() {
        // dark overlay
        ui.batch.begin();
        ui.rect(0, 0, 640, 360, new Color(0f, 0f, 0f, 0.65f));

        // panel
        int pw = 310, ph = 130;
        int px = (640 - pw) / 2, py = (360 - ph) / 2;
        ui.rect(px - 2, py - 2, pw + 4, ph + 4, Color.valueOf("cc3030"));   // red border
        ui.rect(px, py, pw, ph, new Color(0.08f, 0.06f, 0.05f, 1f));         // dark fill

        // header
        String header = tl ? "\u26a0 BABALA!" : "\u26a0 WARNING!";
        ui.text(ui.title, header, px + 10, py + ph - 16, Color.valueOf("ff5555"));

        // body
        String mode  = difficultyLabel(pendingDiff);
        String body1 = tl
                ? "Papalitan ang Antas ng Hirap ng: " + mode
                : "Difficulty will change to: " + mode;
        String body2 = tl
                ? "Miri-reset ang levels at pera sa simula!"
                : "Your levels and money will be reset!";
        ui.text(ui.body, body1, px + 10, py + ph - 42, Ui.CREAM);
        ui.text(ui.body, body2, px + 10, py + ph - 60, new Color(1f, 0.85f, 0.5f, 1f));

        // buttons
        int bw = 120, bh = 26, gap = 10;
        int bTotalW = bw * 2 + gap;
        int bx0 = px + (pw - bTotalW) / 2;
        int bby = py + 14;

        // [I-reset] (sel=0) / [Kanselahin] (sel=1)
        boolean s0 = confirmSel == 0, s1 = confirmSel == 1;
        ui.rect(bx0,           bby, bw, bh, s0 ? Color.valueOf("ff5555") : Ui.EDGE);
        ui.rect(bx0 + 1,       bby + 1, bw - 2, bh - 2, s0 ? new Color(0.6f,0.1f,0.1f,1f) : Ui.BTN);
        ui.text(ui.body, tl ? "I-reset at Ituloy" : "Reset & Continue",
                bx0 + 8, bby + bh - 8, s0 ? Ui.CREAM : Ui.SUB);

        int bx1 = bx0 + bw + gap;
        ui.rect(bx1,           bby, bw, bh, s1 ? Ui.GOLD : Ui.EDGE);
        ui.rect(bx1 + 1,       bby + 1, bw - 2, bh - 2, s1 ? Ui.BTN_ON : Ui.BTN);
        ui.text(ui.body, tl ? "Kanselahin" : "Cancel",
                bx1 + 8, bby + bh - 8, s1 ? Ui.GOLD : Ui.SUB);

        ui.batch.end();
    }

    private String[] tabNames() {
        return tl
                ? new String[]{"Account", "Layout ng Laro", "Tunog", "Screen", "Wika"}
                : new String[]{"Account", "Gameplay Layout", "Audio", "Display", "Language"};
    }

    private void button(int x, int y, int w, int h, boolean on, boolean gold) {
        for (int s = 0; s < SHADOW.length; s++) ui.rect(x, y + h + s, w, 1, SHADOW[s]);
        int bw = gold ? 2 : 1;
        ui.rect(x, y, w, h, gold ? Ui.GOLD : Ui.EDGE);
        ui.rect(x + bw, y + bw, w - 2 * bw, h - 2 * bw, on ? Ui.BTN_ON : Ui.BTN);
    }

    private void drawTabs() {
        String[] names = tabNames();
        for (int i = 0; i < LEFT_COUNT; i++) {
            boolean focused = !inContent && leftSel == i;
            boolean active = i == tab && i < TAB_COUNT;
            int y = leftY(i);
            button(TAB_X, y, TAB_W, TAB_H, active || focused, focused);
            String label = i < TAB_COUNT ? names[i] : text("Bumalik", "Back");
            ui.text(ui.body, label, TAB_X + 8, y + TAB_H - 8, focused ? Ui.GOLD : Ui.CREAM);
        }
    }

    private String header() {
        switch (tab) {
            case 0: {
                String who = account.username();
                return text("Naka-login bilang: ", "Logged in as: ") + (who == null ? text("Bisita", "Guest") : who);
            }
            case 1:
                return listening != null
                        ? text("Pindutin ang bagong key (Esc = kanselahin)", "Press a new key (Esc = cancel)")
                        : text("Layout ng kontrol", "Control layout");
            case 2: return text("Lakas ng tunog", "Volume");
            case 3: return text("Ayos ng screen", "Display settings");
            default: return text("Wika ng laro", "Game language");
        }
    }

    private void drawContent() {
        // Text only — boxes stay. Baseline sits inside each row; value stays on the right.
        // Header sits lower so it is not cramped against the panel top edge.
        int headerY = PY + 32;
        ui.text(ui.body, clip(header(), PW - 36), ROW_X, headerY, listening != null ? Ui.GOLD : Ui.SUB);

        List<Row> list = curRows();
        int panelBottom = PY + PH - 14;
        for (int i = 0; i < list.size(); i++) {
            int y = ROW_Y0 + i * ROW_STEP;
            if (y + ROW_H > panelBottom) break;
            Row r = list.get(i);
            boolean on = inContent && i == row;
            button(ROW_X, y, ROW_W, ROW_H, on, on);
            int textY = y + ROW_H - 7;

            float s = r.slider();
            String v = r.value();
            boolean hasToggle = (s < 0f && v.isEmpty()); // boolean rows use checked() as a switch
            int reserved = s >= 0f ? (ROW_X + ROW_W - TRACK_X + 8)
                    : (hasToggle ? 40 : (v.isEmpty() ? 18 : 8 + v.length() * 7));
            ui.text(ui.body, clip(r.label(), ROW_W - reserved - 12), ROW_X + 8, textY, on ? Ui.GOLD : Ui.CREAM);
            if (s >= 0f) {
                drawSlider(y, s, on);
                ui.textRight(ui.body, v, ROW_X + ROW_W - 8, textY, on ? Ui.GOLD : Ui.SUB);
            } else if (!v.isEmpty()) {
                ui.textRight(ui.body, v, ROW_X + ROW_W - 8, textY, on ? Ui.GOLD : Ui.SUB);
            } else if (hasToggle) {
                // Proper on/off switch indicator (visible whether checked or not)
                drawToggle(y, r.checked(), on);
            }
        }

        if (toastTimer > 0f) ui.text(ui.body, clip(toast, PW - 36), ROW_X, panelBottom - 2, Ui.GOLD);
    }

    /** Keep a string from running past the row into the value. */
    private static String clip(String s, int maxPx) {
        if (s == null || s.isEmpty()) return "";
        int max = Math.max(4, maxPx / 7);
        if (s.length() <= max) return s;
        return s.substring(0, max - 1) + ".";
    }

    private void drawSlider(int rowY, float value, boolean on) {
        int ty = rowY + 10;
        int fill = Math.round(TRACK_W * value);
        ui.rect(TRACK_X, ty, TRACK_W, 3, Ui.BG);
        ui.rect(TRACK_X, ty, fill, 3, Ui.GOLD);
        ui.rect(TRACK_X + fill - 2, ty - 3, 4, 10, on ? Ui.CREAM : Ui.EDGE); // knob
    }

    /** Compact on/off switch drawn on the right of a settings row. */
    private void drawToggle(int rowY, boolean checked, boolean selected) {
        int tw = 28, th = 12;
        int tx = ROW_X + ROW_W - tw - 8;
        int ty = rowY + (ROW_H - th) / 2;
        // track
        ui.rect(tx, ty, tw, th, checked ? Ui.GOLD : Ui.BG);
        // border
        ui.rect(tx, ty, tw, 1, Ui.EDGE);
        ui.rect(tx, ty + th - 1, tw, 1, Ui.EDGE);
        ui.rect(tx, ty, 1, th, Ui.EDGE);
        ui.rect(tx + tw - 1, ty, 1, th, Ui.EDGE);
        // knob
        int kw = 10, kh = 10;
        int kx = checked ? (tx + tw - kw - 1) : (tx + 1);
        int ky = ty + (th - kh) / 2;
        ui.rect(kx, ky, kw, kh, selected ? Ui.CREAM : (checked ? Ui.CREAM : Ui.SUB));
    }

    @Override
    public void dispose() {
        panelTex.dispose(); // Ui ay shared; huwag i-dispose dito
    }
}
