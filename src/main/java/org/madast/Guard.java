package org.madast;

import java.awt.*;
import java.awt.geom.Path2D;
import java.awt.geom.Point2D;
import java.util.ArrayDeque;
import java.util.List;
import java.util.Queue;

/**
 * Strażnik patrolujący pokój: stożek widzenia (raycasting), reakcja na kamyk ('?'),
 * tryb bojowy MGS ALERT ('!') ze strzelaniem i omijaniem przeszkód algorytmem BFS.
 */
public class Guard {

    public static final int MAX_HP = 100;
    private static final int VISION_RANGE = 220, BULLET_DAMAGE = 20;
    private static final double VISION_ANGLE = 60.0, SHOOT_RANGE = 340.0, SHOOT_COOLDOWN = 1.15;
    private static final double PATROL_SPEED = 1.5, CHASE_SPEED = 2.0, ROTATION_SPEED = 3.0;
    private static final double HEARING_RANGE = 260.0, INVESTIGATE_DURATION = 3.0, FRAME_DURATION = 0.16;

    private double x, y, visionDirection, lastKnownX, lastKnownY, investigateAngle, searchBaseAngle;
    private final int size = 32;
    private final double startX, startY, endX, endY, forwardAngle, backwardAngle;
    private final boolean reinforcement;

    private int hp = MAX_HP, frameIndex;
    private boolean movingToEnd = true, turning, combatAlert, searchingAtSpot;
    private double hitFlashTimer, animTimer, investigateTimer, shootTimer = 0.55, searchTime;

    public Guard(int startX, int startY, int endX, int endY) {
        this(startX, startY, endX, endY, false);
    }

    public Guard(int startX, int startY, int endX, int endY, boolean reinforcement) {
        this.startX = this.x = startX;
        this.startY = this.y = startY;
        this.endX = endX;
        this.endY = endY;
        this.reinforcement = reinforcement;
        this.forwardAngle = normalizeAngle(Math.toDegrees(Math.atan2(endY - startY, endX - startX)));
        this.backwardAngle = normalizeAngle(forwardAngle + 180.0);
        this.visionDirection = forwardAngle;
        this.lastKnownX = startX + size / 2.0;
        this.lastKnownY = startY + size / 2.0;
    }

    private static double normalizeAngle(double a) {
        while (a > 180.0) a -= 360.0;
        while (a <= -180.0) a += 360.0;
        return a;
    }

    public void hearSound(double sx, double sy) {
        if (combatAlert || !isAlive() || Math.hypot(sx - getCenterX(), sy - getCenterY()) > HEARING_RANGE) return;
        investigateAngle = normalizeAngle(Math.toDegrees(Math.atan2(sy - getCenterY(), sx - getCenterX())));
        investigateTimer = INVESTIGATE_DURATION;
    }

    public void enterCombatAlert(double tx, double ty) {
        if (!combatAlert) {
            combatAlert = true;
            shootTimer = 0.45;
        }
        investigateTimer = 0.0;
        updateLastKnownPosition(tx, ty);
    }

    public void updateLastKnownPosition(double tx, double ty) {
        if (Math.hypot(tx - lastKnownX, ty - lastKnownY) > 12.0) {
            searchingAtSpot = false;
            searchTime = 0.0;
        }
        lastKnownX = tx;
        lastKnownY = ty;
    }

    public void exitCombatAlert() {
        combatAlert = searchingAtSpot = false;
        searchTime = 0.0;
        turning = true;
    }

    public void takeDamage(int amount) {
        hp = Math.max(0, hp - amount);
        hitFlashTimer = 0.20;
    }

    public boolean isAlive() { return hp > 0; }
    public boolean isReinforcement() { return reinforcement; }

