package edu.batstateu.javajolt.ui.swing;

import edu.batstateu.javajolt.Question;
import edu.batstateu.javajolt.data.EnemyRoster;
import edu.batstateu.javajolt.data.QuestionBank;
import edu.batstateu.javajolt.data.TutorialContent;
import edu.batstateu.javajolt.entity.LessonPage;
import edu.batstateu.javajolt.entity.Player;
import edu.batstateu.javajolt.enums.Difficulty;
import edu.batstateu.javajolt.enums.Topic;
import edu.batstateu.javajolt.exception.LessonFileException;
import edu.batstateu.javajolt.game.GameSession;
import edu.batstateu.javajolt.service.AnswerTimerService;
import edu.batstateu.javajolt.service.LessonRunnerService;
import edu.batstateu.javajolt.service.LessonService;
import edu.batstateu.javajolt.service.PowerUpService;
import edu.batstateu.javajolt.service.QuestionService;
import edu.batstateu.javajolt.service.SaveService;
import edu.batstateu.javajolt.service.ScoreService;
import edu.batstateu.javajolt.service.TutorialService;
import edu.batstateu.javajolt.types.IdentificationQuestion;
import java.awt.Component;
import java.awt.Container;
import java.awt.Window;
import java.awt.event.WindowEvent;
import java.nio.file.Files;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BooleanSupplier;
import java.util.concurrent.TimeUnit;
import java.util.prefs.Preferences;
import javax.swing.AbstractButton;
import javax.swing.JDialog;
import javax.swing.SwingUtilities;
import javax.swing.text.JTextComponent;

/** Actual window callbacks with a fake mixer and temporary player saves. */
public class MusicNavigationCheck {
    private static int checks;
    private static MainWindow window;
    private static RecordingRunner runner;
    private static FailingLessons lessons;

    public static void main(String[] args) throws Exception {
        Preferences preferences = Preferences.userNodeForPackage(AppSettings.class);
        Map<String, String> original = new HashMap<>();
        for (String key : preferences.keys()) original.put(key, preferences.get(key, null));
        try {
            onEdt(AppSettings::resetDefaults);
            for (Difficulty difficulty : Difficulty.values()) navigation(difficulty);
            System.out.println("ALL MUSIC NAVIGATION CHECKS PASSED (" + checks + ")");
        } finally {
            onEdt(() -> { if (window != null) window.dispose(); });
            preferences.clear();
            for (var entry : original.entrySet()) preferences.put(entry.getKey(), entry.getValue());
            onEdt(() -> { AppSettings.applyAudioSettings(); AppSettings.applyThemeSettings(); });
        }
    }

