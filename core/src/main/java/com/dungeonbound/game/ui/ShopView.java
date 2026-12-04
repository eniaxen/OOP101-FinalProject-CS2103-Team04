package com.dungeonbound.game.ui;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.audio.Sound;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.scenes.scene2d.Group;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.Touchable;
import com.badlogic.gdx.scenes.scene2d.actions.Actions;
import com.badlogic.gdx.scenes.scene2d.ui.Image;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.utils.ClickListener;
import com.badlogic.gdx.scenes.scene2d.utils.TextureRegionDrawable;
import com.badlogic.gdx.utils.Align;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.Disposable;
import com.dungeonbound.game.story.Lang;
import com.dungeonbound.game.story.QuestState;
import com.dungeonbound.game.story.StoryDirector;

/**
 * Merchant / Black Market screen (layout follows Store_Merchant.png, designed in a 1080x720 space and scaled to fit the HUD).
 * Pick an item on the board -> the note shows price / owned / quantity -> CONFIRM buys or sells (BUY/SELL toggle).
 * Money is state.coins (pesos); bought items go to the project's Inventory (addItem / removeItem / getCount).
 * root is hidden by default; StoryDirector shows it at the midpoint of the teleport.
 */
public class ShopView implements Disposable {
    private static class Item {
        final String id, name, iconPath;
        final int price, reqLevel, reqKills;
        Texture icon;

        Item(String id, String name, int price, String iconPath, int reqLevel, int reqKills) {
            this.id = id;
            this.name = name;
            this.price = price;
            this.iconPath = iconPath;
            this.reqLevel = reqLevel;
            this.reqKills = reqKills;
        }

        boolean comingSoon() { return id == null; }

        boolean unlocked(QuestState st) {
            if (comingSoon()) return false;
            int lv = st.stats != null ? st.stats.level : 1;
            return lv >= reqLevel && st.enemiesDefeated >= reqKills;
        }

        String unlockHint() {
            if (comingSoon()) return Lang.t("shop.soon");
            StringBuilder sb = new StringBuilder(Lang.t("shop.req_prefix"));
            if (reqLevel > 1) sb.append("LV ").append(reqLevel);
            if (reqLevel > 1 && reqKills > 0) sb.append(" & ");
            if (reqKills > 0) sb.append(reqKills).append(" ").append(Lang.t("shop.kills"));
            return sb.toString();
        }

        int sellPrice() { return Math.max(1, price / 2); }
    }

    private static final float DW = 1080f, DH = 720f;      // design space
    public final Group root = new Group();

    private final Group view = new Group();
    private final Group controls = new Group();     // note + qty + BUY/SELL + RESET/CONFIRM: appear after Leo finishes talking
    private final Image backing;
    private final QuestState state;
    private final Inventory inv;
    private final Array<Item> items = new Array<>();
    private final Array<Texture> textures = new Array<>();
    private final Sound sfxCoin;
    private final Runnable onExit;

    private static final float LEO_CX = 235f, LEO_TOP = 190f;   // design-space position of Leo (cart body is x 105..375)
    private Image leo;
    private float leoTime = 0f;

    private final Image selector, noteIcon, knob;
    private final Image[] slotIcons = new Image[8];
    private final Label[] slotPrices = new Label[8];
    private final Label[] slotLocks = new Label[8];
    private final Label nameL, priceL, ownedL, qtyL, coinsL, totalL, msgL, buyL, sellL, pageL;
    private final Texture texKnobBuy, texKnobSell;
    private final float[] slotX = new float[8], slotTopY = new float[8];

    private int page = 0, selected = 0, qty = 1;
    private boolean buyMode = true;

    private static float Y(float top, float h) { return DH - top - h; }

