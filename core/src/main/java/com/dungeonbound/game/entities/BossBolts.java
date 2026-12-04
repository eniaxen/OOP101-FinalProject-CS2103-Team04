package com.dungeonbound.game.entities;

import com.badlogic.gdx.graphics.glutils.ShapeRenderer;

import java.util.ArrayList;
import java.util.List;

/**
 * Dark bolts fired by the final battle's orb and by Argon. They fly straight, vanish on walls, and hurt the player
 * once. Same coordinates as GameScreen (y DOWN); a bolt's y is its chest-height position, so it is drawn as is.
 */
public class BossBolts {

    /** What the bolts need to know about the arena and the player. GameScreen provides it. */
    public interface World {
        boolean isBlocked(float x, float y);
        boolean touchesPlayer(float x, float y, float radius);
        void damagePlayer(float damage);
    }

    private static final float RADIUS = 6f;
    private static final float LIFE = 4.5f;

    private static class Bolt {
        float x, y, vx, vy, damage, age;
    }

    private final List<Bolt> bolts = new ArrayList<>();

    public void spawn(float x, float y, float angleRad, float speed, float damage) {
        Bolt b = new Bolt();
        b.x = x;
        b.y = y;
        b.vx = (float) Math.cos(angleRad) * speed;
        b.vy = (float) Math.sin(angleRad) * speed;
        b.damage = damage;
        bolts.add(b);
    }

    public void clear() {
        bolts.clear();
    }

    public void update(float dt, World world) {
        for (int i = bolts.size() - 1; i >= 0; i--) {
            Bolt b = bolts.get(i);
            b.age += dt;
            b.x += b.vx * dt;
            b.y += b.vy * dt;
            if (b.age > LIFE || world.isBlocked(b.x, b.y)) {
                bolts.remove(i);
            } else if (world.touchesPlayer(b.x, b.y, RADIUS)) {
                world.damagePlayer(b.damage);
                bolts.remove(i);
            }
        }
    }

    /** Draws every bolt. The caller enables blending; this begins and ends the ShapeRenderer itself. */
    public void render(ShapeRenderer shape, float worldHeight) {
        if (bolts.isEmpty()) return;
        shape.begin(ShapeRenderer.ShapeType.Filled);
        for (Bolt b : bolts) {
            float x = b.x, y = worldHeight - b.y;
            float p = 0.8f + 0.2f * (float) Math.sin(b.age * 18f);
            shape.setColor(0.35f, 0.08f, 0.55f, 0.25f);
            shape.circle(x - b.vx * 0.02f, y + b.vy * 0.02f, RADIUS * 2.1f * p, 16);       // trail / glow
            shape.setColor(0.10f, 0.0f, 0.18f, 1f);
            shape.circle(x, y, RADIUS * p, 16);
            shape.setColor(0.85f, 0.45f, 1f, 0.95f);
            shape.circle(x, y, RADIUS * 0.45f, 12);
        }
        shape.end();
    }
}
