package org.madast.media;

import javax.sound.sampled.*;
import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.util.EnumMap;
import java.util.Map;

/**
 * Zarządza ścieżkami muzycznymi oraz efektami zdarzeń z zasobów JAR (javax.sound.sampled).
 */
public class SoundManager {

    public enum Sfx {
        ALERT("/sounds/alert.wav", -10f), PICKUP("/sounds/pickup.wav", -9f), PEBBLE("/sounds/pebble.wav", -9f),
        CLICK("/sounds/click.wav", -11f), GUNSHOT("/sounds/gunshot.wav", -15f), KNIFE("/sounds/knife.wav", -10f),
        HURT("/sounds/hurt.wav", -11f);
        final String path;
        final float gainDb;
        Sfx(String path, float gainDb) { this.path = path; this.gainDb = gainDb; }
    }

    private static final float BG_DB = -12f, ENCOUNTER_DB = -9f, INTRO_DB = 5.5f, HELI_DB = -10f, WIN_DB = 2.5f;
    private static final double CROSSFADE_SEC = 2.2, WIN_OUTRO_FADE_SEC = 4.0;

    private final Map<Sfx, byte[]> sfxCache = new EnumMap<>(Sfx.class);
    private final Clip backgroundClip, encounterClip, helicopterClip, introMusicClip, winClip;
    private boolean backgroundOn, encounterOn, helicopterOn, introMusicOn, winOn, winFinished, crossfading, muted;
    private double crossfadeProgress;

    public SoundManager() {
        for (Sfx s : Sfx.values()) {
            byte[] data = loadBytes(s.path, false);
            if (data != null) sfxCache.put(s, data);
        }
        backgroundClip = openMusicClip("/sounds/background.wav", BG_DB, false);
        encounterClip = openMusicClip("/sounds/encounter.wav", ENCOUNTER_DB, true);
        helicopterClip = openMusicClip("/sounds/helicopter.wav", HELI_DB, false);
        introMusicClip = openMusicClip("/sounds/intro_music.wav", INTRO_DB, true);
        winClip = openMusicClip("/sounds/win.wav", WIN_DB, false);
    }

    private static byte[] loadBytes(String path, boolean optional) {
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

    private static Clip openMusicClip(String path, float baseDb, boolean optional) {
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
        if (!muted && backgroundClip != null) { setClipVolume(backgroundClip, BG_DB); restart(backgroundClip, true); }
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
            if (!muted) { setClipVolume(encounterClip, ENCOUNTER_DB); restart(encounterClip, true); }
        } else {
            stopClip(encounterClip);
            if (backgroundOn && !muted) { setClipVolume(backgroundClip, BG_DB); resume(backgroundClip, true); }
        }
    }

    public void startCrossfadeToWin() {
        if (winOn || winFinished) return;
        encounterOn = false;
        stopClip(encounterClip);
        winOn = crossfading = true;
        crossfadeProgress = 0.0;
        if (!muted && winClip != null) { setClipVolume(winClip, -48f); restart(winClip, false); }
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
        if (!winOn || winClip == null || muted) return;
        if (!winClip.isRunning()) { winOn = false; winFinished = true; return; }
        double rem = (winClip.getMicrosecondLength() - winClip.getMicrosecondPosition()) / 1_000_000.0;
        if (rem <= WIN_OUTRO_FADE_SEC) {
            double shaped = Math.pow(Math.max(0.0, Math.min(1.0, rem / WIN_OUTRO_FADE_SEC)), 1.4);
            if (shaped <= 0.002 || rem <= 0.05) { stopClip(winClip); winOn = false; winFinished = true; }
            else setClipVolume(winClip, WIN_DB + (float) (20.0 * Math.log10(shaped)));
        }
    }

    public void startIntroAudio() {
        helicopterOn = introMusicOn = true;
        if (muted) return;
        if (introMusicClip != null) { setClipVolume(introMusicClip, INTRO_DB); restart(introMusicClip, false); }
        restart(helicopterClip, true);
    }

