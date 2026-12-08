package com.dungeonbound.game.screens;

import com.badlogic.gdx.Game;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.InputAdapter;
import com.badlogic.gdx.Screen;
import com.badlogic.gdx.audio.Music;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.GlyphLayout;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.freetype.FreeTypeFontGenerator;
import com.badlogic.gdx.graphics.g2d.freetype.FreeTypeFontGenerator.FreeTypeFontParameter;
import com.badlogic.gdx.utils.viewport.FitViewport;
import com.dungeonbound.game.DungeonBound;
import com.dungeonbound.game.audio.AudioManager;
import com.dungeonbound.game.story.DialogueRunner;
import com.dungeonbound.game.story.Lang;
import com.dungeonbound.game.story.Speaker;
import com.dungeonbound.game.ui.EndingCard;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.metadata.IIOMetadata;
import javax.imageio.metadata.IIOMetadataNode;
import javax.imageio.stream.ImageInputStream;
import java.awt.AlphaComposite;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.function.Supplier;

/**
 * Epilogue after Argon is defeated.
 *
 * Stardew-style visual novel:
 *  - clean painted backgrounds (sari-sari store day/night, graveyard, animated void),
 *  - the main cast as small looping GIF sprites (they idle / get scared),
 *  - the same "juicy" dialogue runner used in the dungeon (typewriter, name tab,
 *    continue arrow, click / SPACE / ENTER to advance).
 *
 * Click / SPACE / ENTER = next line · M = mute · ESC = skip to menu.
 * The old 24 scene stills are still supported as a fallback backdrop, but the
 * cutscene is now composed live so the characters actually move.
 */
public class EndingStoryScreen implements Screen {

    // 1280x720 design space (same as the rest of the UI) so fonts scale with the window.
    private static final float VIDEO_W = 1280f, VIDEO_H = 720f;
    private static final float TRANSITION_SEC = 0.45f;
    private static final float CLOSING_SEC = 2.2f;

    private static final Color GOLD = new Color(0.99f, 0.85f, 0.33f, 1f);

    private enum Bg { DAY, NIGHT, GRAVE, EMPTY, VORTEX }
    private enum Who { NONE, MARITES, PLAYER, GREEN, BROWN, WHITE }

    /** A decoded GIF: full composited frames + per-frame delays. */
    private static final class Anim {
        final Texture[] frames;
        final float[] dur;
        final float total;
        final int padBottom;   // transparent pixels under the visible feet (texture space)

        Anim(Texture[] frames, float[] dur, int padBottom) {
            this.frames = frames;
            this.dur = dur;
            this.padBottom = padBottom;
            float sum = 0f;
            for (float d : dur) sum += d;
            this.total = Math.max(0.05f, sum);
        }

        Texture frameAt(float time) {
            if (frames.length == 0) return null;
            if (frames.length == 1 || total <= 0f) return frames[0];
            float t = time % total;
            float acc = 0f;
            for (int i = 0; i < frames.length; i++) {
                acc += dur[i];
                if (t < acc) return frames[i];
            }
            return frames[frames.length - 1];
        }

        void dispose() {
            for (Texture t : frames) {
                try {
                    t.dispose();
                } catch (Exception ignored) {
                }
            }
        }
    }

    private final Game game;
    private final String playerName;
    private final OrthographicCamera cam = new OrthographicCamera();
    private final FitViewport viewport = new FitViewport(VIDEO_W, VIDEO_H, cam);
    private final SpriteBatch batch = new SpriteBatch();

    private float animTime = 0f;
    private Music soundtrack;
    private boolean muted = false;
    private BitmapFont hintFont;
    private BitmapFont dialogFont;
    private BitmapFont cardBigFont;
    private BitmapFont cardMidFont;
    private Texture pixel; // 1x1 white pixel (fade + shadows)
    private Texture shadowTex;
    private Texture vignetteTex;
    private Texture fadeTex;
    private final GlyphLayout layout = new GlyphLayout();
    private final EndingCard endCard = new EndingCard();
    private boolean endCardPhase = false;
    private boolean finished = false;
    private boolean loading = true;
    private String statusMsg = "Loading...";

    private final Texture[] bgTex = new Texture[Bg.values().length];
    private Anim vortexBg;
    private Bg bgNow = Bg.DAY;
    private Bg bgTarget = Bg.DAY;
    private float fadeT = 0f; // 0 = clear, 0.5 = fully black, 1 = done
    private float fadeDur = 0.45f;
    private boolean fadeWarm = false; // day -> night uses a sunset wash instead of black

    // scene time-card ("KINAGABIHAN" / "LATER THAT NIGHT") shown over the day -> night change
    private String capMain, capSub;
    private float capT = 0f, capDur = 0f;

    // memory-flashback treatment: warm wash + old-film grain + soft scanlines
    private boolean memory = false;
    private Texture grainTex;
    private Texture scanTex;

    private Anim maritesAnim, playerAnim, playerScared, greenAnim, greenScared,
            brownAnim, brownScared, whiteAnim, whiteScared;

    private boolean showMarites = false;
    private boolean showKids = false;
    private Who focus = Who.NONE;

    private DialogueRunner dialogue;
    private boolean dialogueStarted = false;
    private float closingTimer = -1f;

    public EndingStoryScreen(Game game) {
        this(game, null);
    }

    public EndingStoryScreen(Game game, String playerName) {
        this.game = game;
        String n = playerName != null ? playerName.trim() : "";
        this.playerName = n.isEmpty() ? "Bayani" : n;
    }

    // ------------------------------------------------------------------ lifecycle

