package com.dungeonbound.game.world;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.utils.Disposable;
import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.BiPredicate;

/**
 * Tile map loaded from map.json: draw list, walk mask, traps, and walkability queries.
 */
public class DungeonMap implements Disposable {

    public static final int TILE = 16;

    public static final class Tile {
        public final int id, x, y;

        public Tile(int id, int x, int y) {
            this.id = id;
            this.x = x;
            this.y = y;
        }
    }

    /** Rectangle in top-down map pixels for a door opening. */
    public static final class DoorSpawn {
        public final float x, y, w, h;
        public final boolean tutorialConnect;

        public DoorSpawn(float x, float y, float w, float h, boolean tutorialConnect) {
            this.x = x;
            this.y = y;
            this.w = w;
            this.h = h;
            this.tutorialConnect = tutorialConnect;
        }
    }

    private Texture tileAtlas;
    private final Map<Integer, TextureRegion> tileRegions = new HashMap<>();
    private final List<Tile> drawTiles = new ArrayList<>();
    private final Set<Long> trapTiles = new HashSet<>();
    private boolean[] walkMask;
    private int mapWidth, mapHeight;
    private boolean tutorial;

    public int getMapWidth() {
        return mapWidth;
    }

    public int getMapHeight() {
        return mapHeight;
    }

    public int pixelWidth() {
        return mapWidth * TILE;
    }

    public int pixelHeight() {
        return mapHeight * TILE;
    }

    public List<Tile> getDrawTiles() {
        return drawTiles;
    }

    public void setTileAtlas(Texture atlas) {
        this.tileAtlas = atlas;
        tileRegions.clear();
    }

    public Texture getTileAtlas() {
        return tileAtlas;
    }

    /**
     * Loads JSON layers, builds the walk mask, and returns door openings to register in the screen.
     *
     * @param tutorialRoomShift rows the tutorial starting room was shifted down
     */
    public List<DoorSpawn> load(boolean inTutorialMap, int tutorialRoomShift) {
        this.tutorial = inTutorialMap;
        drawTiles.clear();
        trapTiles.clear();
        tileRegions.clear();

        JsonValue root = new JsonReader().parse(Gdx.files.internal(
            inTutorialMap ? "map/tutorial_map.json" : "map/map.json"));
        mapWidth = root.getInt("mapWidth");
        mapHeight = root.getInt("mapHeight");

        List<Tile> floorTiles = new ArrayList<>();
        List<Tile> blockingTiles = new ArrayList<>();
        List<DoorSpawn> doorSpawns = new ArrayList<>();
        List<List<Tile>> parsedLayers = new ArrayList<>();

        JsonValue layers = root.get("layers");
        for (JsonValue layer = layers.child; layer != null; layer = layer.next) {
            String name = layer.getString("name");
            List<Tile> layerTiles = new ArrayList<>();
            boolean blocking = isBlockingLayer(name, inTutorialMap);
            boolean isTraps = name.trim().equalsIgnoreCase("traps");
            boolean isBaseFloor = inTutorialMap
                ? name.equalsIgnoreCase("floor")
                : name.equalsIgnoreCase("New layer");
            boolean isDoorLayer = name.equalsIgnoreCase("door wall open");
            boolean isDoorDetailsLayer = name.trim().equalsIgnoreCase("details wall/ doors");

            JsonValue tiles = layer.get("tiles");
            for (JsonValue tile = tiles.child; tile != null; tile = tile.next) {
                int id = tile.getInt("id");
                int x = tile.getInt("x");
                int y = tile.getInt("y");
                boolean isTutorialDoorWall = inTutorialMap && (x == 12 || x == 13) && (y == 21 || y == 22) && blocking;
                boolean skipStaticDoorFrame = (!inTutorialMap && (isDoorLayer || isDoorDetailsLayer) && isStaticDoorFrameTile(id))
                    || isTutorialDoorWall;
                if (!skipStaticDoorFrame) {
                    layerTiles.add(new Tile(id, x, y));
                }

                if (x >= 0 && y >= 0 && x < mapWidth && y < mapHeight) {
                    if (blocking && !isTutorialDoorWall && !isEdgeTrim(id, inTutorialMap) && !skipStaticDoorFrame) {
                        blockingTiles.add(new Tile(id, x, y));
                    }
                    if (isTraps) {
                        trapTiles.add((((long) y) << 32) | (x & 0xffffffffL));
                    }
                    if (isBaseFloor && (inTutorialMap ? id == 63 : (id == 0 || id == 1))) {
                        floorTiles.add(new Tile(id, x, y));
                    }
                    if (isDoorLayer && id == 78) {
                        doorSpawns.add(new DoorSpawn(x * TILE, y * TILE, 2 * TILE, 2 * TILE, false));
                    }
                }
            }
            parsedLayers.add(layerTiles);
        }

        for (int li = parsedLayers.size() - 1; li >= 0; li--) {
            drawTiles.addAll(parsedLayers.get(li));
        }

        if (inTutorialMap) {
            int connectY = 2 + tutorialRoomShift;
            doorSpawns.add(new DoorSpawn(12 * TILE, connectY * TILE, 2 * TILE, 2 * TILE, true));
            for (int dx = 12; dx <= 13; dx++) {
                for (int dy = connectY; dy <= connectY + 1; dy++) {
                    floorTiles.add(new Tile(63, dx, dy));
                    boolean hasFloor = false;
                    for (Tile t : drawTiles) {
                        if (t.x == dx && t.y == dy && t.id == 63) {
                            hasFloor = true;
                            break;
                        }
                    }
                    if (!hasFloor) {
                        drawTiles.add(0, new Tile(63, dx, dy));
                    }
                }
            }
        }

        buildWalkMask(floorTiles, blockingTiles,
            inTutorialMap ? "map/tutorial_tiles.png" : "map/tiles.png");

        for (DoorSpawn d : doorSpawns) {
            fillWalkRect(Math.round(d.x), Math.round(d.y), Math.round(d.w), Math.round(d.h));
        }
        if (!inTutorialMap) {
            fillWalkRect(20 * TILE, 18 * TILE, TILE, TILE);
            fillWalkRect(27 * TILE, 18 * TILE, TILE, TILE);
        }

        return doorSpawns;
    }

