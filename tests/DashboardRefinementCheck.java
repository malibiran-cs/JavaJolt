package edu.batstateu.javajolt.ui.swing;

import edu.batstateu.javajolt.entity.Player;
import edu.batstateu.javajolt.data.EnemyRoster;
import edu.batstateu.javajolt.data.QuestionBank;
import edu.batstateu.javajolt.data.TutorialContent;
import edu.batstateu.javajolt.enums.Difficulty;
import edu.batstateu.javajolt.exception.SaveFileException;
import edu.batstateu.javajolt.service.AnswerTimerService;
import edu.batstateu.javajolt.service.LessonRunnerService;
import edu.batstateu.javajolt.service.LessonService;
import edu.batstateu.javajolt.service.PowerUpService;
import edu.batstateu.javajolt.service.QuestionService;
import edu.batstateu.javajolt.service.SaveService;
import edu.batstateu.javajolt.service.ScoreService;
import edu.batstateu.javajolt.service.TutorialService;
import edu.batstateu.javajolt.ui.swing.component.CharacterEmotion;
import edu.batstateu.javajolt.ui.swing.component.MascotView;
import edu.batstateu.javajolt.ui.swing.screen.MainMenuScreen;
import edu.batstateu.javajolt.ui.swing.screen.SettingsScreen;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Container;
import java.awt.Cursor;
import java.awt.GridLayout;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.Window;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;
import java.awt.event.WindowEvent;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import javax.imageio.ImageIO;
import javax.swing.AbstractButton;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;

/** Dashboard rendering and interaction checks; all test data is isolated. */
public class DashboardRefinementCheck {
    private static int checks;

    public static void main(String[] args) throws Exception {
        boolean before = args.length == 1 && args[0].equals("--capture-before");
        var theme = AppSettings.getThemeMode();
        boolean motion = AppSettings.isReducedMotionEnabled();
        try {
            captureLayouts(before);
            if (!before) reactionsAndExit();
            System.out.println(before ? "BASELINE DASHBOARD CAPTURES COMPLETE"
                    : "ALL DASHBOARD REFINEMENT CHECKS PASSED (" + checks + ")");
        } finally {
            onEdt(() -> {
                AppSettings.setThemeMode(theme);
                AppSettings.setReducedMotionEnabled(motion);
            });
        }
    }

    private static void captureLayouts(boolean before) throws Exception {
        JFrame[] frame = {null};
        onEdt(() -> frame[0] = new JFrame("Dashboard layout check"));
        try {
            for (var theme : AppSettings.ThemeMode.values()) {
                for (int[] size : new int[][]{{900, 620}, {1100, 720}, {1353, 729}}) {
                    onEdt(() -> {
                        AppSettings.setThemeMode(theme);
                        AppSettings.setReducedMotionEnabled(true);
                        Player player = new Player("Dashboard Test", 1000);
                        MainMenuScreen menu = new MainMenuScreen(player,
                                () -> {}, () -> {}, () -> {}, () -> {}, () -> {}, () -> {}, () -> {});
                        frame[0].setContentPane(menu);
                        frame[0].setSize(size[0], size[1]);
                        frame[0].setVisible(true);
                        frame[0].validate();
                    });
                    onEdt(() -> {
                        MainMenuScreen menu = (MainMenuScreen) frame[0].getContentPane();
                        frame[0].validate();
                        if (!before) checkLayout(menu);
                        saveCapture(menu, (before ? "before-" : "after-")
                                + theme.name().toLowerCase() + "-" + size[0]);
                    });
                }
            }
        } finally {
            onEdt(frame[0]::dispose);
        }
    }

