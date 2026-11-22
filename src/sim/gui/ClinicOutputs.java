package sim.gui;

import java.awt.Color;
import java.util.ArrayList;
import java.util.List;

import sim.clinic.ClinicParameters;
import sim.clinic.ClinicRun;
import sim.clinic.ClinicSimulation;
import sim.clinic.DoctorRole;
import sim.core.Formatting;
import sim.core.ReplicationRunner;
import sim.core.SummaryStatistics;

/**
 * Turns the numbers of a clinic experiment into what the Clinic tab shows:
 * the answers in sentences, the rows of the results table, and the charts.
 * It only formats and compares; all simulation happens in
 * ClinicSimulation.
 */
final class ClinicOutputs {

    /**
     * Not used: this class only holds static methods.
     */
    private ClinicOutputs() {
    }

    /**
     * Writes the answers to questions 1 to 7 (and the extra statistics) in plain sentences.
     *
     * @param p      the inputs of the experiment
     * @param result the measures over all replications
     * @param model  the model that ran them (for the goodness-of-fit counts)
     * @return the text for the top of the Results tab
     */
    static String summary(ClinicParameters p, ReplicationRunner.Result result, ClinicSimulation model) {
        StringBuilder text = new StringBuilder();
        text.append("Clinic: ").append(p.getDoctorCount()).append(" doctors. Doctor 1 sees middle-age patients only; ")
                .append("Doctor 2 sees elderly patients first and helps with middle-age patients when none is waiting");
        if (p.getDoctorCount() > 2) {
            text.append(p.getDoctorCount() > 3 ? "; Doctors 3 to " + p.getDoctorCount() + " see " : "; Doctor 3 sees ")
                    .append(p.getExtraDoctorRole() == DoctorRole.MIDDLE_AGE_ONLY
                            ? "middle-age patients only" : "elderly patients first, then middle-age");
        }
        text.append(". Doors open for ").append(Formatting.number(p.getOpeningMinutes())).append(" min. ")
                .append(p.getReplications()).append(p.getReplications() == 1 ? " day" : " days")
                .append(" simulated, seed ").append(p.getSeed()).append(".\n\n");

        SummaryStatistics examMiddle = result.get(ClinicSimulation.EXAM_MIDDLE);
        SummaryStatistics examElderly = result.get(ClinicSimulation.EXAM_ELDERLY);
        text.append("Q1  Average exam time: middle-age ").append(Formatting.fixed(examMiddle.getMean(), 2)).append(" min")
                .append(Comparisons.intervalNote(examMiddle, 2)).append(", elderly ")
                .append(Formatting.fixed(examElderly.getMean(), 2)).append(" min").append(Comparisons.intervalNote(examElderly, 2))
                .append(". With the nurse's vitals: ")
                .append(Formatting.fixed(result.get(ClinicSimulation.VISIT_MIDDLE).getMean(), 2)).append(" and ")
                .append(Formatting.fixed(result.get(ClinicSimulation.VISIT_ELDERLY).getMean(), 2)).append(" min.\n");

        text.append("Q2  Average waiting time (nurse + doctor = total):\n");
        appendWaitLine(text, "middle-age", result, ClinicSimulation.WAIT_NURSE_MIDDLE, ClinicSimulation.WAIT_DOCTOR_MIDDLE,
                ClinicSimulation.WAIT_TOTAL_MIDDLE);
        appendWaitLine(text, "elderly", result, ClinicSimulation.WAIT_NURSE_ELDERLY, ClinicSimulation.WAIT_DOCTOR_ELDERLY,
                ClinicSimulation.WAIT_TOTAL_ELDERLY);
        appendWaitLine(text, "all patients", result, ClinicSimulation.WAIT_NURSE_ALL, ClinicSimulation.WAIT_DOCTOR_ALL,
                ClinicSimulation.WAIT_TOTAL_ALL);

        text.append("Q3  Longest queue in a day (average over the days; longest in any day): nurse ")
                .append(longestText(result.get(ClinicSimulation.MAX_QUEUE_NURSE))).append(", middle-age queue (Doctor 1's) ")
                .append(longestText(result.get(ClinicSimulation.MAX_QUEUE_MIDDLE))).append(", elderly queue (Doctor 2's) ")
                .append(longestText(result.get(ClinicSimulation.MAX_QUEUE_ELDERLY))).append(".\n");

        text.append("Q4  Chance of waiting: ").append(Formatting.fixed(result.get(ClinicSimulation.WAITED_NURSE).getMean(), 1))
                .append("% of patients waited for the nurse; ")
                .append(Formatting.fixed(result.get(ClinicSimulation.WAITED_MIDDLE).getMean(), 1)).append("% of middle-age and ")
                .append(Formatting.fixed(result.get(ClinicSimulation.WAITED_ELDERLY).getMean(), 1))
                .append("% of elderly patients waited for a doctor.\n");

        text.append("Q5  Idle time: nurse ").append(Formatting.fixed(result.get(ClinicSimulation.IDLE_NURSE).getMean(), 1)).append('%');
        for (int d = 1; d <= p.getDoctorCount(); d++) {
            text.append(", Doctor ").append(d).append(' ')
                    .append(Formatting.fixed(result.get(ClinicSimulation.idleMeasure(d)).getMean(), 1)).append('%');
        }
        text.append(" of the day (opening to the last patient leaving).\n");

        text.append("Q6  Nurse: ").append(Formatting.number(p.getNurseTimeMiddleAge())).append(" and ")
                .append(Formatting.number(p.getNurseTimeElderly()))
                .append(" min every time, so the simulated averages equal the theory exactly.\n");
        text.append("    ").append(Comparisons.matchSentence("Exam, middle-age", "min", examMiddle,
                p.getExamTimeMiddleAge().theoreticalMean(), 3, model.getExamMiddleFit(), "Table 2")).append('\n');
        text.append("    ").append(Comparisons.matchSentence("Exam, elderly", "min", examElderly,
                p.getExamTimeElderly().theoreticalMean(), 3, model.getExamElderlyFit(), "Table 3")).append('\n');
        double visitMiddleTheory = p.getNurseTimeMiddleAge() + p.getExamTimeMiddleAge().theoreticalMean();
        double visitElderlyTheory = p.getNurseTimeElderly() + p.getExamTimeElderly().theoreticalMean();
        SummaryStatistics visitMiddle = result.get(ClinicSimulation.VISIT_MIDDLE);
        SummaryStatistics visitElderly = result.get(ClinicSimulation.VISIT_ELDERLY);
        text.append("    Nurse + exam: middle-age ").append(Formatting.fixed(visitMiddle.getMean(), 3)).append(" against ")
                .append(Formatting.number(visitMiddleTheory)).append(" (").append(verdictWord(visitMiddle, visitMiddleTheory))
                .append("), elderly ").append(Formatting.fixed(visitElderly.getMean(), 3)).append(" against ")
                .append(Formatting.number(visitElderlyTheory)).append(" min (").append(verdictWord(visitElderly, visitElderlyTheory))
                .append(").\n");

        text.append("Q7  ").append(Comparisons.matchSentence("Time between arrivals", "min",
                result.get(ClinicSimulation.AVG_GAP), p.getTimeBetweenArrivals().theoreticalMean(), 3,
                model.getGapFit(), "Table 1")).append('\n');
        text.append("Q8  Answered on the \"2 vs 3 doctors\" tab: press \"Compare 2 and 3 doctors\" there.\n\n");

        SummaryStatistics left = result.get(ClinicSimulation.LEFT);
        long leftTotal = Math.round(left.getMean() * left.getCount());
        double expectedPatients = p.expectedPatientsPerDay();
        text.append("Extra  ").append(Formatting.fixed(result.get(ClinicSimulation.PATIENTS).getMean(), 1))
                .append(" patients a day (")
                .append(Double.isNaN(expectedPatients) ? "" : "theory " + Formatting.fixed(expectedPatients, 1) + "; ")
                .append(Formatting.fixed(result.get(ClinicSimulation.ELDERLY_SHARE).getMean(), 1))
                .append("% elderly). ").append(leftTotal).append(leftTotal == 1 ? " patient" : " patients")
                .append(" left without an exam in ").append(left.getCount()).append(left.getCount() == 1 ? " day" : " days")
                .append(" (").append(Formatting.fixed(result.get(ClinicSimulation.LEFT_SHARE).getMean(), 2))
                .append("% of middle-age patients). Doctor 2 did ")
                .append(Formatting.fixed(result.get(ClinicSimulation.HELPED).getMean(), 1))
                .append("% of the middle-age exams.\n");
        text.append("Extra  Time in clinic: middle-age ")
                .append(Formatting.fixed(result.get(ClinicSimulation.IN_CLINIC_MIDDLE).getMean(), 1)).append(" min, elderly ")
                .append(Formatting.fixed(result.get(ClinicSimulation.IN_CLINIC_ELDERLY).getMean(), 1))
                .append(" min. Patients who waited at all waited ")
                .append(Formatting.fixed(result.get(ClinicSimulation.WAIT_OF_WAITERS).getMean(), 2))
                .append(" min on average. The last patient left ")
                .append(Formatting.fixed(result.get(ClinicSimulation.OVERTIME).getMean(), 1))
                .append(" min after the doors closed, on average.");
        return text.toString();
    }