    @Override
    public void show() {
        try {
            AudioManager.getInstance().stopMusic();
        } catch (Exception ignored) {
        }

        hintFont = createFont(20);
        dialogFont = createFont(32);
        cardBigFont = createFont(64);
        cardMidFont = createFont(40);

        Pixmap pm = new Pixmap(1, 1, Pixmap.Format.RGBA8888);
        pm.setColor(Color.WHITE);
        pm.fill();
        pixel = new Texture(pm);
        pm.dispose();

        // soft blob shadow so the tiny map sprites sit on the ground instead of floating
        Pixmap sm = new Pixmap(64, 24, Pixmap.Format.RGBA8888);
        for (int y = 0; y < 24; y++) {
            for (int x = 0; x < 64; x++) {
                float nx = (x - 31.5f) / 31.5f;
                float ny = (y - 11.5f) / 11.5f;
                float d = nx * nx + ny * ny;
                float a = d >= 1f ? 0f : (1f - d) * 0.55f;
                sm.setColor(0f, 0f, 0f, a);
                sm.drawPixel(x, y);
            }
        }
        shadowTex = new Texture(sm);
        sm.dispose();

        // diorama vignette: recessed edges so the flat backdrop reads as a lit 2.5D set
        int vw = 320, vh = 180;
        Pixmap vm = new Pixmap(vw, vh, Pixmap.Format.RGBA8888);
        for (int y = 0; y < vh; y++) {
            for (int x = 0; x < vw; x++) {
                float nx = (x + 0.5f) / vw;
                float ny = (y + 0.5f) / vh;
                float fx = edgeFalloff(nx);
                float fy = edgeFalloff(ny);
                float a = Math.min(0.74f, Math.max(fx, fy) * 0.46f + fx * fy * 0.34f);
                vm.setColor(0f, 0f, 0f, a);
                vm.drawPixel(x, y);
            }
        }
        vignetteTex = new Texture(vm);
        vignetteTex.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
        vignetteTex.setWrap(Texture.TextureWrap.ClampToEdge, Texture.TextureWrap.ClampToEdge);
        vm.dispose();

        // 1D ramp used to feather the store card into the dark box interior
        Pixmap fm = new Pixmap(128, 1, Pixmap.Format.RGBA8888);
        for (int x = 0; x < 128; x++) {
            float k = 1f - x / 127f;
            float a = k * k * (3f - 2f * k);
            fm.setColor(1f, 1f, 1f, a);
            fm.drawPixel(x, 0);
        }
        fadeTex = new Texture(fm);
        fadeTex.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
        fadeTex.setWrap(Texture.TextureWrap.ClampToEdge, Texture.TextureWrap.ClampToEdge);
        fm.dispose();

        // old-film grain: white/black speckles, tiled and drifted each frame
        int gs = 128;
        Pixmap gm = new Pixmap(gs, gs, Pixmap.Format.RGBA8888);
        java.util.Random rnd = new java.util.Random(1917L);
        for (int y = 0; y < gs; y++) {
            for (int x = 0; x < gs; x++) {
                float a = rnd.nextFloat() * 0.55f;
                if (rnd.nextBoolean()) {
                    gm.setColor(1f, 0.94f, 0.82f, a);
                } else {
                    gm.setColor(0f, 0f, 0f, a);
                }
                gm.drawPixel(x, y);
            }
        }
        grainTex = new Texture(gm);
        grainTex.setFilter(Texture.TextureFilter.Nearest, Texture.TextureFilter.Nearest);
        grainTex.setWrap(Texture.TextureWrap.Repeat, Texture.TextureWrap.Repeat);
        gm.dispose();

        // 3px-tall loop: one dim line + two clear lines = CRT-ish memory scanlines
        Pixmap scm = new Pixmap(1, 3, Pixmap.Format.RGBA8888);
        scm.setColor(0f, 0f, 0f, 0.16f);
        scm.drawPixel(0, 0);
        scm.setColor(0f, 0f, 0f, 0f);
        scm.drawPixel(0, 1);
        scm.drawPixel(0, 2);
        scanTex = new Texture(scm);
        scanTex.setFilter(Texture.TextureFilter.Nearest, Texture.TextureFilter.Linear);
        scanTex.setWrap(Texture.TextureWrap.Repeat, Texture.TextureWrap.Repeat);
        scm.dispose();

        statusMsg = Lang.isTL() ? "Naglo-load ang kwento..." : "Loading story...";
        loading = true;

        Gdx.input.setInputProcessor(new InputAdapter() {
            @Override
            public boolean keyDown(int keycode) {
                if (loading) return true;
                switch (keycode) {
                    case Input.Keys.ESCAPE:
                        finish();
                        return true;
                    case Input.Keys.M:
                        toggleMute();
                        return true;
                    case Input.Keys.SPACE:
                    case Input.Keys.ENTER:
                    case Input.Keys.RIGHT:
                        if (endCardPhase) advanceEndCard();
                        return true;
                    default:
                        return false;
                }
            }

            @Override
            public boolean touchDown(int screenX, int screenY, int pointer, int button) {
                if (!loading && endCardPhase) advanceEndCard();
                return true;
            }
        });

        Gdx.app.postRunnable(() -> {
            loadSoundtrack();
            try {
                loadAssets();
                buildStory();
                dialogue.startAt("ending");
                dialogueStarted = true;
                statusMsg = "";
            } catch (Exception e) {
                Gdx.app.error("EndingStoryScreen", "Could not start epilogue: " + e.getMessage());
                statusMsg = Lang.isTL() ? "Hindi ma-load ang kwento" : "Could not load the story";
            }
            loading = false;
        });
    }

    // ------------------------------------------------------------------ assets

    private static FileHandle resolve(String... candidates) {
        for (String name : candidates) {
            FileHandle internal = Gdx.files.internal(name);
            if (internal.exists()) return internal;
            FileHandle local = Gdx.files.local(name);
            if (local.exists()) return local;
        }
        return null;
    }

    private static String[] sceneCandidates(int oneBased) {
        String png = String.format("scene_%02d.png", oneBased);
        return new String[]{
            "scenes/stills/" + png,
            "../scenes/stills/" + png,
            "scenes/scenes/stills/" + png,
            "../scenes/scenes/stills/" + png,
            "assets/scenes/stills/" + png,
            "assets/scenes/scenes/stills/" + png,
            "../assets/scenes/scenes/stills/" + png
        };
    }

    private static String[] gifCandidates(String name) {
        return new String[]{name, "../" + name, "assets/" + name, "../assets/" + name};
    }

