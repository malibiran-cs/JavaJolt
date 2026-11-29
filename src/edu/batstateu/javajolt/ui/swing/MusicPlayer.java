package edu.batstateu.javajolt.ui.swing;

import java.io.IOException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import javax.sound.sampled.LineUnavailableException;
import javax.sound.sampled.UnsupportedAudioFileException;

// One window, one serialized audio worker, at most one open music line.
public final class MusicPlayer implements AutoCloseable {
    private final MusicBackend backend;
    private final ExecutorService worker;
    private final Object requests = new Object();
    private MusicTrack desired;
    private boolean enabled = true;
    private int masterVolume = 100;
    private int musicVolume = 100;
    private float duckingGain = 1.0f;
    private long sceneVersion;
    private long revision;
    private boolean scheduled;
    private boolean disposed;

    // Only the worker accesses loaded playback state.
    private MusicBackend.Playback playback;
    private MusicTrack loaded;
    private long loadedScene;
    private long failedScene = -1;
    private boolean playing;
    private float appliedGain = -1;
    private boolean gainWarning;

    public MusicPlayer(MusicBackend backend) {
        this(backend, Executors.newSingleThreadExecutor(task -> {
            Thread thread = new Thread(task, "javajolt-music");
            thread.setDaemon(true);
            return thread;
        }));
    }

    // Executor injection lets the plain-Java checks wait for deterministic worker barriers.
    MusicPlayer(MusicBackend backend, ExecutorService worker) {
        this.backend = backend;
        this.worker = worker;
    }

    public void request(MusicTrack track) {
        synchronized (requests) {
            if (disposed || desired == track) return;
            desired = track;
            sceneVersion++;
            revision++;
            schedule();
        }
    }

    public void configure(boolean enabled, int masterVolume, int musicVolume) {
        int master = clamp(masterVolume);
        int music = clamp(musicVolume);
        synchronized (requests) {
            if (disposed || (this.enabled == enabled && this.masterVolume == master
                    && this.musicVolume == music)) return;
            this.enabled = enabled;
            this.masterVolume = master;
            this.musicVolume = music;
            revision++;
            schedule();
        }
    }

    public static float effectiveGain(MusicTrack track, int master, int music) {
        return track == null ? 0 : track.getVolume() * (clamp(master) / 100.0f)
                * (clamp(music) / 100.0f);
    }

    public void setDuckingGain(float gain) {
        if (!Float.isFinite(gain)) throw new IllegalArgumentException("Ducking gain must be finite");
        float clamped = Math.max(0, Math.min(1, gain));
        synchronized (requests) {
            if (disposed || duckingGain == clamped) return;
            duckingGain = clamped;
            revision++;
            schedule();
        }
    }

    private static int clamp(int percent) {
        return Math.max(0, Math.min(100, percent));
    }

    private void schedule() {
        if (!scheduled) {
            scheduled = true;
            worker.execute(this::drain);
        }
    }

    private void drain() {
        while (true) {
            Snapshot next;
            synchronized (requests) {
                next = snapshot();
            }
            reconcile(next);
            synchronized (requests) {
                if (next.revision() == revision) {
                    scheduled = false;
                    return;
                }
            }
        }
    }

    private Snapshot snapshot() {
        float gain = enabled && !disposed
                ? effectiveGain(desired, masterVolume, musicVolume) * duckingGain : 0;
        return new Snapshot(desired, gain, sceneVersion, revision, disposed);
    }

    private void reconcile(Snapshot next) {
        if (playback != null && (next.disposed() || loadedScene != next.scene())) {
            closePlayback();
        }
        if (next.disposed() || next.track() == null) return;
        if (playback == null && next.gain() > 0 && failedScene != next.scene()) {
            try {
                playback = backend.open(next.track());
                loaded = next.track();
                loadedScene = next.scene();
            } catch (IOException | UnsupportedAudioFileException | LineUnavailableException | RuntimeException e) {
                failedScene = next.scene();
                warn(next.track(), e);
                return;
            }
        }
        boolean obsolete;
        try {
            // Commit start/gain against the latest request, including changes made during open.
            synchronized (requests) {
                Snapshot latest = snapshot();
                obsolete = latest.disposed() || latest.scene() != next.scene();
                if (!obsolete && playback != null) applyPlayback(latest.gain());
            }
        } catch (RuntimeException e) {
            failedScene = next.scene();
            warn(next.track(), e);
            closePlayback();
            return;
        }
        if (obsolete) closePlayback();
    }

    private void applyPlayback(float gain) {
        if (gain == 0) {
            if (playing) playback.stop();
            playing = false;
            return;
        }
        if (appliedGain != gain) {
            if (!playback.setGain(gain)) {
                if (playing) playback.stop();
                playing = false;
                if (!gainWarning) {
                    warn(loaded, new IllegalStateException(
                            "MASTER_GAIN unavailable; keeping non-unity music silent"));
                    gainWarning = true;
                }
                return;
            }
            appliedGain = gain;
        }
        if (!playing) {
            playback.loop();
            playing = true;
        }
    }

    private void closePlayback() {
        if (playback == null) return;
        MusicBackend.Playback outgoing = playback;
        playback = null;
        try {
            if (playing) outgoing.stop();
        } catch (RuntimeException e) {
            warn(loaded, e);
        } finally {
            try {
                outgoing.close();
            } catch (RuntimeException e) {
                warn(loaded, e);
            }
            loaded = null;
            playing = false;
            appliedGain = -1;
            gainWarning = false;
        }
    }

    private void warn(MusicTrack track, Exception cause) {
        System.err.println("Music " + track + " unavailable: " + cause.getMessage());
    }

    @Override
    public void close() {
        synchronized (requests) {
            if (disposed) return;
            disposed = true;
            revision++;
            schedule();
            worker.shutdown();
        }
    }

    private record Snapshot(MusicTrack track, float gain, long scene, long revision, boolean disposed) {
    }
}
