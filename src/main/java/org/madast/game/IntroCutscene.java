package org.madast.game;

import org.madast.media.SpriteManager;

import java.awt.*;
import java.awt.geom.AffineTransform;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.image.BufferedImage;

/**
 * Cutscenki w stylu MGSV: nocny lot IO-1 z napisami, zrzut na 'H', ewakuacja oraz lot powrotny o świcie z rangą MGS.
 */
public class IntroCutscene {

    private static final double ACT1_END = 21.0, DESCENT_END = 23.0, DROP_TIME = 23.45, HOVER_END = 24.2, TOTAL_DURATION = 26.0;
    private static final double EXT_DESCENT_END = 2.0, EXT_BOARD_TIME = 2.45, EXT_HOVER_END = 3.15, EXT_LIFTOFF_END = 5.2;
    private static final double HELIPAD_X = 3 * 64 + 32.0, HELIPAD_Y = 3 * 64 + 32.0;

    private static final Object[][] CREDITS = {
            {0.60, 4.55, "EPISODE 01", "SHADOW FACILITY", "INFILTRATION OPERATION", true},
            {4.65, 8.60, "STARRING", "NAKED SNAKE", null, false},
            {8.70, 12.65, "GUEST STARRING", "THE BASE GUARD UNIT", "AND SECURITY CAMERAS", false},
            {12.75, 16.70, "PRODUCED & DESIGNED BY", "MARCIN STARZYK", null, false},
            {16.80, 20.75, "DIRECTED BY", "MARCIN STARZYK", "A TACTICAL ESPIONAGE ACTION", true}
    };

    private final Rectangle replayButtonRect = new Rectangle(46, 336, 232, 42);
    private boolean active, extractionMode, enteredVictoryFlight;
    private double elapsed, missionTimeSec;
    private int alertCount, guardsNeutralized, remainingHp = 100;

    public void start() { active = true; extractionMode = enteredVictoryFlight = false; elapsed = 0.0; }

    public void startExtraction(double timeSec, int alerts, int neutralized, int hp) {
        active = extractionMode = true; enteredVictoryFlight = false; elapsed = 0.0;
        missionTimeSec = timeSec; alertCount = alerts; guardsNeutralized = neutralized; remainingHp = hp;
    }

    public void skip() { active = enteredVictoryFlight = false; elapsed = TOTAL_DURATION; }

    public void skipToVictoryFlight() {
        if (active && extractionMode && !enteredVictoryFlight) { elapsed = EXT_LIFTOFF_END; enteredVictoryFlight = true; }
    }

    public boolean isActive() { return active; }
    public boolean isExtractionMode() { return extractionMode; }
    public boolean isVictoryFlightPhase() { return active && extractionMode && enteredVictoryFlight; }
    public boolean isReplayButtonReady() { return isVictoryFlightPhase() && elapsed >= EXT_LIFTOFF_END + 1.0; }
    public Rectangle getReplayButtonRect() { return replayButtonRect; }
    public boolean isSideViewPhase() { return active && !extractionMode && elapsed < ACT1_END; }
    public boolean shouldShowPlayerOnHelipad() { return !active || (extractionMode ? elapsed < EXT_BOARD_TIME : elapsed >= DROP_TIME); }

    public float getIntroMusicLevel() {
        if (!active || extractionMode) return 0f;
        return elapsed < ACT1_END ? 1f : (float) Math.pow(1.0 - clamp01((elapsed - ACT1_END) / 4.3), 1.35);
    }

    public float getHelicopterLevel() {
        if (!active) return 0f;
        if (extractionMode) {
            if (enteredVictoryFlight) return 0.26f;
            if (elapsed < EXT_DESCENT_END) return (float) lerp(0.24, 0.42, clamp01(elapsed / EXT_DESCENT_END));
            return elapsed < EXT_HOVER_END ? 0.42f : (float) lerp(0.42, 0.26, clamp01((elapsed - EXT_HOVER_END) / (EXT_LIFTOFF_END - EXT_HOVER_END)));
        }
        if (elapsed < ACT1_END) return 0.26f;
        if (elapsed < DESCENT_END) return (float) lerp(0.26, 1.0, clamp01((elapsed - ACT1_END) / (DESCENT_END - ACT1_END)));
        return elapsed < HOVER_END ? 1.0f : (float) lerp(1.0, 0.08, clamp01((elapsed - HOVER_END) / (TOTAL_DURATION - HOVER_END)));
    }

