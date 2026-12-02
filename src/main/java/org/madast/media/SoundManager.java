package org.madast.media;

import javax.sound.sampled.*;
import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.util.EnumMap;
import java.util.Map;

/**
 * Odtwarza muzykę tła w pętli oraz równoległe efekty SFX z zasobów JAR (javax.sound.sampled.Clip).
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

    private final Map<Sfx, byte[]> sfxCache = new EnumMap<>(Sfx.class);
    private final Clip backgroundClip;
    private boolean backgroundOn, muted;

    public SoundManager() {
        for (Sfx s : Sfx.values()) {
            byte[] data = loadBytes(s.path);
            if (data != null) sfxCache.put(s, data);
        }
        backgroundClip = openMusicClip();
    }

    private static byte[] loadBytes(String path) {
        try (InputStream is = SoundManager.class.getResourceAsStream(path)) {
            if (is == null) { System.err.println("Brak zasobu audio: " + path); return null; }
            return is.readAllBytes();
        } catch (Exception ex) {
            System.err.println("Błąd odczytu " + path + ": " + ex.getMessage());
            return null;
        }
    }

    private static Clip openMusicClip() {
        byte[] data = loadBytes("/sounds/background.wav");
        if (data == null) return null;
        try (AudioInputStream ais = AudioSystem.getAudioInputStream(new ByteArrayInputStream(data))) {
            Clip clip = AudioSystem.getClip();
            clip.open(ais);
            return clip;
        } catch (Exception ex) {
            System.err.println("Nie udało się otworzyć " + "/sounds/background.wav" + ": " + ex.getMessage());
            return null;
        }
    }

    public void startBackground() {
        backgroundOn = true;
        if (!muted && backgroundClip != null) {
            backgroundClip.stop();
            backgroundClip.setFramePosition(0);
            backgroundClip.loop(Clip.LOOP_CONTINUOUSLY);
        }
    }

    public void stopBackground() {
        backgroundOn = false;
        if (backgroundClip != null && backgroundClip.isRunning()) backgroundClip.stop();
    }

    public void toggleMute() {
        muted = !muted;
        if (backgroundClip == null) return;
        if (muted && backgroundClip.isRunning()) backgroundClip.stop();
        else if (!muted && backgroundOn && !backgroundClip.isRunning()) backgroundClip.loop(Clip.LOOP_CONTINUOUSLY);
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
            clip.addLineListener(e -> { if (e.getType() == LineEvent.Type.STOP) clip.close(); });
            clip.start();
        } catch (Exception ex) {
            System.err.println("Błąd efektu " + sfx.path + ": " + ex.getMessage());
        }
    }
}
