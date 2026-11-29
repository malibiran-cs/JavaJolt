package edu.batstateu.javajolt.ui.swing;

import edu.batstateu.javajolt.enums.Topic;

public enum MusicTrack {
    // VOLUME TUNING: retain the owner's original loudness for every track.
    TITLE("title.wav", 1.0f),
    TEXTBOOK("textbook.wav", 1.0f),
    VARIABLES("variables.wav", 1.0f),
    OPERATORS("operators.wav", 1.0f),
    DECISIONS("decisions.wav", 1.0f),
    LOOPS("loops.wav", 1.0f),
    ARRAYS("arrays.wav", 1.0f),
    EXCEPTION_HANDLING("exception_handling.wav", 1.0f),
    OOP("oop.wav", 1.0f);

    private final String resourcePath;
    private final float volume;

    MusicTrack(String resourcePath, float volume) {
        this.resourcePath = resourcePath;
        this.volume = volume;
    }

    public String getResourcePath() {
        return resourcePath;
    }

    public float getVolume() {
        return volume;
    }

    public static MusicTrack forTopic(Topic topic) {
        return switch (topic) {
            case VARIABLES -> VARIABLES;
            case OPERATORS -> OPERATORS;
            case DECISIONS -> DECISIONS;
            case LOOPS -> LOOPS;
            case ARRAYS -> ARRAYS;
            case EXCEPTION_HANDLING -> EXCEPTION_HANDLING;
            case OOP -> OOP;
        };
    }
}
