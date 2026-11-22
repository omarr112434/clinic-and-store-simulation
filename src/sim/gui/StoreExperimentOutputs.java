package sim.gui;

import java.awt.Color;
import java.util.ArrayList;
import java.util.List;

import sim.core.Formatting;
import sim.core.PairedComparison;
import sim.core.SummaryStatistics;
import sim.store.LevelSearch;
import sim.store.ReviewPeriodSweep;
import sim.store.StoreParameters;
import sim.store.StoreSimulation;

/**
 * Turns the store experiments into the answer text, tables and charts of
 * the "Best N" (question 5) and "Best mA, mB" (question 6) tabs. Only
 * formatting: the runs are done by ReviewPeriodSweep and
 * LevelSearch.
 */
final class StoreExperimentOutputs {

    /** Column headings of the review-period table. */
    static final String[] SWEEP_COLUMNS = {
        "N (days)", "Daily profit (LE)", "95% CI", "Change vs given N (paired 95% CI)", "Verdict",
        "Lost A per day", "Lost B per day", "Orders per run", "Worth it while an order costs less than"
    };
    /** Column widths of the review-period table. */
    static final int[] SWEEP_WIDTHS = {70, 120, 140, 220, 90, 100, 100, 100, 230};
    /** Column headings of the level-search table. */
    static final String[] LEVEL_COLUMNS = {
        "Rank", "mA", "mB", "Space (ft3)", "Daily profit (LE)", "95% CI", "Change vs given levels (paired 95% CI)"
    };
    /** Column widths of the level-search table. */
    static final int[] LEVEL_WIDTHS = {60, 60, 60, 90, 130, 150, 260};

    /** Extra costs per order (LE) for which the best N is listed. */
    private static final double[] ORDER_COSTS = {0, 1, 2, 5, 10, 20, 50, 100};
    /** How many of the best level pairs the table lists. */
    private static final int TOP_ROWS = 15;
    /** Bin edges of the heatmap, as LE per day below the best pair. */
    private static final double[] BELOW_BEST = {100, 20, 5, 1};

    /**
     * Not used: this class only holds static methods.
     */
    private StoreExperimentOutputs() {
    }

    // ---------------------------------------------------------------- question 5

