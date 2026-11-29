package org.madast.media;

import javax.sound.sampled.*;
import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;

/**
 * Zarządza ścieżkami muzycznymi oraz efektami zdarzeń z zasobów JAR (javax.sound.sampled).
 */
public class SoundManager {

    private static final float BG_DB = -12.0f;
    private static final float ENCOUNTER_DB = -9.0f;
    private static final float INTRO_DB = 5.5f;
    private static final float HELI_DB = -10.0f;
    private static final float WIN_DB = 2.5f;
    private static final double CROSSFADE_SEC = 2.2;
    private static final double WIN_OUTRO_FADE_SEC = 4.0;

    private final Map<String, byte[]> sfxCache = new HashMap<>();
    private final Clip backgroundClip;
    private final Clip encounterClip;
    private final Clip helicopterClip;
    private final Clip introMusicClip;
    private final Clip winClip;

    private boolean backgroundOn, encounterOn, helicopterOn, introMusicOn, winOn, winFinished, crossfading, muted;
    private double crossfadeProgress;

    public SoundManager() {
        String[] sfx = {
                "/sounds/alert.wav", "/sounds/pickup.wav", "/sounds/pebble.wav",
                "/sounds/click.wav", "/sounds/gunshot.wav", "/sounds/knife.wav", "/sounds/hurt.wav"
        };
        for (String path : sfx) {
            byte[] data = loadBytes(path, false);
            if (data != null) sfxCache.put(path, data);
        }

        backgroundClip = openMusicClip("/sounds/background.wav", BG_DB, false);
        encounterClip = openMusicClip("/sounds/encounter.wav", ENCOUNTER_DB, true);
        helicopterClip = openMusicClip("/sounds/helicopter.wav", HELI_DB, false);
        introMusicClip = openMusicClip("/sounds/intro_music.wav", INTRO_DB, true);
        winClip = openMusicClip("/sounds/win.wav", WIN_DB, false);
    }

    private byte[] loadBytes(String path, boolean optional) {
        try (InputStream is = SoundManager.class.getResourceAsStream(path)) {
            if (is == null) {
                if (!optional) System.err.println("Brak zasobu audio: " + path);
                return null;
            }
            return is.readAllBytes();
        } catch (Exception ex) {
            System.err.println("Błąd odczytu " + path + ": " + ex.getMessage());
            return null;
        }
    }

    private Clip openMusicClip(String path, float baseDb, boolean optional) {
        byte[] data = loadBytes(path, optional);
        if (data == null) return null;
        try (AudioInputStream ais = AudioSystem.getAudioInputStream(new ByteArrayInputStream(data))) {
            Clip clip = AudioSystem.getClip();
            clip.open(ais);
            setClipVolume(clip, baseDb);
            return clip;
        } catch (Exception ex) {
            System.err.println("Nie udało się otworzyć " + path + ": " + ex.getMessage());
            return null;
        }
    }

    public void startBackground() {
        backgroundOn = true;
        encounterOn = winFinished = crossfading = false;
        crossfadeProgress = 0.0;
        stopClip(encounterClip);
        if (!muted && backgroundClip != null) {
            setClipVolume(backgroundClip, BG_DB);
            restartLoop(backgroundClip);
        }
    }

    public void stopBackground() {
        backgroundOn = encounterOn = crossfading = false;
        crossfadeProgress = 0.0;
        stopClip(backgroundClip);
        stopClip(encounterClip);
    }

    public void setAlertMusic(boolean active) {
        if (winOn || winFinished || encounterClip == null || active == encounterOn) return;
        encounterOn = active;
        if (active) {
            stopClip(backgroundClip);
            if (!muted) {
                setClipVolume(encounterClip, ENCOUNTER_DB);
                restartLoop(encounterClip);
            }
        } else {
            stopClip(encounterClip);
            if (backgroundOn && !muted && backgroundClip != null && !backgroundClip.isRunning()) {
                setClipVolume(backgroundClip, BG_DB);
                backgroundClip.loop(Clip.LOOP_CONTINUOUSLY);
            }
        }
    }

    public void startCrossfadeToWin() {
        if (winOn || winFinished) return;
        encounterOn = false;
        stopClip(encounterClip);
        winOn = crossfading = true;
        crossfadeProgress = 0.0;
        if (!muted && winClip != null) {
            setClipVolume(winClip, -48.0f);
            restartOnce(winClip);
        }
    }

    public void updateAudioFades(double dt) {
        if (crossfading) {
            crossfadeProgress = Math.min(1.0, crossfadeProgress + dt / CROSSFADE_SEC);
            setLinearVolume(backgroundClip, BG_DB, Math.pow(1.0 - crossfadeProgress, 1.35), true);
            setLinearVolume(winClip, WIN_DB, Math.max(0.004, Math.pow(crossfadeProgress, 0.85)), false);
            if (crossfadeProgress >= 1.0) {
                crossfading = backgroundOn = false;
                stopClip(backgroundClip);
                setClipVolume(winClip, WIN_DB);
            }
            return;
        }

        // Płynny 4-sekundowy fade-out końcówki win.wav
        if (winOn && winClip != null && !muted) {
            if (!winClip.isRunning()) {
                winOn = false;
                winFinished = true;
                return;
            }
            double rem = (winClip.getMicrosecondLength() - winClip.getMicrosecondPosition()) / 1_000_000.0;
            if (rem <= WIN_OUTRO_FADE_SEC) {
                double shaped = Math.pow(Math.max(0.0, Math.min(1.0, rem / WIN_OUTRO_FADE_SEC)), 1.4);
                if (shaped <= 0.002 || rem <= 0.05) {
                    stopClip(winClip);
                    winOn = false;
                    winFinished = true;
                } else {
                    setClipVolume(winClip, WIN_DB + (float) (20.0 * Math.log10(shaped)));
                }
            }
        }
    }

