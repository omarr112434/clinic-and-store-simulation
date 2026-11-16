package sim.core;

/**
 * Collects one output measure over many replications and summarises it:
 * mean, sample standard deviation, and a 95% confidence interval
 * mean +/- t(0.025, R-1) * S / sqrt(R).
 *
 * <p>The mean and variance are updated one value at a time (Welford's
 * method), so no list of values has to be kept.</p>
 */
public final class SummaryStatistics {

    /** t(0.025, df) for df = 1..30, from the t table (Banks et al., Table A.5). */
    private static final double[] T_975_SMALL = {
        12.706, 4.303, 3.182, 2.776, 2.571, 2.447, 2.365, 2.306, 2.262, 2.228,
        2.201, 2.179, 2.160, 2.145, 2.131, 2.120, 2.110, 2.101, 2.093, 2.086,
        2.080, 2.074, 2.069, 2.064, 2.060, 2.056, 2.052, 2.048, 2.045, 2.042
    };
    /** Larger degrees of freedom in the t table. */
    private static final int[] LARGE_DF = {30, 40, 60, 120};
    /** t(0.025, df) for the degrees of freedom in LARGE_DF. */
    private static final double[] LARGE_T = {2.042, 2.021, 2.000, 1.980};
    /** t(0.025, infinity), the normal value z(0.025). */
    private static final double Z_975 = 1.960;

    private int count;
    private int skipped;
    private double mean;
    private double sumOfSquaredDeviations;
    private double min = Double.POSITIVE_INFINITY;
    private double max = Double.NEGATIVE_INFINITY;

    /**
     * Adds one replication's value. Values that are not numbers (for example
     * an average over zero patients) are skipped and counted separately.
     *
     * @param value the measure from one replication
     */
    public void add(double value) {
        if (Double.isNaN(value)) {
            skipped++;
            return;
        }
        count++;
        double delta = value - mean;
        mean += delta / count;
        sumOfSquaredDeviations += delta * (value - mean);
        min = Math.min(min, value);
        max = Math.max(max, value);
    }

    /**
     * Returns how many values were added.
     *
     * @return the number of replications with a value
     */
    public int getCount() {
        return count;
    }

    /**
     * Returns how many values were skipped because they were not numbers.
     *
     * @return the number of skipped replications
     */
    public int getSkipped() {
        return skipped;
    }

    /**
     * Returns the average of the values.
     *
     * @return the sample mean, or NaN if there are no values
     */
    public double getMean() {
        return count == 0 ? Double.NaN : mean;
    }

    /**
     * Returns the sample variance S^2, dividing by (R - 1).
     *
     * @return the variance, or NaN with fewer than two values
     */
    public double getVariance() {
        return count < 2 ? Double.NaN : sumOfSquaredDeviations / (count - 1);
    }

    /**
     * Returns the sample standard deviation S.
     *
     * @return the standard deviation, or NaN with fewer than two values
     */
    public double getStandardDeviation() {
        return Math.sqrt(getVariance());
    }

    /**
     * Returns the half-width of the 95% confidence interval, t * S / sqrt(R).
     *
     * @return the half-width, or NaN with fewer than two values
     */
    public double getHalfWidth() {
        if (count < 2) {
            return Double.NaN;
        }
        return tCritical95(count - 1) * getStandardDeviation() / Math.sqrt(count);
    }

    /**
     * Returns the lower end of the 95% confidence interval.
     *
     * @return mean - half-width
     */
    public double getLower() {
        return getMean() - getHalfWidth();
    }

    /**
     * Returns the upper end of the 95% confidence interval.
     *
     * @return mean + half-width
     */
    public double getUpper() {
        return getMean() + getHalfWidth();
    }

    /**
     * Returns the smallest value added.
     *
     * @return the minimum, or NaN if there are no values
     */
    public double getMin() {
        return count == 0 ? Double.NaN : min;
    }

    /**
     * Returns the largest value added.
     *
     * @return the maximum, or NaN if there are no values
     */
    public double getMax() {
        return count == 0 ? Double.NaN : max;
    }

    /**
     * Returns the critical value t(0.025, df) for a two-sided 95% interval.
     * Uses the textbook t table for df up to 30; between table rows it
     * interpolates on 1/df, the usual way to read a t table, and it tends to
     * 1.960 as df grows.
     *
     * @param degreesOfFreedom R - 1, at least 1
     * @return the critical t value
     * @throws IllegalArgumentException if degreesOfFreedom is less than 1
     */
    public static double tCritical95(int degreesOfFreedom) {
        if (degreesOfFreedom < 1) {
            throw new IllegalArgumentException("Degrees of freedom must be at least 1.");
        }
        if (degreesOfFreedom <= 30) {
            return T_975_SMALL[degreesOfFreedom - 1];
        }
        for (int i = 0; i < LARGE_DF.length - 1; i++) {
            if (degreesOfFreedom <= LARGE_DF[i + 1]) {
                return interpolateOnInverse(degreesOfFreedom, LARGE_DF[i], LARGE_T[i],
                        1.0 / LARGE_DF[i + 1], LARGE_T[i + 1]);
            }
        }
        return interpolateOnInverse(degreesOfFreedom, 120, 1.980, 0.0, Z_975);
    }

    /**
     * Interpolates a t value linearly in 1/df between two rows of the table.
     *
     * @param df            the degrees of freedom wanted
     * @param lowDf         the table row just below df
     * @param lowT          the t value of that row
     * @param highInverseDf 1/df of the table row just above df (0 for infinity)
     * @param highT         the t value of that row
     * @return the interpolated t value
     */
    private static double interpolateOnInverse(int df, int lowDf, double lowT, double highInverseDf, double highT) {
        double lowInverseDf = 1.0 / lowDf;
        double weight = (lowInverseDf - 1.0 / df) / (lowInverseDf - highInverseDf);
        return lowT + weight * (highT - lowT);
    }

    /**
     * Works out how many replications are needed for a 95% confidence
     * interval no wider than +/- targetHalfWidth: the smallest R (at least
     * minimum) with R &gt;= (t(0.025, R-1) * S0 / epsilon)^2, where S0 is the
     * standard deviation from a pilot run.
     *
     * @param pilotStandardDeviation S0, from the pilot replications
     * @param targetHalfWidth        epsilon, the half-width wanted
     * @param minimum                the smallest R to accept (usually the pilot size)
     * @return the number of replications needed
     * @throws IllegalArgumentException if the half-width is not positive
     */
    public static int replicationsNeeded(double pilotStandardDeviation, double targetHalfWidth, int minimum) {
        if (!(targetHalfWidth > 0)) {
            throw new IllegalArgumentException("The target half-width must be greater than 0.");
        }
        int r = Math.max(2, minimum);
        while (r < 10_000_000) {
            double t = tCritical95(r - 1);
            double needed = Math.pow(t * pilotStandardDeviation / targetHalfWidth, 2);
            if (r >= needed) {
                return r;
            }
            r++;
        }
        return r;
    }
}
