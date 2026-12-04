package com.dungeonbound.game.entities;

import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.TextureData;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;

/**
 * Aligns walk-cycle frames so the character's feet stay on the same ground line
 * across directions and frames.
 */
public final class PlayerFeetAligner {
    public static final float DRAW_W = 34f;
    public static final float DRAW_H = 46f;

    public static final class FeetInfo {
        public float[] gap;   // space (game pixels) between the feet and the bottom edge of the frame
        public float idleX;   // x of the feet centre in the standing frame (game pixels)
    }

    private final Map<String, float[]> feetShiftY = new HashMap<>();
    private final Map<String, Float> feetShiftX = new HashMap<>();

    public Map<String, float[]> getFeetShiftY() {
        return feetShiftY;
    }

    public Map<String, Float> getFeetShiftX() {
        return feetShiftX;
    }

    public float shiftY(String dir, int frame) {
        float[] arr = feetShiftY.get(dir);
        if (arr == null || arr.length == 0) return 0f;
        return arr[Math.min(frame, arr.length - 1)];
    }

    public float shiftX(String dir) {
        Float v = feetShiftX.get(dir);
        return v == null ? 0f : v;
    }

    /**
     * @param loadTexture loads a path relative to assets (same as GameScreen.getTex)
     * @param idleFrame   per-direction idle frame indices [up, down, left, right]
     */
    public void align(Function<String, Texture> loadTexture, int[] idleFrame) {
        feetShiftY.clear();
        feetShiftX.clear();
        try {
            FeetInfo down = measureFeet(loadTexture, "player/walk_down_game.png", 7, idleFrame[1]);
            float targetGap = down.gap[Math.min(idleFrame[1], down.gap.length - 1)];
            float targetX = down.idleX;
            String[] keys = {"up", "down", "left", "right"};
            String[] files = {
                "player/walk_up.png",
                "player/walk_down_game.png",
                "player/walk_left.png",
                "player/walk_right.png"
            };
            int[] frames = {7, 7, 8, 9};
            for (int i = 0; i < keys.length; i++) {
                FeetInfo fi = measureFeet(loadTexture, files[i], frames[i], idleFrame[i]);
                float[] sy = new float[fi.gap.length];
                for (int f = 0; f < sy.length; f++) sy[f] = targetGap - fi.gap[f];
                feetShiftY.put(keys[i], sy);
                feetShiftX.put(keys[i], targetX - fi.idleX);
            }
        } catch (Exception ex) {
            feetShiftY.clear();
            feetShiftX.clear();
        }
    }

    private static FeetInfo measureFeet(Function<String, Texture> loadTexture, String path, int frames, int idleFrame) {
        Texture tex = loadTexture.apply(path);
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
                    if ((pm.getPixel(f * cw + x, y) & 0xff) != 0) {
                        bottom = y;
                        break;
                    }
                }
            }
            if (bottom < 0) bottom = ch - 1;
            fi.gap[f] = (ch - 1 - bottom) * DRAW_H / ch;
            if (f == idleFrame) {
                int min = cw, max = -1;
                for (int y = Math.max(0, bottom - 5); y <= bottom; y++) {
                    for (int x = 0; x < cw; x++) {
                        if ((pm.getPixel(f * cw + x, y) & 0xff) != 0) {
                            min = Math.min(min, x);
                            max = Math.max(max, x);
                        }
                    }
                }
                fi.idleX = max < 0 ? DRAW_W / 2f : (min + max) / 2f / cw * DRAW_W;
            }
        }
        if (td.disposePixmap()) pm.dispose();
        return fi;
    }
}
