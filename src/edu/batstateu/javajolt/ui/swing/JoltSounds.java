package edu.batstateu.javajolt.ui.swing;

import edu.batstateu.javajolt.enums.JoltMessage;
import java.util.function.Consumer;

public final class JoltSounds {
    private JoltSounds() {
    }

    public static SoundEffect soundFor(JoltMessage before, JoltMessage after) {
        if (after == before) {
            return null;
        }
        return switch (after) {
            case SPARK -> SoundEffect.JOLT_SPARK;
            case JOLT -> SoundEffect.JOLT_JOLT;
            case SURGE -> SoundEffect.JOLT_SURGE;
            case JAVAJOLT -> SoundEffect.JOLT_JAVAJOLT;
            case SHORT_CIRCUIT -> SoundEffect.JOLT_SHORT_CIRCUIT;
            default -> null;
        };
    }

    public static void onAnswerResolved(JoltMessage before, JoltMessage after) {
        onAnswerResolved(before, after, UiSounds::play);
    }

    public static void onAnswerResolved(JoltMessage before, JoltMessage after, Consumer<SoundEffect> play) {
        SoundEffect effect = soundFor(before, after);
        if (effect != null) {
            play.accept(effect);
        }
    }

}
