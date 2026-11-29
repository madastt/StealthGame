package org.madast;

import java.awt.*;
import java.awt.geom.AffineTransform;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;

/**
 * Filmowa cutscenka otwierająca i końcowa w stylu Metal Gear Solid V:
 * - Intro Akt I (0-21 s): nocny lot IO-1 z profilu (siedzący Snake) + napisy Kojimy.
 * - Intro Akt II (21-26 s): zrzut z góry na Lądowisko 'H' [0,0].
 * - Ewakuacja: podjęcie Snake'a z 'H' (0-5.2 s) + lot powrotny o świcie z rangą MGS (S/A/B/C).
 */
public class IntroCutscene {

    private static final double ACT1_END = 21.0, DESCENT_END = 23.0, DROP_TIME = 23.45, HOVER_END = 24.2, TOTAL_DURATION = 26.0;
    private static final double EXT_DESCENT_END = 2.0, EXT_BOARD_TIME = 2.45, EXT_HOVER_END = 3.15, EXT_LIFTOFF_END = 5.2;
    private static final double HELIPAD_X = 3 * 64 + 32.0, HELIPAD_Y = 3 * 64 + 32.0;

    private static final int[][] STARS = {
            {42,62,2},{95,88,1},{138,54,2},{184,96,1},{225,68,2},{278,58,1},{318,92,2},{365,64,1},
            {412,82,2},{468,56,1},{512,74,2},{556,58,1},{610,88,2},{654,62,1},{702,78,2},{756,55,2},
            {794,94,1},{162,128,1},{290,134,1},{445,118,2},{585,126,1},{688,115,1},{742,136,2},{82,140,1}
    };

    // Karty napisów MGSV: {start, end, rola, tytuł, podtytuł, wyróżnienie}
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

    public void start() {
        active = true;
        extractionMode = enteredVictoryFlight = false;
        elapsed = 0.0;
    }

    public void startExtraction(double timeSec, int alerts, int neutralized, int hp) {
        active = extractionMode = true;
        enteredVictoryFlight = false;
        elapsed = 0.0;
        missionTimeSec = timeSec;
        alertCount = alerts;
        guardsNeutralized = neutralized;
        remainingHp = hp;
    }

    public void skip() {
        active = enteredVictoryFlight = false;
        elapsed = TOTAL_DURATION;
    }

    public void skipToVictoryFlight() {
        if (active && extractionMode && !enteredVictoryFlight) {
            elapsed = EXT_LIFTOFF_END;
            enteredVictoryFlight = true;
        }
    }

    public boolean isActive() { return active; }
    public boolean isExtractionMode() { return extractionMode; }
    public boolean isVictoryFlightPhase() { return active && extractionMode && enteredVictoryFlight; }
    public boolean isReplayButtonReady() { return isVictoryFlightPhase() && elapsed >= EXT_LIFTOFF_END + 1.0; }
    public Rectangle getReplayButtonRect() { return replayButtonRect; }
    public boolean isSideViewPhase() { return active && !extractionMode && elapsed < ACT1_END; }

    public boolean shouldShowPlayerOnHelipad() {
        return !active || (extractionMode ? elapsed < EXT_BOARD_TIME : elapsed >= DROP_TIME);
    }

    public float getIntroMusicLevel() {
        if (!active || extractionMode) return 0.0f;
        if (elapsed < ACT1_END) return 1.0f;
        return (float) Math.pow(1.0 - clamp01((elapsed - ACT1_END) / 4.3), 1.35);
    }

    public float getHelicopterLevel() {
        if (!active) return 0.0f;
        if (extractionMode) {
            if (enteredVictoryFlight) return 0.26f;
            if (elapsed < EXT_DESCENT_END) return (float) lerp(0.24, 0.42, clamp01(elapsed / EXT_DESCENT_END));
            if (elapsed < EXT_HOVER_END) return 0.42f;
            return (float) lerp(0.42, 0.26, clamp01((elapsed - EXT_HOVER_END) / (EXT_LIFTOFF_END - EXT_HOVER_END)));
        }
        if (elapsed < ACT1_END) return 0.26f;
        if (elapsed < DESCENT_END) return (float) lerp(0.26, 1.0, clamp01((elapsed - ACT1_END) / (DESCENT_END - ACT1_END)));
        if (elapsed < HOVER_END) return 1.0f;
        return (float) lerp(1.0, 0.08, clamp01((elapsed - HOVER_END) / (TOTAL_DURATION - HOVER_END)));
    }

