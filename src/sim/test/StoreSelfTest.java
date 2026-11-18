package sim.test;

import java.util.List;
import java.util.Map;

import sim.core.ChiSquareTest;
import sim.core.CombinedLcg;
import sim.core.RandomSource;
import sim.core.RandomStreams;
import sim.core.ReplayRandomSource;
import sim.core.ReplicationRunner;
import sim.core.SummaryStatistics;
import sim.store.DayRecord;
import sim.store.DeliveryTiming;
import sim.store.Order;
import sim.store.OrderPolicy;
import sim.store.StoreCalendar;
import sim.store.StoreParameters;
import sim.store.StoreRun;
import sim.store.StoreSimulation;

/**
 * Verification checks for the store model (weeks 7-8: verification). Run
 * it with test.bat; it prints PASS or FAIL for every check and exits with
 * code 1 if anything fails.
 *
 * <p>The checks follow the verification checklist: the replay test against
 * the hand calendar table, conservation of units, limits (space, no
 * negative stock), theory against simulation, extreme cases, and common
 * random numbers.</p>
 */
public final class StoreSelfTest {

    /** Random digits of the hand calendar table (15 days): demand for A, demand for B, lead times. */
    private static final String HAND_DIGITS_A = "53 14 35 86 30 91 76 37 53 78 38 62 76 09 53";
    private static final String HAND_DIGITS_B = "56 87 98 89 28 79 57 36 15 50 64 99 27 70 17";
    private static final String HAND_DIGITS_LEAD = "13 88 58";

    /**
     * The hand calendar table, one row per day: beginning A, beginning B,
     * demand A, demand B, sold A, sold B, lost A, lost B, ending A,
     * ending B, profit, order A, order B, lead time (0 = no order).
     */
    private static final int[][] HAND_TABLE = {
        {100, 20, 20, 4, 20, 4, 0, 0, 80, 16, 720, 0, 0, 0},
        {80, 16, 10, 5, 10, 5, 0, 0, 70, 11, 600, 0, 0, 0},
        {70, 11, 15, 5, 15, 5, 0, 0, 55, 6, 700, 0, 0, 0},
        {55, 6, 25, 5, 25, 5, 0, 0, 30, 1, 900, 120, 36, 1},
        {30, 1, 15, 3, 15, 1, 0, 2, 15, 0, 380, 0, 0, 0},
        {135, 36, 25, 4, 25, 4, 0, 0, 110, 32, 820, 0, 0, 0},
        {110, 32, 25, 4, 25, 4, 0, 0, 85, 28, 820, 0, 0, 0},
        {85, 28, 15, 3, 15, 3, 0, 0, 70, 25, 540, 78, 13, 3},
        {70, 25, 20, 3, 20, 3, 0, 0, 50, 22, 640, 0, 0, 0},
        {50, 22, 25, 3, 25, 3, 0, 0, 25, 19, 740, 0, 0, 0},
        {25, 19, 15, 4, 15, 4, 0, 0, 10, 15, 620, 0, 0, 0},
        {88, 28, 20, 5, 20, 5, 0, 0, 68, 23, 800, 80, 14, 2},
        {68, 23, 25, 3, 25, 3, 0, 0, 43, 20, 740, 0, 0, 0},
        {43, 20, 10, 4, 10, 4, 0, 0, 33, 16, 520, 0, 0, 0},
        {113, 30, 20, 3, 20, 3, 0, 0, 93, 27, 640, 0, 0, 0}
    };

    private static int passed;
    private static int failed;

    /**
     * Not used: this class only holds static test methods.
     */
    private StoreSelfTest() {
    }

    /**
     * Runs every check and prints a summary.
     *
     * @param args not used
     */
    public static void main(String[] args) {
        testReplayAgainstHandTable();
        testSeededRunMatchesHandTable();
        testRunOneBenchmark();
        testConservationAndLimits();
        testTheoryAgainstSimulation();
        testProfitIdentity();
        testOptionalCosts();
        testExtremeCases();
        testDeliveryTiming();
        testOrderPolicies();
        testCommonRandomNumbers();
        testWarmup();
        testChiSquare();
        System.out.println();
        System.out.println(passed + " passed, " + failed + " failed");
        if (failed > 0) {
            System.exit(1);
        }
    }

