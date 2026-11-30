import edu.batstateu.javajolt.GameApplication;
import edu.batstateu.javajolt.data.EnemyRoster;
import edu.batstateu.javajolt.data.QuestionBank;
import edu.batstateu.javajolt.entity.Player;
import edu.batstateu.javajolt.enums.Difficulty;
import edu.batstateu.javajolt.service.AnswerTimerService;
import edu.batstateu.javajolt.service.LessonRunnerService;
import edu.batstateu.javajolt.service.LessonService;
import edu.batstateu.javajolt.service.PowerUpService;
import edu.batstateu.javajolt.service.QuestionService;
import edu.batstateu.javajolt.service.SaveService;
import edu.batstateu.javajolt.service.ScoreService;
import edu.batstateu.javajolt.ui.swing.AppSettings;
import edu.batstateu.javajolt.ui.swing.MainWindow;
import edu.batstateu.javajolt.ui.swing.ScreenId;
import edu.batstateu.javajolt.ui.swing.UiAssets;
import java.awt.Image;
import java.awt.Rectangle;
import java.awt.Robot;
import java.awt.Taskbar;
import java.awt.Toolkit;
import java.awt.Window;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.PrintStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import javax.imageio.ImageIO;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.SwingUtilities;

/** Native window checks and independent child VMs for optional-resource failure paths. */
public class ApplicationIconCheck {
    private static final int[] SIZES = {16, 24, 32, 48, 64, 128, 256};
    private static int checks;

    public static void main(String[] args) throws Exception {
        boolean child = args.length > 0 && args[0].equals("--child");
        if (child) {
            window(Integer.parseInt(args[1]), args[2].equals("entrypoint"), null);
            System.out.println("ICON CHILD CHECK PASSED (" + checks + ")");
            return;
        }
        assets();
        Path capture = args.length > 0 ? Path.of(args[0]) : null;
        if (capture != null) Files.createDirectories(capture);
        window(7, false, capture);
        resourceRoutes();
        System.out.println("ALL APPLICATION ICON CHECKS PASSED (" + checks + ")");
    }

    private static void assets() throws Exception {
        for (int size : SIZES) {
            BufferedImage image = UiAssets.image("icons/javajolt_" + size);
            check(image.getWidth() == size && image.getHeight() == size, "Actual icon dimensions: " + size);
            check(image.getColorModel().hasAlpha() && image.getRGB(0, 0) == 0, "Transparent icon corner: " + size);
            check(image == UiAssets.image("icons/javajolt_" + size), "Icon uses existing cache: " + size);
        }
        byte[] ico = Files.readAllBytes(Path.of("art-source/icons/javajolt.ico"));
        var header = java.nio.ByteBuffer.wrap(ico).order(java.nio.ByteOrder.LITTLE_ENDIAN);
        check(header.getShort() == 0 && header.getShort() == 1 && header.getShort() == 7, "Valid seven-image ICO header");
        for (int size : SIZES) {
            check(Byte.toUnsignedInt(header.get()) == size % 256 && Byte.toUnsignedInt(header.get()) == size % 256,
                    "ICO directory size: " + size);
            header.getShort();
            check(header.getShort() == 1 && header.getShort() == 32, "ICO planes and RGBA depth");
            int length = header.getInt();
            int offset = header.getInt();
            BufferedImage png = UiAssets.image("icons/javajolt_" + size);
            if (size == 256) {
                byte[] expected = Files.readAllBytes(Path.of("src/edu/batstateu/javajolt/ui/swing/assets/icons/javajolt_256.png"));
                check(java.util.Arrays.equals(expected, java.util.Arrays.copyOfRange(ico, offset, offset + length)),
                        "ICO large PNG frame preserves runtime PNG exactly");
                continue;
            }
            var bitmap = java.nio.ByteBuffer.wrap(ico).order(java.nio.ByteOrder.LITTLE_ENDIAN);
            check(bitmap.getInt(offset) == 40 && bitmap.getInt(offset + 4) == size && bitmap.getInt(offset + 8) == size * 2,
                    "ICO contains a correctly sized DIB: " + size);
            boolean identical = true;
            int maskStride = ((size + 31) / 32) * 4;
            for (int y = 0; y < size; y++) for (int x = 0; x < size; x++) {
                int pixel = offset + 40 + ((size - 1 - y) * size + x) * 4;
                int argb = (ico[pixel + 3] & 255) << 24 | (ico[pixel + 2] & 255) << 16
                        | (ico[pixel + 1] & 255) << 8 | (ico[pixel] & 255);
                int mask = offset + 40 + size * size * 4 + (size - 1 - y) * maskStride + x / 8;
                boolean transparent = (ico[mask] & (1 << (7 - x % 8))) != 0;
                if (argb != png.getRGB(x, y) || transparent != ((argb >>> 24) == 0)) identical = false;
            }
            check(identical && offset + length <= ico.length, "ICO pixels/masks preserve runtime PNG exactly: " + size);
        }
    }