    public boolean update(double dt) {
        if (!active) return false;
        elapsed += dt;
        if (extractionMode) {
            if (!enteredVictoryFlight && elapsed >= EXT_LIFTOFF_END) enteredVictoryFlight = true;
            return false;
        }
        if (elapsed >= TOTAL_DURATION) {
            active = false;
            return true;
        }
        return false;
    }

    // ==================== AKT I INTRA (NOCNY LOT BOKIEM) ====================

    public void drawSideViewScene(Graphics2D g2d, int w, int h, SpriteManager sprites) {
        Object oldAA = g2d.getRenderingHint(RenderingHints.KEY_ANTIALIASING);
        g2d.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

        g2d.setPaint(new GradientPaint(0, 0, new Color(5, 10, 20), 0, h, new Color(24, 42, 56)));
        g2d.fillRect(0, 0, w, h);

        // Księżyc z poświatą i migoczące gwiazdy
        g2d.setColor(new Color(180, 210, 235, 25)); g2d.fillOval(680, 44, 100, 100);
        g2d.setColor(new Color(220, 235, 245, 55)); g2d.fillOval(700, 64, 60, 60);
        g2d.setColor(new Color(235, 242, 248, 220)); g2d.fillOval(712, 76, 36, 36);
        for (int i = 0; i < STARS.length; i++) {
            int a = Math.max(40, Math.min(255, (int) (130 + 115 * Math.sin(elapsed * 3.0 + i * 1.7))));
            g2d.setColor(new Color(220, 235, 255, a));
            g2d.fillRect(STARS[i][0], STARS[i][1], STARS[i][2], STARS[i][2]);
        }

        drawMountains(g2d, w, h, elapsed * 24.0, 290, 75, new Color(14, 24, 34));
        drawMountains(g2d, w, h, elapsed * 54.0, 332, 58, new Color(10, 18, 24));
        drawRadarMasts(g2d, w, elapsed * 54.0);
        drawClouds(g2d, elapsed * 75.0, 0.22f, 125, new Color(145, 175, 195));

        double pitch = Math.toRadians(-3.5 + Math.sin(elapsed * 2.1) * 1.8);
        drawSideHelicopter(g2d, 565.0 + Math.cos(elapsed * 1.3) * 6.0, 212.0 + Math.sin(elapsed * 2.5) * 8.0, pitch, sprites, false);
        drawClouds(g2d, elapsed * 145.0, 0.14f, 275, new Color(145, 175, 195));

        for (Object[] c : CREDITS) {
            drawCreditCard(g2d, (double) c[0], (double) c[1], (String) c[2], (String) c[3], (String) c[4], (boolean) c[5]);
        }
        drawLetterbox(g2d, w, h, 44, "[SPACJA / ENTER / KLIK - POMIN]");

        if (elapsed > ACT1_END - 0.55) drawFade(g2d, w, h, clamp01((elapsed - (ACT1_END - 0.55)) / 0.55));
        else if (elapsed < 0.70) drawFade(g2d, w, h, clamp01(1.0 - elapsed / 0.70));

        g2d.setRenderingHint(RenderingHints.KEY_ANTIALIASING, oldAA);
    }

    // ==================== AKT II / EWAKUACJA Z GÓRY NAD 'H' ====================