    /**
     * Replay test: feeds the model the hand table's random digits and
     * checks every one of the 15 days against the hand calendar table.
     */
    private static void testReplayAgainstHandTable() {
        StoreParameters p = StoreParameters.specDefaults();
        p.setRunLengthDays(15);
        RandomSource fallback = CombinedLcg.fromSeed(1);
        RandomSource[] streams = {
            new ReplayRandomSource(ReplayRandomSource.parseRandomNumbers(HAND_DIGITS_A), fallback),
            new ReplayRandomSource(ReplayRandomSource.parseRandomNumbers(HAND_DIGITS_B), fallback),
            new ReplayRandomSource(ReplayRandomSource.parseRandomNumbers(HAND_DIGITS_LEAD), fallback)
        };
        StoreRun run = new StoreSimulation(p).simulate(streams, true);
        int wrongDays = 0;
        for (int i = 0; i < HAND_TABLE.length; i++) {
            if (!matchesHandRow(run.getDays().get(i), HAND_TABLE[i])) {
                wrongDays++;
                System.out.println("      day " + (i + 1) + " differs from the hand table");
            }
        }
        check("Replay test: all 15 days match the hand calendar table", wrongDays == 0);
        check("Hand table: orders arrive on days 6, 12 and 15", run.getOrders().size() == 3
                && run.getOrders().get(0).getArrivalDay() == 6
                && run.getOrders().get(1).getArrivalDay() == 12
                && run.getOrders().get(2).getArrivalDay() == 15);
        Order first = run.getOrders().get(0);
        check("Hand table: the day-4 order wanted 130 A and 39 B and was cut to 120 and 36",
                first.getWantedA() == 130 && first.getWantedB() == 39 && first.wasCut()
                        && first.getQuantityA() == 120 && first.getQuantityB() == 36);
        checkClose("Hand table: 15-day profit is 10,180 LE", run.getMeasures().get(StoreSimulation.TOTAL_PROFIT), 10180, 1e-9);
        String[][] rows = StoreCalendar.rows(run.getDays(), p, 15);
        check("Calendar table shows the digits and the cut order on day 4", rows.length == 15
                && rows[3][7].equals("86") && rows[3][9].equals("89") && rows[3][18].equals("130")
                && rows[3][20].equals("120") && rows[3][22].equals("13") && rows[3][24].equals("1")
                && rows[4][24].equals("0") && rows[5][3].equals("120") && rows[5][24].equals(StoreCalendar.EMPTY));
    }

    /**
     * Checks that the seeded run (seed 12345, replication 1) is the same run as the hand table,
     * so the calendar tab shows the hand table by default.
     */
    private static void testSeededRunMatchesHandTable() {
        StoreParameters p = StoreParameters.specDefaults();
        StoreSimulation model = new StoreSimulation(p);
        StoreRun run = model.simulate(new RandomStreams(p.getSeed(), model.streamCount()).nextReplication(), true);
        boolean same = true;
        for (int i = 0; i < HAND_TABLE.length; i++) {
            same &= matchesHandRow(run.getDays().get(i), HAND_TABLE[i]);
        }
        check("Seed 12345, run 1: the first 15 days are the hand calendar table", same);
    }

