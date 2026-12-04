package com.dungeonbound.game.entities;

import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.math.MathUtils;

import java.util.Random;

/**
 * The floating black sphere that opens the final battle. It grows out of nothing, hovers while it keeps firing
 * dark bolts at the player, cracks more and more, then shatters. The shatter is the cue for GameScreen to make
 * the Final Boss appear (see {@link #pollShatterBurst()}).
 *
 * Positions use GameScreen's coordinates (x right, y DOWN). It is drawn with shapes, so it needs no sprite.
 */
public class DarkOrb {

    public enum State { APPEARING, ATTACKING, SHATTERING, GONE }

    /** GameScreen implements this to turn the orb's "fire" into real projectiles. */
    public interface Shooter {
        void shoot(float fromX, float fromY, boolean triple);
    }

    private static final float APPEAR_TIME = 1.8f;
    private static final float ATTACK_TIME = 9.0f;
    private static final float SHATTER_TIME = 1.2f;
    private static final float BURST_AT = 0.30f;      // seconds into the shatter when the flash peaks (boss spawns here)
    private static final float HOVER_HEIGHT = 30f;
    private static final float RADIUS = 18f;
    private static final float CHARGE_TIME = 0.40f;   // telegraph before each shot

    private static class Shard {
        float x, y, vx, vy, rot, spin, size;
    }

    private final float homeX, homeY;       // the spot on the floor under the orb
    private final Random rng;
    private final Shard[] shards = new Shard[16];
    private State state = State.APPEARING;
    private float time, stateTime, fireTimer = 1.0f;
    private int shots = 0;
    private boolean burstPending = false, burstDone = false;

    public DarkOrb(float floorX, float floorY, Random rng) {
        this.homeX = floorX;
        this.homeY = floorY;
        this.rng = rng;
    }

    public State getState() { return state; }
    public boolean isGone() { return state == State.GONE; }
    public float getX() { return homeX; }
    public float getY() { return homeY; }

    /** True exactly once, at the moment the sphere bursts (spawn the boss now). */
    public boolean pollShatterBurst() {
        if (!burstPending) return false;
        burstPending = false;
        return true;
    }

    public void update(float dt, float targetX, float targetY, Shooter shooter) {
        time += dt;
        stateTime += dt;
        switch (state) {
            case APPEARING:
                if (stateTime >= APPEAR_TIME) { state = State.ATTACKING; stateTime = 0f; fireTimer = 0.8f; }
                break;
            case ATTACKING:
                fireTimer -= dt;
                if (fireTimer <= 0f) {
                    shots++;
                    shooter.shoot(homeX, homeY - HOVER_HEIGHT, shots % 3 == 0);
                    float p = Math.min(1f, stateTime / ATTACK_TIME);
                    fireTimer = MathUtils.lerp(1.15f, 0.65f, p);   // it speeds up as it cracks
                }
                if (stateTime >= ATTACK_TIME) { startShatter(); }
                break;
            case SHATTERING:
                for (Shard s : shards) {
                    if (s == null) continue;
                    s.x += s.vx * dt;
                    s.y += s.vy * dt;
                    s.vy += 120f * dt;     // shards fall (y grows downward)
                    s.rot += s.spin * dt;
                }
                if (!burstDone && stateTime >= BURST_AT) { burstDone = true; burstPending = true; }
                if (stateTime >= SHATTER_TIME) state = State.GONE;
                break;
            default:
                break;
        }
    }

    private void startShatter() {
        state = State.SHATTERING;
        stateTime = 0f;
        for (int i = 0; i < shards.length; i++) {
            Shard s = new Shard();
            float a = rng.nextFloat() * MathUtils.PI2;
            float sp = 70f + rng.nextFloat() * 130f;
            s.x = homeX;
            s.y = homeY - HOVER_HEIGHT;
            s.vx = (float) Math.cos(a) * sp;
            s.vy = (float) Math.sin(a) * sp - 40f;
            s.rot = rng.nextFloat() * MathUtils.PI2;
            s.spin = (rng.nextFloat() - 0.5f) * 14f;
            s.size = 5f + rng.nextFloat() * 6f;
            shards[i] = s;
        }
    }