    private static void navigation(Difficulty difficulty) throws Exception {
        var folder = Files.createTempDirectory("javajolt-music-navigation-");
        var save = folder.resolve("player.properties");
        try (var rig = new MusicIntegrationCheck.Rig()) {
            Player player = new Player("Music Test", 2000);
            player.setTutorialCompleted(true);
            for (Difficulty level : Difficulty.values()) for (Topic topic : Topic.values()) player.complete(topic, level);
            SaveService saves = new SaveService(save);
            saves.save(player, difficulty);
            onEdt(() -> {
                QuestionService questions = new QuestionService(new QuestionBank());
                lessons = new FailingLessons();
                ScoreService scores = new ScoreService();
                runner = new RecordingRunner(questions, lessons, scores);
                PowerUpService powers = new PowerUpService();
                AnswerTimerService timer = new AnswerTimerService();
                TutorialService tutorial = new TutorialService(new TutorialContent(runner, scores, timer, powers),
                        runner, timer, powers);
                TutorialCoordinator coordinator = new TutorialCoordinator(tutorial) {
                    @Override
                    public void showQuestionSteps(Window owner, int index, Runnable close) { }
                };
                window = new MainWindow(player, questions, runner, difficulty, powers, timer,
                        saves, coordinator, rig.player, lessons);
                window.showScreen(ScreenId.TITLE);
                window.setVisible(true);
            });
            rig.idle();
            var title = rig.backend.last();
            onEdt(() -> {
                window.showScreen(ScreenId.WELCOME);
                window.showScreen(ScreenId.TUTORIAL_CHOICE);
                window.showScreen(ScreenId.MAIN_MENU);
                click("Settings");
                click("BACK TO DASHBOARD");
                click("Achievements");
                click("Back to Main Menu");
                // These cards have not been registered yet; QUESTION has no session.
                window.showScreen(ScreenId.TEXTBOOK);
                window.showScreen(ScreenId.RESULTS);
                window.showScreen(ScreenId.QUESTION);
            });
            rig.idle();
            check(rig.backend.last() == title && title.starts == 1, "Title family and rejected navigation continuous");
            onEdt(() -> {
                AppSettings.setSoundEnabled(false);
                AppSettings.setMusicVolume(60);
            });
            rig.idle();
            check(title.running && title.gain == 0.6f && title.starts == 1, "SFX off leaves music audible");
            onEdt(AppSettings::resetDefaults);
            rig.idle();
            check(title.starts == 1 && title.gain == 1, "Batched reset changes gain without restarting");
            for (Topic topic : Topic.values()) {
                onEdt(() -> { click("Explore Lessons"); click(topic.getLabel()); });
                rig.idle();
                var textbook = rig.backend.last();
                check(textbook.track == MusicTrack.TEXTBOOK, "Textbook route: " + topic + " / " + difficulty);
                onEdt(() -> {
                    click("Next"); click("Previous");
                    window.showScreen(ScreenId.TEXTBOOK);
                });
                rig.idle();
                check(textbook.starts == 1, "Page navigation does not restart");
                onEdt(() -> click("Start Quiz"));
                rig.idle();
                check(rig.backend.last().track == MusicTrack.forTopic(topic), "Session topic route: " + topic + " / " + difficulty);
                onEdt(() -> window.showScreen(ScreenId.MAIN_MENU));
                rig.idle();
                check(rig.backend.last().track == MusicTrack.TITLE, "Abandonment returns Title");
                var menuTrack = rig.backend.last();
                onEdt(() -> window.showScreen(ScreenId.QUESTION));
                rig.idle();
                check(rig.backend.last() == menuTrack, "Abandoned session cannot restore stale quiz music");
            }
            failedTextbook(rig);
            // Real pass, accuracy failure and HP defeat all route through normal results callbacks.
            for (String outcome : List.of("pass", "accuracy", "hp")) {
                onEdt(() -> {
                    window.showScreen(ScreenId.MAIN_MENU);
                    click("Explore Lessons"); click(Topic.OOP.getLabel()); click("Start Quiz");
                });
                rig.idle();
                var quiz = rig.backend.last();
                for (int answer = 0; answer < 2; answer++) {
                    onEdt(() -> {
                        editable(window).setText(outcome.equals("pass") ? "ok" : "wrong");
                        if (outcome.equals("hp")) player.takeDamage(player.getMaxHp() - 1);
                        click("Submit answer");
                    });
                    String next = outcome.equals("hp") ? "View results" : "Continue";
                    await(() -> button(window, next) != null && button(window, next).isShowing());
                    rig.idle();
                    check(rig.backend.last() == quiz && quiz.starts == 1, "Answer feedback preserves quiz music");
                    SwingUtilities.invokeLater(() -> click(next));
                    if (outcome.equals("hp")) break;
                }
                await(() -> button(window, "Try Again") != null && button(window, "Try Again").isShowing());
                rig.idle();
                check(rig.backend.last().track == MusicTrack.TITLE, "Results route: " + outcome);
                var resultsTrack = rig.backend.last();
                onEdt(() -> window.showScreen(ScreenId.QUESTION));
                rig.idle();
                check(rig.backend.last() == resultsTrack, "Settled session cannot restore stale quiz music");
                onEdt(() -> click("Try Again"));
                rig.idle();
                check(rig.backend.last().track == MusicTrack.OOP && rig.backend.last() != quiz
                        && rig.backend.last().position == 0, "Direct retry uses completed session topic at zero");
            }
            onEdt(() -> window.showScreen(ScreenId.MAIN_MENU));
            rig.idle();
            var beforeDialog = rig.backend.last();
            SwingUtilities.invokeLater(() -> window.dispatchEvent(new WindowEvent(window, WindowEvent.WINDOW_CLOSING)));
            await(() -> dialog("Exit JavaJolt") != null);
            onEdt(() -> button(dialog("Exit JavaJolt"), "Cancel").doClick());
            rig.idle();
            check(beforeDialog.starts == 1 && beforeDialog.running && window.isDisplayable(), "Canceled exit preserves music");
            for (boolean replay : List.of(false, true)) {
                onEdt(() -> {
                    window.startTutorial(replay);
                    window.showScreen(ScreenId.TEXTBOOK);
                    window.showScreen(ScreenId.SETTINGS);
                    window.showScreen(ScreenId.MAIN_MENU);
                });
                rig.idle();
                check(rig.backend.last() == beforeDialog && beforeDialog.starts == 1,
                        "Tutorial/replay and guarded navigation retain Title");
            }
            onEdt(window::dispose);
        } finally {
            onEdt(() -> { if (window != null) window.dispose(); });
            Files.deleteIfExists(save);
            Files.deleteIfExists(folder);
        }
    }