    /**
     * Writes one line of the waiting-time answer: nurse wait + doctor wait = total wait.
     *
     * @param text    where to write
     * @param who     the group of patients, e.g. "elderly"
     * @param result  the measures over all replications
     * @param nurse   the measure holding the nurse wait
     * @param doctor  the measure holding the doctor wait
     * @param total   the measure holding the total wait
     */
    private static void appendWaitLine(StringBuilder text, String who, ReplicationRunner.Result result,
            String nurse, String doctor, String total) {
        SummaryStatistics totalStats = result.get(total);
        text.append("      ").append(who).append(": ").append(Formatting.fixed(result.get(nurse).getMean(), 2))
                .append(" + ").append(Formatting.fixed(result.get(doctor).getMean(), 2)).append(" = ")
                .append(Formatting.fixed(totalStats.getMean(), 2)).append(" min")
                .append(Comparisons.intervalNote(totalStats, 2)).append('\n');
    }

    /**
     * Writes a longest-queue answer as "average (longest)", e.g. "1.50 (3)".
     *
     * @param stats each day's longest queue, across the days
     * @return the text
     */
    private static String longestText(SummaryStatistics stats) {
        return Formatting.fixed(stats.getMean(), 2) + " (" + Formatting.number(stats.getMax()) + ")";
    }

