
package edu.batstateu.javajolt.ui.swing;

import java.util.prefs.Preferences;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Stores JavaJolt application preferences separately
 * from player progress and saved games.
 */
public final class AppSettings {

    public static void applyAudioSettings() {
    UiSounds.configureAudio(
            getMasterVolume(),
            isSoundEnabled(),
            isButtonSoundEnabled(),
            isAnswerSoundEnabled(),
            isCountdownSoundEnabled()
    );
    for (Runnable listener : AUDIO_LISTENERS) listener.run();
}

    public enum ThemeMode {
        DARK, LIGHT
    }

    private static final Preferences PREFS =
            Preferences.userNodeForPackage(AppSettings.class);

    private static final CopyOnWriteArrayList<Runnable> AUDIO_LISTENERS = new CopyOnWriteArrayList<>();

    public static void addAudioListener(Runnable listener) {
        AUDIO_LISTENERS.add(listener);
    }

    public static void removeAudioListener(Runnable listener) {
        AUDIO_LISTENERS.remove(listener);
    }

    private AppSettings() {
    }

    // APPEARANCE

    public static ThemeMode getThemeMode() {
        String stored = PREFS.get("theme", "DARK");

        return "LIGHT".equalsIgnoreCase(stored)
                ? ThemeMode.LIGHT : ThemeMode.DARK;
    }

    public static void setThemeMode(ThemeMode mode) {
        if (mode == null) {
            throw new IllegalArgumentException(
                    "Theme cannot be null"
            );
        }

        PREFS.put("theme", mode.name());
        applyThemeSettings();
    }

    // MASTER AUDIO

    public static int getMasterVolume() {
        return clamp(
                PREFS.getInt("masterVolume", 100)
        );
    }

    public static void setMasterVolume(int percent) {
        PREFS.putInt(
                "masterVolume", clamp(percent)
        );
        applyAudioSettings();
    }

    public static boolean isSoundEnabled() {
        return PREFS.getBoolean("soundEnabled", true);
    }

    public static void setSoundEnabled(boolean enabled) {
        PREFS.putBoolean("soundEnabled", enabled);
        applyAudioSettings();
    }

    // MUSIC (independent from the sound-effects category)

    public static boolean isMusicEnabled() {
        return PREFS.getBoolean("musicEnabled", true);
    }

    public static void setMusicEnabled(boolean enabled) {
        PREFS.putBoolean("musicEnabled", enabled);
        applyAudioSettings();
    }

    public static int getMusicVolume() {
        return clamp(PREFS.getInt("musicVolume", 100));
    }

    public static void setMusicVolume(int percent) {
        PREFS.putInt("musicVolume", clamp(percent));
        applyAudioSettings();
    }

    // INDIVIDUAL AUDIO OPTIONS

    public static boolean isButtonSoundEnabled() {
        return PREFS.getBoolean("buttonSound", true);
    }

    public static void setButtonSoundEnabled(boolean enabled) {
        PREFS.putBoolean("buttonSound", enabled);
        applyAudioSettings();
    }

    public static boolean isAnswerSoundEnabled() {
        return PREFS.getBoolean("answerSound", true);
    }

    public static void setAnswerSoundEnabled(boolean enabled) {
        PREFS.putBoolean("answerSound", enabled);
        applyAudioSettings();
    }

    public static boolean isCountdownSoundEnabled() {
        return PREFS.getBoolean("countdownSound", true);
    }

    public static void setCountdownSoundEnabled(
            boolean enabled) {
        PREFS.putBoolean("countdownSound", enabled);
        applyAudioSettings();
    }

    // ACCESSIBILITY

    public static boolean isReducedMotionEnabled() {
        return PREFS.getBoolean("reducedMotion", false);
    }

    public static void setReducedMotionEnabled(
            boolean enabled) {
        PREFS.putBoolean("reducedMotion", enabled);
    }

    // RESET SETTINGS

    public static void resetDefaults() {
        setThemeMode(ThemeMode.DARK);
        // Commit the whole audio reset before notifying the window.
        PREFS.putInt("masterVolume", 100);
        PREFS.putBoolean("musicEnabled", true);
        PREFS.putInt("musicVolume", 100);
        PREFS.putBoolean("soundEnabled", true);
        PREFS.putBoolean("buttonSound", true);
        PREFS.putBoolean("answerSound", true);
        PREFS.putBoolean("countdownSound", true);
        setReducedMotionEnabled(false);
        applyAudioSettings();
        applyThemeSettings();
    }

    public static void applyThemeSettings() {
    Theme.setLightMode(
            getThemeMode() == ThemeMode.LIGHT
    );
}

    private static int clamp(int value) {
        return Math.max(0, Math.min(100, value));
    }
}
