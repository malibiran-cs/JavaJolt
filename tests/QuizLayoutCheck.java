import edu.batstateu.javajolt.Question;
import edu.batstateu.javajolt.data.QuestionBank;
import edu.batstateu.javajolt.entity.Player;
import edu.batstateu.javajolt.enums.InputMode;
import edu.batstateu.javajolt.enums.JoltMessage;
import edu.batstateu.javajolt.enums.PowerUp;
import edu.batstateu.javajolt.enums.Topic;
import edu.batstateu.javajolt.enums.Difficulty;
import edu.batstateu.javajolt.game.GameSession;
import edu.batstateu.javajolt.types.CodeQuestion;
import edu.batstateu.javajolt.types.IdentificationQuestion;
import edu.batstateu.javajolt.types.MultipleChoiceQuestion;
import edu.batstateu.javajolt.ui.swing.AppSettings;
import edu.batstateu.javajolt.ui.swing.Theme;
import edu.batstateu.javajolt.ui.swing.component.JavaCodeEditor;
import edu.batstateu.javajolt.ui.swing.screen.QuestionScreen;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.Toolkit;
import java.awt.Rectangle;
import java.awt.event.ActionEvent;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.EnumSet;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import javax.imageio.ImageIO;
import javax.swing.JFrame;
import javax.swing.JScrollPane;
import javax.swing.JPanel;
import javax.swing.AbstractButton;
import javax.swing.JLabel;
import javax.swing.JTextArea;
import javax.swing.JTextPane;
import javax.swing.JRadioButton;
import javax.swing.text.StyleConstants;
import javax.swing.SwingUtilities;

/** Actual decorated-window measurements; no game saves or real preferences. */
public class QuizLayoutCheck {
    // Desktop cases reserve the measured 48px taskbar; the minimum is an outer window size.
    private static final int[][] SIZES = {{1366, 720}, {1280, 672}, {900, 620}, {1920, 1032}};
    private static JFrame frame;
    private static QuestionScreen screen;
    private static final Player PLAYER = new Player("Layout Preview", 1000);
    private static int checks;
    private static boolean simulatedLargeWindow;
    private static final AtomicInteger submits = new AtomicInteger();
    private static final AtomicInteger continues = new AtomicInteger();
    private static final AtomicReference<String> submitted = new AtomicReference<>();

    public static void main(String[] args) throws Exception {
        boolean baseline = args.length > 0 && args[0].equals("--baseline");
        Path captures = args.length > 1 ? Path.of(args[1]) : null;
        if (captures != null) Files.createDirectories(captures);
        Question ordinary = new QuestionBank().getQuestions().stream()
                .filter(question -> question.getInputMode() == InputMode.MULTI_LINE).findFirst().orElseThrow();
        List<String> measurements = new ArrayList<>();
        int oldMaster = AppSettings.getMasterVolume();
        boolean oldLight = Theme.isLightMode();
        try {
            onEdt(() -> {
                AppSettings.setMasterVolume(0);
                System.out.println("Desktop=" + Toolkit.getDefaultToolkit().getScreenSize());
                frame = new JFrame("Quiz layout check");
                System.out.println("Desktop insets=" + Toolkit.getDefaultToolkit().getScreenInsets(frame.getGraphicsConfiguration()));
            });
            System.out.println("theme,window,content,powers,battle,answer,viewport,visibleLines");
            for (boolean light : new boolean[]{false, true}) {
                onEdt(() -> {
                    Theme.setLightMode(light);
                    screen = new QuestionScreen(answer -> { submitted.set(answer); submits.incrementAndGet(); },
                            continues::incrementAndGet, () -> {}, power -> {});
                    frame.setContentPane(screen);
                });
                for (int[] size : SIZES) {
                    for (boolean powers : new boolean[]{false, true}) {
                        show(ordinary, size, powers);
                        onEdt(() -> {
                            JavaCodeEditor editor = find(screen, JavaCodeEditor.class);
                            JScrollPane scroll = (JScrollPane) SwingUtilities.getAncestorOfClass(JScrollPane.class, editor);
                            BorderLayout layout = (BorderLayout) screen.getLayout();
                            int battle = layout.getLayoutComponent(BorderLayout.NORTH).getHeight();
                            int answer = layout.getLayoutComponent(BorderLayout.CENTER).getHeight();
                            int viewport = scroll.getViewport().getExtentSize().height;
                            int lines = Math.max(0, viewport - editor.getInsets().top - editor.getInsets().bottom)
                                    / editor.getFontMetrics(editor.getFont()).getHeight();
                            String name = (light ? "light" : "dark") + "-" + size[0] + "-" + powers;
                            String measurement = (light ? "light" : "dark") + "," + size[0] + "x" + size[1]
                                    + "," + screen.getWidth() + "x" + screen.getHeight() + "," + powers
                                    + "," + battle + "," + answer + "," + viewport + "," + lines;
                            System.out.println(measurement);
                            measurements.add(measurement);
                            if (!baseline) {
                                check(viewport > 0, "Usable editor viewport: " + name);
                                if (size[0] == 1366) check(viewport >= 240, "Comfortable actual viewport: " + name);
                            }
                            if (captures != null) capture(captures.resolve(name + ".png"));
                        });
                    }
                }
            }
            if (captures != null) Files.write(captures.resolve("measurements.csv"), measurements);
            if (!baseline) checkUsability();
            if (!baseline) System.out.println("ALL QUIZ LAYOUT CHECKS PASSED (" + checks + ")");
        } finally {
            onEdt(() -> {
                if (frame != null) frame.dispose();
                Theme.setLightMode(oldLight);
                AppSettings.setMasterVolume(oldMaster);
            });
        }
    }

