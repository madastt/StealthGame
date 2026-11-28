package org.madast;

import java.awt.*;
import java.awt.geom.Path2D;
import java.awt.geom.Point2D;
import java.awt.image.BufferedImage;
import java.util.ArrayDeque;
import java.util.List;
import java.util.Queue;

public class Guard {

    public static final int MAX_HP = 100;

    private double x;
    private double y;
    private final int size = 32;

    private final double startX;
    private final double startY;
    private final double endX;
    private final double endY;
    private boolean movingToEnd = true;

    private final boolean reinforcement;
    private int hp = MAX_HP;
    private double hitFlashTimer = 0.0;

    // Parametry pola widzenia i strzelania
    private static final int VISION_RANGE = 220;
    private static final double VISION_ANGLE = 60.0;
    private static final double SHOOT_RANGE = 340.0;
    private static final double SHOOT_COOLDOWN = 1.15;
    private static final int BULLET_DAMAGE = 20;

    // Parametry ruchu
    private static final double PATROL_SPEED = 1.5;
    private static final double CHASE_SPEED = 2.0;
    private static final double ROTATION_SPEED = 3.0;

    private final double forwardAngle;
    private final double backwardAngle;
    private double visionDirection;
    private boolean turning = false;

    // Animacja klatek chodu
    private int frameIndex = 0;
    private double animTimer = 0.0;
    private static final double FRAME_DURATION = 0.16;

    // Reakcja na kamyk ('?')
    private double investigateTimer = 0.0;
    private double investigateAngle = 0.0;
    private static final double HEARING_RANGE = 260.0;
    private static final double INVESTIGATE_DURATION = 3.0;

    // Tryb bojowy MGS ALERT ('!') - pościg (BFS) i strzelanie
    private boolean combatAlert = false;
    private double lastKnownX;
    private double lastKnownY;
    private double shootTimer = 0.55;
    private boolean searchingAtSpot = false;
    private double searchBaseAngle = 0.0;
    private double searchTime = 0.0;

    public Guard(int startX, int startY, int endX, int endY) {
        this(startX, startY, endX, endY, false);
    }

    public Guard(int startX, int startY, int endX, int endY, boolean reinforcement) {
        this.startX = startX;
        this.startY = startY;
        this.endX = endX;
        this.endY = endY;
        this.x = startX;
        this.y = startY;
        this.reinforcement = reinforcement;

        this.forwardAngle = normalizeAngle(Math.toDegrees(Math.atan2(endY - startY, endX - startX)));
        this.backwardAngle = normalizeAngle(this.forwardAngle + 180.0);
        this.visionDirection = this.forwardAngle;
        this.lastKnownX = startX + size / 2.0;
        this.lastKnownY = startY + size / 2.0;
    }

    private double normalizeAngle(double angle) {
        while (angle > 180.0) angle -= 360.0;
        while (angle <= -180.0) angle += 360.0;
        return angle;
    }

    /**
     * Ciche odwrócenie uwagi kamykiem (działa tylko gdy strażnik NIE jest w trybie ALERT).
     */
    public boolean hearSound(double soundX, double soundY) {
        if (combatAlert || !isAlive()) {
            return false;
        }
        double guardX = getCenterX();
        double guardY = getCenterY();
        double dist = Math.hypot(soundX - guardX, soundY - guardY);

        if (dist <= HEARING_RANGE) {
            investigateAngle = normalizeAngle(Math.toDegrees(Math.atan2(soundY - guardY, soundX - guardX)));
            investigateTimer = INVESTIGATE_DURATION;
            return true;
        }
        return false;
    }

    public void enterCombatAlert(double targetX, double targetY) {
        if (!this.combatAlert) {
            this.combatAlert = true;
            this.shootTimer = 0.45; // krótkie opóźnienie tylko przy pierwszym wejściu w ALERT
        }
        this.investigateTimer = 0.0;
        updateLastKnownPosition(targetX, targetY);
    }

    public void updateLastKnownPosition(double targetX, double targetY) {
        if (Math.hypot(targetX - this.lastKnownX, targetY - this.lastKnownY) > 12.0) {
            this.searchingAtSpot = false;
            this.searchTime = 0.0;
        }
        this.lastKnownX = targetX;
        this.lastKnownY = targetY;
    }

    public void exitCombatAlert() {
        this.combatAlert = false;
        this.searchingAtSpot = false;
        this.searchTime = 0.0;
        this.turning = true;
    }

    public void takeDamage(int amount) {
        hp = Math.max(0, hp - amount);
        hitFlashTimer = 0.20;
    }