    private void loadAssets() {
        bgTex[Bg.DAY.ordinal()] = loadPng(sceneCandidates(1));
        bgTex[Bg.NIGHT.ordinal()] = loadPng(sceneCandidates(12));
        bgTex[Bg.GRAVE.ordinal()] = loadPng(sceneCandidates(19));
        bgTex[Bg.EMPTY.ordinal()] = loadPng(sceneCandidates(24));

        if (bgTex[Bg.DAY.ordinal()] == null) bgTex[Bg.DAY.ordinal()] = loadPng(sceneCandidates(3));

        FileHandle voidGif = resolve(gifCandidates("Graveyard Void Vortex Animation2.gif"));
        if (voidGif != null) {
            try {
                vortexBg = loadAnim(voidGif, 60);
                if (vortexBg != null && vortexBg.frames.length > 0) {
                    bgTex[Bg.VORTEX.ordinal()] = vortexBg.frames[0];
                }
            } catch (Exception e) {
                Gdx.app.error("EndingStoryScreen", "Void animation failed: " + e.getMessage());
            }
        }

        maritesAnim = loadCharacter("aling marites finalys.gif");
        playerAnim = loadCharacter("PlayerANIMATION.gif");
        playerScared = loadCharacter("PlayerScared_ANIMATION.gif");
        greenAnim = loadCharacter("ArgonANIMATION.gif");
        greenScared = loadCharacter("ArgonScared_ANIMATION.gif");
        brownAnim = loadCharacter("MerchantANIMATION.gif");
        brownScared = loadCharacter("MerchantScared_ANIMATION.gif");
        whiteAnim = loadCharacter("GuideANIMATION.gif");
        whiteScared = loadCharacter("GuideScared_ANIMATION.gif");
    }

    private Texture loadPng(String[] candidates) {
        FileHandle fh = resolve(candidates);
        if (fh == null) return null;
        try {
            Texture t = new Texture(fh);
            t.setFilter(Texture.TextureFilter.Nearest, Texture.TextureFilter.Nearest);
            return t;
        } catch (Exception e) {
            Gdx.app.error("EndingStoryScreen", "PNG load failed: " + fh.name() + " " + e.getMessage());
            return null;
        }
    }

    private Anim loadCharacter(String name) {
        FileHandle fh = resolve(gifCandidates(name));
        if (fh == null) return null;
        try {
            return loadAnim(fh, 40);
        } catch (Exception e) {
            Gdx.app.error("EndingStoryScreen", "Character GIF failed: " + name + " " + e.getMessage());
            return null;
        }
    }

    /**
     * Decode a GIF into fully composited frames. ImageIO gives partial frames, so each frame is
     * drawn onto a logical-screen canvas and disposal methods are applied after the snapshot.
     */
    private Anim loadAnim(FileHandle fh, int maxFrames) throws Exception {
        List<Texture> list = new ArrayList<>();
        List<Float> durs = new ArrayList<>();
        int padBottom = 0;

        try (InputStream in = fh.read();
             ImageInputStream iis = ImageIO.createImageInputStream(in)) {
            Iterator<ImageReader> readers = ImageIO.getImageReadersByFormatName("gif");
            if (!readers.hasNext()) throw new IllegalStateException("No GIF reader");
            ImageReader reader = readers.next();
            try {
                reader.setInput(iis, false);
                int n = Math.min(reader.getNumImages(true), maxFrames);
                if (n <= 0) return null;

                int screenW = reader.getWidth(0);
                int screenH = reader.getHeight(0);
                try {
                    IIOMetadata sm = reader.getStreamMetadata();
                    if (sm != null) {
                        IIOMetadataNode root = (IIOMetadataNode) sm.getAsTree(sm.getNativeMetadataFormatName());
                        IIOMetadataNode desc = findNode(root, "LogicalScreenDescriptor");
                        if (desc != null) {
                            String w = desc.getAttribute("logicalScreenWidth");
                            String h = desc.getAttribute("logicalScreenHeight");
                            if (w != null && !w.isEmpty()) screenW = Integer.parseInt(w);
                            if (h != null && !h.isEmpty()) screenH = Integer.parseInt(h);
                        }
                    }
                } catch (Exception ignored) {
                }
                if (screenW <= 0) screenW = reader.getWidth(0);
                if (screenH <= 0) screenH = reader.getHeight(0);

                BufferedImage canvas = new BufferedImage(screenW, screenH, BufferedImage.TYPE_INT_ARGB);
                Graphics2D cg = canvas.createGraphics();
                cg.setComposite(AlphaComposite.Clear);
                cg.fillRect(0, 0, screenW, screenH);
                cg.dispose();

                BufferedImage previous = null;

                for (int i = 0; i < n; i++) {
                    BufferedImage frame = reader.read(i);
                    int left = 0, top = 0, disposal = 1;
                    try {
                        IIOMetadata meta = reader.getImageMetadata(i);
                        IIOMetadataNode root = (IIOMetadataNode) meta.getAsTree(meta.getNativeMetadataFormatName());
                        IIOMetadataNode gce = findNode(root, "GraphicControlExtension");
                        if (gce != null) {
                            String d = gce.getAttribute("disposalMethod");
                            if ("restoreToBackgroundColor".equalsIgnoreCase(d) || "2".equals(d)) disposal = 2;
                            else if ("restoreToPrevious".equalsIgnoreCase(d) || "3".equals(d)) disposal = 3;
                        }
                        IIOMetadataNode imgDesc = findNode(root, "ImageDescriptor");
                        if (imgDesc != null) {
                            String lx = imgDesc.getAttribute("imageLeftPosition");
                            String ty = imgDesc.getAttribute("imageTopPosition");
                            if (lx != null && !lx.isEmpty()) left = Integer.parseInt(lx);
                            if (ty != null && !ty.isEmpty()) top = Integer.parseInt(ty);
                        }
                    } catch (Exception ignored) {
                    }

                    if (disposal == 3) previous = copyImage(canvas);

                    Graphics2D g = canvas.createGraphics();
                    g.setComposite(AlphaComposite.SrcOver);
                    g.drawImage(frame, left, top, null);
                    g.dispose();

                    BufferedImage shot = copyImage(canvas);
                    padBottom = Math.max(padBottom, bottomPad(shot));
                    list.add(toTexture(shot));
                    durs.add(readDelaySec(reader, i));

                    if (disposal == 2) {
                        Graphics2D g2 = canvas.createGraphics();
                        g2.setComposite(AlphaComposite.Clear);
                        g2.fillRect(left, top, frame.getWidth(), frame.getHeight());
                        g2.dispose();
                    } else if (disposal == 3 && previous != null) {
                        Graphics2D g2 = canvas.createGraphics();
                        g2.setComposite(AlphaComposite.Src);
                        g2.drawImage(previous, 0, 0, null);
                        g2.dispose();
                        previous = null;
                    }
                }
            } finally {
                reader.dispose();
            }
        }

        if (list.isEmpty()) return null;
        float[] d = new float[durs.size()];
        for (int i = 0; i < d.length; i++) d[i] = durs.get(i);
        return new Anim(list.toArray(new Texture[0]), d, padBottom);
    }