    /**
     * Writes the answer to question 5.
     *
     * @param sweep the review-period sweep
     * @param p     the inputs it was run with
     * @return the answer in sentences
     */
    static String sweepSummary(ReviewPeriodSweep sweep, StoreParameters p) {
        List<ReviewPeriodSweep.Point> points = sweep.getPoints();
        ReviewPeriodSweep.Point base = sweep.getBase();
        ReviewPeriodSweep.Point best = sweep.getBest();
        int days = p.getRunLengthDays();
        StringBuilder text = new StringBuilder();
        text.append("Q5  Review period N from ").append(points.get(0).getReviewPeriod()).append(" to ")
                .append(points.get(points.size() - 1).getReviewPeriod()).append(" days, with mA = ").append(p.getMA())
                .append(" and mB = ").append(p.getMB()).append(", ").append(p.getReplications())
                .append(" runs of ").append(days).append(" days for each N. Every N faces the same daily demand")
                .append(" (same seed ").append(p.getSeed()).append("), so each N is compared with N = ")
                .append(base.getReviewPeriod()).append(" day by day.\n\n");
        text.append("Highest average daily profit: N = ").append(best.getReviewPeriod()).append(", ")
                .append(Formatting.fixed(best.getDailyProfit().getMean(), 2)).append(" LE per day")
                .append(Comparisons.intervalNote(best.getDailyProfit(), 2));
        if (best != base) {
            text.append(", ").append(changeText(best.getVersusBase(), "N = " + base.getReviewPeriod()));
        }
        text.append(".\n");
        List<String> better = new ArrayList<>();
        List<String> worse = new ArrayList<>();
        for (ReviewPeriodSweep.Point point : points) {
            int direction = PairedComparison.direction(point.getVersusBase());
            String item = "N = " + point.getReviewPeriod() + " (" + signed(point.getVersusBase().getMean(), 2) + ")";
            if (point != base && direction == PairedComparison.HIGHER) {
                better.add(item);
            } else if (point != base && direction == PairedComparison.LOWER) {
                worse.add(item);
            }
        }
        text.append("Earn more than N = ").append(base.getReviewPeriod()).append(" (paired interval above 0): ")
                .append(better.isEmpty() ? "none" : String.join(", ", better)).append(".\n");
        text.append("Earn less: ").append(worse.isEmpty() ? "none" : String.join(", ", worse)).append(" LE per day.\n\n");

        ReviewPeriodSweep.Point last = points.get(points.size() - 1);
        text.append("Why: a store that reviews more often re-orders before it runs out, so it loses fewer sales.")
                .append(" Lost sales of A per day: ")
                .append(Formatting.fixed(points.get(0).getResult().get(StoreSimulation.LOST_A).getMean(), 3))
                .append(" at N = ").append(points.get(0).getReviewPeriod()).append(", ")
                .append(Formatting.fixed(base.getResult().get(StoreSimulation.LOST_A).getMean(), 3))
                .append(" at N = ").append(base.getReviewPeriod()).append(", ")
                .append(Formatting.fixed(last.getResult().get(StoreSimulation.LOST_A).getMean(), 3))
                .append(" at N = ").append(last.getReviewPeriod()).append(".\n");
        boolean costInInputs = p.getCostPerOrder() > 0;
        text.append("The catch: shorter review periods place more orders (")
                .append(Formatting.fixed(points.get(0).getResult().get(StoreSimulation.ORDERS).getMean(), 0))
                .append(" a run at N = ").append(points.get(0).getReviewPeriod()).append(" against ")
                .append(Formatting.fixed(base.getResult().get(StoreSimulation.ORDERS).getMean(), 0))
                .append(" at N = ").append(base.getReviewPeriod()).append("). ")
                .append(costInInputs ? "On top of the cost per order in the inputs, the best N for an extra cost per order of: "
                        : "The spec gives no cost per order (the input is 0). Best N if every order cost: ");
        List<String> byCost = new ArrayList<>();
        for (double cost : ORDER_COSTS) {
            byCost.add(Formatting.number(cost) + " LE: N = " + sweep.bestForOrderCost(cost, days).getReviewPeriod());
        }
        text.append(String.join("; ", byCost)).append(".\n\n");

        text.append("Answer: ");
        if (best == base) {
            text.append("no. N = ").append(base.getReviewPeriod()).append(" already earns the most of the periods tried.");
        } else {
            ReviewPeriodSweep.Point runnerUp = null;
            for (ReviewPeriodSweep.Point point : points) {
                if (point != best && point.getReviewPeriod() > best.getReviewPeriod()
                        && (runnerUp == null || point.getDailyProfit().getMean() > runnerUp.getDailyProfit().getMean())) {
                    runnerUp = point;
                }
            }
            text.append("yes. N = ").append(best.getReviewPeriod()).append(" earns ")
                    .append(Formatting.fixed(best.getVersusBase().getMean(), 2)).append(" LE more per day than N = ")
                    .append(base.getReviewPeriod()).append(" (")
                    .append(Formatting.fixed(100 * best.getVersusBase().getMean() / base.getDailyProfit().getMean(), 2))
                    .append("% more), because it almost never runs out.");
            if (runnerUp != null) {
                SummaryStatistics gap = sweep.versusBest(runnerUp);
                text.append(" N = ").append(runnerUp.getReviewPeriod()).append(" comes within ")
                        .append(Formatting.fixed(-gap.getMean(), 2)).append(" LE per day of it with fewer orders, so")
                        .append(" if ordering has any real cost, the longer period is the better buy (see the costs above).");
            }
            text.append(" Review periods longer than ").append(base.getReviewPeriod())
                    .append(" days lose money quickly.");
        }
        return text.toString();
    }

