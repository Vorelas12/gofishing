package io.github.vorelas12.gofishing;

final class ReelChallenge {
    static final int TRACK_HEIGHT = 184;
    static final int ZONE_HEIGHT = 52;
    private static final double ZONE_FRACTION = (double) ZONE_HEIGHT / TRACK_HEIGHT;

    enum Outcome { ACTIVE, CAUGHT, ESCAPED }

    private final long started;
    private final double phase;
    private long lastStep;
    private double zone = 0.22;
    private double velocity;
    private double progress = 0.28;
    private double fish = 0.44;

    ReelChallenge(long started, double phase) {
        this.started = started;
        this.lastStep = started;
        this.phase = phase;
    }

    Outcome advance(long now, boolean lifting) {
        double elapsed = (now - started) / 1e9;
        if (elapsed >= 18) {
            return Outcome.ESCAPED;
        }
        double step = Math.clamp((now - lastStep) / 1e9, 0, 0.12);
        lastStep = now;
        double targetVelocity = lifting ? 0.76 : -0.61;
        velocity += (targetVelocity - velocity) * Math.min(1, step * 9);
        zone = Math.clamp(zone + velocity * step, 0, 1 - ZONE_FRACTION);
        if (zone == 0 || zone == 1 - ZONE_FRACTION) {
            velocity = 0;
        }
        double time = Math.max(0, elapsed - 0.6);
        fish = 0.5 + 0.23 * Math.sin(time * 2.0 + phase) + 0.10 * Math.sin(time * 4.1 + phase / 2);
        if (elapsed >= 0.6) {
            boolean covered = fish >= zone && fish <= zone + ZONE_FRACTION;
            progress = Math.clamp(progress + step * (covered ? 0.36 : -0.21), 0, 1);
        }
        if (progress >= 1) {
            return Outcome.CAUGHT;
        }
        return progress <= 0 ? Outcome.ESCAPED : Outcome.ACTIVE;
    }

    int zoneTop() {
        return TRACK_HEIGHT - ZONE_HEIGHT - (int) Math.round(zone * TRACK_HEIGHT);
    }

    int fishTop() {
        return (int) Math.round((1 - fish) * TRACK_HEIGHT) - 6;
    }

    int progressHeight() {
        return Math.max(1, (int) Math.round(progress * TRACK_HEIGHT));
    }
}
