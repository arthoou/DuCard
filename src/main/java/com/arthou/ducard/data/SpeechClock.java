package com.arthou.ducard.data;

/** One media clock drives both the sound pitch and precomputed subtitle/mouth cues. */
public final class SpeechClock {
    public static final double FAST_SPEED = 2.0;
    private double duration, seconds, speed = 1.0;
    public void start(double duration) {
        if (!Double.isFinite(duration) || duration < 0) throw new IllegalArgumentException("Invalid duration");
        this.duration = duration; seconds = 0; speed = 1;
    }
    public void advance(double delta, boolean held, boolean typing, boolean focused) {
        speed = held && !typing && focused ? FAST_SPEED : 1.0;
        if (Double.isFinite(delta) && delta > 0) seconds = Math.min(duration, seconds + delta * speed);
    }
    public void skip() { seconds = duration; speed = 1; }
    public double seconds() { return seconds; }
    public double speed() { return speed; }
    public double duration() { return duration; }
    public boolean finished() { return seconds >= duration; }
    public double fraction() { return duration <= 0 ? 1 : seconds / duration; }
}
