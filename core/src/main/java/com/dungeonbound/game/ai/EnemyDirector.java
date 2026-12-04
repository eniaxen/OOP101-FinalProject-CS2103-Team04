package com.dungeonbound.game.ai;

import com.dungeonbound.game.audio.AudioManager;
import com.dungeonbound.game.entities.Enemy;
import com.dungeonbound.game.story.StoryDirector;
import com.dungeonbound.game.world.StageConfig;

import java.util.List;
import java.util.Random;

/**
 * Enemy movement, collision separation, and roamer AI.
 * Extracted from GameScreen so the screen mostly orchestrates.
 */
public class EnemyDirector {

    public interface Host {
        int TILE = 16;
        float PLAYER_BODY_R = 9.0f;
        float SMALL_BODY_R = 12.0f;
        float GUIDE_BODY_R = 11.0f;
        float ENEMY_WALL_R = 5.5f;

        float playerX();
        float playerY();
        void setPlayerX(float x);
        void setPlayerY(float y);
        boolean canStand(float x, float y);
        boolean canStand(float x, float y, float r);
        boolean isWalkablePoint(float x, float y);
        int[] nearestWalkable(int tx, int ty, float radius);
        float[] randomPointInArea(int room);
        int roomOf(Enemy e);
        boolean isPlayerNearArea(int room, float marginPx);
        void hurtPlayer(Enemy e);
        List<Enemy> enemies();
        StoryDirector story();
        Random random();
    }

    private final Host host;

    public EnemyDirector(Host host) {
        this.host = host;
    }

    public float enemyBodyRadius(Enemy e) {
        // Bosses are drawn much larger than their feet; use a bigger fraction of size so the player can't walk through the sprite.
        return e.boss ? Math.min(38f, Math.max(16f, e.size * 0.32f)) : Host.SMALL_BODY_R;
    }

    public float enemyWallRadius(Enemy e) {
        return e.boss ? 7f : Host.ENEMY_WALL_R;
    }

    public boolean canPlayerStandAt(float x, float y) {
        if (!host.canStand(x, y)) return false;
        // Hard body collision: never allow the player center inside another actor's body.
        if (host.story() != null && host.story().isGuideSolid() && !host.story().isGuideWalking()) {
            float minD = Host.PLAYER_BODY_R + Host.GUIDE_BODY_R;
            float dx = x - host.story().getGuideX();
            float dy = y - host.story().getGuideY();
            if (dx * dx + dy * dy < minD * minD) return false;
        }
        for (Enemy e : host.enemies()) {
            if (e.dead || e.dying || e.isAppearing()) continue;
            // A one-tile bridge (Tikbalang–Kapre) cannot fit two bodies. Let the player through.
            if (sharesNarrowPassage(x, y, e.x, e.y)) continue;
            float minD = Host.PLAYER_BODY_R + enemyBodyRadius(e);
            float dx = x - e.x;
            float dy = y - e.y;
            if (dx * dx + dy * dy < minD * minD) return false;
        }
        return true;
    }

    /** True on a one-tile corridor or bridge: open along one axis, walls on both sides of the other. */
    public boolean isNarrow(float x, float y) {
        boolean left = host.canStand(x - 11f, y);
        boolean right = host.canStand(x + 11f, y);
        boolean up = host.canStand(x, y - 11f);
        boolean down = host.canStand(x, y + 11f);
        boolean horiz = (left || right) && !up && !down;
        boolean vert = (up || down) && !left && !right;
        return horiz || vert;
    }

    /** The player is trying to use a bridge that an enemy is standing on or guarding. */
    public boolean sharesNarrowPassage(float x, float y, float ex, float ey) {
        if (isNarrow(x, y) || isNarrow(ex, ey)) return true;
        return isNarrow((x + ex) * 0.5f, (y + ey) * 0.5f);
    }

