package sim.gui;

import java.awt.Color;
import java.util.ArrayList;
import java.util.List;

import sim.clinic.ClinicParameters;
import sim.clinic.ClinicSimulation;
import sim.clinic.DoctorComparison;
import sim.core.Formatting;
import sim.core.PairedComparison;
import sim.core.SummaryStatistics;

/**
 * Turns the 2-versus-3-doctors comparison (question 8) into the answer text,
 * the table and the charts of the "2 vs 3 doctors" tab. Only formatting:
 * the runs are done by DoctorComparison.
 *
 * Colours follow the clinic being shown, in every chart of the tab: grey
 * for today's 2 doctors, blue for a Doctor 3 who sees middle-age patients
 * (the blue of middle-age patients elsewhere), orange for a Doctor 3 who sees
 * elderly patients first (their orange).
 */
final class DoctorComparisonOutputs {

    /** The colour of each clinic, in DoctorComparison order. */
    static final Color[] COLORS = {Chart.REFERENCE_GRAY, Chart.SERIES_BLUE, Chart.SERIES_ORANGE};
    /** Short clinic names for chart legends. */
    static final String[] SHORT_NAMES = {"2 doctors", "3 doctors: Dr 3 middle-age only", "3 doctors: Dr 3 elderly first"};
    /** The table's column headings. */
    static final String[] COLUMNS = {
        "Measure (95% CI in brackets)", "2 doctors", "3, Dr 3 middle-age only", "3, Dr 3 elderly first",
        "Change, Dr 3 middle-age only", "Change, Dr 3 elderly first"
    };
    /** The table's column widths. */
    static final int[] WIDTHS = {280, 140, 160, 160, 190, 190};

    private static final String[] TYPE_NAMES = {"Middle-age", "Elderly", "All patients"};
    private static final String[] TOTAL_WAITS = {
        ClinicSimulation.WAIT_TOTAL_MIDDLE, ClinicSimulation.WAIT_TOTAL_ELDERLY, ClinicSimulation.WAIT_TOTAL_ALL
    };
    private static final double[] WAIT_LIMITS = {0, 5, 10, 20};

    /**
     * Not used: this class only holds static methods.
     */
    private DoctorComparisonOutputs() {
    }

    /**
     * Writes the answer to question 8.
     *
     * @param comparison the three runs
     * @return the answer in sentences
     */
    static String summary(DoctorComparison comparison) {
        ClinicParameters p = comparison.getParameters(DoctorComparison.TWO_DOCTORS);
        StringBuilder text = new StringBuilder();
        text.append("Q8  One extra doctor in a new examination room. The three clinics see exactly the same patients")
                .append(" (same seed ").append(p.getSeed()).append(", ").append(p.getReplications())
                .append(p.getReplications() == 1 ? " day" : " days")
                .append(" each), so every difference comes from the doctors alone.\n\n");
        text.append("Average total wait (nurse + doctor), all patients:\n");
        SummaryStatistics base = comparison.get(DoctorComparison.TWO_DOCTORS, ClinicSimulation.WAIT_TOTAL_ALL);
        text.append("    2 doctors (today): ").append(Formatting.fixed(base.getMean(), 2)).append(" min")
                .append(Comparisons.intervalNote(base, 2)).append('\n');
        for (int s = 1; s < comparison.size(); s++) {
            SummaryStatistics stats = comparison.get(s, ClinicSimulation.WAIT_TOTAL_ALL);
            text.append("    ").append(DoctorComparison.NAMES[s]).append(": ")
                    .append(Formatting.fixed(stats.getMean(), 2)).append(" min, ")
                    .append(changeText(comparison.reduction(s, ClinicSimulation.WAIT_TOTAL_ALL), 2, "min")).append('\n');
        }
        text.append("\nBy patient type (average total wait, min):\n");
        for (int t = 0; t < 2; t++) {
            text.append("    ").append(TYPE_NAMES[t]).append(": ")
                    .append(Formatting.fixed(comparison.get(0, TOTAL_WAITS[t]).getMean(), 2)).append(" with 2 doctors, ")
                    .append(Formatting.fixed(comparison.get(1, TOTAL_WAITS[t]).getMean(), 2)).append(" if Doctor 3 sees middle-age only, ")
                    .append(Formatting.fixed(comparison.get(2, TOTAL_WAITS[t]).getMean(), 2)).append(" if Doctor 3 sees elderly first\n");
        }
        text.append("\nChance of waiting for a doctor: middle-age ")
                .append(threeWay(comparison, ClinicSimulation.WAITED_MIDDLE)).append("; elderly ")
                .append(threeWay(comparison, ClinicSimulation.WAITED_ELDERLY)).append(".\n");
        double[][] tails = waitTails(comparison);
        text.append("Patients who wait more than 10 minutes in all: ")
                .append(Formatting.fixed(tails[0][2], 1)).append("% with 2 doctors, ")
                .append(Formatting.fixed(tails[1][2], 1)).append("% and ")
                .append(Formatting.fixed(tails[2][2], 1)).append("% with 3.\n");
        text.append("Idle time of Doctor 3: ")
                .append(Formatting.fixed(comparison.get(1, ClinicSimulation.idleMeasure(3)).getMean(), 1))
                .append("% of the day (middle-age only) or ")
                .append(Formatting.fixed(comparison.get(2, ClinicSimulation.idleMeasure(3)).getMean(), 1))
                .append("% (elderly first).\n\n");
        text.append("Answer: ").append(conclusion(comparison));
        return text.toString();
    }