    private static void failedTextbook(MusicIntegrationCheck.Rig rig) throws Exception {
        onEdt(() -> { window.showScreen(ScreenId.MAIN_MENU); click("Explore Lessons"); lessons.fail = true; });
        rig.idle();
        var title = rig.backend.last();
        SwingUtilities.invokeLater(() -> click(Topic.VARIABLES.getLabel()));
        await(() -> dialog("Textbook Error") != null);
        rig.idle();
        check(rig.backend.last() == title && title.running, "Failed page load preserves music through modal");
        onEdt(() -> { dialog("Textbook Error").dispose(); lessons.fail = false; });
    }

    private static void await(BooleanSupplier condition) throws Exception {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(8);
        boolean[] done = {false};
        while (System.nanoTime() < deadline) {
            onEdt(() -> {
                JDialog notice = dialog("New Difficulty");
                if (notice != null) notice.dispose();
                done[0] = condition.getAsBoolean();
            });
            if (done[0]) return;
            Thread.sleep(20);
        }
        throw new AssertionError("Timed out waiting for Swing transition");
    }

    private static void onEdt(Runnable action) throws Exception { SwingUtilities.invokeAndWait(action); }
    private static void check(boolean ok, String message) { if (!ok) throw new AssertionError(message); checks++; }
    private static void click(String text) {
        AbstractButton button = button(window, text);
        if (button == null) throw new AssertionError("Missing button: " + text);
        button.doClick();
    }
    private static AbstractButton button(Component component, String text) {
        if (!component.isShowing()) return null;
        if (component instanceof AbstractButton button && (text.equals(button.getText())
                || text.equals(button.getAccessibleContext().getAccessibleName())
                || ("Open the " + text + " lesson").equals(button.getToolTipText()))) return button;
        if (component instanceof Container parent) for (Component child : parent.getComponents()) {
            AbstractButton found = button(child, text);
            if (found != null) return found;
        }
        return null;
    }
    private static JTextComponent editable(Component component) {
        if (component instanceof JTextComponent text && text.isEditable() && text.isShowing()) return text;
        if (component instanceof Container parent) for (Component child : parent.getComponents()) {
            JTextComponent found = editable(child);
            if (found != null) return found;
        }
        return null;
    }
    private static JDialog dialog(String title) {
        for (Window open : Window.getWindows()) if (open instanceof JDialog dialog
                && dialog.isShowing() && title.equals(dialog.getTitle())) return dialog;
        return null;
    }

    private static final class FailingLessons extends LessonService {
        boolean fail;
        @Override
        public List<LessonPage> loadPages(Topic topic, Difficulty difficulty) throws LessonFileException {
            if (fail) throw new LessonFileException("Injected textbook failure");
            return super.loadPages(topic, difficulty);
        }
    }

    private static final class RecordingRunner extends LessonRunnerService {
        RecordingRunner(QuestionService questions, LessonService lessons, ScoreService scores) {
            super(questions, lessons, new EnemyRoster(), scores, null);
        }
        @Override
        public GameSession startSession(Player owner, Topic topic, Difficulty difficulty) {
            List<Question> questions = List.of(
                    new IdentificationQuestion(9001, "Enter ok", topic, difficulty, "ok", List.of("ok")),
                    new IdentificationQuestion(9002, "Enter ok again", topic, difficulty, "ok", List.of("ok")));
            return super.startSession(owner, topic, difficulty, questions);
        }
    }
}
