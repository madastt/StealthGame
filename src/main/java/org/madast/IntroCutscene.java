package org.madast;

import java.awt.*;
import java.awt.geom.AffineTransform;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;

/**
 * Filmowa cutscenka otwierająca w stylu Metal Gear Solid V:
 * - Akt I (0.0 - 6.8 s): nocny lot śmigłowcem z profilu (ze Snake'em w drzwiach) i napisami w stylu Kojimy
 *   ("EPISODE 01", "STARRING NAKED SNAKE", "DIRECTED BY MARCIN STARZYK").
 * - Akt II (6.8 - 10.5 s): płynny zrzut z widoku z góry prosto na lądowisko 'H' w pokoju [0,0],
 *   wysadzenie bohatera, odlot helikoptera i zsunięcie czarnych pasów filmowych wprost do rozgrywki.
 *
 * Wykorzystuje animację pozycji, skali i obrotu (AffineTransform) oraz przenikania (AlphaComposite)
 * napędzaną przez główny javax.swing.Timer.
 */
public class IntroCutscene {

    private static final double ACT1_END = 21.0;
    private static final double DESCENT_END = 23.0;
    private static final double DROP_TIME = 23.45;
    private static final double HOVER_END = 24.2;
    private static final double TOTAL_DURATION = 26.0;

    // Czasy sekwencji ewakuacji po powrocie z Tajnymi Danymi na Lądowisko 'H'
    private static final double EXT_DESCENT_END = 2.0;
    private static final double EXT_BOARD_TIME = 2.45;
    private static final double EXT_HOVER_END = 3.15;
    private static final double EXT_LIFTOFF_END = 5.2;

    // Środek kafelka 'H' (kolumna 3, wiersz 3 przy TILE_SIZE = 64)
    private static final double HELIPAD_X = 3 * 64 + 32.0;
    private static final double HELIPAD_Y = 3 * 64 + 32.0;

    // Przycisk "ZAGRAJ PONOWNIE" wkomponowany w cutscenkę końcową
    private final Rectangle replayButtonRect = new Rectangle(46, 336, 232, 42);

    private boolean active = false;
    private boolean extractionMode = false;
    private boolean enteredVictoryFlight = false;
    private boolean justEnteredVictoryFlight = false;
    private double elapsed = 0.0;

    // Statystyki misji wyświetlane w cutscence zwycięstwa (styl MGS)
    private double missionTimeSec = 0.0;
    private int alertCount = 0;
    private int guardsNeutralized = 0;
    private int remainingHp = 100;

    // Deterministyczne gwiazdy i chmury dla nocnego nieba (bez losowania co klatkę)
    private static final int[][] STARS = {
            {42, 62, 2}, {95, 88, 1}, {138, 54, 2}, {184, 96, 1}, {225, 68, 2},
            {278, 58, 1}, {318, 92, 2}, {365, 64, 1}, {412, 82, 2}, {468, 56, 1},
            {512, 74, 2}, {556, 58, 1}, {610, 88, 2}, {654, 62, 1}, {702, 78, 2},
            {756, 55, 2}, {794, 94, 1}, {162, 128, 1}, {290, 134, 1}, {445, 118, 2},
            {585, 126, 1}, {688, 115, 1}, {742, 136, 2}, {82, 140, 1}
    };

    public void start() {
        this.active = true;
        this.extractionMode = false;
        this.enteredVictoryFlight = false;
        this.justEnteredVictoryFlight = false;
        this.elapsed = 0.0;
    }

    public void startExtraction(double missionTimeSec, int alertCount, int guardsNeutralized, int remainingHp) {
        this.active = true;
        this.extractionMode = true;
        this.enteredVictoryFlight = false;
        this.justEnteredVictoryFlight = false;
        this.elapsed = 0.0;
        this.missionTimeSec = missionTimeSec;
        this.alertCount = alertCount;
        this.guardsNeutralized = guardsNeutralized;
        this.remainingHp = remainingHp;
    }

    public void skip() {
        this.active = false;
        this.enteredVictoryFlight = false;
        this.justEnteredVictoryFlight = false;
        this.elapsed = TOTAL_DURATION;
    }

    /**
     * Podczas odlotu z Lądowiska 'H' (Akt I ewakuacji) przeskakuje od razu do lotu powrotnego o świcie.
     */
    public void skipToVictoryFlight() {
        if (active && extractionMode && !enteredVictoryFlight) {
            elapsed = EXT_LIFTOFF_END;
            enteredVictoryFlight = true;
            justEnteredVictoryFlight = true;
        }
    }

    public boolean isActive() {
        return active;
    }

    public boolean isExtractionMode() {
        return extractionMode;
    }

    /**
     * Zwraca true, gdy trwa końcowy lot powrotny o świcie z napisem MISSION COMPLETE i rangą MGS.
     */
    public boolean isVictoryFlightPhase() {
        return active && extractionMode && enteredVictoryFlight;
    }

    public boolean consumeJustEnteredVictoryFlight() {
        if (justEnteredVictoryFlight) {
            justEnteredVictoryFlight = false;
            return true;
        }
        return false;
    }

    public boolean isReplayButtonReady() {
        return isVictoryFlightPhase() && (elapsed >= EXT_LIFTOFF_END + 1.0);
    }

    public Rectangle getReplayButtonRect() {
        return replayButtonRect;
    }

    /**
     * Zwraca true, gdy trwa pełnoekranowy Akt I intra (nocny lot z profilu).
     * W Akcie II oraz podczas odlotu z 'H' (false) pod spodem rysowana jest mapa pokoju [0,0] Lądowisko.
     */
    public boolean isSideViewPhase() {
        return active && !extractionMode && elapsed < ACT1_END;
    }

    /**
     * Zwraca true, gdy Snake powinien być widoczny na lądowisku 'H':
     * - podczas intra: po wysadzeniu (elapsed >= DROP_TIME)
     * - podczas ewakuacji: zanim wejdzie na pokład IO-1 (elapsed < EXT_BOARD_TIME)
     */
    public boolean shouldShowPlayerOnHelipad() {
        if (!active) {
            return true;
        }
        return extractionMode ? (elapsed < EXT_BOARD_TIME) : (elapsed >= DROP_TIME);
    }

    /**
     * Poziom głośności muzyki intro_music.wav (0.0 - 1.0):
     * pełna głośność w Akcie I, a następnie płynny fade-out podczas zniżania i lądowania w Akcie II.
     */
    public float getIntroMusicLevel() {
        if (!active || extractionMode) {
            return 0.0f;
        }
        if (elapsed < ACT1_END) {
            return 1.0f;
        }
        double fadeDuration = 4.3; // płynny fade-out od 21.0 s do 25.3 s
        double u = clamp01((elapsed - ACT1_END) / fadeDuration);
        return (float) Math.pow(1.0 - u, 1.35);
    }

