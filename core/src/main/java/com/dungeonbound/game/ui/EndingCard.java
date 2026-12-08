package com.dungeonbound.game.ui;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.GlyphLayout;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.dungeonbound.game.story.Lang;

/**
 * The last thing the player sees: after the screen has faded to black, "THE END..." fades in, then the
 * question under it. GameScreen draws it on top of the black fade.
 */
public class EndingCard {

    private boolean active;
    private float t;

    public void start() {
        active = true;
        t = 0f;
    }

    public void reset() {
        active = false;
        t = 0f;
    }

    public boolean isActive() {
        return active;
    }

    public void update(float dt) {
        if (active) t += dt;
    }

    /** True once the whole message is visible and the "press space" hint is showing. */
    public boolean isReadyForInput() {
        return active && t > 6.5f;
    }

    /** Skips the fade-in (first click), so a player can read the card immediately. */
    public void reveal() {
        if (active && t < 7f) t = 7f;
    }

    public void render(SpriteBatch batch, BitmapFont big, BitmapFont medium, BitmapFont small,
                       GlyphLayout layout, float hw, float hh) {
        if (!active) return;
        boolean tl = Lang.isTL();
        String l1 = tl ? "ANG WAKAS..." : "THE END...";
        String l2 = tl ? "O BAKA SIMULA PA LANG?" : "OR PERHAPS, JUST THE BEGINNING?";
        String hint = tl ? "Pindutin ang SPACE para bumalik sa menu"
                         : "Press SPACE to return to the menu";

        float a1 = clamp((t - 1.0f) / 1.5f);
        float a2 = clamp((t - 3.6f) / 1.8f);
        float a3 = clamp((t - 6.5f) / 1.0f);

        big.setColor(1f, 1f, 1f, a1);
        layout.setText(big, l1);
        big.draw(batch, l1, (hw - layout.width) / 2f, hh / 2f + 42f);

        medium.setColor(0.85f, 0.70f, 1f, a2);
        layout.setText(medium, l2);
        medium.draw(batch, l2, (hw - layout.width) / 2f, hh / 2f - 12f);

        small.setColor(0.7f, 0.7f, 0.7f, 0.85f * a3);
        layout.setText(small, hint);
        small.draw(batch, hint, (hw - layout.width) / 2f, hh / 2f - 70f);

        big.setColor(Color.WHITE);
        medium.setColor(Color.WHITE);
        small.setColor(Color.WHITE);
    }

    private static float clamp(float v) {
        return Math.max(0f, Math.min(1f, v));
    }
}