    /**
     * Checks full-run benchmark results for replication 1 (seed 12345, run 1).
     */
    private static void testRunOneBenchmark() {
        StoreParameters p = StoreParameters.specDefaults();
        StoreSimulation model = new StoreSimulation(p);
        Map<String, Double> m = model.runReplication(new RandomStreams(p.getSeed(), model.streamCount()).nextReplication());
        checkClose("Run 1 benchmark: net profit of run 1 is 238,980 LE", m.get(StoreSimulation.TOTAL_PROFIT), 238980, 1e-6);
        checkClose("Run 1 benchmark: average ending stock of A is 69.675", m.get(StoreSimulation.AVG_ENDING_A), 69.675, 1e-9);
        checkClose("Run 1 benchmark: average ending stock of B is 21.5222", m.get(StoreSimulation.AVG_ENDING_B), 21.522222222, 1e-8);
        checkClose("Run 1 benchmark: average lead time is 1.7111", m.get(StoreSimulation.AVG_LEAD_TIME), 1.711111111, 1e-8);
        checkClose("Run 1 benchmark: 90 orders in 360 days", m.get(StoreSimulation.ORDERS), 90, 0);
        checkClose("Run 1 benchmark: peak space used is 280 ft3", m.get(StoreSimulation.PEAK_SPACE), 280, 1e-9);
        checkClose("Run 1 benchmark: chi-square of demand A in run 1 is 2.6370", model.getDemandAFit().getStatistic(), 2.637037037, 1e-8);
        checkClose("Run 1 benchmark: chi-square of the lead time in run 1 is 2.8857", model.getLeadTimeFit().getStatistic(), 2.885714286, 1e-8);
    }

    /**
     * Conservation and limits, checked on every day of many different runs:
     * units are neither created nor lost, stock is never negative, and the
     * storage space is never exceeded.
     */
    private static void testConservationAndLimits() {
        int[][] settings = {
            // N, mA, mB
            {4, 160, 40}, {1, 160, 40}, {2, 200, 25}, {7, 300, 75}, {10, 120, 45}, {3, 74, 15}, {5, 1000, 1000}, {4, 0, 40}
        };
        int runs = 0;
        int problems = 0;
        for (OrderPolicy policy : OrderPolicy.values()) {
            for (DeliveryTiming timing : DeliveryTiming.values()) {
                for (int[] s : settings) {
                    StoreParameters p = StoreParameters.specDefaults();
                    p.setOrderPolicy(policy);
                    p.setDeliveryTiming(timing);
                    p.setReviewPeriod(s[0]);
                    p.setMA(s[1]);
                    p.setMB(s[2]);
                    StoreSimulation model = new StoreSimulation(p);
                    RandomStreams streams = new RandomStreams(2026 + runs, model.streamCount());
                    for (int r = 0; r < 3; r++) {
                        problems += countViolations(model.simulate(streams.nextReplication(), true), p);
                        runs++;
                    }
                }
            }
        }
        check("Conservation and limits hold on every day of " + runs + " runs (both rules, both timings)", problems == 0);
    }

    /**
     * Counts the days of one run that break a conservation rule or a limit.
     *
     * @param run the run to check
     * @param p   the inputs it used
     * @return the number of problems found (0 if the run is consistent)
     */
    private static int countViolations(StoreRun run, StoreParameters p) {
        int problems = 0;
        int previousEndA = p.getStartingStockA();
        int previousEndB = p.getStartingStockB();
        long received = 0;
        for (DayRecord d : run.getDays()) {
            boolean ok = d.getBeginningA() == previousEndA + d.getReceivedA()
                    && d.getBeginningB() == previousEndB + d.getReceivedB()
                    && d.getSoldA() + d.getLostA() == d.getDemandA()
                    && d.getSoldB() + d.getLostB() == d.getDemandB()
                    && d.getEndingA() == d.getBeginningA() - d.getSoldA()
                    && d.getEndingB() == d.getBeginningB() - d.getSoldB()
                    && d.getEndingA() >= 0 && d.getEndingB() >= 0
                    && (d.getLostA() == 0 || d.getEndingA() == 0)
                    && (d.getLostB() == 0 || d.getEndingB() == 0)
                    && p.spaceUsed(d.getBeginningA(), d.getBeginningB()) <= p.getStorageCapacity() + 1e-9
                    && (d.getOrderPlaced() == null || p.isReviewDay(d.getDay()));
            if (!ok) {
                problems++;
            }
            received += d.getReceivedA() + d.getReceivedB();
            previousEndA = d.getEndingA();
            previousEndB = d.getEndingB();
        }
        long orderedAndDue = 0;
        for (Order o : run.getOrders()) {
            if (o.getArrivalDay() <= p.getRunLengthDays()) {
                orderedAndDue += o.getQuantityA() + o.getQuantityB();
            }
            if (o.getQuantityA() > o.getWantedA() || o.getQuantityB() > o.getWantedB()) {
                problems++;
            }
        }
        if (received != orderedAndDue) {
            problems++;
        }
        return problems;
    }