    /**
     * Poziom głośności wirnika helikoptera (0.0 - 1.0):
     * delikatny pomruk w tle w Akcie I i w locie zwycięstwa, narastanie przy podejściu do 'H' i wyciszenie przy odlocie.
     */
    public float getHelicopterLevel() {
        if (!active) {
            return 0.0f;
        }
        if (extractionMode) {
            if (enteredVictoryFlight) {
                return 0.26f; // delikatny pomruk wirnika w tle pod muzyką zwycięstwa
            }
            if (elapsed < EXT_DESCENT_END) {
                return (float) lerp(0.24, 0.42, clamp01(elapsed / EXT_DESCENT_END));
            }
            if (elapsed < EXT_HOVER_END) {
                return 0.42f;
            }
            double u = clamp01((elapsed - EXT_HOVER_END) / (EXT_LIFTOFF_END - EXT_HOVER_END));
            return (float) lerp(0.42, 0.26, u);
        }
        if (elapsed < ACT1_END) {
            return 0.26f;
        }
        if (elapsed < DESCENT_END) {
            double u = clamp01((elapsed - ACT1_END) / (DESCENT_END - ACT1_END));
            return (float) lerp(0.26, 1.0, u);
        }
        if (elapsed < HOVER_END) {
            return 1.0f;
        }
        double u = clamp01((elapsed - HOVER_END) / (TOTAL_DURATION - HOVER_END));
        return (float) lerp(1.0, 0.08, u);
    }

    /**
     * Aktualizuje czas cutscenki.
     * Zwraca true wyłącznie gdy zakończyło się intro (ewakuacja przechodzi płynnie w zapętlony lot zwycięstwa).
     */
    public boolean update(double dt) {
        if (!active) {
            return false;
        }
        elapsed += dt;
        if (extractionMode) {
            if (!enteredVictoryFlight && elapsed >= EXT_LIFTOFF_END) {
                enteredVictoryFlight = true;
                justEnteredVictoryFlight = true;
            }
            return false;
        }
        if (elapsed >= TOTAL_DURATION) {
            active = false;
            return true;
        }
        return false;
    }

    /**
     * Rysuje Akt I (pełnoekranowy nocny lot bokiem + napisy MGSV).
     */
    public void drawSideViewScene(Graphics2D g2d, int mapWidth, int mapHeight, SpriteManager sprites) {
        Object oldAA = g2d.getRenderingHint(RenderingHints.KEY_ANTIALIASING);
        g2d.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

        // 1. Gradient nocnego nieba
        GradientPaint sky = new GradientPaint(0, 0, new Color(5, 10, 20), 0, mapHeight, new Color(24, 42, 56));
        g2d.setPaint(sky);
        g2d.fillRect(0, 0, mapWidth, mapHeight);

        // Księżyc z lekką poświatą
        g2d.setColor(new Color(180, 210, 235, 25));
        g2d.fillOval(680, 44, 100, 100);
        g2d.setColor(new Color(220, 235, 245, 55));
        g2d.fillOval(700, 64, 60, 60);
        g2d.setColor(new Color(235, 242, 248, 220));
        g2d.fillOval(712, 76, 36, 36);

        // 2. Migoczące gwiazdy
        for (int i = 0; i < STARS.length; i++) {
            int sx = STARS[i][0];
            int sy = STARS[i][1];
            int sz = STARS[i][2];
            int alpha = (int) (130 + 115 * Math.sin(elapsed * 3.0 + i * 1.7));
            g2d.setColor(new Color(220, 235, 255, Math.max(40, Math.min(255, alpha))));
            g2d.fillRect(sx, sy, sz, sz);
        }

        // 3. Paralaksa dalekich gór i wież bazy wojskowej
        drawParallaxMountains(g2d, mapWidth, mapHeight, elapsed * 24.0, 290, 75, new Color(14, 24, 34));
        drawParallaxMountains(g2d, mapWidth, mapHeight, elapsed * 54.0, 332, 58, new Color(10, 18, 24));
        drawDistantBaseLights(g2d, mapWidth, elapsed * 54.0);

        // 4. Przesuwające się chmury (tył)
        drawClouds(g2d, mapWidth, elapsed * 75.0, 0.22f, 125);

        // 5. Helikopter z profilu (z naszym Snake'em w otwartych drzwiach!)
        double bobY = Math.sin(elapsed * 2.5) * 8.0;
        double swayX = Math.cos(elapsed * 1.3) * 6.0;
        double pitch = Math.toRadians(-3.5 + Math.sin(elapsed * 2.1) * 1.8);
        drawSideHelicopter(g2d, 565.0 + swayX, 212.0 + bobY, pitch, sprites, false);

        // 6. Przednia warstwa chmur (lekka mgiełka przelatująca przed kadłubem)
        drawClouds(g2d, mapWidth, elapsed * 145.0, 0.14f, 275);

        // 7. Napisy początkowe w stylu MGSV / Hideo Kojima
        drawMgsvCredits(g2d);

        // 8. Pasy filmowe (letterbox) + podpowiedź pominięcia
        drawLetterbox(g2d, mapWidth, mapHeight, 44);

        // 9. Płynne wyciemnienie na końcu Aktu I (20.45 - 21.0 s) i rozjaśnienie na początku (0.0 - 0.7 s)
        if (elapsed > ACT1_END - 0.55) {
            float fade = (float) Math.min(1.0, (elapsed - (ACT1_END - 0.55)) / 0.55);
            g2d.setColor(new Color(0, 0, 0, (int) (fade * 255)));
            g2d.fillRect(0, 0, mapWidth, mapHeight);
        } else if (elapsed < 0.70) {
            float fade = (float) Math.max(0.0, 1.0 - elapsed / 0.70);
            g2d.setColor(new Color(0, 0, 0, (int) (fade * 255)));
            g2d.fillRect(0, 0, mapWidth, mapHeight);
        }

        g2d.setRenderingHint(RenderingHints.KEY_ANTIALIASING, oldAA);
    }

