import edu.batstateu.javajolt.ui.swing.AppSettings;
import edu.batstateu.javajolt.ui.swing.SoundEffect;
import edu.batstateu.javajolt.ui.swing.UiSounds;
import edu.batstateu.javajolt.ui.swing.MainWindow;
import edu.batstateu.javajolt.ui.swing.ScreenId;
import edu.batstateu.javajolt.data.EnemyRoster;
import edu.batstateu.javajolt.data.QuestionBank;
import edu.batstateu.javajolt.entity.Player;
import edu.batstateu.javajolt.enums.Difficulty;
import edu.batstateu.javajolt.enums.InputMode;
import edu.batstateu.javajolt.enums.Topic;
import edu.batstateu.javajolt.service.AnswerTimerService;
import edu.batstateu.javajolt.service.LessonRunnerService;
import edu.batstateu.javajolt.service.LessonService;
import edu.batstateu.javajolt.service.PowerUpService;
import edu.batstateu.javajolt.service.QuestionService;
import edu.batstateu.javajolt.service.SaveService;
import edu.batstateu.javajolt.service.ScoreService;
import java.awt.Component;
import java.awt.Container;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.prefs.Preferences;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import javax.swing.AbstractButton;
import javax.swing.SwingUtilities;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.Clip;
import javax.sound.sampled.FloatControl;
import javax.sound.sampled.LineEvent;
import javax.sound.sampled.LineListener;

/** Catalog checks are device-independent; --probe-audio also verifies real SFX gates/gain. */
public class CountdownSoundCheck {
    private static int checks;

    public static void main(String[] args) throws Exception {
        float[] expected = {1.0f, 0.4f, 0.65f, 0.65f, 1.0f, 0.8f, 0.9f, 1.5f, 0.5f, 0.75f};
        for (SoundEffect effect : SoundEffect.values()) {
            check(effect.getVolume() == expected[effect.ordinal()], "Expected effect base gain: " + effect);
        }
        check(SoundEffect.TIMER_COUNTDOWN.getVolume() * 0.5f == 0.375f, "Countdown base at master 50");
        if (args.length == 1 && args[0].equals("--probe-audio")) probeAudio();
        System.out.println("ALL COUNTDOWN SOUND CHECKS PASSED (" + checks + ")");
    }

    private static void probeAudio() throws Exception {
        Preferences preferences = Preferences.userNodeForPackage(AppSettings.class);
        Map<String, String> original = new HashMap<>();
        for (String key : preferences.keys()) original.put(key, preferences.get(key, null));
        try {
            UiSounds.preload();
            long frames;
            Path file = Path.of("src/edu/batstateu/javajolt/ui/swing/assets/sfx",
                    SoundEffect.TIMER_COUNTDOWN.getResourcePath());
            try (var audio = AudioSystem.getAudioInputStream(file.toFile())) {
                frames = audio.getFrameLength();
            }
            Clip countdown = null;
            for (var info : AudioSystem.getMixerInfo()) {
                for (var line : AudioSystem.getMixer(info).getSourceLines()) {
                    if (line instanceof Clip clip && clip.getFrameLength() == frames) {
                        check(countdown == null, "Unique countdown line");
                        countdown = clip;
                    }
                }
            }
            check(countdown != null, "Native countdown Clip available");
            check(countdown.isControlSupported(FloatControl.Type.MASTER_GAIN), "Native gain control available");
            FloatControl gain = (FloatControl) countdown.getControl(FloatControl.Type.MASTER_GAIN);
            AppSettings.resetDefaults();
            check(Math.abs(gain.getValue() - 20 * Math.log10(0.75)) < 0.01, "Native base gain is 75% amplitude");
            AppSettings.setMasterVolume(50);
            check(Math.abs(gain.getValue() - 20 * Math.log10(0.375)) < 0.01, "Master applies once to countdown");
            // Keep the short start/stop probes quiet; gain-only checks above never start playback.
            AppSettings.setMasterVolume(1);
            AppSettings.setMusicEnabled(false);
            UiSounds.playFrom(SoundEffect.TIMER_COUNTDOWN, 0);
            awaitRunning(countdown, true);
            check(countdown.isRunning(), "Music off does not block countdown SFX");
            UiSounds.stop(SoundEffect.TIMER_COUNTDOWN);
            awaitRunning(countdown, false);
            AppSettings.setMusicVolume(0);
            UiSounds.playFrom(SoundEffect.TIMER_COUNTDOWN, 1000);
            awaitRunning(countdown, true);
            check(countdown.isRunning(), "Music zero does not block countdown offsets");
            UiSounds.stop(SoundEffect.TIMER_COUNTDOWN);
            awaitRunning(countdown, false);
            AppSettings.setCountdownSoundEnabled(false);
            UiSounds.play(SoundEffect.TIMER_COUNTDOWN);
            check(!countdown.isRunning(), "Countdown toggle gates playback");
            AppSettings.setCountdownSoundEnabled(true);
            AppSettings.setSoundEnabled(false);
            UiSounds.play(SoundEffect.TIMER_COUNTDOWN);
            check(!countdown.isRunning(), "SFX category gates countdown");
            AppSettings.setSoundEnabled(true);
            AppSettings.setMasterVolume(0);
            UiSounds.play(SoundEffect.TIMER_COUNTDOWN);
            check(!countdown.isRunning(), "Master zero gates countdown");
            AppSettings.setMasterVolume(1);
            UiSounds.playFrom(SoundEffect.TIMER_COUNTDOWN, Long.MAX_VALUE / 1000);
            check(!countdown.isRunning(), "Out-of-range offset stays silent");
            verifyCountdownTiming(countdown);
        } finally {
            UiSounds.stop(SoundEffect.TIMER_COUNTDOWN);
            preferences.clear();
            for (var entry : original.entrySet()) preferences.put(entry.getKey(), entry.getValue());
            AppSettings.applyAudioSettings();
            AppSettings.applyThemeSettings();
        }
    }

