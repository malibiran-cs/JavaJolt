import edu.batstateu.javajolt.entity.Player;
import edu.batstateu.javajolt.enums.Difficulty;
import edu.batstateu.javajolt.enums.Topic;
import edu.batstateu.javajolt.types.CodeQuestion;
import edu.batstateu.javajolt.ui.swing.AppSettings;
import edu.batstateu.javajolt.ui.swing.Theme;
import edu.batstateu.javajolt.ui.swing.component.JavaCodeEditor;
import edu.batstateu.javajolt.ui.swing.screen.QuestionScreen;
import java.awt.Component;
import java.awt.Container;
import java.awt.Graphics2D;
import java.awt.KeyboardFocusManager;
import java.awt.Robot;
import java.awt.Toolkit;
import java.awt.datatransfer.StringSelection;
import java.awt.datatransfer.Transferable;
import java.awt.event.KeyEvent;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import javax.imageio.ImageIO;
import javax.swing.JFrame;
import javax.swing.SwingUtilities;

/** Native focus/key/clipboard and visual checks; clipboard contents are restored on exit. */
public class JavaCodeEditorGuiCheck {
    private static JFrame frame;
    private static QuestionScreen screen;
    private static JavaCodeEditor editor;
    private static Robot robot;
    private static int checks;
    private static final AtomicInteger submits = new AtomicInteger();
    private static final AtomicInteger continues = new AtomicInteger();
    private static final AtomicReference<String> submitted = new AtomicReference<>();
    private static final Player PLAYER = new Player("Editor Check", 1000);
    private static final CodeQuestion QUESTION = new CodeQuestion(9900, "Write a Java program.", Topic.OOP,
            Difficulty.ADVANCED, "Test", "Test", List.of(), List.of());

