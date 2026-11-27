package org.madast;

import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.Clip;
import javax.sound.sampled.FloatControl;
import javax.sound.sampled.LineEvent;
import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;

/**
 * Zarządza dźwiękami tła oraz efektami zdarzeń wczytywanymi z zasobów aplikacji (w pliku JAR)
 * za pomocą standardowego API Java Sound (javax.sound.sampled).
 */
public class SoundManager {

    private static final String BG_PATH = "/sounds/background.wav";
    private static final String ALERT_PATH = "/sounds/alert.wav";
    private static final String PICKUP_PATH = "/sounds/pickup.wav";
    private static final String WIN_PATH = "/sounds/win.wav";
    private static final String PEBBLE_PATH = "/sounds/pebble.wav";
    private static final String CLICK_PATH = "/sounds/click.wav";
    private static final String GUNSHOT_PATH = "/sounds/gunshot.wav";
    private static final String KNIFE_PATH = "/sounds/knife.wav";
    private static final String HURT_PATH = "/sounds/hurt.wav";

    private final Map<String, byte[]> soundCache = new HashMap<>();
    private Clip backgroundClip;
    private boolean muted = false;

    public SoundManager() {
        preload(BG_PATH);
        preload(ALERT_PATH);
        preload(PICKUP_PATH);
        preload(WIN_PATH);
        preload(PEBBLE_PATH);
        preload(CLICK_PATH);
        preload(GUNSHOT_PATH);
        preload(KNIFE_PATH);
        preload(HURT_PATH);

        initBackgroundClip();
    }

    private void preload(String resourcePath) {
        try (InputStream is = SoundManager.class.getResourceAsStream(resourcePath)) {
            if (is == null) {
                System.err.println("Nie znaleziono zasobu dźwiękowego: " + resourcePath);
                return;
            }
            soundCache.put(resourcePath, is.readAllBytes());
        } catch (Exception ex) {
            System.err.println("Błąd wczytywania dźwięku " + resourcePath + ": " + ex.getMessage());
        }
    }

    private void initBackgroundClip() {
        byte[] data = soundCache.get(BG_PATH);
        if (data == null) {
            return;
        }
        try (AudioInputStream ais = AudioSystem.getAudioInputStream(new ByteArrayInputStream(data))) {
            backgroundClip = AudioSystem.getClip();
            backgroundClip.open(ais);
            setClipVolume(backgroundClip, -6.0f); // lekko ciszej niż efekty zdarzeń
        } catch (Exception ex) {
            System.err.println("Nie udało się uruchomić linii audio dla tła: " + ex.getMessage());
            backgroundClip = null;
        }
    }

    public void startBackground() {
        if (muted || backgroundClip == null) {
            return;
        }
        if (!backgroundClip.isRunning()) {
            backgroundClip.setFramePosition(0);
            backgroundClip.loop(Clip.LOOP_CONTINUOUSLY);
        }
    }

    public void stopBackground() {
        if (backgroundClip != null && backgroundClip.isRunning()) {
            backgroundClip.stop();
        }
    }

    public void toggleMute() {
        muted = !muted;
        if (muted) {
            stopBackground();
        } else {
            startBackground();
        }
    }

    public boolean isMuted() {
        return muted;
    }

    public void playAlert() {
        playEffect(ALERT_PATH, 0.0f);
    }

    public void playPickup() {
        playEffect(PICKUP_PATH, -2.0f);
    }

    public void playWin() {
        playEffect(WIN_PATH, -1.0f);
    }

    public void playPebble() {
        playEffect(PEBBLE_PATH, -2.0f);
    }

    public void playClick() {
        playEffect(CLICK_PATH, -4.0f);
    }

    public void playGunshot() {
        playEffect(GUNSHOT_PATH, -1.0f);
    }

    public void playKnife() {
        playEffect(KNIFE_PATH, -2.0f);
    }

    public void playHurt() {
        playEffect(HURT_PATH, -1.0f);
    }

    /**
     * Odtwarza efekt dźwiękowy w osobnym obiekcie Clip (obsługa wielu jednoczesnych dźwięków)
     * i automatycznie zwalnia zasób po zakończeniu odtwarzania.
     */
    private void playEffect(String resourcePath, float gainDb) {
        if (muted) {
            return;
        }
        byte[] data = soundCache.get(resourcePath);
        if (data == null) {
            return;
        }
        try {
            AudioInputStream ais = AudioSystem.getAudioInputStream(new ByteArrayInputStream(data));
            Clip clip = AudioSystem.getClip();
            clip.open(ais);
            ais.close();
            setClipVolume(clip, gainDb);
            clip.addLineListener(event -> {
                if (event.getType() == LineEvent.Type.STOP) {
                    clip.close();
                }
            });
            clip.start();
        } catch (Exception ex) {
            System.err.println("Błąd odtwarzania efektu " + resourcePath + ": " + ex.getMessage());
        }
    }

    private void setClipVolume(Clip clip, float gainDb) {
        if (clip.isControlSupported(FloatControl.Type.MASTER_GAIN)) {
            FloatControl gain = (FloatControl) clip.getControl(FloatControl.Type.MASTER_GAIN);
            float clamped = Math.max(gain.getMinimum(), Math.min(gain.getMaximum(), gainDb));
            gain.setValue(clamped);
        }
    }
}