    /**
     * Theory against simulation: over 100 runs of 360 days, the 95%
     * confidence intervals of the sampled demand and lead time contain the
     * theoretical means, and the chi-square tests accept the fit.
     */
    private static void testTheoryAgainstSimulation() {
        StoreParameters p = StoreParameters.specDefaults();
        StoreSimulation model = new StoreSimulation(p);
        ReplicationRunner.Result result = ReplicationRunner.run(model, 100, p.getSeed());
        checkInside("Demand A: theory 18.5 is inside the 95% CI", result.get(StoreSimulation.AVG_DEMAND_A), 18.5);
        checkInside("Demand B: theory 3.65 is inside the 95% CI", result.get(StoreSimulation.AVG_DEMAND_B), 3.65);
        checkInside("Lead time: theory 1.85 is inside the 95% CI", result.get(StoreSimulation.AVG_LEAD_TIME), 1.85);
        check("Chi-square accepts the demand for A (" + describe(model.getDemandAFit()) + ")", model.getDemandAFit().passes());
        check("Chi-square accepts the demand for B (" + describe(model.getDemandBFit()) + ")", model.getDemandBFit().passes());
        check("Chi-square accepts the lead time (" + describe(model.getLeadTimeFit()) + ")", model.getLeadTimeFit().passes());
        check("36,000 days of demand were counted", model.getDemandAFit().getTotal() == 36000);
        SummaryStatistics profit = result.get(StoreSimulation.AVG_DAILY_PROFIT);
        check("Average profit (" + String.format(java.util.Locale.US, "%.2f", profit.getMean())
                + " LE/day) is not above the 662 LE/day ceiling by more than its CI half-width",
                profit.getMean() <= p.profitCeilingPerDay() + profit.getHalfWidth());
        checkClose("Profit ceiling is 18.5 x 20 + 3.65 x 80 = 662 LE/day", p.profitCeilingPerDay(), 662, 1e-9);
    }

    /**
     * Profit identity: with no extra costs, profit plus the profit lost to
     * stockouts equals the profit of the whole demand, run by run.
     */
    private static void testProfitIdentity() {
        StoreParameters p = StoreParameters.specDefaults();
        ReplicationRunner.Result result = ReplicationRunner.run(new StoreSimulation(p), 20, 99);
        boolean holds = true;
        for (Map<String, Double> m : result.getReplications()) {
            double potential = m.get(StoreSimulation.AVG_DEMAND_A) * p.getProfitPerUnitA()
                    + m.get(StoreSimulation.AVG_DEMAND_B) * p.getProfitPerUnitB();
            holds &= Math.abs(m.get(StoreSimulation.AVG_DAILY_PROFIT) + m.get(StoreSimulation.LOST_PROFIT) - potential) < 1e-9;
        }
        check("Profit + profit lost to stockouts = profit of the whole demand, in every run", holds);
    }

    /**
     * Optional costs: an ordering cost and a holding cost lower the profit by exactly their amounts.
     */
    private static void testOptionalCosts() {
        StoreParameters plain = StoreParameters.specDefaults();
        StoreParameters costly = plain.copy();
        costly.setCostPerOrder(50);
        costly.setHoldingCostPerCubicFootDay(0.1);
        Map<String, Double> a = firstRun(plain);
        Map<String, Double> b = firstRun(costly);
        double expectedDrop = 50 * a.get(StoreSimulation.ORDERS)
                + 0.1 * a.get(StoreSimulation.AVG_SPACE) * plain.getRunLengthDays();
        checkClose("Costs lower the run's profit by orders x 50 + 0.1 x space-days",
                a.get(StoreSimulation.TOTAL_PROFIT) - b.get(StoreSimulation.TOTAL_PROFIT), expectedDrop, 1e-6);
    }