    public static void main(String[] args) throws Exception {
        Path captures = args.length > 0 ? Path.of(args[0]) : null;
        if (captures != null) Files.createDirectories(captures);
        var clipboard = Toolkit.getDefaultToolkit().getSystemClipboard();
        Transferable previous = clipboard.getContents(null);
        boolean oldTheme = Theme.isLightMode();
        int oldMaster = AppSettings.getMasterVolume();
        AtomicReference<Throwable> uiFailure = new AtomicReference<>();
        Thread.UncaughtExceptionHandler previousHandler = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler((thread, failure) -> uiFailure.compareAndSet(null, failure));
        try {
            robot = new Robot();
            robot.setAutoDelay(30);
            for (boolean light : new boolean[]{false, true}) {
                onEdt(() -> {
                    AppSettings.setMasterVolume(0);
                    Theme.setLightMode(light);
                    if (frame != null) frame.dispose();
                    frame = new JFrame("JavaJolt editor keyboard check");
                    frame.setAlwaysOnTop(true);
                    screen = new QuestionScreen(answer -> { submits.incrementAndGet(); submitted.set(answer); },
                            continues::incrementAndGet, () -> {}, power -> {});
                    screen.showQuestion(QUESTION, 1, 12, PLAYER, 1000, 0, 0, 0);
                    frame.setContentPane(screen);
                    frame.setSize(1100, 720);
                    frame.setVisible(true);
                    frame.toFront();
                    frame.validate();
                    editor = find(screen, JavaCodeEditor.class);
                    editor.requestFocusInWindow();
                });
                idle();
                java.awt.Point[] editorPoint = {null};
                onEdt(() -> editorPoint[0] = editor.getLocationOnScreen());
                robot.mouseMove(editorPoint[0].x + 60, editorPoint[0].y + 15);
                robot.mousePress(java.awt.event.InputEvent.BUTTON1_DOWN_MASK);
                robot.mouseRelease(java.awt.event.InputEvent.BUTTON1_DOWN_MASK);
                idle();
                onEdt(() -> check(editor.isFocusOwner(), "Native focus is in the code editor"));
                clipboard.setContents(new StringSelection("    if (score >= 60) {}"), null);
                chord(KeyEvent.VK_CONTROL, KeyEvent.VK_A);
                onEdt(() -> check(editor.getSelectionStart() == 0 && editor.getSelectionEnd() == editor.getDocument().getLength(),
                        "Native Ctrl+A selects the full document"));
                chord(KeyEvent.VK_CONTROL, KeyEvent.VK_V);
                onEdt(() -> {
                    check(text().equals("    if (score >= 60) {}"), "Native paste remains exact: " + text());
                    editor.setCaretPosition(text().indexOf('{') + 1);
                });
                int before = submits.get();
                key(KeyEvent.VK_ENTER);
                onEdt(() -> check(text().equals("    if (score >= 60) {\n        \n    }")
                        && submits.get() == before, "Native Enter expands a block without submitting"));
                key(KeyEvent.VK_OPEN_BRACKET);
                onEdt(() -> check(text().contains("        []\n") && text().charAt(editor.getCaretPosition()) == ']',
                        "Native opening bracket inserts its pair immediately"));
                key(KeyEvent.VK_CLOSE_BRACKET);
                onEdt(() -> check(text().contains("        []\n"), "Native typing pairs and skips square brackets"));
                key(KeyEvent.VK_LEFT);
                key(KeyEvent.VK_BACK_SPACE);
                onEdt(() -> check(text().contains("\n        \n"), "Native Backspace removes the automatic empty pair: " + text()));
                key(KeyEvent.VK_TAB);
                chord(KeyEvent.VK_SHIFT, KeyEvent.VK_TAB);
                onEdt(() -> check(text().contains("\n        \n") && editor.isFocusOwner(), "Native Shift+Tab unindents without leaving editor"));
                chord(KeyEvent.VK_CONTROL, KeyEvent.VK_Z);
                onEdt(() -> check(text().contains("\n            \n"), "Native undo reverses one indentation action"));
                chord(KeyEvent.VK_CONTROL, KeyEvent.VK_Y);
                clipboard.setContents(new StringSelection("System.out.println(\"Pass\");"), null);
                chord(KeyEvent.VK_CONTROL, KeyEvent.VK_V);
                chord(KeyEvent.VK_CONTROL, KeyEvent.VK_SLASH);
                onEdt(() -> check(text().contains("        // System.out.println(\"Pass\");"), "Native Ctrl+/ toggles current line"));
                chord(KeyEvent.VK_CONTROL, KeyEvent.VK_Z);
                chord(KeyEvent.VK_CONTROL, KeyEvent.VK_SHIFT, KeyEvent.VK_Z);
                onEdt(() -> check(text().contains("// System.out"), "Native Ctrl+Shift+Z restores comment toggle"));
                onEdt(() -> {
                    screen.showPowerUpNotice("Shield armed: your next damaging attack deals no damage.");
                    frame.setSize(1000, 700);
                });
                idle();
                chord(KeyEvent.VK_CONTROL, KeyEvent.VK_Z);
                onEdt(() -> check(!text().contains("// System.out"), "Notices/resizing preserve editing history"));
                chord(KeyEvent.VK_CONTROL, KeyEvent.VK_Y);
                String[] source = {null};
                onEdt(() -> source[0] = text());
                chord(KeyEvent.VK_CONTROL, KeyEvent.VK_A);
                chord(KeyEvent.VK_CONTROL, KeyEvent.VK_C);
                chord(KeyEvent.VK_CONTROL, KeyEvent.VK_X);
                onEdt(() -> check(text().isEmpty(), "Native cut preserves ordinary selection behavior"));
                chord(KeyEvent.VK_CONTROL, KeyEvent.VK_V);
                onEdt(() -> check(text().equals(source[0]), "Native copy/cut/paste round trip preserves code"));
                onEdt(() -> editor.setCaretPosition(text().indexOf('{')));
                idle();
                onEdt(() -> {
                    check(editor.getHighlighter().getHighlights().length == 2, "Matching brace highlights coexist with syntax colors");
                    BufferedImage image = new BufferedImage(editor.getWidth(), editor.getHeight(), BufferedImage.TYPE_INT_RGB);
                    Graphics2D graphics = image.createGraphics();
                    editor.printAll(graphics);
                    graphics.dispose();
                    try {
                        var bounds = editor.modelToView2D(editor.getCaretPosition());
                        int x = editor.getVisibleRect().x + editor.getVisibleRect().width - 10;
                        int y = (int) bounds.getY() + 2;
                        check(image.getRGB(x, y) == Theme.CODE_CURRENT_LINE.getRGB(), "Current-line color spans visible editor width");
                    } catch (javax.swing.text.BadLocationException e) { throw new AssertionError(e); }
                    if (captures != null) capture(captures.resolve(light ? "editor-light.png" : "editor-dark.png"));
                });
                chord(KeyEvent.VK_CONTROL, KeyEvent.VK_ENTER);
                onEdt(() -> {
                    check(submits.get() == before + 1 && submitted.get().equals(editor.getText()), "Native Ctrl+Enter submits actual getText exactly once");
                    screen.showAnswerResult(true, "Editor fixture feedback.", PLAYER, 1000, 10, 1, 10);
                    frame.validate();
                    continueButton(screen).requestFocusInWindow();
                });
                idle();
                chord(KeyEvent.VK_CONTROL, KeyEvent.VK_ENTER);
                onEdt(() -> check(continues.get() == (light ? 2 : 1), "Native Ctrl+Enter continues from feedback"));
                onEdt(() -> {
                    screen.showQuestion(QUESTION, 2, 12, PLAYER, 1000, 10, 1, 10);
                    frame.validate();
                    editor = find(screen, JavaCodeEditor.class);
                    editor.requestFocusInWindow();
                });
                idle();
                chord(KeyEvent.VK_CONTROL, KeyEvent.VK_Z);
                onEdt(() -> check(text().equals(QUESTION.getTemplate()), "Next question starts with isolated, unerasable template history"));
            }
            if (uiFailure.get() != null) throw new AssertionError("Uncaught Swing exception during native editing", uiFailure.get());
            System.out.println("ALL NATIVE EDITOR GUI CHECKS PASSED (" + checks + ")");
        } finally {
            if (previous != null) clipboard.setContents(previous, null);
            else clipboard.setContents(new StringSelection(""), null);
            onEdt(() -> {
                if (frame != null) frame.dispose();
                Theme.setLightMode(oldTheme);
                AppSettings.setMasterVolume(oldMaster);
            });
            Thread.setDefaultUncaughtExceptionHandler(previousHandler);
        }
    }

