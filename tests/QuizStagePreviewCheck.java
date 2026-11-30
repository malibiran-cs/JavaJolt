import edu.batstateu.javajolt.Question;
import edu.batstateu.javajolt.data.QuestionBank;
import edu.batstateu.javajolt.enums.Difficulty;
import edu.batstateu.javajolt.enums.Topic;
import edu.batstateu.javajolt.preview.StagePreview;
import edu.batstateu.javajolt.ui.swing.AppSettings;
import edu.batstateu.javajolt.ui.swing.MainWindow;
import edu.batstateu.javajolt.ui.swing.ScreenId;
import edu.batstateu.javajolt.ui.swing.component.JavaCodeEditor;
import edu.batstateu.javajolt.ui.swing.screen.QuestionScreen;
import edu.batstateu.javajolt.types.IdentificationQuestion;
import java.awt.Component;
import java.awt.Container;
import java.awt.Graphics2D;
import java.awt.Window;
import java.awt.image.BufferedImage;
import java.awt.event.ActionEvent;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;
import java.util.concurrent.atomic.AtomicReference;
import javax.imageio.ImageIO;
import javax.swing.AbstractButton;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JScrollPane;
import javax.swing.JRadioButton;
import javax.swing.JTextField;
import javax.swing.JTextPane;
import javax.swing.JLabel;
import javax.swing.text.DefaultEditorKit;
import javax.swing.SwingUtilities;

/** Exercises the shipped StagePreview launcher; all saves go to PreviewSandbox. */
public class QuizStagePreviewCheck {
    private static int checks;
    private static final QuestionBank ANSWER_KEY = new QuestionBank();

    public static void main(String[] args) throws Exception {
        AtomicReference<Throwable> uiFailure = new AtomicReference<>();
        Thread.UncaughtExceptionHandler previousHandler = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler((thread, failure) -> uiFailure.compareAndSet(null, failure));
        Path captures = args.length > 0 ? Path.of(args[0]) : null;
        if (captures != null) Files.createDirectories(captures);
        int oldMaster = AppSettings.getMasterVolume();
        AppSettings.ThemeMode oldTheme = AppSettings.getThemeMode();
        try {
            onEdt(() -> AppSettings.setMasterVolume(0));
            StagePreview.main(new String[]{"all", "--xp=1000"});
            await(() -> titled("Stage Preview") != null);
            onEdt(() -> button(titled("Stage Preview"), Difficulty.BEGINNER.getLabel()).doClick(0));
            await(() -> current() != null && titled("JavaJolt dev: difficulty switcher") != null);
            onEdt(() -> {
                JFrame switcher = (JFrame) titled("JavaJolt dev: difficulty switcher");
                check(current().getIconImages().size() == 7 && switcher.getIconImages().equals(current().getIconImages()),
                        "StagePreview main window and difficulty switcher share the official icons");
            });
            onEdt(() -> System.out.println("Display scale=" + current().getGraphicsConfiguration().getDefaultTransform()));
            for (Difficulty difficulty : Difficulty.values()) {
                onEdt(() -> {
                    AppSettings.setThemeMode(difficulty == Difficulty.ADVANCED
                            ? AppSettings.ThemeMode.LIGHT : AppSettings.ThemeMode.DARK);
                    button(titled("JavaJolt dev: difficulty switcher"), difficulty.getLabel()).doClick(0);
                });
                for (Topic topic : new Topic[]{Topic.DECISIONS, Topic.LOOPS, Topic.ARRAYS, Topic.EXCEPTION_HANDLING, Topic.OOP}) {
                    openCoding(topic, difficulty);
                    onEdt(() -> {
                        MainWindow window = current();
                        JavaCodeEditor editor = find(window, JavaCodeEditor.class);
                        JScrollPane scroll = (JScrollPane) SwingUtilities.getAncestorOfClass(JScrollPane.class, editor);
                        check(scroll.getViewport().getHeight() >= 200, "StagePreview coding viewport is comfortable");
                        for (String power : new String[]{"Hint", "Shield", "Heal", "Time Stop"}) {
                            check(button(window, power).isShowing(), "All unlocked power-ups visible: " + power);
                        }
                        System.out.println("StagePreview " + difficulty + "/" + topic + ": viewport="
                                + scroll.getViewport().getHeight());
                        if (captures != null) capture(window, captures.resolve("preview-" + difficulty + "-" + topic + ".png"));
                    });
                    checkEditingDuringQuiz();
                }
            }
            onEdt(() -> {
                for (Window window : Window.getWindows()) window.dispose();
            });
            StagePreview.main(new String[]{"beginner", "--xp=0"});
            await(() -> current() != null);
            openCoding(Topic.ARRAYS, Difficulty.BEGINNER);
            checkEditingDuringQuiz();
            onEdt(() -> {
                check(!button(current(), "Hint").isShowing() && !button(current(), "Shield").isShowing(),
                        "Low-level preview has no power-up row");
                check(find(current(), JavaCodeEditor.class) != null, "Low-level preview retains the coding editor");
            });
            if (uiFailure.get() != null) throw new AssertionError("Uncaught Swing exception during preview", uiFailure.get());
            System.out.println("ALL QUIZ STAGE PREVIEW CHECKS PASSED (" + checks + ")");
        } finally {
            onEdt(() -> {
                for (Window window : Window.getWindows()) window.dispose();
                AppSettings.setMasterVolume(oldMaster);
                AppSettings.setThemeMode(oldTheme);
            });
            Thread.setDefaultUncaughtExceptionHandler(previousHandler);
        }
    }