    private static void window(int expected, boolean entrypoint, Path capture) throws Exception {
        MainWindow[] window = {null};
        PrintStream originalError = System.err;
        ByteArrayOutputStream warnings = new ByteArrayOutputStream();
        Path saves = Files.createTempDirectory("javajolt-icon-save-");
        try {
            System.setErr(new PrintStream(warnings));
            onEdt(() -> AppSettings.setMasterVolume(0));
            if (entrypoint) {
                GameApplication.main(new String[0]);
                onEdt(() -> {
                    for (Window candidate : Window.getWindows()) if (candidate instanceof MainWindow main) window[0] = main;
                });
            } else {
                onEdt(() -> {
                    Player player = new Player("Icon Check", 1000);
                    player.setTutorialCompleted(true);
                    QuestionService questions = new QuestionService(new QuestionBank());
                    LessonRunnerService runner = new LessonRunnerService(questions, new LessonService(), new EnemyRoster(), new ScoreService(), null);
                    window[0] = new MainWindow(player, questions, runner, Difficulty.BEGINNER,
                            new PowerUpService(), new AnswerTimerService(), new SaveService(saves.resolve("player.properties")));
                });
            }
            System.setErr(originalError);
            check(window[0] != null, "Window initialized");
            onEdt(() -> {
                MainWindow main = window[0];
                check(main.getIconImages().size() == expected, "Valid variants installed before visibility");
                List<Image> icons = main.getIconImages();
                if (expected == 7) for (int index = 0; index < SIZES.length; index++) {
                    check(icons.get(index) == UiAssets.image("icons/javajolt_" + SIZES[index]), "Raw cached image used without UI-kit scaling");
                }
                for (AppSettings.ThemeMode theme : AppSettings.ThemeMode.values()) {
                    AppSettings.setThemeMode(theme);
                    check(main.getIconImages().equals(icons), "Theme does not reload/recolor icons");
                }
                main.showScreen(ScreenId.TITLE);
                main.setBounds(40, 20, 1000, 660);
                main.setAlwaysOnTop(true);
                main.setVisible(true);
                main.validate();
                main.showScreen(ScreenId.MAIN_MENU);
                main.showScreen(ScreenId.TITLE);
                check(main.getIconImages().equals(icons), "Navigation preserves icons");
            });
            if (capture != null) {
                Thread.sleep(500);
                Robot robot = new Robot();
                robot.setAutoDelay(60);
                robot.waitForIdle();
                Rectangle[] bounds = {null};
                onEdt(() -> bounds[0] = window[0].getBounds());
                robot.mouseMove(bounds[0].x + 200, bounds[0].y + 15);
                robot.mousePress(java.awt.event.InputEvent.BUTTON1_DOWN_MASK);
                robot.mouseRelease(java.awt.event.InputEvent.BUTTON1_DOWN_MASK);
                robot.waitForIdle();
                ImageIO.write(robot.createScreenCapture(bounds[0]), "png", capture.resolve("running-window.png").toFile());
                var desktop = Toolkit.getDefaultToolkit().getScreenSize();
                var insets = Toolkit.getDefaultToolkit().getScreenInsets(window[0].getGraphicsConfiguration());
                if (insets.bottom > 0) ImageIO.write(robot.createScreenCapture(new Rectangle(0, desktop.height - insets.bottom,
                        desktop.width, insets.bottom)), "png", capture.resolve("taskbar.png").toFile());
                System.out.println("Desktop scale=" + window[0].getGraphicsConfiguration().getDefaultTransform());
                System.out.println("Taskbar API supported=" + Taskbar.isTaskbarSupported());
                if (Taskbar.isTaskbarSupported()) System.out.println("Taskbar ICON_IMAGE supported="
                        + Taskbar.getTaskbar().isSupported(Taskbar.Feature.ICON_IMAGE));
                boolean[] focused = {false};
                onEdt(() -> focused[0] = window[0].isFocused());
                if (focused[0]) {
                    // Inspect the OS switcher locally; do not save other applications into repository evidence.
                    try {
                        robot.keyPress(java.awt.event.KeyEvent.VK_ALT);
                        robot.keyPress(java.awt.event.KeyEvent.VK_TAB);
                        robot.keyRelease(java.awt.event.KeyEvent.VK_TAB);
                        robot.delay(200);
                        robot.keyPress(java.awt.event.KeyEvent.VK_SHIFT);
                        robot.keyPress(java.awt.event.KeyEvent.VK_TAB);
                        robot.keyRelease(java.awt.event.KeyEvent.VK_TAB);
                        robot.keyRelease(java.awt.event.KeyEvent.VK_SHIFT);
                        robot.delay(300);
                        Path switcher = Path.of(System.getProperty("java.io.tmpdir"), "javajolt-icon-alt-tab.png");
                        ImageIO.write(robot.createScreenCapture(new Rectangle(desktop)), "png", switcher.toFile());
                        System.out.println("Local Alt+Tab inspection capture=" + switcher);
                    } finally {
                        robot.keyRelease(java.awt.event.KeyEvent.VK_SHIFT);
                        robot.keyRelease(java.awt.event.KeyEvent.VK_ALT);
                    }
                }
            }
            onEdt(() -> window[0].setExtendedState(MainWindow.ICONIFIED));
            Thread.sleep(150);
            onEdt(() -> {
                window[0].setExtendedState(MainWindow.NORMAL);
                check(window[0].getIconImages().size() == expected, "Minimize/restore retains variants");
                JDialog dialog = new JDialog(window[0], "Owned JavaJolt dialog");
                check(dialog.getOwner() == window[0], "Owned dialogs inherit the application owner");
                dialog.add(new JLabel("Icon inheritance check"));
                dialog.setSize(360, 160);
                dialog.setLocationRelativeTo(window[0]);
                dialog.setVisible(true);
                dialog.dispose();
            });
            long iconWarnings = warnings.toString().lines().filter(line -> line.startsWith("Optional application icon ")).count();
            check(iconWarnings == 7 - expected, "Each invalid/missing optional icon is reported");
            boolean strict = false;
            try { UiAssets.image("icons/deliberately_missing_required_asset"); }
            catch (IllegalStateException expectedFailure) { strict = true; }
            check(strict, "Essential asset-loader failures remain strict");
        } finally {
            System.setErr(originalError);
            onEdt(() -> { for (Window candidate : Window.getWindows()) candidate.dispose(); });
        }
    }

