package edu.batstateu.javajolt.ui.swing;

import java.io.BufferedInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.Clip;
import javax.sound.sampled.FloatControl;
import javax.sound.sampled.LineUnavailableException;
import javax.sound.sampled.UnsupportedAudioFileException;

public final class JavaSoundMusicBackend implements MusicBackend {
    private static final String CLASSPATH_ROOT = "/edu/batstateu/javajolt/ui/swing/assets/music/";
    private static final Path SOURCE_ROOT = Path.of(
            "src", "edu", "batstateu", "javajolt", "ui", "swing", "assets", "music");
    private static final List<Path> FALLBACK_ROOTS = List.of(SOURCE_ROOT,
            Path.of("JavaJolt").resolve(SOURCE_ROOT), Path.of("JavaJolt-main").resolve(SOURCE_ROOT));
    private static final double DECIBELS_PER_AMPLITUDE_DECADE = 20.0;

    @Override
    public Playback open(MusicTrack track)
            throws IOException, UnsupportedAudioFileException, LineUnavailableException {
        Clip clip = null;
        try (InputStream input = new BufferedInputStream(openResource(track.getResourcePath()));
                AudioInputStream audio = AudioSystem.getAudioInputStream(input)) {
            clip = AudioSystem.getClip();
            clip.open(audio);
            clip.setFramePosition(0);
            return new ClipPlayback(clip);
        } catch (IOException | UnsupportedAudioFileException | LineUnavailableException | RuntimeException e) {
            if (clip != null) {
                try {
                    clip.close();
                } catch (RuntimeException closeError) {
                    e.addSuppressed(closeError);
                }
            }
            throw e;
        }
    }

    InputStream openResource(String file) throws IOException {
        InputStream packaged = JavaSoundMusicBackend.class.getResourceAsStream(CLASSPATH_ROOT + file);
        if (packaged != null) return packaged;
        for (Path root : FALLBACK_ROOTS) {
            Path path = root.resolve(file);
            if (Files.isRegularFile(path)) return Files.newInputStream(path);
        }
        throw new IOException("music file not found: " + file);
    }

    static float decibelsFor(float amplitude, float minimum, float maximum) {
        return (float) Math.max(minimum, Math.min(maximum,
                DECIBELS_PER_AMPLITUDE_DECADE * Math.log10(amplitude)));
    }

    static final class ClipPlayback implements Playback {
        private final Clip clip;

        ClipPlayback(Clip clip) {
            this.clip = clip;
        }

        @Override
        public boolean setGain(float amplitude) {
            if (!clip.isControlSupported(FloatControl.Type.MASTER_GAIN)) {
                return amplitude == 1.0f;
            }
            FloatControl gain = (FloatControl) clip.getControl(FloatControl.Type.MASTER_GAIN);
            gain.setValue(decibelsFor(amplitude, gain.getMinimum(), gain.getMaximum()));
            return true;
        }

        @Override
        public void loop() {
            // Clip retains its frame position after stop; only a newly opened track starts at zero.
            clip.loop(Clip.LOOP_CONTINUOUSLY);
        }

        @Override
        public void stop() {
            clip.stop();
        }

        @Override
        public void close() {
            clip.close();
        }
    }
}
