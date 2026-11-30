package edu.batstateu.javajolt.ui.swing;

import edu.batstateu.javajolt.enums.Topic;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.zip.ZipFile;
import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.LineUnavailableException;
import javax.sound.sampled.UnsupportedAudioFileException;
import javax.swing.SwingUtilities;

/** Device-independent policy, assets and lifecycle checks. */
public class MusicIntegrationCheck {
    private static int checks;

    public static void main(String[] args) throws Exception {
        if (args.length == 1 && args[0].equals("--probe-audio")) {
            probeAudio();
            return;
        }
        assets();
        routing();
        playback();
        loadingChanges();
        failures();
        System.out.println("ALL MUSIC INTEGRATION CHECKS PASSED (" + checks + ")");
    }

    private static void assets() throws Exception {
        JavaSoundMusicBackend resources = new JavaSoundMusicBackend();
        String[] originals = {"Title.wav", "Textbook.wav", "Variables ~ Initializing....wav",
                "Operators ~ Derelict Operation.wav", "Decisions ~ Deluge of Choices.wav",
                "Loops ~ Roundabout Rondo.wav", "Arrays ~ A Certain Hero_s Hymn.wav",
                "Exception Handling ~ Amalgamation.wav", "OOP ~ END.wav"};
        Path archive = Path.of("..", "JavaJolt OST.zip");
        try (ZipFile zip = Files.isRegularFile(archive) ? new ZipFile(archive.toFile()) : null) {
            for (MusicTrack track : MusicTrack.values()) {
                try (InputStream input = resources.openResource(track.getResourcePath());
                        var audio = AudioSystem.getAudioInputStream(new java.io.BufferedInputStream(input))) {
                    AudioFormat format = audio.getFormat();
                    check(format.getEncoding().equals(AudioFormat.Encoding.PCM_SIGNED)
                            && format.getChannels() == 2 && format.getSampleRate() == 44100
                            && format.getSampleSizeInBits() == 16 && audio.getFrameLength() > 0,
                            "Original nonempty stereo PCM: " + track);
                }
                check(track.getVolume() == 1.0f, "Unity base: " + track);
                if (zip != null) {
                    try (InputStream source = zip.getInputStream(zip.getEntry("JavaJolt OST/" + originals[track.ordinal()]));
                            InputStream runtime = resources.openResource(track.getResourcePath())) {
                        check(MessageDigest.isEqual(hash(source), hash(runtime)), "Original SHA-256: " + track);
                    }
                }
            }
            if (zip == null) System.out.println("SKIP: original-copy hashes (OST ZIP not present)");
        }
        try {
            resources.openResource("missing-test-track.wav");
            throw new AssertionError("Missing resource must fail");
        } catch (IOException expected) {
            check(true, "Missing resource reports IOException");
        }
        check(MusicPlayer.effectiveGain(MusicTrack.TITLE, 50, 50) == 0.25f, "Master multiplied once");
        check(MusicPlayer.effectiveGain(MusicTrack.TITLE, -1, 200) == 0, "Negative clamp");
        check(MusicPlayer.effectiveGain(MusicTrack.TITLE, 200, 200) == 1, "Positive clamp");
        check(Math.abs(JavaSoundMusicBackend.decibelsFor(0.25f, -80, 6) + 12.0412f) < 0.001,
                "Linear amplitude to dB");
        check(JavaSoundMusicBackend.decibelsFor(0.000001f, -80, 6) == -80, "Mixer gain clamp");
    }

    // Optional device check; this proves native loading/control, not audible quality or loop seams.
    private static void probeAudio() throws Exception {
        JavaSoundMusicBackend backend = new JavaSoundMusicBackend();
        for (MusicTrack track : MusicTrack.values()) {
            try (MusicBackend.Playback clip = backend.open(track)) {
                if (!clip.setGain(0.01f)) throw new AssertionError("Mixer lacks MASTER_GAIN");
                clip.loop();
                clip.stop();
            }
            System.out.println("PASS: native open/gain/loop/stop/close " + track);
        }
        System.out.println("ALL NATIVE MUSIC PROBES PASSED (9); listening remains unverified");
    }

    private static byte[] hash(InputStream input) throws Exception {
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        byte[] buffer = new byte[8192];
        int size;
        while ((size = input.read(buffer)) != -1) digest.update(buffer, 0, size);
        return digest.digest();
    }