    /** Rows of fully-transparent pixels at the bottom of a frame (how far the feet sit above the texture edge). */
    private static int bottomPad(BufferedImage img) {
        for (int y = img.getHeight() - 1; y >= 0; y--) {
            for (int x = 0; x < img.getWidth(); x++) {
                if ((img.getRGB(x, y) >>> 24) > 8) return img.getHeight() - 1 - y;
            }
        }
        return img.getHeight() - 1;
    }

    private static BufferedImage copyImage(BufferedImage src) {
        BufferedImage copy = new BufferedImage(src.getWidth(), src.getHeight(), BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = copy.createGraphics();
        g.setComposite(AlphaComposite.Src);
        g.drawImage(src, 0, 0, null);
        g.dispose();
        return copy;
    }

    private static float readDelaySec(ImageReader reader, int index) {
        try {
            IIOMetadata meta = reader.getImageMetadata(index);
            String format = meta.getNativeMetadataFormatName();
            IIOMetadataNode root = (IIOMetadataNode) meta.getAsTree(format);
            IIOMetadataNode gce = findNode(root, "GraphicControlExtension");
            if (gce != null) {
                String delay = gce.getAttribute("delayTime");
                if (delay != null && !delay.isEmpty()) {
                    int hundredths = Integer.parseInt(delay);
                    if (hundredths <= 0) return 0.10f;
                    return Math.max(0.04f, hundredths / 100f);
                }
            }
        } catch (Exception ignored) {
        }
        return 0.10f;
    }

    private static IIOMetadataNode findNode(IIOMetadataNode root, String name) {
        if (root.getNodeName().equalsIgnoreCase(name)) return root;
        for (int i = 0; i < root.getLength(); i++) {
            if (root.item(i) instanceof IIOMetadataNode) {
                IIOMetadataNode found = findNode((IIOMetadataNode) root.item(i), name);
                if (found != null) return found;
            }
        }
        return null;
    }

    private Texture toTexture(BufferedImage img) throws Exception {
        int w = img.getWidth(), h = img.getHeight();
        int maxSide = 720;
        BufferedImage src = img;
        if (Math.max(w, h) > maxSide) {
            float scale = maxSide / (float) Math.max(w, h);
            int tw = Math.max(1, Math.round(w * scale));
            int th = Math.max(1, Math.round(h * scale));
            BufferedImage scaled = new BufferedImage(tw, th, BufferedImage.TYPE_INT_ARGB);
            Graphics2D g = scaled.createGraphics();
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g.setComposite(AlphaComposite.Src);
            g.drawImage(img, 0, 0, tw, th, null);
            g.dispose();
            src = scaled;
        }

        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        ImageIO.write(src, "PNG", baos);
        byte[] bytes = baos.toByteArray();
        Pixmap pm = new Pixmap(bytes, 0, bytes.length);
        Texture tex = new Texture(pm);
        tex.setFilter(Texture.TextureFilter.Nearest, Texture.TextureFilter.Nearest);
        pm.dispose();
        return tex;
    }

    // ------------------------------------------------------------------ script

    private void buildStory() {
        final Speaker marites = new Speaker("Aling Marites", null);
        final Speaker player = new Speaker((Supplier<String>) () -> playerName, null);
        final Speaker narrator = new Speaker("", null);

        dialogue = new DialogueRunner(dialogFont, () -> playerName);
        dialogue.setTextPx(26f);           // bigger, easier-to-read epilogue text
        dialogue.clear();
        dialogue.layout(VIDEO_W, VIDEO_H);

        final DialogueRunner d = dialogue;
        d.label("ending");

        scene(d, Bg.DAY, false, false);
        d.line(narrator, tl(
            "Isang hapon sa tindahan ni Aling Marites...",
            "One afternoon at Aling Marites' sari-sari store..."));

        scene(d, Bg.DAY, true, false);
        say(d, marites, Who.MARITES, tl(
            "Nako, nasan na naman kaya ang batang 'yon?",
            "Oh my, where has that child wandered off to now?"));

        scene(d, Bg.NIGHT, false, false);
        d.line(narrator, tl(
            "Sumapit ang gabi. Pagod at gutom, umuwi ang mga bata.",
            "Night fell. Tired and hungry, the children came home."));

        scene(d, Bg.NIGHT, true, true);
        say(d, marites, Who.MARITES, tl(
            "{s}Gabi na{/s}, bakit ngayon lang kayo umuwi?",
            "{s}It's already dark{/s}. Why are you only getting home now?"));
        say(d, marites, Who.MARITES, tl(
            "Naglaro na naman kayo sa may {y}sementeryo{/y}, no?",
            "You've been playing by the {y}cemetery{/y} again, haven't you?"));

        say(d, player, Who.PLAYER, tl(
            "Sorry po, nay. Nag-enjoy po kami.",
            "Sorry, nay. We had fun."));
        say(d, player, Who.PLAYER, tl(
            "Maglaro ng tagu-taguan sa sementeryo.",
            "We played hide-and-seek in the cemetery."));

        say(d, marites, Who.MARITES, tl(
            "Sabi ko naman sa inyo, {s}{r}wag doon{/r}{/s} lalo na pag gabi!",
            "I told you {s}{r}not to go there{/r}{/s}, especially at night!"));

        say(d, player, Who.PLAYER, tl(
            "Bakit po ba, nay? {w}Bawal?{/w}",
            "Why, nay? {w}Is it forbidden?{/w}"));

        say(d, marites, Who.MARITES, tl(
            "Dahil may {slow}{s}{r}nangunguha ng bata{/r}{/s}{/slow} sa gabi.",
            "Because something {slow}{s}{r}takes children{/r}{/s}{/slow} at night."));

        // --- memory flashback: the first time the voice called them ---------
        scene(d, Bg.EMPTY, false, true);
        d.action(() -> memory = true);
        d.line(narrator, tl(
            "{w}May naaalala si Aling Marites...{/w} noong unang gabi na naglaro ng tagu-taguan ang mga bata sa sementeryo.",
            "{w}Aling Marites remembers...{/w} the first night the children played hide-and-seek in the cemetery."));
        d.line(narrator, tl(
            "May tumawag sa kanila mula sa dilim. {slow}{w}{b}Boses ng isang kaibigan.{/b}{/w}{/slow}",
            "Something called to them from the dark. {slow}{w}{b}The voice of a friend.{/b}{/w}{/slow}"));
        d.line(narrator, tl(
            "Iyon ang sagot:{p} hindi multo ang tumatawag sa kanila, kundi isang {slow}{s}{y}larong hindi natatapos{/y}{/s}{/slow}.",
            "That is the answer:{p} it is not a ghost that calls them, but a {slow}{s}{y}game that never ends{/y}{/s}{/slow}."));

        scene(d, Bg.GRAVE, false, true);
        d.line(narrator, tl(
            "Kinabukasan ng kagabi, naisipan ulit maglaro nila Player_Name sa sementeryo ng tagu-taguan.",
            "The next night, Player_Name and the others went back to the cemetery to play hide-and-seek."));

        scene(d, Bg.VORTEX, false, true);
        d.line(narrator, tl(
            "Ngunit noong pauwi na sila, may nangyaring {slow}{s}{r}hindi nila inaasahan{/r}{/s}{/slow}.",
            "But on their way home, something happened that they {slow}{s}{r}never expected{/r}{/s}{/slow}."));

        d.action(this::beginClosing);
    }

    private static String tl(String tagalog, String english) {
        return Lang.isTL() ? tagalog : english;
    }

    private DialogueRunner scene(DialogueRunner d, Bg bg, boolean marites, boolean kids) {
        return d.action(() -> setScene(bg, marites, kids));
    }

    private DialogueRunner say(DialogueRunner d, Speaker who, Who whoFocus, String text) {
        return d.action(() -> focus = whoFocus).line(who, text);
    }

    private void setScene(Bg bg, boolean marites, boolean kids) {
        showMarites = marites;
        showKids = kids;
        memory = false;
        if (bg != bgNow && fadeT <= 0f) {
            bgTarget = bg;
            fadeWarm = bgNow == Bg.DAY && bg == Bg.NIGHT;
            fadeDur = fadeWarm ? 3.2f : 0.9f;
            fadeT = 0.0001f;
            if (fadeWarm) {
                showCaption(tl("KINAGABIHAN", "LATER THAT NIGHT"), null);
            }
        } else if (fadeT > 0f) {
            bgTarget = bg;
        } else {
            bgNow = bg;
        }
    }

    /** Big, softly fading scene card (used for the "kinagabihan" time skip). */
    private void showCaption(String main, String sub) {
        capMain = main;
        capSub = sub;
        capT = 0f;
        capDur = 3.8f;
    }

    private void beginClosing() {
        showMarites = false;
        showKids = false;
        focus = Who.NONE;
        bgNow = Bg.EMPTY;
        bgTarget = Bg.EMPTY;
        fadeT = 0f;
        closingTimer = CLOSING_SEC;
    }

    // ------------------------------------------------------------------ loop

    private void updateFade(float delta) {
        if (fadeT <= 0f) return;
        fadeT += delta / Math.max(0.1f, fadeDur);
        if (fadeT >= 0.5f) bgNow = bgTarget;
        if (fadeT >= 1f) {
            fadeT = 0f;
            fadeWarm = false;
            bgNow = bgTarget;
        }
    }

    private Texture backgroundFrame() {
        if (bgNow == Bg.VORTEX && vortexBg != null) {
            Texture t = vortexBg.frameAt(animTime);
            if (t != null) return t;
        }
        Texture t = bgTex[bgNow.ordinal()];
        if (t == null) t = bgTex[Bg.DAY.ordinal()];
        return t;
    }

    private Texture animatedFrame(Anim a) {
        return a == null ? null : a.frameAt(animTime);
    }

    private void drawActor(Who who, float x, float y, float scale, float phase) {
        Anim a;
        boolean scared = bgNow == Bg.VORTEX;
        switch (who) {
            case MARITES: a = maritesAnim; break;
            case PLAYER: a = scared ? playerScared : playerAnim; break;
            case GREEN: a = scared ? greenScared : greenAnim; break;
            case BROWN: a = scared ? brownScared : brownAnim; break;
            case WHITE: a = scared ? whiteScared : whiteAnim; break;
            default: a = null;
        }
        Texture tex = animatedFrame(a);
        if (tex == null) return;

        float w = tex.getWidth() * scale;
        float h = tex.getHeight() * scale;
        float bob = (float) Math.sin(animTime * 2.1f + phase) * 1.4f;
        boolean dim = focus != Who.NONE && who != focus;

        // shadow first, then the sprite on top of it. Anchored to the *visible* feet (the GIF frames
        // have transparent padding at the bottom), so the contact shadow always lands on the ground.
        float feet = y + (a == null ? 0f : a.padBottom * scale) + bob;
        if (shadowTex != null) {
            boolean anchor = who == Who.MARITES;
            float sw = w * (anchor ? 0.58f : 0.50f), sh = Math.max(8f, sw * 0.20f);
            batch.setColor(0f, 0f, 0f, dim ? 0.20f : (anchor ? 0.50f : 0.38f));
            batch.draw(shadowTex, x + (w - sw) / 2f, feet - sh * 0.58f, sw, sh);
        }

        float cr = dim ? 0.55f : 1f;
        float cg = dim ? 0.55f : 1f;
        float cb = dim ? 0.62f : 1f;
        if (memory) {
            cg *= 0.86f;
            cb *= 0.72f;
        }
        batch.setColor(cr, cg, cb, 1f);
        batch.draw(tex, x, y + bob, w, h);
        batch.setColor(Color.WHITE);
    }

    /**
     * Small, in-game-scale cast standing in front of the store / in the graveyard.
     * Feet sit on the store's front ledge (just above the dialogue box) so nobody floats.
     */
    private void drawActors() {
        boolean graveyard = bgNow == Bg.GRAVE || bgNow == Bg.EMPTY || bgNow == Bg.VORTEX;
        if (showMarites) {
            if (graveyard) drawActor(Who.MARITES, 225f, 120f, 1.30f, 0f);
            else drawActor(Who.MARITES, 236f, 172f, 1.12f, 0f);
        }
        if (showKids) {
            if (graveyard) {
                drawActor(Who.GREEN, 316f, 106f, 1.20f, 0.4f);
                drawActor(Who.PLAYER, 456f, 110f, 1.22f, 1.7f);
                drawActor(Who.BROWN, 596f, 107f, 1.20f, 2.8f);
                drawActor(Who.WHITE, 736f, 109f, 1.20f, 3.9f);
            } else {
                drawActor(Who.PLAYER, 520f, 179f, 0.96f, 0.6f);
                drawActor(Who.GREEN, 634f, 183f, 0.94f, 1.9f);
                drawActor(Who.BROWN, 744f, 174f, 0.96f, 3.1f);
                drawActor(Who.WHITE, 856f, 177f, 0.94f, 4.2f);
            }
        }
    }

    @Override
    public void render(float delta) {
        Gdx.gl.glClearColor(0f, 0f, 0f, 1f);
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT);

        if (endCardPhase) {
            endCard.update(delta);
            viewport.apply();
            batch.setProjectionMatrix(cam.combined);
            batch.begin();
            endCard.render(batch, cardBigFont, cardMidFont, hintFont, layout, VIDEO_W, VIDEO_H);
            batch.end();
            return;
        }

        if (!loading) {
            animTime += delta;
            updateFade(delta);
            if (dialogueStarted && dialogue != null) {
                dialogue.update(delta);
            }
            if (capDur > 0f) {
                capT += delta;
                if (capT >= capDur) {
                    capDur = 0f;
                    capMain = null;
                    capSub = null;
                }
            }
            if (closingTimer > 0f) {
                closingTimer -= delta;
                if (closingTimer <= 0f) {
                    closingTimer = -1f;
                    startEndCard();
                }
            }
        }

        viewport.apply();
        batch.setProjectionMatrix(cam.combined);
        batch.begin();

        if (!loading) {
            Texture bg = backgroundFrame();
            if (bg != null) drawBackdrop(bg);

            if (closingTimer < 0f) {
                drawActors();
            }

            if (memory) drawMemoryFx();

            drawDiorama();

            // scene-change curtain: sunset copper for day->night, plain black otherwise
            if (fadeT > 0f && pixel != null) {
                float a = 1f - Math.abs(2f * Math.min(1f, fadeT) - 1f);
                a = Math.max(0f, Math.min(1f, a));
                if (fadeWarm) {
                    batch.setColor(0.55f, 0.24f, 0.08f, a * 0.88f);
                } else {
                    batch.setColor(0f, 0f, 0f, a);
                }
                batch.draw(pixel, 0f, 0f, VIDEO_W, VIDEO_H);
                batch.setColor(Color.WHITE);
            }

            if (dialogueStarted && dialogue != null) {
                if (memory) batch.setColor(0.97f, 0.90f, 0.80f, 1f);
                dialogue.root.draw(batch, 1f);
                batch.setColor(Color.WHITE);
            }

            drawCaption();
            drawHints();
        } else if (hintFont != null) {
            String msg = statusMsg != null ? statusMsg : "...";
            layout.setText(hintFont, msg);
            hintFont.setColor(1f, 1f, 1f, 0.95f);
            hintFont.draw(batch, msg, (VIDEO_W - layout.width) / 2f, VIDEO_H / 2f);
            hintFont.setColor(Color.WHITE);
        }

        batch.end();
    }