    /** Draws the orb. The caller enables blending; this begins and ends the ShapeRenderer itself. */
    public void render(ShapeRenderer shape, float worldHeight) {
        if (state == State.GONE) return;
        float bob = (float) Math.sin(time * 2.2f) * 4f;
        float cx = homeX;
        float cy = worldHeight - homeY + HOVER_HEIGHT + bob;   // world y goes up

        shape.begin(ShapeRenderer.ShapeType.Filled);
        if (state == State.SHATTERING) {
            float k = stateTime / SHATTER_TIME;
            for (Shard s : shards) {
                if (s == null) continue;
                float sx = s.x, sy = worldHeight - s.y;
                float a = Math.max(0f, 1f - k);
                shape.setColor(0.35f, 0.10f, 0.55f, a);
                float c = (float) Math.cos(s.rot), n = (float) Math.sin(s.rot);
                shape.triangle(sx + c * s.size, sy + n * s.size,
                    sx - n * s.size * 0.7f, sy + c * s.size * 0.7f,
                    sx + n * s.size * 0.7f, sy - c * s.size * 0.7f);
            }
            // expanding shock ring
            shape.setColor(0.75f, 0.45f, 1f, Math.max(0f, 0.5f * (1f - k)));
            shape.circle(cx, cy, RADIUS + k * 90f, 40);
            shape.end();
            return;
        }

        float grow = state == State.APPEARING ? easeOut(Math.min(1f, stateTime / APPEAR_TIME)) : 1f;
        float r = RADIUS * grow;
        float crack = state == State.ATTACKING ? Math.min(1f, stateTime / ATTACK_TIME) : 0f;

        // dark aura
        for (int i = 4; i >= 1; i--) {
            float pulse = 0.85f + 0.15f * (float) Math.sin(time * 4f + i);
            shape.setColor(0.30f, 0.05f, 0.45f, 0.08f * grow);
            shape.circle(cx, cy, r * (1f + i * 0.28f) * pulse, 36);
        }
        // charge-up ring before each shot
        if (state == State.ATTACKING && fireTimer < CHARGE_TIME) {
            float c = 1f - fireTimer / CHARGE_TIME;
            shape.setColor(0.85f, 0.4f, 1f, 0.25f + 0.35f * c);
            shape.circle(cx, cy, r * (2.2f - 1.0f * c), 36);
        }
        // body
        shape.setColor(0.45f, 0.12f, 0.70f, 0.95f * grow);
        shape.circle(cx, cy, r + 2.5f, 36);
        shape.setColor(0.02f, 0.0f, 0.05f, 1f * grow);
        shape.circle(cx, cy, r, 36);
        shape.setColor(0.15f, 0.04f, 0.25f, 0.9f * grow);
        shape.circle(cx - r * 0.3f, cy + r * 0.3f, r * 0.45f, 24);     // dull highlight
        // cracks: more of them the longer the orb has been attacking
        int cracks = (int) (crack * 7f);
        for (int i = 0; i < cracks; i++) {
            float a = i * 0.9f + 0.4f;
            float len = r * (0.55f + 0.45f * ((i * 37 % 10) / 10f));
            shape.setColor(0.9f, 0.6f, 1f, 0.9f);
            shape.rectLine(cx, cy, cx + (float) Math.cos(a) * len, cy + (float) Math.sin(a) * len, 1.6f);
        }
        // orbiting sparks
        for (int i = 0; i < 6; i++) {
            float a = time * 2.4f + i * (MathUtils.PI2 / 6f);
            float rr = r * 1.7f;
            shape.setColor(0.7f, 0.4f, 1f, 0.8f * grow);
            shape.circle(cx + (float) Math.cos(a) * rr, cy + (float) Math.sin(a) * rr * 0.55f, 1.8f, 8);
        }
        shape.end();
    }

    private static float easeOut(float t) {
        return 1f - (1f - t) * (1f - t);
    }
}
