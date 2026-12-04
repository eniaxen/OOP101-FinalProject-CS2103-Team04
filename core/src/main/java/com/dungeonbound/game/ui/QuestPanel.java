package com.dungeonbound.game.ui;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.audio.Sound;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.graphics.g2d.freetype.FreeTypeFontGenerator;
import com.badlogic.gdx.graphics.g2d.freetype.FreeTypeFontGenerator.FreeTypeFontParameter;
import com.badlogic.gdx.math.Rectangle;
import com.badlogic.gdx.scenes.scene2d.Group;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.Touchable;
import com.badlogic.gdx.scenes.scene2d.ui.Image;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.utils.ClickListener;
import com.badlogic.gdx.scenes.scene2d.utils.TextureRegionDrawable;
import com.badlogic.gdx.utils.Disposable;
import com.dungeonbound.game.audio.AudioManager;
import com.dungeonbound.game.story.QuestState;
import com.dungeonbound.game.story.StoryDirector;

/**
 * The Quest panel: the "Quest" banner appears under the HUD icon row and the parchment UNROLLS downward from under it
 * like a scroll. Opened by the Quest icon / Q (StoryDirector calls toggle()). Has a CLAIM button for the reward.
 */
public class QuestPanel implements Disposable {
    public final Group root = new Group();

    private static final float W = 260f;          // banner + scroll width
    private static final float OVERLAP = 0.27f;   // top part of the panel (its own star) hides behind the banner

    private final QuestState state;
    private final Runnable onClaimed;
    private final Texture texBanner, texPanel, texClaim, texClaimed, texCoin, texRod;
    private final BitmapFont questFont;
    private final Sound sfxCoin;
    private final Image banner, claimBtn, coinIcon;
    private final Label title, sub, obj1, obj2, obj3, reward;
    private final UnrollGroup scroll;
    private final float bannerH, panelH;
    private int lastSignature = -1;

    public QuestPanel(BitmapFont font, QuestState state, Runnable onClaimed) {
        this.state = state; this.onClaimed = onClaimed;
        texBanner  = linear(new Texture(Gdx.files.internal("ui/story/quest_banner.png")));
        texPanel   = linear(new Texture(Gdx.files.internal("ui/story/quest_panel.png")));
        texClaim   = linear(new Texture(Gdx.files.internal("ui/story/btn_claim.png")));
        texClaimed = linear(new Texture(Gdx.files.internal("ui/story/btn_claimed.png")));
        texCoin    = new Texture(Gdx.files.internal("ui/story/coin_icon.png"));
        texCoin.setFilter(Texture.TextureFilter.Nearest, Texture.TextureFilter.Nearest);      // pixel art
        sfxCoin    = Gdx.audio.newSound(Gdx.files.internal("ui/story/sfx_coin.wav"));
        Pixmap pm = new Pixmap(1, 1, Pixmap.Format.RGBA8888);
        pm.setColor(0.36f, 0.21f, 0.10f, 1f); pm.fill();
        texRod = new Texture(pm); pm.dispose();

        bannerH = W * texBanner.getHeight() / texBanner.getWidth();
        panelH = W * texPanel.getHeight() / texPanel.getWidth();

        banner = new Image(texBanner);
        banner.setSize(W, bannerH);
        banner.setTouchable(Touchable.disabled);

        scroll = new UnrollGroup(W, panelH, texRod);
        scroll.setPosition(0, OVERLAP * panelH - panelH);       // the panel's top sits behind the banner
        Image panelImg = new Image(texPanel);
        panelImg.setSize(W, panelH);
        panelImg.setTouchable(Touchable.disabled);
        scroll.addActor(panelImg);

        FreeTypeFontGenerator gen = new FreeTypeFontGenerator(Gdx.files.internal("fonts/nunito_semibold.ttf"));
        FreeTypeFontParameter fp = new FreeTypeFontParameter();
        fp.size = 32;
        fp.minFilter = Texture.TextureFilter.Linear;
        fp.magFilter = Texture.TextureFilter.Linear;
        fp.characters = FreeTypeFontGenerator.DEFAULT_CHARS + "\u20B1";
        questFont = gen.generateFont(fp);
        gen.dispose();

        Label.LabelStyle ink = new Label.LabelStyle(questFont, new Color(0.25f, 0.15f, 0.08f, 1f));
        float left = W * 0.12f, lw = W * 0.80f;
        title = label("A New Beginning", ink, 16f, left, 0.30f, lw);
        sub   = label("Main Quest", ink, 11.5f, left, 0.355f, lw);
        obj1  = label("", ink, 12.5f, left, 0.43f, lw);
        obj2  = label("", ink, 12.5f, left, 0.49f, lw);
        obj3  = label("", ink, 12.5f, left, 0.55f, lw);
        reward = label("Reward: \u20B1" + QuestState.STARTER_REWARD, ink, 13.5f, left, 0.67f, 130f);
        scroll.addActor(title); scroll.addActor(sub);
        scroll.addActor(obj1); scroll.addActor(obj2); scroll.addActor(obj3); scroll.addActor(reward);

        coinIcon = new Image(texCoin);
        coinIcon.setSize(22, 22);
        coinIcon.setPosition(left + 132f, panelH * (1 - 0.67f) - 20f);
        coinIcon.setTouchable(Touchable.disabled);
        scroll.addActor(coinIcon);

        claimBtn = new Image(texClaim);
        claimBtn.setSize(112, 40);
        claimBtn.setPosition((W - 112f) / 2f, panelH * (1 - 0.86f));
        claimBtn.addListener(new ClickListener() {
            @Override public void clicked(InputEvent e, float x, float y) { claim(); }
        });
        scroll.addActor(claimBtn);

        root.addActor(scroll);     // scroll first, banner on top (hides the panel's top)
        root.addActor(banner);
        banner.getColor().a = 0f;
    }