    private static void show(Question question, int[] size, boolean powers) throws Exception {
        onEdt(() -> {
            screen.showQuestion(question, 4, 12, PLAYER, 1000, 120, 3, 30);
            screen.showBattleMeta(question.getTopic(), "Integration Automaton",
                    powers ? EnumSet.allOf(PowerUp.class) : Set.of(), Set.of(), Set.of(), true);
            screen.showCountdown(90, false);
            screen.showJoltMessage(JoltMessage.SPARK);
            simulatedLargeWindow = size[0] > Toolkit.getDefaultToolkit().getScreenSize().width;
            frame.setContentPane(simulatedLargeWindow ? new JPanel() : screen);
            frame.setSize(size[0], size[1]);
            frame.setVisible(true);
            frame.validate();
            if (simulatedLargeWindow) {
                screen.setSize(new Dimension(size[0] - frame.getInsets().left - frame.getInsets().right,
                        size[1] - frame.getInsets().top - frame.getInsets().bottom));
            }
        });
        for (int pass = 0; pass < 6; pass++) onEdt(() -> {
            if (simulatedLargeWindow) layoutTree(screen);
            else frame.validate();
        });
    }

    private static void checkUsability() throws Exception {
        editorSizing();
        Question code = new CodeQuestion(9901, "Write a Java program.", Topic.OOP, Difficulty.ADVANCED,
                "Test explanation", "10", List.of("System.out.println"), List.of("java.util.List"));
        Question choice = new MultipleChoiceQuestion(9902, "Choose an answer.", Topic.VARIABLES,
                Difficulty.BEGINNER, "Test", List.of("A. One", "B. Two"), "A");
        Question identification = new IdentificationQuestion(9903, "Name a Java keyword.", Topic.VARIABLES,
                Difficulty.BEGINNER, "Test", List.of("int"));
        show(choice, SIZES[0], true);
        onEdt(() -> {
            check(screen.getInsets().top == 32 && find(screen, JRadioButton.class) != null,
                    "Multiple choice keeps normal spacing and cards");
        });
        show(code, SIZES[2], true);
        JavaCodeEditor[] editor = {null};
        int[] caret = {0};
        onEdt(() -> {
            editor[0] = find(screen, JavaCodeEditor.class);
            editor[0].setText("public class Code {\n    // retained code\n}\n");
            editor[0].setCaretPosition(5);
            caret[0] = editor[0].getCaretPosition();
            screen.showPowerUpNotice("Shield armed: your next damaging attack deals no damage.");
            screen.showCountdown(12, false);
            screen.showTimeout(PLAYER);
            screen.showBattleMeta(Topic.OOP, "Object Oriented Overlord", EnumSet.allOf(PowerUp.class),
                    Set.of(PowerUp.HINT), Set.of(PowerUp.SHIELD), true);
            screen.showJoltMessage(JoltMessage.SHORT_CIRCUIT);
            frame.validate();
        });
        settle();
        onEdt(() -> {
            check(find(screen, JavaCodeEditor.class) == editor[0] && editor[0].getCaretPosition() == caret[0]
                    && editor[0].getText().contains("retained code"), "Notices preserve editor, caret and code");
            JLabel notice = label("Time expired. You can still answer this question.");
            check(notice != null && notice.isVisible(), "Meaningful timeout notice is visible");
            check(!button("Shield ready").isEnabled() && !button("Hint").isEnabled(), "Power-up state preserved");
            assertControls();
            try {
                JScrollPane scroll = editorScroll();
                JTextArea gutter = (JTextArea) scroll.getRowHeader().getView();
                check(Math.abs(editor[0].modelToView2D(0).getY() - gutter.modelToView2D(0).getY()) < 1,
                        "First line number and code line align");
                check(editor[0].modelToView2D(0).getY() >= 0, "First code line is not clipped");
                check(gutter.getText().endsWith(Integer.toString(editor[0].getLineCount())), "Gutter updates on edits");
                check(StyleConstants.getForeground(editor[0].getStyledDocument().getCharacterElement(0).getAttributes())
                        .equals(Theme.ACCENT), "Java syntax highlighting remains active");
            } catch (javax.swing.text.BadLocationException e) { throw new AssertionError(e); }
            screen.showPowerUpNotice(null);
            check(!notice.isVisible(), "Empty notice stops reserving space");
            editor[0].setCaretPosition(editor[0].getDocument().getLength());
            editor[0].getActionMap().get("indent-code").actionPerformed(new ActionEvent(editor[0], 0, "Tab"));
            check(editor[0].getText().endsWith("    "), "Tab still inserts four spaces");
            screen.getActionMap().get("submit-or-continue").actionPerformed(new ActionEvent(screen, 0, "CtrlEnter"));
            check(submitted.get().equals(editor[0].getText()) && submits.get() == 1, "Ctrl+Enter submits code once");
            screen.setCheckingAnswer(true);
            screen.getActionMap().get("submit-or-continue").actionPerformed(new ActionEvent(screen, 0, "CtrlEnter"));
            check(submits.get() == 1, "Disabled submit stays disabled through keyboard shortcut");
            screen.setCheckingAnswer(false);
            editor[0].setText("// " + "long_statement".repeat(120) + "\n" + "int value = 1;\n".repeat(100));
            editor[0].setCaretPosition(0);
            frame.validate();
        });
        settle();
        onEdt(() -> {
            JScrollPane scroll = editorScroll();
            check(scroll.getHorizontalScrollBar().isVisible() && scroll.getVerticalScrollBar().isVisible(),
                    "Long code scrolls horizontally and vertically");
            scroll.getVerticalScrollBar().setValue(120);
            check(scroll.getRowHeader().getViewPosition().y == scroll.getViewport().getViewPosition().y,
                    "Gutter follows vertical scrolling");
            frame.setSize(1280, 672);
            screen.showCountdown(11, true);
        });
        settle();
        onEdt(() -> {
            check(find(screen, JavaCodeEditor.class) == editor[0] && editor[0].getText().contains("long_statement"),
                    "Resizing and timer updates preserve editor content");
            screen.showAnswerResult(true, "A readable explanation.", PLAYER, 1000, 150, 4, 30);
            screen.showBattleMeta(Topic.OOP, "Overlord", Set.of(), Set.of(), Set.of(), false);
        });
        settle();
        onEdt(() -> {
            check(screen.getInsets().top == 32 && find(screen, JavaCodeEditor.class) == null,
                    "Feedback restores normal layout and removes editor requirements");
            check(label("JAVA CODE EDITOR") == null && button("Continue") != null, "Feedback has no stale coding heading");
            screen.getActionMap().get("submit-or-continue").actionPerformed(new ActionEvent(screen, 0, "CtrlEnter"));
            check(continues.get() == 1, "Ctrl+Enter continues once after feedback");
        });
        show(choice, SIZES[0], true);
        show(code, SIZES[0], true);
        show(identification, SIZES[0], true);
        onEdt(() -> check(screen.getInsets().top == 32 && label("JAVA CODE EDITOR") == null,
                "Coding to identification restores normal heading and spacing"));
        show(code, SIZES[0], true);
        show(code, SIZES[0], true);
        onEdt(() -> {
            check(count(screen, JavaCodeEditor.class) == 1 && countText(screen, "Submit answer") == 1,
                    "Coding to coding has one editor and one submit button");
            screen.showLessonResult(new GameSession(PLAYER, Topic.OOP, Difficulty.ADVANCED, List.of(code)), false);
        });
        settle();
        onEdt(() -> check(screen.getInsets().top == 32 && label("JAVA CODE EDITOR") == null
                && button("Choose another topic") != null, "Lesson results reset coding layout and footer"));
        longContent(code);
        realContent();
    }