    public void setIntroAudioMix(float introLevel, float heliLevel) {
        if (introMusicClip != null) {
            if (introLevel <= 0.002f) { stopClip(introMusicClip); introMusicOn = false; }
            else setLinearVolume(introMusicClip, INTRO_DB, introLevel, false);
        }
        setLinearVolume(helicopterClip, HELI_DB, Math.max(0.01, heliLevel), false);
    }

    public void startExtractionAudio() {
        introMusicOn = false;
        stopClip(introMusicClip);
        if (!winOn && !winFinished) startCrossfadeToWin();
        helicopterOn = true;
        if (!muted) restart(helicopterClip, true);
    }

    public void stopWinMusic() {
        winOn = winFinished = crossfading = false;
        crossfadeProgress = 0.0;
        stopClip(winClip);
    }

    public void stopIntroAudio() {
        helicopterOn = introMusicOn = false;
        stopWinMusic();
        stopClip(helicopterClip);
        stopClip(introMusicClip);
    }

    public void toggleMute() {
        muted = !muted;
        if (muted) {
            for (Clip c : new Clip[]{backgroundClip, encounterClip, helicopterClip, introMusicClip, winClip}) stopClip(c);
        } else if (helicopterOn || introMusicOn || winOn) {
            if (helicopterOn) resume(helicopterClip, true);
            if (introMusicOn) resume(introMusicClip, false);
            if (winOn && !winFinished && winClip != null && winClip.getMicrosecondPosition() < winClip.getMicrosecondLength()) {
                resume(winClip, false);
            }
            if (crossfading && backgroundOn) resume(backgroundClip, true);
        } else if (encounterOn) {
            resume(encounterClip, true);
        } else if (backgroundOn) {
            setClipVolume(backgroundClip, BG_DB);
            resume(backgroundClip, true);
        }
    }

    public boolean isMuted() { return muted; }

    public void play(Sfx sfx) {
        byte[] data = muted ? null : sfxCache.get(sfx);
        if (data == null) return;
        try {
            AudioInputStream ais = AudioSystem.getAudioInputStream(new ByteArrayInputStream(data));
            Clip clip = AudioSystem.getClip();
            clip.open(ais);
            ais.close();
            setClipVolume(clip, sfx.gainDb);
            clip.addLineListener(e -> { if (e.getType() == LineEvent.Type.STOP) clip.close(); });
            clip.start();
        } catch (Exception ex) {
            System.err.println("Błąd efektu " + sfx.path + ": " + ex.getMessage());
        }
    }

    private static void stopClip(Clip c) { if (c != null && c.isRunning()) c.stop(); }

    private static void resume(Clip c, boolean loop) {
        if (c == null || c.isRunning()) return;
        if (loop) c.loop(Clip.LOOP_CONTINUOUSLY); else c.start();
    }

    private static void restart(Clip c, boolean loop) {
        if (c == null) return;
        c.stop();
        c.setFramePosition(0);
        if (loop) c.loop(Clip.LOOP_CONTINUOUSLY); else c.start();
    }

    private static void setLinearVolume(Clip c, float baseDb, double level, boolean stopWhenSilent) {
        if (c == null) return;
        if (stopWhenSilent && level <= 0.002) stopClip(c);
        else setClipVolume(c, baseDb + (float) (20.0 * Math.log10(Math.max(0.001, Math.min(1.0, level)))));
    }

    private static void setClipVolume(Clip clip, float gainDb) {
        if (clip != null && clip.isControlSupported(FloatControl.Type.MASTER_GAIN)) {
            FloatControl gain = (FloatControl) clip.getControl(FloatControl.Type.MASTER_GAIN);
            gain.setValue(Math.max(gain.getMinimum(), Math.min(gain.getMaximum(), gainDb)));
        }
    }
}