    /**
     * Rysuje przelot z widoku z góry nad mapą [0,0] Lądowisko:
     * - tryb intro (Akt II): zniżanie, podmuch wiatru, zrzut Snake'a i odlot
     * - tryb ewakuacji: przylot IO-1 po Snake'a z Tajnymi Danymi, wejście na pokład i odlot
     */
    public void drawTopDownDropOverlay(Graphics2D g2d, int mapWidth, int mapHeight) {
        Object oldAA = g2d.getRenderingHint(RenderingHints.KEY_ANTIALIASING);
        g2d.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

        double phaseStart = extractionMode ? 0.0 : ACT1_END;
        double descentEnd = extractionMode ? EXT_DESCENT_END : DESCENT_END;
        double hoverEnd = extractionMode ? EXT_HOVER_END : HOVER_END;
        double totalEnd = extractionMode ? EXT_LIFTOFF_END : TOTAL_DURATION;

        double heliX;
        double heliY;
        double altitude; // 0.0 = tuż nad ziemią, 1.0 = wysoko na niebie
        double headingRad;

        if (elapsed < descentEnd) {
            double u = clamp01((elapsed - phaseStart) / (descentEnd - phaseStart));
            double ease = 1.0 - Math.pow(1.0 - u, 3.0);
            heliX = lerp(-120.0, HELIPAD_X, ease);
            heliY = lerp(-70.0, HELIPAD_Y, ease);
            altitude = lerp(0.85, 0.05, ease);
            headingRad = lerp(Math.toRadians(32.0), Math.toRadians(-12.0), ease);
        } else if (elapsed < hoverEnd) {
            double hoverT = elapsed - descentEnd;
            heliX = HELIPAD_X + Math.sin(hoverT * 5.0) * 2.5;
            heliY = HELIPAD_Y + Math.cos(hoverT * 4.2) * 2.0;
            altitude = 0.05;
            headingRad = Math.toRadians(-12.0 + Math.sin(hoverT * 3.0) * 2.0);
        } else {
            double u = clamp01((elapsed - hoverEnd) / (totalEnd - hoverEnd));
            double ease = Math.pow(u, 2.2);
            heliX = lerp(HELIPAD_X, mapWidth + 180.0, ease);
            heliY = lerp(HELIPAD_Y, -140.0, ease);
            altitude = lerp(0.05, 1.0, ease);
            headingRad = lerp(Math.toRadians(-12.0), Math.toRadians(-34.0), clamp01(u * 1.4));
        }

        // Podmuch powietrza / pierścienie kurzu na lądowisku 'H' przy niskiej wysokości
        if (altitude < 0.45) {
            float dustStrength = (float) ((0.45 - altitude) / 0.45);
            for (int i = 0; i < 3; i++) {
                double phase = (elapsed * 1.8 + i * 0.33) % 1.0;
                double radius = 22.0 + phase * 68.0;
                float alpha = (float) ((1.0 - phase) * 0.32 * dustStrength);
                g2d.setColor(new Color(210, 220, 215, (int) (alpha * 255)));
                Stroke oldStroke = g2d.getStroke();
                g2d.setStroke(new BasicStroke(2.0f));
                g2d.draw(new Ellipse2D.Double(HELIPAD_X - radius, HELIPAD_Y - radius, radius * 2, radius * 2));
                g2d.setStroke(oldStroke);
            }
        }

        // Rysowanie śmigłowca z góry (cień + kadłub + wirnik przez AffineTransform)
        drawTopDownHelicopter(g2d, heliX, heliY, altitude, headingRad);

        if (extractionMode) {
            // Baner ewakuacji IO-1
            float alpha = computeFadeAlpha(elapsed, 0.25, EXT_LIFTOFF_END - 0.35, 0.40, 0.45);
            if (alpha > 0.01f) {
                Composite oldComp = g2d.getComposite();
                g2d.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, alpha));
                g2d.setColor(new Color(0, 0, 0, 155));
                g2d.fillRoundRect(26, 56, 330, 50, 6, 6);
                g2d.setColor(new Color(90, 235, 140));
                g2d.fillRect(26, 56, 4, 50);
                g2d.setFont(new Font("Monospaced", Font.BOLD, 12));
                g2d.drawString("EXTRACTION // IO-1 ON STATION", 38, 74);
                g2d.setColor(Color.WHITE);
                g2d.setFont(new Font("Arial", Font.BOLD, 16));
                String status = (elapsed < EXT_BOARD_TIME)
                        ? "TAJNE DANE ZABEZPIECZONE - PODCHODZENIE"
                        : "SNAKE NA POKLADZIE - ODLOT Z BAZY!";
                g2d.drawString(status, 38, 96);
                g2d.setComposite(oldComp);
            }

            // Pasy filmowe wjeżdżające na starcie ewakuacji
            int barHeight = (int) Math.round(44.0 * clamp01(elapsed / 0.55));
            if (barHeight > 0) {
                drawLetterbox(g2d, mapWidth, mapHeight, barHeight);
            }