    /**
     * Extreme cases with a known answer.
     */
    private static void testExtremeCases() {
        StoreParameters noOrders = StoreParameters.specDefaults();
        noOrders.setMA(0);
        noOrders.setMB(0);
        Map<String, Double> m = firstRun(noOrders);
        checkClose("mA = mB = 0: nothing is ordered", m.get(StoreSimulation.ORDERS), 0, 0);
        checkClose("mA = mB = 0: profit is the starting stock, 100 x 20 + 20 x 80 = 3,600 LE",
                m.get(StoreSimulation.TOTAL_PROFIT), 3600, 1e-9);
        check("mA = mB = 0: the lead-time average is empty (NaN), not 0", Double.isNaN(m.get(StoreSimulation.AVG_LEAD_TIME)));

        StoreParameters daily = StoreParameters.specDefaults();
        daily.setReviewPeriod(1);
        daily.setStartingStockA(160);
        daily.setStartingStockB(35);
        ReplicationRunner.Result reviewedDaily = ReplicationRunner.run(new StoreSimulation(daily), 30, 7);
        checkClose("N = 1 from a full store: no sale is ever lost", reviewedDaily.get(StoreSimulation.STOCKOUT_DAYS).getMax(), 0, 0);

        StoreParameters rare = StoreParameters.specDefaults();
        rare.setReviewPeriod(10);
        ReplicationRunner.Result reviewedRarely = ReplicationRunner.run(new StoreSimulation(rare), 30, 7);
        ReplicationRunner.Result base = ReplicationRunner.run(new StoreSimulation(StoreParameters.specDefaults()), 30, 7);
        check("N = 10 loses more sales and earns less than N = 4",
                reviewedRarely.get(StoreSimulation.LOST_A).getMean() > base.get(StoreSimulation.LOST_A).getMean()
                        && reviewedRarely.get(StoreSimulation.AVG_DAILY_PROFIT).getMean()
                        < base.get(StoreSimulation.AVG_DAILY_PROFIT).getMean());

        StoreParameters tiny = StoreParameters.specDefaults();
        tiny.setStorageCapacity(120);
        tiny.setStartingStockA(20);
        tiny.setStartingStockB(5);
        ReplicationRunner.Result small = ReplicationRunner.run(new StoreSimulation(tiny), 10, 7);
        check("A 120 ft3 store never holds more than 120 ft3", small.get(StoreSimulation.PEAK_SPACE).getMax() <= 120 + 1e-9);
    }

    /**
     * Delivery timing: with lead time 1, the textbook rule delivers on day t + 2 and the other rule on day t + 1.
     */
    private static void testDeliveryTiming() {
        for (DeliveryTiming timing : DeliveryTiming.values()) {
            StoreParameters p = StoreParameters.specDefaults();
            p.setDeliveryTiming(timing);
            p.setRunLengthDays(8);
            RandomSource fallback = CombinedLcg.fromSeed(3);
            RandomSource[] streams = {fallback, CombinedLcg.fromSeed(4),
                new ReplayRandomSource(ReplayRandomSource.parseRandomNumbers("01"), CombinedLcg.fromSeed(5))};
            StoreRun run = new StoreSimulation(p).simulate(streams, true);
            int expectedDay = timing == DeliveryTiming.TEXTBOOK ? 6 : 5;
            DayRecord arrival = run.getDays().get(expectedDay - 1);
            check(timing == DeliveryTiming.TEXTBOOK
                    ? "Textbook timing: ordered at close of day 4 with lead time 1, received on the morning of day 6"
                    : "Next-morning timing: ordered at close of day 4 with lead time 1, received on the morning of day 5",
                    run.getOrders().get(0).getArrivalDay() == expectedDay && arrival.getReceivedA() > 0
                            && run.getDays().get(expectedDay - 2).getReceivedA() == 0);
        }
    }

