package edu.batstateu.javajolt.ui.swing;

import edu.batstateu.javajolt.enums.JoltMessage;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.Clip;
import javax.sound.sampled.Control;
import javax.sound.sampled.DataLine;
import javax.sound.sampled.FloatControl;
import javax.sound.sampled.Line;
import javax.sound.sampled.LineEvent;
import javax.sound.sampled.LineListener;
import javax.swing.SwingUtilities;

/** Fake devices and a controllable clock; --probe-audio also waits for the actual WAV to end. */
public class JingleDuckingCheck {
    private static int checks;

    public static void main(String[] args) throws Exception {
        check(SoundEffect.JOLT_JAVAJOLT.getVolume() == 1.5f, "Jingle base gain is 1.5");
        musicFades();
        playbackEvents();
        if (args.length == 1 && args[0].equals("--probe-audio")) nativePlayback();
        System.out.println("ALL JINGLE DUCKING CHECKS PASSED (" + checks + ")");
    }

    private static void musicFades() throws Exception {
        AtomicLong clock = new AtomicLong();
        try (var rig = new MusicIntegrationCheck.Rig()) {
            MusicDucking ducking = new MusicDucking(rig.player::setDuckingGain, clock::get);
            try {
                rig.player.configure(true, 80, 50);
                rig.player.request(MusicTrack.OOP);
                rig.idle();
                var quiz = rig.backend.last();
                quiz.position = 1234;
                onEdt(() -> ducking.setJinglePlaying(true));
                advance(clock, ducking, 60);
                rig.idle();
                near(quiz.gain, 0.29f, "Fade down has intermediate gain");
                // A duplicate START must not restart or extend the fade.
                onEdt(() -> ducking.setJinglePlaying(true));
                advance(clock, ducking, 60);
                rig.idle();
                near(quiz.gain, 0.18f, "Music reaches 45% of chosen master/music gain");
                check(quiz.starts == 1 && quiz.position == 1234, "Ducking preserves track position");
                rig.player.configure(true, 60, 40);
                rig.idle();
                near(quiz.gain, 0.108f, "Settings changes apply underneath ducking");
                rig.player.request(MusicTrack.TITLE);
                rig.idle();
                var results = rig.backend.last();
                near(results.gain, 0.108f, "Results track stays ducked during the jingle");
                check(quiz.closes == 1 && results.starts == 1, "Scene change uses one music line");
                onEdt(() -> ducking.setJinglePlaying(false));
                advance(clock, ducking, 175);
                rig.idle();
                near(results.gain, 0.174f, "Fade back has intermediate gain");
                advance(clock, ducking, 175);
                rig.idle();
                near(results.gain, 0.24f, "Restores latest chosen settings");
                check(results.starts == 1, "Restoration does not restart music");

                onEdt(() -> ducking.setJinglePlaying(true));
                advance(clock, ducking, 60);
                rig.idle();
                float interruptedGain = results.gain;
                onEdt(() -> ducking.setJinglePlaying(false));
                rig.idle();
                near(results.gain, interruptedGain, "An interrupted fade has no sudden gain jump");
                rig.player.configure(false, 60, 40);
                advance(clock, ducking, 350);
                rig.idle();
                check(!results.running, "Restoration respects Music off");
                rig.player.configure(true, 0, 40);
                rig.idle();
                check(!results.running, "Restoration respects master zero");
                rig.player.configure(true, 60, 0);
                rig.idle();
                check(!results.running, "Restoration respects music zero");
                rig.player.configure(true, 60, 40);
                rig.idle();
                near(results.gain, 0.24f, "Unmuting restores chosen volume");
                onEdt(() -> ducking.setJinglePlaying(true));
                advance(clock, ducking, 120);
                onEdt(ducking::close);
                rig.idle();
                near(results.gain, 0.24f, "Disposal removes transient ducking");
                onEdt(() -> ducking.setJinglePlaying(true));
                advance(clock, ducking, 500);
                rig.idle();
                near(results.gain, 0.24f, "Late callbacks cannot restart a disposed fade");
            } finally {
                onEdt(ducking::close);
            }
        }
    }