            // Płynne wyciemnienie do lotu powrotnego o świcie pod koniec odlotu
            if (elapsed > EXT_LIFTOFF_END - 0.55) {
                float fade = (float) clamp01((elapsed - (EXT_LIFTOFF_END - 0.55)) / 0.55);
                g2d.setColor(new Color(0, 0, 0, (int) (fade * 255)));
                g2d.fillRect(0, 0, mapWidth, mapHeight);
            }
        } else {
            // Napis końcowy MGSV w lewym górnym rogu (zanikający podczas zrzutu)
            if (elapsed < 24.75) {
                float alpha = computeFadeAlpha(elapsed, ACT1_END + 0.25, 24.75, 0.55, 0.65);
                if (alpha > 0.01f) {
                    Composite oldComp = g2d.getComposite();
                    g2d.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, alpha));
                    g2d.setColor(new Color(0, 0, 0, 145));
                    g2d.fillRoundRect(26, 56, 290, 50, 6, 6);
                    g2d.setColor(new Color(210, 175, 70));
                    g2d.fillRect(26, 56, 4, 50);
                    g2d.setFont(new Font("Monospaced", Font.BOLD, 12));
                    g2d.drawString("DROP ZONE // LADOWISKO", 38, 74);
                    g2d.setColor(Color.WHITE);
                    g2d.setFont(new Font("Arial", Font.BOLD, 17));
                    g2d.drawString("DIRECTED BY MARCIN STARZYK", 38, 96);
                    g2d.setComposite(oldComp);
                }
            }

            // Czarne pasy filmowe zsuwające się płynnie pod koniec odlotu (24.9 - 26.0 s)
            int barHeight = 44;
            if (elapsed > TOTAL_DURATION - 1.1) {
                double u = clamp01((elapsed - (TOTAL_DURATION - 1.1)) / 1.1);
                barHeight = (int) Math.round(44.0 * (1.0 - u * u));
            }
            if (barHeight > 0) {
                drawLetterbox(g2d, mapWidth, mapHeight, barHeight);
            }

            // Płynne rozjaśnienie na starcie Aktu II (21.0 - 21.5 s)
            if (elapsed < ACT1_END + 0.50) {
                float fade = (float) Math.max(0.0, 1.0 - (elapsed - ACT1_END) / 0.50);
                g2d.setColor(new Color(0, 0, 0, (int) (fade * 255)));
                g2d.fillRect(0, 0, mapWidth, mapHeight);
            }
        }

        g2d.setRenderingHint(RenderingHints.KEY_ANTIALIASING, oldAA);
    }

    /**
     * Rysuje filmowy lot powrotny o świcie (zamiast statycznego ekranu WYGRANA!):
     * wschodzące słońce, ciepłe chmury i góry w paralaksie, helikopter IO-1 ze Snake'em trzymającym
     * Tajne Dane, napis MISSION COMPLETE, statystyki misji z rangą MGS (S/A/B/C) i przycisk ZAGRAJ PONOWNIE.
     */
    public void drawVictoryFlightScene(Graphics2D g2d, int mapWidth, int mapHeight, SpriteManager sprites,
                                       double mouseWorldX, double mouseWorldY, boolean mouseInPanel) {
        Object oldAA = g2d.getRenderingHint(RenderingHints.KEY_ANTIALIASING);
        g2d.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

        double vt = Math.max(0.0, elapsed - EXT_LIFTOFF_END);

        // 1. Niebo wschodu słońca (kontrast z nocnym intrem!)
        LinearGradientPaint dawnSky = new LinearGradientPaint(
                0, 44, 0, mapHeight - 44,
                new float[]{0.0f, 0.36f, 0.72f, 1.0f},
                new Color[]{
                        new Color(22, 30, 56),
                        new Color(88, 52, 76),
                        new Color(214, 112, 62),
                        new Color(246, 192, 102)
                }
        );
        g2d.setPaint(dawnSky);
        g2d.fillRect(0, 0, mapWidth, mapHeight);

        // Wschodzące słońce nad horyzontem (po prawej)
        int sunX = 685;
        int sunY = 258;
        g2d.setColor(new Color(255, 200, 110, 40));
        g2d.fillOval(sunX - 105, sunY - 105, 210, 210);
        g2d.setColor(new Color(255, 218, 130, 75));
        g2d.fillOval(sunX - 65, sunY - 65, 130, 130);
        g2d.setColor(new Color(255, 240, 185, 235));
        g2d.fillOval(sunX - 34, sunY - 34, 68, 68);

        // 2. Ciepłe góry w paralaksie
        drawParallaxMountains(g2d, mapWidth, mapHeight, vt * 22.0, 296, 68, new Color(56, 36, 54));
        drawParallaxMountains(g2d, mapWidth, mapHeight, vt * 48.0, 342, 54, new Color(34, 24, 38));

        // 3. Złote chmury (tył)
        drawTintedClouds(g2d, mapWidth, vt * 65.0, 0.25f, 118, new Color(255, 205, 150));

        // 4. Helikopter IO-1 lecący w stronę wschodu słońca (ze Snake'em i Tajnymi Danymi!)
        double bobY = Math.sin(vt * 2.4) * 7.5;
        double swayX = Math.cos(vt * 1.2) * 5.0;
        double pitch = Math.toRadians(-2.5 + Math.sin(vt * 2.0) * 1.6);
        drawSideHelicopter(g2d, 598.0 + swayX, 194.0 + bobY, pitch, sprites, true);

        // 5. Przednia mgiełka chmur
        drawTintedClouds(g2d, mapWidth, vt * 125.0, 0.14f, 272, new Color(255, 220, 175));

        // 6. Karta MISSION COMPLETE + statystyki MGS + ranga S/A/B/C
        float panelAlpha = (float) clamp01((vt - 0.30) / 0.65);
        if (panelAlpha > 0.01f) {
            Composite oldComp = g2d.getComposite();
            g2d.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, panelAlpha));

            int bx = 46;
            // Nagłówek MGSV
            g2d.setColor(new Color(255, 210, 85));
            g2d.fillRect(bx - 12, 66, 4, 54);
            g2d.setFont(new Font("Monospaced", Font.BOLD, 12));
            g2d.drawString("OPERATION: SHADOW FACILITY // IO-1 EXTRACTED", bx, 80);

            g2d.setFont(new Font("Arial", Font.BOLD, 31));
            g2d.setColor(new Color(0, 0, 0, 165));
            g2d.drawString("MISSION COMPLETE", bx + 2, 114);
            g2d.setColor(Color.WHITE);
            g2d.drawString("MISSION COMPLETE", bx, 112);
            g2d.setColor(new Color(255, 255, 255, 130));
            g2d.fillRect(bx, 122, 336, 1);

            // Panel wyników i rangi MGS
            g2d.setColor(new Color(14, 18, 28, 195));
            g2d.fillRoundRect(bx, 136, 336, 146, 10, 10);
            g2d.setColor(new Color(255, 210, 95, 160));
            g2d.drawRoundRect(bx, 136, 336, 146, 10, 10);

            int totalSec = (int) Math.round(missionTimeSec);
            String timeStr = String.format("%02d:%02d", totalSec / 60, totalSec % 60);

            g2d.setFont(new Font("Monospaced", Font.BOLD, 13));
            g2d.setColor(new Color(195, 210, 220));
            g2d.drawString("CZAS MISJI:", bx + 16, 164);
            g2d.drawString("ALARMY (ALERT):", bx + 16, 192);
            g2d.drawString("STRAZNICY:", bx + 16, 220);
            g2d.drawString("POZOSTALE HP:", bx + 16, 248);

            g2d.setColor(Color.WHITE);
            g2d.drawString(timeStr, bx + 154, 164);
            g2d.setColor(alertCount == 0 ? new Color(110, 250, 145) : new Color(255, 170, 90));
            g2d.drawString(String.valueOf(alertCount), bx + 154, 192);
            g2d.setColor(Color.WHITE);
            g2d.drawString(String.valueOf(guardsNeutralized), bx + 154, 220);
            g2d.setColor(remainingHp >= 60 ? new Color(110, 250, 145) : new Color(255, 195, 90));
            g2d.drawString(remainingHp + " / 100", bx + 154, 248);

            // Pionowy separator + Ranga MGS po prawej stronie karty
            g2d.setColor(new Color(255, 255, 255, 55));
            g2d.drawLine(bx + 226, 150, bx + 226, 268);

            String rank;
            String codename;
            Color rankColor;
            if (alertCount == 0 && missionTimeSec <= 90.0) {
                rank = "S";
                codename = "FOXHOUND";
                rankColor = new Color(255, 218, 72);
            } else if (alertCount <= 1) {
                rank = "A";
                codename = "EAGLE";
                rankColor = new Color(105, 245, 150);
            } else if (alertCount <= 3) {
                rank = "B";
                codename = "PANTHER";
                rankColor = new Color(105, 205, 255);
            } else {
                rank = "C";
                codename = "SHARK";
                rankColor = new Color(255, 148, 85);
            }

            g2d.setFont(new Font("Monospaced", Font.BOLD, 12));
            g2d.setColor(new Color(200, 210, 215));
            g2d.drawString("RANK", bx + 266, 162);

            g2d.setFont(new Font("Arial", Font.BOLD, 64));
            g2d.setColor(new Color(0, 0, 0, 160));
            g2d.drawString(rank, bx + 260, 228);
            g2d.setColor(rankColor);
            g2d.drawString(rank, bx + 258, 226);

            g2d.setFont(new Font("Monospaced", Font.BOLD, 13));
            FontMetrics fmCode = g2d.getFontMetrics();
            int codeX = bx + 281 - fmCode.stringWidth(codename) / 2;
            g2d.drawString(codename, codeX, 256);

            // Podpis reżysera pod kartą wyników
            g2d.setFont(new Font("Monospaced", Font.BOLD, 12));
            g2d.setColor(new Color(255, 232, 170));
            g2d.drawString("DIRECTED BY MARCIN STARZYK  //  THANK YOU FOR PLAYING", bx, 308);

            g2d.setComposite(oldComp);
        }

        // 7. Przycisk ZAGRAJ PONOWNIE (pojawia się płynnie po 1.0 s lotu)
        if (isReplayButtonReady()) {
            float btnAlpha = (float) clamp01((vt - 1.0) / 0.45);
            Composite oldComp = g2d.getComposite();
            g2d.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, btnAlpha));

            boolean hovered = mouseInPanel && replayButtonRect.contains(mouseWorldX, mouseWorldY);
            g2d.setColor(hovered ? new Color(68, 210, 125) : new Color(42, 165, 92));
            g2d.fillRoundRect(replayButtonRect.x, replayButtonRect.y, replayButtonRect.width, replayButtonRect.height, 12, 12);
            g2d.setColor(Color.WHITE);
            g2d.drawRoundRect(replayButtonRect.x, replayButtonRect.y, replayButtonRect.width, replayButtonRect.height, 12, 12);

            g2d.setFont(new Font("Arial", Font.BOLD, 16));
            String btnLabel = "ZAGRAJ PONOWNIE [R]";
            FontMetrics fm = g2d.getFontMetrics();
            int tx = replayButtonRect.x + (replayButtonRect.width - fm.stringWidth(btnLabel)) / 2;
            int ty = replayButtonRect.y + (replayButtonRect.height + fm.getAscent() - fm.getDescent()) / 2;
            g2d.drawString(btnLabel, tx, ty);

            g2d.setComposite(oldComp);
        }

        // 8. Czarne pasy filmowe (bez napisu POMIN — zamiast tego info o restarcie)
        g2d.setColor(Color.BLACK);
        g2d.fillRect(0, 0, mapWidth, 44);
        g2d.fillRect(0, mapHeight - 44, mapWidth, 44);
        g2d.setFont(new Font("Monospaced", Font.PLAIN, 12));
        g2d.setColor(new Color(185, 195, 190));
        String hint = "[R / KLIKNIJ ZAGRAJ PONOWNIE - NOWA MISJA]";
        int hw = g2d.getFontMetrics().stringWidth(hint);
        g2d.drawString(hint, mapWidth - hw - 18, mapHeight - 18);

        // 9. Płynne rozjaśnienie po odlocie z Lądowiska 'H'
        if (vt < 0.65) {
            float fade = (float) Math.max(0.0, 1.0 - vt / 0.65);
            g2d.setColor(new Color(0, 0, 0, (int) (fade * 255)));
            g2d.fillRect(0, 0, mapWidth, mapHeight);
        }

        g2d.setRenderingHint(RenderingHints.KEY_ANTIALIASING, oldAA);
    }

    private void drawTintedClouds(Graphics2D g2d, int width, double scroll, float alpha, int baseY, Color color) {
        Composite old = g2d.getComposite();
        g2d.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, alpha));
        g2d.setColor(color);
        for (int i = 0; i < 5; i++) {
            double cx = ((i * 230 - (scroll % 1150)) + 1150) % 1150 - 150;
            int cy = baseY + (i % 3) * 32;
            g2d.fillOval((int) cx, cy, 150, 28);
            g2d.fillOval((int) cx + 35, cy - 12, 95, 26);
        }
        g2d.setComposite(old);
    }

    // ==================== ELEMENTY AKTU I ====================

    private void drawParallaxMountains(Graphics2D g2d, int width, int height, double scroll, int baseY, int peakAmp, Color color) {
        Path2D.Double path = new Path2D.Double();
        path.moveTo(0, height);
        int step = 28;
        for (int x = 0; x <= width + step; x += step) {
            double wx = x + scroll;
            double h = Math.sin(wx * 0.0085) * (peakAmp * 0.55)
                    + Math.cos(wx * 0.021) * (peakAmp * 0.30)
                    + Math.sin(wx * 0.043) * (peakAmp * 0.15);
            path.lineTo(x, baseY - Math.abs(h));
        }
        path.lineTo(width, height);
        path.closePath();
        g2d.setColor(color);
        g2d.fill(path);
    }

    private void drawDistantBaseLights(Graphics2D g2d, int width, double scroll) {
        boolean blinkOn = ((int) (elapsed * 3.0) % 2) == 0;
        for (int i = 0; i < 4; i++) {
            double wx = (i * 290 - (scroll % 1160) + 1160) % 1160 - 80;
            int ix = (int) wx;
            if (ix < -20 || ix > width + 20) continue;
            // Sylwetka masztu radarowego na wzgórzu
            g2d.setColor(new Color(18, 28, 34));
            g2d.fillRect(ix, 278, 3, 52);
            g2d.drawLine(ix - 8, 294, ix + 10, 294);
            // Migające czerwone światło ostrzegawcze
            if (blinkOn) {
                g2d.setColor(new Color(255, 50, 40, 90));
                g2d.fillOval(ix - 5, 272, 13, 13);
                g2d.setColor(new Color(255, 85, 70));
                g2d.fillOval(ix - 1, 276, 5, 5);
            }
        }
    }

    private void drawClouds(Graphics2D g2d, int width, double scroll, float alpha, int baseY) {
        Composite old = g2d.getComposite();
        g2d.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, alpha));
        g2d.setColor(new Color(145, 175, 195));
        for (int i = 0; i < 5; i++) {
            double cx = ((i * 230 - (scroll % 1150)) + 1150) % 1150 - 150;
            int cy = baseY + (i % 3) * 32;
            g2d.fillOval((int) cx, cy, 150, 28);
            g2d.fillOval((int) cx + 35, cy - 12, 95, 26);
        }
        g2d.setComposite(old);
    }

    private void drawSideHelicopter(Graphics2D g2d, double cx, double cy, double pitchRad,
                                    SpriteManager sprites, boolean holdingData) {
        AffineTransform oldTx = g2d.getTransform();
        g2d.translate(cx, cy);
        g2d.rotate(pitchRad);

        // Stożek reflektora przeszukującego w dół przed dziobem (w nocy podczas intra)
        if (!holdingData) {
            Polygon beam = new Polygon(
                    new int[]{-68, -230, -145},
                    new int[]{18, 135, 145},
                    3
            );
            g2d.setPaint(new GradientPaint(-68, 18, new Color(220, 240, 255, 75), -190, 140, new Color(180, 220, 255, 0)));
            g2d.fillPolygon(beam);
        }

        // Płozy / podwozie
        g2d.setColor(new Color(24, 30, 28));
        Stroke oldStroke = g2d.getStroke();
        g2d.setStroke(new BasicStroke(3.5f));
        g2d.drawLine(-42, 32, 48, 32);
        g2d.drawLine(-42, 32, -52, 26);
        g2d.drawLine(-24, 20, -28, 32);
        g2d.drawLine(24, 20, 28, 32);
        g2d.setStroke(oldStroke);

        // Belka ogonowa (w prawo) + statecznik pionowy
        Polygon tailBoom = new Polygon(
                new int[]{46, 152, 156, 46},
                new int[]{-12, -10, 2, 12},
                4
        );
        g2d.setColor(new Color(44, 54, 48));
        g2d.fillPolygon(tailBoom);
        g2d.setColor(new Color(22, 28, 24));
        g2d.drawPolygon(tailBoom);

        // Płetwa ogonowa
        Polygon tailFin = new Polygon(
                new int[]{136, 158, 168, 148},
                new int[]{-8, -42, -40, 2},
                4
        );
        g2d.setColor(new Color(38, 48, 42));
        g2d.fillPolygon(tailFin);
        g2d.setColor(new Color(20, 26, 22));
        g2d.drawPolygon(tailFin);

        // Obracający się wirnik ogonowy (AffineTransform!)
        AffineTransform tailTx = g2d.getTransform();
        g2d.translate(154, -22);
        g2d.rotate(elapsed * 28.0);
        g2d.setColor(new Color(180, 195, 190, 90));
        g2d.fillOval(-15, -15, 30, 30);
        g2d.setColor(new Color(30, 34, 32));
        g2d.fillRect(-16, -2, 32, 4);
        g2d.fillRect(-2, -16, 4, 32);
        g2d.setTransform(tailTx);

        // Czerwone światło ostrzegawcze na ogonie
        if (((int) (elapsed * 4.0) % 2) == 0) {
            g2d.setColor(new Color(255, 45, 45, 110));
            g2d.fillOval(154, -48, 16, 16);
            g2d.setColor(new Color(255, 95, 85));
            g2d.fillOval(159, -43, 6, 6);
        }

        // Główny kadłub śmigłowca (UH-60 / Pequod vibe)
        Polygon hull = new Polygon(
                new int[]{-86, -64, -36, 44, 62, 54, -56, -82},
                new int[]{8, -14, -24, -24, -10, 20, 22, 18},
                8
        );
        g2d.setColor(new Color(48, 60, 52));
        g2d.fillPolygon(hull);
        // Górny pasek odblasku na kadłubie
        g2d.setColor(new Color(68, 84, 72));
        g2d.fillRect(-34, -22, 74, 6);
        g2d.setColor(new Color(20, 26, 22));
        g2d.drawPolygon(hull);

        // Osłona silnika i głowica wirnika
        g2d.setColor(new Color(34, 42, 38));
        g2d.fill(new RoundRectangle2D.Double(-18, -32, 46, 12, 6, 6));
        g2d.fillRect(0, -44, 8, 14);

        // Szyba kokpitu (po lewej — helikopter leci w lewo!)
        Polygon windshield = new Polygon(
                new int[]{-76, -54, -34, -34, -68},
                new int[]{4, -14, -16, 2, 6},
                5
        );
        g2d.setColor(new Color(45, 115, 130, 220));
        g2d.fillPolygon(windshield);
        g2d.setColor(new Color(145, 225, 235, 130));
        g2d.drawLine(-68, 0, -44, -13);
        g2d.setColor(new Color(20, 28, 26));
        g2d.drawPolygon(windshield);

        // Otwarte boczne drzwi transportowe z ciepłym światłem kabiny + SIEDZĄCY SNAKE NA PROGU!
        g2d.setColor(new Color(24, 20, 14));
        g2d.fillRect(-14, -14, 42, 30);
        g2d.setPaint(new GradientPaint(-14, -14, new Color(255, 175, 70, 95), -14, 16, new Color(255, 140, 40, 20)));
        g2d.fillRect(-13, -13, 40, 28);

        // Rama drzwi + odsunięte drzwi z boku (pod nogami Snake'a, żeby buty zwisały na zewnątrz progu!)
        g2d.setColor(new Color(24, 30, 26));
        g2d.drawRect(-14, -14, 42, 30);
        g2d.setColor(new Color(56, 68, 60));
        g2d.fillRect(30, -13, 18, 28);
        g2d.setColor(new Color(26, 32, 28));
        g2d.drawRect(30, -13, 18, 28);

        // Dedykowana poza siedzącego Naked Snake'a (nogi zwisające na krawędzi drzwi + powiewająca bandana!)
        drawSeatedSnakeInDoor(g2d, sprites, holdingData);

        // Oznaczenie taktyczne na ogonie ("IO-1")
        g2d.setFont(new Font("Monospaced", Font.BOLD, 10));
        g2d.setColor(new Color(185, 195, 165, 200));
        g2d.drawString("IO-1", 72, -1);

        // Główny wirnik (efekt rozmycia + szybko oscylujące łopaty)
        g2d.setColor(new Color(185, 205, 200, 55));
        g2d.fillOval(-136, -48, 280, 10);
        double bladeSpan = 135.0 * Math.abs(Math.cos(elapsed * 26.0));
        g2d.setColor(new Color(25, 30, 28));
        g2d.fillRect((int) (4 - bladeSpan), -45, (int) (bladeSpan * 2), 4);
        g2d.setColor(new Color(195, 210, 200, 170));
        g2d.fillRect((int) (4 - bladeSpan * 0.85), -44, (int) (bladeSpan * 1.7), 1);

        g2d.setTransform(oldTx);
    }

    /**
     * Rysuje Naked Snake'a siedzącego spokojnie na krawędzi otwartych drzwi IO-1 (styl MGSV):
     * nieruchomy tułów, nogi w butach bojowych zwisające nad płozą oraz powiewające na wietrze wstęgi bandany.
     */
    private void drawSeatedSnakeInDoor(Graphics2D g2d, SpriteManager sprites, boolean holdingData) {
        Color outline = new Color(18, 22, 18);
        Color camo = new Color(82, 104, 66);
        Color camoDark = new Color(46, 60, 38);
        Color gear = new Color(36, 42, 36);
        Color skin = new Color(224, 174, 134);
        Color hair = new Color(76, 51, 32);
        Color beard = new Color(58, 39, 25);
        Color bandana = new Color(64, 104, 54);
        Color bandanaLight = new Color(102, 148, 86);
        Color boot = new Color(28, 30, 28);

        // Delikatny ruch stóp od pędu powietrza (bez chodzenia!)
        int footSway = (int) Math.round(Math.sin(elapsed * 3.2) * 1.0);
        // Dynamiczne falowanie wstęg bandany na silnym wietrze od wirnika
        double w1 = Math.sin(elapsed * 10.5) * 2.2;
        double w2 = Math.cos(elapsed * 9.0) * 2.0;

        // 1. Powiewające wstęgi bandany (w prawo za głową, bo śmigłowiec leci w lewo!)
        Stroke oldStroke = g2d.getStroke();
        g2d.setStroke(new BasicStroke(3.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g2d.setColor(outline);
        g2d.drawLine(14, -7, 22, (int) (-8 + w1));
        g2d.drawLine(14, -4, 21, (int) (-3 + w2));
        g2d.setStroke(new BasicStroke(2.0f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g2d.setColor(bandana);
        g2d.drawLine(14, -7, 22, (int) (-8 + w1));
        g2d.setColor(bandanaLight);
        g2d.drawLine(14, -4, 21, (int) (-3 + w2));
        g2d.setStroke(oldStroke);

        // 2. Zwisające nogi na krawędzi progu drzwi (nad płozą śmigłowca!)
        // Uda oparte na progu
        g2d.setColor(outline);
        g2d.fillRoundRect(-1, 9, 13, 6, 3, 3);
        g2d.setColor(camo);
        g2d.fillRoundRect(0, 10, 11, 4, 2, 2);
        // Tylna łydka + but zwisający na zewnątrz (y = 14..27)
        g2d.setColor(outline);
        g2d.fillRect(-3 + footSway, 13, 6, 10);
        g2d.setColor(camoDark);
        g2d.fillRect(-2 + footSway, 14, 4, 8);
        g2d.setColor(boot);
        g2d.fillRoundRect(-5 + footSway, 21, 7, 5, 2, 2);
        // Przednia łydka + but zwisający na zewnątrz
        g2d.setColor(outline);
        g2d.fillRect(2 - footSway, 13, 6, 11);
        g2d.setColor(camo);
        g2d.fillRect(3 - footSway, 14, 4, 9);
        g2d.setColor(boot);
        g2d.fillRoundRect(0 - footSway, 22, 8, 5, 2, 2);

        // 3. Nieruchomy tułów w mundurze Tiger Stripe + szelki taktyczne STABO
        g2d.setColor(outline);
        g2d.fillRoundRect(3, -1, 12, 13, 4, 4);
        g2d.setColor(camo);
        g2d.fillRoundRect(4, 0, 10, 11, 3, 3);
        g2d.setColor(camoDark);
        g2d.fillRect(5, 3, 7, 2);
        g2d.setColor(gear);
        g2d.fillRect(8, 0, 2, 10);  // szelka
        g2d.fillRect(4, 9, 10, 2);  // pas

        // Ramię spoczywające na kolanie (albo trzymające Tajne Dane!)
        g2d.setColor(outline);
        g2d.fillRoundRect(2, 2, 7, 9, 3, 3);
        g2d.setColor(camo);
        g2d.fillRoundRect(3, 3, 5, 6, 2, 2);
        g2d.setColor(gear);
        g2d.fillRect(2, 8, 5, 3); // rękawica

        if (holdingData) {
            // Świecące Tajne Dane trzymane na kolanach podczas lotu powrotnego!
            Object oldInterp = g2d.getRenderingHint(RenderingHints.KEY_INTERPOLATION);
            g2d.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g2d.drawImage(sprites.getItemSprite(), -7, 1, 13, 13, null);
            if (oldInterp != null) {
                g2d.setRenderingHint(RenderingHints.KEY_INTERPOLATION, oldInterp);
            }
        }

        // 4. Głowa Naked Snake'a profilem (patrzy w lewo, w kierunek lotu!)
        g2d.setColor(outline);
        g2d.fillRoundRect(3, -12, 12, 12, 4, 4);
        // Twarz
        g2d.setColor(skin);
        g2d.fillRect(4, -9, 9, 8);
        // Włosy (góra + mullet z tyłu)
        g2d.setColor(hair);
        g2d.fillRect(4, -11, 10, 3);
        g2d.fillRect(10, -8, 4, 8);
        // Broda i surowy wzrok
        g2d.setColor(beard);
        g2d.fillRect(4, -4, 6, 3);
        g2d.setColor(outline);
        g2d.fillRect(5, -6, 2, 1);
        // Ikoniczna oliwkowa bandana MGS3 na czole
        g2d.setColor(bandana);
        g2d.fillRect(3, -9, 12, 3);
        g2d.setColor(bandanaLight);
        g2d.fillRect(4, -9, 10, 1);
    }

    private void drawMgsvCredits(Graphics2D g2d) {
        // 5 powolnych, filmowych kart w kultowym stylu MGSV / Hideo Kojima (~4.0 s na każdą kartę)
        drawCreditCard(g2d, 0.60, 4.55, "EPISODE 01", "SHADOW FACILITY", "INFILTRATION OPERATION", true);
        drawCreditCard(g2d, 4.65, 8.60, "STARRING", "NAKED SNAKE", null, false);
        drawCreditCard(g2d, 8.70, 12.65, "GUEST STARRING", "THE BASE GUARD UNIT", "AND SECURITY CAMERAS", false);
        drawCreditCard(g2d, 12.75, 16.70, "PRODUCED & DESIGNED BY", "MARCIN STARZYK", null, false);
        drawCreditCard(g2d, 16.80, 20.75, "DIRECTED BY", "MARCIN STARZYK", "A TACTICAL ESPIONAGE ACTION", true);
    }

    private void drawCreditCard(Graphics2D g2d, double start, double end,
                                String role, String title, String subtitle, boolean highlight) {
        if (elapsed < start || elapsed > end) {
            return;
        }
        // Powolne pojawianie (0.85 s), długie wyraźne zatrzymanie (~2.15 s) i powolne zanikanie (0.95 s)
        float alpha = computeFadeAlpha(elapsed, start, end, 0.85, 0.95);
        if (alpha <= 0.01f) {
            return;
        }

        // Wolny, płynny wjazd z lewej w stylu MGSV
        double enterU = clamp01((elapsed - start) / 0.95);
        int slideX = (int) Math.round((1.0 - Math.pow(1.0 - enterU, 3.0)) * -22.0);
        int baseX = 52 + slideX;
        int baseY = 186;

        Composite oldComp = g2d.getComposite();
        g2d.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, alpha));

        // Cienka pionowa linia akcentu
        g2d.setColor(highlight ? new Color(225, 185, 70) : new Color(150, 180, 155));
        g2d.fillRect(baseX - 12, baseY - 20, 3, subtitle != null ? 74 : 52);

        // Etykieta roli (mały wojskowy monospace)
        g2d.setFont(new Font("Monospaced", Font.BOLD, 13));
        g2d.setColor(highlight ? new Color(235, 200, 95) : new Color(185, 205, 195));
        g2d.drawString(role, baseX, baseY - 6);

        // Główny tytuł z miękkim cieniem
        Font titleFont = new Font("Arial", Font.BOLD, highlight ? 28 : 25);
        g2d.setFont(titleFont);
        g2d.setColor(new Color(0, 0, 0, 170));
        g2d.drawString(title, baseX + 2, baseY + 28);
        g2d.setColor(Color.WHITE);
        g2d.drawString(title, baseX, baseY + 26);

        // Cienka pozioma kreska pod tytułem
        g2d.setColor(new Color(255, 255, 255, 110));
        g2d.fillRect(baseX, baseY + 34, 240, 1);

        if (subtitle != null) {
            g2d.setFont(new Font("Monospaced", Font.PLAIN, 12));
            g2d.setColor(new Color(200, 215, 220));
            g2d.drawString(subtitle, baseX, baseY + 52);
        }

        g2d.setComposite(oldComp);
    }

    // ==================== ELEMENTY AKTU II (WIDOK Z GÓRY) ====================

    private void drawTopDownHelicopter(Graphics2D g2d, double x, double y, double altitude, double headingRad) {
        double scale = 1.0 + altitude * 0.72;

        // 1. Cień na ziemi (im wyżej śmigłowiec, tym dalej przesunięty cień i bardziej rozmyty)
        double shadowOffsetX = 16.0 + altitude * 58.0;
        double shadowOffsetY = 18.0 + altitude * 66.0;
        AffineTransform shadowTx = g2d.getTransform();
        g2d.translate(x + shadowOffsetX, y + shadowOffsetY);
        g2d.rotate(headingRad);
        g2d.scale(0.88, 0.88);
        int shadowAlpha = (int) (115 - altitude * 55);
        g2d.setColor(new Color(0, 0, 0, Math.max(25, shadowAlpha)));
        g2d.fillOval(-52, -22, 108, 44);
        g2d.fillRect(-102, -7, 60, 14);
        g2d.setTransform(shadowTx);

        // 2. Śmigłowiec z góry (skalowanie wysokości + kierunek lotu przez AffineTransform)
        AffineTransform heliTx = g2d.getTransform();
        g2d.translate(x, y);
        g2d.rotate(headingRad);
        g2d.scale(scale, scale);

        // Belka ogonowa (z tyłu, po lewej) + statecznik poziomy
        g2d.setColor(new Color(44, 54, 48));
        g2d.fillRect(-100, -6, 62, 12);
        g2d.fillRect(-98, -20, 10, 40);
        g2d.setColor(new Color(20, 26, 22));
        g2d.drawRect(-100, -6, 62, 12);
        g2d.drawRect(-98, -20, 10, 40);

        // Główny kadłub z góry (dziób skierowany w prawo +X)
        g2d.setColor(new Color(48, 60, 52));
        g2d.fill(new RoundRectangle2D.Double(-44, -20, 96, 40, 26, 26));
        g2d.setColor(new Color(66, 82, 70));
        g2d.fill(new RoundRectangle2D.Double(-30, -14, 54, 28, 12, 12));
        g2d.setColor(new Color(20, 26, 22));
        g2d.draw(new RoundRectangle2D.Double(-44, -20, 96, 40, 26, 26));

        // Szyba kokpitu z przodu
        g2d.setColor(new Color(55, 130, 145, 220));
        g2d.fillArc(18, -14, 30, 28, -75, 150);
        g2d.setColor(new Color(165, 235, 245, 130));
        g2d.drawArc(22, -11, 22, 22, -55, 110);

        // Gondole silników po bokach
        g2d.setColor(new Color(34, 42, 38));
        g2d.fill(new RoundRectangle2D.Double(-22, -25, 36, 8, 4, 4));
        g2d.fill(new RoundRectangle2D.Double(-22, 17, 36, 8, 4, 4));

        // Światła pozycyjne (czerwone lewe, zielone prawe)
        g2d.setColor(new Color(255, 65, 55));
        g2d.fillOval(-6, -26, 5, 5);
        g2d.setColor(new Color(70, 255, 110));
        g2d.fillOval(-6, 21, 5, 5);

        // 4-łopatowy wirnik główny (ciągły szybki obrót przez AffineTransform!)
        AffineTransform rotorTx = g2d.getTransform();
        g2d.rotate(elapsed * 26.0);
        // Rozmyta tarcza wirnika
        g2d.setColor(new Color(200, 215, 210, 48));
        g2d.fillOval(-88, -88, 176, 176);
        g2d.setColor(new Color(215, 230, 225, 75));
        g2d.drawOval(-86, -86, 172, 172);
        // Łopaty
        g2d.setColor(new Color(22, 26, 24, 210));
        g2d.fillRect(-88, -4, 176, 8);
        g2d.fillRect(-4, -88, 8, 176);
        // Końcówki ostrzegawcze łopat (żółte paski)
        g2d.setColor(new Color(220, 195, 70, 200));
        g2d.fillRect(-86, -4, 8, 8);
        g2d.fillRect(78, -4, 8, 8);
        g2d.fillRect(-4, -86, 8, 8);
        g2d.fillRect(-4, 78, 8, 8);
        // Piasta wirnika
        g2d.setColor(new Color(45, 52, 48));
        g2d.fillOval(-9, -9, 18, 18);
        g2d.setColor(new Color(145, 155, 145));
        g2d.drawOval(-9, -9, 18, 18);
        g2d.setTransform(rotorTx);

        g2d.setTransform(heliTx);
    }

    private void drawLetterbox(Graphics2D g2d, int mapWidth, int mapHeight, int barHeight) {
        g2d.setColor(Color.BLACK);
        g2d.fillRect(0, 0, mapWidth, barHeight);
        g2d.fillRect(0, mapHeight - barHeight, mapWidth, barHeight);

        if (barHeight >= 28) {
            g2d.setFont(new Font("Monospaced", Font.PLAIN, 12));
            g2d.setColor(new Color(175, 185, 180));
            String skipHint = "[SPACJA / ENTER / KLIK - POMIN]";
            int sw = g2d.getFontMetrics().stringWidth(skipHint);
            g2d.drawString(skipHint, mapWidth - sw - 18, mapHeight - (barHeight / 2) + 4);
        }
    }

    private static float computeFadeAlpha(double t, double start, double end, double fadeIn, double fadeOut) {
        if (t < start || t > end) return 0f;
        if (t < start + fadeIn) return (float) ((t - start) / fadeIn);
        if (t > end - fadeOut) return (float) ((end - t) / fadeOut);
        return 1f;
    }

    private static double lerp(double a, double b, double t) {
        return a + (b - a) * t;
    }

    private static double clamp01(double v) {
        return Math.max(0.0, Math.min(1.0, v));
    }
}