    public boolean update(double dt) {
        if (!active) return false;
        elapsed += dt;
        if (extractionMode) {
            if (!enteredVictoryFlight && elapsed >= EXT_LIFTOFF_END) enteredVictoryFlight = true;
            return false;
        }
        if (elapsed >= TOTAL_DURATION) { active = false; return true; }
        return false;
    }

    // ==================== SCENY LOTU BOKIEM (NOCNE INTRO I FINAŁ O ŚWICIE) ====================

    public void drawSideViewScene(Graphics2D g2d, int w, int h, SpriteManager sprites) {
        Object oldAA = enableAA(g2d);
        drawFlightBackdrop(g2d, w, h, sprites.getNightBg(), elapsed, 54, 332, 58, new Color(10, 18, 24),
                75, 145, 0.22f, 125, 275, new Color(145, 175, 195),
                565.0 + Math.cos(elapsed * 1.3) * 6.0, 212.0 + Math.sin(elapsed * 2.5) * 8.0,
                Math.toRadians(-3.5 + Math.sin(elapsed * 2.1) * 1.8), sprites, false);

        for (Object[] c : CREDITS) {
            drawCreditCard(g2d, (double) c[0], (double) c[1], (String) c[2], (String) c[3], (String) c[4], (boolean) c[5]);
        }
        drawLetterbox(g2d, w, h, 44, "[SPACJA / ENTER / KLIK - POMIN]");
        if (elapsed > ACT1_END - 0.55) drawFade(g2d, w, h, clamp01((elapsed - (ACT1_END - 0.55)) / 0.55));
        else if (elapsed < 0.70) drawFade(g2d, w, h, clamp01(1.0 - elapsed / 0.70));
        g2d.setRenderingHint(RenderingHints.KEY_ANTIALIASING, oldAA);
    }

    public void drawVictoryFlightScene(Graphics2D g2d, int w, int h, SpriteManager sprites,
                                       double mouseX, double mouseY, boolean mouseInPanel) {
        Object oldAA = enableAA(g2d);
        double vt = Math.max(0.0, elapsed - EXT_LIFTOFF_END);

        drawFlightBackdrop(g2d, w, h, sprites.getDawnBg(), vt, 48, 342, 54, new Color(34, 24, 38),
                65, 125, 0.25f, 118, 272, new Color(255, 205, 150),
                598.0 + Math.cos(vt * 1.2) * 5.0, 194.0 + Math.sin(vt * 2.4) * 7.5,
                Math.toRadians(-2.5 + Math.sin(vt * 2.0) * 1.6), sprites, true);

        drawMissionResultsCard(g2d, (float) clamp01((vt - 0.30) / 0.65));

        if (isReplayButtonReady()) {
            withAlpha(g2d, (float) clamp01((vt - 1.0) / 0.45), () -> {
                boolean hov = mouseInPanel && replayButtonRect.contains(mouseX, mouseY);
                g2d.setColor(hov ? new Color(68, 210, 125) : new Color(42, 165, 92));
                g2d.fillRoundRect(replayButtonRect.x, replayButtonRect.y, replayButtonRect.width, replayButtonRect.height, 12, 12);
                g2d.setColor(Color.WHITE);
                g2d.drawRoundRect(replayButtonRect.x, replayButtonRect.y, replayButtonRect.width, replayButtonRect.height, 12, 12);
                g2d.setFont(new Font("Arial", Font.BOLD, 16));
                String lbl = "ZAGRAJ PONOWNIE [R]";
                FontMetrics fm = g2d.getFontMetrics();
                g2d.drawString(lbl, replayButtonRect.x + (replayButtonRect.width - fm.stringWidth(lbl)) / 2,
                        replayButtonRect.y + (replayButtonRect.height + fm.getAscent() - fm.getDescent()) / 2);
            });
        }

        drawLetterbox(g2d, w, h, 44, "[R / KLIKNIJ ZAGRAJ PONOWNIE - NOWA MISJA]");
        if (vt < 0.65) drawFade(g2d, w, h, clamp01(1.0 - vt / 0.65));
        g2d.setRenderingHint(RenderingHints.KEY_ANTIALIASING, oldAA);
    }

    // ==================== AKT II / EWAKUACJA Z GÓRY NAD 'H' ====================