    public boolean isAlive() {
        return hp > 0;
    }

    public boolean isReinforcement() {
        return reinforcement;
    }

    public boolean isCombatAlert() {
        return combatAlert;
    }

    public void update(double step, Player player, int[][] map, int tileSize, List<Bullet> bullets, SoundManager soundManager) {
        double dt = step / 60.0;

        if (hitFlashTimer > 0.0) {
            hitFlashTimer = Math.max(0.0, hitFlashTimer - dt);
        }

        // 1. TRYB ALERT (MGS): namierzanie, pościg i strzelanie do gracza
        if (combatAlert) {
            if (shootTimer > 0.0) {
                shootTimer = Math.max(0.0, shootTimer - dt);
            }

            double gx = getCenterX();
            double gy = getCenterY();
            double px = player.getCenterX();
            double py = player.getCenterY();
            double distToPlayer = Math.hypot(px - gx, py - gy);
            boolean hasDirectLOS = distToPlayer <= SHOOT_RANGE
                    && hasLineOfSight(gx, gy, px, py, map, tileSize);

            if (hasDirectLOS) {
                lastKnownX = px;
                lastKnownY = py;
                searchingAtSpot = false;
                searchTime = 0.0;

                // Szybkie celowanie w stronę gracza
                double aimAngle = normalizeAngle(Math.toDegrees(Math.atan2(py - gy, px - gx)));
                rotateToward(aimAngle, ROTATION_SPEED * 2.5 * step);

                // Powolne podchodzenie jeśli gracz jest daleko, zatrzymanie na dystansie strzału
                if (distToPlayer > 145.0) {
                    moveTowardWithCollision(px - size / 2.0, py - size / 2.0, CHASE_SPEED * 0.75 * step, dt, map, tileSize);
                } else {
                    frameIndex = 0;
                    animTimer = 0.0;
                }

                // Strzał z pistoletu, gdy wycelowany w gracza
                double aimDiff = Math.abs(normalizeAngle(aimAngle - visionDirection));
                if (shootTimer <= 0.0 && aimDiff < 25.0) {
                    bullets.add(new Bullet(gx, gy, px, py, false, BULLET_DAMAGE));
                    soundManager.playGunshot();
                    shootTimer = SHOOT_COOLDOWN;
                }
            } else {
                // Brak bezpośredniej widoczności - bieg ścieżką BFS (omijanie ścian) do ostatniej znanej pozycji
                double distToLastKnown = Math.hypot(lastKnownX - gx, lastKnownY - gy);
                if (distToLastKnown > 14.0 && !searchingAtSpot) {
                    Point2D.Double waypoint = findNextWaypoint(lastKnownX, lastKnownY, map, tileSize);
                    double targetX = waypoint.x - size / 2.0;
                    double targetY = waypoint.y - size / 2.0;
                    double dx = targetX - x;
                    double dy = targetY - y;
                    if (Math.hypot(dx, dy) > 2.0) {
                        double moveAngle = normalizeAngle(Math.toDegrees(Math.atan2(dy, dx)));
                        rotateToward(moveAngle, ROTATION_SPEED * 2.2 * step);
                        moveTowardWithCollision(targetX, targetY, CHASE_SPEED * step, dt, map, tileSize);
                    }
                } else {
                    // Dotarł na miejsce - ostrożne rozglądanie się na boki (±55°), bez kręcenia w kółko
                    if (!searchingAtSpot) {
                        searchingAtSpot = true;
                        searchBaseAngle = visionDirection;
                        searchTime = 0.0;
                    }
                    frameIndex = 0;
                    animTimer = 0.0;
                    searchTime += dt;
                    double lookAngle = normalizeAngle(searchBaseAngle + Math.sin(searchTime * 2.2) * 55.0);
                    rotateToward(lookAngle, ROTATION_SPEED * 1.4 * step);
                }
            }
            return;
        }

        // 2. BADANIE DŹWIĘKU KAMYKA ('?')
        if (investigateTimer > 0.0) {
            investigateTimer -= dt;
            frameIndex = 0;
            animTimer = 0.0;
            rotateToward(investigateAngle, ROTATION_SPEED * 1.5 * step);

            if (investigateTimer <= 0.0) {
                investigateTimer = 0.0;
                turning = true;
            }
            return;
        }

        // 3. OBRÓT PRZY NAWROCIE PATROLU
        if (turning) {
            frameIndex = 0;
            animTimer = 0.0;
            double targetAngle = movingToEnd ? forwardAngle : backwardAngle;
            if (rotateToward(targetAngle, ROTATION_SPEED * step)) {
                turning = false;
            }
            return;
        }

        // 4. NORMALNY PATROL A -> B (z powrotem przez BFS, jeśli po alercie dzieli go ściana)
        double targetX = movingToEnd ? endX : startX;
        double targetY = movingToEnd ? endY : startY;
        double dx = targetX - x;
        double dy = targetY - y;
        double dist = Math.hypot(dx, dy);
        double moveStep = PATROL_SPEED * step;

        if (dist <= moveStep) {
            x = targetX;
            y = targetY;
            movingToEnd = !movingToEnd;
            turning = true;
        } else {
            double moveTargetX = targetX;
            double moveTargetY = targetY;
            if (!hasLineOfSight(getCenterX(), getCenterY(), targetX + size / 2.0, targetY + size / 2.0, map, tileSize)) {
                Point2D.Double wp = findNextWaypoint(targetX + size / 2.0, targetY + size / 2.0, map, tileSize);
                moveTargetX = wp.x - size / 2.0;
                moveTargetY = wp.y - size / 2.0;
            }
            double moveAngle = normalizeAngle(Math.toDegrees(Math.atan2(moveTargetY - y, moveTargetX - x)));
            rotateToward(moveAngle, ROTATION_SPEED * 1.5 * step);
            moveTowardWithCollision(moveTargetX, moveTargetY, moveStep, dt, map, tileSize);
        }
    }