    private static void checkLayout(MainMenuScreen menu) {
        AbstractButton explore = button(menu, "Explore Lessons");
        AbstractButton exit = button(menu, "Exit Game");
        Container grid = exit.getParent();
        check(grid.getLayout() instanceof GridLayout layout && layout.getRows() == 2
                && layout.getColumns() == 3 && grid.getComponentCount() == 6, "Six secondary cells");
        String[] order = {"View Progress", "Save Game", "Achievements", "Tutorial", "Settings", "Exit Game"};
        for (int i = 0; i < order.length; i++) {
            AbstractButton action = (AbstractButton) grid.getComponent(i);
            check(order[i].equals(action.getText()), "Existing action order: " + order[i]);
            check(action.getWidth() == exit.getWidth() && action.getHeight() == exit.getHeight(), "Equal cell sizes");
            var insets = action.getInsets();
            var font = action.getFontMetrics(action.getFont());
            check(font.stringWidth(action.getText()) <= action.getWidth() - insets.left - insets.right,
                    "Unclipped button text: " + action.getText());
            check(font.getHeight() <= action.getHeight() - insets.top - insets.bottom,
                    "Unclipped button height: " + action.getText() + ", height=" + action.getHeight()
                            + ", insets=" + insets + ", fontHeight=" + font.getHeight()
                            + ", view=" + menu.getSize());
            if (i % 3 != 0) {
                Component previous = grid.getComponent(i - 1);
                check(action.getX() - previous.getX() - previous.getWidth() == Theme.GAP_S, "Horizontal gap");
            }
        }
        check(explore.getWidth() == grid.getWidth() && explore.getHeight() > exit.getHeight(), "Prominent full-width primary");
        check(grid.getY() - explore.getY() - explore.getHeight() == Theme.GAP_S, "Primary-to-grid gap");
        Container holder = grid.getParent().getParent();
        Container card = holder.getParent();
        Rectangle bottom = SwingUtilities.convertRectangle(exit.getParent(), exit.getBounds(), card);
        check(card.getHeight() - bottom.y - bottom.height == card.getInsets().bottom, "No ghost bottom row; exact card inset");
        Rectangle primary = SwingUtilities.convertRectangle(explore.getParent(), explore.getBounds(), card);
        check(primary.x == card.getInsets().left && primary.x + primary.width == card.getWidth() - card.getInsets().right,
                "Action group aligns with both card edges");
        Component header = ((BorderLayout) card.getLayout()).getLayoutComponent(BorderLayout.NORTH);
        check(header.getY() + header.getHeight() <= primary.y, "Header and controls never overlap");
    }