    /**
     * Writes the verdict of a comparison as a short phrase for a sentence.
     *
     * @param stats  the simulated measure
     * @param theory the theoretical value
     * @return "match", "differ" or "no interval"
     */
    private static String verdictWord(SummaryStatistics stats, double theory) {
        String verdict = Comparisons.verdict(stats, theory);
        if (verdict.isEmpty()) {
            return "no interval";
        }
        return verdict.equals("Match") ? "match" : "differ";
    }

    /**
     * Builds the rows of the results table: every measure, grouped by the question it answers.
     *
     * @param p      the inputs of the experiment
     * @param result the measures over all replications
     * @param model  the model that ran them
     * @return the rows, in display order
     */
    static List<ResultRow> rows(ClinicParameters p, ReplicationRunner.Result result, ClinicSimulation model) {
        List<ResultRow> rows = new ArrayList<>();
        Comparisons.addMatchRows(rows, "Q1, Q6", ClinicSimulation.EXAM_MIDDLE, result.get(ClinicSimulation.EXAM_MIDDLE),
                p.getExamTimeMiddleAge().theoreticalMean(), 3, "Chi-square fit: middle-age exam times", model.getExamMiddleFit());
        Comparisons.addMatchRows(rows, "Q1, Q6", ClinicSimulation.EXAM_ELDERLY, result.get(ClinicSimulation.EXAM_ELDERLY),
                p.getExamTimeElderly().theoreticalMean(), 3, "Chi-square fit: elderly exam times", model.getExamElderlyFit());
        Comparisons.addMatchRows(rows, "Q1, Q6", ClinicSimulation.VISIT_MIDDLE, result.get(ClinicSimulation.VISIT_MIDDLE),
                p.getNurseTimeMiddleAge() + p.getExamTimeMiddleAge().theoreticalMean(), 3, null, null);
        Comparisons.addMatchRows(rows, "Q1, Q6", ClinicSimulation.VISIT_ELDERLY, result.get(ClinicSimulation.VISIT_ELDERLY),
                p.getNurseTimeElderly() + p.getExamTimeElderly().theoreticalMean(), 3, null, null);
        String[] waits = {
            ClinicSimulation.WAIT_NURSE_MIDDLE, ClinicSimulation.WAIT_NURSE_ELDERLY, ClinicSimulation.WAIT_NURSE_ALL,
            ClinicSimulation.WAIT_DOCTOR_MIDDLE, ClinicSimulation.WAIT_DOCTOR_ELDERLY, ClinicSimulation.WAIT_DOCTOR_ALL,
            ClinicSimulation.WAIT_TOTAL_MIDDLE, ClinicSimulation.WAIT_TOTAL_ELDERLY, ClinicSimulation.WAIT_TOTAL_ALL
        };
        for (String wait : waits) {
            rows.add(row(result, "Q2", wait, 2, "", ""));
        }
        for (String queue : new String[] {ClinicSimulation.MAX_QUEUE_NURSE, ClinicSimulation.MAX_QUEUE_MIDDLE,
            ClinicSimulation.MAX_QUEUE_ELDERLY}) {
            rows.add(row(result, "Q3", queue, 2, "highest " + Formatting.number(result.get(queue).getMax()), ""));
        }
        for (String waited : new String[] {ClinicSimulation.WAITED_NURSE, ClinicSimulation.WAITED_MIDDLE,
            ClinicSimulation.WAITED_ELDERLY}) {
            rows.add(row(result, "Q4", waited, 1, "", ""));
        }
        rows.add(row(result, "Q5", ClinicSimulation.IDLE_NURSE, 1, "", ""));
        for (int d = 1; d <= p.getDoctorCount(); d++) {
            rows.add(row(result, "Q5", ClinicSimulation.idleMeasure(d), 1, "", ""));
        }
        Comparisons.addMatchRows(rows, "Q6", ClinicSimulation.NURSE_TIME_MIDDLE, result.get(ClinicSimulation.NURSE_TIME_MIDDLE),
                p.getNurseTimeMiddleAge(), 2, null, null);
        Comparisons.addMatchRows(rows, "Q6", ClinicSimulation.NURSE_TIME_ELDERLY, result.get(ClinicSimulation.NURSE_TIME_ELDERLY),
                p.getNurseTimeElderly(), 2, null, null);
        Comparisons.addMatchRows(rows, "Q7", ClinicSimulation.AVG_GAP, result.get(ClinicSimulation.AVG_GAP),
                p.getTimeBetweenArrivals().theoreticalMean(), 3, "Chi-square fit: time between arrivals", model.getGapFit());
        double expectedPatients = p.expectedPatientsPerDay();
        if (Double.isNaN(expectedPatients)) {
            rows.add(row(result, "Extra", ClinicSimulation.PATIENTS, 1, "", ""));
        } else {
            Comparisons.addMatchRows(rows, "Extra", ClinicSimulation.PATIENTS, result.get(ClinicSimulation.PATIENTS),
                    expectedPatients, 2, null, null);
        }
        Comparisons.addMatchRows(rows, "Extra", ClinicSimulation.ELDERLY_SHARE, result.get(ClinicSimulation.ELDERLY_SHARE),
                100 * p.getProbabilityElderly(), 2, "Chi-square fit: patient types", model.getTypeFit());
        rows.add(row(result, "Extra", ClinicSimulation.LEFT, 3, "", ""));
        rows.add(row(result, "Extra", ClinicSimulation.LEFT_SHARE, 3, "", ""));
        Comparisons.addMatchRows(rows, "Extra", "Impatient middle-age patients (%)", impatientShare(model),
                100 * p.getProbabilityImpatient(), 2, "Chi-square fit: impatient patients", model.getImpatienceFit());
        String[] extras = {
            ClinicSimulation.HELPED, ClinicSimulation.IN_CLINIC_MIDDLE, ClinicSimulation.IN_CLINIC_ELDERLY,
            ClinicSimulation.IN_CLINIC_ALL, ClinicSimulation.WAIT_OF_WAITERS, ClinicSimulation.AVG_QUEUE_NURSE,
            ClinicSimulation.AVG_QUEUE_MIDDLE, ClinicSimulation.AVG_QUEUE_ELDERLY, ClinicSimulation.DAY_LENGTH,
            ClinicSimulation.OVERTIME
        };
        int[] decimals = {1, 2, 2, 2, 2, 3, 3, 3, 1, 1};
        for (int i = 0; i < extras.length; i++) {
            rows.add(row(result, "Extra", extras[i], decimals[i], "", ""));
        }
        return rows;
    }

