package com.dungeonbound.game.ui;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.utils.Array;

/**
 * "Juicy" dialogue text, drawn letter by letter (a normal Label cannot wave / shake single letters).
 *
 * Markup:   {w}...{/w} wave     {s}...{/s} shake     {y} {r} {b} {g} ... {/}  colour (yellow/amber, red, blue, green)
 *           {p} = extra pause     \n = new line      "{{" = a literal "{"
 *           {slow}...{/slow} slower typing   {fast}...{/fast} faster typing
 * Effects:  typewriter (CPS), pause after . , ? ! : ; and "...", letter "pop" (back-out scale), wave, shake.
 *
 * The owner calls update(dt) once per frame (this actor does NOT use act(), so Stage.act() cannot double the time).
 * Assumes the HUD font is a 32px font that Labels scale with px / 32f (same convention as the rest of the patch).
 */
public class JuicyText extends Actor {
    public static final Color AMBER = new Color(0.80f, 0.47f, 0.02f, 1f);
    public static final Color RED   = new Color(0.82f, 0.15f, 0.13f, 1f);
    public static final Color BLUE  = new Color(0.12f, 0.40f, 0.82f, 1f);
    public static final Color GREEN = new Color(0.12f, 0.52f, 0.20f, 1f);

    public static float CHARS_PER_SEC = 32f;   // typewriter speed
    public static float PAUSE_STRONG = 0.34f;  // . ? ! ...
    public static float PAUSE_SOFT = 0.16f;    // , ; :
    private static final float POP_TIME = 0.16f;

    private static final class G {
        char c; String s; boolean wave, shake, space; Color col;
        float x; int line; float adv; float at; float spd = 1f;     // layout + reveal time
    }

    private final BitmapFont font;
    private final Array<G> glyphs = new Array<>();
    private final Color tint = new Color();
    private float px = 20f, time = 0f, total = 0f, shakeClock = 0f, shX = 0f, shY = 0f;
    private int lines = 1;
    private final Color ink;

    public JuicyText(BitmapFont font, Color ink) { this.font = font; this.ink = new Color(ink); }

    public void setPx(float px) { this.px = px; }
    public boolean isDone() { return time >= total; }
    public void finish() { time = total; }
    public int lineCount() { return lines; }
    public void clear() { glyphs.clear(); time = total = 0f; lines = 1; }

    // ------------------------------------------------------------------ parse + layout

    public void setText(String markup) {
        glyphs.clear();
        boolean wave = false, shake = false; Color col = null; float extraPause = 0f;
        float spd = 1f;
        Array<Float> pauseBefore = new Array<>();
        for (int i = 0; i < markup.length(); i++) {
            char ch = markup.charAt(i);
            if (ch == '{') {
                if (i + 1 < markup.length() && markup.charAt(i + 1) == '{') { i++; }          // "{{" -> literal "{"
                else {
                    int end = markup.indexOf('}', i);
                    if (end > 0) {
                        String tag = markup.substring(i + 1, end); i = end;
                        switch (tag) {
                            case "w": wave = true; continue;
                            case "/w": wave = false; continue;
                            case "s": shake = true; continue;
                            case "/s": shake = false; continue;
                            case "y": col = AMBER; continue;
                            case "r": col = RED; continue;
                            case "b": col = BLUE; continue;
                            case "g": col = GREEN; continue;
                            case "/": case "/y": case "/r": case "/b": case "/g": col = null; continue;
                            case "p": extraPause += 0.4f; continue;
                            case "slow": spd = 0.55f; continue;
                            case "/slow": spd = 1f; continue;
                            case "fast": spd = 2f; continue;
                            case "/fast": spd = 1f; continue;
                            default: continue;                                               // unknown tag: ignore
                        }
                    }
                }
            }
            G g = new G();
            g.c = ch; g.s = String.valueOf(ch); g.wave = wave; g.shake = shake; g.col = col; g.space = ch == ' ';
            g.spd = spd;
            glyphs.add(g); pauseBefore.add(extraPause); extraPause = 0f;
        }
        layout();
        // reveal times
        float t = 0f;
        for (int i = 0; i < glyphs.size; i++) {
            G g = glyphs.get(i);
            t += pauseBefore.get(i);
            g.at = t;
            t += (1f / CHARS_PER_SEC) / Math.max(0.1f, g.spd);
            char nx = i + 1 < glyphs.size ? glyphs.get(i + 1).c : ' ';
            boolean endOfWord = nx == ' ' || nx == '\n' || i + 1 == glyphs.size;
            if (endOfWord) {
                if (g.c == '.' || g.c == '?' || g.c == '!' || g.c == '…') t += PAUSE_STRONG;
                else if (g.c == ',' || g.c == ';' || g.c == ':') t += PAUSE_SOFT;
            }
        }
        total = t;
        time = 0f;
    }

