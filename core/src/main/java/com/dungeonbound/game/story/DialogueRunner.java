package com.dungeonbound.game.story;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.GlyphLayout;
import com.badlogic.gdx.graphics.g2d.NinePatch;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.Group;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.InputListener;
import com.badlogic.gdx.scenes.scene2d.Touchable;
import com.badlogic.gdx.scenes.scene2d.ui.Image;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.utils.ClickListener;
import com.badlogic.gdx.scenes.scene2d.utils.NinePatchDrawable;
import com.badlogic.gdx.scenes.scene2d.utils.TextureRegionDrawable;
import com.badlogic.gdx.utils.Align;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.Disposable;
import com.badlogic.gdx.utils.ObjectMap;

import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Supplier;
import com.dungeonbound.game.ui.JuicyText;

/**
 * "Juicy" dialogue runner (gear-belt box: ui/story/ui_dialogue_box.png + ui_option_bar_1..3.png).
 *
 * Box: name tab on the top-left, portrait inside on the left (bobs while the text types), typewriter text with pauses,
 * letter pop, {w} wave, {s} shake, {y}{r}{b}{g} colours (see JuicyText), bouncing continue arrow.
 *
 * Script steps: line, options (max 3), input (the player types a name), action, waitUntil, label, jump, stop.
 * SPACE / ENTER / click = next line (the first press finishes the typing). Options: click a bar or press 1-3.
 * While a waitUntil step is active the UI hides (the player does what the NPC asked, e.g. open the Quest).
 * root goes on the Stage; call layout(hw, hh) from resize and update(dt) every frame.
 */
public class DialogueRunner implements Disposable {
    public final Group root = new Group();

    private enum Type { LINE, OPTIONS, INPUT, ACTION, WAIT, LABEL, JUMP, STOP }

    private static class Reply {
        final Speaker who; final String text; final Supplier<String> live;
        Reply(Speaker w, String t) { who = w; text = t; live = null; }
        Reply(Speaker w, Supplier<String> live) { who = w; text = null; this.live = live; }
        String resolve() { return live != null ? live.get() : text; }
    }

    public static class Option {
        final String text; final Reply reply; final String gotoLabel; final Runnable run;
        Color hoverColor;
        String desc;
        Option(String text, Reply reply, String gotoLabel, Runnable run) {
            this.text = text; this.reply = reply; this.gotoLabel = gotoLabel; this.run = run; }
        public Option hover(Color color, String description) {
            this.hoverColor = color;
            this.desc = description;
            return this;
        }
    }

    private static class Step {
        Type type; Speaker speaker; String text, label, hint, def; int maxLen;
        Runnable action; BooleanSupplier cond; Array<Option> options; Consumer<String> onInput;
        float timeout, waited; Speaker remindWho; String remindText;   // WAIT steps that repeat a reminder
    }

    private final Array<Step> steps = new Array<>();
    private final ObjectMap<String, Integer> labels = new ObjectMap<>();

    // ---------- script builder ----------
    public DialogueRunner line(Speaker who, String text) {
        Step s = new Step(); s.type = Type.LINE; s.speaker = who; s.text = text; steps.add(s); return this; }

    /** Max 3 options (the UI has 3 bars). They are "spoken" by the player speaker (setPlayer). */
    public DialogueRunner options(Option... opts) {
        if (opts.length > 3) throw new IllegalArgumentException("UI supports at most 3 options");
        Step s = new Step(); s.type = Type.OPTIONS; s.options = new Array<>(opts); steps.add(s); return this; }