    /**
     * Loads the final battle arena (BossArena.MAP_JSON). Floor tiles are walkable; the walls and the bushes in
     * the "floor details" layer are solid. Call setTileAtlas(boss_tiles.png) first.
     */
    public void loadBossArena() {
        this.tutorial = false;
        drawTiles.clear();
        trapTiles.clear();
        tileRegions.clear();

        JsonValue root = new JsonReader().parse(Gdx.files.internal(BossArena.MAP_JSON));
        mapWidth = root.getInt("mapWidth");
        mapHeight = root.getInt("mapHeight");

        List<Tile> floorTiles = new ArrayList<>();
        List<Tile> blockingTiles = new ArrayList<>();
        List<List<Tile>> parsedLayers = new ArrayList<>();

        for (JsonValue layer = root.get("layers").child; layer != null; layer = layer.next) {
            String name = layer.getString("name").trim().toLowerCase(Locale.ROOT);
            boolean isFloor = name.equals("floor");
            boolean isWall = name.startsWith("wall");
            boolean isDetails = name.startsWith("floor details");
            List<Tile> layerTiles = new ArrayList<>();
            for (JsonValue tile = layer.get("tiles").child; tile != null; tile = tile.next) {
                Tile t = new Tile(tile.getInt("id"), tile.getInt("x"), tile.getInt("y"));
                layerTiles.add(t);
                if (t.x < 0 || t.y < 0 || t.x >= mapWidth || t.y >= mapHeight) continue;
                if (isFloor) floorTiles.add(t);
                if (isWall || (isDetails && BossArena.isBush(t.id))) blockingTiles.add(t);
            }
            parsedLayers.add(layerTiles);
        }
        for (int li = parsedLayers.size() - 1; li >= 0; li--) {
            drawTiles.addAll(parsedLayers.get(li));   // first layer in the file is drawn last (on top)
        }
        buildWalkMask(floorTiles, blockingTiles, BossArena.TILES);
    }

    private void buildWalkMask(List<Tile> floorTiles, List<Tile> blockingTiles, String atlasPath) {
        int mw = mapWidth * TILE;
        int mh = mapHeight * TILE;
        walkMask = new boolean[mw * mh];
        Pixmap tiles = new Pixmap(Gdx.files.internal(atlasPath));
        int cols = tiles.getWidth() / TILE;
        for (Tile t : floorTiles) {
            fillWalkRect(t.x * TILE, t.y * TILE, TILE, TILE);
        }
        for (Tile t : blockingTiles) {
            int col = t.id % cols;
            int row = t.id / cols;
            int originX = t.x * TILE;
            int originY = t.y * TILE;
            for (int py = 0; py < TILE; py++) {
                for (int px = 0; px < TILE; px++) {
                    int alpha = tiles.getPixel(col * TILE + px, row * TILE + py) & 0xff;
                    if (alpha > 40) {
                        int mx = originX + px;
                        int my = originY + py;
                        if (mx >= 0 && my >= 0 && mx < mw && my < mh) {
                            walkMask[my * mw + mx] = false;
                        }
                    }
                }
            }
        }
        tiles.dispose();
    }

