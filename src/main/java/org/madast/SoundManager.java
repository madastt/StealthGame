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
    private static final String ENCOUNTER_PATH = "/sounds/encounter.wav";

    private static final float BG_BASE_DB = -12.0f;
    private static final float ENCOUNTER_BASE_DB = -9.0f;
    private static final float INTRO_MUSIC_BASE_DB = 5.5f;
    private static final float HELICOPTER_BASE_DB = -10.0f;
    private static final float WIN_MUSIC_BASE_DB = 2.5f;
    private static final double CROSSFADE_DURATION = 2.2;

    private final Map<String, byte[]> soundCache = new HashMap<>();
    private Clip backgroundClip;
    private Clip encounterClip;
    private Clip helicopterClip;
    private Clip introMusicClip;
    private Clip winClip;
    private boolean backgroundRequested = false;
    private boolean encounterActive = false;
    private boolean helicopterRequested = false;
    private boolean introMusicRequested = false;
    private boolean winRequested = false;
    private boolean crossfadingToWin = false;
    private double crossfadeProgress = 0.0;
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
        preload(ENCOUNTER_PATH, true);   // muzyka alarmu ALERT (Encounter)

        initBackgroundClip();
        initEncounterClip();
        initHelicopterClip();
        initIntroMusicClip();
        initWinClip();

        // Zwalniamy z pamięci surowe kopie dużych ścieżek muzycznych (są już załadowane w obiektach Clip)
        soundCache.remove(BG_PATH);
        soundCache.remove(ENCOUNTER_PATH);
        soundCache.remove(HELICOPTER_PATH);
        soundCache.remove(INTRO_MUSIC_PATH);
        soundCache.remove(WIN_PATH);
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
            setClipVolume(backgroundClip, BG_BASE_DB); // zbalansowana muzyka w tle względem intra i efektów
        } catch (Exception ex) {
            System.err.println("Nie udało się uruchomić linii audio dla tła: " + ex.getMessage());
            backgroundClip = null;
        }
    }

    private void initEncounterClip() {
        byte[] data = soundCache.get(ENCOUNTER_PATH);
        if (data == null) {
            return;
        }
        try (AudioInputStream ais = AudioSystem.getAudioInputStream(new ByteArrayInputStream(data))) {
            encounterClip = AudioSystem.getClip();
            encounterClip.open(ais);
            setClipVolume(encounterClip, ENCOUNTER_BASE_DB);
        } catch (Exception ex) {
            System.err.println("Nie udało się wczytać encounter.wav (upewnij się, że to 16-bit PCM WAV): " + ex.getMessage());
            encounterClip = null;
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

    private void initWinClip() {
        byte[] data = soundCache.get(WIN_PATH);
        if (data == null) {
            return;
        }
        try (AudioInputStream ais = AudioSystem.getAudioInputStream(new ByteArrayInputStream(data))) {
            winClip = AudioSystem.getClip();
            winClip.open(ais);
            setClipVolume(winClip, WIN_MUSIC_BASE_DB);
        } catch (Exception ex) {
            System.err.println("Nie udało się wczytać win.wav: " + ex.getMessage());
            winClip = null;
        }
    }

    public void startBackground() {
        backgroundRequested = true;
        encounterActive = false;
        crossfadingToWin = false;
        crossfadeProgress = 0.0;
        if (encounterClip != null && encounterClip.isRunning()) {
            encounterClip.stop();
        }
        if (muted || backgroundClip == null) {
            return;
        }
        setClipVolume(backgroundClip, BG_BASE_DB);
        if (!backgroundClip.isRunning()) {
            backgroundClip.setFramePosition(0);
            backgroundClip.loop(Clip.LOOP_CONTINUOUSLY);
        }
    }

    public void stopBackground() {
        backgroundRequested = false;
        encounterActive = false;
        crossfadingToWin = false;
        crossfadeProgress = 0.0;
        if (backgroundClip != null && backgroundClip.isRunning()) {
            backgroundClip.stop();
        }
        if (encounterClip != null && encounterClip.isRunning()) {
            encounterClip.stop();
        }
    }

    /**
     * Przełącza muzykę rozgrywki na encounter.wav podczas trybu ALERT
     * i wraca do background.wav po wygaszeniu alarmu (nie przerywa już działającego win.wav).
     */
    public void setAlertMusic(boolean active) {
        if (winRequested || encounterClip == null) {
            return;
        }
        if (active == encounterActive) {
            return;
        }
        encounterActive = active;
        if (active) {
            if (backgroundClip != null && backgroundClip.isRunning()) {
                backgroundClip.stop();
            }
            if (!muted) {
                encounterClip.setFramePosition(0);
                setClipVolume(encounterClip, ENCOUNTER_BASE_DB);
                encounterClip.loop(Clip.LOOP_CONTINUOUSLY);
            }
        } else {
            if (encounterClip.isRunning()) {
                encounterClip.stop();
            }
            if (backgroundRequested && !muted && backgroundClip != null && !backgroundClip.isRunning()) {
                setClipVolume(backgroundClip, BG_BASE_DB);
                backgroundClip.loop(Clip.LOOP_CONTINUOUSLY);
            }
        }
    }

    /**
     * Rozpoczyna płynne przenikanie (crossfade ~2.2 s) po powrocie z Tajnymi Danymi na Lądowisko [0,0]:
     * background.wav stopniowo się wycisza, a win.wav płynnie się podgłaśnia i gra już do końca misji.
     */
    public void startCrossfadeToWin() {
        if (winRequested) {
            return; // muzyka win.wav już gra lub właśnie wchodzi
        }
        encounterActive = false;
        if (encounterClip != null && encounterClip.isRunning()) {
            encounterClip.stop();
        }
        winRequested = true;
        crossfadingToWin = true;
        crossfadeProgress = 0.0;

        if (!muted && winClip != null) {
            winClip.stop();
            winClip.setFramePosition(0);
            setClipVolume(winClip, -48.0f);
            winClip.loop(Clip.LOOP_CONTINUOUSLY);
        }
    }

    /**
     * Aktualizuje płynne przenikanie głośności (background.wav -> win.wav) w każdej klatce Timera.
     */
    public void updateAudioFades(double dt) {
        if (!crossfadingToWin) {
            return;
        }
        crossfadeProgress = Math.min(1.0, crossfadeProgress + dt / CROSSFADE_DURATION);

        if (backgroundClip != null) {
            double bgLevel = Math.pow(1.0 - crossfadeProgress, 1.35);
            if (bgLevel <= 0.002) {
                if (backgroundClip.isRunning()) {
                    backgroundClip.stop();
                }
            } else {
                float bgDb = BG_BASE_DB + (float) (20.0 * Math.log10(bgLevel));
                setClipVolume(backgroundClip, bgDb);
            }
        }

        if (winClip != null) {
            double winLevel = Math.max(0.004, Math.pow(crossfadeProgress, 0.85));
            float winDb = WIN_MUSIC_BASE_DB + (float) (20.0 * Math.log10(winLevel));
            setClipVolume(winClip, winDb);
        }

        if (crossfadeProgress >= 1.0) {
            crossfadingToWin = false;
            backgroundRequested = false;
            if (backgroundClip != null && backgroundClip.isRunning()) {
                backgroundClip.stop();
            }
            if (winClip != null) {
                setClipVolume(winClip, WIN_MUSIC_BASE_DB);
            }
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

    /**
     * Podczas ewakuacji na Lądowisku 'H' dokłada delikatny dźwięk wirnika IO-1,
     * pozwalając dokończyć płynny crossfade background.wav -> win.wav bez nagłego cięcia.
     */
    public void startExtractionAudio() {
        introMusicRequested = false;
        if (introMusicClip != null && introMusicClip.isRunning()) {
            introMusicClip.stop();
        }
        if (!winRequested) {
            startCrossfadeToWin();
        }
        helicopterRequested = true;
        if (muted || helicopterClip == null) {
            return;
        }
        helicopterClip.stop();
        helicopterClip.setFramePosition(0);
        helicopterClip.loop(Clip.LOOP_CONTINUOUSLY);
    }

    public void stopWinMusic() {
        winRequested = false;
        crossfadingToWin = false;
        crossfadeProgress = 0.0;
        if (winClip != null && winClip.isRunning()) {
            winClip.stop();
        }
    }

    public void stopIntroAudio() {
        helicopterRequested = false;
        introMusicRequested = false;
        winRequested = false;
        crossfadingToWin = false;
        crossfadeProgress = 0.0;
        if (helicopterClip != null && helicopterClip.isRunning()) {
            helicopterClip.stop();
        }
        if (introMusicClip != null && introMusicClip.isRunning()) {
            introMusicClip.stop();
        }
        if (winClip != null && winClip.isRunning()) {
            winClip.stop();
        }
    }

    public void toggleMute() {
        muted = !muted;
        if (muted) {
            if (backgroundClip != null && backgroundClip.isRunning()) {
                backgroundClip.stop();
            }
            if (encounterClip != null && encounterClip.isRunning()) {
                encounterClip.stop();
            }
            if (helicopterClip != null && helicopterClip.isRunning()) {
                helicopterClip.stop();
            }
            if (introMusicClip != null && introMusicClip.isRunning()) {
                introMusicClip.stop();
            }
            if (winClip != null && winClip.isRunning()) {
                winClip.stop();
            }
        } else {
            if (helicopterRequested || introMusicRequested || winRequested) {
                if (helicopterRequested && helicopterClip != null && !helicopterClip.isRunning()) {
                    helicopterClip.loop(Clip.LOOP_CONTINUOUSLY);
                }
                if (introMusicRequested && introMusicClip != null && !introMusicClip.isRunning()) {
                    introMusicClip.start();
                }
                if (winRequested && winClip != null && !winClip.isRunning()) {
                    winClip.loop(Clip.LOOP_CONTINUOUSLY);
                }
                if (crossfadingToWin && backgroundRequested && backgroundClip != null && !backgroundClip.isRunning()) {
                    backgroundClip.loop(Clip.LOOP_CONTINUOUSLY);
                }
            } else if (encounterActive && encounterClip != null && !encounterClip.isRunning()) {
                encounterClip.loop(Clip.LOOP_CONTINUOUSLY);
            } else if (backgroundRequested && backgroundClip != null && !backgroundClip.isRunning()) {
                setClipVolume(backgroundClip, BG_BASE_DB);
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