    private static void editorSizing() throws Exception {
        onEdt(() -> {
            JavaCodeEditor small = new JavaCodeEditor("class Code {}", 4, 20);
            JavaCodeEditor large = new JavaCodeEditor("class Code {}", 12, 70);
            large.setBorder(javax.swing.BorderFactory.createEmptyBorder(8, 8, 8, 8));
            Dimension preferred = large.getPreferredScrollableViewportSize();
            check(preferred.height > small.getPreferredScrollableViewportSize().height
                    && preferred.width > small.getPreferredScrollableViewportSize().width, "Rows and columns affect viewport sizing");
            check(preferred.height == large.getFontMetrics(large.getFont()).getHeight() * 12 + 16,
                    "Preferred viewport includes requested lines and insets");
            large.setText("int value;\n".repeat(100));
            check(large.getPreferredSize().height > preferred.height
                    && large.getPreferredScrollableViewportSize().equals(preferred), "Document grows independently of viewport preference");
            check(large.getFont().getSize() == 14 && !large.getScrollableTracksViewportWidth(),
                    "14 point font and non-wrapping Java remain unchanged");
        });
    }

    private static void longContent(Question code) throws Exception {
        Question longQuestion = new CodeQuestion(9904, ("Read this instruction and the code snippet carefully.\n"
                + "    System.out.println(42);\n").repeat(25), Topic.ARRAYS, Difficulty.ADVANCED, "Test",
                "expected line\n".repeat(50), List.of("a very long required concept ".repeat(25)),
                List.of("java.util.List", "java.util.Map", "java.util.Arrays"));
        show(longQuestion, SIZES[2], true);
        onEdt(() -> {
            JTextPane prompt = find((Container) ((BorderLayout) screen.getLayout()).getLayoutComponent(BorderLayout.NORTH), JTextPane.class);
            JScrollPane promptScroll = (JScrollPane) SwingUtilities.getAncestorOfClass(JScrollPane.class, prompt);
            check(promptScroll.getVerticalScrollBar().isVisible(), "Long styled prompt is scrollable");
            check(prompt.getText().contains(longQuestion.getQuestion()), "Long prompt retains all original text");
            JTextArea requirements = findRequirements();
            check(requirements.getText().contains(longQuestion.getExpectedOutput())
                    && requirements.getText().contains("java.util.Arrays"), "Long output, concepts and imports are retained");
            JScrollPane footer = (JScrollPane) SwingUtilities.getAncestorOfClass(JScrollPane.class, requirements);
            check(footer.getVerticalScrollBar().isVisible(), "Long requirements scroll instead of displacing controls");
            check(editorScroll().getViewport().getHeight() > 50, "Long content leaves editing space at minimum size");
            assertControls();
        });
        show(code, new int[]{700, 800}, true);
        onEdt(() -> {
            check(label("JAVA CODE EDITOR").getY() >= 0 && button("Submit answer").getWidth() > 0,
                    "Header/footer adapt at narrower than minimum width");
            assertControls();
        });
    }