    /**
     * Turns the pooled impatience counts into a one-value statistic, so the
     * share of impatient patients can sit in the table like the other shares.
     *
     * @param model the model that ran the experiment
     * @return the pooled share of impatient middle-age patients, in percent (no interval)
     */
    private static SummaryStatistics impatientShare(ClinicSimulation model) {
        SummaryStatistics stats = new SummaryStatistics();
        if (model.getImpatienceFit().getTotal() > 0) {
            stats.add(100 * model.getImpatienceFit().getObservedShare(0));
        }
        return stats;
    }

    /**
     * Builds the table row of one measure.
     *
     * @param result   the measures over all replications
     * @param question the question tag
     * @param measure  the measure's name in the result
     * @param decimals how many decimals to show
     * @param theory   the theoretical value or limit, or empty
     * @param verdict  the result of the comparison, or empty
     * @return the row
     */
    private static ResultRow row(ReplicationRunner.Result result, String question, String measure, int decimals,
            String theory, String verdict) {
        return ResultRow.of(question, measure, result.get(measure), decimals, theory, verdict);
    }

    /**
     * Builds the charts of the Clinic tab.
     *
     * @param p        the inputs of the experiment
     * @param result   the measures over all replications
     * @param model    the model that ran them
     * @param shownRun the single day shown in the queue chart (day 1, or the replayed day)
     * @param runLabel how to name that day in subtitles, e.g. "Day 1"
     * @return the charts, in list order
     */
    static List<Chart> charts(ClinicParameters p, ReplicationRunner.Result result, ClinicSimulation model,
            ClinicRun shownRun, String runLabel) {
        List<Chart> charts = new ArrayList<>();
        charts.add(queueChart(shownRun, runLabel));

        String[] queues = {"Nurse", "Middle-age\n(Doctor 1)", "Elderly\n(Doctor 2)"};
        charts.add(intervalBars("Longest queue in a day",
                "Average over the days of each day's longest queue, with its 95% confidence interval", queues,
                result, new String[] {ClinicSimulation.MAX_QUEUE_NURSE, ClinicSimulation.MAX_QUEUE_MIDDLE,
                    ClinicSimulation.MAX_QUEUE_ELDERLY}, 2, "", "Patients waiting"));
        charts.add(intervalBars("Chance of waiting in each queue",
                "Share of patients who waited at all, with its 95% confidence interval",
                new String[] {"Nurse queue\n(all patients)", "Doctor queue\n(middle-age)", "Doctor queue\n(elderly)"},
                result, new String[] {ClinicSimulation.WAITED_NURSE, ClinicSimulation.WAITED_MIDDLE,
                    ClinicSimulation.WAITED_ELDERLY}, 1, "%", "Patients who waited (%)"));
        charts.add(waitsChart(result));

        HistogramChart waitHistogram = new HistogramChart("Waiting time by patient type",
                "All " + p.getReplications() + (p.getReplications() == 1 ? " day" : " days")
                        + ": share of each type's patients by total wait (nurse + doctor)",
                new String[] {"Middle-age", "Elderly"}, new Color[] {Chart.SERIES_BLUE, Chart.SERIES_ORANGE},
                new double[][] {model.getTotalWaitsMiddle(), model.getTotalWaitsElderly()}, 14, "min", "patients", true);
        waitHistogram.setAxisTitles("Total wait (min)", "Share of patients (%)");
        charts.add(waitHistogram);

        String[] servers = new String[p.getDoctorCount() + 1];
        String[] idle = new String[p.getDoctorCount() + 1];
        servers[0] = "Nurse";
        idle[0] = ClinicSimulation.IDLE_NURSE;
        for (int d = 1; d <= p.getDoctorCount(); d++) {
            servers[d] = "Doctor " + d;
            idle[d] = ClinicSimulation.idleMeasure(d);
        }
        charts.add(intervalBars("Idle time of the nurse and each doctor",
                "Share of the day (opening to the last patient leaving) spent idle, with its 95% confidence interval",
                servers, result, idle, 1, "%", "Idle time (% of the day)"));

        charts.add(Comparisons.fitChart("Time between arrivals: theory and simulation", "Minutes between arrivals",
                "gaps", model.getGapFit(), Chart.SERIES_AQUA));
        charts.add(Comparisons.fitChart("Middle-age exam time: theory and simulation", "Exam time (min)",
                "exams", model.getExamMiddleFit(), Chart.SERIES_BLUE));
        charts.add(Comparisons.fitChart("Elderly exam time: theory and simulation", "Exam time (min)",
                "exams", model.getExamElderlyFit(), Chart.SERIES_ORANGE));
        List<String> names = new ArrayList<>(List.of("Time between\narrivals", "Exam,\nmiddle-age", "Exam,\nelderly",
                "Nurse + exam,\nmiddle-age", "Nurse + exam,\nelderly"));
        List<SummaryStatistics> simulated = new ArrayList<>(List.of(result.get(ClinicSimulation.AVG_GAP),
                result.get(ClinicSimulation.EXAM_MIDDLE), result.get(ClinicSimulation.EXAM_ELDERLY),
                result.get(ClinicSimulation.VISIT_MIDDLE), result.get(ClinicSimulation.VISIT_ELDERLY)));
        List<Double> theory = new ArrayList<>(List.of(p.getTimeBetweenArrivals().theoreticalMean(),
                p.getExamTimeMiddleAge().theoreticalMean(), p.getExamTimeElderly().theoreticalMean(),
                p.getNurseTimeMiddleAge() + p.getExamTimeMiddleAge().theoreticalMean(),
                p.getNurseTimeElderly() + p.getExamTimeElderly().theoreticalMean()));
        double expectedPatients = p.expectedPatientsPerDay();
        if (!Double.isNaN(expectedPatients)) {
            names.add("Patients\nper day");
            simulated.add(result.get(ClinicSimulation.PATIENTS));
            theory.add(expectedPatients);
        }
        double[] theoryValues = new double[theory.size()];
        for (int i = 0; i < theoryValues.length; i++) {
            theoryValues[i] = theory.get(i);
        }
        charts.add(Comparisons.averagesChart(names.toArray(new String[0]),
                simulated.toArray(new SummaryStatistics[0]), theoryValues));
        return charts;
    }