    /**
     * Builds the rows of the review-period table.
     *
     * @param sweep the review-period sweep
     * @param p     the inputs it was run with
     * @return one row per N
     */
    static String[][] sweepRows(ReviewPeriodSweep sweep, StoreParameters p) {
        List<String[]> rows = new ArrayList<>();
        for (ReviewPeriodSweep.Point point : sweep.getPoints()) {
            SummaryStatistics profit = point.getDailyProfit();
            boolean isBase = point == sweep.getBase();
            int direction = PairedComparison.direction(point.getVersusBase());
            double breakEven = sweep.breakEvenOrderCost(point, p.getRunLengthDays());
            rows.add(new String[] {
                point.getReviewPeriod() + (isBase ? " (given)" : ""),
                Formatting.grouped(profit.getMean(), 2),
                ResultRow.intervalText(profit, 2),
                isBase ? "-" : withInterval(point.getVersusBase(), 2),
                isBase ? "given" : direction == PairedComparison.HIGHER ? "Earns more"
                        : direction == PairedComparison.LOWER ? "Earns less" : "No clear change",
                Formatting.fixed(point.getResult().get(StoreSimulation.LOST_A).getMean(), 3),
                Formatting.fixed(point.getResult().get(StoreSimulation.LOST_B).getMean(), 3),
                Formatting.fixed(point.getResult().get(StoreSimulation.ORDERS).getMean(), 1),
                !Double.isNaN(breakEven) && breakEven > 0 ? Formatting.fixed(breakEven, 2) + " LE (extra)" : "-"
            });
        }
        return rows.toArray(new String[0][]);
    }

    /**
     * Builds the review-period charts.
     *
     * @param sweep the review-period sweep
     * @param p     the inputs it was run with
     * @return the charts, in the order of the chart picker
     */
    static List<Chart> sweepCharts(ReviewPeriodSweep sweep, StoreParameters p) {
        List<ReviewPeriodSweep.Point> points = sweep.getPoints();
        int count = points.size();
        String[] names = new String[count];
        double[] profit = new double[count];
        double[] low = new double[count];
        double[] high = new double[count];
        double[] change = new double[count];
        double[] changeLow = new double[count];
        double[] changeHigh = new double[count];
        double[] n = new double[count];
        double[] lostA = new double[count];
        double[] lostB = new double[count];
        for (int i = 0; i < count; i++) {
            ReviewPeriodSweep.Point point = points.get(i);
            names[i] = "N = " + point.getReviewPeriod() + (point == sweep.getBase() ? "\n(given)" : "");
            SummaryStatistics stats = point.getDailyProfit();
            profit[i] = stats.getMean();
            low[i] = stats.getCount() >= 2 ? stats.getLower() : Double.NaN;
            high[i] = stats.getCount() >= 2 ? stats.getUpper() : Double.NaN;
            SummaryStatistics versus = point.getVersusBase();
            change[i] = versus.getMean();
            boolean interval = versus.getCount() >= 2 && point != sweep.getBase();
            changeLow[i] = interval ? versus.getLower() : Double.NaN;
            changeHigh[i] = interval ? versus.getUpper() : Double.NaN;
            n[i] = point.getReviewPeriod();
            lostA[i] = point.getResult().get(StoreSimulation.LOST_A).getMean();
            lostB[i] = point.getResult().get(StoreSimulation.LOST_B).getMean();
        }
        List<Chart> charts = new ArrayList<>();
        BarChart profitChart = new BarChart("Average daily profit for each review period",
                "LE per day with 95% confidence intervals; the line is the given N = " + sweep.getBaseReviewPeriod(), names);
        profitChart.addSeries("Daily profit", Chart.SERIES_BLUE, profit, low, high);
        profitChart.setPointMode(true);
        profitChart.setReferenceLine(sweep.getBase().getDailyProfit().getMean(),
                "N = " + sweep.getBaseReviewPeriod() + ": " + Formatting.fixed(sweep.getBase().getDailyProfit().getMean(), 2));
        profitChart.setAxisTitles("Review period", "Average net profit (LE per day)");
        charts.add(profitChart);

        BarChart changeChart = new BarChart("Profit compared with N = " + sweep.getBaseReviewPeriod(),
                "Daily profit of each N minus that of N = " + sweep.getBaseReviewPeriod()
                        + ", day by day on the same demand (paired 95% intervals)", names);
        changeChart.addSeries("Change", Chart.SERIES_BLUE, change, changeLow, changeHigh);
        changeChart.setReferenceLine(0, "No change");
        changeChart.setAxisTitles("Review period", "Change in profit (LE per day)");
        charts.add(changeChart);

        LineChart lost = new LineChart("Lost sales per day for each review period",
                "Average units a day that customers wanted but the store didn't have", "Review period N (days)");
        lost.addSeries("Product A", Chart.SERIES_BLUE, n, lostA);
        lost.addSeries("Product B", Chart.SERIES_ORANGE, n, lostB);
        lost.setAxisTitles("Review period N (days)", "Lost sales (units per day)");
        charts.add(lost);

        double[] costs = new double[101];
        double[] bestN = new double[costs.length];
        for (int i = 0; i < costs.length; i++) {
            costs[i] = i;
            bestN[i] = sweep.bestForOrderCost(i, p.getRunLengthDays()).getReviewPeriod();
        }
        LineChart byCost = new LineChart("Best review period if ordering had a cost",
                "The N with the highest profit after paying a cost for every order (the spec gives no such cost)",
                "Cost per order (LE)");
        byCost.addSeries("Best N", Chart.SERIES_BLUE, costs, bestN);
        byCost.setStepped(true);
        byCost.setWholeNumberAxis(true);
        byCost.setAxisTitles("Cost per order (LE)", "Best review period N (days)");
        charts.add(byCost);
        return charts;
    }

