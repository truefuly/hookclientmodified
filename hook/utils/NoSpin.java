package hook.utils;

/**
 * Nobody spins. However the plans change and wherever the enemy runs: a view never goes round in a fast circle. In two seconds it turns at most
 * two thirds of a full circle one way, and in three and a half seconds less than a whole one: the hand slows down softly before that and then
 * only follows slowly until the turn is over.
 */
public final class NoSpin {
    /** Most degrees one way within the span, and what it may still turn per tick after that. */
    private static final double MOST = Double.parseDouble(System.getProperty("hook.nospin", "235")), LONG = Double.parseDouble(System.getProperty("hook.nospin.long", "300")), SLOW = Double.parseDouble(System.getProperty("hook.nospin.slow", "4")), SOFT = 0.55;
    private static final int NEAR = 40, SPAN = 70;
    private final double[] turns = new double[SPAN];
    private long now = Long.MIN_VALUE;
    /** How often the lock had to hold a view back. */
    public static int held;

    private void to(long tick) {
        if (tick == this.now) return;
        if (this.now == Long.MIN_VALUE || tick < this.now || tick - this.now >= SPAN) java.util.Arrays.fill(this.turns, 0.0);
        else for (long t = this.now + 1L; t <= tick; t++) this.turns[(int) Math.floorMod(t, (long) SPAN)] = 0.0;
        this.now = tick;
    }

    /** How much of this turn to the side is allowed right now. */
    public double may(long tick, double turn) {
        if (MOST <= 0.0 || turn == 0.0) return turn;
        this.to(tick);
        double s = Math.signum(turn), sum = 0.0, most = 0.0, near = 0.0, here = Math.max(0.0, s * this.turns[(int) Math.floorMod(tick, (long) SPAN)]);
        for (int i = 0; i < SPAN; i++) {
            sum += s * this.turns[(int) Math.floorMod(tick - i, (long) SPAN)];
            most = Math.max(most, sum);
            if (i < NEAR) near = most;
        }
        double left = Math.max(Math.min(MOST - near, LONG - most) * SOFT, SLOW - here);
        if (Math.abs(turn) <= left) return turn;
        held++;
        return s * Math.max(0.0, left);
    }

    /** The view has turned by this much. */
    public void moved(long tick, double turn) {
        this.to(tick);
        this.turns[(int) Math.floorMod(tick, (long) SPAN)] += turn;
    }

    /** A new fight, a teleport: that was no turn. */
    public void clear() {
        this.now = Long.MIN_VALUE;
    }
}