    private Texture tex(String path, boolean nearest) {
        // Try given path, then common alternates (case / dungeon/items).
        com.badlogic.gdx.files.FileHandle fh = Gdx.files.internal(path);
        if (!fh.exists()) {
            String alt = path.replace("items/", "dungeon/items/");
            if (Gdx.files.internal(alt).exists()) fh = Gdx.files.internal(alt);
            else {
                // try capitalized filename: items/itak.png -> items/Itak.png
                int slash = path.lastIndexOf('/');
                if (slash >= 0 && slash + 1 < path.length()) {
                    String cap = path.substring(0, slash + 1)
                            + Character.toUpperCase(path.charAt(slash + 1))
                            + path.substring(slash + 2);
                    if (Gdx.files.internal(cap).exists()) fh = Gdx.files.internal(cap);
                }
            }
        }
        Texture t = new Texture(fh);
        Texture.TextureFilter f = nearest ? Texture.TextureFilter.Nearest : Texture.TextureFilter.Linear;
        t.setFilter(f, f);
        textures.add(t); return t;
    }

    private Image img(Texture t, float x, float top, float w, float h) {
        Image i = new Image(t); i.setBounds(x, Y(top, h), w, h); return i;
    }

    private Label label(String text, Label.LabelStyle st, float px, float x, float top, float w, float h, int align) {
        Label l = new Label(text, st); l.setFontScale(px / 32f); l.setAlignment(align);
        l.setBounds(x, Y(top, h), w, h); l.setTouchable(Touchable.disabled); return l;
    }