    public void startIntroAudio() {
        helicopterOn = introMusicOn = true;
        if (muted) return;
        if (introMusicClip != null) {
            setClipVolume(introMusicClip, INTRO_DB);
            restartOnce(introMusicClip);
        }
        restartLoop(helicopterClip);
    }

    public void setIntroAudioMix(float introLevel, float heliLevel) {
        if (introMusicClip != null) {
            if (introLevel <= 0.002f) {
                stopClip(introMusicClip);
                introMusicOn = false;
            } else {
                setLinearVolume(introMusicClip, INTRO_DB, introLevel, false);
            }
        }
        setLinearVolume(helicopterClip, HELI_DB, Math.max(0.01, heliLevel), false);
    }

    public void startExtractionAudio() {
        introMusicOn = false;
        stopClip(introMusicClip);
        if (!winOn && !winFinished) startCrossfadeToWin();
        helicopterOn = true;
        if (!muted) restartLoop(helicopterClip);
    }

    public void stopWinMusic() {
        winOn = winFinished = crossfading = false;
        crossfadeProgress = 0.0;
        stopClip(winClip);
    }

    public void stopIntroAudio() {
        helicopterOn = introMusicOn = winOn = winFinished = crossfading = false;
        crossfadeProgress = 0.0;
        stopClip(helicopterClip);
        stopClip(introMusicClip);
        stopClip(winClip);
    }

    public void toggleMute() {
        muted = !muted;
        if (muted) {
            for (Clip c : new Clip[]{backgroundClip, encounterClip, helicopterClip, introMusicClip, winClip}) {
                stopClip(c);
            }
        } else if (helicopterOn || introMusicOn || winOn) {
            if (helicopterOn && helicopterClip != null && !helicopterClip.isRunning()) helicopterClip.loop(Clip.LOOP_CONTINUOUSLY);
            if (introMusicOn && introMusicClip != null && !introMusicClip.isRunning()) introMusicClip.start();
            if (winOn && !winFinished && winClip != null && !winClip.isRunning()
                    && winClip.getMicrosecondPosition() < winClip.getMicrosecondLength()) winClip.start();
            if (crossfading && backgroundOn && backgroundClip != null && !backgroundClip.isRunning()) {
                backgroundClip.loop(Clip.LOOP_CONTINUOUSLY);
            }
        } else if (encounterOn && encounterClip != null && !encounterClip.isRunning()) {
            encounterClip.loop(Clip.LOOP_CONTINUOUSLY);
        } else if (backgroundOn && backgroundClip != null && !backgroundClip.isRunning()) {
            setClipVolume(backgroundClip, BG_DB);
            backgroundClip.loop(Clip.LOOP_CONTINUOUSLY);
        }
    }

    public boolean isMuted() { return muted; }
    public void playAlert() { playEffect("/sounds/alert.wav", -10.0f); }
    public void playPickup() { playEffect("/sounds/pickup.wav", -9.0f); }
    public void playPebble() { playEffect("/sounds/pebble.wav", -9.0f); }
    public void playClick() { playEffect("/sounds/click.wav", -11.0f); }
    public void playGunshot() { playEffect("/sounds/gunshot.wav", -15.0f); }
    public void playKnife() { playEffect("/sounds/knife.wav", -10.0f); }
    public void playHurt() { playEffect("/sounds/hurt.wav", -11.0f); }

    private void playEffect(String path, float gainDb) {
        byte[] data = muted ? null : sfxCache.get(path);
        if (data == null) return;
        try {
            AudioInputStream ais = AudioSystem.getAudioInputStream(new ByteArrayInputStream(data));
            Clip clip = AudioSystem.getClip();
            clip.open(ais);
            ais.close();
            setClipVolume(clip, gainDb);
            clip.addLineListener(e -> { if (e.getType() == LineEvent.Type.STOP) clip.close(); });
            clip.start();
        } catch (Exception ex) {
            System.err.println("Błąd efektu " + path + ": " + ex.getMessage());
        }
    }

    private static void stopClip(Clip c) {
        if (c != null && c.isRunning()) c.stop();
    }

    private static void restartOnce(Clip c) {
        if (c == null) return;
        c.stop();
        c.setFramePosition(0);
        c.start();
    }

    private static void restartLoop(Clip c) {
        if (c == null) return;
        c.stop();
        c.setFramePosition(0);
        c.loop(Clip.LOOP_CONTINUOUSLY);
    }

    private static void setLinearVolume(Clip c, float baseDb, double level, boolean stopWhenSilent) {
        if (c == null) return;
        if (stopWhenSilent && level <= 0.002) {
            stopClip(c);
        } else {
            setClipVolume(c, baseDb + (float) (20.0 * Math.log10(Math.max(0.001, Math.min(1.0, level)))));
        }
    }

    private static void setClipVolume(Clip clip, float gainDb) {
        if (clip != null && clip.isControlSupported(FloatControl.Type.MASTER_GAIN)) {
            FloatControl gain = (FloatControl) clip.getControl(FloatControl.Type.MASTER_GAIN);
            gain.setValue(Math.max(gain.getMinimum(), Math.min(gain.getMaximum(), gainDb)));
        }
    }
}
