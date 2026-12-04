package com.dungeonbound.game.ui;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.GlyphLayout;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector2;

import java.util.Locale;

/**
 * Compact top-right InfoPanel:
 * - Boss portrait sprite inside the 3D circular medallion
 * - Gold rivet groove across the top
 * - Current ATK with slash icon and MATK with cyan plus icon (reflects level-up upgrades)
 * - Slanted red tick marks for remaining enemies + count
 * - Smooth slide-down when boss awakens
 * - Press [H] or click the tab to hide/show the panel smoothly
 */
public class InfoPanel {

    private static final Color BOX_FILL = new Color(0.12f, 0.08f, 0.07f, 0.95f);
    private static final Color BOX_BORDER = new Color(0.85f, 0.62f, 0.28f, 1f);
    private static final Color HEADER_GROOVE = new Color(0.08f, 0.05f, 0.04f, 0.95f);
    private static final Color HEADER_SEP = new Color(0.55f, 0.38f, 0.18f, 0.70f);
    private static final Color RIVET_GOLD = new Color(0.96f, 0.80f, 0.38f, 1f);
    private static final Color RIVET_HI = new Color(1f, 0.95f, 0.70f, 0.90f);

    private static final Color BADGE_BASE = new Color(0.40f, 0.25f, 0.12f, 1f);
    private static final Color BADGE_GOLD = new Color(0.88f, 0.64f, 0.28f, 1f);
    private static final Color BADGE_AMBER_GLOW = new Color(0.98f, 0.52f, 0.15f, 1f);
    private static final Color BADGE_PURPLE = new Color(0.34f, 0.15f, 0.40f, 1f);
    private static final Color BADGE_PURPLE_RING = new Color(0.55f, 0.28f, 0.66f, 0.45f);

    private static final Color MINI_BADGE_FILL = new Color(0.82f, 0.12f, 0.12f, 1f);
    private static final Color MINI_BADGE_BORDER = new Color(1f, 1f, 1f, 1f);

    private static final Color PIP_RED = new Color(0.90f, 0.18f, 0.18f, 1f);
    private static final Color PIP_BORDER = new Color(0.38f, 0.06f, 0.06f, 1f);

    private static final Color TEXT_NAME = new Color(1f, 0.78f, 0.28f, 1f);
    private static final Color TEXT_ICON_SLASH = new Color(0.95f, 0.95f, 0.95f, 1f);
    private static final Color TEXT_ATK = new Color(0.90f, 0.88f, 0.84f, 1f);
    private static final Color TEXT_ICON_PLUS = new Color(0.22f, 0.76f, 0.98f, 1f);
    private static final Color TEXT_MATK = new Color(0.70f, 0.88f, 1f, 1f);
    private static final Color TEXT_MUTED = new Color(0.80f, 0.76f, 0.70f, 1f);

    private final GlyphLayout layout = new GlyphLayout();

    private boolean hidden = false;
    private float currentX = -1f;
    private float targetX = 0f;
    private float currentY = -1f;
    private float targetY = 0f;

    // Room for readable HUD text (hudFont is 32px base; smallFont is 12px and looks tiny with setPx)
    private float boxW = 280f;
    private float boxH = 72f;
    private float circleRadius = 28f;
    private float circleCenterX = 0f;
    private float circleCenterY = 0f;
    private float s = 1f;
    private float lastHw = 960f; // for drawing the edge tab when hidden

    public void toggleHidden() {
        hidden = !hidden;
    }

    public boolean isHidden() {
        return hidden;
    }

    public void layout(float hw, float hh) {
        lastHw = hw;
        s = Math.max(1f, hh / 540f);
        boxW = 280f * s;
        boxH = 72f * s;
        circleRadius = 28f * s;

        float rightMargin = 16f * s;
        // Shown: panel fully on screen, medallion just inside the right edge
        float shownX = hw - rightMargin - boxW - (circleRadius * 0.70f);
        // Hidden: slide the whole panel (box + medallion) fully off the right edge
        float hideX = hw + circleRadius + 12f * s;

        targetX = hidden ? hideX : shownX;
        if (currentX < 0f) currentX = targetX;
        if (currentY < 0f) currentY = hh - boxH - 12f * s;
    }