    /** Boss / stationed enemy walks back to its spawn so it does not camp the bridge. */
    public void walkHome(Enemy e, float enemySpeed) {
        float dx = e.homeX - e.x;
        float dy = e.homeY - e.y;
        float d = (float) Math.hypot(dx, dy);
        if (d <= 14f) {
            e.alerted = false;
            e.x = e.homeX;
            e.y = e.homeY;
            e.action = "walk";
            return;
        }
        e.action = "walk";
        e.facingLeft = e.homeX < e.x;
        float step = enemySpeed * e.speed;
        float vx = dx / d;
        float vy = dy / d;
        float wallR = enemyWallRadius(e);
        float nx = e.x + vx * step;
        float ny = e.y + vy * step;
        if (host.canStand(nx, ny, wallR)) {
            e.x = nx;
            e.y = ny;
        } else if (host.canStand(nx, e.y, wallR)) {
            e.x = nx;
        } else if (host.canStand(e.x, ny, wallR)) {
            e.y = ny;
        }
    }

    /** Slow idle wander for bosses while they have not noticed the player yet. */
    public void updateBossIdleRoam(Enemy e, float stepSpeed, float dt) {
        e.action = "walk";
        if (e.roamWait > 0f) {
            e.roamWait -= dt;
            e.facingLeft = e.roamTx < e.x;
            return;
        }
        float dx = e.roamTx - e.x;
        float dy = e.roamTy - e.y;
        float d = (float) Math.hypot(dx, dy);
        if (d <= 10f) {
            e.roamWait = 0.7f + host.random().nextFloat() * 1.2f;
            // Stay inside the boss's own patch of floor — do not wander into the next room.
            float radius = 18f + host.random().nextFloat() * 22f;
            float angle = host.random().nextFloat() * (float) (Math.PI * 2);
            float tx = e.homeX + (float) Math.cos(angle) * radius;
            float ty = e.homeY + (float) Math.sin(angle) * radius;
            float maxR = 46f;
            if (Math.hypot(tx - e.homeX, ty - e.homeY) <= maxR && host.canStand(tx, ty, 4.5f)) {
                e.roamTx = tx;
                e.roamTy = ty;
            } else {
                e.roamTx = e.homeX;
                e.roamTy = e.homeY;
            }
            return;
        }
        // Leash: if a step would leave the home patch, walk back instead of into a wall or the player room.
        if (Math.hypot(e.x - e.homeX, e.y - e.homeY) > 52f) {
            e.roamTx = e.homeX;
            e.roamTy = e.homeY;
        }
        e.facingLeft = e.roamTx < e.x;
        float vx = dx / d;
        float vy = dy / d;
        float wallR = enemyWallRadius(e);
        float nx = e.x + vx * stepSpeed * e.speed;
        float ny = e.y + vy * stepSpeed * e.speed;
        if (host.canStand(nx, ny, wallR)) {
            e.x = nx;
            e.y = ny;
        } else if (host.canStand(nx, e.y, wallR)) {
            e.x = nx;
        } else if (host.canStand(e.x, ny, wallR)) {
            e.y = ny;
        } else {
            e.roamWait = 0.2f;
            e.roamTx = e.homeX;
            e.roamTy = e.homeY;
        }
    }

    public boolean hasLineOfSight(float x1, float y1, float x2, float y2) {
        float dx = x2 - x1;
        float dy = y2 - y1;
        float dist = (float) Math.hypot(dx, dy);
        int steps = Math.max(1, (int) Math.ceil(dist / 4f));
        for (int i = 1; i < steps; i++) {
            float t = (float) i / steps;
            if (!host.isWalkablePoint(x1 + dx * t, y1 + dy * t)) return false;
        }
        return true;
    }

