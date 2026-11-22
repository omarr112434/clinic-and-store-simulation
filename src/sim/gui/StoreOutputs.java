package sim.gui;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import sim.core.Formatting;
import sim.core.ReplicationRunner;
import sim.core.SummaryStatistics;
import sim.store.DayRecord;
import sim.store.OrderPolicy;
import sim.store.StoreParameters;
import sim.store.StoreRun;
import sim.store.StoreSimulation;

/**
 * Turns the numbers of a store experiment into what the Store tab shows:
 * the answers in sentences, the rows of the results table, and the charts.
 * It only formats and compares; all simulation happens in
 * StoreSimulation.
 */
final class StoreOutputs {

    /**
     * Not used: this class only holds static methods.
     */
    private StoreOutputs() {
    }

    /**
     * Writes the answers to questions 1 to 4 (and the extra statistics) in plain sentences.
     *
     * @param p      the inputs of the experiment
     * @param result the measures over all replications
     * @param model  the model that ran them (for the goodness-of-fit counts)
     * @return the text for the top of the Results tab
     */
    static String summary(StoreParameters p, ReplicationRunner.Result result, StoreSimulation model) {
        int days = p.getRunLengthDays() - p.getWarmupDays();
        StringBuilder text = new StringBuilder();
        text.append("Policy: review every N = ").append(p.getReviewPeriod()).append(" days, mA = ").append(p.getMA())
                .append(", mB = ").append(p.getMB())
                .append(p.getOrderPolicy() == OrderPolicy.ORDER_UP_TO ? " (order-up-to levels). " : " (fixed order sizes). ")
                .append(p.getReplications()).append(p.getReplications() == 1 ? " run of " : " runs of ")
                .append(p.getRunLengthDays()).append(p.getRunLengthDays() == 1 ? " day" : " days")
                .append(p.getWarmupDays() > 0 ? " (first " + p.getWarmupDays() + " days left out)" : "")
                .append(", seed ").append(p.getSeed()).append(".\n\n");

        SummaryStatistics endingA = result.get(StoreSimulation.AVG_ENDING_A);
        SummaryStatistics endingB = result.get(StoreSimulation.AVG_ENDING_B);
        text.append("Q1  Average ending stock: A ").append(Formatting.fixed(endingA.getMean(), 2)).append(" units")
                .append(Comparisons.intervalNote(endingA, 2)).append(", B ").append(Formatting.fixed(endingB.getMean(), 2))
                .append(" units").append(Comparisons.intervalNote(endingB, 2)).append(".\n");

        SummaryStatistics dailyProfit = result.get(StoreSimulation.AVG_DAILY_PROFIT);
        SummaryStatistics runProfit = result.get(StoreSimulation.TOTAL_PROFIT);
        text.append("Q2  Average net profit: ").append(Formatting.grouped(dailyProfit.getMean(), 2)).append(" LE per day")
                .append(Comparisons.intervalNote(dailyProfit, 2)).append(", which is ").append(Formatting.grouped(runProfit.getMean(), 0))
                .append(" LE per run of ").append(days).append(" days. Demand alone allows at most ")
                .append(Formatting.grouped(p.profitCeilingPerDay(), 2)).append(" LE per day on average.\n");

        text.append("Q3  ").append(Comparisons.matchSentence("Demand for A", "units per day",
                result.get(StoreSimulation.AVG_DEMAND_A), p.getDemandA().theoreticalMean(), 3,
                model.getDemandAFit(), "Table 1")).append('\n');
        text.append("    ").append(Comparisons.matchSentence("Demand for B", "units per day",
                result.get(StoreSimulation.AVG_DEMAND_B), p.getDemandB().theoreticalMean(), 3,
                model.getDemandBFit(), "Table 2")).append('\n');
        text.append("Q4  ").append(Comparisons.matchSentence("Lead time", "days",
                result.get(StoreSimulation.AVG_LEAD_TIME), p.getLeadTime().theoreticalMean(), 3,
                model.getLeadTimeFit(), "Table 3")).append("\n\n");

        text.append("Extra  Lost sales: A ").append(Formatting.fixed(result.get(StoreSimulation.LOST_A).getMean(), 3))
                .append(" units per day (").append(Formatting.fixed(result.get(StoreSimulation.SERVICE_A).getMean(), 2))
                .append("% of demand met), B ").append(Formatting.fixed(result.get(StoreSimulation.LOST_B).getMean(), 3))
                .append(" (").append(Formatting.fixed(result.get(StoreSimulation.SERVICE_B).getMean(), 2))
                .append("% met). A sale was lost on ").append(Formatting.fixed(result.get(StoreSimulation.STOCKOUT_DAYS).getMean(), 2))
                .append("% of days, costing ").append(Formatting.fixed(result.get(StoreSimulation.LOST_PROFIT).getMean(), 2))
                .append(" LE per day.\n");
        text.append("Extra  Space: ").append(Formatting.fixed(result.get(StoreSimulation.AVG_SPACE).getMean(), 1))
                .append(" ft\u00b3 in use at close on average; the most ever used was ")
                .append(Formatting.number(result.get(StoreSimulation.PEAK_SPACE).getMax())).append(" of ")
                .append(Formatting.number(p.getStorageCapacity())).append(" ft\u00b3.\n");
        text.append("Extra  Orders: ").append(Formatting.fixed(result.get(StoreSimulation.ORDERS).getMean(), 1))
                .append(" per run, averaging ").append(Formatting.fixed(result.get(StoreSimulation.AVG_ORDER_A).getMean(), 1))
                .append(" units of A and ").append(Formatting.fixed(result.get(StoreSimulation.AVG_ORDER_B).getMean(), 1))
                .append(" of B.");
        return text.toString();
    }

