package com.dungeonbound.game.world;

/**
 * Interactive dungeon door. {@code open} (0..1) drives the door animation strip.
 */
public class Door {
    public final float x, y, w, h;
    public float open = 0f;
    public boolean opening = false;
    public float opacity = 1.0f;

    public Door(float x, float y, float w, float h) {
        this.x = x;
        this.y = y;
        this.w = w;
        this.h = h;
    }

    public boolean isPassable() {
        return open >= 0.96f;
    }

    public void startOpening() {
        if (!opening && open < 1f) {
            opening = true;
        }
    }

    public void update(float dt) {
        if (opening) {
            open = Math.min(1f, open + dt / 0.78f);
            if (open >= 1f) {
                opening = false;
            }
        }
    }

    public void reset() {
        open = 0f;
        opening = false;
        opacity = 1f;
    }
}