    /** Separates overlapping Player-NPC, Player-Enemy, and Enemy-Enemy pairs without pushing anyone into walls. */
    public void resolveActorCollisions() {
        // 1. Player <-> Norsh (NPC)
        if (host.story() != null && host.story().isGuideSolid()) {
            float gx = host.story().getGuideX();
            float gy = host.story().getGuideY();
            float dx = host.playerX() - gx;
            float dy = host.playerY() - gy;
            float d = (float) Math.hypot(dx, dy);
            float minD = Host.PLAYER_BODY_R + Host.GUIDE_BODY_R;
            if (d < minD) {
                float ux = d < 0.001f ? 0f : dx / d;
                float uy = d < 0.001f ? 1f : dy / d;
                float push = minD - d;
                float nx = host.playerX() + ux * push;
                float ny = host.playerY() + uy * push;
                if (host.canStand(nx, ny)) {
                    host.setPlayerX(nx);
                    host.setPlayerY(ny);
                } else if (host.canStand(nx, host.playerY())) {
                    host.setPlayerX(nx);
                } else if (host.canStand(host.playerX(), ny)) {
                    host.setPlayerY(ny);
                }
            }
        }

        // 2. Player <-> Enemies (push both out so neither tunnels through the other)
        for (Enemy e : host.enemies()) {
            if (e.dead || e.dying || e.isAppearing()) continue;
            if (sharesNarrowPassage(host.playerX(), host.playerY(), e.x, e.y)) continue;
            float dx = host.playerX() - e.x;
            float dy = host.playerY() - e.y;
            float d = (float) Math.hypot(dx, dy);
            float minD = Host.PLAYER_BODY_R + enemyBodyRadius(e);
            if (d < minD) {
                float ux = d < 0.001f ? 1f : dx / d;
                float uy = d < 0.001f ? 0f : dy / d;
                float overlap = minD - d + 0.5f; // small extra so they don't stick
                float pShift = overlap * 0.5f;
                float eShift = overlap * 0.5f;
                float wallR = enemyWallRadius(e);

                float enx = e.x - ux * eShift;
                float eny = e.y - uy * eShift;
                if (host.canStand(enx, eny, wallR)) {
                    e.x = enx;
                    e.y = eny;
                } else {
                    pShift = overlap; // enemy can't move, push player fully out
                }

                float pnx = host.playerX() + ux * pShift;
                float pny = host.playerY() + uy * pShift;
                if (host.canStand(pnx, pny)) {
                    host.setPlayerX(pnx);
                    host.setPlayerY(pny);
                } else if (host.canStand(pnx, host.playerY())) {
                    host.setPlayerX(pnx);
                } else if (host.canStand(host.playerX(), pny)) {
                    host.setPlayerY(pny);
                }
            }
        }

        // 3. Enemy <-> Enemy
        for (int i = 0; i < host.enemies().size(); i++) {
            Enemy a = host.enemies().get(i);
            if (a.dead || a.dying || a.isAppearing()) continue;
            for (int j = i + 1; j < host.enemies().size(); j++) {
                Enemy b = host.enemies().get(j);
                if (b.dead || b.dying || b.isAppearing()) continue;
                float dx = a.x - b.x;
                float dy = a.y - b.y;
                float d = (float) Math.hypot(dx, dy);
                float minD = enemyBodyRadius(a) + enemyBodyRadius(b);
                if (d < minD) {
                    float ux = d < 0.001f ? ((i % 2 == 0) ? 1f : -1f) : dx / d;
                    float uy = d < 0.001f ? 0f : dy / d;
                    float half = (minD - d) * 0.5f;
                    float rA = enemyWallRadius(a);
                    float rB = enemyWallRadius(b);
                    if (host.canStand(a.x + ux * half, a.y + uy * half, rA)) {
                        a.x += ux * half;
                        a.y += uy * half;
                    }
                    if (host.canStand(b.x - ux * half, b.y - uy * half, rB)) {
                        b.x -= ux * half;
                        b.y -= uy * half;
                    }
                }
            }
        }
    }

    /** An enemy that is close enough hits the player (once per attack cooldown). */