    public void update(float dt, boolean bossAwake, float hw, float hh) {
        layout(hw, hh);
        targetY = bossAwake ? (hh - boxH - 52f * s) : (hh - boxH - 12f * s);
        float rightMargin = 16f * s;
        float shownX = hw - rightMargin - boxW - (circleRadius * 0.70f);
        float hideX = hw + circleRadius + 12f * s;
        targetX = hidden ? hideX : shownX;

        currentX = MathUtils.lerp(currentX, targetX, Math.min(1f, dt * 10f));
        currentY = MathUtils.lerp(currentY, targetY, Math.min(1f, dt * 10f));

        circleCenterX = currentX + boxW;
        circleCenterY = currentY + boxH / 2f;

        // Click the thin edge tab to toggle (works while hidden or shown)
        if (Gdx.input.justTouched()) {
            float mx = Gdx.input.getX();
            float my = hh - Gdx.input.getY(); // flip Y (screen → world-up)
            boolean onTab = mx >= hw - 28f * s
                    && my >= currentY - 4f * s
                    && my <= currentY + boxH + 4f * s;
            if (onTab) {
                toggleHidden();
            }
        }
    }

    public void render(ShapeRenderer shape, SpriteBatch batch, BitmapFont hudFont, BitmapFont smallFont,
                       String bossName, TextureRegion bossPortrait, int atk, int matk, int enemiesLeft) {
        float by = currentY;
        float bx = currentX;
        float bw = boxW;
        float bh = boxH;
        float cr = circleRadius;
        float cx = circleCenterX;
        float cy = circleCenterY;

        // ---- 1. SHAPES PASS ----
        Gdx.gl.glEnable(GL20.GL_BLEND);
        shape.begin(ShapeRenderer.ShapeType.Filled);

        // While hidden (or mid-slide off), only draw the edge pull-tab so [H] / click can restore it.
        if (hidden) {
            float tabW = 12f * s;
            float tabH = bh - 16f * s;
            float tabX = lastHw - tabW;
            float tabY = by + 8f * s;
            shape.setColor(0f, 0f, 0f, 0.40f);
            shape.rect(tabX - 2f * s, tabY - 2f * s, tabW + 4f * s, tabH + 4f * s);
            shape.setColor(BOX_FILL);
            shape.rect(tabX, tabY, tabW, tabH);
            shape.setColor(BOX_BORDER);
            shape.rect(tabX, tabY, 2f * s, tabH);
            shape.rect(tabX + tabW - 2f * s, tabY, 2f * s, tabH);
            shape.rect(tabX, tabY, tabW, 2f * s);
            shape.rect(tabX, tabY + tabH - 2f * s, tabW, 2f * s);
            shape.end();
            Gdx.gl.glDisable(GL20.GL_BLEND);
            return;
        }

        // Box shadow
        shape.setColor(0f, 0f, 0f, 0.45f);
        shape.rect(bx + 3f * s, by - 3f * s, bw, bh);

        // Main box fill
        shape.setColor(BOX_FILL);
        shape.rect(bx, by, bw, bh);

        // Top rivet groove
        float headerH = 9f * s;
        shape.setColor(HEADER_GROOVE);
        shape.rect(bx + 2f * s, by + bh - headerH - 1f * s, bw - 4f * s, headerH);

        // Header separator line
        shape.setColor(HEADER_SEP);
        shape.rect(bx + 2f * s, by + bh - headerH - 2f * s, bw - 4f * s, 1f * s);

        // Gold border lines
        shape.setColor(BOX_BORDER);
        float lineW = 1.8f * s;
        shape.rect(bx, by, bw, lineW); // bottom
        shape.rect(bx, by + bh - lineW, bw, lineW); // top
        shape.rect(bx, by, lineW, bh); // left
        shape.rect(bx + bw - lineW, by, lineW, bh); // right

        // Top edge rivets
        float rivetR = 1.3f * s;
        float rivetY = by + bh - headerH / 2f - 0.5f * s;
        float rivetStart = bx + 12f * s;
        float rivetEnd = bx + bw - 18f * s;
        float rivetStep = 9f * s;
        for (float rx = rivetStart; rx <= rivetEnd; rx += rivetStep) {
            shape.setColor(RIVET_GOLD);
            shape.circle(rx, rivetY, rivetR, 8);
            shape.setColor(RIVET_HI);
            shape.circle(rx - 0.3f * s, rivetY + 0.3f * s, rivetR * 0.4f, 6);
        }

        // Circular Boss Badge (Right side medallion)
        shape.setColor(0f, 0f, 0f, 0.50f);
        shape.circle(cx + 2f * s, cy - 2f * s, cr + 2.5f * s, 32);

        // Outer dark base ring
        shape.setColor(BADGE_BASE);
        shape.circle(cx, cy, cr + 3f * s, 32);

        // Gold ring
        shape.setColor(BADGE_GOLD);
        shape.circle(cx, cy, cr + 1.2f * s, 32);

        // Glowing orange-amber arc on bottom-right rim
        shape.setColor(BADGE_AMBER_GLOW);
        shape.arc(cx, cy, cr + 2f * s, -65f, 130f, 20);

        // Inner dark purple badge circle
        shape.setColor(BADGE_PURPLE);
        shape.circle(cx, cy, cr - 1.8f * s, 32);

        // Inner ring highlight
        shape.setColor(BADGE_PURPLE_RING);
        shape.circle(cx, cy, cr - 4f * s, 28);
        shape.setColor(BADGE_PURPLE);
        shape.circle(cx, cy, cr - 5.5f * s, 28);

        // Slanted Red Tick marks for remaining enemies
        int count = Math.max(0, enemiesLeft);
        if (count > 0) {
            float pipsStartX = bx + 11f * s;
            float pipsY = by + 7f * s;
            float pipsH = 8f * s;
            float slant = 2.5f * s;
            float maxPipsAreaW = bw - 60f * s;

            float pipW = 5.5f * s;
            float pipGap = 2.4f * s;
            if (count * (pipW + pipGap) > maxPipsAreaW) {
                pipW = Math.max(2.2f * s, (maxPipsAreaW / count) - 1.2f * s);
                pipGap = 1.2f * s;
            }

            for (int i = 0; i < count; i++) {
                float px = pipsStartX + i * (pipW + pipGap);
                if (px + pipW + slant > bx + maxPipsAreaW) break;

                // Slanted border (parallelogram)
                float b = 0.7f * s;
                shape.setColor(PIP_BORDER);
                shape.triangle(px - b + slant, pipsY + pipsH + b, px + pipW + b + slant, pipsY + pipsH + b, px + pipW + b, pipsY - b);
                shape.triangle(px - b + slant, pipsY + pipsH + b, px + pipW + b, pipsY - b, px - b, pipsY - b);

                // Slanted red fill
                shape.setColor(PIP_RED);
                shape.triangle(px + slant, pipsY + pipsH, px + pipW + slant, pipsY + pipsH, px + pipW, pipsY);
                shape.triangle(px + slant, pipsY + pipsH, px + pipW, pipsY, px, pipsY);
            }
        }

        // Mini Badge (Bottom-Right of the circle badge)
        float miniR = 9.5f * s;
        float miniX = cx + cr * 0.70f;
        float miniY = cy - cr * 0.70f;

        // Shadow
        shape.setColor(0f, 0f, 0f, 0.55f);
        shape.circle(miniX + 1f * s, miniY - 1f * s, miniR + 1.2f * s, 16);

        // White border
        shape.setColor(MINI_BADGE_BORDER);
        shape.circle(miniX, miniY, miniR + 1.3f * s, 16);

        // Red fill
        shape.setColor(MINI_BADGE_FILL);
        shape.circle(miniX, miniY, miniR, 16);

        shape.end();
        Gdx.gl.glDisable(GL20.GL_BLEND);

        // ---- 2. TEXT & PORTRAIT PASS ----
        // IMPORTANT: use hudFont (32px FreeType base) for all text.
        // smallFont is generated at size 12; HudStyle.setPx assumes base 32, so smallFont
        // ends up ~5–6px and unreadable.
        batch.begin();

        String displayName = (bossName != null && !bossName.isEmpty()) ? bossName : "Tiyanak";
        hudFont.setColor(TEXT_NAME);
        HudStyle.setPx(hudFont, 20f * s);
        hudFont.draw(batch, displayName, bx + 12f * s, by + bh - 18f * s);

        float statsY = by + bh - 40f * s;
        float curX = bx + 12f * s;

        // "/ ATK 42"
        HudStyle.setPx(hudFont, 16f * s);
        hudFont.setColor(TEXT_ICON_SLASH);
        hudFont.draw(batch, "/ ", curX, statsY);
        layout.setText(hudFont, "/ ");
        curX += layout.width;

        hudFont.setColor(TEXT_ATK);
        String atkStr = "ATK " + atk;
        hudFont.draw(batch, atkStr, curX, statsY);
        layout.setText(hudFont, atkStr);
        curX += layout.width + 14f * s;

        // "+ MATK 30"
        hudFont.setColor(TEXT_ICON_PLUS);
        hudFont.draw(batch, "+ ", curX, statsY);
        layout.setText(hudFont, "+ ");
        curX += layout.width;

        hudFont.setColor(TEXT_MATK);
        String matkStr = "MATK " + matk;
        hudFont.draw(batch, matkStr, curX, statsY);

        // Remaining text ("X left")
        String leftText = count + " left";
        hudFont.setColor(TEXT_MUTED);
        HudStyle.setPx(hudFont, 15f * s);
        layout.setText(hudFont, leftText);
        hudFont.draw(batch, leftText, cx - cr - layout.width - 6f * s, by + 18f * s);

        // Boss Portrait or Initial in Medallion
        if (bossPortrait != null) {
            float pw = cr * 1.55f;
            float ph = cr * 1.55f;
            batch.draw(bossPortrait, cx - pw / 2f, cy - ph / 2f, pw, ph);
        } else {
            String initial = displayName.substring(0, 1).toUpperCase(Locale.ROOT);
            hudFont.setColor(Color.WHITE);
            HudStyle.setPx(hudFont, 26f * s);
            layout.setText(hudFont, initial);
            hudFont.draw(batch, initial, cx - layout.width / 2f, cy + layout.height / 2f);
        }

        // Mini badge number
        String countStr = String.valueOf(count);
        hudFont.setColor(Color.WHITE);
        HudStyle.setPx(hudFont, 14f * s);
        layout.setText(hudFont, countStr);
        hudFont.draw(batch, countStr, miniX - layout.width / 2f, miniY + layout.height / 2f);

        // [H] hint on panel
        hudFont.setColor(0.75f, 0.65f, 0.55f, 0.85f);
        HudStyle.setPx(hudFont, 13f * s);
        if (hidden) {
            hudFont.draw(batch, "< H", bx + 4f * s, by + bh / 2f + 5f * s);
        } else {
            hudFont.draw(batch, "[H]", bx + bw - 34f * s, by + bh - 18f * s);
        }

        // Reset font scale (smallFont unused for drawing; leave its scale alone)
        hudFont.getData().setScale(1f);

        batch.end();
    }
}
