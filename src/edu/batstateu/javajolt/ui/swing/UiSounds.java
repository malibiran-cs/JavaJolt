package edu.batstateu.javajolt.ui.swing;

import java.io.BufferedInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.EnumMap;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.Clip;
import javax.sound.sampled.FloatControl;
import javax.sound.sampled.LineEvent;
import javax.sound.sampled.LineListener;
import javax.sound.sampled.LineUnavailableException;
import javax.sound.sampled.UnsupportedAudioFileException;
import javax.swing.SwingUtilities;

public final class UiSounds {
    private static final String CLASSPATH_ROOT = "/edu/batstateu/javajolt/ui/swing/assets/sfx/";
    private static final Path SOURCE_ASSET_PATH = Path.of(
            "src", "edu", "batstateu", "javajolt", "ui", "swing", "assets", "sfx");
    private static final List<Path> FALLBACK_ROOTS = List.of(
            SOURCE_ASSET_PATH,
            Path.of("JavaJolt").resolve(SOURCE_ASSET_PATH),
            Path.of("JavaJolt-main").resolve(SOURCE_ASSET_PATH));
    private static final float MUTED_VOLUME = 0.0f;
    private static final double DECIBELS_PER_AMPLITUDE_DECADE = 20.0;
    private static final EnumMap<SoundEffect, Clip> CLIPS = new EnumMap<>(SoundEffect.class);

    private static int masterVolume = 100;

private static boolean soundEffectsEnabled = true;
private static boolean buttonSoundsEnabled = true;
private static boolean answerSoundsEnabled = true;
private static boolean countdownSoundsEnabled = true;

public static void configureAudio(
        int volume,
        boolean soundEffects,
        boolean buttonSounds,
        boolean answerSounds,
        boolean countdownSounds) {

    masterVolume = Math.max(0, Math.min(100, volume));

    soundEffectsEnabled = soundEffects;
    buttonSoundsEnabled = buttonSounds;
    answerSoundsEnabled = answerSounds;
    countdownSoundsEnabled = countdownSounds;

    for (SoundEffect effect : SoundEffect.values()) {
        useClip(effect, clip -> {
            if (!isSoundEnabled(effect)) {
                clip.stop();
            }

            applyVolume(effect, clip);
        });
    }
}

private static boolean isSoundEnabled(SoundEffect effect) {

    if (!soundEffectsEnabled || masterVolume == 0) {
        return false;
    }

    return switch (effect) {
        case BUTTON_HOVER, BUTTON_CLICK ->
                buttonSoundsEnabled;

        case ANSWER_CORRECT, ANSWER_INCORRECT ->
                answerSoundsEnabled;

        case TIMER_COUNTDOWN ->
                countdownSoundsEnabled;

        default -> true;
    };
}

private static void applyVolume(
        SoundEffect effect, Clip clip) {

    if (!clip.isControlSupported(
            FloatControl.Type.MASTER_GAIN)) {
        return;
    }

    FloatControl gain = (FloatControl)
            clip.getControl(FloatControl.Type.MASTER_GAIN);

    float volume = effect.getVolume()
            * (masterVolume / 100.0f);

    gain.setValue(gainForVolume(
            volume,
            gain.getMinimum(),
            gain.getMaximum()
    ));
}

    private UiSounds() {
    }

    public static void preload() {
        for (SoundEffect effect : SoundEffect.values()) {
            if (!CLIPS.containsKey(effect)) {
                load(effect);
            }
        }
    }

    public static void play(SoundEffect effect) {
        playFrom(effect, 0);
    }

    // The returned action detaches the observer; it does not stop a shared SFX clip.
    public static Runnable play(SoundEffect effect, Consumer<Boolean> playingChanged) {
        return play(effect, CLIPS.get(effect), playingChanged);
    }