    private static void playbackEvents() throws Exception {
        List<Boolean> events = new ArrayList<>();
        FakeClip clip = new FakeClip();
        UiSounds.configureAudio(100, true, false, false, false);
        Runnable detach = UiSounds.play(SoundEffect.JOLT_JAVAJOLT, clip, playing -> {
            check(SwingUtilities.isEventDispatchThread(), "Playback callbacks run on EDT");
            events.add(playing);
        });
        flushEdt();
        check(events.equals(List.of(true)), "Jingle reports actual START");
        near(clip.gain.getValue(), (float) (20 * Math.log10(1.5)), "1.5 gain reaches the SFX mixer");
        check(clip.starts == 1 && clip.loops == 0, "Jingle starts once without looping");
        clip.stop();
        flushEdt();
        check(events.equals(List.of(true, false)), "End or early STOP reports completion");
        detach.run();
        flushEdt();
        check(clip.listeners.isEmpty() && events.size() == 2, "Completion detaches listener exactly once");

        events.clear();
        detach = UiSounds.play(SoundEffect.JOLT_JAVAJOLT, clip, events::add);
        flushEdt();
        clip.close();
        flushEdt();
        check(events.equals(List.of(true, false)) && clip.listeners.isEmpty(), "Device CLOSE restores music");

        for (boolean masterMuted : new boolean[]{false, true}) {
            events.clear();
            UiSounds.configureAudio(masterMuted ? 0 : 100, masterMuted, true, true, true);
            int before = clip.starts;
            UiSounds.play(SoundEffect.JOLT_JAVAJOLT, clip, events::add);
            flushEdt();
            check(events.isEmpty() && clip.starts == before, "Muted SFX/master never starts ducking");
        }
        UiSounds.configureAudio(100, true, true, true, true);
        events.clear();
        UiSounds.play(SoundEffect.JOLT_JAVAJOLT, null, events::add);
        flushEdt();
        check(events.isEmpty(), "Unavailable jingle never ducks music");
        clip.failStart = true;
        UiSounds.play(SoundEffect.JOLT_JAVAJOLT, clip, events::add);
        flushEdt();
        check(events.isEmpty() && clip.listeners.isEmpty(), "Failed start leaves no ducking or listener");
        clip.failStart = false;
        detach = UiSounds.play(SoundEffect.JOLT_JAVAJOLT, clip, events::add);
        detach.run();
        flushEdt();
        check(events.equals(List.of(true, false)), "Cancellation releases queued START callbacks");
        clip.stop();
        flushEdt();
        check(events.size() == 2, "Old stop cannot affect a later jingle");

        List<SoundEffect> selected = new ArrayList<>();
        JoltSounds.onAnswerResolved(JoltMessage.SURGE, JoltMessage.JAVAJOLT, selected::add);
        JoltSounds.onAnswerResolved(JoltMessage.JAVAJOLT, JoltMessage.JAVAJOLT, selected::add);
        check(selected.equals(List.of(SoundEffect.JOLT_JAVAJOLT)), "Window callback receives one perfect jingle");
    }

