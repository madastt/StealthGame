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
    private static final String HELICOPTER_PATH = "/sounds/helicopter.wav";
    private static final String INTRO_MUSIC_PATH = "/sounds/intro_music.wav";

    private static final float INTRO_MUSIC_BASE_DB = 5.5f;
    private static final float HELICOPTER_BASE_DB = -10.0f;

    private final Map<String, byte[]> soundCache = new HashMap<>();
    private Clip backgroundClip;
    private Clip helicopterClip;
    private Clip introMusicClip;
    private boolean backgroundRequested = false;
    private boolean helicopterRequested = false;
    private boolean introMusicRequested = false;
    private boolean muted = false;

    public SoundManager() {
        preload(BG_PATH, false);
        preload(ALERT_PATH, false);
        preload(PICKUP_PATH, false);
        preload(WIN_PATH, false);
        preload(PEBBLE_PATH, false);
        preload(CLICK_PATH, false);
        preload(GUNSHOT_PATH, false);
        preload(KNIFE_PATH, false);
        preload(HURT_PATH, false);
        preload(HELICOPTER_PATH, false);
        preload(INTRO_MUSIC_PATH, true); // opcjonalny własny utwór intro (np. A Phantom Pain)

        initBackgroundClip();
        initHelicopterClip();
        initIntroMusicClip();
    }

    private void preload(String resourcePath, boolean optional) {
        try (InputStream is = SoundManager.class.getResourceAsStream(resourcePath)) {
            if (is == null) {
                if (!optional) {
                    System.err.println("Nie znaleziono zasobu dźwiękowego: " + resourcePath);
                }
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
            setClipVolume(backgroundClip, -12.0f); // zbalansowana muzyka w tle względem intra i efektów
        } catch (Exception ex) {
            System.err.println("Nie udało się uruchomić linii audio dla tła: " + ex.getMessage());
            backgroundClip = null;
        }
    }

    private void initHelicopterClip() {
        byte[] data = soundCache.get(HELICOPTER_PATH);
        if (data == null) {
            return;
        }
        try (AudioInputStream ais = AudioSystem.getAudioInputStream(new ByteArrayInputStream(data))) {
            helicopterClip = AudioSystem.getClip();
            helicopterClip.open(ais);
            setClipVolume(helicopterClip, HELICOPTER_BASE_DB);
        } catch (Exception ex) {
            System.err.println("Nie udało się uruchomić linii audio dla helikoptera: " + ex.getMessage());
            helicopterClip = null;
        }
    }

    private void initIntroMusicClip() {
        byte[] data = soundCache.get(INTRO_MUSIC_PATH);
        if (data == null) {
            return;
        }
        try (AudioInputStream ais = AudioSystem.getAudioInputStream(new ByteArrayInputStream(data))) {
            introMusicClip = AudioSystem.getClip();
            introMusicClip.open(ais);
            setClipVolume(introMusicClip, INTRO_MUSIC_BASE_DB);
        } catch (Exception ex) {
            System.err.println("Nie udało się wczytać intro_music.wav (upewnij się, że to 16-bit PCM WAV): " + ex.getMessage());
            introMusicClip = null;
        }
    }

    public void startBackground() {
        backgroundRequested = true;
        if (muted || backgroundClip == null) {
            return;
        }
        if (!backgroundClip.isRunning()) {
            backgroundClip.setFramePosition(0);
            backgroundClip.loop(Clip.LOOP_CONTINUOUSLY);
        }
    }

    public void stopBackground() {
        backgroundRequested = false;
        if (backgroundClip != null && backgroundClip.isRunning()) {
            backgroundClip.stop();
        }
    }

    /**
     * Uruchamia oprawę dźwiękową cutscenki (muzyka intro_music.wav + zapętlony wirnik helicopter.wav).
     */
    public void startIntroAudio() {
        helicopterRequested = true;
        introMusicRequested = true;
        if (muted) {
            return;
        }
        if (introMusicClip != null) {
            introMusicClip.stop();
            introMusicClip.setFramePosition(0);
            setClipVolume(introMusicClip, INTRO_MUSIC_BASE_DB);
            introMusicClip.start();
        }
        if (helicopterClip != null) {
            helicopterClip.stop();
            helicopterClip.setFramePosition(0);
            helicopterClip.loop(Clip.LOOP_CONTINUOUSLY);
        }
    }

    /**
     * Dynamicznie reguluje głośność muzyki intro i wirnika (0.0 - 1.0) w czasie rzeczywistym,
     * realizując płynny logarytmiczny fade-out podczas lądowania śmigłowca.
     */
    public void setIntroAudioMix(float introMusicLevel, float helicopterLevel) {
        if (introMusicClip != null) {
            if (introMusicLevel <= 0.002f) {
                if (introMusicClip.isRunning()) {
                    introMusicClip.stop();
                }
                introMusicRequested = false;
            } else {
                float db = INTRO_MUSIC_BASE_DB + (float) (20.0 * Math.log10(Math.min(1.0, introMusicLevel)));
                setClipVolume(introMusicClip, db);
            }
        }
        if (helicopterClip != null) {
            float safeHeli = Math.max(0.01f, Math.min(1.0f, helicopterLevel));
            float db = HELICOPTER_BASE_DB + (float) (20.0 * Math.log10(safeHeli));
            setClipVolume(helicopterClip, db);
        }
    }

    public void stopIntroAudio() {
        helicopterRequested = false;
        introMusicRequested = false;
        if (helicopterClip != null && helicopterClip.isRunning()) {
            helicopterClip.stop();
        }
        if (introMusicClip != null && introMusicClip.isRunning()) {
            introMusicClip.stop();
        }
    }

    public void toggleMute() {
        muted = !muted;
        if (muted) {
            if (backgroundClip != null && backgroundClip.isRunning()) {
                backgroundClip.stop();
            }
            if (helicopterClip != null && helicopterClip.isRunning()) {
                helicopterClip.stop();
            }
            if (introMusicClip != null && introMusicClip.isRunning()) {
                introMusicClip.stop();
            }
        } else {
            if (helicopterRequested || introMusicRequested) {
                if (helicopterRequested && helicopterClip != null && !helicopterClip.isRunning()) {
                    helicopterClip.loop(Clip.LOOP_CONTINUOUSLY);
                }
                if (introMusicRequested && introMusicClip != null && !introMusicClip.isRunning()) {
                    introMusicClip.start();
                }
            } else if (backgroundRequested && backgroundClip != null && !backgroundClip.isRunning()) {
                backgroundClip.loop(Clip.LOOP_CONTINUOUSLY);
            }
        }
    }

    public boolean isMuted() {
        return muted;
    }

    public void playAlert() {
        playEffect(ALERT_PATH, -10.0f);
    }

    public void playPickup() {
        playEffect(PICKUP_PATH, -9.0f);
    }

    public void playWin() {
        playEffect(WIN_PATH, -8.0f);
    }

    public void playPebble() {
        playEffect(PEBBLE_PATH, -9.0f);
    }

    public void playClick() {
        playEffect(CLICK_PATH, -11.0f);
    }

    public void playGunshot() {
        playEffect(GUNSHOT_PATH, -15.0f);
    }

    public void playKnife() {
        playEffect(KNIFE_PATH, -10.0f);
    }

    public void playHurt() {
        playEffect(HURT_PATH, -11.0f);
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