    private static void openCoding(Topic topic, Difficulty difficulty) throws Exception {
        // Selection may omit coding entirely. Abandon before the final submission and retry.
        for (int attempt = 0; attempt < 12; attempt++) {
            onEdt(() -> {
                MainWindow window = current();
                window.setSize(1366, 720);
                window.showScreen(ScreenId.MAIN_MENU);
                button(window, "Explore Lessons").doClick(0);
                button(window, topic.getLabel()).doClick(0);
                button(window, "Start Quiz").doClick(0);
            });
            // The real quiz orders tiers from easy to hard; use ordinary answer/continue callbacks.
            for (int index = 0; index < 12; index++) {
                boolean[] coding = {false};
                for (int pass = 0; pass < 6; pass++) onEdt(() -> current().validate());
                onEdt(() -> coding[0] = find(current(), JavaCodeEditor.class) != null);
                if (coding[0]) return;
                if (index == 11) break;
                onEdt(() -> answerCurrent(topic, difficulty));
                await(() -> button(current(), "Continue") != null && button(current(), "Continue").isShowing());
                onEdt(() -> button(current(), "Continue").doClick(0));
            }
        }
        throw new AssertionError("No coding question encountered in the real preview quiz: " + topic);
    }

    private static void answerCurrent(Topic topic, Difficulty difficulty) {
        MainWindow window = current();
        String prompt = find(window, JTextPane.class).getText().replace("\r\n", "\n").strip();
        Question question = ANSWER_KEY.getQuestions().stream().filter(candidate -> candidate.getTopic() == topic
                && candidate.getDifficulty() == difficulty && candidate.getQuestion().strip().equals(prompt))
                .findFirst().orElseThrow(() -> new AssertionError("Unknown preview prompt: " + prompt));
        if (question.getChoices().isEmpty()) {
            // Test oracle only: retrieve the existing identification answer, never change evaluation.
            String answer = IdentificationQuestion.class.cast(question).getAcceptedAnswers().get(0);
            find(window, JTextField.class).setText(answer);
        } else {
            String correct = question.getChoices().stream().filter(choice -> question.isCorrect(choice.substring(0, 1)))
                    .findFirst().orElseThrow();
            String expected = normalizeChoice(correct);
            boolean[] selected = {false};
            selectChoice(window, expected, selected);
            check(selected[0], "Select the actual correct shuffled choice");
        }
        button(window, "Submit answer").doClick(0);
    }

    private static void checkEditingDuringQuiz() throws Exception {
        JavaCodeEditor[] originalEditor = {null};
        String[] originalText = {null};
        int[] beforeSeconds = {0};
        onEdt(() -> {
            originalEditor[0] = find(current(), JavaCodeEditor.class);
            originalText[0] = documentText(originalEditor[0]);
            beforeSeconds[0] = countdown(current());
            originalEditor[0].selectAll();
            originalEditor[0].replaceSelection("    if (score >= 60) {}");
            originalEditor[0].setCaretPosition(documentText(originalEditor[0]).indexOf('{') + 1);
            originalEditor[0].getActionMap().get(DefaultEditorKit.insertBreakAction)
                    .actionPerformed(new ActionEvent(originalEditor[0], 0, "Enter"));
            find(current(), QuestionScreen.class).showPowerUpNotice("Editor check: code and history remain active.");
        });
        Thread.sleep(1200);
        onEdt(() -> {
            JavaCodeEditor editor = find(current(), JavaCodeEditor.class);
            check(editor == originalEditor[0] && documentText(editor).contains("\n        \n"),
                    "Smart Enter works in the real timed quiz and notices preserve the editor");
            check(countdown(current()) < beforeSeconds[0], "Quiz timer keeps counting during editor operations");
            editor.getActionMap().get("undo-code").actionPerformed(new ActionEvent(editor, 0, "undo"));
        });
        onEdt(() -> {});
        onEdt(() -> {
            JavaCodeEditor editor = originalEditor[0];
            editor.getActionMap().get("undo-code").actionPerformed(new ActionEvent(editor, 0, "undo"));
            check(documentText(editor).equals(originalText[0]), "Real quiz undo restores the original template after notices");
            find(current(), QuestionScreen.class).showPowerUpNotice(null);
        });
        onEdt(() -> current().validate());
        onEdt(() -> {
            JavaCodeEditor editor = originalEditor[0];
            try {
                check(editor.modelToView2D(0) != null && editor.modelToView2D(editor.getDocument().getLength()) != null,
                        "Original template remains drawable after compound undo");
            } catch (javax.swing.text.BadLocationException e) {
                throw new AssertionError("Restored template has an invalid Swing text view", e);
            }
        });
    }