    /**
     * Writes the conclusion: which role helps, by how much, and why.
     *
     * @param comparison the three runs
     * @return one paragraph
     */
    private static String conclusion(DoctorComparison comparison) {
        SummaryStatistics middleCut = comparison.reduction(1, ClinicSimulation.WAIT_TOTAL_ALL);
        SummaryStatistics elderlyCut = comparison.reduction(2, ClinicSimulation.WAIT_TOTAL_ALL);
        boolean bothLower = PairedComparison.direction(middleCut) == PairedComparison.HIGHER
                && PairedComparison.direction(elderlyCut) == PairedComparison.HIGHER;
        double base = comparison.get(0, ClinicSimulation.WAIT_TOTAL_ALL).getMean();
        int better = elderlyCut.getMean() >= middleCut.getMean() ? 2 : 1;
        SummaryStatistics betterCut = better == 2 ? elderlyCut : middleCut;
        StringBuilder text = new StringBuilder();
        if (bothLower) {
            text.append("a third doctor shortens the average wait in both cases, and both reductions are real")
                    .append(" (their paired 95% intervals lie above 0). ");
        } else {
            text.append("a third doctor does not shorten the average wait in every case (see the intervals above). ");
        }
        text.append("The bigger gain comes when Doctor 3 ")
                .append(better == 2 ? "also sees elderly patients" : "sees middle-age patients")
                .append(": the average wait falls by ")
                .append(Formatting.fixed(base > 0 ? 100 * betterCut.getMean() / base : Double.NaN, 0)).append("%, from ")
                .append(Formatting.fixed(base, 2)).append(" to ")
                .append(Formatting.fixed(comparison.get(better, ClinicSimulation.WAIT_TOTAL_ALL).getMean(), 2))
                .append(" min.");
        if (better == 2) {
            text.append(" The queue that holds patients back is the elderly one, because only Doctor 2 sees elderly")
                    .append(" patients while Doctor 1 waits idle; a Doctor 3 who sees elderly patients first gives that")
                    .append(" queue a second doctor. A Doctor 3 for middle-age patients only helps patients who were")
                    .append(" waiting little anyway (middle-age ")
                    .append(Formatting.fixed(comparison.get(0, ClinicSimulation.WAIT_TOTAL_MIDDLE).getMean(), 2))
                    .append(" min) and leaves the elderly wait almost as it was (")
                    .append(Formatting.fixed(comparison.get(0, ClinicSimulation.WAIT_TOTAL_ELDERLY).getMean(), 2))
                    .append(" to ")
                    .append(Formatting.fixed(comparison.get(1, ClinicSimulation.WAIT_TOTAL_ELDERLY).getMean(), 2))
                    .append(" min).");
        }
        text.append(" Either way the new doctor would be idle most of the day, so the decision is whether shorter")
                .append(" waits are worth a doctor's cost.");
        return text.toString();
    }