    private static void reactionsAndExit() throws Exception {
        Path folder = Files.createTempDirectory("javajolt-dashboard-");
        Path save = folder.resolve("player.properties");
        boolean oldSound = AppSettings.isSoundEnabled();
        boolean oldMusic = AppSettings.isMusicEnabled();
        int oldVolume = AppSettings.getMasterVolume();
        int oldMusicVolume = AppSettings.getMusicVolume();
        MainWindow[] window = {null};
        try {
            // Check every existing view callback without writing a player save.
            onEdt(() -> {
                int[] calls = new int[7];
                MainMenuScreen menu = new MainMenuScreen(new Player("Callbacks", 0),
                        () -> calls[0]++, () -> calls[1]++, () -> calls[2]++, () -> calls[3]++,
                        () -> calls[4]++, () -> calls[5]++, () -> calls[6]++);
                for (String label : new String[]{"Explore Lessons", "Save Game", "View Progress",
                        "Achievements", "Tutorial", "Settings", "Exit Game"}) button(menu, label).doClick(0);
                for (int count : calls) check(count == 1, "Existing callback fires exactly once");
            });
            for (String exitChoice : new String[]{"No", "Yes"}) {
                try (var rig = new MusicIntegrationCheck.Rig()) {
                    Player player = new Player("Reaction Test", 1000);
                    player.setTutorialCompleted(true);
                    int[] saveCalls = {0};
                    SaveService saves = new SaveService(save) {
                        @Override
                        public void save(Player owner, Difficulty difficulty) throws SaveFileException {
                            saveCalls[0]++;
                            super.save(owner, difficulty);
                        }
                    };
                    saves.save(player, Difficulty.BEGINNER);
                    byte[] originalSave = Files.readAllBytes(save);
                    onEdt(() -> {
                        AppSettings.setMusicEnabled(true);
                        AppSettings.setMasterVolume(100);
                        AppSettings.setMusicVolume(100);
                        AppSettings.setSoundEnabled(false);
                        AppSettings.setReducedMotionEnabled(false);
                        QuestionService questions = new QuestionService(new QuestionBank());
                        LessonService lessons = new LessonService();
                        ScoreService scores = new ScoreService();
                        LessonRunnerService runner = new LessonRunnerService(questions, lessons,
                                new EnemyRoster(), scores, null);
                        PowerUpService powers = new PowerUpService();
                        AnswerTimerService timer = new AnswerTimerService();
                        TutorialService tutorial = new TutorialService(
                                new TutorialContent(runner, scores, timer, powers), runner, timer, powers);
                        window[0] = new MainWindow(player, questions, runner, Difficulty.BEGINNER,
                                powers, timer, saves, new TutorialCoordinator(tutorial), rig.player, lessons);
                        window[0].showScreen(ScreenId.MAIN_MENU);
                        window[0].setVisible(true);
                    });
                    rig.idle();
                    var title = rig.backend.last();
                    MascotView[] portrait = {null};
                    CompletableFuture<Void> repeated = new CompletableFuture<>();
                    onEdt(() -> {
                        portrait[0] = mascot(window[0]);
                        check(portrait[0].isFocusable() && portrait[0].getCursor().getType() == Cursor.HAND_CURSOR,
                                "Dashboard mascot is focusable with hand cursor");
                        check(portrait[0].getAccessibleContext().getAccessibleName().contains("Jolty")
                                && portrait[0].getToolTipText().contains("Space"), "Accessible reaction name and instructions");
                        clickMascot(portrait[0], MouseEvent.BUTTON3);
                        check(portrait[0].getEmotion() == CharacterEmotion.IDLE, "Right click has no reaction");
                        clickMascot(portrait[0], MouseEvent.BUTTON1);
                        check(portrait[0].getEmotion() == CharacterEmotion.CORRECT, "Left click shows happy sprite");
                        schedule(900, () -> {
                            clickMascot(portrait[0], MouseEvent.BUTTON1);
                            schedule(950, () -> {
                                check(portrait[0].getEmotion() == CharacterEmotion.CORRECT,
                                        "Repeated click restarts one reaction interval");
                                repeated.complete(null);
                            }, repeated);
                        }, repeated);
                    });
                    repeated.get(6, TimeUnit.SECONDS);
                    await(() -> portrait[0].getEmotion() == CharacterEmotion.IDLE);
                    CompletableFuture<Void> restarted = new CompletableFuture<>();
                    onEdt(() -> {
                        keyboard(portrait[0], KeyEvent.VK_SPACE);
                        check(portrait[0].getEmotion() == CharacterEmotion.CORRECT, "Space activates reaction");
                        schedule(900, () -> hideAndReact(window[0], portrait[0], restarted), restarted);
                    });
                    restarted.get(6, TimeUnit.SECONDS);
                    await(() -> portrait[0].getEmotion() == CharacterEmotion.IDLE);
                    check(player.getXp() == 1000 && player.getScore() == 0
                            && java.util.Arrays.equals(originalSave, Files.readAllBytes(save)), "Reaction never changes progress/save");
                    rig.idle();
                    check(rig.backend.last() == title && title.starts == 1, "Clicks, settings and reduced motion preserve Title music");
                    SwingUtilities.invokeLater(() -> window[0].dispatchEvent(new WindowEvent(window[0], WindowEvent.WINDOW_CLOSING)));
                    await(() -> exitDialog() != null);
                    onEdt(() -> button(exitDialog(), "Cancel").doClick(0));
                    rig.idle();
                    check(window[0].isDisplayable() && title.running && title.starts == 1, "Exit cancel preserves window and music");
                    onEdt(() -> clickMascot(portrait[0], MouseEvent.BUTTON1));
                    SwingUtilities.invokeLater(() -> button(window[0], "Exit Game").doClick(0));
                    await(() -> exitDialog() != null);
                    onEdt(() -> button(exitDialog(), exitChoice).doClick(0));
                    await(() -> !window[0].isDisplayable());
                    onEdt(() -> check(portrait[0].getEmotion() == CharacterEmotion.IDLE, "Disposal resets pending reaction"));
                    check(exitChoice.equals("Yes") || java.util.Arrays.equals(originalSave, Files.readAllBytes(save)), "Exit without save keeps file unchanged");
                    check(saveCalls[0] == (exitChoice.equals("Yes") ? 2 : 1), "Existing save/no-save exit routes retained");
                }
            }
        } finally {
            onEdt(() -> {
                if (window[0] != null) window[0].dispose();
                AppSettings.setSoundEnabled(oldSound);
                AppSettings.setMusicEnabled(oldMusic);
                AppSettings.setMasterVolume(oldVolume);
                AppSettings.setMusicVolume(oldMusicVolume);
            });
            Files.deleteIfExists(save);
            Files.deleteIfExists(folder);
        }
    }

    private static void hideAndReact(MainWindow window, MascotView portrait,
            CompletableFuture<Void> done) {
        window.showScreen(ScreenId.SETTINGS);
        check(portrait.getEmotion() == CharacterEmotion.IDLE, "CardLayout hide resets reaction");
        clickMascot(portrait, MouseEvent.BUTTON1);
        keyboard(portrait, KeyEvent.VK_ENTER);
        check(portrait.getEmotion() == CharacterEmotion.IDLE, "Hidden mouse/keyboard callbacks ignored");
        MascotView settingsMascot = settingsMascot(window);
        // Other portraits retain their existing behavior and no dashboard action binding.
        check(settingsMascot != null && settingsMascot != portrait
                && settingsMascot.getActionMap().get("jolty-happy") == null,
                "Settings mascot has no dashboard reaction binding");
        window.showScreen(ScreenId.MAIN_MENU);
        check(portrait.getEmotion() == CharacterEmotion.IDLE, "Re-enter dashboard idle");
        AppSettings.setReducedMotionEnabled(true);
        keyboard(portrait, KeyEvent.VK_ENTER);
        check(portrait.getEmotion() == CharacterEmotion.CORRECT, "Reduced motion retains happy sprite; Enter works");
        BufferedImage still = paintPortrait(portrait);
        schedule(250, () -> check(equalPixels(still, paintPortrait(portrait)),
                "Reduced-motion sprite stays static without glow/float"), done);
        schedule(1200, () -> {
            check(portrait.getEmotion() == CharacterEmotion.CORRECT,
                    "Leaving and restarting cancels the old reaction deadline");
            done.complete(null);
        }, done);
    }