    private void drawCaption() {
        if (capDur <= 0f || capMain == null || cardMidFont == null) return;

        // fade in -> hold -> fade out
        float in = 0.9f, hold = 1.7f, out = Math.max(0.6f, capDur - in - hold);
        float a;
        if (capT < in) a = smooth01(capT / in);
        else if (capT < in + hold) a = 1f;
        else a = Math.max(0f, 1f - smooth01((capT - in - hold) / out));
        if (a <= 0.01f) return;

        float cx = VIDEO_W / 2f;
        // sits in the strip of sky above the store roof, clear of the HUD and the dialogue box
        float mainY = 632f;
        float subY = mainY + 46f;

        layout.setText(cardMidFont, capMain);
        float mainW = layout.width;
        float mainX = cx - mainW / 2f;

        // pixel-style outline: gold glyphs stay readable over the sky, roof or sunset wash
        cardMidFont.setColor(0f, 0f, 0f, a * 0.85f);
        for (int ox = -2; ox <= 2; ox += 2) {
            for (int oy = -2; oy <= 2; oy += 2) {
                if (ox == 0 && oy == 0) continue;
                cardMidFont.draw(batch, capMain, mainX + ox, mainY + oy);
            }
        }
        cardMidFont.setColor(GOLD.r, GOLD.g, GOLD.b, a);
        cardMidFont.draw(batch, capMain, mainX, mainY);

        if (capSub != null && hintFont != null) {
            layout.setText(hintFont, capSub);
            float subX = cx - layout.width / 2f;
            hintFont.setColor(0f, 0f, 0f, a * 0.8f);
            hintFont.draw(batch, capSub, subX + 1.5f, subY - 1.5f);
            hintFont.setColor(1f, 1f, 1f, a * 0.70f);
            hintFont.draw(batch, capSub, subX, subY);
            hintFont.setColor(Color.WHITE);
        }
    }