    /**
     * Builds the rows of the comparison table.
     *
     * @param comparison the three runs
     * @return one row per measure
     */
    static String[][] rows(DoctorComparison comparison) {
        List<String[]> rows = new ArrayList<>();
        addRow(rows, comparison, ClinicSimulation.WAIT_TOTAL_MIDDLE, 2);
        addRow(rows, comparison, ClinicSimulation.WAIT_TOTAL_ELDERLY, 2);
        addRow(rows, comparison, ClinicSimulation.WAIT_TOTAL_ALL, 2);
        addRow(rows, comparison, ClinicSimulation.WAIT_NURSE_ALL, 2);
        addRow(rows, comparison, ClinicSimulation.WAIT_DOCTOR_MIDDLE, 2);
        addRow(rows, comparison, ClinicSimulation.WAIT_DOCTOR_ELDERLY, 2);
        addRow(rows, comparison, ClinicSimulation.WAIT_DOCTOR_ALL, 2);
        addRow(rows, comparison, ClinicSimulation.WAITED_MIDDLE, 1);
        addRow(rows, comparison, ClinicSimulation.WAITED_ELDERLY, 1);
        addRow(rows, comparison, ClinicSimulation.MAX_QUEUE_MIDDLE, 2);
        addRow(rows, comparison, ClinicSimulation.MAX_QUEUE_ELDERLY, 2);
        addRow(rows, comparison, ClinicSimulation.LEFT, 3);
        addRow(rows, comparison, ClinicSimulation.IN_CLINIC_ALL, 2);
        addRow(rows, comparison, ClinicSimulation.IDLE_NURSE, 1);
        for (int d = 1; d <= 3; d++) {
            addRow(rows, comparison, ClinicSimulation.idleMeasure(d), 1);
        }
        return rows.toArray(new String[0][]);
    }

    /**
     * Adds one measure's row: its mean in each clinic, and each 3-doctor
     * clinic's change from 2 doctors with the paired 95% interval.
     *
     * @param rows       the rows so far
     * @param comparison the three runs
     * @param measure    the measure
     * @param decimals   how many decimals to show
     */
    private static void addRow(List<String[]> rows, DoctorComparison comparison, String measure, int decimals) {
        String[] row = new String[COLUMNS.length];
        row[0] = measure;
        for (int s = 0; s < comparison.size(); s++) {
            SummaryStatistics stats = comparison.get(s, measure);
            row[1 + s] = stats.getCount() == 0 ? "-" : valueWithInterval(stats, decimals);
        }
        for (int s = 1; s < comparison.size(); s++) {
            SummaryStatistics change = PairedComparison.differences(comparison.getResult(s), comparison.getResult(0), measure);
            row[3 + s] = change.getCount() == 0 ? "-" : signed(change.getMean(), decimals)
                    + (change.getCount() >= 2 ? " (" + signed(change.getLower(), decimals) + " to "
                            + signed(change.getUpper(), decimals) + ")" : "");
        }
        rows.add(row);
    }