    private static void routing() {
        EnumSet<MusicTrack> topics = EnumSet.noneOf(MusicTrack.class);
        for (Topic topic : Topic.values()) {
            topics.add(MusicTrack.forTopic(topic));
            check(MusicRouting.resolve(ScreenId.QUESTION, false, topic) == MusicTrack.forTopic(topic),
                    "Topic route: " + topic);
            check(MusicRouting.resolve(ScreenId.QUESTION, true, topic) == MusicTrack.TITLE,
                    "Tutorial route: " + topic);
        }
        check(topics.size() == Topic.values().length, "Unique explicit topic tracks");
        for (ScreenId screen : ScreenId.values()) {
            MusicTrack expected = screen == ScreenId.QUESTION ? null
                    : screen == ScreenId.TEXTBOOK ? MusicTrack.TEXTBOOK : MusicTrack.TITLE;
            check(MusicRouting.resolve(screen, false, null) == expected, "Every screen: " + screen);
        }
    }

    private static void playback() throws Exception {
        try (Rig rig = new Rig()) {
            rig.player.configure(true, 0, 100);
            rig.player.request(MusicTrack.TITLE);
            rig.idle();
            check(rig.backend.clips.isEmpty(), "No load/start at master zero");
            rig.player.configure(true, 100, 100);
            rig.idle();
            FakeClip title = rig.backend.last();
            check(title.starts == 1 && title.gain == 1 && title.position == 0, "Initial zero frame, unity loop");
            title.position = 1234;
            for (int i = 0; i < 10000; i++) rig.player.request(MusicTrack.TITLE);
            rig.player.configure(true, 50, 50);
            rig.idle();
            check(title.starts == 1 && title.position == 1234 && title.gain == 0.25f,
                    "Same-track notifications and positive gain preserve playback");
            rig.player.configure(false, 50, 50);
            rig.idle();
            check(title.stops == 1 && title.closes == 0, "Music off pauses");
            rig.player.configure(true, 100, 100);
            rig.idle();
            check(title.starts == 2 && title.position == 1234, "Unmute resumes retained frame");
            rig.player.configure(true, 100, 0);
            rig.idle();
            check(!title.running, "Music zero is stopped");
            rig.player.request(MusicTrack.ARRAYS);
            rig.idle();
            check(title.closes == 1 && rig.backend.clips.size() == 1, "Muted switch closes old without loading");
            rig.player.configure(true, 100, 100);
            rig.idle();
            check(rig.backend.last().track == MusicTrack.ARRAYS && rig.backend.last().position == 0,
                    "Enable starts latest scene at zero");
            rig.player.request(MusicTrack.TITLE);
            rig.idle();
            check(rig.backend.clips.get(1).stops == 1 && rig.backend.clips.get(1).closes == 1,
                    "Different track stops and closes exactly once");
            rig.player.request(null);
            rig.idle();
            check(rig.backend.openLines == 0 && rig.backend.maxOpenLines == 1, "Never two open music lines");
        }
    }

    private static void loadingChanges() throws Exception {
        for (String scenario : List.of("ABA", "new-muted", "mute", "gain", "dispose")) {
            try (Rig rig = new Rig()) {
                rig.backend.entered = new CountDownLatch(1);
                rig.backend.release = new CountDownLatch(1);
                rig.player.request(MusicTrack.TITLE);
                check(rig.backend.entered.await(5, TimeUnit.SECONDS), "Load entered: " + scenario);
                switch (scenario) {
                    case "ABA" -> {
                        rig.player.request(MusicTrack.TEXTBOOK);
                        rig.player.request(MusicTrack.TITLE);
                    }
                    case "new-muted" -> {
                        rig.player.configure(false, 100, 100);
                        rig.player.request(MusicTrack.OOP);
                    }
                    case "mute" -> rig.player.configure(false, 100, 100);
                    case "gain" -> rig.player.configure(true, 50, 50);
                    case "dispose" -> rig.player.close();
                }
                rig.backend.release.countDown();
                if (scenario.equals("dispose")) {
                    check(rig.worker.awaitTermination(5, TimeUnit.SECONDS), "Dispose terminates in-flight worker");
                } else rig.idle();
                FakeClip first = rig.backend.clips.get(0);
                if (scenario.equals("gain")) {
                    check(first.starts == 1 && first.gain == 0.25f, "Latest gain before first sample");
                } else {
                    check(first.starts == 0, "Obsolete/muted load never starts: " + scenario);
                }
                if (scenario.equals("ABA")) {
                    check(first.closes == 1 && rig.backend.last().starts == 1
                            && rig.backend.clips.size() == 2, "ABA discards obsolete same-name load");
                } else if (scenario.equals("new-muted")) {
                    rig.player.configure(true, 100, 100);
                    rig.idle();
                    check(first.closes == 1 && rig.backend.last().track == MusicTrack.OOP,
                            "Muted navigation remembers newest scene");
                } else if (scenario.equals("mute")) {
                    rig.player.configure(true, 100, 100);
                    rig.idle();
                    check(first.starts == 1 && rig.backend.clips.size() == 1, "Muted load retained for same scene");
                } else if (scenario.equals("dispose")) {
                    rig.player.request(MusicTrack.OOP);
                    check(first.closes == 1 && rig.backend.openLines == 0, "No playback after dispose");
                }
            }
        }
    }