    private static void chord(int... keys) throws Exception {
        onEdt(() -> {
            Component focus = KeyboardFocusManager.getCurrentKeyboardFocusManager().getFocusOwner();
            check(frame.isFocused() && focus != null && SwingUtilities.isDescendingFrom(focus, frame),
                    "Native keys stay in the test window");
        });
        for (int key : keys) robot.keyPress(key);
        for (int index = keys.length - 1; index >= 0; index--) robot.keyRelease(keys[index]);
        idle();
    }
    private static void key(int key) throws Exception { chord(key); }
    private static void idle() throws Exception { robot.waitForIdle(); onEdt(() -> {}); onEdt(() -> {}); }
    private static String text() {
        try { return editor.getDocument().getText(0, editor.getDocument().getLength()); }
        catch (javax.swing.text.BadLocationException e) { throw new AssertionError(e); }
    }
    private static <T> T find(Component root, Class<T> type) {
        if (type.isInstance(root)) return type.cast(root);
        if (root instanceof Container container) for (Component child : container.getComponents()) {
            T found = find(child, type);
            if (found != null) return found;
        }
        return null;
    }
    private static javax.swing.AbstractButton continueButton(Component root) {
        if (root instanceof javax.swing.AbstractButton button && "Continue".equals(button.getText())) return button;
        if (root instanceof Container container) for (Component child : container.getComponents()) {
            var found = continueButton(child);
            if (found != null) return found;
        }
        return null;
    }
    private static void capture(Path file) {
        try {
            BufferedImage image = new BufferedImage(screen.getWidth(), screen.getHeight(), BufferedImage.TYPE_INT_RGB);
            Graphics2D graphics = image.createGraphics(); screen.printAll(graphics); graphics.dispose();
            ImageIO.write(image, "png", file.toFile());
        } catch (java.io.IOException e) { throw new AssertionError(e); }
    }
    private static void onEdt(Runnable action) throws Exception { SwingUtilities.invokeAndWait(action); }
    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
        checks++;
    }
}