    /**
     * Builds the tab's charts.
     *
     * @param comparison the three runs
     * @return the charts, in the order of the chart picker
     */
    static List<Chart> charts(DoctorComparison comparison) {
        List<Chart> charts = new ArrayList<>();
        BarChart waits = new BarChart("Average total wait with 2 and 3 doctors",
                "Nurse + doctor, minutes, with 95% confidence intervals; the same patients in all three clinics", TYPE_NAMES);
        for (int s = 0; s < comparison.size(); s++) {
            addSeries(waits, comparison, s, TOTAL_WAITS);
        }
        waits.setValueLabels(2, "");
        waits.setAxisTitles("", "Average total wait (min)");
        charts.add(waits);

        BarChart cuts = new BarChart("How much a third doctor shortens the wait",
                "Fall in the average total wait compared with 2 doctors, minutes, day by day (paired 95% intervals)",
                TYPE_NAMES);
        for (int s = 1; s < comparison.size(); s++) {
            double[] values = new double[TOTAL_WAITS.length];
            double[] low = new double[TOTAL_WAITS.length];
            double[] high = new double[TOTAL_WAITS.length];
            for (int t = 0; t < TOTAL_WAITS.length; t++) {
                SummaryStatistics cut = comparison.reduction(s, TOTAL_WAITS[t]);
                values[t] = cut.getMean();
                low[t] = cut.getCount() >= 2 ? cut.getLower() : Double.NaN;
                high[t] = cut.getCount() >= 2 ? cut.getUpper() : Double.NaN;
            }
            cuts.addSeries(SHORT_NAMES[s], COLORS[s], values, low, high);
        }
        cuts.setValueLabels(2, "");
        cuts.setReferenceLine(0, "No change");
        cuts.setAxisTitles("", "Shorter wait (min)");
        charts.add(cuts);

        BarChart waited = new BarChart("Chance of waiting for a doctor",
                "Share of patients of each type whose doctor wait was more than 0, with 95% confidence intervals",
                new String[] {"Middle-age", "Elderly"});
        for (int s = 0; s < comparison.size(); s++) {
            addSeries(waited, comparison, s, ClinicSimulation.WAITED_MIDDLE, ClinicSimulation.WAITED_ELDERLY);
        }
        waited.setValueLabels(1, "%");
        waited.setAxisTitles("", "Patients who waited (%)");
        charts.add(waited);

        double[][] tails = waitTails(comparison);
        String[] tailNames = new String[WAIT_LIMITS.length];
        for (int i = 0; i < WAIT_LIMITS.length; i++) {
            tailNames[i] = i == 0 ? "Any wait\n(> 0 min)" : "More than\n" + Formatting.number(WAIT_LIMITS[i]) + " min";
        }
        BarChart tail = new BarChart("Patients who wait longer than ...",
                "Share of all patients whose total wait passed each limit, all days together", tailNames);
        for (int s = 0; s < comparison.size(); s++) {
            tail.addSeries(SHORT_NAMES[s], COLORS[s], tails[s]);
        }
        tail.setValueLabels(1, "%");
        tail.setAxisTitles("", "Patients (%)");
        charts.add(tail);

        BarChart idle = new BarChart("Idle time of the nurse and each doctor",
                "Share of the day (opening to the last patient leaving) spent idle, with 95% confidence intervals",
                new String[] {"Nurse", "Doctor 1", "Doctor 2", "Doctor 3"});
        for (int s = 0; s < comparison.size(); s++) {
            addSeries(idle, comparison, s, ClinicSimulation.IDLE_NURSE, ClinicSimulation.idleMeasure(1),
                    ClinicSimulation.idleMeasure(2), ClinicSimulation.idleMeasure(3));
        }
        idle.setAxisTitles("", "Idle time (% of the day)");
        charts.add(idle);
        return charts;
    }

    /**
     * Works out, for each clinic, the share of all patients (all days together)
     * whose total wait passed 0, 5, 10 and 20 minutes.
     *
     * @param comparison the three runs
     * @return shares in percent, [clinic][limit]
     */
    static double[][] waitTails(DoctorComparison comparison) {
        double[][] shares = new double[comparison.size()][WAIT_LIMITS.length];
        for (int s = 0; s < comparison.size(); s++) {
            double[] middle = comparison.getModel(s).getTotalWaitsMiddle();
            double[] elderly = comparison.getModel(s).getTotalWaitsElderly();
            int total = middle.length + elderly.length;
            for (int i = 0; i < WAIT_LIMITS.length; i++) {
                int over = 0;
                for (double w : middle) {
                    over += w > WAIT_LIMITS[i] + 1e-9 ? 1 : 0;
                }
                for (double w : elderly) {
                    over += w > WAIT_LIMITS[i] + 1e-9 ? 1 : 0;
                }
                shares[s][i] = total == 0 ? Double.NaN : 100.0 * over / total;
            }
        }
        return shares;
    }