    private static void realContent() throws Exception {
        List<Question> bank = new QuestionBank().getQuestions();
        int combinations = 0;
        for (boolean light : new boolean[]{false, true}) {
            onEdt(() -> {
                Theme.setLightMode(light);
                screen = new QuestionScreen(answer -> {}, () -> {}, () -> {}, power -> {});
            });
            for (Difficulty difficulty : Difficulty.values()) for (Topic topic : Topic.values()) {
                Question longest = null;
                for (Question question : bank) {
                    if (question.getInputMode() != InputMode.MULTI_LINE || question.getTopic() != topic
                            || question.getDifficulty() != difficulty) continue;
                    if (longest == null || contentLength(question) > contentLength(longest)) longest = question;
                }
                check(longest != null, "Coding content exists for " + topic + "/" + difficulty);
                show(longest, SIZES[2], true);
                onEdt(() -> {
                    check(editorScroll().getViewport().getHeight() > 50, "Real long coding question fits minimum size");
                    assertControls();
                });
                combinations++;
            }
        }
        System.out.println("Real coding content: " + combinations + " topic/difficulty/theme combinations");
    }

    private static int contentLength(Question question) {
        return question.getQuestion().length() + question.getExpectedOutput().length()
                + question.getRequiredConcepts().toString().length() + question.getRequiredImports().toString().length();
    }

