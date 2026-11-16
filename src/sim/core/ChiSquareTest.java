package sim.core;

/**
 * Chi-square goodness-of-fit test (week 6): do the values a simulation
 * sampled follow the distribution they were supposed to come from?
 *
 * <p>It counts how often each row of a distribution was sampled (O), works
 * out how often each row was expected (E = n x probability), and computes
 * chi-square = sum of (O - E)^2 / E. The fit is accepted at the 5% level
 * if that statistic is no more than the critical value for k - 1 degrees
 * of freedom, where k is the number of rows with a probability above 0.</p>
 */
public final class ChiSquareTest {

    /** Critical values chi-square(0.05, df) for df = 1..30 (Banks et al., Table A.6). */
    private static final double[] CRITICAL_95 = {
        3.841, 5.991, 7.815, 9.488, 11.070, 12.592, 14.067, 15.507, 16.919, 18.307,
        19.675, 21.026, 22.362, 23.685, 24.996, 26.296, 27.587, 28.869, 30.144, 31.410,
        32.671, 33.924, 35.172, 36.415, 37.652, 38.885, 40.113, 41.337, 42.557, 43.773
    };
    /** z(0.05), used to approximate critical values beyond the table. */
    private static final double Z_95 = 1.6449;

    private final DiscreteDistribution distribution;
    private final long[] observed;
    private long total;

    /**
     * Creates an empty test for one distribution.
     *
     * @param distribution the distribution the samples should follow
     */
    public ChiSquareTest(DiscreteDistribution distribution) {
        this.distribution = distribution;
        this.observed = new long[distribution.size()];
    }

    /**
     * Counts one sample.
     *
     * @param row the distribution row that was sampled (from {@link DiscreteDistribution#rowFor(double)})
     */
    public void record(int row) {
        observed[row]++;
        total++;
    }

    /**
     * Returns how many samples were counted.
     *
     * @return n
     */
    public long getTotal() {
        return total;
    }

    /**
     * Returns how often a row was sampled.
     *
     * @param row the row index
     * @return the observed count O
     */
    public long getObserved(int row) {
        return observed[row];
    }

    /**
     * Returns how often a row was expected to be sampled.
     *
     * @param row the row index
     * @return the expected count E = n x probability
     */
    public double getExpected(int row) {
        return total * distribution.getProbability(row);
    }

    /**
     * Returns the share of all samples that fell in a row.
     *
     * @param row the row index
     * @return O / n, or NaN if there are no samples
     */
    public double getObservedShare(int row) {
        return total == 0 ? Double.NaN : (double) observed[row] / total;
    }

    /**
     * Computes the test statistic, the sum of (O - E)^2 / E over the rows
     * that can occur. A sample in a row with probability 0 makes the
     * statistic infinite (that value should never have been drawn).
     *
     * @return chi-square, or NaN if there are no samples
     */
    public double getStatistic() {
        if (total == 0) {
            return Double.NaN;
        }
        double statistic = 0;
        for (int row = 0; row < observed.length; row++) {
            double expected = getExpected(row);
            if (expected > 0) {
                statistic += (observed[row] - expected) * (observed[row] - expected) / expected;
            } else if (observed[row] > 0) {
                return Double.POSITIVE_INFINITY;
            }
        }
        return statistic;
    }

    /**
     * Returns the degrees of freedom: rows with a probability above 0, minus 1.
     *
     * @return k - 1 (0 if the distribution has a single possible value)
     */
    public int getDegreesOfFreedom() {
        int possibleRows = 0;
        for (int row = 0; row < observed.length; row++) {
            if (distribution.getProbability(row) > 0) {
                possibleRows++;
            }
        }
        return Math.max(0, possibleRows - 1);
    }

    /**
     * Returns the critical value at the 5% level for this test.
     *
     * @return chi-square(0.05, k - 1), or NaN if there is nothing to test
     */
    public double getCriticalValue() {
        int degreesOfFreedom = getDegreesOfFreedom();
        return degreesOfFreedom < 1 ? Double.NaN : criticalValue95(degreesOfFreedom);
    }

    /**
     * Tells whether the samples fit the distribution at the 5% level.
     *
     * @return true if there are samples and chi-square is no more than the critical value
     */
    public boolean passes() {
        if (total == 0) {
            return false;
        }
        if (getDegreesOfFreedom() < 1) {
            return getStatistic() == 0;
        }
        return getStatistic() <= getCriticalValue();
    }

    /**
     * Returns the distribution being tested.
     *
     * @return the distribution
     */
    public DiscreteDistribution getDistribution() {
        return distribution;
    }

    /**
     * Returns the critical value chi-square(0.05, df): from the textbook
     * table up to 30 degrees of freedom, and from the Wilson-Hilferty
     * approximation df x (1 - 2/(9 df) + z x sqrt(2/(9 df)))^3 beyond it.
     *
     * @param degreesOfFreedom k - 1, at least 1
     * @return the critical value
     * @throws IllegalArgumentException if degreesOfFreedom is less than 1
     */
    public static double criticalValue95(int degreesOfFreedom) {
        if (degreesOfFreedom < 1) {
            throw new IllegalArgumentException("Degrees of freedom must be at least 1.");
        }
        if (degreesOfFreedom <= CRITICAL_95.length) {
            return CRITICAL_95[degreesOfFreedom - 1];
        }
        double a = 2.0 / (9.0 * degreesOfFreedom);
        return degreesOfFreedom * Math.pow(1 - a + Z_95 * Math.sqrt(a), 3);
    }
}