    /**
     * Wyznacza kolejny punkt (kafelek) najkrótszej ścieżki do celu omijając ściany (algorytm BFS).
     */
    private Point2D.Double findNextWaypoint(double targetX, double targetY, int[][] map, int tileSize) {
        int rows = map.length;
        int cols = map[0].length;

        int startCol = Math.max(0, Math.min(cols - 1, (int) Math.floor(getCenterX() / tileSize)));
        int startRow = Math.max(0, Math.min(rows - 1, (int) Math.floor(getCenterY() / tileSize)));
        int goalCol = Math.max(0, Math.min(cols - 1, (int) Math.floor(targetX / tileSize)));
        int goalRow = Math.max(0, Math.min(rows - 1, (int) Math.floor(targetY / tileSize)));

        if (startRow == goalRow && startCol == goalCol) {
            return new Point2D.Double(targetX, targetY);
        }

        boolean[][] visited = new boolean[rows][cols];
        int[][] parentRow = new int[rows][cols];
        int[][] parentCol = new int[rows][cols];
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                parentRow[r][c] = -1;
                parentCol[r][c] = -1;
            }
        }

        Queue<int[]> queue = new ArrayDeque<>();
        queue.add(new int[]{startRow, startCol});
        visited[startRow][startCol] = true;

        int[][] dirs = {{-1, 0}, {1, 0}, {0, -1}, {0, 1}};
        boolean found = false;

        while (!queue.isEmpty()) {
            int[] cur = queue.poll();
            int r = cur[0];
            int c = cur[1];
            if (r == goalRow && c == goalCol) {
                found = true;
                break;
            }
            for (int[] d : dirs) {
                int nr = r + d[0];
                int nc = c + d[1];
                if (nr >= 0 && nr < rows && nc >= 0 && nc < cols
                        && !visited[nr][nc] && !GamePanel.isSolidTile(map[nr][nc])) {
                    visited[nr][nc] = true;
                    parentRow[nr][nc] = r;
                    parentCol[nr][nc] = c;
                    queue.add(new int[]{nr, nc});
                }
            }
        }

        if (!found) {
            return new Point2D.Double(targetX, targetY);
        }

        int curR = goalRow;
        int curC = goalCol;
        while (parentRow[curR][curC] != startRow || parentCol[curR][curC] != startCol) {
            int pr = parentRow[curR][curC];
            int pc = parentCol[curR][curC];
            if (pr == -1) break;
            curR = pr;
            curC = pc;
        }

        return new Point2D.Double(
                curC * tileSize + tileSize / 2.0,
                curR * tileSize + tileSize / 2.0
        );
    }

    private boolean rotateToward(double targetAngle, double maxDelta) {
        double diff = normalizeAngle(targetAngle - visionDirection);
        if (Math.abs(diff) <= maxDelta) {
            visionDirection = targetAngle;
            return true;
        }
        visionDirection = normalizeAngle(visionDirection + Math.signum(diff) * maxDelta);
        return false;
    }

    private void moveTowardWithCollision(double targetX, double targetY, double moveStep, double dt, int[][] map, int tileSize) {
        double dx = targetX - x;
        double dy = targetY - y;
        double dist = Math.hypot(dx, dy);
        if (dist < 0.001) {
            frameIndex = 0;
            return;
        }
        double stepX = (dx / dist) * Math.min(moveStep, dist);
        double stepY = (dy / dist) * Math.min(moveStep, dist);

        boolean moved = false;
        if (canGuardMoveTo(x + stepX, y, map, tileSize)) {
            x += stepX;
            moved = true;
        }
        if (canGuardMoveTo(x, y + stepY, map, tileSize)) {
            y += stepY;
            moved = true;
        }

        if (moved) {
            animTimer += dt;
            if (animTimer >= FRAME_DURATION) {
                animTimer -= FRAME_DURATION;
                frameIndex = (frameIndex + 1) % SpriteManager.WALK_FRAME_COUNT;
            }
        } else {
            frameIndex = 0;
            animTimer = 0.0;
        }
    }

    private boolean canGuardMoveTo(double nx, double ny, int[][] map, int tileSize) {
        int ix = (int) Math.floor(nx);
        int iy = (int) Math.floor(ny);
        int leftCol = ix / tileSize;
        int rightCol = (ix + size - 1) / tileSize;
        int topRow = iy / tileSize;
        int bottomRow = (iy + size - 1) / tileSize;

        if (topRow < 0 || bottomRow >= map.length || leftCol < 0 || rightCol >= map[0].length) {
            return false;
        }
        return !GamePanel.isSolidTile(map[topRow][leftCol]) &&
                !GamePanel.isSolidTile(map[topRow][rightCol]) &&
                !GamePanel.isSolidTile(map[bottomRow][leftCol]) &&
                !GamePanel.isSolidTile(map[bottomRow][rightCol]);
    }

    private Direction getFacingDirection() {
        if (visionDirection >= -45.0 && visionDirection < 45.0) {
            return Direction.RIGHT;
        } else if (visionDirection >= 45.0 && visionDirection < 135.0) {
            return Direction.DOWN;
        } else if (visionDirection >= -135.0 && visionDirection < -45.0) {
            return Direction.UP;
        } else {
            return Direction.LEFT;
        }
    }

    public boolean canSeePlayer(Player player, int[][] map, int tileSize) {
        double guardX = getCenterX();
        double guardY = getCenterY();
        double playerX = player.getCenterX();
        double playerY = player.getCenterY();

        double dx = playerX - guardX;
        double dy = playerY - guardY;
        double distance = Math.hypot(dx, dy);

        double range = combatAlert ? SHOOT_RANGE : VISION_RANGE;
        if (distance > range) return false;
        if (distance == 0) return true;

        // W trybie ALERT strażnik ma szerszą świadomość pola widzenia (120°)
        double coneAngle = combatAlert ? 120.0 : VISION_ANGLE;
        double radians = Math.toRadians(visionDirection);
        double dotProduct = (dx * Math.cos(radians) + dy * Math.sin(radians)) / distance;
        double minDotProduct = Math.cos(Math.toRadians(coneAngle / 2.0));

        if (dotProduct < minDotProduct) return false;

        return hasLineOfSight(guardX, guardY, playerX, playerY, map, tileSize);
    }

    private boolean hasLineOfSight(double x1, double y1, double x2, double y2, int[][] map, int tileSize) {
        int minCol = Math.max(0, (int) Math.floor(Math.min(x1, x2) / tileSize) - 1);
        int maxCol = Math.min(map[0].length - 1, (int) Math.floor(Math.max(x1, x2) / tileSize) + 1);
        int minRow = Math.max(0, (int) Math.floor(Math.min(y1, y2) / tileSize) - 1);
        int maxRow = Math.min(map.length - 1, (int) Math.floor(Math.max(y1, y2) / tileSize) + 1);

        for (int row = minRow; row <= maxRow; row++) {
            for (int col = minCol; col <= maxCol; col++) {
                if (GamePanel.isSolidTile(map[row][col])) {
                    Rectangle wall = new Rectangle(col * tileSize, row * tileSize, tileSize, tileSize);
                    if (wall.intersectsLine(x1, y1, x2, y2)) {
                        return false;
                    }
                }
            }
        }
        return true;
    }

    public void drawVision(Graphics2D g2d, int[][] map, int tileSize) {
        double centerX = getCenterX();
        double centerY = getCenterY();

        double startAngle = visionDirection - VISION_ANGLE / 2.0;
        double endAngle = visionDirection + VISION_ANGLE / 2.0;

        Path2D.Double visionCone = new Path2D.Double();
        visionCone.moveTo(centerX, centerY);

        for (double angle = startAngle; angle <= endAngle + 0.001; angle += 1.0) {
            Point2D.Double endpoint = castRay(centerX, centerY, angle, map, tileSize);
            visionCone.lineTo(endpoint.x, endpoint.y);
        }
        visionCone.closePath();

        if (combatAlert) {
            g2d.setColor(new Color(255, 50, 30, 80));
            g2d.fill(visionCone);
            g2d.setColor(new Color(255, 80, 40, 175));
            g2d.draw(visionCone);
        } else {
            g2d.setColor(new Color(255, 0, 0, 50));
            g2d.fill(visionCone);
            g2d.setColor(new Color(255, 0, 0, 120));
            g2d.draw(visionCone);
        }
    }

    private Point2D.Double castRay(double startX, double startY, double angle, int[][] map, int tileSize) {
        double radians = Math.toRadians(angle);
        double directionX = Math.cos(radians);
        double directionY = Math.sin(radians);

        double lastX = startX;
        double lastY = startY;

        for (double distance = 0; distance <= VISION_RANGE; distance += 2.0) {
            double rayX = startX + directionX * distance;
            double rayY = startY + directionY * distance;

            int col = (int) Math.floor(rayX / tileSize);
            int row = (int) Math.floor(rayY / tileSize);

            if (row < 0 || row >= map.length || col < 0 || col >= map[0].length || GamePanel.isSolidTile(map[row][col])) {
                return new Point2D.Double(lastX, lastY);
            }

            lastX = rayX;
            lastY = rayY;
        }

        return new Point2D.Double(
                startX + directionX * VISION_RANGE,
                startY + directionY * VISION_RANGE
        );
    }

    public void draw(Graphics2D g2d, SpriteManager sprites) {
        int ix = (int) Math.round(x);
        int iy = (int) Math.round(y);
        int drawSize = 40;
        int offsetX = (size - drawSize) / 2;
        int offsetY = (size - drawSize) / 2 - 2;

        BufferedImage frame = sprites.getGuardFrame(getFacingDirection(), frameIndex);
        g2d.drawImage(frame, ix + offsetX, iy + offsetY, drawSize, drawSize, null);

        // Błysk przy trafieniu strażnika
        if (hitFlashTimer > 0.0) {
            g2d.setColor(new Color(255, 255, 255, 160));
            g2d.fillOval(ix - 2, iy - 2, size + 4, size + 4);
        }

        // Pasek HP strażnika (widoczny gdy jest ranny)
        if (hp < MAX_HP) {
            int barW = 32;
            int barH = 5;
            int barX = ix;
            int barY = iy - 12;
            g2d.setColor(Color.BLACK);
            g2d.fillRect(barX - 1, barY - 1, barW + 2, barH + 2);
            g2d.setColor(new Color(220, 45, 45));
            g2d.fillRect(barX, barY, (int) (barW * (hp / (double) MAX_HP)), barH);
        }

        // Znacznik '?' (kamyk) lub czerwony '!' (MGS ALERT)
        if (combatAlert) {
            drawAlertMark(g2d);
        } else if (investigateTimer > 0.0) {
            g2d.setFont(new Font("Arial", Font.BOLD, 18));
            g2d.setColor(Color.BLACK);
            g2d.drawString("?", ix + size / 2 - 4, iy - 10);
            g2d.setColor(Color.YELLOW);
            g2d.drawString("?", ix + size / 2 - 5, iy - 11);
        }
    }

    public void drawAlertMark(Graphics2D g2d) {
        int ix = (int) Math.round(x);
        int iy = (int) Math.round(y);
        int markY = (hp < MAX_HP) ? iy - 16 : iy - 10;

        g2d.setFont(new Font("Arial", Font.BOLD, 28));
        g2d.setColor(Color.BLACK);
        g2d.drawString("!", ix + size / 2 - 4, markY + 1);
        g2d.setColor(new Color(255, 40, 40));
        g2d.drawString("!", ix + size / 2 - 6, markY);
    }

    public Rectangle getHitbox() {
        return new Rectangle((int) Math.round(x), (int) Math.round(y), size, size);
    }

    public boolean checkCollision(Player player) {
        return getHitbox().intersects(player.getHitbox());
    }

    public double getCenterX() { return x + size / 2.0; }
    public double getCenterY() { return y + size / 2.0; }
}