    private float advance(char c, float fs) {
        if (c == ' ') return font.getData().spaceXadvance * fs;
        BitmapFont.Glyph gl = font.getData().getGlyph(c);
        return gl == null ? font.getData().spaceXadvance * fs : gl.xadvance * fs;
    }

    private void layout() {
        float fs = px / 32f, maxW = getWidth(), x = 0f;
        int line = 0, i = 0;
        for (G g : glyphs) g.adv = advance(g.c, fs);
        while (i < glyphs.size) {
            G g = glyphs.get(i);
            if (g.c == '\n') { g.x = x; g.line = line; line++; x = 0f; i++; continue; }
            if (g.space) { g.x = x; g.line = line; x += g.adv; i++; continue; }
            int j = i; float w = 0f;
            while (j < glyphs.size && glyphs.get(j).c != ' ' && glyphs.get(j).c != '\n') { w += glyphs.get(j).adv; j++; }
            if (x > 0f && x + w > maxW) { line++; x = 0f; }
            for (int k = i; k < j; k++) { G h = glyphs.get(k); h.x = x; h.line = line; x += h.adv; }
            i = j;
        }
        lines = line + 1;
    }

    // ------------------------------------------------------------------ run + draw

    public void update(float dt) {
        if (time < total) time = Math.min(total, time + dt);
        shakeClock += dt;
        if (shakeClock > 0.045f) {                      // jitter ~22 times per second, not every frame
            shakeClock = 0f;
            shX = (float) (Math.random() * 2 - 1); shY = (float) (Math.random() * 2 - 1);
        }
    }

    private static float popScale(float age) {
        if (age >= POP_TIME) return 1f;
        float k = age / POP_TIME - 1f, s = 2.2f;           // back-out: 0 -> overshoot -> 1
        return Math.max(0.05f, 1f + (s + 1f) * k * k * k + s * k * k);
    }

    @Override
    public void draw(Batch batch, float parentAlpha) {
        if (glyphs.size == 0) return;
        BitmapFont.BitmapFontData data = font.getData();
        float fs = px / 32f, lh = data.lineHeight * fs * 1.08f, top = getY() + getHeight();
        float amp = px * 0.14f;
        for (int i = 0; i < glyphs.size; i++) {
            G g = glyphs.get(i);
            if (g.at > time) break;                        // later glyphs are not typed yet
            if (g.space || g.c == '\n') continue;
            float age = time - g.at, p = popScale(age);
            float gx = getX() + g.x, gy = top - g.line * lh;
            if (g.wave) gy += (float) Math.sin(time * 6f + i * 0.6f) * amp;
            if (g.shake) { gx += shX * amp * 0.55f; gy += shY * amp * 0.55f; }
            gx += g.adv * (1f - p) / 2f;                   // pop grows from the glyph centre
            gy -= lh * (1f - p) / 2f;
            Color c = g.col != null ? g.col : ink;
            tint.set(c.r, c.g, c.b, c.a * parentAlpha * getColor().a);
            data.setScale(fs * p);
            font.setColor(tint);
            font.draw(batch, g.s, gx, gy);
        }
        data.setScale(1f);
        font.setColor(Color.WHITE);
    }
}
