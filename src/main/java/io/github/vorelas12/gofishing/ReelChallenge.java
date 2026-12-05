package io.github.vorelas12.gofishing;

final class ReelChallenge {
    static final int TRACK_WIDTH = 660;
    static final int ZONE_WIDTH = 176;
    static final int ZONE_LEFT = (TRACK_WIDTH - ZONE_WIDTH) / 2;
    private static final double ZONE_HALF = (double) ZONE_WIDTH / (2 * TRACK_WIDTH);
    private static final double READY_SECONDS = 3;

    enum Outcome { ACTIVE, CAUGHT, ESCAPED }

    private final long started;
    private final double phase;
    private long lastStep;
    private double velocity;
    private double progress = 0.45;
    private double fish = 0.5;

    ReelChallenge(long started, double phase) {
        this.started = started;
        this.lastStep = started;
        this.phase = phase;
    }

    boolean preparing(long now) {
        return (now - started) / 1e9 < READY_SECONDS;
    }

    Outcome advance(long now, boolean pulling) {
        double elapsed = (now - started) / 1e9;
        if (elapsed >= 25) {
            return Outcome.ESCAPED;
        }
        double step = Math.clamp((now - lastStep) / 1e9, 0, 0.12);
        lastStep = now;
        if (elapsed < READY_SECONDS) {
            return Outcome.ACTIVE;
        }

        double swimming = 0.27 + 0.10 * Math.sin(elapsed * 2.2 + phase) + 0.05 * Math.sin(elapsed * 4.1);
        double targetVelocity = swimming - (pulling ? 0.56 : 0);
        velocity += (targetVelocity - velocity) * Math.min(1, step * 9);
        fish = Math.clamp(fish + velocity * step, 0.015, 0.985);
        boolean covered = Math.abs(fish - 0.5) <= ZONE_HALF;
        progress = Math.clamp(progress + step * (covered ? 0.27 : -0.13), 0, 1);
        if (progress >= 1) {
            return Outcome.CAUGHT;
        }
        return progress <= 0 ? Outcome.ESCAPED : Outcome.ACTIVE;
    }

    int fishLeft() {
        return (int) Math.round(fish * TRACK_WIDTH) - 6;
    }

    int progressWidth() {
        return Math.max(1, (int) Math.round(progress * TRACK_WIDTH));
    }
}