    private static JScrollPane editorScroll() {
        return (JScrollPane) SwingUtilities.getAncestorOfClass(JScrollPane.class, find(screen, JavaCodeEditor.class));
    }

    private static JTextArea findRequirements() {
        for (JTextArea area : all(screen, JTextArea.class)) if (area.getText().startsWith("Expected output:")) return area;
        throw new AssertionError("Requirements missing");
    }

    private static void assertControls() {
        for (AbstractButton button : all(screen, AbstractButton.class)) {
            if (!button.isVisible() || !button.isShowing()) continue;
            Rectangle bounds = SwingUtilities.convertRectangle(button.getParent(), button.getBounds(), screen);
            check(bounds.width > 0 && bounds.height > 0 && bounds.x >= 0 && bounds.y >= 0
                    && bounds.x + bounds.width <= screen.getWidth() && bounds.y + bounds.height <= screen.getHeight(),
                    "Control remains within screen: " + button.getText());
            check(button.getWidth() >= button.getPreferredSize().width, "Control text fits: " + button.getText());
        }
    }

    private static AbstractButton button(String text) {
        for (AbstractButton button : all(screen, AbstractButton.class)) if (text.equals(button.getText())) return button;
        return null;
    }
    private static JLabel label(String text) {
        for (JLabel label : all(screen, JLabel.class)) if (text.equals(label.getText())) return label;
        return null;
    }
    private static int countText(Component root, String text) {
        int count = 0;
        for (AbstractButton button : all(root, AbstractButton.class)) if (text.equals(button.getText())) count++;
        return count;
    }
    private static int count(Component root, Class<?> type) { return all(root, type).size(); }
    private static <T> List<T> all(Component root, Class<T> type) {
        List<T> found = new ArrayList<>();
        if (type.isInstance(root)) found.add(type.cast(root));
        if (root instanceof Container container) for (Component child : container.getComponents()) found.addAll(all(child, type));
        return found;
    }
    private static void settle() throws Exception {
        for (int pass = 0; pass < 6; pass++) onEdt(frame::validate);
    }

    private static void layoutTree(Container container) {
        container.doLayout();
        for (Component component : container.getComponents()) {
            if (component instanceof Container child) layoutTree(child);
        }
    }

    private static void capture(Path file) {
        try {
            BufferedImage image = new BufferedImage(screen.getWidth(), screen.getHeight(), BufferedImage.TYPE_INT_RGB);
            Graphics2D graphics = image.createGraphics();
            screen.printAll(graphics);
            graphics.dispose();
            ImageIO.write(image, "png", file.toFile());
        } catch (java.io.IOException e) { throw new AssertionError(e); }
    }

    private static <T> T find(Component component, Class<T> type) {
        if (type.isInstance(component)) return type.cast(component);
        if (component instanceof Container container) {
            for (Component child : container.getComponents()) {
                T found = find(child, type);
                if (found != null) return found;
            }
        }
        return null;
    }

    private static void onEdt(Runnable action) throws Exception { SwingUtilities.invokeAndWait(action); }
    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
        checks++;
    }
}