    public void drawTopDownDropOverlay(Graphics2D g2d, int w, int h, SpriteManager sprites) {
        Object oldAA = enableAA(g2d);
        double t0 = extractionMode ? 0.0 : ACT1_END;
        double tDesc = extractionMode ? EXT_DESCENT_END : DESCENT_END;
        double tHover = extractionMode ? EXT_HOVER_END : HOVER_END;
        double tEnd = extractionMode ? EXT_LIFTOFF_END : TOTAL_DURATION;

        double heliX, heliY, alt, heading;
        if (elapsed < tDesc) {
            double ease = 1.0 - Math.pow(1.0 - clamp01((elapsed - t0) / (tDesc - t0)), 3.0);
            heliX = lerp(-120.0, HELIPAD_X, ease); heliY = lerp(-70.0, HELIPAD_Y, ease);
            alt = lerp(0.85, 0.05, ease); heading = lerp(Math.toRadians(32.0), Math.toRadians(-12.0), ease);
        } else if (elapsed < tHover) {
            double ht = elapsed - tDesc;
            heliX = HELIPAD_X + Math.sin(ht * 5.0) * 2.5; heliY = HELIPAD_Y + Math.cos(ht * 4.2) * 2.0;
            alt = 0.05; heading = Math.toRadians(-12.0 + Math.sin(ht * 3.0) * 2.0);
        } else {
            double u = clamp01((elapsed - tHover) / (tEnd - tHover)), ease = Math.pow(u, 2.2);
            heliX = lerp(HELIPAD_X, w + 180.0, ease); heliY = lerp(HELIPAD_Y, -140.0, ease);
            alt = lerp(0.05, 1.0, ease); heading = lerp(Math.toRadians(-12.0), Math.toRadians(-34.0), clamp01(u * 1.4));
        }

        if (alt < 0.45) {
            float dust = (float) ((0.45 - alt) / 0.45);
            Stroke old = g2d.getStroke();
            g2d.setStroke(new BasicStroke(2.0f));
            for (int i = 0; i < 3; i++) {
                double ph = (elapsed * 1.8 + i * 0.33) % 1.0, r = 22.0 + ph * 68.0;
                g2d.setColor(new Color(210, 220, 215, (int) ((1.0 - ph) * 0.32 * dust * 255)));
                g2d.draw(new Ellipse2D.Double(HELIPAD_X - r, HELIPAD_Y - r, r * 2, r * 2));
            }
            g2d.setStroke(old);
        }

        drawTopDownHelicopter(g2d, heliX, heliY, alt, heading, sprites);

        if (extractionMode) {
            float a = computeFadeAlpha(elapsed, 0.25, EXT_LIFTOFF_END - 0.35, 0.40, 0.45);
            String msg = elapsed < EXT_BOARD_TIME ? "TAJNE DANE ZABEZPIECZONE - PODCHODZENIE" : "SNAKE NA POKLADZIE - ODLOT Z BAZY!";
            drawTopBadge(g2d, a, 330, new Color(90, 235, 140), "EXTRACTION // IO-1 ON STATION", msg, 16);
            int barH = (int) Math.round(44.0 * clamp01(elapsed / 0.55));
            if (barH > 0) drawLetterbox(g2d, w, h, barH, "[SPACJA / ENTER / KLIK - POMIN]");
            if (elapsed > EXT_LIFTOFF_END - 0.55) drawFade(g2d, w, h, clamp01((elapsed - (EXT_LIFTOFF_END - 0.55)) / 0.55));
        } else {
            float a = computeFadeAlpha(elapsed, ACT1_END + 0.25, 24.75, 0.55, 0.65);
            drawTopBadge(g2d, a, 290, new Color(210, 175, 70), "DROP ZONE // LADOWISKO", "DIRECTED BY MARCIN STARZYK", 17);
            int barH = elapsed > TOTAL_DURATION - 1.1
                    ? (int) Math.round(44.0 * (1.0 - Math.pow(clamp01((elapsed - (TOTAL_DURATION - 1.1)) / 1.1), 2))) : 44;
            if (barH > 0) drawLetterbox(g2d, w, h, barH, "[SPACJA / ENTER / KLIK - POMIN]");
            if (elapsed < ACT1_END + 0.50) drawFade(g2d, w, h, clamp01(1.0 - (elapsed - ACT1_END) / 0.50));
        }
        g2d.setRenderingHint(RenderingHints.KEY_ANTIALIASING, oldAA);
    }

    // ==================== WSPÓLNE HELPERY RYSOWANIA ====================

