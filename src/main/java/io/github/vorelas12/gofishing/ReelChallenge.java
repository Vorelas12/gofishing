package io.github.vorelas12.gofishing;

import java.util.concurrent.TimeUnit;

final class ReelChallenge {
    static final int TRACK_WIDTH = 300;
    static final int ZONE_WIDTH = 82;
    private static final long DURATION = TimeUnit.SECONDS.toNanos(5);
    private static final long SWEEP = TimeUnit.MILLISECONDS.toNanos(1350);

    private final long started;
    private final int zoneStart;

    ReelChallenge(long started, int zoneStart) {
        this.started = started;
        this.zoneStart = zoneStart;
    }

    int zoneStart() {
        return zoneStart;
    }

    boolean expired(long now) {
        return now - started >= DURATION;
    }

    int secondsLeft(long now) {
        long left = Math.max(0, DURATION - (now - started));
        long second = TimeUnit.SECONDS.toNanos(1);
        return (int) ((left + second - 1) / second);
    }

    int marker(long now) {
        long phase = Math.max(0, now - started) % (2 * SWEEP);
        long distance = Math.min(phase, 2 * SWEEP - phase);
        return (int) Math.round((double) distance * TRACK_WIDTH / SWEEP);
    }

    boolean hits(int marker, long now) {
        return !expired(now) && marker >= zoneStart && marker <= zoneStart + ZONE_WIDTH;
    }
}