    public void updateRoamer(Enemy e, float dt, double dist) {
        SmallEnemyBrain brain = e.brain;
        int room = host.roomOf(e);
        boolean playerNearRoom = room < 0 || host.isPlayerNearArea(room, 16f);

        if (!playerNearRoom) {
            if (e.alerted) {
                e.alerted = false;
                e.alertTime = 0f;
                e.stuckTime = 0f;
                brain.calm();
            }
        } else if (!e.alerted && dist < StageConfig.ROAM_AGGRO && hasLineOfSight(e.x, e.y, host.playerX(), host.playerY())) {
            e.alerted = true;
            e.alertTime = 0.5f;
            e.stuckTime = 0f;
            AudioManager.getInstance().playEnemyAlert();
        } else if (e.alerted && dist > StageConfig.ROAM_LEASH) {
            e.alerted = false;
            e.alertTime = 0f;
            e.stuckTime = 0f;
            brain.calm();
        }
        e.warn = false;
        float speed = 0.72f * 60f * e.speed;

        if (e.alerted && e.alertTime > 0f) {
            e.alertTime = Math.max(0f, e.alertTime - dt);
            e.action = "walk";
            e.facingLeft = host.playerX() < e.x;
        } else if (e.alerted) {
            e.facingLeft = host.playerX() < e.x;
            if (dist > e.reach) {
                e.action = "walk";
                brain.chase(dt, e.x, e.y, host.playerX(), host.playerY(), (float) dist, speed);
                e.warn = brain.isWindingUp();
                moveRoamer(e, dt);
                if (e.stuckTime > 1.2f && !hasLineOfSight(e.x, e.y, host.playerX(), host.playerY())) {
                    e.alerted = false;
                    e.alertTime = 0f;
                    e.stuckTime = 0f;
                    brain.calm();
                }
            } else {
                e.action = "attack";
                e.stuckTime = 0f;
                host.hurtPlayer(e);
            }
        } else {
            e.action = "walk";
            if (room >= 0 && !brain.isReturning() && !brain.hasWaypoint()) {
                float[] spot = host.randomPointInArea(room);
                brain.setWaypoint(spot[0], spot[1]);
            }
            brain.idle(dt, e.x, e.y, speed);
            moveRoamer(e, dt);
            if (e.stuckTime > 1.0f) {
                brain.blocked();
                e.stuckTime = 0f;
            }
            if (brain.getMoveX() < -0.01f) e.facingLeft = true;
            else if (brain.getMoveX() > 0.01f) e.facingLeft = false;
        }
    }

    /** Moves a roaming creature where its brain wants to go, sliding along walls and respecting player collision. */
    public void moveRoamer(Enemy e, float dt) {
        float mx = e.brain.getMoveX();
        float my = e.brain.getMoveY();
        if (mx == 0f && my == 0f) {
            e.stuckTime = 0f;
            return;
        }
        float wallR = enemyWallRadius(e);
        float minPlayerD = Host.PLAYER_BODY_R + enemyBodyRadius(e);
        float ox = e.x;
        float oy = e.y;
        float nx = e.x + mx;
        float ny = e.y + my;

        boolean hitsPlayer = Math.hypot(host.playerX() - nx, host.playerY() - ny) < minPlayerD
            && Math.hypot(host.playerX() - nx, host.playerY() - ny) < Math.hypot(host.playerX() - ox, host.playerY() - oy);

        if (hitsPlayer) {
            if (e.alerted) host.hurtPlayer(e);
            e.brain.blocked();
            e.stuckTime = 0f;
            return;
        }

        if (host.canStand(nx, ny, wallR)) {
            e.x = nx;
            e.y = ny;
        } else if (host.canStand(nx, e.y, wallR)) {
            e.x = nx;
        } else if (host.canStand(e.x, ny, wallR)) {
            e.y = ny;
        }

        double intended = Math.hypot(mx, my);
        double actual = Math.hypot(e.x - ox, e.y - oy);
        if (intended > 0.01 && actual < intended * 0.25) {
            e.brain.blocked();
            e.stuckTime += dt;
        } else {
            e.stuckTime = 0f;
        }

        if (!host.canStand(e.x, e.y, wallR)) {
            int[] safe = host.nearestWalkable((int) (e.x / Host.TILE), (int) (e.y / Host.TILE), wallR);
            e.x = safe[0] * Host.TILE + 8f;
            e.y = safe[1] * Host.TILE + 8f;
        }
    }


}
