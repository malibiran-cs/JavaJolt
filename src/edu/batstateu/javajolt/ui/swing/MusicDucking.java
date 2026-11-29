package edu.batstateu.javajolt.ui.swing;

import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.function.LongSupplier;
import javax.swing.Timer;

// EDT-owned fades; only MusicPlayer touches the music device.
public final class MusicDucking implements AutoCloseable {
    private static final float FULL_GAIN = 1.0f;
    private static final float JINGLE_GAIN = 0.45f;
    private static final int FADE_DOWN_MILLIS = 120;
    private static final int FADE_UP_MILLIS = 350;
    private static final int FRAME_MILLIS = 15;

    private final Consumer<Float> applyGain;
    private final LongSupplier nanoTime;
    private final Timer timer;
    private float current = FULL_GAIN;
    private float from = FULL_GAIN;
    private float target = FULL_GAIN;
    private long startedAt;
    private long durationNanos;
    private boolean closed;

    public MusicDucking(Consumer<Float> applyGain) {
        this(applyGain, System::nanoTime);
    }

    MusicDucking(Consumer<Float> applyGain, LongSupplier nanoTime) {
        this.applyGain = applyGain;
        this.nanoTime = nanoTime;
        timer = new Timer(FRAME_MILLIS, event -> tick());
    }

    public void setJinglePlaying(boolean playing) {
        if (closed) return;
        float nextTarget = playing ? JINGLE_GAIN : FULL_GAIN;
        if (target == nextTarget) return;
        if (timer.isRunning()) tick();
        from = current;
        target = nextTarget;
        startedAt = nanoTime.getAsLong();
        durationNanos = TimeUnit.MILLISECONDS.toNanos(playing ? FADE_DOWN_MILLIS : FADE_UP_MILLIS);
        timer.restart();
    }

    void tick() {
        if (closed || durationNanos == 0) return;
        float progress = Math.min(1.0f, Math.max(0.0f,
                (float) (nanoTime.getAsLong() - startedAt) / durationNanos));
        current = progress == 1.0f ? target : from + (target - from) * progress;
        applyGain.accept(current);
        if (progress == 1.0f) timer.stop();
    }

    @Override
    public void close() {
        if (closed) return;
        closed = true;
        timer.stop();
        applyGain.accept(FULL_GAIN);
    }
}
