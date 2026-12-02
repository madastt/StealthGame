package org.madast.media;

import javax.sound.sampled.*;
import java.io.BufferedInputStream;
import java.io.InputStream;
import java.util.EnumMap;
import java.util.Map;

/**
 * Odtwarza muzykę tła w pętli oraz równoległe efekty SFX z zasobów JAR (javax.sound.sampled.Clip).
 * Wszystkie pliki są ujednolicane do jednego formatu PCM 44.1 kHz Stereo, aby uniknąć zmian brzmienia w sterowniku audio.
 */
public class SoundManager {

    public enum Sfx {
        ALERT("/sounds/alert.wav"),
        PICKUP("/sounds/pickup.wav"),
        PEBBLE("/sounds/pebble.wav"),
        CLICK("/sounds/click.wav");
        final String path;
        Sfx(String path) { this.path = path; }
    }

    private static final AudioFormat AUDIO_FORMAT = new AudioFormat(44100f, 16, 2, true, false);

    private final Map<Sfx, byte[]> sfxCache = new EnumMap<>(Sfx.class);
    private final byte[] backgroundData;
    private Clip backgroundClip;
    private boolean backgroundOn, muted;

    public SoundManager() {
        for (Sfx s : Sfx.values()) {
            byte[] data = loadPcm(s.path);
            if (data != null) sfxCache.put(s, data);
        }
        backgroundData = loadPcm("/sounds/background.wav");
    }

    private static byte[] loadPcm(String path) {
        try (InputStream is = SoundManager.class.getResourceAsStream(path)) {
            if (is == null) { System.err.println("Brak zasobu audio: " + path); return null; }
            try (AudioInputStream raw = AudioSystem.getAudioInputStream(new BufferedInputStream(is));
                 AudioInputStream pcm = AudioSystem.getAudioInputStream(AUDIO_FORMAT, raw)) {
                return pcm.readAllBytes();
            }
        } catch (Exception ex) {
            System.err.println("Błąd odczytu " + path + ": " + ex.getMessage());
            return null;
        }
    }

    private void closeBackgroundClip() {
        if (backgroundClip != null) {
            backgroundClip.stop();
            backgroundClip.flush();
            backgroundClip.close();
            backgroundClip = null;
        }
    }

    public void startBackground() {
        backgroundOn = true;
        closeBackgroundClip();
        if (muted || backgroundData == null) return;
        try {
            backgroundClip = AudioSystem.getClip();
            backgroundClip.open(AUDIO_FORMAT, backgroundData, 0, backgroundData.length);
            setVolume(backgroundClip, -10.0f);
            backgroundClip.loop(Clip.LOOP_CONTINUOUSLY);
        } catch (Exception ex) {
            System.err.println("Nie udało się uruchomić muzyki tła: " + ex.getMessage());
        }
    }

    public void stopBackground() {
        backgroundOn = false;
        closeBackgroundClip();
    }

    public void toggleMute() {
        muted = !muted;
        if (muted) {
            if (backgroundClip != null && backgroundClip.isRunning()) backgroundClip.stop();
        } else if (backgroundOn) {
            if (backgroundClip == null) startBackground();
            else if (!backgroundClip.isRunning()) backgroundClip.loop(Clip.LOOP_CONTINUOUSLY);
        }
    }

    public boolean isMuted() { return muted; }

    public void play(Sfx sfx) {
        byte[] data = muted ? null : sfxCache.get(sfx);
        if (data == null) return;
        try {
            Clip clip = AudioSystem.getClip();
            clip.open(AUDIO_FORMAT, data, 0, data.length);
            setVolume(clip, -8.0f);
            clip.addLineListener(e -> { if (e.getType() == LineEvent.Type.STOP) clip.close(); });
            clip.start();
        } catch (Exception ex) {
            System.err.println("Błąd efektu " + sfx.path + ": " + ex.getMessage());
        }
    }

    private static void setVolume(Clip clip, float gainDb) {
        if (clip.isControlSupported(FloatControl.Type.MASTER_GAIN)) {
            FloatControl gain = (FloatControl) clip.getControl(FloatControl.Type.MASTER_GAIN);
            gain.setValue(Math.max(gain.getMinimum(), Math.min(gain.getMaximum(), gainDb)));
        }
    }
}
