package sim.core;

import java.util.List;
import java.util.Map;

/**
 * Compares two scenarios that were run with the same seed (common random
 * numbers, weeks 9-10). Because replication r of both scenarios sees the
 * same random numbers, the fair comparison is replication by replication:
 * D_r = (scenario A)_r - (scenario B)_r. The 95% confidence interval of the
 * mean difference is the paired-t interval D-bar +/- t(0.025, R-1) S_D / sqrt(R).
 * If it does not contain 0, the two scenarios really differ.
 *
 * <p>Pairing removes the day-to-day noise both scenarios share (a busy day
 * is busy in both), so the interval of the difference is much narrower than
 * the two intervals of the means would suggest.</p>
 */
public final class PairedComparison {

    /** The interval of the difference lies above 0: A is larger than B. */
    public static final int HIGHER = 1;
    /** The interval of the difference contains 0: no difference shown. */
    public static final int NO_DIFFERENCE = 0;
    /** The interval of the difference lies below 0: A is smaller than B. */
    public static final int LOWER = -1;

    /**
     * Not used: this class only holds static methods.
     */
    private PairedComparison() {
    }

    /**
     * Works out the differences A - B of one measure, replication by
     * replication. A pair where either value is missing (NaN, for example
     * the elderly wait on a day without elderly patients) is skipped.
     *
     * @param a       the first scenario's results
     * @param b       the second scenario's results, run with the same seed
     * @param measure the measure to compare
     * @return the statistics of the differences (mean, 95% interval, ...)
     * @throws IllegalArgumentException if the two runs have a different number of replications
     */
    public static SummaryStatistics differences(ReplicationRunner.Result a, ReplicationRunner.Result b,
            String measure) {
        List<Map<String, Double>> first = a.getReplications();
        List<Map<String, Double>> second = b.getReplications();
        if (first.size() != second.size()) {
            throw new IllegalArgumentException("A paired comparison needs the same number of replications in both runs.");
        }
        SummaryStatistics differences = new SummaryStatistics();
        for (int r = 0; r < first.size(); r++) {
            Double x = first.get(r).get(measure);
            Double y = second.get(r).get(measure);
            if (x == null || y == null || Double.isNaN(x) || Double.isNaN(y)) {
                continue;
            }
            differences.add(x - y);
        }
        return differences;
    }

    /**
     * Works out the differences A - B of two series of values, position by position.
     *
     * @param a the first scenario's values, one per replication
     * @param b the second scenario's values, run with the same seed
     * @return the statistics of the differences
     * @throws IllegalArgumentException if the series have different lengths
     */
    public static SummaryStatistics differences(double[] a, double[] b) {
        if (a.length != b.length) {
            throw new IllegalArgumentException("A paired comparison needs the same number of replications in both runs.");
        }
        SummaryStatistics differences = new SummaryStatistics();
        for (int r = 0; r < a.length; r++) {
            if (!Double.isNaN(a[r]) && !Double.isNaN(b[r])) {
                differences.add(a[r] - b[r]);
            }
        }
        return differences;
    }

    /**
     * Reads which way a difference goes, from its 95% confidence interval.
     *
     * @param differences the statistics of A - B
     * @return HIGHER if the whole interval is above 0, LOWER if it is below 0,
     *         NO_DIFFERENCE if it contains 0 or there are fewer than two pairs
     */
    public static int direction(SummaryStatistics differences) {
        if (differences.getCount() < 2) {
            return NO_DIFFERENCE;
        }
        if (differences.getLower() > 0) {
            return HIGHER;
        }
        if (differences.getUpper() < 0) {
            return LOWER;
        }
        return NO_DIFFERENCE;
    }

    /**
     * Takes one measure's values out of a run, one per replication.
     *
     * @param result  the run
     * @param measure the measure
     * @return the values in replication order (NaN where the measure is missing)
     */
    public static double[] values(ReplicationRunner.Result result, String measure) {
        List<Map<String, Double>> replications = result.getReplications();
        double[] values = new double[replications.size()];
        for (int r = 0; r < values.length; r++) {
            Double value = replications.get(r).get(measure);
            values[r] = value == null ? Double.NaN : value;
        }
        return values;
    }
}