    public void drawTopDownDropOverlay(Graphics2D g2d, int w, int h) {
        Object oldAA = g2d.getRenderingHint(RenderingHints.KEY_ANTIALIASING);
        g2d.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

        double t0 = extractionMode ? 0.0 : ACT1_END;
        double tDesc = extractionMode ? EXT_DESCENT_END : DESCENT_END;
        double tHover = extractionMode ? EXT_HOVER_END : HOVER_END;
        double tEnd = extractionMode ? EXT_LIFTOFF_END : TOTAL_DURATION;

        double heliX, heliY, alt, heading;
        if (elapsed < tDesc) {
            double ease = 1.0 - Math.pow(1.0 - clamp01((elapsed - t0) / (tDesc - t0)), 3.0);
            heliX = lerp(-120.0, HELIPAD_X, ease);
            heliY = lerp(-70.0, HELIPAD_Y, ease);
            alt = lerp(0.85, 0.05, ease);
            heading = lerp(Math.toRadians(32.0), Math.toRadians(-12.0), ease);
        } else if (elapsed < tHover) {
            double ht = elapsed - tDesc;
            heliX = HELIPAD_X + Math.sin(ht * 5.0) * 2.5;
            heliY = HELIPAD_Y + Math.cos(ht * 4.2) * 2.0;
            alt = 0.05;
            heading = Math.toRadians(-12.0 + Math.sin(ht * 3.0) * 2.0);
        } else {
            double u = clamp01((elapsed - tHover) / (tEnd - tHover));
            double ease = Math.pow(u, 2.2);
            heliX = lerp(HELIPAD_X, w + 180.0, ease);
            heliY = lerp(HELIPAD_Y, -140.0, ease);
            alt = lerp(0.05, 1.0, ease);
            heading = lerp(Math.toRadians(-12.0), Math.toRadians(-34.0), clamp01(u * 1.4));
        }

        // Pierścienie podmuchu kurzu na Lądowisku 'H'
        if (alt < 0.45) {
            float dust = (float) ((0.45 - alt) / 0.45);
            Stroke old = g2d.getStroke();
            g2d.setStroke(new BasicStroke(2.0f));
            for (int i = 0; i < 3; i++) {
                double ph = (elapsed * 1.8 + i * 0.33) % 1.0;
                double r = 22.0 + ph * 68.0;
                g2d.setColor(new Color(210, 220, 215, (int) ((1.0 - ph) * 0.32 * dust * 255)));
                g2d.draw(new Ellipse2D.Double(HELIPAD_X - r, HELIPAD_Y - r, r * 2, r * 2));
            }
            g2d.setStroke(old);
        }

        drawTopDownHelicopter(g2d, heliX, heliY, alt, heading);

        if (extractionMode) {
            float a = computeFadeAlpha(elapsed, 0.25, EXT_LIFTOFF_END - 0.35, 0.40, 0.45);
            String msg = (elapsed < EXT_BOARD_TIME) ? "TAJNE DANE ZABEZPIECZONE - PODCHODZENIE" : "SNAKE NA POKLADZIE - ODLOT Z BAZY!";
            drawTopBadge(g2d, a, 330, new Color(90, 235, 140), "EXTRACTION // IO-1 ON STATION", msg, 16);
            int barH = (int) Math.round(44.0 * clamp01(elapsed / 0.55));
            if (barH > 0) drawLetterbox(g2d, w, h, barH, "[SPACJA / ENTER / KLIK - POMIN]");
            if (elapsed > EXT_LIFTOFF_END - 0.55) drawFade(g2d, w, h, clamp01((elapsed - (EXT_LIFTOFF_END - 0.55)) / 0.55));
        } else {
            float a = computeFadeAlpha(elapsed, ACT1_END + 0.25, 24.75, 0.55, 0.65);
            drawTopBadge(g2d, a, 290, new Color(210, 175, 70), "DROP ZONE // LADOWISKO", "DIRECTED BY MARCIN STARZYK", 17);
            int barH = (elapsed > TOTAL_DURATION - 1.1)
                    ? (int) Math.round(44.0 * (1.0 - Math.pow(clamp01((elapsed - (TOTAL_DURATION - 1.1)) / 1.1), 2)))
                    : 44;
            if (barH > 0) drawLetterbox(g2d, w, h, barH, "[SPACJA / ENTER / KLIK - POMIN]");
            if (elapsed < ACT1_END + 0.50) drawFade(g2d, w, h, clamp01(1.0 - (elapsed - ACT1_END) / 0.50));
        }

        g2d.setRenderingHint(RenderingHints.KEY_ANTIALIASING, oldAA);
    }

    // ==================== LOT POWROTNY O ŚWICIE (ZWYCIĘSTWO + RANGA MGS) ====================