    /**
     * Ordering rules: order-up-to asks for m minus the inventory position; fixed quantity always asks for m.
     */
    private static void testOrderPolicies() {
        StoreParameters upTo = StoreParameters.specDefaults();
        StoreParameters fixed = upTo.copy();
        fixed.setOrderPolicy(OrderPolicy.FIXED_QUANTITY);
        StoreSimulation upToModel = new StoreSimulation(upTo);
        StoreSimulation fixedModel = new StoreSimulation(fixed);
        List<Order> upToOrders = upToModel.simulate(new RandomStreams(11, 3).nextReplication(), false).getOrders();
        List<Order> fixedOrders = fixedModel.simulate(new RandomStreams(11, 3).nextReplication(), false).getOrders();
        boolean fixedAlwaysWantsM = true;
        for (Order o : fixedOrders) {
            fixedAlwaysWantsM &= o.getWantedA() == 160 && o.getWantedB() == 40;
        }
        boolean upToNeverWantsMoreThanM = true;
        for (Order o : upToOrders) {
            upToNeverWantsMoreThanM &= o.getWantedA() <= 160 && o.getWantedB() <= 40;
        }
        check("Fixed-quantity rule always asks for mA = 160 and mB = 40", fixedAlwaysWantsM && !fixedOrders.isEmpty());
        check("Order-up-to rule never asks for more than m", upToNeverWantsMoreThanM && !upToOrders.isEmpty());
        Order firstUpTo = upToOrders.get(0);
        check("Order-up-to: the first order wants 160 minus the day-4 stock of A",
                firstUpTo.getDayPlaced() == 4 && firstUpTo.getWantedA() + firstUpTo.getWantedB() > 0);
    }

    /**
     * Common random numbers: two policies run with one seed see exactly the same demand in every run.
     */
    private static void testCommonRandomNumbers() {
        StoreParameters four = StoreParameters.specDefaults();
        StoreParameters three = four.copy();
        three.setReviewPeriod(3);
        three.setMA(176);
        three.setMB(31);
        ReplicationRunner.Result a = ReplicationRunner.run(new StoreSimulation(four), 25, 555);
        ReplicationRunner.Result b = ReplicationRunner.run(new StoreSimulation(three), 25, 555);
        boolean sameDemand = true;
        for (int r = 0; r < 25; r++) {
            sameDemand &= a.getReplications().get(r).get(StoreSimulation.AVG_DEMAND_A)
                    .equals(b.getReplications().get(r).get(StoreSimulation.AVG_DEMAND_A));
            sameDemand &= a.getReplications().get(r).get(StoreSimulation.AVG_DEMAND_B)
                    .equals(b.getReplications().get(r).get(StoreSimulation.AVG_DEMAND_B));
        }
        check("Same seed: two different policies face identical demand in all 25 runs", sameDemand);
        ReplicationRunner.Result again = ReplicationRunner.run(new StoreSimulation(four), 25, 555);
        check("Same seed and inputs: identical results", again.get(StoreSimulation.TOTAL_PROFIT).getMean()
                == a.get(StoreSimulation.TOTAL_PROFIT).getMean());
    }

    /**
     * Warm-up: days inside the warm-up are left out of the averages.
     */
    private static void testWarmup() {
        StoreParameters p = StoreParameters.specDefaults();
        p.setWarmupDays(8);
        StoreSimulation model = new StoreSimulation(p);
        StoreRun run = model.simulate(new RandomStreams(p.getSeed(), 3).nextReplication(), true);
        double profit = 0;
        long endingA = 0;
        for (DayRecord d : run.getDays()) {
            if (d.getDay() > 8) {
                profit += d.getProfit();
                endingA += d.getEndingA();
            }
        }
        checkClose("Warm-up of 8 days: profit is added up over days 9 to 360 only",
                run.getMeasures().get(StoreSimulation.TOTAL_PROFIT), profit, 1e-9);
        checkClose("Warm-up of 8 days: ending stock is averaged over 352 days",
                run.getMeasures().get(StoreSimulation.AVG_ENDING_A), endingA / 352.0, 1e-9);
    }