    private void drawFlightBackdrop(Graphics2D g2d, int w, int h, BufferedImage bg, double t, double mSpd, int mBaseY,
                                    int mAmp, Color mColor, double cBackSpd, double cFrontSpd, float cBackAlpha,
                                    int cBackY, int cFrontY, Color cColor, double hx, double hy, double pitch,
                                    SpriteManager sprites, boolean holdingData) {
        g2d.drawImage(bg, 0, 0, w, h, null);
        drawMountains(g2d, w, h, t * mSpd, mBaseY, mAmp, mColor);
        drawClouds(g2d, t * cBackSpd, cBackAlpha, cBackY, cColor);
        drawSideHelicopter(g2d, hx, hy, pitch, sprites, holdingData);
        drawClouds(g2d, t * cFrontSpd, 0.14f, cFrontY, cColor);
    }

    private void drawMissionResultsCard(Graphics2D g2d, float alpha) {
        if (alpha <= 0.01f) return;
        withAlpha(g2d, alpha, () -> {
            int bx = 46;
            g2d.setColor(new Color(255, 210, 85)); g2d.fillRect(bx - 12, 66, 4, 54);
            g2d.setFont(new Font("Monospaced", Font.BOLD, 12));
            g2d.drawString("OPERATION: SHADOW FACILITY // IO-1 EXTRACTED", bx, 80);
            drawShadowString(g2d, "MISSION COMPLETE", bx, 112, new Font("Arial", Font.BOLD, 31), Color.WHITE);
            g2d.setColor(new Color(255, 255, 255, 130)); g2d.fillRect(bx, 122, 336, 1);

            g2d.setColor(new Color(14, 18, 28, 195)); g2d.fillRoundRect(bx, 136, 336, 146, 10, 10);
            g2d.setColor(new Color(255, 210, 95, 160)); g2d.drawRoundRect(bx, 136, 336, 146, 10, 10);

            int sec = (int) Math.round(missionTimeSec);
            String[][] rows = {
                    {"CZAS MISJI:", String.format("%02d:%02d", sec / 60, sec % 60)},
                    {"ALARMY (ALERT):", String.valueOf(alertCount)},
                    {"STRAZNICY:", String.valueOf(guardsNeutralized)},
                    {"POZOSTALE HP:", remainingHp + " / 100"}
            };
            Color[] colors = {
                    Color.WHITE,
                    alertCount == 0 ? new Color(110, 250, 145) : new Color(255, 170, 90),
                    Color.WHITE,
                    remainingHp >= 60 ? new Color(110, 250, 145) : new Color(255, 195, 90)
            };
            g2d.setFont(new Font("Monospaced", Font.BOLD, 13));
            for (int i = 0; i < rows.length; i++) {
                int y = 164 + i * 28;
                g2d.setColor(new Color(195, 210, 220)); g2d.drawString(rows[i][0], bx + 16, y);
                g2d.setColor(colors[i]); g2d.drawString(rows[i][1], bx + 154, y);
            }
            g2d.setColor(new Color(255, 255, 255, 55)); g2d.drawLine(bx + 226, 150, bx + 226, 268);

            int tier = (alertCount == 0 && missionTimeSec <= 90.0) ? 0 : (alertCount <= 1 ? 1 : (alertCount <= 3 ? 2 : 3));
            String[] ranks = {"S", "A", "B", "C"}, codes = {"FOXHOUND", "EAGLE", "PANTHER", "SHARK"};
            Color[] rColors = {new Color(255, 218, 72), new Color(105, 245, 150), new Color(105, 205, 255), new Color(255, 148, 85)};

            g2d.setFont(new Font("Monospaced", Font.BOLD, 12));
            g2d.setColor(new Color(200, 210, 215)); g2d.drawString("RANK", bx + 266, 162);
            drawShadowString(g2d, ranks[tier], bx + 258, 226, new Font("Arial", Font.BOLD, 64), rColors[tier]);
            g2d.setFont(new Font("Monospaced", Font.BOLD, 13));
            g2d.drawString(codes[tier], bx + 281 - g2d.getFontMetrics().stringWidth(codes[tier]) / 2, 256);

            g2d.setFont(new Font("Monospaced", Font.BOLD, 12));
            g2d.setColor(new Color(255, 232, 170));
            g2d.drawString("REŻYSERIA MARCIN STARZYK  //  DZIĘKUJĘ ZA GRANIE", bx, 308);
        });
    }