    // ---------------------------------------------------------------- question 6

    /**
     * Writes the answer to question 6.
     *
     * @param search      the level search
     * @param p           the inputs it was run with
     * @param description the grid in words, e.g. "mA from 0 to 300 in steps of 10, ..."
     * @return the answer in sentences
     */
    static String levelSummary(LevelSearch search, StoreParameters p, String description) {
        LevelSearch.Cell best = search.getBest();
        LevelSearch.Cell base = search.getBase();
        int replications = p.getReplications();
        StringBuilder text = new StringBuilder();
        text.append("Q6  Order-up-to levels: ").append(description).append(": ").append(search.getCells().size())
                .append(" pairs with N = ").append(p.getReviewPeriod()).append(", ").append(replications)
                .append(" runs of ").append(p.getRunLengthDays()).append(" days each, the same demand for every pair")
                .append(" (seed ").append(p.getSeed()).append(").\n\n");
        text.append("1. Screening: the best pair is mA = ").append(best.getLevelA()).append(", mB = ").append(best.getLevelB())
                .append(" (").append(Formatting.number(space(p, best))).append(" ft3): ")
                .append(Formatting.fixed(best.getDailyProfit().getMean(), 2)).append(" LE per day");
        if (best != base) {
            text.append(", ").append(changeText(search.getScreeningDifference(),
                    base.getLevelA() + "/" + base.getLevelB()));
        }
        text.append(".\n");
        List<String> top = new ArrayList<>();
        for (LevelSearch.Cell cell : search.getTop(5)) {
            top.add(cell.getLevelA() + "/" + cell.getLevelB() + " " + Formatting.fixed(cell.getDailyProfit().getMean(), 2));
        }
        text.append("   Top five (mA/mB, LE per day): ").append(String.join("; ", top)).append(".\n");
        int near = 0;
        for (LevelSearch.Cell cell : search.getCells()) {
            near += best.getDailyProfit().getMean() - cell.getDailyProfit().getMean() <= 1 ? 1 : 0;
        }
        text.append("   ").append(near).append(near == 1 ? " pair earns" : " pairs earn")
                .append(" within 1 LE per day of the best: the top of the profit surface is flat (see the heatmap).\n\n");

        SummaryStatistics bestProfit = search.getConfirmedBest().get(StoreSimulation.AVG_DAILY_PROFIT);
        SummaryStatistics baseProfit = search.getConfirmedBase().get(StoreSimulation.AVG_DAILY_PROFIT);
        SummaryStatistics confirmed = search.getConfirmedDifference();
        text.append("2. Confirmation: picking the best of many noisy results favours a lucky pair, so ")
                .append(best.getLevelA()).append("/").append(best.getLevelB()).append(" and ")
                .append(base.getLevelA()).append("/").append(base.getLevelB())
                .append(" were run again on fresh random numbers (runs ").append(replications + 1).append(" to ")
                .append(2 * replications).append(" of the same seed, which the screening never used): ")
                .append(Formatting.fixed(bestProfit.getMean(), 2)).append(" against ")
                .append(Formatting.fixed(baseProfit.getMean(), 2)).append(" LE per day, ")
                .append(best == base ? "the same pair." : changeText(confirmed, base.getLevelA() + "/" + base.getLevelB()) + ".")
                .append('\n');
        if (best != base) {
            text.append("   Lost sales per day: A ")
                    .append(Formatting.fixed(search.getConfirmedBase().get(StoreSimulation.LOST_A).getMean(), 3)).append(" to ")
                    .append(Formatting.fixed(search.getConfirmedBest().get(StoreSimulation.LOST_A).getMean(), 3)).append(", B ")
                    .append(Formatting.fixed(search.getConfirmedBase().get(StoreSimulation.LOST_B).getMean(), 3)).append(" to ")
                    .append(Formatting.fixed(search.getConfirmedBest().get(StoreSimulation.LOST_B).getMean(), 3)).append(".");
            if (!base.fits()) {
                text.append(" The given levels need ").append(Formatting.number(space(p, base)))
                        .append(" ft3, more than the ").append(Formatting.number(p.getStorageCapacity()))
                        .append(" ft3 of the store, so every order is cut to fit, taking A and B down by the same share.");
            }
            text.append('\n');
        }
        text.append("\nAnswer: ");
        int direction = PairedComparison.direction(confirmed);
        if (best == base) {
            text.append("no. The given levels are already the best pair on this grid.");
        } else if (direction == PairedComparison.HIGHER) {
            text.append("yes. mA = ").append(best.getLevelA()).append(" and mB = ").append(best.getLevelB())
                    .append(" earn ").append(Formatting.fixed(confirmed.getMean(), 2)).append(" LE more per day than ")
                    .append(base.getLevelA()).append("/").append(base.getLevelB()).append(" (")
                    .append(Formatting.fixed(100 * confirmed.getMean() / baseProfit.getMean(), 2))
                    .append("%), and the gain holds on fresh random numbers. It is small next to what the review")
                    .append(" period changes (question 5).");
        } else {
            text.append("not clearly. The best pair of the screening (").append(best.getLevelA()).append("/")
                    .append(best.getLevelB()).append(") does not earn clearly more than the given levels on fresh")
                    .append(" random numbers, so its lead was mostly luck.");
        }
        return text.toString();
    }