    private static String documentText(JavaCodeEditor editor) {
        try { return editor.getDocument().getText(0, editor.getDocument().getLength()); }
        catch (javax.swing.text.BadLocationException e) { throw new AssertionError(e); }
    }

    private static int countdown(Component root) {
        if (root instanceof JLabel label && root.isShowing() && label.getText() != null && label.getText().startsWith("TIME: ")) {
            return Integer.parseInt(label.getText().split(" ")[1]);
        }
        if (root instanceof Container container) for (Component child : container.getComponents()) {
            int seconds = countdown(child);
            if (seconds >= 0) return seconds;
        }
        return -1;
    }

    private static void selectChoice(Component root, String expected, boolean[] selected) {
        if (root instanceof JRadioButton radio && radio.isShowing() && normalizeChoice(radio.getText()).equals(expected)) {
            radio.doClick(0);
            selected[0] = true;
        }
        if (root instanceof Container container) for (Component child : container.getComponents()) selectChoice(child, expected, selected);
    }

    private static String normalizeChoice(String text) {
        String plain = text.startsWith("<html>")
                ? text.replace("<br>", " ").replaceAll("<[^>]*>", "").replace("&lt;", "<")
                        .replace("&gt;", ">").replace("&amp;", "&")
                : text;
        return plain.replaceFirst("^[A-Z]\\.\\s*", "").replaceAll("\\s+", " ").strip();
    }

    private static void await(BooleanSupplier condition) throws Exception {
        long end = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
        while (System.nanoTime() < end) {
            boolean[] ready = {false};
            onEdt(() -> ready[0] = condition.getAsBoolean());
            if (ready[0]) return;
            Thread.sleep(20);
        }
        throw new AssertionError("Preview window did not open");
    }

    private static MainWindow current() {
        for (Window window : Window.getWindows()) {
            if (window instanceof MainWindow main && main.isShowing()) return main;
        }
        return null;
    }
    private static Window titled(String title) {
        for (Window window : Window.getWindows()) {
            if (!window.isShowing()) continue;
            if (window instanceof JFrame frame && title.equals(frame.getTitle())) return frame;
            if (window instanceof JDialog dialog && title.equals(dialog.getTitle())) return dialog;
        }
        return null;
    }
    private static AbstractButton button(Component component, String text) {
        if (component instanceof AbstractButton button && (text.equals(button.getText())
                || text.equals(button.getAccessibleContext().getAccessibleName())
                || ("Open the " + text + " lesson").equals(button.getToolTipText()))) return button;
        if (component instanceof Container container) for (Component child : container.getComponents()) {
            AbstractButton found = button(child, text);
            if (found != null) return found;
        }
        return null;
    }
    private static <T> T find(Component component, Class<T> type) {
        if (type.isInstance(component) && component.isShowing()) return type.cast(component);
        if (component instanceof Container container) for (Component child : container.getComponents()) {
            T found = find(child, type);
            if (found != null) return found;
        }
        return null;
    }
    private static void capture(MainWindow window, Path file) {
        try {
            Container content = window.getContentPane();
            BufferedImage image = new BufferedImage(content.getWidth(), content.getHeight(), BufferedImage.TYPE_INT_RGB);
            Graphics2D graphics = image.createGraphics();
            content.printAll(graphics);
            graphics.dispose();
            ImageIO.write(image, "png", file.toFile());
        } catch (java.io.IOException e) { throw new AssertionError(e); }
    }
    private static void onEdt(Runnable action) throws Exception { SwingUtilities.invokeAndWait(action); }
    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
        checks++;
    }
}
