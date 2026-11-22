package sim.gui;

import sim.core.Formatting;
import sim.core.SummaryStatistics;

/**
 * One line of a results table: which question it answers, the measure, its
 * mean over the replications with a 95% confidence interval and standard
 * deviation, the theoretical value or limit it is compared with, and the
 * verdict of that comparison.
 */
final class ResultRow {

    final String question;
    final String measure;
    final String value;
    final String interval;
    final String standardDeviation;
    final String theory;
    final String verdict;

    /**
     * Creates a row from ready-made text.
     *
     * @param question          the question tag, e.g. "Q1" or "Extra"
     * @param measure           the measure's name
     * @param value             the value shown
     * @param interval          the 95% confidence interval as text
     * @param standardDeviation the standard deviation as text
     * @param theory            the theoretical value or limit, or empty
     * @param verdict           the result of the comparison, or empty
     */
    ResultRow(String question, String measure, String value, String interval, String standardDeviation,
            String theory, String verdict) {
        this.question = question;
        this.measure = measure;
        this.value = value;
        this.interval = interval;
        this.standardDeviation = standardDeviation;
        this.theory = theory;
        this.verdict = verdict;
    }

    /**
     * Creates a row from a measure's statistics over the replications.
     *
     * @param question the question tag
     * @param measure  the measure's name
     * @param stats    the measure across replications
     * @param decimals how many decimals to show
     * @param theory   the theoretical value or limit, or empty
     * @param verdict  the result of the comparison, or empty
     * @return the row
     */
    static ResultRow of(String question, String measure, SummaryStatistics stats, int decimals,
            String theory, String verdict) {
        return new ResultRow(question, measure,
                Formatting.grouped(stats.getMean(), decimals),
                intervalText(stats, decimals),
                Formatting.grouped(stats.getStandardDeviation(), decimals),
                theory, verdict);
    }

    /**
     * Writes a measure's 95% confidence interval as "low to high". For a
     * rare event (say 1 patient leaving in 100 days) the t-interval can
     * reach below 0 although the measure can't be negative; when no run
     * was below 0, the low end is shown as 0 (marked "0*").
     *
     * @param stats    the measure across replications
     * @param decimals how many decimals to show
     * @return the interval, or "-" with fewer than two replications
     */
    static String intervalText(SummaryStatistics stats, int decimals) {
        if (stats.getCount() < 2) {
            return "-";
        }
        String low = stats.getLower() < 0 && stats.getMin() >= 0 ? "0*" : Formatting.grouped(stats.getLower(), decimals);
        return low + " to " + Formatting.grouped(stats.getUpper(), decimals);
    }

    /**
     * Returns the row's cells in table order.
     *
     * @return question, measure, value, interval, standard deviation, theory, verdict
     */
    String[] cells() {
        return new String[] {question, measure, value, interval, standardDeviation, theory, verdict};
    }
}
