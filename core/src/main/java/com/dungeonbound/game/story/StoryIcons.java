package com.dungeonbound.game.story;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.math.Rectangle;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.utils.Disposable;
import com.dungeonbound.game.ui.HudStyle;
import com.dungeonbound.game.entities.PlayerStats;

/**
 * Quest [Q] and Scroll [X] icons, drawn in the HUD pass in the same row as the bag icon (HudStyle look).
 * The Quest icon appears (with a pulsing NEW badge) when the Guide gives the quest; the Shop icon (the Scroll of
 * Black Market) appears when the Guide gives the scroll. Also draws "LV n  XP a/b" to the right of the icons.
 */
public class StoryIcons implements Disposable {
    private final Rectangle questRect = new Rectangle();
    private final Rectangle shopRect = new Rectangle();
    private final Texture texStar, texScroll, texBadge;
    private float s = 1f, time = 0f, questPop = -1f, shopPop = -1f;
    private boolean questSeenBefore = false, shopSeenBefore = false;
    private boolean hadNewBadge = false; // edge-detect so each new quest re-triggers the pop

    public StoryIcons() {
        texStar = tex("ui/story/quest_icon.png");
        texScroll = tex("ui/story/scroll_blackmarket.png");
        texBadge = tex("ui/story/new_badge.png");
    }

    private static Texture tex(String p) {
        Texture t = new Texture(Gdx.files.internal(p));
        t.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
        return t;
    }

    /** Call from resize(): the icons sit in a row right of the bag icon. */
    public void layout(float h, Rectangle bag) {
        s = Math.max(1f, h / 540f);
        float size = bag.width, gap = 8f * s;
        questRect.set(bag.x + size + gap, bag.y, size, size);
        shopRect.set(questRect.x + size + gap, bag.y, size, size);
    }

    public boolean questHit(Vector2 p) { return questRect.contains(p.x, p.y); }
    public boolean shopHit(Vector2 p) { return shopRect.contains(p.x, p.y); }
    public Vector2 shopCenter() { return new Vector2(shopRect.x + shopRect.width / 2f, shopRect.y + shopRect.height / 2f); }

    public void update(float dt, QuestState st) {
        time += dt;
        if (st.questReceived && !questSeenBefore) { questSeenBefore = true; questPop = 0f; }
        if (st.scrollGiven && !shopSeenBefore) { shopSeenBefore = true; shopPop = 0f; }
        // Every time a NEW quest appears (starter / journey / merchant), re-pop the icon + badge
        boolean nowNew = st.hasNewBadge();
        if (nowNew && !hadNewBadge) {
            questPop = 0f;
            if (st.questReceived) questSeenBefore = true;
        }
        hadNewBadge = nowNew;
        if (questPop >= 0f) questPop += dt;
        if (shopPop >= 0f) shopPop += dt;
    }

    /** 0 -> 1.25 -> 1 over ~0.35 s. */
    private static float pop(float t) {
        if (t < 0f) return 0f;
        if (t >= 0.35f) return 1f;
        float k = t / 0.35f;
        return k < 0.7f ? 1.25f * (k / 0.7f) : 1.25f - 0.25f * ((k - 0.7f) / 0.3f);
    }

    private Rectangle scaled(Rectangle r, float k) {
        float w = r.width * k, h = r.height * k;
        return new Rectangle(r.x + (r.width - w) / 2f, r.y + (r.height - h) / 2f, w, h);
    }

    public void render(ShapeRenderer shape, SpriteBatch batch, BitmapFont font, QuestState st, PlayerStats stats,
                       boolean questOpen) {
        float qk = st.questReceived ? pop(questPop) : 0f;
        float sk = st.scrollGiven ? pop(shopPop) : 0f;
        Rectangle q = scaled(questRect, qk), p = scaled(shopRect, sk);

        Gdx.gl.glEnable(GL20.GL_BLEND);
        shape.begin(ShapeRenderer.ShapeType.Filled);
        if (qk > 0f) HudStyle.box(shape, q.x, q.y, q.width, q.height, 2f * s, questOpen ? HudStyle.GOLD : HudStyle.WOOD_LIGHT, HudStyle.PANEL_DARK);
        if (sk > 0f) HudStyle.box(shape, p.x, p.y, p.width, p.height, 2f * s, HudStyle.WOOD_LIGHT, HudStyle.PANEL_DARK);
        shape.end();
        Gdx.gl.glDisable(GL20.GL_BLEND);

        batch.begin();
        if (qk > 0f) {
            batch.draw(texStar, q.x + q.width * 0.1f, q.y + q.height * 0.1f, q.width * 0.8f, q.height * 0.8f);
            chip(batch, font, "Q", q);
            if (st.hasNewBadge()) {                                   // pulsing NEW badge + text
                float pulse = 1f + 0.12f * (float) Math.sin(time * 8f);
                float bw = q.width * 1.15f * pulse, bh = bw * texBadge.getHeight() / Math.max(1, texBadge.getWidth());
                batch.draw(texBadge, q.x + q.width - bw * 0.65f, q.y + q.height - bh * 0.45f, bw, bh);
                // Fallback readable "NEW" so the indicator is obvious even if badge art is tiny
                HudStyle.setPx(font, 10f * s * pulse);
                HudStyle.drawCentered(batch, font, "NEW",
                        q.x + q.width * 0.78f,
                        q.y + q.height * 0.88f,
                        HudStyle.GOLD);
            }
        }
        if (sk > 0f) {
            float sw = p.width * 0.9f, sh = sw * texScroll.getHeight() / texScroll.getWidth();   // keep the art's proportions
            batch.draw(texScroll, p.x + (p.width - sw) / 2f, p.y + (p.height - sh) / 2f, sw, sh);
            chip(batch, font, "X", p);
        }
        batch.end();
    }

    /** Small hotkey letter in the bottom-right corner of an icon. */
    private void chip(SpriteBatch batch, BitmapFont font, String key, Rectangle r) {
        HudStyle.setPx(font, 11f * s);
        HudStyle.drawCentered(batch, font, key, r.x + r.width - 7f * s, r.y + 8f * s, HudStyle.GOLD);
    }

    @Override public void dispose() { texStar.dispose(); texScroll.dispose(); texBadge.dispose(); }
}