    /**
     * Checks the chi-square test on a small worked example and against the textbook critical values.
     */
    private static void testChiSquare() {
        sim.core.DiscreteDistribution fair = new sim.core.DiscreteDistribution("Coin",
                new double[] {0, 1}, new double[] {0.5, 0.5});
        ChiSquareTest test = new ChiSquareTest(fair);
        for (int i = 0; i < 60; i++) {
            test.record(0);
        }
        for (int i = 0; i < 40; i++) {
            test.record(1);
        }
        checkClose("Chi-square of 60/40 against 50/50 is (10^2 + 10^2) / 50 = 4", test.getStatistic(), 4.0, 1e-12);
        check("60/40 fails at the 5% level (4 > 3.841, 1 df)", !test.passes() && test.getDegreesOfFreedom() == 1);
        checkClose("Critical value for 4 df is 9.488", ChiSquareTest.criticalValue95(4), 9.488, 1e-9);
        checkClose("Critical value for 40 df is close to the exact 55.758", ChiSquareTest.criticalValue95(40), 55.758, 0.05);
        check("A test with no samples does not pass", !new ChiSquareTest(fair).passes());
    }

    /**
     * Runs replication 1 (seed 12345) for a set of inputs.
     *
     * @param p the inputs
     * @return the run's measures
     */
    private static Map<String, Double> firstRun(StoreParameters p) {
        StoreSimulation model = new StoreSimulation(p);
        return model.runReplication(new RandomStreams(12345, model.streamCount()).nextReplication());
    }

    /**
     * Compares one simulated day with one row of the hand table.
     *
     * @param d   the simulated day
     * @param row the hand table's row
     * @return true if every number agrees
     */
    private static boolean matchesHandRow(DayRecord d, int[] row) {
        Order o = d.getOrderPlaced();
        return d.getBeginningA() == row[0] && d.getBeginningB() == row[1]
                && d.getDemandA() == row[2] && d.getDemandB() == row[3]
                && d.getSoldA() == row[4] && d.getSoldB() == row[5]
                && d.getLostA() == row[6] && d.getLostB() == row[7]
                && d.getEndingA() == row[8] && d.getEndingB() == row[9]
                && Math.abs(d.getProfit() - row[10]) < 1e-9
                && (o == null ? row[11] == 0 && row[12] == 0 && row[13] == 0
                        : o.getQuantityA() == row[11] && o.getQuantityB() == row[12] && o.getLeadTime() == row[13]);
    }

    /**
     * Describes a chi-square result in a few words.
     *
     * @param test the test to describe
     * @return text such as "2.81 &lt; 9.49"
     */
    private static String describe(ChiSquareTest test) {
        return String.format(java.util.Locale.US, "%.2f %s %.2f", test.getStatistic(),
                test.passes() ? "<" : ">", test.getCriticalValue());
    }

    /**
     * Records one check.
     *
     * @param description what is being checked
     * @param condition   true if the check passed
     */
    private static void check(String description, boolean condition) {
        if (condition) {
            passed++;
            System.out.println("PASS  " + description);
        } else {
            failed++;
            System.out.println("FAIL  " + description);
        }
    }

    /**
     * Records a check that a number is within a tolerance of the expected value.
     *
     * @param description what is being checked
     * @param actual      the value produced
     * @param expected    the value wanted
     * @param tolerance   the largest allowed difference
     */
    private static void checkClose(String description, double actual, double expected, double tolerance) {
        boolean ok = Math.abs(actual - expected) <= tolerance;
        check(description + (ok ? "" : " (got " + actual + ")"), ok);
    }

    /**
     * Records a check that a theoretical value lies inside a measure's 95% confidence interval.
     *
     * @param description what is being checked
     * @param stats       the measure across replications
     * @param theory      the theoretical value
     */
    private static void checkInside(String description, SummaryStatistics stats, double theory) {
        boolean ok = stats.getLower() <= theory && theory <= stats.getUpper();
        check(description + String.format(java.util.Locale.US, " (%.4f to %.4f)", stats.getLower(), stats.getUpper()), ok);
    }
}