    /**
     * Builds the rows of the level-search table: the best pairs, then the given levels if they are not among them.
     *
     * @param search the level search
     * @param p      the inputs it was run with
     * @return the rows
     */
    static String[][] levelRows(LevelSearch search, StoreParameters p) {
        List<LevelSearch.Cell> top = search.getTop(TOP_ROWS);
        List<String[]> rows = new ArrayList<>();
        for (int i = 0; i < top.size(); i++) {
            rows.add(levelRow(search, p, top.get(i), String.valueOf(i + 1)));
        }
        if (!top.contains(search.getBase())) {
            List<LevelSearch.Cell> all = search.getTop(search.getCells().size());
            rows.add(levelRow(search, p, search.getBase(), String.valueOf(all.indexOf(search.getBase()) + 1)));
        }
        return rows.toArray(new String[0][]);
    }

    /**
     * Builds one row of the level-search table.
     *
     * @param search the level search
     * @param p      the inputs
     * @param cell   the pair
     * @param rank   its rank in the screening
     * @return the row's cells
     */
    private static String[] levelRow(LevelSearch search, StoreParameters p, LevelSearch.Cell cell, String rank) {
        boolean isBase = cell == search.getBase();
        SummaryStatistics versus = search.versusBase(cell);
        return new String[] {
            rank + (isBase ? " (given)" : ""),
            String.valueOf(cell.getLevelA()),
            String.valueOf(cell.getLevelB()),
            Formatting.number(space(p, cell)) + (cell.fits() ? "" : " (too big)"),
            Formatting.grouped(cell.getDailyProfit().getMean(), 2),
            ResultRow.intervalText(cell.getDailyProfit(), 2),
            isBase ? "-" : withInterval(versus, 2)
        };
    }