    private static void failures() throws Exception {
        for (Exception fault : List.of(new IOException("missing"),
                new UnsupportedAudioFileException("unsupported"), new LineUnavailableException("no mixer"),
                new IllegalStateException("audio runtime failure"))) {
            try (Rig rig = new Rig()) {
                rig.backend.fault = fault;
                rig.player.request(MusicTrack.TITLE);
                rig.idle();
                rig.player.request(MusicTrack.TITLE);
                rig.player.configure(true, 50, 100);
                rig.idle();
                check(rig.backend.attempts == 1 && rig.backend.openLines == 0, "Failure does not retry/flood: " + fault);
                rig.backend.fault = null;
                rig.player.request(MusicTrack.TEXTBOOK);
                rig.idle();
                check(rig.backend.last().starts == 1, "Navigation recovers from failure");
            }
        }
        try (Rig rig = new Rig()) {
            rig.backend.gainSupported = false;
            rig.player.configure(true, 50, 100);
            rig.player.request(MusicTrack.TITLE);
            rig.idle();
            FakeClip clip = rig.backend.last();
            check(clip.starts == 0, "Missing gain control stays silent below unity");
            rig.player.configure(true, 100, 100);
            rig.idle();
            check(clip.starts == 1, "Missing gain control allows original loudness");
            rig.player.configure(true, 50, 100);
            rig.idle();
            check(!clip.running, "Missing gain control pauses existing unity playback");
        }
        try (Rig rig = new Rig()) {
            rig.backend.failLoop = true;
            rig.player.request(MusicTrack.TITLE);
            rig.idle();
            check(rig.backend.last().closes == 1 && rig.backend.openLines == 0, "Runtime play failure closes line");
        }
    }

    static void check(boolean ok, String message) {
        if (!ok) throw new AssertionError(message);
        checks++;
    }

    static final class Rig implements AutoCloseable {
        final FakeBackend backend = new FakeBackend();
        final ExecutorService worker = Executors.newSingleThreadExecutor();
        final MusicPlayer player = new MusicPlayer(backend, worker);

        void idle() throws Exception {
            worker.submit(() -> {}).get(5, TimeUnit.SECONDS);
        }

        @Override
        public void close() throws Exception {
            if (backend.release != null) backend.release.countDown();
            player.close();
            check(worker.awaitTermination(5, TimeUnit.SECONDS), "Worker terminated");
            check(backend.openLines == 0, "All lines released");
        }
    }

    static final class FakeBackend implements MusicBackend {
        final List<FakeClip> clips = new ArrayList<>();
        CountDownLatch entered;
        CountDownLatch release;
        Exception fault;
        boolean gainSupported = true;
        boolean failLoop;
        int attempts;
        int openLines;
        int maxOpenLines;

        @Override
        public Playback open(MusicTrack track)
                throws IOException, UnsupportedAudioFileException, LineUnavailableException {
            check(!SwingUtilities.isEventDispatchThread(), "Audio I/O off EDT");
            attempts++;
            if (entered != null) {
                entered.countDown();
                try {
                    if (!release.await(5, TimeUnit.SECONDS)) throw new IOException("Blocked test load timed out");
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    throw new IOException(e);
                }
            }
            if (fault instanceof IOException e) throw e;
            if (fault instanceof UnsupportedAudioFileException e) throw e;
            if (fault instanceof LineUnavailableException e) throw e;
            if (fault instanceof RuntimeException e) throw e;
            FakeClip clip = new FakeClip(track, this);
            clips.add(clip);
            openLines++;
            maxOpenLines = Math.max(maxOpenLines, openLines);
            return clip;
        }

        FakeClip last() {
            return clips.get(clips.size() - 1);
        }
    }

    static final class FakeClip implements MusicBackend.Playback {
        final MusicTrack track;
        final FakeBackend owner;
        int starts;
        int stops;
        int closes;
        int position;
        float gain;
        boolean running;

        FakeClip(MusicTrack track, FakeBackend owner) {
            this.track = track;
            this.owner = owner;
        }

        public boolean setGain(float value) {
            if (!owner.gainSupported && value != 1) return false;
            gain = value;
            return true;
        }

        public void loop() {
            if (owner.failLoop) throw new IllegalStateException("loop failed");
            check(!running && closes == 0 && gain > 0, "No duplicate or zero-gain start");
            starts++;
            running = true;
        }

        public void stop() {
            check(!SwingUtilities.isEventDispatchThread(), "Stop off EDT");
            stops++;
            running = false;
        }

        public void close() {
            check(!SwingUtilities.isEventDispatchThread(), "Close off EDT");
            check(closes == 0 && !running, "Close once after stop");
            closes++;
            owner.openLines--;
        }
    }
}
