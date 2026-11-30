package edu.batstateu.javajolt.ui.swing;

import edu.batstateu.javajolt.enums.Topic;

public final class MusicRouting {
    private MusicRouting() {
    }

    public static MusicTrack resolve(ScreenId screen, boolean tutorial, Topic topic) {
        return switch (screen) {
            case QUESTION -> tutorial ? MusicTrack.TITLE
                    : topic == null ? null : MusicTrack.forTopic(topic);
            case TEXTBOOK -> MusicTrack.TEXTBOOK;
            case TITLE, WELCOME, TUTORIAL_CHOICE, MAIN_MENU, TOPIC_SELECTION,
                    ACHIEVEMENTS, SETTINGS, RESULTS -> MusicTrack.TITLE;
        };
    }
}