    /**
     * Adds one clinic's measures to a bar chart as a series with 95% intervals.
     *
     * @param chart      the chart
     * @param comparison the three runs
     * @param scenario   the clinic
     * @param measures   one measure per category
     */
    private static void addSeries(BarChart chart, DoctorComparison comparison, int scenario, String... measures) {
        double[] values = new double[measures.length];
        double[] low = new double[measures.length];
        double[] high = new double[measures.length];
        for (int i = 0; i < measures.length; i++) {
            SummaryStatistics stats = comparison.get(scenario, measures[i]);
            values[i] = stats.getCount() == 0 ? Double.NaN : stats.getMean();
            low[i] = stats.getCount() >= 2 ? stats.getLower() : Double.NaN;
            high[i] = stats.getCount() >= 2 ? stats.getUpper() : Double.NaN;
        }
        chart.addSeries(SHORT_NAMES[scenario], COLORS[scenario], values, low, high);
    }

    /**
     * Describes a fall in a measure with its paired interval.
     *
     * @param reduction (2 doctors) - (this clinic), day by day
     * @param decimals  how many decimals to show
     * @param unit      the unit, e.g. "min"
     * @return text such as "0.60 min less (paired 95% CI 0.53 to 0.68)"
     */
    private static String changeText(SummaryStatistics reduction, int decimals, String unit) {
        double mean = reduction.getMean();
        String amount = Formatting.fixed(Math.abs(mean), decimals) + " " + unit + (mean >= 0 ? " less" : " more");
        if (reduction.getCount() < 2) {
            return amount;
        }
        String interval = " (paired 95% CI " + Formatting.fixed(reduction.getLower(), decimals) + " to "
                + Formatting.fixed(reduction.getUpper(), decimals) + " less";
        int direction = PairedComparison.direction(reduction);
        return amount + interval + (direction == PairedComparison.NO_DIFFERENCE ? ", not a clear change)" : ")");
    }

    /**
     * Writes one percentage measure for the three clinics.
     *
     * @param comparison the three runs
     * @param measure    a percentage measure
     * @return text such as "19.1% with 2 doctors, 1.4% if Doctor 3 sees middle-age only, 1.9% if ..."
     */
    private static String threeWay(DoctorComparison comparison, String measure) {
        return Formatting.fixed(comparison.get(0, measure).getMean(), 1) + "% with 2 doctors, "
                + Formatting.fixed(comparison.get(1, measure).getMean(), 1) + "% if Doctor 3 sees middle-age only, "
                + Formatting.fixed(comparison.get(2, measure).getMean(), 1) + "% if Doctor 3 sees elderly first";
    }

    /**
     * Writes a mean with its 95% interval in brackets.
     *
     * @param stats    the measure's statistics
     * @param decimals how many decimals to show
     * @return text such as "1.70 (1.47 to 1.92)"
     */
    private static String valueWithInterval(SummaryStatistics stats, int decimals) {
        String value = Formatting.grouped(stats.getMean(), decimals);
        if (stats.getCount() < 2) {
            return value;
        }
        return value + " (" + ResultRow.intervalText(stats, decimals) + ")";
    }

    /**
     * Writes a number with its sign (plain ASCII, so CSV files open anywhere).
     *
     * @param value    the number
     * @param decimals how many decimals to show
     * @return text such as "+0.60" or "-0.60"
     */
    private static String signed(double value, int decimals) {
        String text = Formatting.fixed(Math.abs(value), decimals);
        if (Double.isNaN(value) || Math.abs(value) < 0.5 * Math.pow(10, -decimals)) {
            return Double.isNaN(value) ? "-" : text;
        }
        return (value < 0 ? "-" : "+") + text;
    }
}