    /**
     * Builds the stepped line chart of the three queues during one day.
     *
     * @param run      the day to show (its queue trace must have been kept)
     * @param runLabel how to name the day in the subtitle
     * @return the chart
     */
    private static Chart queueChart(ClinicRun run, String runLabel) {
        List<double[]> trace = run.getQueueTrace();
        double[] minute = new double[trace.size()];
        double[] nurse = new double[trace.size()];
        double[] middle = new double[trace.size()];
        double[] elderly = new double[trace.size()];
        for (int i = 0; i < trace.size(); i++) {
            minute[i] = trace.get(i)[0];
            nurse[i] = trace.get(i)[ClinicRun.TRACE_NURSE];
            middle[i] = trace.get(i)[ClinicRun.TRACE_MIDDLE];
            elderly[i] = trace.get(i)[ClinicRun.TRACE_ELDERLY];
        }
        LineChart chart = new LineChart("Queue lengths during one day",
                runLabel + ": patients waiting in each queue (patients being seen are not counted)", "Minute");
        chart.setStepped(true);
        chart.setWholeNumberAxis(true);
        chart.addSeries("Middle-age queue (Doctor 1)", Chart.SERIES_BLUE, minute, middle);
        chart.addSeries("Elderly queue (Doctor 2)", Chart.SERIES_ORANGE, minute, elderly);
        chart.addSeries("Nurse queue", Chart.SERIES_AQUA, minute, nurse);
        chart.setAxisTitles("Minutes after opening", "Patients waiting");
        return chart;
    }