    private static void nativePlayback() throws Exception {
        Path file = Path.of("src/edu/batstateu/javajolt/ui/swing/assets/sfx/jolt/javajolt.wav");
        try (var rig = new MusicIntegrationCheck.Rig();
                AudioInputStream audio = AudioSystem.getAudioInputStream(file.toFile());
                Clip clip = AudioSystem.getClip()) {
            clip.open(audio);
            rig.player.request(MusicTrack.OOP);
            rig.idle();
            MusicDucking ducking = new MusicDucking(rig.player::setDuckingGain);
            CountDownLatch started = new CountDownLatch(1);
            CountDownLatch ended = new CountDownLatch(1);
            // Quiet native playback, while retaining the actual 1.5 base multiplier.
            UiSounds.configureAudio(1, true, false, false, false);
            Runnable detach = UiSounds.play(SoundEffect.JOLT_JAVAJOLT, clip, playing -> {
                ducking.setJinglePlaying(playing);
                if (playing) started.countDown();
                else ended.countDown();
            });
            try {
                check(started.await(5, TimeUnit.SECONDS), "Native jingle START received");
                Thread.sleep(200);
                rig.idle();
                near(rig.backend.last().gain, 0.45f, "Native START ducks music to 45%");
                check(clip.isRunning(), "Music stays ducked while native jingle runs");
                check(ended.await(clip.getMicrosecondLength() / 1000 + 2000, TimeUnit.MILLISECONDS),
                        "Actual WAV completion received without a hardcoded jingle duration");
                Thread.sleep(450);
                rig.idle();
                near(rig.backend.last().gain, 1.0f, "Actual WAV ending restores music");
                check(!clip.isRunning(), "Jingle plays once and ends");
            } finally {
                detach.run();
                onEdt(ducking::close);
                UiSounds.configureAudio(100, true, true, true, true);
            }
        }
    }

    private static void advance(AtomicLong clock, MusicDucking ducking, long millis) throws Exception {
        clock.addAndGet(TimeUnit.MILLISECONDS.toNanos(millis));
        onEdt(ducking::tick);
    }

    private static void flushEdt() throws Exception { onEdt(() -> {}); }
    private static void onEdt(Runnable action) throws Exception { SwingUtilities.invokeAndWait(action); }
    private static void near(float actual, float expected, String message) {
        check(Math.abs(actual - expected) < 0.0001f, message + ": " + actual);
    }
    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
        checks++;
    }

    private static final class FakeClip implements Clip {
        private final List<LineListener> listeners = new ArrayList<>();
        private final FloatControl gain = new FloatControl(FloatControl.Type.MASTER_GAIN,
                -80, 6, 0.01f, 0, 0, "dB") {};
        private int starts;
        private int loops;
        private boolean running;
        private boolean failStart;

        private void emit(LineEvent.Type type) {
            for (LineListener listener : List.copyOf(listeners)) listener.update(new LineEvent(this, type, 0));
        }
        public void start() {
            if (failStart) throw new IllegalStateException("Injected start failure");
            starts++;
            running = true;
            emit(LineEvent.Type.START);
        }
        public void stop() {
            if (!running) return;
            running = false;
            emit(LineEvent.Type.STOP);
        }
        public void close() { running = false; emit(LineEvent.Type.CLOSE); }
        public void loop(int count) { loops++; start(); }
        public boolean isRunning() { return running; }
        public boolean isActive() { return running; }
        public void addLineListener(LineListener listener) { listeners.add(listener); }
        public void removeLineListener(LineListener listener) { listeners.remove(listener); }
        public boolean isControlSupported(Control.Type type) { return type == FloatControl.Type.MASTER_GAIN; }
        public Control getControl(Control.Type type) { return gain; }
        public Control[] getControls() { return new Control[]{gain}; }
        public Line.Info getLineInfo() { return new DataLine.Info(Clip.class, getFormat()); }
        public AudioFormat getFormat() { return new AudioFormat(44100, 16, 2, true, false); }
        public int getFrameLength() { return 44100; }
        public long getMicrosecondLength() { return 1000000; }
        public int getBufferSize() { return 176400; }
        public int available() { return 0; }
        public int getFramePosition() { return 0; }
        public long getLongFramePosition() { return 0; }
        public long getMicrosecondPosition() { return 0; }
        public float getLevel() { return 0; }
        public boolean isOpen() { return true; }
        public void open() {}
        public void open(AudioFormat format, byte[] data, int offset, int size) {}
        public void open(AudioInputStream audio) {}
        public void setFramePosition(int frames) {}
        public void setMicrosecondPosition(long position) {}
        public void setLoopPoints(int start, int end) {}
        public void drain() {}
        public void flush() {}
    }
}
