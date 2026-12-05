package io.github.vorelas12.gofishing;

final class ReelChallenge {
    static final int TRACK_WIDTH = 660;
    static final int ZONE_WIDTH = 120;
    static final int ZONE_LEFT = (TRACK_WIDTH - ZONE_WIDTH) / 2;
    // Match the previous velocity response over a 50 ms interval at any update rate.
    private static final double VELOCITY_RESPONSE = -Math.log(0.55) / 0.05;
    private static final double ZONE_HALF = (double) ZONE_WIDTH / (2 * TRACK_WIDTH);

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

    Outcome advance(long now, boolean pulling) {
        double elapsed = (now - started) / 1e9;
        if (elapsed >= 25) {
            return Outcome.ESCAPED;
        }
        double step = Math.clamp((now - lastStep) / 1e9, 0, 0.12);
        lastStep = now;
        double swimming = 0.32 + 0.14 * Math.sin(elapsed * 3.2 + phase) + 0.07 * Math.sin(elapsed * 6.1);
        double targetVelocity = swimming - (pulling ? 0.66 : 0);
        double response = -Math.expm1(-VELOCITY_RESPONSE * step);
        velocity += (targetVelocity - velocity) * response;
        fish = Math.clamp(fish + velocity * step, 0.015, 0.985);
        boolean covered = Math.abs(fish - 0.5) <= ZONE_HALF;
        progress = Math.clamp(progress + step * (covered ? 0.22 : -0.24), 0, 1);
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