    static Runnable play(SoundEffect effect, Clip clip, Consumer<Boolean> playingChanged) {
        if (clip == null || !isSoundEnabled(effect)) return () -> {};
        PlaybackObserver observer = new PlaybackObserver(clip, playingChanged);
        try {
            clip.stop();
            applyVolume(effect, clip);
            clip.setFramePosition(0);
            clip.addLineListener(observer);
            clip.start();
            return observer::cancel;
        } catch (RuntimeException e) {
            observer.cancel();
            markUnavailable(effect, clip, e);
            return () -> {};
        }
    }

public static void playFrom(
        SoundEffect effect, long startMillis) {

    if (!isSoundEnabled(effect)) {
        return;
    }

    useClip(effect, clip -> {

        long startMicros = TimeUnit.MILLISECONDS
                .toMicros(Math.max(0, startMillis));

        if (startMicros >= clip.getMicrosecondLength()) {
            return;
        }

        clip.stop();

        applyVolume(effect, clip);

        clip.setMicrosecondPosition(startMicros);
        clip.start();
    });
}

public static void loop(SoundEffect effect) {

    if (!isSoundEnabled(effect)) {
        return;
    }

    useClip(effect, clip -> {

        applyVolume(effect, clip);

        if (clip.isRunning()) {
            return;
        }

        clip.setFramePosition(0);
        clip.loop(Clip.LOOP_CONTINUOUSLY);
    });
}

    public static void stop(SoundEffect effect) {
        useClip(effect, Clip::stop);
    }

    private static void useClip(SoundEffect effect, Consumer<Clip> action) {
        Clip clip = CLIPS.get(effect);
        if (clip == null) {
            return;
        }
        try {
            action.accept(clip);
        } catch (RuntimeException e) {
            markUnavailable(effect, clip, e);
        }
    }

    private static void load(SoundEffect effect) {
        Clip clip = null;
        try (InputStream stream = new BufferedInputStream(open(effect.getResourcePath()));
                AudioInputStream audio = AudioSystem.getAudioInputStream(stream)) {
            clip = AudioSystem.getClip();
            clip.open(audio);
           applyVolume(effect, clip);
            CLIPS.put(effect, clip);
        } catch (IOException | UnsupportedAudioFileException | LineUnavailableException | RuntimeException e) {
            markUnavailable(effect, clip, e);
        }
    }

    private static float gainForVolume(float volume, float minimum, float maximum) {
        if (volume <= MUTED_VOLUME) {
            return minimum;
        }
        double decibels = DECIBELS_PER_AMPLITUDE_DECADE * Math.log10(volume);
        return (float) Math.max(minimum, Math.min(maximum, decibels));
    }

    private static InputStream open(String file) throws IOException {
        InputStream packaged = UiSounds.class.getResourceAsStream(CLASSPATH_ROOT + file);
        if (packaged != null) {
            return packaged;
        }
        for (Path root : FALLBACK_ROOTS) {
            Path path = root.resolve(file);
            if (Files.isRegularFile(path)) {
                return Files.newInputStream(path);
            }
        }
        throw new IOException("sound file not found: " + file);
    }

    private static void markUnavailable(SoundEffect effect, Clip clip, Exception cause) {
        // NOTE: Audio is cosmetic; a null cache entry prevents retries and repeated warnings.
        CLIPS.put(effect, null);
        if (clip != null) {
            try {
                clip.close();
            } catch (RuntimeException e) {
                cause.addSuppressed(e);
            }
        }
        System.err.println("Sound " + effect + " unavailable: " + cause);
    }

    private static final class PlaybackObserver implements LineListener {
        private final Clip clip;
        private final Consumer<Boolean> playingChanged;
        private boolean started;
        private boolean finished;

        private PlaybackObserver(Clip clip, Consumer<Boolean> playingChanged) {
            this.clip = clip;
            this.playingChanged = playingChanged;
        }

        @Override
        public synchronized void update(LineEvent event) {
            if (finished) return;
            if (event.getType() == LineEvent.Type.START && !started) {
                started = true;
                SwingUtilities.invokeLater(() -> playingChanged.accept(true));
            } else if (event.getType() == LineEvent.Type.STOP || event.getType() == LineEvent.Type.CLOSE) {
                cancel();
            }
        }

        private synchronized void cancel() {
            if (finished) return;
            finished = true;
            clip.removeLineListener(this);
            if (started) SwingUtilities.invokeLater(() -> playingChanged.accept(false));
        }
    }
}