    private static void resourceRoutes() throws Exception {
        Path source = Path.of("src/edu/batstateu/javajolt/ui/swing/assets").toAbsolutePath();
        Path test = Files.createTempDirectory("javajolt-icon-resources-");
        Path base = test.resolve("base");
        Path assets = base.resolve("edu/batstateu/javajolt/ui/swing/assets");
        try (var paths = Files.walk(source)) {
            for (Path file : paths.filter(Files::isRegularFile).toList()) {
                Path relative = source.relativize(file);
                if (relative.startsWith("music") || relative.startsWith("icons")) continue;
                Path target = assets.resolve(relative);
                Files.createDirectories(target.getParent());
                Files.copy(file, target);
            }
        }
        String classes = Path.of(System.getProperty("java.class.path").split(java.util.regex.Pattern.quote(File.pathSeparator))[0])
                .toAbsolutePath().toString();
        for (String mode : new String[]{"missing", "partial", "override", "packaged"}) {
            Path directory = test.resolve(mode);
            Files.createDirectories(directory);
            Path resources = directory.resolve("resources");
            Path iconRoot = mode.equals("override") ? directory.resolve("override")
                    : resources.resolve("edu/batstateu/javajolt/ui/swing/assets");
            Files.createDirectories(iconRoot.resolve("icons"));
            if (mode.equals("partial")) {
                Files.copy(source.resolve("icons/javajolt_16.png"), iconRoot.resolve("icons/javajolt_16.png"));
                Files.writeString(iconRoot.resolve("icons/javajolt_24.png"), "not a PNG");
                Files.copy(source.resolve("icons/javajolt_16.png"), iconRoot.resolve("icons/javajolt_32.png"));
            } else if (!mode.equals("missing")) {
                for (int size : SIZES) Files.copy(source.resolve("icons/javajolt_" + size + ".png"), iconRoot.resolve("icons/javajolt_" + size + ".png"));
            }
            List<String> command = new ArrayList<>();
            command.add(Path.of(System.getProperty("java.home"), "bin", "java").toString());
            command.add("-Djava.util.prefs.PreferencesFactory=IsolatedPreferencesFactory");
            if (mode.equals("override")) command.add("-Djavajolt.assets=" + iconRoot);
            command.addAll(List.of("-cp", classes + File.pathSeparator + base + File.pathSeparator + resources,
                    "ApplicationIconCheck", "--child", mode.equals("missing") ? "0" : mode.equals("partial") ? "1" : "7",
                    mode.equals("packaged") ? "entrypoint" : "fixture"));
            Process child = new ProcessBuilder(command).directory(directory.toFile()).redirectErrorStream(true).start();
            if (!child.waitFor(45, TimeUnit.SECONDS)) { child.destroyForcibly(); throw new AssertionError("Icon child timed out: " + mode); }
            String output = new String(child.getInputStream().readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
            check(child.exitValue() == 0 && output.contains("ICON CHILD CHECK PASSED"), "Resource route " + mode + ": " + output);
            System.out.println("PASS icon resource route: " + mode);
        }
    }

    private static void onEdt(Runnable action) throws Exception { SwingUtilities.invokeAndWait(action); }
    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
        checks++;
    }
}