    private static float smooth01(float t) {
        t = Math.max(0f, Math.min(1f, t));
        return t * t * (3f - 2f * t);
    }

    private void drawHints() {
        if (hintFont == null || closingTimer > 0f) return;
        boolean tl = Lang.isTL();

        String title;
        String where;
        if (memory) {
            title = tl ? "ALAALA" : "MEMORY";
            where = tl ? "SEMETERYO - NOON" : "CEMETERY - THEN";
        } else {
            title = tl ? "EPILOGO" : "EPILOGUE";
            if (bgNow == Bg.GRAVE || bgNow == Bg.EMPTY || bgNow == Bg.VORTEX) {
                where = tl ? "SEMETERYO" : "CEMETERY";
            } else if (bgNow == Bg.NIGHT) {
                where = tl ? "TINDAHAN NI ALING MARITES" : "ALING MARITES' STORE";
            } else {
                where = tl ? "TINDAHAN NI ALING MARITES" : "ALING MARITES' STORE";
            }
        }
        hintFont.setColor(GOLD);
        hintFont.draw(batch, title, 46f, VIDEO_H - 22f);

        hintFont.setColor(1f, 1f, 1f, 0.55f);
        layout.setText(hintFont, where);
        hintFont.draw(batch, where, VIDEO_W - layout.width - 46f, VIDEO_H - 22f);

        String hint = tl
            ? "SPACE / click - ituloy    ESC - laktawan    M - mute"
            : "SPACE / click - next    ESC - skip    M - mute";
        hintFont.setColor(1f, 1f, 1f, 0.5f);
        hintFont.draw(batch, hint, 46f, VIDEO_H - 48f);
        hintFont.setColor(Color.WHITE);
    }