    /**
     * Builds the rows of the results table: every measure, grouped by the question it answers.
     *
     * @param p      the inputs of the experiment
     * @param result the measures over all replications
     * @param model  the model that ran them
     * @return the rows, in display order
     */
    static List<ResultRow> rows(StoreParameters p, ReplicationRunner.Result result, StoreSimulation model) {
        List<ResultRow> rows = new ArrayList<>();
        int days = p.getRunLengthDays() - p.getWarmupDays();
        rows.add(row(result, "Q1", StoreSimulation.AVG_ENDING_A, 2, "", ""));
        rows.add(row(result, "Q1", StoreSimulation.AVG_ENDING_B, 2, "", ""));
        rows.add(row(result, "Q2", StoreSimulation.AVG_DAILY_PROFIT, 2,
                "max " + Formatting.grouped(p.profitCeilingPerDay(), 2), ""));
        rows.add(row(result, "Q2", StoreSimulation.TOTAL_PROFIT, 0,
                "max " + Formatting.grouped(p.profitCeilingPerDay() * days, 0), ""));
        Comparisons.addMatchRows(rows, "Q3", StoreSimulation.AVG_DEMAND_A, result.get(StoreSimulation.AVG_DEMAND_A),
                p.getDemandA().theoreticalMean(), 3, "Chi-square fit: demand for A", model.getDemandAFit());
        Comparisons.addMatchRows(rows, "Q3", StoreSimulation.AVG_DEMAND_B, result.get(StoreSimulation.AVG_DEMAND_B),
                p.getDemandB().theoreticalMean(), 3, "Chi-square fit: demand for B", model.getDemandBFit());
        Comparisons.addMatchRows(rows, "Q4", StoreSimulation.AVG_LEAD_TIME, result.get(StoreSimulation.AVG_LEAD_TIME),
                p.getLeadTime().theoreticalMean(), 3, "Chi-square fit: lead time", model.getLeadTimeFit());
        rows.add(row(result, "Extra", StoreSimulation.LOST_A, 3, "", ""));
        rows.add(row(result, "Extra", StoreSimulation.LOST_B, 3, "", ""));
        rows.add(row(result, "Extra", StoreSimulation.SERVICE_A, 2, "", ""));
        rows.add(row(result, "Extra", StoreSimulation.SERVICE_B, 2, "", ""));
        rows.add(row(result, "Extra", StoreSimulation.STOCKOUT_DAYS, 2, "", ""));
        rows.add(row(result, "Extra", StoreSimulation.LOST_PROFIT, 2, "", ""));
        rows.add(row(result, "Extra", StoreSimulation.AVG_SPACE, 1, "", ""));
        boolean withinSpace = result.get(StoreSimulation.PEAK_SPACE).getMax() <= p.getStorageCapacity() + 1e-9;
        rows.add(row(result, "Extra", StoreSimulation.PEAK_SPACE, 1,
                "max " + Formatting.number(p.getStorageCapacity()), withinSpace ? "Within limit" : "Over limit"));
        rows.add(row(result, "Extra", StoreSimulation.ORDERS, 1, "", ""));
        rows.add(row(result, "Extra", StoreSimulation.AVG_ORDER_A, 1, "", ""));
        rows.add(row(result, "Extra", StoreSimulation.AVG_ORDER_B, 1, "", ""));
        return rows;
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
        return ResultRow.of(question, measure.replace("ft3", "ft\u00b3"), result.get(measure), decimals, theory, verdict);
    }