    public ShopView(BitmapFont font, QuestState state, Inventory inv, Runnable onExit) {
        this.state = state; this.inv = inv; this.onExit = onExit;
        sfxCoin = Gdx.audio.newSound(Gdx.files.internal("ui/story/sfx_coin.wav"));

        // Starter items (unlocked from the beginning)
        items.add(new Item("Itak", "Itak", 100, "items/itak.png", 1, 0));
        items.add(new Item("Sibat", "Sibat", 150, "items/sibat.png", 1, 0));
        items.add(new Item("Yellow Potion", "Yellow Potion", 30, "items/yellow_potion.png", 1, 0));
        // Gradually unlocked by leveling up and defeating enemies
        items.add(new Item("SkyFlakes", "SkyFlakes", 20, "items/skyflakes.png", 1, 1));
        items.add(new Item("Buns", "Buns", 25, "items/buns.png", 2, 0));
        items.add(new Item("Red Potion", "Red Potion", 50, "items/potion_red.png", 2, 2));
        items.add(new Item("Kape", "Kape", 35, "items/kape.png", 1, 3));
        items.add(new Item("Balisong", "Balisong", 180, "items/balisong.png", 2, 3));
        items.add(new Item("Siopao", "Siopao", 45, "items/siopao.png", 3, 0));
        items.add(new Item("Green Potion", "Green Potion", 65, "items/potion_green.png", 3, 5));
        items.add(new Item("Balot", "Balot", 60, "items/balot.png", 1, 6));
        items.add(new Item("Kalis", "Kalis", 250, "items/kalis.png", 3, 6));
        items.add(new Item("Kampilan", "Kampilan", 350, "items/kampilan.png", 4, 10));
        while (items.size < 16) items.add(new Item(null, "Coming soon", 0, null, 99, 999));
        for (Item it : items) if (it.iconPath != null) it.icon = tex(it.iconPath, true);

        Label.LabelStyle ink = new Label.LabelStyle(font, new Color(0.20f, 0.11f, 0.05f, 1f));
        Label.LabelStyle gold = new Label.LabelStyle(font, new Color(1f, 0.82f, 0.30f, 1f));
        Label.LabelStyle white = new Label.LabelStyle(font, Color.WHITE);

        Pixmap pm = new Pixmap(1, 1, Pixmap.Format.RGBA8888); pm.setColor(0, 0, 0, 1); pm.fill();
        Texture black = new Texture(pm); pm.dispose(); textures.add(black);
        backing = new Image(black); backing.setSize(960f, 640f);
        root.addActor(backing);
        view.setSize(DW, DH);
        root.addActor(view);

        view.addActor(img(tex("ui/story/shop_bg.png", false), 0, 0, DW, DH));

        // ---------- Leo behind the cart: upright, centred on the cart; the cart cut-out is drawn over his legs ----------
        // (no nameplate on the cart: his name is already on the dialogue tab)
        Texture leoTex = tex("ui/story/leo.png", false);
        float leoW = leoTex.getWidth() * 1.25f, leoH = leoTex.getHeight() * 1.25f;
        leo = img(leoTex, LEO_CX - leoW / 2f, LEO_TOP, leoW, leoH);
        leo.setOrigin(leoW / 2f, 0f);
        view.addActor(leo);
        view.addActor(img(tex("ui/story/shop_cart_front.png", false), 0, 0, DW, DH));   // same 1080x720 canvas as the bg

        // ---------- board with 8 slots (paginated) ----------
        Image boardBg = img(tex("ui/story/shop_board.png", false), 545, 45, 403, 250);
        boardBg.setTouchable(Touchable.disabled); // don't steal clicks from slots
        view.addActor(boardBg);
        view.addActor(label(Lang.t("shop.title"), white, 34f, 545, 50, 403, 40, Align.center));

        Label prevPage = label("<", gold, 28f, 560, 52, 36, 36, Align.center);
        prevPage.setTouchable(Touchable.enabled);
        prevPage.addListener(new ClickListener() {
            @Override public void clicked(InputEvent e, float x, float y) { turnPage(-1); }
        });
        view.addActor(prevPage);

        Label nextPage = label(">", gold, 28f, 898, 52, 36, 36, Align.center);
        nextPage.setTouchable(Touchable.enabled);
        nextPage.addListener(new ClickListener() {
            @Override public void clicked(InputEvent e, float x, float y) { turnPage(+1); }
        });
        view.addActor(nextPage);

        pageL = label("1/2", white, 16f, 845, 56, 52, 28, Align.right);
        view.addActor(pageL);

        Texture slotTex = tex("ui/story/shop_slot.png", false);
        for (int i = 0; i < 8; i++) {
            final int idx = i;
            float cx = 615 + (i % 4) * 87, cy = 128 + (i / 4) * 90;
            slotX[i] = cx - 32; slotTopY[i] = cy - 32;
            Image slot = img(slotTex, cx - 32, cy - 32, 64, 64);
            slot.setTouchable(Touchable.enabled);
            slot.addListener(new ClickListener() {
                @Override public void clicked(InputEvent e, float x, float y) { select(idx); }
            });
            view.addActor(slot);

            Image ic = img(black, cx - 20, cy - 20, 40, 40);
            ic.setTouchable(Touchable.disabled);
            slotIcons[i] = ic;
            view.addActor(ic);

            Label pr = label("", gold, 18f, cx - 35, cy + 34, 70, 22, Align.center);
            slotPrices[i] = pr;
            view.addActor(pr);

            Label lk = label("?", white, 24f, cx - 32, cy - 32, 64, 64, Align.center);
            slotLocks[i] = lk;
            view.addActor(lk);
        }
        selector = img(tex("ui/story/shop_slot_sel.png", false), 0, 0, 64, 64);
        selector.setTouchable(Touchable.disabled);
        view.addActor(selector);

        controls.setSize(DW, DH);
        // Only child buttons receive clicks — empty area must NOT block the item board underneath.
        controls.setTouchable(Touchable.childrenOnly);
        view.addActor(controls);
        // ---------- note (details + quantity) ----------
        controls.addActor(img(tex("ui/story/shop_note.png", false), 603, 318, 282, 292));
        noteIcon = img(black, 628, 362, 52, 52);
        noteIcon.setTouchable(Touchable.disabled);
        controls.addActor(noteIcon);
        nameL  = label("", ink, 22f, 690, 360, 190, 26, Align.left);
        priceL = label("", ink, 19f, 690, 386, 190, 24, Align.left);
        ownedL = label("", ink, 19f, 690, 408, 190, 24, Align.left);
        controls.addActor(nameL); controls.addActor(priceL); controls.addActor(ownedL);

        Texture round = tex("ui/story/shop_btn_round.png", false);
        Image minus = img(round, 632, 440, 38, 38), plus = img(round, 750, 440, 38, 38);
        minus.addListener(new ClickListener() { @Override public void clicked(InputEvent e, float x, float y) { changeQty(-1); } });
        plus.addListener(new ClickListener()  { @Override public void clicked(InputEvent e, float x, float y) { changeQty(+1); } });
        controls.addActor(minus); controls.addActor(plus);
        controls.addActor(label("-", white, 30f, 632, 440, 38, 38, Align.center));
        controls.addActor(label("+", white, 30f, 750, 440, 38, 38, Align.center));
        qtyL = label("x 1", ink, 26f, 674, 440, 74, 38, Align.center);
        controls.addActor(qtyL);

        Texture coinTex = tex("ui/story/coin_icon.png", true);
        controls.addActor(img(coinTex, 630, 514, 24, 24));
        coinsL = label("", ink, 21f, 662, 512, 210, 28, Align.left);
        controls.addActor(img(coinTex, 630, 554, 24, 24));
        totalL = label("", ink, 21f, 662, 552, 210, 28, Align.left);
        controls.addActor(coinsL); controls.addActor(totalL);

        // ---------- BUY / SELL toggle ----------
        Image toggle = img(tex("ui/story/shop_toggle.png", false), 592, 622, 232, 62);
        toggle.addListener(new ClickListener() {
            @Override public void clicked(InputEvent e, float x, float y) { setMode(x < 116f); }
        });
        controls.addActor(toggle);
        texKnobBuy = tex("ui/story/shop_knob_buy.png", false); texKnobSell = tex("ui/story/shop_knob_sell.png", false);
        knob = img(texKnobBuy, 597, 629, 118, 48); knob.setTouchable(Touchable.disabled);
        controls.addActor(knob);
        buyL  = label(Lang.t("shop.buy_btn"),  white, 24f, 592, 622, 116, 62, Align.center);
        sellL = label(Lang.t("shop.sell_btn"), gold,  24f, 708, 622, 116, 62, Align.center);
        controls.addActor(buyL); controls.addActor(sellL);

        // ---------- RESET + CONFIRM ----------
        Image reset = img(tex("ui/story/shop_btn_reset.png", false), 848, 627, 122, 60);
        reset.addListener(new ClickListener() { @Override public void clicked(InputEvent e, float x, float y) { reset(); } });
        controls.addActor(reset);
        Image confirm = img(tex("ui/story/shop_btn_confirm.png", false), 405, 628, 170, 56);
        confirm.addListener(new ClickListener() { @Override public void clicked(InputEvent e, float x, float y) { confirm(); } });
        controls.addActor(confirm);

        msgL = label("", gold, 18f, 392, 592, 210, 30, Align.center);
        controls.addActor(msgL);

        // clickable "return" label (P / ESC also work)
        Label back = label(Lang.t("shop.back"), white, 20f, 24, 676, 300, 30, Align.left);
        back.setTouchable(Touchable.enabled);
        back.addListener(new ClickListener() {
            @Override public void clicked(InputEvent e, float x, float y) { if (ShopView.this.onExit != null) ShopView.this.onExit.run(); }
        });
        view.addActor(back);

        root.setVisible(false);
        layout(960f, 640f);
        refresh();
    }