    public void update(double step, Player player, int[][] map, int tileSize, List<Bullet> bullets, SoundManager sound) {
        double dt = step / 60.0;
        if (hitFlashTimer > 0.0) hitFlashTimer = Math.max(0.0, hitFlashTimer - dt);

        // 1. Tryb bojowy ALERT: namierzanie, strzał i pościg ścieżką BFS
        if (combatAlert) {
            if (shootTimer > 0.0) shootTimer = Math.max(0.0, shootTimer - dt);
            double gx = getCenterX(), gy = getCenterY(), px = player.getCenterX(), py = player.getCenterY();
            double dist = Math.hypot(px - gx, py - gy);

            if (dist <= SHOOT_RANGE && hasLineOfSight(gx, gy, px, py, map, tileSize)) {
                lastKnownX = px; lastKnownY = py;
                searchingAtSpot = false; searchTime = 0.0;
                double aim = normalizeAngle(Math.toDegrees(Math.atan2(py - gy, px - gx)));
                rotateToward(aim, ROTATION_SPEED * 2.5 * step);
                if (dist > 145.0) moveToward(px - size / 2.0, py - size / 2.0, CHASE_SPEED * 0.75 * step, dt, map, tileSize);
                else resetWalkAnim();

                if (shootTimer <= 0.0 && Math.abs(normalizeAngle(aim - visionDirection)) < 25.0) {
                    bullets.add(new Bullet(gx, gy, px, py, false, BULLET_DAMAGE));
                    sound.playGunshot();
                    shootTimer = SHOOT_COOLDOWN;
                }
            } else if (Math.hypot(lastKnownX - gx, lastKnownY - gy) > 14.0 && !searchingAtSpot) {
                Point2D.Double wp = findNextWaypoint(lastKnownX, lastKnownY, map, tileSize);
                double tx = wp.x - size / 2.0, ty = wp.y - size / 2.0;
                if (Math.hypot(tx - x, ty - y) > 2.0) {
                    rotateToward(normalizeAngle(Math.toDegrees(Math.atan2(ty - y, tx - x))), ROTATION_SPEED * 2.2 * step);
                    moveToward(tx, ty, CHASE_SPEED * step, dt, map, tileSize);
                }
            } else {
                if (!searchingAtSpot) { searchingAtSpot = true; searchBaseAngle = visionDirection; searchTime = 0.0; }
                resetWalkAnim();
                searchTime += dt;
                rotateToward(normalizeAngle(searchBaseAngle + Math.sin(searchTime * 2.2) * 55.0), ROTATION_SPEED * 1.4 * step);
            }
            return;
        }

        // 2. Badanie dźwięku kamyka ('?')
        if (investigateTimer > 0.0) {
            investigateTimer = Math.max(0.0, investigateTimer - dt);
            resetWalkAnim();
            rotateToward(investigateAngle, ROTATION_SPEED * 1.5 * step);
            if (investigateTimer == 0.0) turning = true;
            return;
        }

        // 3. Obrót na końcu trasy patrolu
        if (turning) {
            resetWalkAnim();
            if (rotateToward(movingToEnd ? forwardAngle : backwardAngle, ROTATION_SPEED * step)) turning = false;
            return;
        }

        // 4. Normalny patrol A -> B (z powrotem przez BFS, gdy dzieli go przeszkoda)
        double tx = movingToEnd ? endX : startX, ty = movingToEnd ? endY : startY;
        double moveStep = PATROL_SPEED * step;
        if (Math.hypot(tx - x, ty - y) <= moveStep) {
            x = tx; y = ty;
            movingToEnd = !movingToEnd;
            turning = true;
        } else {
            double mx = tx, my = ty;
            if (!hasLineOfSight(getCenterX(), getCenterY(), tx + size / 2.0, ty + size / 2.0, map, tileSize)) {
                Point2D.Double wp = findNextWaypoint(tx + size / 2.0, ty + size / 2.0, map, tileSize);
                mx = wp.x - size / 2.0; my = wp.y - size / 2.0;
            }
            rotateToward(normalizeAngle(Math.toDegrees(Math.atan2(my - y, mx - x))), ROTATION_SPEED * 1.5 * step);
            moveToward(mx, my, moveStep, dt, map, tileSize);
        }
    }

    private void resetWalkAnim() {
        frameIndex = 0;
        animTimer = 0.0;
    }