    /** 1 at the screen edge, fading to 0 a few percent in. */
    private static float edgeFalloff(float t) {
        float d = Math.min(t, 1f - t);
        float k = 1f - Math.min(1f, d / 0.075f);
        return k * k * (3f - 2f * k);
    }

    /** Warm, grainy, scanlined treatment that marks a scene as a remembered glimpse. */
    private void drawMemoryFx() {
        if (pixel == null) return;
        float pulse = 0.5f + 0.5f * (float) Math.sin(animTime * 0.85f);

        // faded warm wash: the memory is sepia, not the present
        batch.setColor(0.56f, 0.35f, 0.15f, 0.26f + 0.035f * pulse);
        batch.draw(pixel, 0f, 0f, VIDEO_W, VIDEO_H);

        // extra darkening at the edges so the memory sits in its own pool of light
        if (vignetteTex != null) {
            batch.setColor(1f, 1f, 1f, 0.62f + 0.06f * pulse);
            batch.draw(vignetteTex, 0f, 0f, VIDEO_W, VIDEO_H);
        }

        // drifting grain, two layers so it never looks like a static texture
        if (grainTex != null) {
            float g = 128f;
            float ox = (animTime * 31f) % g;
            float oy = (animTime * 17f) % g;
            batch.setColor(1f, 1f, 1f, 0.085f + 0.02f * pulse);
            batch.draw(grainTex, 0f, 0f, VIDEO_W, VIDEO_H,
                ox / g, oy / g, (VIDEO_W + ox) / g, (VIDEO_H + oy) / g);
            float bx = (animTime * -23f) % g;
            float by = (animTime * 41f) % g;
            batch.draw(grainTex, 0f, 0f, VIDEO_W, VIDEO_H,
                bx / g, by / g, (VIDEO_W + bx) / g, (VIDEO_H + by) / g);
        }

        // old-CRT scanlines over the whole frame
        if (scanTex != null) {
            batch.setColor(1f, 1f, 1f, 0.55f);
            batch.draw(scanTex, 0f, 0f, VIDEO_W, VIDEO_H, 0f, 0f, 1f, VIDEO_H / 3f);
        }

        batch.setColor(Color.WHITE);
    }

    /** Recessed frame + vignette: the painted backdrop reads like a lit set inside a box. */
    private void drawDiorama() {
        if (vignetteTex != null) {
            batch.setColor(Color.WHITE);
            batch.draw(vignetteTex, 0f, 0f, VIDEO_W, VIDEO_H);
        }
        if (pixel == null) return;

        batch.setColor(0.05f, 0.04f, 0.04f, 0.94f);
        batch.draw(pixel, 0f, 0f, VIDEO_W, 6f);
        batch.draw(pixel, 0f, VIDEO_H - 6f, VIDEO_W, 6f);
        batch.draw(pixel, 0f, 0f, 6f, VIDEO_H);
        batch.draw(pixel, VIDEO_W - 6f, 0f, 6f, VIDEO_H);

        float inset = 16f;
        batch.setColor(GOLD.r, GOLD.g, GOLD.b, 0.28f);
        batch.draw(pixel, inset, inset, VIDEO_W - inset * 2f, 1f);
        batch.draw(pixel, inset, VIDEO_H - inset - 1f, VIDEO_W - inset * 2f, 1f);
        batch.draw(pixel, inset, inset, 1f, VIDEO_H - inset * 2f);
        batch.draw(pixel, VIDEO_W - inset - 1f, inset, 1f, VIDEO_H - inset * 2f);

        float s = 30f;
        for (int ix = 0; ix < 2; ix++) {
            for (int iy = 0; iy < 2; iy++) {
                float x = ix == 0 ? 6f : VIDEO_W - s - 6f;
                float y = iy == 0 ? 6f : VIDEO_H - s - 6f;
                batch.setColor(0.08f, 0.06f, 0.05f, 0.95f);
                batch.draw(pixel, x, y, s, s);
                batch.setColor(GOLD.r, GOLD.g, GOLD.b, 0.6f);
                batch.draw(pixel, x + 13f, y + 13f, 4f, 4f);
                batch.setColor(0.55f, 0.42f, 0.20f, 0.45f);
                batch.draw(pixel, x + 6f, y + (iy == 1 ? s - 8f : 6f), s - 12f, 2f);
            }
        }
        batch.setColor(Color.WHITE);
    }

    private void drawBackdrop(Texture tex) {
        if (tex == null) return;
        if (bgNow == Bg.DAY || bgNow == Bg.NIGHT) {
            drawStoreDiorama(tex);
        } else {
            if (memory) batch.setColor(1f, 0.84f, 0.64f, 1f);
            drawCover(tex, VIDEO_W, VIDEO_H);
            batch.setColor(Color.WHITE);
        }
    }

    /**
     * The store stills are front-on facades with the walkway painted at the very bottom.
     * Draw the facade as a 1:1 diorama card lifted above the dialogue box so its own dirt
     * walkway is visible and the cast can actually stand on it. The margin is dark box
     * interior, feathered into the card's vertical edges.
     */
    private void drawStoreDiorama(Texture tex) {
        float cardW = tex.getWidth();
        float cardH = tex.getHeight();
        float cardX = (VIDEO_W - cardW) / 2f;
        float cardY = 176f;

        if (bgNow == Bg.NIGHT) {
            batch.setColor(0.022f, 0.027f, 0.038f, 1f);
        } else {
            batch.setColor(0.070f, 0.078f, 0.058f, 1f);
        }
        batch.draw(pixel, 0f, 0f, VIDEO_W, VIDEO_H);

        batch.setColor(Color.WHITE);
        batch.draw(tex, cardX, cardY, cardW, cardH);

        // feather the card's vertical edges into the dark box so there is no hard seam
        if (fadeTex != null && cardX > 0f) {
            float fw = Math.min(64f, cardX);
            if (bgNow == Bg.NIGHT) {
                batch.setColor(0.022f, 0.027f, 0.038f, 1f);
            } else {
                batch.setColor(0.070f, 0.078f, 0.058f, 1f);
            }
            batch.draw(fadeTex, cardX, 0f, fw, VIDEO_H, 0f, 0f, 1f, 1f);
            batch.draw(fadeTex, VIDEO_W - cardX - fw, 0f, fw, VIDEO_H, 1f, 0f, 0f, 1f);
        }

        // contact shadow where the card's walkway meets the dark foreground
        batch.setColor(0f, 0f, 0f, 0.34f);
        batch.draw(pixel, 0f, cardY - 22f, VIDEO_W, 22f);
        batch.setColor(0f, 0f, 0f, 0.16f);
        batch.draw(pixel, 0f, cardY - 38f, VIDEO_W, 16f);
        batch.setColor(Color.WHITE);
    }