    /**
     * Builds the grouped bar chart of the average waits: nurse queue, doctor
     * queue and both together, for each type of patient and for all patients.
     *
     * @param result the measures over all replications
     * @return the chart
     */
    private static Chart waitsChart(ReplicationRunner.Result result) {
        BarChart chart = new BarChart("Average waiting time by patient type",
                "Average wait in each queue, with its 95% confidence interval",
                new String[] {"Nurse queue", "Doctor queue", "Both queues"});
        addSeriesWithIntervals(chart, "Middle-age", Chart.SERIES_BLUE, result, ClinicSimulation.WAIT_NURSE_MIDDLE,
                ClinicSimulation.WAIT_DOCTOR_MIDDLE, ClinicSimulation.WAIT_TOTAL_MIDDLE);
        addSeriesWithIntervals(chart, "Elderly", Chart.SERIES_ORANGE, result, ClinicSimulation.WAIT_NURSE_ELDERLY,
                ClinicSimulation.WAIT_DOCTOR_ELDERLY, ClinicSimulation.WAIT_TOTAL_ELDERLY);
        addSeriesWithIntervals(chart, "All patients", Chart.SERIES_AQUA, result, ClinicSimulation.WAIT_NURSE_ALL,
                ClinicSimulation.WAIT_DOCTOR_ALL, ClinicSimulation.WAIT_TOTAL_ALL);
        chart.setValueLabels(2, "");
        chart.setAxisTitles("", "Average wait (min)");
        return chart;
    }