    private Label label(String text, Label.LabelStyle st, float px, float x, float topFrac, float w) {
        Label l = new Label(text, st);
        l.setFontScale(px / 32f);
        l.setBounds(x, panelH * (1 - topFrac) - 20f, w, 22f);
        l.setTouchable(Touchable.disabled);
        return l;
    }

    private static Texture linear(Texture t) { t.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear); return t; }

    /** Call from resize(): the banner hangs under the HUD icon row (bag = Inventory.getIconRect()). */
    public void layout(Rectangle bag, float s) {
        root.setPosition(bag.x, bag.y - 8f * s - bannerH);
    }

    public boolean isOpen() { return scroll.open; }

    public void toggle() { if (scroll.open) close(); else open(); }

    public void open() {
        scroll.open = true;
        state.questSeen = true;          // the NEW badge disappears once opened
        lastSignature = -1;
        refresh();
    }

    public void close() { scroll.open = false; }

    private void claim() {
        // Only claim when objectives are fully done (QuestState.canClaim enforces this)
        if (!state.canClaim()) return;
        if (state.claimReward() > 0) {
            AudioManager.getInstance().playQuestNotif();
            refresh();
            close();
            if (onClaimed != null) onClaimed.run();
        }
    }

    private String check(boolean done, String text) { return (done ? "[x] " : "[ ] ") + text; }

    private void refresh() {
        // Newest active quest wins display priority
        if (state.hunterStarted) {
            title.setText("Hunter of the Dark");
            sub.setText("Side Quest");
            obj1.setText(check(state.hunterKills, "Defeat " + QuestState.HUNTER_KILL_NEED + " enemies"));
            obj2.setText(check(state.hunterBoss, "Defeat a dungeon boss"));
            obj3.setText("");
            reward.setText("Reward: \u20B1" + QuestState.HUNTER_REWARD);
            reward.setVisible(true); coinIcon.setVisible(true);
            boolean claimed = state.hunterClaimed;
            boolean ready = state.canClaim();
            ((TextureRegionDrawable) claimBtn.getDrawable()).setRegion(new TextureRegion(claimed ? texClaimed : texClaim));
            claimBtn.setVisible(true);
            claimBtn.setTouchable((claimed || !ready) ? Touchable.disabled : Touchable.enabled);
            claimBtn.getColor().a = (claimed || !ready) ? 0.45f : 1f;
            return;
        }
        if (state.merchantStarted) {
            title.setText("Path of the Merchant");
            sub.setText("Side Quest");
            obj1.setText(check(state.merchantBought, "Buy an item from Leo's shop"));
            obj2.setText(check(state.merchantKills, "Defeat " + QuestState.MERCHANT_KILL_NEED + " enemies"));
            obj3.setText("");
            reward.setText("Reward: \u20B1" + QuestState.MERCHANT_REWARD);
            reward.setVisible(true); coinIcon.setVisible(true);
            boolean claimed = state.merchantClaimed;
            boolean ready = state.canClaim();
            ((TextureRegionDrawable) claimBtn.getDrawable()).setRegion(new TextureRegion(claimed ? texClaimed : texClaim));
            claimBtn.setVisible(true);
            claimBtn.setTouchable((claimed || !ready) ? Touchable.disabled : Touchable.enabled);
            claimBtn.getColor().a = (claimed || !ready) ? 0.45f : 1f;
            return;
        }
        if (state.journeyStarted) {                    // 2nd quest: no reward, no claim button
            title.setText("A Journey Without a Guide");
            sub.setText("Main Quest");
            obj1.setText(check(state.journeyArea, "Explore the next Dungeon Area"));
            obj2.setText(check(state.journeyContinue, "Continue your journey"));
            obj3.setText("");
            reward.setVisible(false); coinIcon.setVisible(false); claimBtn.setVisible(false);
            return;
        }
        title.setText("A New Beginning");
        sub.setText("Main Quest");
        obj1.setText(check(state.followedGuide, "Follow the Guide"));
        obj2.setText(check(state.exploredDungeon, "Explore the Dungeon"));
        obj3.setText("");  // first fight is story progress, not a claim requirement
        reward.setText("Reward: \u20B1" + QuestState.STARTER_REWARD);
        reward.setVisible(true); coinIcon.setVisible(true);
        boolean claimed = state.rewardClaimed;
        boolean ready = state.canClaim(); // requires all objectives done
        ((TextureRegionDrawable) claimBtn.getDrawable()).setRegion(new TextureRegion(claimed ? texClaimed : texClaim));
        claimBtn.setVisible(true);
        claimBtn.setTouchable((claimed || !ready) ? Touchable.disabled : Touchable.enabled);
        claimBtn.getColor().a = (claimed || !ready) ? 0.45f : 1f;
    }

    /** Call every frame: live-updates the panel while it is open and fades the banner with the unroll. */
    public void update() {
        banner.getColor().a = Math.min(1f, scroll.reveal * 3f);
        if (scroll.open) {
            int sig = (state.followedGuide ? 1 : 0) | (state.exploredDungeon ? 2 : 0)
                    | (state.firstEncounterReady ? 4 : 0) | (state.rewardClaimed ? 8 : 0)
                    | (state.journeyStarted ? 16 : 0) | (state.journeyArea ? 32 : 0) | (state.journeyContinue ? 64 : 0)
                    | (state.merchantStarted ? 128 : 0) | (state.merchantBought ? 256 : 0)
                    | (state.merchantKills ? 512 : 0) | (state.merchantClaimed ? 1024 : 0)
                    | (state.hunterStarted ? 2048 : 0) | (state.hunterKills ? 4096 : 0)
                    | (state.hunterBoss ? 8192 : 0) | (state.hunterClaimed ? 16384 : 0);
            if (sig != lastSignature) { lastSignature = sig; refresh(); }
        }
    }

    /** Reveals its children top-to-bottom (like unrolling a scroll) with a wooden rod at the leading edge. */
    private static class UnrollGroup extends Group {
        boolean open = false;
        float reveal = 0f;                 // 0 = rolled up, 1 = fully open
        private final float fullW, fullH;
        private final Texture rod;
        private static final float SPEED = 3.0f;

        UnrollGroup(float w, float h, Texture rod) { fullW = w; fullH = h; this.rod = rod; setSize(w, h); setVisible(false); }

        @Override public void act(float delta) {
            float target = open ? 1f : 0f;
            if (reveal < target) reveal = Math.min(target, reveal + SPEED * delta);
            else if (reveal > target) reveal = Math.max(target, reveal - SPEED * delta);
            setVisible(reveal > 0f);
            super.act(delta);
        }

        @Override public void draw(Batch batch, float parentAlpha) {
            if (reveal <= 0f) return;
            batch.flush();
            applyTransform(batch, computeTransform());
            float clipY = fullH * (1f - reveal);
            if (clipBegin(0, clipY, fullW, fullH * reveal)) {
                drawChildren(batch, parentAlpha);
                batch.flush();
                clipEnd();
            }
            if (reveal < 1f) {
                batch.setColor(1f, 1f, 1f, parentAlpha);
                batch.draw(rod, -5f, clipY - 5f, fullW + 10f, 10f);
            }
            resetTransform(batch);
        }
    }

    @Override public void dispose() {
        questFont.dispose();
        texBanner.dispose(); texPanel.dispose(); texClaim.dispose(); texClaimed.dispose();
        texCoin.dispose(); texRod.dispose(); sfxCoin.dispose();
    }
}