    /**
     * Builds the level-search charts.
     *
     * @param search the level search
     * @param p      the inputs it was run with
     * @param levelsA every mA value of the grid, in increasing order
     * @param levelsB every mB value of the grid, in increasing order
     * @return the charts, in the order of the chart picker
     */
    static List<Chart> levelCharts(LevelSearch search, StoreParameters p, int[] levelsA, int[] levelsB) {
        List<Chart> charts = new ArrayList<>();
        double bestValue = search.getBest().getDailyProfit().getMean();
        String[] columns = new String[levelsA.length];
        for (int i = 0; i < levelsA.length; i++) {
            columns[i] = String.valueOf(levelsA[i]);
        }
        String[] rows = new String[levelsB.length];
        for (int i = 0; i < levelsB.length; i++) {
            rows[i] = String.valueOf(levelsB[i]);
        }
        double[][] values = new double[levelsB.length][levelsA.length];
        String[][] tips = new String[levelsB.length][levelsA.length];
        for (double[] row : values) {
            java.util.Arrays.fill(row, Double.NaN);
        }
        for (LevelSearch.Cell cell : search.getCells()) {
            int c = java.util.Arrays.binarySearch(levelsA, cell.getLevelA());
            int r = java.util.Arrays.binarySearch(levelsB, cell.getLevelB());
            if (c < 0 || r < 0) {
                continue;
            }
            values[r][c] = cell.getDailyProfit().getMean();
            tips[r][c] = "mA " + cell.getLevelA() + ", mB " + cell.getLevelB() + ":  "
                    + Formatting.fixed(cell.getDailyProfit().getMean(), 2) + " LE per day ("
                    + ResultRow.intervalText(cell.getDailyProfit(), 2) + ")"
                    + (cell.fits() ? "" : " | needs " + Formatting.number(space(p, cell)) + " ft3");
        }
        double[] thresholds = new double[BELOW_BEST.length];
        String[] binNames = new String[BELOW_BEST.length + 1];
        for (int i = 0; i < BELOW_BEST.length; i++) {
            thresholds[i] = bestValue - BELOW_BEST[i];
        }
        binNames[0] = "More than " + Formatting.number(BELOW_BEST[0]) + " LE below the best";
        for (int i = 1; i < BELOW_BEST.length; i++) {
            binNames[i] = Formatting.number(BELOW_BEST[i]) + " to " + Formatting.number(BELOW_BEST[i - 1]) + " LE below";
        }
        binNames[BELOW_BEST.length] = "Within " + Formatting.number(BELOW_BEST[BELOW_BEST.length - 1])
                + " LE of the best";
        HeatmapChart map = new HeatmapChart("Average daily profit for each pair of levels",
                "LE per day, coloured by how far below the best pair; blank pairs don't fit in "
                        + Formatting.number(p.getStorageCapacity()) + " ft3",
                columns, rows, values, tips, thresholds, HeatmapChart.BLUES, binNames);
        LevelSearch.Cell best = search.getBest();
        LevelSearch.Cell base = search.getBase();
        int bestColumn = java.util.Arrays.binarySearch(levelsA, best.getLevelA());
        int bestRow = java.util.Arrays.binarySearch(levelsB, best.getLevelB());
        if (bestColumn >= 0 && bestRow >= 0) {
            map.markCell(bestColumn, bestRow, "best " + best.getLevelA() + "/" + best.getLevelB());
        }
        int baseColumn = java.util.Arrays.binarySearch(levelsA, base.getLevelA());
        int baseRow = java.util.Arrays.binarySearch(levelsB, base.getLevelB());
        if (base != best && baseColumn >= 0 && baseRow >= 0) {
            map.markCell(baseColumn, baseRow, "given " + base.getLevelA() + "/" + base.getLevelB());
        }
        map.setAxisTitles("Order-up-to level of A, mA (units)", "Level of B, mB (units)");
        charts.add(map);

        List<LevelSearch.Cell> top = search.getTop(10);
        String[] names = new String[top.size()];
        double[] means = new double[top.size()];
        double[] low = new double[top.size()];
        double[] high = new double[top.size()];
        for (int i = 0; i < top.size(); i++) {
            LevelSearch.Cell cell = top.get(i);
            names[i] = cell.getLevelA() + "/" + cell.getLevelB() + (cell == search.getBase() ? "\n(given)" : "");
            means[i] = cell.getDailyProfit().getMean();
            low[i] = cell.getDailyProfit().getCount() >= 2 ? cell.getDailyProfit().getLower() : Double.NaN;
            high[i] = cell.getDailyProfit().getCount() >= 2 ? cell.getDailyProfit().getUpper() : Double.NaN;
        }
        BarChart topChart = new BarChart("The ten best pairs of levels",
                "Average daily profit with 95% confidence intervals (mA/mB); the line is the given "
                        + base.getLevelA() + "/" + base.getLevelB(), names);
        topChart.addSeries("Daily profit", Chart.SERIES_BLUE, means, low, high);
        topChart.setPointMode(true);
        topChart.setReferenceLine(base.getDailyProfit().getMean(),
                base.getLevelA() + "/" + base.getLevelB() + ": " + Formatting.fixed(base.getDailyProfit().getMean(), 2));
        topChart.setAxisTitles("mA/mB", "Average net profit (LE per day)");
        charts.add(topChart);

        SummaryStatistics bestProfit = search.getConfirmedBest().get(StoreSimulation.AVG_DAILY_PROFIT);
        SummaryStatistics baseProfit = search.getConfirmedBase().get(StoreSimulation.AVG_DAILY_PROFIT);
        BarChart confirm = new BarChart("Confirmation on fresh random numbers",
                "The screening's best pair against the given levels on runs it never used; paired difference "
                        + withInterval(search.getConfirmedDifference(), 2) + " LE per day",
                new String[] {"Given " + base.getLevelA() + "/" + base.getLevelB(),
                    "Best " + best.getLevelA() + "/" + best.getLevelB()});
        confirm.addSeries("Daily profit", Chart.SERIES_BLUE,
                new double[] {baseProfit.getMean(), bestProfit.getMean()},
                new double[] {baseProfit.getLower(), bestProfit.getLower()},
                new double[] {baseProfit.getUpper(), bestProfit.getUpper()});
        confirm.setPointMode(true);
        confirm.setValueLabels(2, "");
        confirm.setAxisTitles("", "Average net profit (LE per day)");
        charts.add(confirm);
        return charts;
    }