    /** Call from resize(): centers the 1080x720 design in the HUD and scales it to fit. */
    public void layout(float hw, float hh) {
        float s = Math.min(hw / DW, hh / DH);
        backing.setSize(hw, hh);
        view.setScale(s);
        view.setPosition((hw - DW * s) / 2f, (hh - DH * s) / 2f);
    }

    // ---------- logic ----------
    public void show() { root.setVisible(true); controls.setVisible(false); refresh(); }

    /** Leo is talking -> false (only the board is visible); when his box closes -> true (note, qty, BUY/SELL, CONFIRM). */
    public void setControlsVisible(boolean v) { controls.setVisible(v); }

    /** Leo breathes a little (a 2px stretch), so the scene is not frozen. Call every frame while the shop is open. */
    public void update(float dt) {
        if (!root.isVisible()) return;
        leoTime += dt;
        leo.setScaleY(1f + 0.012f * (float) Math.sin(leoTime * 2.2f));
        // Keyboard fallback (in case clicks miss because of UI layering):
        // 1-8 select slot, LEFT/RIGHT page, ENTER/SPACE confirm, +/- qty
        if (controls.isVisible()) {
            for (int i = 0; i < 8; i++) {
                if (Gdx.input.isKeyJustPressed(com.badlogic.gdx.Input.Keys.NUM_1 + i)
                        || Gdx.input.isKeyJustPressed(com.badlogic.gdx.Input.Keys.NUMPAD_1 + i)) {
                    select(i);
                }
            }
            if (Gdx.input.isKeyJustPressed(com.badlogic.gdx.Input.Keys.LEFT)) turnPage(-1);
            if (Gdx.input.isKeyJustPressed(com.badlogic.gdx.Input.Keys.RIGHT)) turnPage(+1);
            if (Gdx.input.isKeyJustPressed(com.badlogic.gdx.Input.Keys.PLUS)
                    || Gdx.input.isKeyJustPressed(com.badlogic.gdx.Input.Keys.EQUALS)
                    || Gdx.input.isKeyJustPressed(com.badlogic.gdx.Input.Keys.NUMPAD_ADD)) changeQty(+1);
            if (Gdx.input.isKeyJustPressed(com.badlogic.gdx.Input.Keys.MINUS)
                    || Gdx.input.isKeyJustPressed(com.badlogic.gdx.Input.Keys.NUMPAD_SUBTRACT)) changeQty(-1);
            if (Gdx.input.isKeyJustPressed(com.badlogic.gdx.Input.Keys.ENTER)
                    || Gdx.input.isKeyJustPressed(com.badlogic.gdx.Input.Keys.SPACE)) confirm();
        }
    }
    public void hide() { root.setVisible(false); }