    public void drawVictoryFlightScene(Graphics2D g2d, int w, int h, SpriteManager sprites,
                                       double mouseX, double mouseY, boolean mouseInPanel) {
        Object oldAA = g2d.getRenderingHint(RenderingHints.KEY_ANTIALIASING);
        g2d.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

        double vt = Math.max(0.0, elapsed - EXT_LIFTOFF_END);

        g2d.setPaint(new LinearGradientPaint(0, 44, 0, h - 44, new float[]{0f, 0.36f, 0.72f, 1f},
                new Color[]{new Color(22, 30, 56), new Color(88, 52, 76), new Color(214, 112, 62), new Color(246, 192, 102)}));
        g2d.fillRect(0, 0, w, h);

        // Wschodzące słońce nad horyzontem
        g2d.setColor(new Color(255, 200, 110, 40)); g2d.fillOval(580, 153, 210, 210);
        g2d.setColor(new Color(255, 218, 130, 75)); g2d.fillOval(620, 193, 130, 130);
        g2d.setColor(new Color(255, 240, 185, 235)); g2d.fillOval(651, 224, 68, 68);

        drawMountains(g2d, w, h, vt * 22.0, 296, 68, new Color(56, 36, 54));
        drawMountains(g2d, w, h, vt * 48.0, 342, 54, new Color(34, 24, 38));
        drawClouds(g2d, vt * 65.0, 0.25f, 118, new Color(255, 205, 150));

        double pitch = Math.toRadians(-2.5 + Math.sin(vt * 2.0) * 1.6);
        drawSideHelicopter(g2d, 598.0 + Math.cos(vt * 1.2) * 5.0, 194.0 + Math.sin(vt * 2.4) * 7.5, pitch, sprites, true);
        drawClouds(g2d, vt * 125.0, 0.14f, 272, new Color(255, 220, 175));

        drawMissionResultsCard(g2d, (float) clamp01((vt - 0.30) / 0.65));

        if (isReplayButtonReady()) {
            Composite old = g2d.getComposite();
            g2d.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, (float) clamp01((vt - 1.0) / 0.45)));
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
            g2d.setComposite(old);
        }

        drawLetterbox(g2d, w, h, 44, "[R / KLIKNIJ ZAGRAJ PONOWNIE - NOWA MISJA]");
        if (vt < 0.65) drawFade(g2d, w, h, clamp01(1.0 - vt / 0.65));

        g2d.setRenderingHint(RenderingHints.KEY_ANTIALIASING, oldAA);
    }

    private void drawMissionResultsCard(Graphics2D g2d, float alpha) {
        if (alpha <= 0.01f) return;
        Composite old = g2d.getComposite();
        g2d.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, alpha));
        int bx = 46;

        g2d.setColor(new Color(255, 210, 85)); g2d.fillRect(bx - 12, 66, 4, 54);
        g2d.setFont(new Font("Monospaced", Font.BOLD, 12));
        g2d.drawString("OPERATION: SHADOW FACILITY // IO-1 EXTRACTED", bx, 80);
        g2d.setFont(new Font("Arial", Font.BOLD, 31));
        g2d.setColor(new Color(0, 0, 0, 165)); g2d.drawString("MISSION COMPLETE", bx + 2, 114);
        g2d.setColor(Color.WHITE); g2d.drawString("MISSION COMPLETE", bx, 112);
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
        Color[] valColors = {
                Color.WHITE,
                alertCount == 0 ? new Color(110, 250, 145) : new Color(255, 170, 90),
                Color.WHITE,
                remainingHp >= 60 ? new Color(110, 250, 145) : new Color(255, 195, 90)
        };
        g2d.setFont(new Font("Monospaced", Font.BOLD, 13));
        for (int i = 0; i < rows.length; i++) {
            int y = 164 + i * 28;
            g2d.setColor(new Color(195, 210, 220)); g2d.drawString(rows[i][0], bx + 16, y);
            g2d.setColor(valColors[i]); g2d.drawString(rows[i][1], bx + 154, y);
        }

        g2d.setColor(new Color(255, 255, 255, 55)); g2d.drawLine(bx + 226, 150, bx + 226, 268);

        String rank = (alertCount == 0 && missionTimeSec <= 90.0) ? "S" : (alertCount <= 1 ? "A" : (alertCount <= 3 ? "B" : "C"));
        String code = rank.equals("S") ? "FOXHOUND" : (rank.equals("A") ? "EAGLE" : (rank.equals("B") ? "PANTHER" : "SHARK"));
        Color rColor = rank.equals("S") ? new Color(255, 218, 72) : (rank.equals("A") ? new Color(105, 245, 150)
                : (rank.equals("B") ? new Color(105, 205, 255) : new Color(255, 148, 85)));

        g2d.setFont(new Font("Monospaced", Font.BOLD, 12));
        g2d.setColor(new Color(200, 210, 215)); g2d.drawString("RANK", bx + 266, 162);
        g2d.setFont(new Font("Arial", Font.BOLD, 64));
        g2d.setColor(new Color(0, 0, 0, 160)); g2d.drawString(rank, bx + 260, 228);
        g2d.setColor(rColor); g2d.drawString(rank, bx + 258, 226);
        g2d.setFont(new Font("Monospaced", Font.BOLD, 13));
        g2d.drawString(code, bx + 281 - g2d.getFontMetrics().stringWidth(code) / 2, 256);

        g2d.setFont(new Font("Monospaced", Font.BOLD, 12));
        g2d.setColor(new Color(255, 232, 170));
        g2d.drawString("REŻYSERIA MARCIN STARZYK  //  DZIĘKUJĘ ZA GRANIE", bx, 308);
        g2d.setComposite(old);
    }

    // ==================== WSPÓLNE ELEMENTY TŁA I HELIKOPTERA ====================

    private void drawMountains(Graphics2D g2d, int w, int h, double scroll, int baseY, int amp, Color color) {
        Path2D.Double p = new Path2D.Double();
        p.moveTo(0, h);
        for (int x = 0; x <= w + 28; x += 28) {
            double wx = x - scroll;
            double mh = Math.sin(wx * 0.0085) * amp * 0.55 + Math.cos(wx * 0.021) * amp * 0.30 + Math.sin(wx * 0.043) * amp * 0.15;
            p.lineTo(x, baseY - Math.abs(mh));
        }
        p.lineTo(w, h);
        p.closePath();
        g2d.setColor(color);
        g2d.fill(p);
    }

    private void drawRadarMasts(Graphics2D g2d, int w, double scroll) {
        boolean blink = ((int) (elapsed * 3.0) % 2) == 0;
        for (int i = 0; i < 4; i++) {
            int ix = (int) (((i * 290 + (scroll % 1160)) % 1160) - 80);
            if (ix < -20 || ix > w + 20) continue;
            g2d.setColor(new Color(18, 28, 34));
            g2d.fillRect(ix, 278, 3, 52);
            g2d.drawLine(ix - 8, 294, ix + 10, 294);
            if (blink) {
                g2d.setColor(new Color(255, 50, 40, 90)); g2d.fillOval(ix - 5, 272, 13, 13);
                g2d.setColor(new Color(255, 85, 70)); g2d.fillOval(ix - 1, 276, 5, 5);
            }
        }
    }

    private void drawClouds(Graphics2D g2d, double scroll, float alpha, int baseY, Color color) {
        Composite old = g2d.getComposite();
        g2d.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, alpha));
        g2d.setColor(color);
        for (int i = 0; i < 5; i++) {
            int cx = (int) (((i * 230 + (scroll % 1150)) % 1150) - 150);
            int cy = baseY + (i % 3) * 32;
            g2d.fillOval(cx, cy, 150, 28);
            g2d.fillOval(cx + 35, cy - 12, 95, 26);
        }
        g2d.setComposite(old);
    }

    private void drawSideHelicopter(Graphics2D g2d, double cx, double cy, double pitchRad, SpriteManager sprites, boolean holdingData) {
        AffineTransform oldTx = g2d.getTransform();
        g2d.translate(cx, cy);
        g2d.rotate(pitchRad);

        if (!holdingData) {
            g2d.setPaint(new GradientPaint(-68, 18, new Color(220, 240, 255, 75), -190, 140, new Color(180, 220, 255, 0)));
            g2d.fillPolygon(new int[]{-68, -230, -145}, new int[]{18, 135, 145}, 3);
        }

        // Płozy podwozia
        Stroke oldStroke = g2d.getStroke();
        g2d.setColor(new Color(24, 30, 28));
        g2d.setStroke(new BasicStroke(3.5f));
        g2d.drawLine(-42, 32, 48, 32); g2d.drawLine(-42, 32, -52, 26);
        g2d.drawLine(-24, 20, -28, 32); g2d.drawLine(24, 20, 28, 32);
        g2d.setStroke(oldStroke);

        // Belka i płetwa ogonowa + wirnik ogonowy (AffineTransform)
        fillPoly(g2d, new int[]{46, 152, 156, 46}, new int[]{-12, -10, 2, 12}, new Color(44, 54, 48), new Color(22, 28, 24));
        fillPoly(g2d, new int[]{136, 158, 168, 148}, new int[]{-8, -42, -40, 2}, new Color(38, 48, 42), new Color(20, 26, 22));

        AffineTransform tailTx = g2d.getTransform();
        g2d.translate(154, -22);
        g2d.rotate(elapsed * 28.0);
        g2d.setColor(new Color(180, 195, 190, 90)); g2d.fillOval(-15, -15, 30, 30);
        g2d.setColor(new Color(30, 34, 32)); g2d.fillRect(-16, -2, 32, 4); g2d.fillRect(-2, -16, 4, 32);
        g2d.setTransform(tailTx);

        if (((int) (elapsed * 4.0) % 2) == 0) {
            g2d.setColor(new Color(255, 45, 45, 110)); g2d.fillOval(154, -48, 16, 16);
            g2d.setColor(new Color(255, 95, 85)); g2d.fillOval(159, -43, 6, 6);
        }

        // Kadłub, silnik, szyba kokpitu
        fillPoly(g2d, new int[]{-86, -64, -36, 44, 62, 54, -56, -82}, new int[]{8, -14, -24, -24, -10, 20, 22, 18},
                new Color(48, 60, 52), new Color(20, 26, 22));
        g2d.setColor(new Color(68, 84, 72)); g2d.fillRect(-34, -22, 74, 6);
        g2d.setColor(new Color(34, 42, 38)); g2d.fill(new RoundRectangle2D.Double(-18, -32, 46, 12, 6, 6)); g2d.fillRect(0, -44, 8, 14);
        fillPoly(g2d, new int[]{-76, -54, -34, -34, -68}, new int[]{4, -14, -16, 2, 6},
                new Color(45, 115, 130, 220), new Color(20, 28, 26));
        g2d.setColor(new Color(145, 225, 235, 130)); g2d.drawLine(-68, 0, -44, -13);

        // Otwarte drzwi z ciepłym światłem kabiny + siedzący Snake
        g2d.setColor(new Color(24, 20, 14)); g2d.fillRect(-14, -14, 42, 30);
        g2d.setPaint(new GradientPaint(-14, -14, new Color(255, 175, 70, 95), -14, 16, new Color(255, 140, 40, 20)));
        g2d.fillRect(-13, -13, 40, 28);
        g2d.setColor(new Color(24, 30, 26)); g2d.drawRect(-14, -14, 42, 30);
        g2d.setColor(new Color(56, 68, 60)); g2d.fillRect(30, -13, 18, 28);
        g2d.setColor(new Color(26, 32, 28)); g2d.drawRect(30, -13, 18, 28);
        drawSeatedSnakeInDoor(g2d, sprites, holdingData);

        g2d.setFont(new Font("Monospaced", Font.BOLD, 10));
        g2d.setColor(new Color(185, 195, 165, 200)); g2d.drawString("IO-1", 72, -1);

        // Główny wirnik
        g2d.setColor(new Color(185, 205, 200, 55)); g2d.fillOval(-136, -48, 280, 10);
        double span = 135.0 * Math.abs(Math.cos(elapsed * 26.0));
        g2d.setColor(new Color(25, 30, 28)); g2d.fillRect((int) (4 - span), -45, (int) (span * 2), 4);
        g2d.setColor(new Color(195, 210, 200, 170)); g2d.fillRect((int) (4 - span * 0.85), -44, (int) (span * 1.7), 1);

        g2d.setTransform(oldTx);
    }

    private void drawSeatedSnakeInDoor(Graphics2D g2d, SpriteManager sprites, boolean holdingData) {
        Color out = new Color(18, 22, 18), camo = new Color(82, 104, 66), camoD = new Color(46, 60, 38),
                gear = new Color(36, 42, 36), bandana = new Color(64, 104, 54), bandanaL = new Color(102, 148, 86),
                boot = new Color(28, 30, 28);
        int sway = (int) Math.round(Math.sin(elapsed * 3.2));
        int w1 = (int) (-8 + Math.sin(elapsed * 10.5) * 2.2), w2 = (int) (-3 + Math.cos(elapsed * 9.0) * 2.0);

        // Powiewające wstęgi bandany
        Stroke old = g2d.getStroke();
        g2d.setStroke(new BasicStroke(3.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g2d.setColor(out); g2d.drawLine(14, -7, 22, w1); g2d.drawLine(14, -4, 21, w2);
        g2d.setStroke(new BasicStroke(2.0f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g2d.setColor(bandana); g2d.drawLine(14, -7, 22, w1);
        g2d.setColor(bandanaL); g2d.drawLine(14, -4, 21, w2);
        g2d.setStroke(old);

        // Uda i zwisające nogi w butach nad płozą
        g2d.setColor(out); g2d.fillRoundRect(-1, 9, 13, 6, 3, 3);
        g2d.setColor(camo); g2d.fillRoundRect(0, 10, 11, 4, 2, 2);
        g2d.setColor(out); g2d.fillRect(-3 + sway, 13, 6, 10); g2d.fillRect(2 - sway, 13, 6, 11);
        g2d.setColor(camoD); g2d.fillRect(-2 + sway, 14, 4, 8);
        g2d.setColor(camo); g2d.fillRect(3 - sway, 14, 4, 9);
        g2d.setColor(boot); g2d.fillRoundRect(-5 + sway, 21, 7, 5, 2, 2); g2d.fillRoundRect(-sway, 22, 8, 5, 2, 2);

        // Tułów, szelki i ramię (z Tajnymi Danymi w locie powrotnym)
        g2d.setColor(out); g2d.fillRoundRect(3, -1, 12, 13, 4, 4); g2d.fillRoundRect(2, 2, 7, 9, 3, 3);
        g2d.setColor(camo); g2d.fillRoundRect(4, 0, 10, 11, 3, 3); g2d.fillRoundRect(3, 3, 5, 6, 2, 2);
        g2d.setColor(camoD); g2d.fillRect(5, 3, 7, 2);
        g2d.setColor(gear); g2d.fillRect(8, 0, 2, 10); g2d.fillRect(4, 9, 10, 2); g2d.fillRect(2, 8, 5, 3);
        if (holdingData) {
            Object oldI = g2d.getRenderingHint(RenderingHints.KEY_INTERPOLATION);
            g2d.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g2d.drawImage(sprites.getItemSprite(), -7, 1, 13, 13, null);
            if (oldI != null) g2d.setRenderingHint(RenderingHints.KEY_INTERPOLATION, oldI);
        }

        // Głowa profilem: twarz, włosy, broda, bandana MGS3
        g2d.setColor(out); g2d.fillRoundRect(3, -12, 12, 12, 4, 4);
        g2d.setColor(new Color(224, 174, 134)); g2d.fillRect(4, -9, 9, 8);
        g2d.setColor(new Color(76, 51, 32)); g2d.fillRect(4, -11, 10, 3); g2d.fillRect(10, -8, 4, 8);
        g2d.setColor(new Color(58, 39, 25)); g2d.fillRect(4, -4, 6, 3);
        g2d.setColor(out); g2d.fillRect(5, -6, 2, 1);
        g2d.setColor(bandana); g2d.fillRect(3, -9, 12, 3);
        g2d.setColor(bandanaL); g2d.fillRect(4, -9, 10, 1);
    }

    private void drawTopDownHelicopter(Graphics2D g2d, double x, double y, double alt, double heading) {
        // Cień na ziemi
        AffineTransform tx = g2d.getTransform();
        g2d.translate(x + 16.0 + alt * 58.0, y + 18.0 + alt * 66.0);
        g2d.rotate(heading);
        g2d.scale(0.88, 0.88);
        g2d.setColor(new Color(0, 0, 0, Math.max(25, (int) (115 - alt * 55))));
        g2d.fillOval(-52, -22, 108, 44); g2d.fillRect(-102, -7, 60, 14);
        g2d.setTransform(tx);

        // Kadłub skalowany według wysokości
        g2d.translate(x, y);
        g2d.rotate(heading);
        double scale = 1.0 + alt * 0.72;
        g2d.scale(scale, scale);

        g2d.setColor(new Color(44, 54, 48)); g2d.fillRect(-100, -6, 62, 12); g2d.fillRect(-98, -20, 10, 40);
        g2d.setColor(new Color(20, 26, 22)); g2d.drawRect(-100, -6, 62, 12); g2d.drawRect(-98, -20, 10, 40);

        RoundRectangle2D hull = new RoundRectangle2D.Double(-44, -20, 96, 40, 26, 26);
        g2d.setColor(new Color(48, 60, 52)); g2d.fill(hull);
        g2d.setColor(new Color(66, 82, 70)); g2d.fill(new RoundRectangle2D.Double(-30, -14, 54, 28, 12, 12));
        g2d.setColor(new Color(20, 26, 22)); g2d.draw(hull);

        g2d.setColor(new Color(55, 130, 145, 220)); g2d.fillArc(18, -14, 30, 28, -75, 150);
        g2d.setColor(new Color(34, 42, 38));
        g2d.fill(new RoundRectangle2D.Double(-22, -25, 36, 8, 4, 4));
        g2d.fill(new RoundRectangle2D.Double(-22, 17, 36, 8, 4, 4));
        g2d.setColor(new Color(255, 65, 55)); g2d.fillOval(-6, -26, 5, 5);
        g2d.setColor(new Color(70, 255, 110)); g2d.fillOval(-6, 21, 5, 5);

        // 4-łopatowy wirnik główny (ciągły obrót AffineTransform)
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
        int bx = 52 + (int) Math.round((1.0 - Math.pow(1.0 - clamp01((elapsed - start) / 0.95), 3.0)) * -22.0);
        int by = 186;

        Composite old = g2d.getComposite();
        g2d.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, alpha));
        g2d.setColor(hl ? new Color(225, 185, 70) : new Color(150, 180, 155));
        g2d.fillRect(bx - 12, by - 20, 3, sub != null ? 74 : 52);
        g2d.setFont(new Font("Monospaced", Font.BOLD, 13));
        g2d.setColor(hl ? new Color(235, 200, 95) : new Color(185, 205, 195));
        g2d.drawString(role, bx, by - 6);
        g2d.setFont(new Font("Arial", Font.BOLD, hl ? 28 : 25));
        g2d.setColor(new Color(0, 0, 0, 170)); g2d.drawString(title, bx + 2, by + 28);
        g2d.setColor(Color.WHITE); g2d.drawString(title, bx, by + 26);
        g2d.setColor(new Color(255, 255, 255, 110)); g2d.fillRect(bx, by + 34, 240, 1);
        if (sub != null) {
            g2d.setFont(new Font("Monospaced", Font.PLAIN, 12));
            g2d.setColor(new Color(200, 215, 220)); g2d.drawString(sub, bx, by + 52);
        }
        g2d.setComposite(old);
    }

    private void drawTopBadge(Graphics2D g2d, float alpha, int width, Color accent, String header, String body, int bodySize) {
        if (alpha <= 0.01f) return;
        Composite old = g2d.getComposite();
        g2d.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, alpha));
        g2d.setColor(new Color(0, 0, 0, 150)); g2d.fillRoundRect(26, 56, width, 50, 6, 6);
        g2d.setColor(accent); g2d.fillRect(26, 56, 4, 50);
        g2d.setFont(new Font("Monospaced", Font.BOLD, 12)); g2d.drawString(header, 38, 74);
        g2d.setColor(Color.WHITE); g2d.setFont(new Font("Arial", Font.BOLD, bodySize)); g2d.drawString(body, 38, 96);
        g2d.setComposite(old);
    }

    private void drawLetterbox(Graphics2D g2d, int w, int h, int barH, String hint) {
        g2d.setColor(Color.BLACK);
        g2d.fillRect(0, 0, w, barH);
        g2d.fillRect(0, h - barH, w, barH);
        if (barH >= 28) {
            g2d.setFont(new Font("Monospaced", Font.PLAIN, 12));
            g2d.setColor(new Color(180, 190, 185));
            g2d.drawString(hint, w - g2d.getFontMetrics().stringWidth(hint) - 18, h - (barH / 2) + 4);
        }
    }

    private static void drawFade(Graphics2D g2d, int w, int h, double alpha) {
        g2d.setColor(new Color(0, 0, 0, (int) (clamp01(alpha) * 255)));
        g2d.fillRect(0, 0, w, h);
    }

    private static void fillPoly(Graphics2D g2d, int[] xs, int[] ys, Color fill, Color border) {
        Polygon p = new Polygon(xs, ys, xs.length);
        g2d.setColor(fill); g2d.fillPolygon(p);
        g2d.setColor(border); g2d.drawPolygon(p);
    }

    private static float computeFadeAlpha(double t, double start, double end, double in, double out) {
        if (t < start || t > end) return 0f;
        if (t < start + in) return (float) ((t - start) / in);
        if (t > end - out) return (float) ((end - t) / out);
        return 1f;
    }

    private static double lerp(double a, double b, double t) { return a + (b - a) * t; }
    private static double clamp01(double v) { return Math.max(0.0, Math.min(1.0, v)); }
}
