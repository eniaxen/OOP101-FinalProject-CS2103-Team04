package com.dungeonbound.game.entities;

import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.dungeonbound.game.ai.SmallEnemyBrain;

/**
 * Runtime enemy instance (boss or small). Holds combat, animation, and AI state.
 * Spawn / update / draw orchestration still lives in GameScreen.
 */
public class Enemy implements RenderableActor {
    public final String type;
    public float x, y, hp, maxHp;
    public float animTime = 0f;
    public float attackCooldown = 0f;
    public float hitFlash = 0f;
    public boolean dying = false;
    public boolean dead = false;
    public float deathTime = 0f;
    public boolean facingLeft = true;
    public TextureRegion[] walkR, walkL, attackR, attackL, die;
    public String action = "walk";
    public boolean alerted = false;
    public float alertTime = 0f;
    public boolean boss = false;
    public String name = "";
    public float size = 48f;
    public float damage = 9f;
    public float speed = 1f;
    public float reach = 34f;
    public float appear = 0f;
    public float appearTime = 0f;
    public float homeX, homeY;
    public SmallEnemyBrain brain;
    public boolean warn = false;

    // Final boss (Argon)
    public boolean finalBoss = false;
    public int dir = 1;
    public boolean downed = false;
    public boolean enraged = false;
    public float specialTimer = 2.5f;
    public float castTime = 0f;
    public int volleyCount = 0;
    public boolean vanishing = false;
    public float vanish = 0f;
    public float stuckTime = 0f;
    public float roamTx;
    public float roamTy;
    public float roamWait = 0f;

    public Enemy(String type, float x, float y) {
        this.type = type;
        this.x = x;
        this.y = y;
        this.homeX = x;
        this.homeY = y;
        this.roamTx = x;
        this.roamTy = y;
        this.maxHp = this.hp = 85f;
    }

    /** True while fading in — cannot deal or take damage yet. */
    public boolean isAppearing() {
        return appear < appearTime;
    }

    /**
     * Applies one hit. Returns true only on the blow that starts the death animation.
     * Argon is untouchable until the intro speech ends.
     */
    public boolean takeDamage(float dmg) {
        if (dead || dying || isAppearing() || (finalBoss && !alerted)) return false;
        hp = Math.max(0f, hp - dmg);
        hitFlash = 7f / 60f;
        if (hp <= 0f) {
            dying = true;
            deathTime = 0f;
            action = "die";
            return true;
        }
        return false;
    }

    @Override
    public float getSortY() {
        return y;
    }

    @Override
    public void render(SpriteBatch batch) {
        // Drawn by GameScreen helpers (needs atlas / Argon sprites).
    }
}