    private Item currentItem() { return items.get(page * 8 + selected); }

    private void turnPage(int d) {
        int pages = Math.max(1, (items.size + 7) / 8);
        page = (page + d + pages) % pages;
        qty = 1;
        refresh();
    }

    private void select(int idx) { selected = idx; qty = 1; refresh(); }

    private void setMode(boolean buy) {
        buyMode = buy; qty = 1;
        ((TextureRegionDrawable) knob.getDrawable()).setRegion(new TextureRegion(buy ? texKnobBuy : texKnobSell));
        knob.addAction(Actions.moveTo(buy ? 597 : 701, knob.getY(), 0.15f));
        buyL.setColor(buy ? Color.WHITE : new Color(1f, 0.82f, 0.30f, 1f));
        sellL.setColor(buy ? new Color(1f, 0.82f, 0.30f, 1f) : Color.WHITE);
        refresh();
    }

    private void reset() { page = 0; setMode(true); select(0); }

    private void changeQty(int d) {
        Item it = currentItem();
        if (!it.unlocked(state)) return;
        int max = buyMode ? 99 : Math.max(1, inv.getCount(it.id));
        qty = Math.max(1, Math.min(max, qty + d));
        refresh();
    }

    private int unit(Item it) { return buyMode ? it.price : it.sellPrice(); }