    private static void clickMascot(MascotView view, int button) {
        view.dispatchEvent(new MouseEvent(view, MouseEvent.MOUSE_CLICKED, System.currentTimeMillis(),
                0, view.getWidth() / 2, view.getHeight() / 2, 1, false, button));
    }

    private static void keyboard(MascotView view, int key) {
        Object binding = view.getInputMap(JComponent.WHEN_FOCUSED).get(KeyStroke.getKeyStroke(key, 0));
        check(binding != null && view.getActionMap().get(binding) != null, "Reaction key binding installed");
        view.getActionMap().get(binding).actionPerformed(new ActionEvent(view, ActionEvent.ACTION_PERFORMED, "test"));
    }

    private static BufferedImage paintPortrait(MascotView view) {
        BufferedImage image = new BufferedImage(view.getWidth(), view.getHeight(), BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics = image.createGraphics();
        view.printAll(graphics);
        graphics.dispose();
        return image;
    }

    private static boolean equalPixels(BufferedImage first, BufferedImage second) {
        return java.util.Arrays.equals(first.getRGB(0, 0, first.getWidth(), first.getHeight(), null, 0, first.getWidth()),
                second.getRGB(0, 0, second.getWidth(), second.getHeight(), null, 0, second.getWidth()));
    }

    private static JDialog exitDialog() {
        for (Window window : Window.getWindows()) if (window instanceof JDialog dialog
                && dialog.isShowing() && "Exit JavaJolt".equals(dialog.getTitle())) return dialog;
        return null;
    }

    private static MascotView settingsMascot(Component component) {
        if (component instanceof SettingsScreen) return mascot(component);
        if (component instanceof Container parent) for (Component child : parent.getComponents()) {
            MascotView found = settingsMascot(child);
            if (found != null) return found;
        }
        return null;
    }

    private static void schedule(int millis, Runnable action, CompletableFuture<Void> done) {
        Timer timer = new Timer(millis, event -> {
            try {
                action.run();
            } catch (RuntimeException | AssertionError error) {
                done.completeExceptionally(error);
            }
        });
        timer.setRepeats(false);
        timer.start();
    }

    private static void await(BooleanSupplier condition) throws Exception {
        long end = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
        boolean[] ready = {false};
        while (System.nanoTime() < end) {
            onEdt(() -> ready[0] = condition.getAsBoolean());
            if (ready[0]) return;
            Thread.sleep(20);
        }
        throw new AssertionError("Timed out waiting for dashboard event");
    }

    private static void saveCapture(Component component, String name) {
        String destination = System.getProperty("javajolt.dashboardCapture");
        if (destination == null) return;
        try {
            Path folder = Path.of(destination);
            Files.createDirectories(folder);
            BufferedImage image = new BufferedImage(component.getWidth(), component.getHeight(),
                    BufferedImage.TYPE_INT_RGB);
            Graphics2D graphics = image.createGraphics();
            component.printAll(graphics);
            graphics.dispose();
            ImageIO.write(image, "png", folder.resolve(name + ".png").toFile());
        } catch (java.io.IOException e) {
            throw new AssertionError(e);
        }
    }

    private static AbstractButton button(Component component, String text) {
        if (component instanceof AbstractButton button && text.equals(button.getText())) return button;
        if (component instanceof Container parent) for (Component child : parent.getComponents()) {
            AbstractButton found = button(child, text);
            if (found != null) return found;
        }
        return null;
    }

    private static MascotView mascot(Component component) {
        if (!component.isShowing()) return null;
        if (component instanceof MascotView mascot) return mascot;
        if (component instanceof Container parent) for (Component child : parent.getComponents()) {
            MascotView found = mascot(child);
            if (found != null) return found;
        }
        return null;
    }

    private static void onEdt(Runnable action) throws Exception {
        SwingUtilities.invokeAndWait(action);
    }

    private static void check(boolean ok, String message) {
        if (!ok) throw new AssertionError(message);
        checks++;
    }
}
