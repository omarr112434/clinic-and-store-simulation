package sim.gui;

import java.awt.Color;
import java.util.List;

import sim.core.ChiSquareTest;
import sim.core.DiscreteDistribution;
import sim.core.Formatting;
import sim.core.SummaryStatistics;

/**
 * The "does theory match the simulation?" pieces both tabs share: the
 * sentences, the table rows, and the two kinds of comparison chart.
 *
 * The rule is the same everywhere: the theoretical mean must lie inside
 * the 95% confidence interval of the simulated mean, and a chi-square test
 * checks that the sampled values follow their table.
 */
final class Comparisons {

    /**
     * Not used: this class only holds static helpers.
     */
    private Comparisons() {
    }

    /**
     * Writes " (95% CI low to high)" for a sentence, or nothing with fewer than two replications.
     *
     * @param stats    the measure across replications
     * @param decimals how many decimals to show
     * @return the note, starting with a space, or an empty string
     */
    static String intervalNote(SummaryStatistics stats, int decimals) {
        if (stats.getCount() < 2) {
            return "";
        }
        return " (95% CI " + Formatting.grouped(stats.getLower(), decimals) + " to "
                + Formatting.grouped(stats.getUpper(), decimals) + ")";
    }

    /**
     * Gives the verdict of a comparison with theory.
     *
     * @param stats  the simulated measure across replications
     * @param theory the theoretical value
     * @return "Match" if theory is inside the 95% CI, "No match" if not, empty with fewer than two replications
     */
    static String verdict(SummaryStatistics stats, double theory) {
        if (stats.getCount() < 2) {
            return "";
        }
        return stats.getLower() <= theory && theory <= stats.getUpper() ? "Match" : "No match";
    }

    /**
     * Writes one "does theory match the simulation" answer.
     *
     * @param what      the quantity's name, e.g. "Demand for A"
     * @param unit      its unit, e.g. "units per day"
     * @param stats     the simulated mean over the replications
     * @param theory    the theoretical mean
     * @param decimals  how many decimals to show
     * @param fit       the chi-square counts of the sampled values, or null if there is no table to test
     * @param tableName the spec table the values come from, e.g. "Table 1"
     * @return the sentence(s) answering the question
     */
    static String matchSentence(String what, String unit, SummaryStatistics stats, double theory, int decimals,
            ChiSquareTest fit, String tableName) {
        if (stats.getCount() == 0) {
            return what + ": nothing was sampled, so there is nothing to compare.";
        }
        StringBuilder text = new StringBuilder(what).append(": simulated mean ")
                .append(Formatting.fixed(stats.getMean(), decimals)).append(" against a theoretical ")
                .append(Formatting.number(theory)).append(' ').append(unit).append(". ");
        if (stats.getCount() < 2) {
            text.append("The difference is ").append(Formatting.percent(Math.abs(stats.getMean() - theory)
                    / Math.max(1e-12, Math.abs(theory)), 2)).append("; run 2 or more replications for a confidence interval.");
        } else if (stats.getLower() <= theory && theory <= stats.getUpper()) {
            text.append("They match: the theoretical mean is inside the 95% CI (")
                    .append(Formatting.fixed(stats.getLower(), decimals)).append(" to ")
                    .append(Formatting.fixed(stats.getUpper(), decimals)).append(").");
        } else {
            text.append("They differ at the 95% level: the theoretical mean is outside the 95% CI (")
                    .append(Formatting.fixed(stats.getLower(), decimals)).append(" to ")
                    .append(Formatting.fixed(stats.getUpper(), decimals))
                    .append("). A 95% interval misses the true mean about 1 time in 20, so check with another seed or more runs.");
        }
        if (fit != null && fit.getTotal() > 0 && fit.getDegreesOfFreedom() >= 1) {
            text.append(" Chi-square ").append(Formatting.fixed(fit.getStatistic(), 2))
                    .append(fit.passes() ? " is within the limit of " : " is above the limit of ")
                    .append(Formatting.fixed(fit.getCriticalValue(), 2)).append(" (").append(fit.getDegreesOfFreedom())
                    .append(" df), so the sampled values ").append(fit.passes() ? "fit " : "do not fit ")
                    .append(tableName).append(fit.passes() ? "." : " at the 5% level.");
        }
        return text.toString();
    }