    public void fillWalkRect(int x, int y, int w, int h) {
        int mw = mapWidth * TILE;
        int mh = mapHeight * TILE;
        int x1 = Math.min(mw, x + w);
        int y1 = Math.min(mh, y + h);
        for (int py = Math.max(0, y); py < y1; py++) {
            for (int px = Math.max(0, x); px < x1; px++) {
                walkMask[py * mw + px] = true;
            }
        }
    }

    private static boolean isBlockingLayer(String n, boolean inTutorialMap) {
        String s = n.toLowerCase(Locale.ROOT).trim();
        if (s.equals("wall vertical")
            || s.equals("wall horizontal")
            || s.equals("walls details")
            || s.equals("details wall/ doors")) {
            return true;
        }
        return inTutorialMap && (s.equals("wall design") || s.equals("wall design 2"));
    }

    private static boolean isEdgeTrim(int id, boolean inTutorialMap) {
        return !inTutorialMap && (id == 61 || id == 155 || id == 156 || id == 159);
    }

    private static boolean isStaticDoorFrameTile(int id) {
        return id == 78 || id == 79 || id == 80 || id == 83 || id == 84 || id == 87 || id == 88
            || id == 162 || id == 163 || id == 164 || id == 165;
    }

    /** Walk mask only (doors checked by the caller). */
    public boolean isWalkablePixel(float x, float y) {
        int px = (int) Math.floor(x);
        int py = (int) Math.floor(y);
        int mw = mapWidth * TILE;
        int mh = mapHeight * TILE;
        if (px < 0 || py < 0 || px >= mw || py >= mh) return false;
        return walkMask[py * mw + px];
    }

    public boolean canStand(float x, float y, float r, BiPredicate<Float, Float> extraOk) {
        return checkCorner(x - r, y - r, extraOk)
            && checkCorner(x + r, y - r, extraOk)
            && checkCorner(x - r, y + r, extraOk)
            && checkCorner(x + r, y + r, extraOk);
    }

    private boolean checkCorner(float x, float y, BiPredicate<Float, Float> extraOk) {
        if (!isWalkablePixel(x, y)) return false;
        return extraOk == null || extraOk.test(x, y);
    }

    public int[] nearestWalkable(int tx, int ty, float radius, BiPredicate<Float, Float> standOk) {
        int bestX = tx, bestY = ty;
        double best = Double.MAX_VALUE;
        int minX = Math.max(0, tx - 12);
        int maxX = Math.min(mapWidth - 1, tx + 12);
        int minY = Math.max(0, ty - 12);
        int maxY = Math.min(mapHeight - 1, ty + 12);
        for (int y = minY; y <= maxY; y++) {
            for (int x = minX; x <= maxX; x++) {
                float cx = x * TILE + 8f;
                float cy = y * TILE + 8f;
                if (standOk.test(cx, cy)) {
                    double d = (x - tx) * (double) (x - tx) + (y - ty) * (double) (y - ty);
                    if (d < best) {
                        best = d;
                        bestX = x;
                        bestY = y;
                    }
                }
            }
        }
        return new int[]{bestX, bestY};
    }

    public boolean hasLineOfSight(float x1, float y1, float x2, float y2) {
        float dx = x2 - x1;
        float dy = y2 - y1;
        float dist = (float) Math.hypot(dx, dy);
        if (dist < 1f) return true;
        int steps = Math.max(1, (int) (dist / 4f));
        for (int i = 1; i < steps; i++) {
            float t = i / (float) steps;
            if (!isWalkablePixel(x1 + dx * t, y1 + dy * t)) return false;
        }
        return true;
    }

    public boolean isTrapAtTile(int tileX, int tileY) {
        return trapTiles.contains((((long) tileY) << 32) | (tileX & 0xffffffffL));
    }

    public boolean isTrapKey(long key) {
        return trapTiles.contains(key);
    }

    public TextureRegion getTileRegion(int id) {
        TextureRegion r = tileRegions.get(id);
        if (r != null) return r;
        if (tileAtlas == null) return null;
        int sx = (id % 8) * TILE;
        int sy = (id / 8) * TILE;
        if (sx + TILE <= tileAtlas.getWidth() && sy + TILE <= tileAtlas.getHeight()) {
            r = new TextureRegion(tileAtlas, sx, sy, TILE, TILE);
            tileRegions.put(id, r);
            return r;
        }
        return null;
    }

    @FunctionalInterface
    public interface WorldY {
        float apply(float topDownY, float h);
    }

    public void render(SpriteBatch batch, WorldY toWorldY) {
        for (Tile t : drawTiles) {
            TextureRegion r = getTileRegion(t.id);
            if (r != null) {
                batch.draw(r, t.x * TILE, toWorldY.apply(t.y * TILE, TILE), TILE, TILE);
            }
        }
    }

    @Override
    public void dispose() {
        // tileAtlas is owned by the screen's texture list
        tileRegions.clear();
        drawTiles.clear();
        trapTiles.clear();
        walkMask = null;
    }
}