    /**
     * Calculates the space a pair of levels needs when fully stocked.
     *
     * @param p    the inputs (space per unit)
     * @param cell the pair
     * @return mA x space of A + mB x space of B, in ft3
     */
    private static double space(StoreParameters p, LevelSearch.Cell cell) {
        return cell.getLevelA() * p.getSpacePerUnitA() + cell.getLevelB() * p.getSpacePerUnitB();
    }

    /**
     * Describes a paired difference against a reference.
     *
     * @param difference (this) - (reference), replication by replication
     * @param reference  what it is compared with, e.g. "N = 4"
     * @return text such as "2.09 LE per day more than N = 4 (paired 95% CI 1.80 to 2.38)"
     */
    private static String changeText(SummaryStatistics difference, String reference) {
        double mean = difference.getMean();
        String text = Formatting.fixed(Math.abs(mean), 2) + " LE per day " + (mean >= 0 ? "more" : "less") + " than "
                + reference;
        if (difference.getCount() >= 2) {
            text += " (paired 95% CI " + signed(difference.getLower(), 2) + " to " + signed(difference.getUpper(), 2) + ")";
        }
        return text;
    }

    /**
     * Writes a mean with its 95% interval, signed.
     *
     * @param stats    the statistics of a difference
     * @param decimals how many decimals to show
     * @return text such as "+2.09 (+1.80 to +2.38)"
     */
    private static String withInterval(SummaryStatistics stats, int decimals) {
        String text = signed(stats.getMean(), decimals);
        if (stats.getCount() >= 2) {
            text += " (" + signed(stats.getLower(), decimals) + " to " + signed(stats.getUpper(), decimals) + ")";
        }
        return text;
    }

    /**
     * Writes a number with its sign.
     *
     * @param value    the number
     * @param decimals how many decimals to show
     * @return text such as "+2.09" or "-6.72"
     */
    private static String signed(double value, int decimals) {
        if (Double.isNaN(value)) {
            return "-";
        }
        String text = Formatting.fixed(Math.abs(value), decimals);
        if (Math.abs(value) < 0.5 * Math.pow(10, -decimals)) {
            return text;
        }
        return (value < 0 ? "-" : "+") + text;
    }
}
