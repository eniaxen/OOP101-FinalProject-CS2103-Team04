package com.dungeonbound.game.ui;

/**
 * Floating damage / XP / heal popup. Coordinates use dungeon space (y grows downward).
 */
public class FloatText {
    public final float x, y;
    public final String text;
    public float time = 0f;

    public FloatText(float x, float y, String text) {
        this.x = x;
        this.y = y;
        this.text = text;
    }
}