    /**
     * Builds the charts of the Store tab.
     *
     * @param p        the inputs of the experiment
     * @param result   the measures over all replications
     * @param model    the model that ran them
     * @param shownRun the single run shown day by day (run 1, or the replayed run)
     * @param runLabel how to name that run in subtitles, e.g. "Run 1"
     * @return the charts, in list order
     */
    static List<Chart> charts(StoreParameters p, ReplicationRunner.Result result, StoreSimulation model,
            StoreRun shownRun, String runLabel) {
        List<Chart> charts = new ArrayList<>();
        List<DayRecord> days = shownRun.getDays();
        double[] dayNumbers = new double[days.size()];
        double[] endingA = new double[days.size()];
        double[] endingB = new double[days.size()];
        double[] space = new double[days.size()];
        double[] profit = new double[days.size()];
        double profitTotal = 0;
        for (int i = 0; i < days.size(); i++) {
            DayRecord day = days.get(i);
            dayNumbers[i] = day.getDay();
            endingA[i] = day.getEndingA();
            endingB[i] = day.getEndingB();
            space[i] = p.spaceUsed(day.getBeginningA(), day.getBeginningB());
            profit[i] = day.getProfit();
            profitTotal += day.getProfit();
        }

        LineChart stock = new LineChart("Ending stock over time",
                runLabel + ": units of each product in stock at close of business", "Day");
        stock.addSeries("A", Chart.SERIES_BLUE, dayNumbers, endingA);
        stock.addSeries("B", Chart.SERIES_ORANGE, dayNumbers, endingB);
        stock.setAxisTitles("Day", "Units in stock");
        charts.add(stock);

        LineChart spaceChart = new LineChart("Storage space used over time",
                runLabel + ": space taken at the start of each day, right after deliveries", "Day");
        spaceChart.addSeries("Space used (ft\u00b3)", Chart.SERIES_BLUE, dayNumbers, space);
        spaceChart.addReferenceLine(p.getStorageCapacity(),
                "Storage space: " + Formatting.number(p.getStorageCapacity()) + " ft\u00b3");
        spaceChart.setAxisTitles("Day", "Space used (ft\u00b3)");
        charts.add(spaceChart);

        HistogramChart dailyProfit = new HistogramChart("Daily net profit",
                runLabel + ": number of days at each level of net profit", profit, 6, "LE", "days");
        if (!days.isEmpty()) {
            dailyProfit.setMarker(profitTotal / days.size(), "mean " + Formatting.grouped(profitTotal / days.size(), 1));
        }
        dailyProfit.setAxisTitles("Net profit (LE per day)", "Days");
        charts.add(dailyProfit);

        if (p.getReplications() >= 2) {
            List<Map<String, Double>> replications = result.getReplications();
            double[] runProfits = new double[replications.size()];
            for (int r = 0; r < runProfits.length; r++) {
                runProfits[r] = replications.get(r).get(StoreSimulation.TOTAL_PROFIT);
            }
            HistogramChart perRun = new HistogramChart("Net profit per run",
                    "All " + runProfits.length + " runs: number of runs at each level of total net profit",
                    runProfits, 10, "LE", "runs");
            double mean = result.get(StoreSimulation.TOTAL_PROFIT).getMean();
            perRun.setMarker(mean, "mean " + Formatting.grouped(mean, 0));
            perRun.setAxisTitles("Net profit per run (LE)", "Runs");
            charts.add(perRun);
        }

        charts.add(Comparisons.fitChart("Demand for A: theory and simulation", "Units demanded per day", "days",
                model.getDemandAFit(), Chart.SERIES_BLUE));
        charts.add(Comparisons.fitChart("Demand for B: theory and simulation", "Units demanded per day", "days",
                model.getDemandBFit(), Chart.SERIES_ORANGE));
        charts.add(Comparisons.fitChart("Lead time: theory and simulation", "Lead time (days)", "orders",
                model.getLeadTimeFit(), Chart.SERIES_AQUA));
        charts.add(Comparisons.averagesChart(new String[] {"Demand for A", "Demand for B", "Lead time"},
                new SummaryStatistics[] {result.get(StoreSimulation.AVG_DEMAND_A), result.get(StoreSimulation.AVG_DEMAND_B),
                    result.get(StoreSimulation.AVG_LEAD_TIME)},
                new double[] {p.getDemandA().theoreticalMean(), p.getDemandB().theoreticalMean(),
                    p.getLeadTime().theoreticalMean()}));
        return charts;
    }
}