    public static Option opt(String text) { return new Option(text, null, null, null); }
    public static Option opt(String text, Speaker replyWho, String replyText) {
        return new Option(text, new Reply(replyWho, replyText), null, null); }
    /** Reply text is built when the line is shown (e.g. controls that depend on the chosen scheme). */
    public static Option opt(String text, Speaker replyWho, Supplier<String> replyText) {
        return new Option(text, new Reply(replyWho, replyText), null, null); }
    public static Option optGoto(String text, String label) { return new Option(text, null, label, null); }
    public static Option optGotoRun(String text, String label, Runnable run) { return new Option(text, null, label, run); }
    public static Option optRun(String text, Runnable run) { return new Option(text, null, null, run); }
    /** Runs something AND gets a spoken reply (e.g. the difficulty choice, with a different answer for each). */
    public static Option optRunReply(String text, Runnable run, Speaker replyWho, String replyText) {
        return new Option(text, new Reply(replyWho, replyText), null, run); }

    /** The player types a short text (name / nickname). Empty input gives def. onInput gets the final text. */
    public DialogueRunner input(String hint, int maxLen, String def, Consumer<String> onInput) {
        Step s = new Step(); s.type = Type.INPUT; s.hint = hint; s.maxLen = maxLen; s.def = def; s.onInput = onInput;
        steps.add(s); return this; }

    public DialogueRunner action(Runnable r) {
        Step s = new Step(); s.type = Type.ACTION; s.action = r; steps.add(s); return this; }

    public DialogueRunner waitUntil(BooleanSupplier cond) {
        Step s = new Step(); s.type = Type.WAIT; s.cond = cond; steps.add(s); return this; }

    /**
     * Like waitUntil, but if the player has not done it after `seconds`, `who` says `reminder` and the wait starts again
     * (repeats until cond is true). The world keeps running during the wait; only the reminder pauses it while it is shown.
     */
    public DialogueRunner waitUntil(BooleanSupplier cond, float seconds, Speaker who, String reminder) {
        Step s = new Step(); s.type = Type.WAIT; s.cond = cond;
        s.timeout = seconds; s.remindWho = who; s.remindText = reminder; steps.add(s); return this; }

    public DialogueRunner label(String name) {
        Step s = new Step(); s.type = Type.LABEL; s.label = name; labels.put(name, steps.size); steps.add(s); return this; }

    public DialogueRunner jump(String name) {
        Step s = new Step(); s.type = Type.JUMP; s.label = name; steps.add(s); return this; }

    /** Ends the conversation (use it before the next label block). */
    public DialogueRunner stop() { Step s = new Step(); s.type = Type.STOP; steps.add(s); return this; }

    // ---------- UI ----------
    private static final float BOX_W = 656f, BAR_W = 364f;
    private static final float BOX_PAD_R = 0.05f, BOX_PAD_T = 0.17f, BOX_PAD_B = 0.15f;
    private static final float BAR_PAD = 0.17f;
    private static final float PORT = 108f;                       // portrait frame size (restored for Norsh / NPCs)
    private static final float PORT_INNER = 84f;                  // portrait image size inside the frame (centered)
    private static final float TEXT_PX = 20f;
    private float textPx = TEXT_PX;
    private static final float FIELD_W = 340f, FIELD_H = 48f, INPUT_PX = 28f;   // name field, right of portrait
    private static final Color INK = new Color(0.20f, 0.11f, 0.05f, 1f);    // dark brown (the frame interior is white)
    private static final Color BROWN = new Color(0.62f, 0.33f, 0.04f, 1f);

    private final Texture texBox, texTab, texFrame, texArrow, texPixel;
    private final Texture[] texBars = new Texture[3];
    private final Group boxGroup = new Group(), optionsGroup = new Group(), portraitGroup = new Group();
    private final Image boxImg, tabImg, frameImg, portraitImg, arrowImg;
    private final Image fieldFill, fieldLine, caretImg;                    // name field (INPUT step): cream field, underline, blinking caret
    private final float fieldY;
    private final Image[] barImages = new Image[3];
    private final Label[] barLabels = new Label[3];
    private final Label tabLabel, promptLabel, inputLabel, okLabel;
    private final JuicyText text;
    private final GlyphLayout glyph = new GlyphLayout();
    private final BitmapFont font;
    private final Supplier<String> playerName;
    private Speaker playerSpeaker;
    private final float boxH;
    private final float textBottom, textTop;