    private void confirm() {
        Item it = currentItem();
        if (!it.unlocked(state)) { say(it.unlockHint()); return; }
        int total = unit(it) * qty;
        if (buyMode) {
            if (state.coins < total) { say(Lang.t("shop.nomoney")); return; }
            state.coins -= total; inv.addItem(it.id, qty);
            state.onShopPurchase();
            sfxCoin.play(0.8f); say(Lang.t("shop.bought") + it.name + " x" + qty);
        } else {
            if (!inv.removeItem(it.id, qty)) { say(Lang.t("shop.noitem") + it.name); return; }
            state.coins += total; sfxCoin.play(0.8f); say(Lang.t("shop.sold") + it.name + " x" + qty);
            qty = 1;
        }
        refresh();
    }

    private void say(String m) {
        msgL.setText(m); msgL.clearActions(); msgL.getColor().a = 1f;
        msgL.addAction(Actions.sequence(Actions.delay(1.8f), Actions.fadeOut(0.4f)));
    }

    private void refresh() {
        int pages = Math.max(1, (items.size + 7) / 8);
        pageL.setText((page + 1) + "/" + pages);
        for (int i = 0; i < 8; i++) {
            Item slotIt = items.get(page * 8 + i);
            float cx = 615 + (i % 4) * 87, cy = 128 + (i / 4) * 90;
            boolean unl = slotIt.unlocked(state);
            if (slotIt.icon != null) {
                float k = Math.min(40f / slotIt.icon.getWidth(), 40f / slotIt.icon.getHeight());
                float iw = slotIt.icon.getWidth() * k, ih = slotIt.icon.getHeight() * k;
                slotIcons[i].setDrawable(new TextureRegionDrawable(new TextureRegion(slotIt.icon)));
                slotIcons[i].setBounds(cx - iw / 2f, Y(cy - ih / 2f, ih), iw, ih);
                slotIcons[i].setColor(1f, 1f, 1f, unl ? 1f : 0.30f);
                slotIcons[i].setVisible(true);
                slotPrices[i].setText(unl ? ("\u20B1" + slotIt.price) : "LOCK");
                slotPrices[i].setColor(unl ? new Color(1f, 0.82f, 0.30f, 1f) : new Color(0.85f, 0.45f, 0.40f, 1f));
                slotLocks[i].setVisible(!unl);
                slotLocks[i].setText("?");
            } else {
                slotIcons[i].setVisible(false);
                slotPrices[i].setText("");
                slotLocks[i].setVisible(true);
                slotLocks[i].setText("?");
            }
        }

        Item it = currentItem();
        boolean unl = it.unlocked(state);
        selector.setPosition(slotX[selected], Y(slotTopY[selected], 64));
        if (it.icon != null) {
            float k = Math.min(52f / it.icon.getWidth(), 52f / it.icon.getHeight());
            noteIcon.setDrawable(new TextureRegionDrawable(new TextureRegion(it.icon)));
            noteIcon.setSize(it.icon.getWidth() * k, it.icon.getHeight() * k);
            noteIcon.setPosition(628, Y(362, noteIcon.getHeight()));
            noteIcon.setColor(1f, 1f, 1f, unl ? 1f : 0.45f);
            noteIcon.setVisible(true);
        } else noteIcon.setVisible(false);
        nameL.setText(it.name);
        if (!unl) {
            priceL.setText(it.comingSoon() ? "" : it.unlockHint());
            ownedL.setText(it.comingSoon() ? "" : "Locked");
            qtyL.setText("");
            totalL.setText(Lang.t("shop.total").replace("\u20B1", "") + "-");
        } else {
            priceL.setText("\u20B1" + unit(it) + (buyMode ? "" : Lang.t("shop.sell")));
            ownedL.setText("(" + inv.getCount(it.id) + Lang.t("shop.owned") + ")");
            qtyL.setText("x " + qty);
            totalL.setText(Lang.t("shop.total") + unit(it) * qty);
        }
        coinsL.setText(Lang.t("shop.pesos") + state.coins);
    }

    @Override public void dispose() { for (Texture t : textures) t.dispose(); sfxCoin.dispose(); }
}
