package com.dungeonbound.game;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.Animation;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.GlyphLayout;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.math.Interpolation;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.Disposable;

/**
 * Level-up effect (storyboard E), drawn in the WORLD pass in two layers:
 *   renderBehind(...)  BEFORE the player sprite: the sun burst (48 frames of 256x256, 25 fps, additive glow)
 *   renderFront(...)   AFTER the player sprite:  white flash, rising "LEVEL UP!", then +HP / +MP pop-ups
 *
 * Timing (seconds after the level-up):
 *   0.00-0.10 flash | 0.00-1.92 sun | 0.80-2.10 "LEVEL UP!" | 1.60-2.60 stat pop-ups
 * No ATK pop-up: attack comes from the weapon bought in the shop.
 */
public class LevelUpEffect implements Disposable {
    private static final int FRAME = 256, COLS = 8, ROWS = 6, COUNT = 48;
    private static final float FRAME_TIME = 0.04f;

    private static final float FLASH_END = 0.10f;
    private static final float TEXT_START = 0.80f, TEXT_END = 2.10f;
    private static final float STATS_START = 1.60f, STATS_END = 2.60f;
    private static final float TOTAL = 2.60f;

    private static final float TITLE_SCALE = 1.4f;        // "LEVEL UP!" is bigger than the normal tag font
    private static final boolean ADDITIVE_SUN = true;     // false = plain alpha blending, like before

    private static final Color AMBER = new Color(1f, 0.83f, 0.30f, 1f);
    private static final Color HP_RED = new Color(1f, 0.54f, 0.48f, 1f);
    private static final Color MP_BLUE = new Color(0.50f, 0.77f, 1f, 1f);

    private final Texture sheet;
    private final Animation<TextureRegion> anim;
    private final GlyphLayout layout = new GlyphLayout();
    private final Color tmp = new Color();

    private float time = -1f;     // < 0 = not playing
    private int level, hpGain, mpGain;

    public LevelUpEffect() {
        sheet = new Texture(Gdx.files.internal("ui/story/levelup_sun_sheet.png"));
        sheet.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
        TextureRegion[][] grid = TextureRegion.split(sheet, FRAME, FRAME);
        Array<TextureRegion> frames = new Array<>(COUNT);
        for (int r = 0; r < ROWS; r++)
            for (int c = 0; c < COLS && frames.size < COUNT; c++) frames.add(grid[r][c]);
        anim = new Animation<>(FRAME_TIME, frames, Animation.PlayMode.NORMAL);
    }

    /** hpGain / mpGain: how much max HP / MP went up (0 = that line is not shown). */
    public void start(int newLevel, int hpGain, int mpGain) {
        this.level = newLevel;
        this.hpGain = hpGain;
        this.mpGain = mpGain;
        time = 0f;
    }

    public boolean isPlaying() { return time >= 0f; }

    public void update(float dt) {
        if (time < 0f) return;
        time += dt;
        if (time >= TOTAL) time = -1f;
    }

    // ------------------------------------------------------------------ layer 1: behind the player

    /** Sun centered on (cx, cy), world coordinates. Call BEFORE drawing the player sprite. */
    public void renderBehind(SpriteBatch batch, float cx, float cy, float size) {
        if (time < 0f || anim.isAnimationFinished(time)) return;
        if (ADDITIVE_SUN) batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE);
        batch.setColor(Color.WHITE);
        batch.draw(anim.getKeyFrame(time), cx - size / 2f, cy - size / 2f, size, size);
        if (ADDITIVE_SUN) batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
    }

    // ------------------------------------------------------------------ layer 2: in front of the player

    /**
     * Call AFTER drawing the player sprite. (px, py, pw, ph) = the rectangle the player sprite was drawn in.
     * playerFrame is redrawn additively for the white flash (null = skip the flash).
     */
    public void renderFront(SpriteBatch batch, BitmapFont font, TextureRegion playerFrame,
                            float px, float py, float pw, float ph) {
        if (time < 0f) return;

        // 1) white flash on the player
        if (time < FLASH_END && playerFrame != null) {
            float a = 1f - time / FLASH_END;
            batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE);
            batch.setColor(1f, 1f, 1f, a);
            batch.draw(playerFrame, px, py, pw, ph);
            batch.draw(playerFrame, px, py, pw, ph);           // twice = brighter
            batch.setColor(Color.WHITE);
            batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
        }

        float cx = px + pw / 2f, head = py + ph;

        // 2) "LEVEL UP!" + "LV x -> y", rising from the head
        if (time >= TEXT_START && time < TEXT_END) {
            float t = (time - TEXT_START) / (TEXT_END - TEXT_START);
            float a = fade(t, 0.12f, 0.75f);
            float y = head + 14f + Interpolation.pow2Out.apply(t) * 18f;

            float sx = font.getData().scaleX, sy = font.getData().scaleY;
            font.getData().setScale(sx * TITLE_SCALE, sy * TITLE_SCALE);
            drawCentered(batch, font, "LEVEL UP!", cx, y + 14f, AMBER, a);
            font.getData().setScale(sx, sy);

            String lv = font.getData().hasGlyph('→') ? "LV " + (level - 1) + " → " + level : "LV " + level;
            drawCentered(batch, font, lv, cx, y, Color.WHITE, a);
        }

        // 3) stat pop-ups to the right of the player (HP / MP only)
        if (time >= STATS_START && time < STATS_END) {
            float t = (time - STATS_START) / (STATS_END - STATS_START);
            float a = fade(t, 0.15f, 0.60f);
            float rise = Interpolation.pow2Out.apply(t) * 14f;
            float x = px + pw + 4f, y = head - 2f + rise;
            float lineH = font.getLineHeight() + 1f;
            if (hpGain > 0) { drawShadowed(batch, font, "+" + hpGain + " HP", x, y, HP_RED, a); y -= lineH; x += 6f; }
            if (mpGain > 0) drawShadowed(batch, font, "+" + mpGain + " MP", x, y, MP_BLUE, a);
        }

        font.setColor(Color.WHITE);
    }

    // ------------------------------------------------------------------ helpers

    /** 0 -> 1 during [0, in], 1 until outStart, then 1 -> 0. */
    private static float fade(float t, float in, float outStart) {
        if (t < in) return t / in;
        if (t > outStart) return Math.max(0f, (1f - t) / (1f - outStart));
        return 1f;
    }

    private void drawCentered(SpriteBatch batch, BitmapFont font, String text, float cx, float y, Color c, float a) {
        layout.setText(font, text);
        drawShadowed(batch, font, text, cx - layout.width / 2f, y, c, a);
    }

    private void drawShadowed(SpriteBatch batch, BitmapFont font, String text, float x, float y, Color c, float a) {
        font.setColor(0f, 0f, 0f, a * 0.85f);
        font.draw(batch, text, x + 1f, y - 1f);
        font.setColor(tmp.set(c.r, c.g, c.b, a));
        font.draw(batch, text, x, y);
    }

    @Override public void dispose() { sheet.dispose(); }
}