    /**
     * Adds the rows of one "does theory match" comparison to a results
     * table: the simulated mean against the theoretical value, and (if
     * given) the chi-square test of the sampled values.
     *
     * @param rows     the list to add to
     * @param question the question tag, e.g. "Q3"
     * @param measure  the measure's name
     * @param stats    the measure across replications
     * @param theory   the theoretical value
     * @param decimals how many decimals to show
     * @param fitName  the name of the chi-square row, or null for no chi-square row
     * @param fit      the chi-square counts, or null
     */
    static void addMatchRows(List<ResultRow> rows, String question, String measure, SummaryStatistics stats,
            double theory, int decimals, String fitName, ChiSquareTest fit) {
        rows.add(ResultRow.of(question, measure, stats, decimals, Formatting.number(theory), verdict(stats, theory)));
        if (fitName != null && fit != null && fit.getTotal() > 0 && fit.getDegreesOfFreedom() >= 1) {
            rows.add(new ResultRow(question, fitName, Formatting.fixed(fit.getStatistic(), 2), "", "",
                    "max " + Formatting.fixed(fit.getCriticalValue(), 2) + " (" + fit.getDegreesOfFreedom() + " df)",
                    fit.passes() ? "Fits" : "Rejected"));
        }
    }

    /**
     * Builds a chart comparing how often each value of an input was expected
     * (from its table) with how often it was sampled.
     *
     * @param title     the chart's heading
     * @param xTitle    what the categories are
     * @param countName what was sampled, e.g. "days" or "orders"
     * @param fit       the chi-square counts of the input
     * @param color     the colour of the simulation bars
     * @return the chart
     */
    static Chart fitChart(String title, String xTitle, String countName, ChiSquareTest fit, Color color) {
        DiscreteDistribution distribution = fit.getDistribution();
        String[] categories = new String[distribution.size()];
        double[] expected = new double[distribution.size()];
        double[] observed = new double[distribution.size()];
        for (int row = 0; row < categories.length; row++) {
            categories[row] = distribution.getLabel(row);
            expected[row] = 100 * distribution.getProbability(row);
            observed[row] = 100 * fit.getObservedShare(row);
        }
        String subtitle = "Share of " + Formatting.grouped(fit.getTotal(), 0) + " sampled " + countName + " at each value";
        if (fit.getTotal() > 0 && fit.getDegreesOfFreedom() >= 1) {
            subtitle += " | chi-square " + Formatting.fixed(fit.getStatistic(), 2)
                    + (fit.passes() ? " is within " : " is above ") + "the limit of "
                    + Formatting.fixed(fit.getCriticalValue(), 2);
        }
        BarChart chart = new BarChart(title, subtitle, categories);
        chart.addSeries("Theory", Chart.REFERENCE_GRAY, expected);
        chart.addSeries("Simulation", color, observed);
        chart.setValueLabels(1, "%");
        chart.setAxisTitles(xTitle, "Share (%)");
        return chart;
    }

    /**
     * Builds the chart that puts several simulated averages on one scale: each
     * as a percentage of its theoretical mean, with its 95% confidence interval.
     *
     * @param categories the name of each average (use "\n" for a second line)
     * @param stats      each average across replications
     * @param theory     each theoretical mean
     * @return the chart
     */
    static Chart averagesChart(String[] categories, SummaryStatistics[] stats, double[] theory) {
        double[] values = new double[categories.length];
        double[] low = new double[categories.length];
        double[] high = new double[categories.length];
        for (int i = 0; i < categories.length; i++) {
            boolean comparable = theory[i] > 0 && stats[i].getCount() > 0;
            boolean hasInterval = comparable && stats[i].getCount() >= 2;
            values[i] = comparable ? 100 * stats[i].getMean() / theory[i] : Double.NaN;
            low[i] = hasInterval ? 100 * stats[i].getLower() / theory[i] : Double.NaN;
            high[i] = hasInterval ? 100 * stats[i].getUpper() / theory[i] : Double.NaN;
        }
        BarChart chart = new BarChart("Simulated averages against theory",
                "Simulated mean as a percentage of the theoretical mean, with its 95% confidence interval", categories);
        chart.addSeries("Simulation", Chart.SERIES_BLUE, values, low, high);
        chart.setPointMode(true);
        chart.setReferenceLine(100, "Theory = 100%");
        chart.setValueLabels(2, "%");
        chart.setAxisTitles("", "% of theoretical mean");
        return chart;
    }
}