    private static void verifyCountdownTiming(Clip countdown) throws Exception {
        Path folder = Files.createTempDirectory("javajolt-countdown-sfx-");
        MainWindow[] window = {null};
        try {
            onEdt(() -> {
                Player player = new Player("Countdown Probe", 1000);
                player.setTutorialCompleted(true);
                QuestionService questions = new QuestionService(new QuestionBank());
                LessonRunnerService runner = new LessonRunnerService(questions, new LessonService(),
                        new EnemyRoster(), new ScoreService(), null);
                AnswerTimerService timer = new AnswerTimerService() {
                    @Override
                    public int getTimeLimitSeconds(Difficulty difficulty, InputMode mode) { return 5; }
                };
                window[0] = new MainWindow(player, questions, runner, Difficulty.BEGINNER,
                        new PowerUpService(), timer, new SaveService(folder.resolve("player.properties")));
                window[0].showScreen(ScreenId.MAIN_MENU);
                window[0].setVisible(true);
            });
            for (String action : new String[]{"Time Stop", "Submit answer", "navigate"}) {
                CountDownLatch started = new CountDownLatch(1);
                AtomicLong soundAt = new AtomicLong();
                long[] quizAt = {0};
                LineListener listener = event -> {
                    if (event.getType() == LineEvent.Type.START) {
                        soundAt.set(System.nanoTime());
                        started.countDown();
                    }
                };
                countdown.addLineListener(listener);
                try {
                    onEdt(() -> {
                        window[0].showScreen(ScreenId.MAIN_MENU);
                        button(window[0], "Explore Lessons").doClick(0);
                        button(window[0], Topic.VARIABLES.getLabel()).doClick(0);
                        quizAt[0] = System.nanoTime();
                        button(window[0], "Start Quiz").doClick(0);
                        check(!countdown.isRunning(), "No countdown before final three seconds");
                    });
                    check(started.await(4, TimeUnit.SECONDS), "Native countdown starts within bounded wait");
                    long elapsed = TimeUnit.NANOSECONDS.toMillis(soundAt.get() - quizAt[0]);
                    check(elapsed >= 1800 && elapsed <= 3000, "Five-second fixture starts warning at three seconds remaining");
                    onEdt(() -> {
                        if (action.equals("navigate")) window[0].showScreen(ScreenId.MAIN_MENU);
                        else button(window[0], action).doClick(0);
                    });
                    awaitRunning(countdown, false);
                    check(!countdown.isRunning(), "Countdown stops on " + action);
                } finally {
                    countdown.removeLineListener(listener);
                }
            }
        } finally {
            onEdt(() -> { if (window[0] != null) window[0].dispose(); });
            Files.deleteIfExists(folder.resolve("player.properties"));
            Files.deleteIfExists(folder);
        }
    }

    private static AbstractButton button(Component component, String text) {
        if (!component.isShowing()) return null;
        if (component instanceof AbstractButton button && (text.equals(button.getText())
                || ("Open the " + text + " lesson").equals(button.getToolTipText()))) return button;
        if (component instanceof Container parent) for (Component child : parent.getComponents()) {
            AbstractButton found = button(child, text);
            if (found != null) return found;
        }
        return null;
    }

    private static void onEdt(Runnable action) throws Exception {
        SwingUtilities.invokeAndWait(action);
    }

    private static void awaitRunning(Clip clip, boolean running) throws Exception {
        long end = System.nanoTime() + TimeUnit.SECONDS.toNanos(2);
        while (clip.isRunning() != running && System.nanoTime() < end) Thread.sleep(5);
        check(clip.isRunning() == running, "Native line reaches requested running state");
    }

    private static void check(boolean ok, String message) {
        if (!ok) throw new AssertionError(message);
        checks++;
    }
}