    public DialogueRunner(BitmapFont font, Supplier<String> playerName) {
        this.font = font; this.playerName = playerName;
        texBox = linear(new Texture(Gdx.files.internal("ui/story/ui_dialogue_box.png")));
        texTab = linear(new Texture(Gdx.files.internal("ui/story/ui_name_tab.png")));
        texFrame = linear(new Texture(Gdx.files.internal("ui/story/ui_portrait_frame.png")));
        texArrow = linear(new Texture(Gdx.files.internal("ui/story/ui_arrow.png")));
        for (int i = 0; i < 3; i++) texBars[i] = linear(new Texture(Gdx.files.internal("ui/story/ui_option_bar_" + (i + 1) + ".png")));

        boxH = BOX_W * texBox.getHeight() / texBox.getWidth();
        boxImg = new Image(texBox); boxImg.setSize(BOX_W, boxH);
        boxGroup.setSize(BOX_W, boxH);
        boxGroup.addActor(boxImg);
        textTop = boxH * (1 - BOX_PAD_T) - 6f; textBottom = boxH * BOX_PAD_B;

        // portrait (frame + picture), left inside the box — image is smaller and centered in the frame
        frameImg = new Image(texFrame); frameImg.setSize(PORT, PORT);
        float portPad = (PORT - PORT_INNER) / 2f;
        portraitImg = new Image(); portraitImg.setSize(PORT_INNER, PORT_INNER); portraitImg.setPosition(portPad, portPad);
        portraitGroup.setSize(PORT, PORT);
        portraitGroup.addActor(frameImg); portraitGroup.addActor(portraitImg);
        portraitGroup.setPosition(36f, (boxH - PORT) / 2f);

        Label.LabelStyle ink = new Label.LabelStyle(font, INK);
        Label.LabelStyle brown = new Label.LabelStyle(font, BROWN);

        // name tab, top-left, straddling the top border
        tabImg = new Image(new NinePatchDrawable(new NinePatch(texTab, 24, 24, 24, 24)));
        tabLabel = new Label("", brown);
        tabLabel.setFontScale(21f / 32f); tabLabel.setAlignment(Align.center);
        tabLabel.setTouchable(Touchable.disabled);

        text = new JuicyText(font, INK);
        text.setPx(TEXT_PX);
        text.setTouchable(Touchable.disabled);

        // ---- name field: hint on top, field in the middle, [ENTER] OK below.
        //      Anchored to the right of the portrait so it never sits on top of the face.
        Pixmap pm = new Pixmap(1, 1, Pixmap.Format.RGBA8888); pm.setColor(Color.WHITE); pm.fill();
        texPixel = new Texture(pm); pm.dispose();
        fieldY = boxH * 0.37f;
        // leave room for portrait (left) + gap, then centre the field in the remaining space
        float fieldLeft = 36f + PORT + 28f;
        float fieldX = fieldLeft + Math.max(0f, (BOX_W - fieldLeft - 28f - FIELD_W) / 2f);
        fieldFill = new Image(texPixel); fieldFill.setBounds(fieldX, fieldY, FIELD_W, FIELD_H);
        fieldFill.setColor(0.98f, 0.93f, 0.82f, 1f); fieldFill.setTouchable(Touchable.disabled);
        fieldLine = new Image(texPixel); fieldLine.setBounds(fieldX, fieldY, FIELD_W, 3f);
        fieldLine.setColor(BROWN); fieldLine.setTouchable(Touchable.disabled);
        caretImg = new Image(texPixel); caretImg.setSize(2f, 28f);
        caretImg.setColor(INK); caretImg.setTouchable(Touchable.disabled);
        fieldFill.setVisible(false); fieldLine.setVisible(false); caretImg.setVisible(false);

        promptLabel = new Label("", brown); promptLabel.setFontScale(18f / 32f);
        promptLabel.setAlignment(Align.center);
        promptLabel.setBounds(fieldLeft, fieldY + FIELD_H + 12f, BOX_W - fieldLeft - 28f, 24f);
        promptLabel.setTouchable(Touchable.disabled);
        inputLabel = new Label("", ink); inputLabel.setFontScale(INPUT_PX / 32f);
        inputLabel.setAlignment(Align.center);
        inputLabel.setBounds(fieldX, fieldY, FIELD_W, FIELD_H);
        inputLabel.setTouchable(Touchable.disabled);
        okLabel = new Label("", brown); okLabel.setFontScale(18f / 32f);
        okLabel.setAlignment(Align.center);
        okLabel.setTouchable(Touchable.disabled);
        okLabel.setBounds(fieldX + (FIELD_W - 220f) / 2f, fieldY - 36f, 220f, 26f);
        okLabel.addListener(new ClickListener() {
            @Override public void clicked(InputEvent e, float x, float y) { confirmInput(); }
        });

        arrowImg = new Image(texArrow); arrowImg.setSize(28f, 20f);
        arrowImg.setTouchable(Touchable.disabled);

        boxGroup.addActor(portraitGroup);
        boxGroup.addActor(text);
        boxGroup.addActor(fieldFill); boxGroup.addActor(fieldLine);
        boxGroup.addActor(promptLabel); boxGroup.addActor(inputLabel); boxGroup.addActor(caretImg); boxGroup.addActor(okLabel);
        boxGroup.addActor(arrowImg);
        boxGroup.addActor(tabImg); boxGroup.addActor(tabLabel);                 // tab on top of the border
        boxGroup.setVisible(false);
        boxImg.addListener(new ClickListener() {                                // tap the box: bring the phone keyboard back
            @Override public void clicked(InputEvent e, float x, float y) {
                if (current != null && current.type == Type.INPUT) Gdx.input.setOnscreenKeyboardVisible(true); }
        });

        // option bars, stacked inside optionsGroup (bar 1 on top) — extra gap so they are not cramped
        float y = 0f;
        final float barGap = 12f;
        for (int i = 2; i >= 0; i--) {
            Image img = new Image(texBars[i]);
            float barH = BAR_W * texBars[i].getHeight() / texBars[i].getWidth();
            img.setSize(BAR_W, barH); img.setPosition(0, y);
            final int idx = i;
            final Image fImg = img;
            img.addListener(new ClickListener() {
                @Override public void clicked(InputEvent e, float px, float py) { pick(idx); }
                @Override public void enter(InputEvent e, float x, float y2, int pointer, Actor from) {
                    if (pointer == -1) {
                        Option opt = (current != null && current.type == Type.OPTIONS && idx < current.options.size)
                            ? current.options.get(idx) : null;
                        if (opt != null && opt.hoverColor != null) {
                            fImg.setColor(opt.hoverColor);
                        } else {
                            fImg.setColor(1f, 0.88f, 0.65f, 1f);
                        }
                        if (opt != null && opt.desc != null && !opt.desc.isEmpty()) {
                            text.setText(fill(opt.desc));
                            text.finish();
                        }
                    }
                }
                @Override public void exit(InputEvent e, float x, float y2, int pointer, Actor to) {
                    if (pointer == -1) {
                        fImg.setColor(Color.WHITE);
                        if (current != null && current.type == Type.OPTIONS && hasOptionDescriptions(current)) {
                            text.setText(fill(defaultOptionsHint()));
                            text.finish();
                        }
                    }
                }
            });
            Label lbl = new Label("", ink);
            lbl.setAlignment(Align.center);
            lbl.setTouchable(Touchable.disabled);
            lbl.setBounds(BAR_W * BAR_PAD, y + barH * 0.28f, BAR_W * (1 - 2 * BAR_PAD), barH * 0.44f);
            barImages[i] = img; barLabels[i] = lbl;
            optionsGroup.addActor(img); optionsGroup.addActor(lbl);
            y += barH + barGap;
        }
        optionsGroup.setVisible(false);
        root.addActor(boxGroup);
        root.addActor(optionsGroup);

        // typing for the INPUT step (the Stage gives keyboard focus to root while it is active)
        root.addListener(new InputListener() {
            @Override public boolean keyTyped(InputEvent event, char c) { return onKeyTyped(c); }
        });
    }