    private void drawMountains(Graphics2D g2d, int w, int h, double scroll, int baseY, int amp, Color color) {
        Path2D.Double p = new Path2D.Double();
        p.moveTo(0, h);
        for (int x = 0; x <= w + 28; x += 28) {
            double wx = x - scroll;
            double mh = Math.sin(wx * 0.0085) * amp * 0.55 + Math.cos(wx * 0.021) * amp * 0.30 + Math.sin(wx * 0.043) * amp * 0.15;
            p.lineTo(x, baseY - Math.abs(mh));
        }
        p.lineTo(w, h); p.closePath();
        g2d.setColor(color); g2d.fill(p);
    }

    private void drawClouds(Graphics2D g2d, double scroll, float alpha, int baseY, Color color) {
        withAlpha(g2d, alpha, () -> {
            g2d.setColor(color);
            for (int i = 0; i < 5; i++) {
                int cx = (int) (((i * 230 + (scroll % 1150)) % 1150) - 150), cy = baseY + (i % 3) * 32;
                g2d.fillOval(cx, cy, 150, 28);
                g2d.fillOval(cx + 35, cy - 12, 95, 26);
            }
        });
    }

    private void drawSideHelicopter(Graphics2D g2d, double cx, double cy, double pitchRad, SpriteManager sprites, boolean holdingData) {
        AffineTransform oldTx = g2d.getTransform();
        g2d.translate(cx, cy);
        g2d.rotate(pitchRad);

        if (!holdingData) {
            g2d.setPaint(new GradientPaint(-68, 18, new Color(220, 240, 255, 75), -190, 140, new Color(180, 220, 255, 0)));
            g2d.fillPolygon(new int[]{-68, -230, -145}, new int[]{18, 135, 145}, 3);
        }
        g2d.drawImage(sprites.getHeliSideFrame(((int) (elapsed * 4.5)) % 2), -108, -66, null);
        if (holdingData) g2d.drawImage(sprites.getItemSprite(), -7, 1, 13, 13, null);

        AffineTransform tailTx = g2d.getTransform();
        g2d.translate(154, -22);
        g2d.rotate(elapsed * 28.0);
        g2d.setColor(new Color(180, 195, 190, 90)); g2d.fillOval(-15, -15, 30, 30);
        g2d.setColor(new Color(30, 34, 32)); g2d.fillRect(-16, -2, 32, 4); g2d.fillRect(-2, -16, 4, 32);
        g2d.setTransform(tailTx);

        g2d.setColor(new Color(185, 205, 200, 55)); g2d.fillOval(-136, -48, 280, 10);
        double span = 135.0 * Math.abs(Math.cos(elapsed * 26.0));
        g2d.setColor(new Color(25, 30, 28)); g2d.fillRect((int) (4 - span), -45, (int) (span * 2), 4);
        g2d.setColor(new Color(195, 210, 200, 170)); g2d.fillRect((int) (4 - span * 0.85), -44, (int) (span * 1.7), 1);
        g2d.setTransform(oldTx);
    }

    private void drawTopDownHelicopter(Graphics2D g2d, double x, double y, double alt, double heading, SpriteManager sprites) {
        AffineTransform tx = g2d.getTransform();
        g2d.translate(x + 16.0 + alt * 58.0, y + 18.0 + alt * 66.0);
        g2d.rotate(heading); g2d.scale(0.88, 0.88);
        g2d.setColor(new Color(0, 0, 0, Math.max(25, (int) (115 - alt * 55))));
        g2d.fillOval(-52, -22, 108, 44); g2d.fillRect(-102, -7, 60, 14);
        g2d.setTransform(tx);

        g2d.translate(x, y); g2d.rotate(heading);
        double scale = 1.0 + alt * 0.72;
        g2d.scale(scale, scale);
        g2d.drawImage(sprites.getHeliTopSprite(), -140, -60, null);

        g2d.rotate(elapsed * 26.0);
        g2d.setColor(new Color(200, 215, 210, 48)); g2d.fillOval(-88, -88, 176, 176);
        g2d.setColor(new Color(215, 230, 225, 75)); g2d.drawOval(-86, -86, 172, 172);
        g2d.setColor(new Color(22, 26, 24, 210)); g2d.fillRect(-88, -4, 176, 8); g2d.fillRect(-4, -88, 8, 176);
        g2d.setColor(new Color(220, 195, 70, 200));
        g2d.fillRect(-86, -4, 8, 8); g2d.fillRect(78, -4, 8, 8); g2d.fillRect(-4, -86, 8, 8); g2d.fillRect(-4, 78, 8, 8);
        g2d.setColor(new Color(45, 52, 48)); g2d.fillOval(-9, -9, 18, 18);
        g2d.setColor(new Color(145, 155, 145)); g2d.drawOval(-9, -9, 18, 18);
        g2d.setTransform(tx);
    }

