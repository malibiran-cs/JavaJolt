package edu.batstateu.javajolt.ui.swing;

import java.io.IOException;
import javax.sound.sampled.LineUnavailableException;
import javax.sound.sampled.UnsupportedAudioFileException;

// The player owns each returned playback; implementations never start during open.
public interface MusicBackend {
    Playback open(MusicTrack track)
            throws IOException, UnsupportedAudioFileException, LineUnavailableException;

    interface Playback extends AutoCloseable {
        // False means this gain cannot be applied safely; the player must stay silent.
        boolean setGain(float amplitude);
        void loop();
        void stop();
        @Override
        void close();
    }
}
