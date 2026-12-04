package com.dungeonbound.game.entities;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.utils.Disposable;

import java.util.ArrayList;
import java.util.List;

public class ArgonSprites implements Disposable {

    public static final int UP = 0, DOWN = 1, LEFT = 2, RIGHT = 3;

    public static final float CELL_W = 204f, CELL_H = 226f, PIVOT_FROM_BOTTOM = 31f;
    public static final float DIE_W = 328f, DIE_H = 225f, DIE_PIVOT_X = 164f, DIE_PIVOT_Y = 172f;
    public static final int DIE_FRAMES = 6;

    private static final String[] DIR = {"up", "down", "left", "right"};
    private static final int[] WALK_COUNT = {4, 4, 6, 6};
    private static final int[] ATTACK_COUNT = {6, 4, 5, 5};

    public final TextureRegion[][] walk = new TextureRegion[4][];
    public final TextureRegion[][] attack = new TextureRegion[4][];
    public final TextureRegion[] die;

    private final List<Texture> textures = new ArrayList<>();

    public ArgonSprites() {
        for (int d = 0; d < 4; d++) {
            walk[d] = strip("enemies/final/argon_walk_" + DIR[d] + ".png", WALK_COUNT[d], CELL_W);
            attack[d] = strip("enemies/final/argon_attack_" + DIR[d] + ".png", ATTACK_COUNT[d], CELL_W);
        }
        die = strip("enemies/final/argon_die.png", DIE_FRAMES, DIE_W);
    }

    private TextureRegion[] strip(String path, int frames, float cellW) {
        Texture tex = new Texture(Gdx.files.internal(path));
        tex.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
        textures.add(tex);
        TextureRegion[] out = new TextureRegion[frames];
        int cw = (int) cellW;
        for (int i = 0; i < frames; i++) {
            out[i] = new TextureRegion(tex, i * cw, 0, cw, tex.getHeight());
        }
        return out;
    }

    @Override
    public void dispose() {
        for (Texture t : textures) t.dispose();
        textures.clear();
    }
}