    private void drawCreditCard(Graphics2D g2d, double start, double end, String role, String title, String sub, boolean hl) {
        float alpha = computeFadeAlpha(elapsed, start, end, 0.85, 0.95);
        if (alpha <= 0.01f) return;
        int bx = 52 + (int) Math.round((1.0 - Math.pow(1.0 - clamp01((elapsed - start) / 0.95), 3.0)) * -22.0), by = 186;
        withAlpha(g2d, alpha, () -> {
            g2d.setColor(hl ? new Color(225, 185, 70) : new Color(150, 180, 155));
            g2d.fillRect(bx - 12, by - 20, 3, sub != null ? 74 : 52);
            g2d.setFont(new Font("Monospaced", Font.BOLD, 13));
            g2d.setColor(hl ? new Color(235, 200, 95) : new Color(185, 205, 195));
            g2d.drawString(role, bx, by - 6);
            drawShadowString(g2d, title, bx, by + 26, new Font("Arial", Font.BOLD, hl ? 28 : 25), Color.WHITE);
            g2d.setColor(new Color(255, 255, 255, 110)); g2d.fillRect(bx, by + 34, 240, 1);
            if (sub != null) {
                g2d.setFont(new Font("Monospaced", Font.PLAIN, 12));
                g2d.setColor(new Color(200, 215, 220)); g2d.drawString(sub, bx, by + 52);
            }
        });
    }

    private void drawTopBadge(Graphics2D g2d, float alpha, int width, Color accent, String header, String body, int bodySize) {
        if (alpha <= 0.01f) return;
        withAlpha(g2d, alpha, () -> {
            g2d.setColor(new Color(0, 0, 0, 150)); g2d.fillRoundRect(26, 56, width, 50, 6, 6);
            g2d.setColor(accent); g2d.fillRect(26, 56, 4, 50);
            g2d.setFont(new Font("Monospaced", Font.BOLD, 12)); g2d.drawString(header, 38, 74);
            g2d.setColor(Color.WHITE); g2d.setFont(new Font("Arial", Font.BOLD, bodySize)); g2d.drawString(body, 38, 96);
        });
    }

    private static void drawLetterbox(Graphics2D g2d, int w, int h, int barH, String hint) {
        g2d.setColor(Color.BLACK); g2d.fillRect(0, 0, w, barH); g2d.fillRect(0, h - barH, w, barH);
        if (barH >= 28) {
            g2d.setFont(new Font("Monospaced", Font.PLAIN, 12)); g2d.setColor(new Color(180, 190, 185));
            g2d.drawString(hint, w - g2d.getFontMetrics().stringWidth(hint) - 18, h - (barH / 2) + 4);
        }
    }

    private static Object enableAA(Graphics2D g2d) {
        Object old = g2d.getRenderingHint(RenderingHints.KEY_ANTIALIASING);
        g2d.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        return old;
    }

    private static void withAlpha(Graphics2D g2d, float alpha, Runnable draw) {
        Composite old = g2d.getComposite();
        g2d.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, alpha));
        draw.run();
        g2d.setComposite(old);
    }

    private static void drawShadowString(Graphics2D g2d, String text, int x, int y, Font font, Color color) {
        g2d.setFont(font);
        g2d.setColor(new Color(0, 0, 0, 165)); g2d.drawString(text, x + 2, y + 2);
        g2d.setColor(color); g2d.drawString(text, x, y);
    }

    private static void drawFade(Graphics2D g2d, int w, int h, double alpha) {
        g2d.setColor(new Color(0, 0, 0, (int) (clamp01(alpha) * 255))); g2d.fillRect(0, 0, w, h);
    }

    private static float computeFadeAlpha(double t, double start, double end, double in, double out) {
        if (t < start || t > end) return 0f;
        if (t < start + in) return (float) ((t - start) / in);
        return t > end - out ? (float) ((end - t) / out) : 1f;
    }

    private static double lerp(double a, double b, double t) { return a + (b - a) * t; }
    private static double clamp01(double v) { return Math.max(0.0, Math.min(1.0, v)); }
}