    private void drawCover(Texture tex, float vw, float vh) {
        float iw = tex.getWidth(), ih = tex.getHeight();
        if (iw <= 0 || ih <= 0) return;
        // a tiny extra zoom gives the camera room to drift toward the speaker
        float scale = Math.max(vw / iw, vh / ih) * 1.07f;
        float dw = iw * scale, dh = ih * scale;
        float dx = (vw - dw) / 2f, dy = (vh - dh) / 2f;
        batch.draw(tex, dx, dy, dw, dh);
    }

    // ------------------------------------------------------------------ flow

    private void startEndCard() {
        if (endCardPhase || finished) return;
        endCardPhase = true;
        endCard.start();
    }

    private void advanceEndCard() {
        if (finished) return;
        if (!endCard.isReadyForInput()) {
            endCard.reveal();   // first press skips the fade-in
            return;
        }
        finish();
    }

    private void loadSoundtrack() {
        String[] paths = {
            "reference_soundtrack.wav",
            "audio/reference_soundtrack.wav"
        };
        for (String path : paths) {
            FileHandle fh = resolve(path);
            if (fh == null) continue;
            try {
                soundtrack = Gdx.audio.newMusic(fh);
                soundtrack.setLooping(true);
                soundtrack.setVolume(0.65f);
                soundtrack.play();
                return;
            } catch (Exception e) {
                Gdx.app.error("EndingStoryScreen", "Music failed: " + e.getMessage());
            }
        }
    }

    private void toggleMute() {
        muted = !muted;
        if (soundtrack == null) return;
        if (muted) soundtrack.pause();
        else soundtrack.play();
    }

    private void finish() {
        if (finished) return;
        finished = true;
        Gdx.input.setInputProcessor(null);
        if (soundtrack != null) {
            try {
                soundtrack.stop();
                soundtrack.dispose();
            } catch (Exception ignored) {
            }
            soundtrack = null;
        }
        Gdx.app.postRunnable(() -> {
            try {
                if (game instanceof DungeonBound) {
                    ((DungeonBound) game).setScreen(new StartMenuScreen(game), true);
                } else {
                    game.setScreen(new StartMenuScreen(game));
                }
            } catch (Exception e) {
                Gdx.app.error("EndingStoryScreen", "Could not open StartMenu: " + e.getMessage());
            }
        });
    }

    private BitmapFont createFont(int size) {
        String[] candidates = {
            "fonts/PixelifySans-Regular.ttf",
            "fonts/font_body.ttf",
            "ui/fonts/font_body.ttf"
        };
        for (String path : candidates) {
            try {
                FileHandle fh = Gdx.files.internal(path);
                if (!fh.exists()) continue;
                FreeTypeFontGenerator gen = new FreeTypeFontGenerator(fh);
                FreeTypeFontParameter p = new FreeTypeFontParameter();
                p.size = size;
                p.color = Color.WHITE;
                p.minFilter = Texture.TextureFilter.Linear;
                p.magFilter = Texture.TextureFilter.Linear;
                BitmapFont f = gen.generateFont(p);
                gen.dispose();
                return f;
            } catch (Exception ignored) {
            }
        }
        return new BitmapFont();
    }

    @Override
    public void resize(int width, int height) {
        viewport.update(width, height, true);
    }

    @Override
    public void pause() {
    }

    @Override
    public void resume() {
    }

    @Override
    public void hide() {
        Gdx.input.setInputProcessor(null);
        if (soundtrack != null) {
            try {
                soundtrack.stop();
            } catch (Exception ignored) {
            }
        }
    }

    @Override
    public void dispose() {
        if (soundtrack != null) {
            try {
                soundtrack.dispose();
            } catch (Exception ignored) {
            }
            soundtrack = null;
        }
        if (hintFont != null) {
            hintFont.dispose();
            hintFont = null;
        }
        if (dialogFont != null) {
            dialogFont.dispose();
            dialogFont = null;
        }
        if (cardBigFont != null) {
            cardBigFont.dispose();
            cardBigFont = null;
        }
        if (cardMidFont != null) {
            cardMidFont.dispose();
            cardMidFont = null;
        }
        if (pixel != null) {
            pixel.dispose();
            pixel = null;
        }
        if (shadowTex != null) {
            shadowTex.dispose();
            shadowTex = null;
        }
        if (vignetteTex != null) {
            vignetteTex.dispose();
            vignetteTex = null;
        }
        if (fadeTex != null) {
            fadeTex.dispose();
            fadeTex = null;
        }
        if (grainTex != null) {
            grainTex.dispose();
            grainTex = null;
        }
        if (scanTex != null) {
            scanTex.dispose();
            scanTex = null;
        }
        if (dialogue != null) {
            try {
                dialogue.dispose();
            } catch (Exception ignored) {
            }
            dialogue = null;
        }
        for (int i = 0; i < bgTex.length; i++) {
            if (i == Bg.VORTEX.ordinal()) continue; // owned by vortexBg
            if (bgTex[i] != null) {
                try {
                    bgTex[i].dispose();
                } catch (Exception ignored) {
                }
                bgTex[i] = null;
            }
        }
        if (vortexBg != null) {
            vortexBg.dispose();
            vortexBg = null;
        }
        disposeAnim(maritesAnim);
        disposeAnim(playerAnim);
        disposeAnim(playerScared);
        disposeAnim(greenAnim);
        disposeAnim(greenScared);
        disposeAnim(brownAnim);
        disposeAnim(brownScared);
        disposeAnim(whiteAnim);
        disposeAnim(whiteScared);
        maritesAnim = playerAnim = playerScared = greenAnim = greenScared = brownAnim = brownScared = whiteAnim = whiteScared = null;
        try {
            batch.dispose();
        } catch (Exception ignored) {
        }
    }

    private static void disposeAnim(Anim a) {
        if (a != null) a.dispose();
    }
}