    private static Texture linear(Texture t) { t.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear); return t; }

    /** The speaker used for the option bars and the INPUT step (the player). */
    public void setPlayer(Speaker s) { playerSpeaker = s; }

    /** Bottom-center of the HUD; the bars stack above the box. Call from resize(). */
    public void layout(float hw, float hh) {
        boxGroup.setPosition((hw - BOX_W) / 2f, 14f);
        optionsGroup.setPosition((hw - BAR_W) / 2f, 14f + boxH + 16f); // more gap between box and option bars
    }

    /** Player_Name -> the name, coloured (for dialogue text). */
    private String fill(String s) { return s.replace("Player_Name", "{y}" + playerName.get() + "{/}"); }
    /** Player_Name -> the plain name (for tabs and option bars). */
    private String plain(String s) { return s.replace("Player_Name", playerName.get()); }

    // ---------- runtime ----------
    private int pc = -1;
    private Step current;
    private static final Step REPLY_STEP = new Step();
    static { REPLY_STEP.type = Type.LINE; }
    private final Array<Reply> pendingReply = new Array<>();
    private boolean running = false;
    private boolean skipAdvance = false;
    private float anim = 0f;
    private boolean hasPortrait = false;
    private final StringBuilder buf = new StringBuilder();

    public boolean isRunning() { return running; }
    public boolean isBoxVisible() { return running && (boxGroup.isVisible() || optionsGroup.isVisible()); }

    public void clear() {
        steps.clear();
        labels.clear();
        pendingReply.clear();
        running = false;
        current = null;
        hideAll();
    }

    public void stopNow() {
        running = false;
        current = null;
        pendingReply.clear();
        hideAll();
    }

    /** Starts the conversation at a label (e.g. "intro" or "hint"). */
    public void startAt(String label) {
        if (running || !labels.containsKey(label)) return;
        pc = labels.get(label) - 1;
        pendingReply.clear();
        running = true;
        advance();
    }

    private void hideAll() {
        boxGroup.setVisible(false); optionsGroup.setVisible(false);
        endInputUi();
    }

    private void endInputUi() {
        promptLabel.setText(""); inputLabel.setText(""); okLabel.setText(""); okLabel.setTouchable(Touchable.disabled);
        fieldFill.setVisible(false); fieldLine.setVisible(false); caretImg.setVisible(false);
        if (root.getStage() != null && root.getStage().getKeyboardFocus() == root) root.getStage().setKeyboardFocus(null);
        Gdx.input.setOnscreenKeyboardVisible(false);
    }

    private void setSpeaker(Speaker s) {
        String name = s == null ? "" : plain(s.name());
        tabLabel.setText(name);
        glyph.setText(font, name);
        float tw = Math.max(96f, glyph.width * (21f / 32f) + 48f), th = 44f;
        float tx = 96f, ty = boxH - 24f;
        tabImg.setBounds(tx, ty, tw, th);
        tabImg.setVisible(!name.isEmpty()); tabLabel.setVisible(!name.isEmpty());
        tabLabel.setBounds(tx, ty + 2f, tw, th - 4f);
        hasPortrait = s != null && s.portrait != null;
        portraitGroup.setVisible(hasPortrait);
        if (hasPortrait) portraitImg.setDrawable(new TextureRegionDrawable(s.portrait));
    }

    /** Overrides the dialogue text size in px (default {@link #TEXT_PX}). Applies to the next line. */
    public DialogueRunner setTextPx(float px) {
        this.textPx = Math.max(10f, px);
        text.setPx(this.textPx);
        return this;
    }

    private void layoutText() {
        // more clearance from the portrait so dialogue text does not sit on the face
        float tx = hasPortrait ? portraitGroup.getX() + PORT + 32f : 70f;
        float tw = BOX_W * (1 - BOX_PAD_R) - tx;
        text.setBounds(tx, textBottom, tw, textTop - textBottom);
        text.setPx(textPx);
    }

    private void advance() {
        optionsGroup.setVisible(false);
        endInputUi();
        arrowImg.setVisible(false);
        if (pendingReply.size > 0) {
            Reply r = pendingReply.removeIndex(0);
            showLine(r.who, r.resolve());
            current = REPLY_STEP;
            return;
        }
        while (true) {
            pc++;
            if (pc >= steps.size) { running = false; hideAll(); current = null; return; }
            Step s = steps.get(pc);
            switch (s.type) {
                case LABEL: continue;
                case JUMP:  pc = labels.get(s.label) - 1; continue;
                case ACTION: s.action.run(); continue;
                case STOP:  running = false; hideAll(); current = null; return;
                case WAIT:  current = s; s.waited = 0f; hideAll(); return;
                case LINE:  showLine(s.speaker, s.text); current = s; return;
                case INPUT: beginInput(s); current = s; return;
                case OPTIONS:
                    current = s;
                    boxGroup.setVisible(true);
                    setSpeaker(playerSpeaker);
                    layoutText();
                    if (hasOptionDescriptions(s)) {
                        text.setText(fill(defaultOptionsHint()));
                        text.finish();
                    } else {
                        text.clear();
                    }
                    float maxW = BAR_W * (1 - 2 * BAR_PAD);
                    for (int i = 0; i < 3; i++) {
                        boolean has = i < s.options.size;
                        barImages[i].setVisible(has); barLabels[i].setVisible(has);
                        barImages[i].setColor(Color.WHITE);
                        if (has) {
                            String t = (i + 1) + ".  " + plain(s.options.get(i).text);
                            barLabels[i].setText(t);
                            glyph.setText(font, t);
                            float sc = 18f / 32f, w = glyph.width * sc;
                            if (w > maxW) sc *= maxW / w;                 // shrink long options to fit the bar
                            barLabels[i].setFontScale(sc);
                        }
                    }
                    optionsGroup.setVisible(true);
                    return;
            }
        }
    }

    private void showLine(Speaker who, String t) {
        boxGroup.setVisible(true);
        setSpeaker(who);
        layoutText();
        text.setText(fill(t));
        anim = 0f;
    }

    private static boolean hasOptionDescriptions(Step s) {
        if (s == null || s.options == null) return false;
        for (Option o : s.options) {
            if (o.desc != null && !o.desc.isEmpty()) return true;
        }
        return false;
    }

    private static String defaultOptionsHint() {
        return Lang.isTL()
            ? "{y}Itutok ang mouse sa bawat pagpipilian para makita ang detalye at babala.{/}"
            : "{y}Hover over each option to preview details and warnings.{/}";
    }

    // ---------- name input ----------
    private void beginInput(Step s) {
        boxGroup.setVisible(true);
        setSpeaker(playerSpeaker);
        text.clear();
        buf.setLength(0);
        promptLabel.setText(s.hint);
        inputLabel.setText(s.def);                                        // faint default: what an empty answer gives
        inputLabel.getColor().a = 0.35f;
        okLabel.setText(Lang.t("dlg.enter")); okLabel.setTouchable(Touchable.enabled);   // empty + OK = the default
        fieldFill.setVisible(true); fieldLine.setVisible(true); caretImg.setVisible(true);
        if (root.getStage() != null) root.getStage().setKeyboardFocus(root);
        Gdx.input.setOnscreenKeyboardVisible(true);                       // phones; harmless on desktop
    }

    private boolean onKeyTyped(char c) {
        if (current == null || current.type != Type.INPUT) return false;
        if (c == '\b' || c == 127) { if (buf.length() > 0) buf.setLength(buf.length() - 1); }
        else if (c == '\r' || c == '\n') confirmInput();
        else if (buf.length() < current.maxLen && (Character.isLetterOrDigit(c) || c == ' ' || c == '-' || c == '.' || c == '\''))
            buf.append(c);
        return true;
    }

    private void confirmInput() {
        if (current == null || current.type != Type.INPUT) return;
        String v = buf.toString().trim();
        if (v.isEmpty()) v = current.def;
        if (current.onInput != null) current.onInput.accept(v);
        skipAdvance = true;                                               // this ENTER must not skip the next line
        advance();
    }

    private void pick(int i) {
        if (!running || current == null || current.type != Type.OPTIONS || i >= current.options.size) return;
        skipAdvance = true;      // this click must not also skip the next line
        choose(current.options.get(i));
    }

    public void update(float delta) {
        boolean skip = skipAdvance; skipAdvance = false;
        if (!running || current == null) return;
        anim += delta;

        if (current.type == Type.WAIT) {
            if (current.cond.getAsBoolean()) { advance(); return; }
            if (current.timeout > 0f) {
                current.waited += delta;
                if (current.waited >= current.timeout) {
                    current.waited = 0f;
                    pendingReply.add(new Reply(current.remindWho, current.remindText));
                    pc--;          // after the reminder, advance() comes back to this same wait
                    advance();
                }
            }
            return;
        }
        if (current.type == Type.OPTIONS) {
            portraitGroup.setY((boxH - PORT) / 2f);
            for (int i = 0; i < current.options.size; i++) {
                if (Gdx.input.isKeyJustPressed(Input.Keys.NUM_1 + i)) { choose(current.options.get(i)); return; }
            }
            return;
        }
        if (current.type == Type.INPUT) {
            boolean empty = buf.length() == 0;
            inputLabel.setText(empty ? current.def : buf.toString());
            inputLabel.getColor().a = empty ? 0.35f : 1f;
            glyph.setText(font, inputLabel.getText());
            float w = glyph.width * (INPUT_PX / 32f);
            // caret follows the centred text inside the name field (not the full box)
            float fieldCenterX = fieldFill.getX() + FIELD_W / 2f;
            caretImg.setPosition(fieldCenterX + (empty ? -w / 2f - 6f : w / 2f + 4f), fieldY + (FIELD_H - caretImg.getHeight()) / 2f);
            caretImg.setVisible(((int) (anim * 2f)) % 2 == 0);
            portraitGroup.setY((boxH - PORT) / 2f);
            return;
        }

        // LINE / reply
        text.update(delta);
        boolean typing = !text.isDone();
        float bob = typing ? Math.abs((float) Math.sin(anim * 16f)) * 4f : 0f;          // portrait hops while "talking"
        portraitGroup.setY((boxH - PORT) / 2f + bob);
        arrowImg.setVisible(!typing);
        arrowImg.setPosition(BOX_W * (1 - BOX_PAD_R) - 34f, textBottom - 2f + (float) Math.sin(anim * 6f) * 3f);

        boolean next = !skip && (Gdx.input.isKeyJustPressed(Input.Keys.SPACE)
                || Gdx.input.isKeyJustPressed(Input.Keys.ENTER)
                || Gdx.input.justTouched());
        if (next) {
            if (typing) text.finish();
            else advance();
        }
    }

    private void choose(Option o) {
        if (o.run != null) o.run.run();
        if (o.gotoLabel != null) pc = labels.get(o.gotoLabel) - 1;
        if (o.reply != null) pendingReply.add(o.reply);
        advance();
    }

    @Override public void dispose() {
        texBox.dispose(); texTab.dispose(); texFrame.dispose(); texArrow.dispose(); texPixel.dispose();
        for (Texture t : texBars) t.dispose();
    }
}