    /**
     * Builds a one-series bar chart of several measures, each with its 95% confidence interval.
     *
     * @param title      the chart's heading
     * @param subtitle   one line saying what is plotted
     * @param categories the name under each bar
     * @param result     the measures over all replications
     * @param measures   the measure of each bar
     * @param decimals   how many decimals the value labels show
     * @param suffix     text after each value label, e.g. "%"
     * @param yTitle     the title of the value axis
     * @return the chart
     */
    private static Chart intervalBars(String title, String subtitle, String[] categories, ReplicationRunner.Result result,
            String[] measures, int decimals, String suffix, String yTitle) {
        BarChart chart = new BarChart(title, subtitle, categories);
        addSeriesWithIntervals(chart, title, Chart.SERIES_BLUE, result, measures);
        chart.setValueLabels(decimals, suffix);
        chart.setAxisTitles("", yTitle);
        return chart;
    }

    /**
     * Adds one series of measures to a bar chart, each with its 95% confidence interval.
     *
     * @param chart    the chart to add to
     * @param name     the series name
     * @param color    the series colour
     * @param result   the measures over all replications
     * @param measures the measure of each category, in category order
     */
    private static void addSeriesWithIntervals(BarChart chart, String name, Color color, ReplicationRunner.Result result,
            String... measures) {
        double[] values = new double[measures.length];
        double[] low = new double[measures.length];
        double[] high = new double[measures.length];
        for (int i = 0; i < measures.length; i++) {
            SummaryStatistics stats = result.get(measures[i]);
            values[i] = stats.getMean();
            low[i] = stats.getCount() >= 2 ? stats.getLower() : Double.NaN;
            high[i] = stats.getCount() >= 2 ? stats.getUpper() : Double.NaN;
        }
        chart.addSeries(name, color, values, low, high);
    }
}