    // Najkrótsza ścieżka między kafelkami omijająca przeszkody (BFS)
    private Point2D.Double findNextWaypoint(double targetX, double targetY, int[][] map, int tileSize) {
        int rows = map.length, cols = map[0].length;
        int sc = Math.max(0, Math.min(cols - 1, (int) Math.floor(getCenterX() / tileSize)));
        int sr = Math.max(0, Math.min(rows - 1, (int) Math.floor(getCenterY() / tileSize)));
        int gc = Math.max(0, Math.min(cols - 1, (int) Math.floor(targetX / tileSize)));
        int gr = Math.max(0, Math.min(rows - 1, (int) Math.floor(targetY / tileSize)));
        if (sr == gr && sc == gc) return new Point2D.Double(targetX, targetY);

        boolean[][] vis = new boolean[rows][cols];
        int[][] pr = new int[rows][cols], pc = new int[rows][cols];
        Queue<int[]> q = new ArrayDeque<>();
        q.add(new int[]{sr, sc});
        vis[sr][sc] = true;
        int[][] dirs = {{-1, 0}, {1, 0}, {0, -1}, {0, 1}};
        boolean found = false;

        while (!q.isEmpty()) {
            int[] cur = q.poll();
            if (cur[0] == gr && cur[1] == gc) { found = true; break; }
            for (int[] d : dirs) {
                int nr = cur[0] + d[0], nc = cur[1] + d[1];
                if (nr >= 0 && nr < rows && nc >= 0 && nc < cols && !vis[nr][nc] && !GamePanel.isSolidTile(map[nr][nc])) {
                    vis[nr][nc] = true;
                    pr[nr][nc] = cur[0]; pc[nr][nc] = cur[1];
                    q.add(new int[]{nr, nc});
                }
            }
        }
        if (!found) return new Point2D.Double(targetX, targetY);

        int r = gr, c = gc;
        while (pr[r][c] != sr || pc[r][c] != sc) {
            int prevR = pr[r][c];
            c = pc[r][c];
            r = prevR;
        }
        return new Point2D.Double(c * tileSize + tileSize / 2.0, r * tileSize + tileSize / 2.0);
    }

    private boolean rotateToward(double targetAngle, double maxDelta) {
        double diff = normalizeAngle(targetAngle - visionDirection);
        if (Math.abs(diff) <= maxDelta) { visionDirection = targetAngle; return true; }
        visionDirection = normalizeAngle(visionDirection + Math.signum(diff) * maxDelta);
        return false;
    }

    private void moveToward(double tx, double ty, double moveStep, double dt, int[][] map, int tileSize) {
        double dx = tx - x, dy = ty - y, dist = Math.hypot(dx, dy);
        if (dist < 0.001) { resetWalkAnim(); return; }
        double sx = (dx / dist) * Math.min(moveStep, dist), sy = (dy / dist) * Math.min(moveStep, dist);
        boolean moved = false;
        if (canMoveTo(x + sx, y, map, tileSize)) { x += sx; moved = true; }
        if (canMoveTo(x, y + sy, map, tileSize)) { y += sy; moved = true; }
        if (moved) {
            animTimer += dt;
            if (animTimer >= FRAME_DURATION) {
                animTimer -= FRAME_DURATION;
                frameIndex = (frameIndex + 1) % SpriteManager.WALK_FRAME_COUNT;
            }
        } else {
            resetWalkAnim();
        }
    }

    private boolean canMoveTo(double nx, double ny, int[][] map, int tileSize) {
        int ix = (int) Math.floor(nx), iy = (int) Math.floor(ny);
        int l = ix / tileSize, r = (ix + size - 1) / tileSize, t = iy / tileSize, b = (iy + size - 1) / tileSize;
        if (t < 0 || b >= map.length || l < 0 || r >= map[0].length) return false;
        return !GamePanel.isSolidTile(map[t][l]) && !GamePanel.isSolidTile(map[t][r])
                && !GamePanel.isSolidTile(map[b][l]) && !GamePanel.isSolidTile(map[b][r]);
    }

    private Direction getFacingDirection() {
        if (visionDirection >= -45.0 && visionDirection < 45.0) return Direction.RIGHT;
        if (visionDirection >= 45.0 && visionDirection < 135.0) return Direction.DOWN;
        if (visionDirection >= -135.0 && visionDirection < -45.0) return Direction.UP;
        return Direction.LEFT;
    }

    public boolean canSeePlayer(Player player, int[][] map, int tileSize) {
        double gx = getCenterX(), gy = getCenterY(), px = player.getCenterX(), py = player.getCenterY();
        double dx = px - gx, dy = py - gy, dist = Math.hypot(dx, dy);
        if (dist > (combatAlert ? SHOOT_RANGE : VISION_RANGE)) return false;
        if (dist == 0) return true;
        double rad = Math.toRadians(visionDirection);
        double dot = (dx * Math.cos(rad) + dy * Math.sin(rad)) / dist;
        double cone = combatAlert ? 120.0 : VISION_ANGLE;
        return dot >= Math.cos(Math.toRadians(cone / 2.0)) && hasLineOfSight(gx, gy, px, py, map, tileSize);
    }

    private boolean hasLineOfSight(double x1, double y1, double x2, double y2, int[][] map, int tileSize) {
        int c0 = Math.max(0, (int) Math.floor(Math.min(x1, x2) / tileSize) - 1);
        int c1 = Math.min(map[0].length - 1, (int) Math.floor(Math.max(x1, x2) / tileSize) + 1);
        int r0 = Math.max(0, (int) Math.floor(Math.min(y1, y2) / tileSize) - 1);
        int r1 = Math.min(map.length - 1, (int) Math.floor(Math.max(y1, y2) / tileSize) + 1);
        for (int r = r0; r <= r1; r++) {
            for (int c = c0; c <= c1; c++) {
                if (GamePanel.isSolidTile(map[r][c])
                        && new Rectangle(c * tileSize, r * tileSize, tileSize, tileSize).intersectsLine(x1, y1, x2, y2)) {
                    return false;
                }
            }
        }
        return true;
    }

    public void drawVision(Graphics2D g2d, int[][] map, int tileSize) {
        double cx = getCenterX(), cy = getCenterY();
        Path2D.Double cone = new Path2D.Double();
        cone.moveTo(cx, cy);
        for (double a = visionDirection - VISION_ANGLE / 2.0; a <= visionDirection + VISION_ANGLE / 2.0 + 0.001; a += 1.0) {
            Point2D.Double ep = castRay(cx, cy, a, map, tileSize);
            cone.lineTo(ep.x, ep.y);
        }
        cone.closePath();
        g2d.setColor(combatAlert ? new Color(255, 50, 30, 80) : new Color(255, 0, 0, 50));
        g2d.fill(cone);
        g2d.setColor(combatAlert ? new Color(255, 80, 40, 175) : new Color(255, 0, 0, 120));
        g2d.draw(cone);
    }

    private Point2D.Double castRay(double sx, double sy, double angle, int[][] map, int tileSize) {
        double dx = Math.cos(Math.toRadians(angle)), dy = Math.sin(Math.toRadians(angle));
        double lx = sx, ly = sy;
        for (double d = 0; d <= VISION_RANGE; d += 2.0) {
            double rx = sx + dx * d, ry = sy + dy * d;
            int col = (int) Math.floor(rx / tileSize), row = (int) Math.floor(ry / tileSize);
            if (row < 0 || row >= map.length || col < 0 || col >= map[0].length || GamePanel.isSolidTile(map[row][col])) {
                return new Point2D.Double(lx, ly);
            }
            lx = rx; ly = ry;
        }
        return new Point2D.Double(sx + dx * VISION_RANGE, sy + dy * VISION_RANGE);
    }

    public void draw(Graphics2D g2d, SpriteManager sprites) {
        int ix = (int) Math.round(x), iy = (int) Math.round(y), drawSize = 40;
        g2d.drawImage(sprites.getGuardFrame(getFacingDirection(), frameIndex),
                ix + (size - drawSize) / 2, iy + (size - drawSize) / 2 - 2, drawSize, drawSize, null);

        if (hitFlashTimer > 0.0) {
            g2d.setColor(new Color(255, 255, 255, 160));
            g2d.fillOval(ix - 2, iy - 2, size + 4, size + 4);
        }

        if (hp < MAX_HP) {
            g2d.setColor(Color.BLACK); g2d.fillRect(ix - 1, iy - 13, 34, 7);
            g2d.setColor(new Color(220, 45, 45)); g2d.fillRect(ix, iy - 12, (int) (32 * (hp / (double) MAX_HP)), 5);
        }

        if (combatAlert) {
            drawAlertMark(g2d);
        } else if (investigateTimer > 0.0) {
            g2d.setFont(new Font("Arial", Font.BOLD, 18));
            g2d.setColor(Color.BLACK); g2d.drawString("?", ix + size / 2 - 4, iy - 10);
            g2d.setColor(Color.YELLOW); g2d.drawString("?", ix + size / 2 - 5, iy - 11);
        }
    }

    public void drawAlertMark(Graphics2D g2d) {
        int cx = (int) Math.round(x + size / 2.0), topY = (int) Math.round(y) - 24;
        g2d.setColor(Color.BLACK); g2d.fillRect(cx - 3, topY - 1, 7, 13); g2d.fillRect(cx - 3, topY + 14, 7, 6);
        g2d.setColor(new Color(255, 45, 45)); g2d.fillRect(cx - 2, topY, 5, 11); g2d.fillRect(cx - 2, topY + 15, 5, 4);
    }

    public boolean checkCollision(Player player) { return getHitbox().intersects(player.getHitbox()); }
    public Rectangle getHitbox() { return new Rectangle((int) Math.round(x), (int) Math.round(y), size, size); }
    public double getCenterX() { return x + size / 2.0; }
    public double getCenterY() { return y + size / 2.0; }
}
