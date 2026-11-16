package sim.test;

import java.util.LinkedHashMap;
import java.util.Map;

import sim.clinic.ClinicParameters;
import sim.core.CombinedLcg;
import sim.core.DiscreteDistribution;
import sim.core.RandomSource;
import sim.core.RandomStreams;
import sim.core.ReplayRandomSource;
import sim.core.ReplicationRunner;
import sim.core.SummaryStatistics;
import sim.store.DeliveryTiming;
import sim.store.StoreParameters;

/**
 * Verification checks for the shared simulation pieces (weeks 7-8:
 * verification). Run it with test.bat; it prints PASS or FAIL for every
 * check and exits with code 1 if anything fails.
 *
 * <p>The random-number reference values verify that the combined LCG
 * implementation follows L'Ecuyer's formula exactly.</p>
 */
public final class CoreSelfTest {

    private static int passed;
    private static int failed;

    /**
     * Not used: this class only holds static test methods.
     */
    private CoreSelfTest() {
    }

    /**
     * Runs every check and prints a summary.
     *
     * @param args not used
     */
    public static void main(String[] args) {
        testSpecDistributions();
        testInverseTransform();
        testDistributionValidation();
        testCombinedGenerator();
        testGeneratorUniformity();
        testSamplingFrequencies();
        testReplayMode();
        testStreams();
        testSummaryStatistics();
        testReplicationRunner();
        testParameters();
        System.out.println();
        System.out.println(passed + " passed, " + failed + " failed");
        if (failed > 0) {
            System.exit(1);
        }
    }

    /**
     * Checks the theoretical means and random-digit ranges of all six spec tables.
     */
    private static void testSpecDistributions() {
        ClinicParameters clinic = ClinicParameters.specDefaults();
        StoreParameters store = StoreParameters.specDefaults();
        checkClose("Clinic Table 1 mean = 6.65", clinic.getTimeBetweenArrivals().theoreticalMean(), 6.65, 1e-12);
        checkClose("Clinic Table 2 mean = 7.8", clinic.getExamTimeMiddleAge().theoreticalMean(), 7.8, 1e-12);
        checkClose("Clinic Table 3 mean = 10.9", clinic.getExamTimeElderly().theoreticalMean(), 10.9, 1e-12);
        checkClose("Store Table 1 mean = 18.5", store.getDemandA().theoreticalMean(), 18.5, 1e-12);
        checkClose("Store Table 2 mean = 3.65", store.getDemandB().theoreticalMean(), 3.65, 1e-12);
        checkClose("Store Table 3 mean = 1.85", store.getLeadTime().theoreticalMean(), 1.85, 1e-12);
        checkRanges("Clinic Table 1 digits", clinic.getTimeBetweenArrivals(), "01-15", "16-40", "41-70", "71-00");
        checkRanges("Clinic Table 2 digits", clinic.getExamTimeMiddleAge(), "01-20", "21-60", "61-00");
        checkRanges("Clinic Table 3 digits", clinic.getExamTimeElderly(), "01-20", "21-70", "71-00");
        checkRanges("Patient type digits", clinic.patientTypeDistribution(), "01-70", "71-00");
        checkRanges("Impatience digits", clinic.impatienceDistribution(), "01-20", "21-00");
        checkRanges("Store Table 1 digits", store.getDemandA(), "01-05", "06-15", "16-40", "41-70", "71-00");
        checkRanges("Store Table 2 digits", store.getDemandB(), "01-50", "51-85", "86-00");
        checkRanges("Store Table 3 digits", store.getLeadTime(), "01-40", "41-75", "76-00");
        checkClose("Cumulative 0.15 + 0.25 is exactly 0.40",
                clinic.getTimeBetweenArrivals().getCumulative(1), 0.40, 0);
    }

    /**
     * Checks inverse-transform sampling at the edges of every digit range.
     */
    private static void testInverseTransform() {
        DiscreteDistribution gaps = ClinicParameters.specDefaults().getTimeBetweenArrivals();
        checkClose("u = 0.01 gives 2", gaps.sample(0.01), 2, 0);
        checkClose("u = 0.15 gives 2 (edge of 01-15)", gaps.sample(0.15), 2, 0);
        checkClose("u = 0.1500001 gives 5", gaps.sample(0.1500001), 5, 0);
        checkClose("u = 0.40 gives 5 (edge of 16-40)", gaps.sample(0.40), 5, 0);
        checkClose("u = 0.71 gives 10", gaps.sample(0.71), 10, 0);
        checkClose("u = 1.00 (digits 00) gives 10", gaps.sample(1.0), 10, 0);
        check("digitsFor(0.15) = 15", gaps.digitsFor(0.15).equals("15"));
        check("digitsFor(1.00) = 00", gaps.digitsFor(1.0).equals("00"));
        check("digitsFor(0.40000001) = 41", gaps.digitsFor(0.40000001).equals("41"));
    }

    /**
     * Checks that invalid tables are refused with a clear message.
     */
    private static void testDistributionValidation() {
        checkThrows("Probabilities summing to 0.95 are refused", () ->
                new DiscreteDistribution("Test", new double[] {1, 2}, new double[] {0.5, 0.45}), "add up to 0.9500");
        checkThrows("A negative probability is refused", () ->
                new DiscreteDistribution("Test", new double[] {1, 2}, new double[] {1.2, -0.2}), "between 0 and 1");
        checkThrows("An empty table is refused", () ->
                new DiscreteDistribution("Test", new double[0], new double[0]), "at least one row");
        DiscreteDistribution thirds = new DiscreteDistribution("Thirds",
                new double[] {1, 2, 3}, new double[] {0.333, 0.333, 0.334});
        check("Three-decimal probabilities use 3-digit random numbers", thirds.randomDigitCount() == 3);
        check("3-digit range of row 2 is 334-666", thirds.digitRange(1).equals("334-666"));
    }

    /**
     * Checks the generator against known reference values for the textbook formula.
     */
    private static void testCombinedGenerator() {
        CombinedLcg generator = CombinedLcg.fromSeed(12345);
        double[] expected = {0.996102140596454, 0.4186696077636055, 0.8354924679812322,
            0.27393206920671553, 0.11705371362602601};
        boolean allMatch = true;
        for (double e : expected) {
            allMatch &= generator.nextUniform() == e;
        }
        check("Combined LCG matches the formula reference (first 5 numbers, seed 12345)", allMatch);
        CombinedLcg longRun = CombinedLcg.fromSeed(12345);
        double value = 0;
        for (int i = 0; i < 10000; i++) {
            value = longRun.nextUniform();
        }
        check("Combined LCG matches the formula reference (10,000th number)", value == 0.9011246904710302);
        CombinedLcg a = CombinedLcg.fromSeed(777);
        CombinedLcg b = CombinedLcg.fromSeed(777);
        boolean same = true;
        for (int i = 0; i < 1000; i++) {
            same &= a.nextUniform() == b.nextUniform();
        }
        check("The same seed repeats the same numbers", same);
        checkThrows("Seed 0 is refused", () -> new CombinedLcg(0, 5), "Seed 1");
    }

    /**
     * Frequency test (chi-square, 10 classes) and mean check on 100,000 numbers (week 5).
     */
    private static void testGeneratorUniformity() {
        CombinedLcg generator = CombinedLcg.fromSeed(2024);
        int n = 100_000;
        int[] counts = new int[10];
        double sum = 0;
        boolean inRange = true;
        for (int i = 0; i < n; i++) {
            double u = generator.nextUniform();
            inRange &= u > 0 && u < 1;
            counts[Math.min(9, (int) (u * 10))]++;
            sum += u;
        }
        double expected = n / 10.0;
        double chiSquare = 0;
        for (int c : counts) {
            chiSquare += (c - expected) * (c - expected) / expected;
        }
        check("Every number is strictly between 0 and 1", inRange);
        check("Chi-square frequency test passes (" + String.format(java.util.Locale.US, "%.2f", chiSquare)
                + " < 16.92 at alpha = 0.05, 9 df)", chiSquare < 16.92);
        checkClose("Mean of 100,000 numbers is close to 0.5", sum / n, 0.5, 0.005);
    }

    /**
     * Samples Table 1 100,000 times and checks the observed shares and the average gap.
     */
    private static void testSamplingFrequencies() {
        DiscreteDistribution gaps = ClinicParameters.specDefaults().getTimeBetweenArrivals();
        CombinedLcg generator = CombinedLcg.fromSeed(99);
        int n = 100_000;
        Map<Double, Integer> counts = new LinkedHashMap<>();
        double total = 0;
        for (int i = 0; i < n; i++) {
            double gap = gaps.sample(generator);
            counts.merge(gap, 1, Integer::sum);
            total += gap;
        }
        boolean sharesMatch = true;
        for (int row = 0; row < gaps.size(); row++) {
            double share = counts.getOrDefault(gaps.getValue(row), 0) / (double) n;
            sharesMatch &= Math.abs(share - gaps.getProbability(row)) < 0.01;
        }
        check("Observed shares of each gap are within 0.01 of Table 1", sharesMatch);
        checkClose("Average sampled gap is close to E[X] = 6.65", total / n, 6.65, 0.05);
    }

    /**
     * Checks replay mode: typed digits are read the textbook way and replayed in order.
     */
    private static void testReplayMode() {
        double[] numbers = ReplayRandomSource.parseRandomNumbers("15, 40 00\n71;0.375 5");
        check("Digits are read as 0.15 0.40 1.00 0.71 0.375 0.05", numbers.length == 6
                && numbers[0] == 0.15 && numbers[1] == 0.40 && numbers[2] == 1.0
                && numbers[3] == 0.71 && numbers[4] == 0.375 && numbers[5] == 0.05);
        DiscreteDistribution gaps = ClinicParameters.specDefaults().getTimeBetweenArrivals();
        ReplayRandomSource replay = new ReplayRandomSource(numbers, CombinedLcg.fromSeed(1));
        String sampled = "";
        for (int i = 0; i < 4; i++) {
            sampled += Math.round(gaps.sample(replay)) + " ";
        }
        check("Digits 15 40 00 71 give gaps 2 5 10 10", sampled.equals("2 5 10 10 "));
        replay.nextUniform();
        replay.nextUniform();
        check("Replay is used up after six numbers", replay.isExhausted() && replay.getReplayedCount() == 6);
        double next = replay.nextUniform();
        check("After the list, numbers come from the fallback", next > 0 && next < 1);
        checkThrows("A number above 100 is refused", () -> ReplayRandomSource.parseRandomNumbers("12 345"),
                "too many digits");
        checkThrows("Text is refused", () -> ReplayRandomSource.parseRandomNumbers("12 abc"), "not a random number");
    }

    /**
     * Checks that streams are reproducible, independent of each other, and match the expected seed sequence.
     */
    private static void testStreams() {
        RandomSource[] first = new RandomStreams(12345, 3).nextReplication();
        double[] expected = {0.5273811560251742, 0.13796037935029354, 0.344466945286696};
        boolean match = true;
        for (double e : expected) {
            match &= first[0].nextUniform() == e;
        }
        check("Stream seeding matches the expected sequence", match);
        RandomStreams one = new RandomStreams(42, 4);
        RandomStreams two = new RandomStreams(42, 4);
        boolean identical = true;
        for (int r = 0; r < 5; r++) {
            RandomSource[] a = one.nextReplication();
            RandomSource[] b = two.nextReplication();
            for (int k = 0; k < 4; k++) {
                for (int i = 0; i < 50; i++) {
                    identical &= a[k].nextUniform() == b[k].nextUniform();
                }
            }
        }
        check("Same seed, same replication: identical streams (common random numbers)", identical);
        RandomSource[] rep = new RandomStreams(42, 2).nextReplication();
        check("Two streams of one replication differ", rep[0].nextUniform() != rep[1].nextUniform());
    }

    /**
     * Checks the mean, standard deviation, t values, confidence interval and the replications formula.
     */
    private static void testSummaryStatistics() {
        SummaryStatistics stats = new SummaryStatistics();
        for (double x : new double[] {2, 4, 4, 4, 5, 5, 7, 9}) {
            stats.add(x);
        }
        stats.add(Double.NaN);
        checkClose("Mean of 2,4,4,4,5,5,7,9 is 5", stats.getMean(), 5, 1e-12);
        checkClose("Sample SD is sqrt(32/7)", stats.getStandardDeviation(), Math.sqrt(32.0 / 7), 1e-12);
        checkClose("95% half-width = 2.365 * S / sqrt(8)", stats.getHalfWidth(),
                2.365 * Math.sqrt(32.0 / 7) / Math.sqrt(8), 1e-12);
        check("A NaN value is skipped and counted", stats.getCount() == 8 && stats.getSkipped() == 1);
        checkClose("t(0.025, 10) = 2.228", SummaryStatistics.tCritical95(10), 2.228, 1e-9);
        checkClose("t(0.025, 35) close to exact 2.0301", SummaryStatistics.tCritical95(35), 2.0301, 0.001);
        checkClose("t(0.025, 100) close to exact 1.9840", SummaryStatistics.tCritical95(100), 1.9840, 0.001);
        checkClose("t(0.025, 1000) close to exact 1.9623", SummaryStatistics.tCritical95(1000), 1.9623, 0.001);
        check("S0 = 10, epsilon = 2 needs R = 99 (same as exact t)",
                SummaryStatistics.replicationsNeeded(10, 2, 10) == 99);
    }

    /**
     * Runs a toy model through the replication runner: the average of 50 gaps per replication.
     */
    private static void testReplicationRunner() {
        final DiscreteDistribution gaps = ClinicParameters.specDefaults().getTimeBetweenArrivals();
        ReplicationRunner.Model toy = new ReplicationRunner.Model() {
            /**
             * The toy model has one random input: the gaps.
             *
             * @return 1
             */
            @Override
            public int streamCount() {
                return 1;
            }

            /**
             * Averages 50 sampled gaps.
             *
             * @param streams the replication's single random stream
             * @return the measure "Average gap"
             */
            @Override
            public Map<String, Double> runReplication(RandomSource[] streams) {
                double total = 0;
                for (int i = 0; i < 50; i++) {
                    total += gaps.sample(streams[0]);
                }
                Map<String, Double> measures = new LinkedHashMap<>();
                measures.put("Average gap", total / 50);
                return measures;
            }
        };
        ReplicationRunner.Result result = ReplicationRunner.run(toy, 200, 12345);
        SummaryStatistics gapStats = result.get("Average gap");
        check("Runner made 200 replications", gapStats.getCount() == 200 && result.getReplications().size() == 200);
        check("The 95% CI of the average gap contains E[X] = 6.65 ("
                + String.format(java.util.Locale.US, "%.3f to %.3f", gapStats.getLower(), gapStats.getUpper()) + ")",
                gapStats.getLower() <= 6.65 && 6.65 <= gapStats.getUpper());
        ReplicationRunner.Result again = ReplicationRunner.run(toy, 200, 12345);
        check("Same seed gives the same result", again.get("Average gap").getMean() == gapStats.getMean());
    }

    /**
     * Checks that the spec defaults are valid and that bad inputs are refused with clear messages.
     */
    private static void testParameters() {
        ClinicParameters clinic = ClinicParameters.specDefaults();
        StoreParameters store = StoreParameters.specDefaults();
        checkNoThrow("Clinic spec defaults are valid", clinic::validate);
        checkNoThrow("Store spec defaults are valid", store::validate);
        ClinicParameters oneDoctor = clinic.copy();
        oneDoctor.setDoctorCount(1);
        checkThrows("One doctor is refused (nobody would see elderly patients)", oneDoctor::validate, "between 2 and");
        StoreParameters tooMuchStock = store.copy();
        tooMuchStock.setStartingStockA(250);
        checkThrows("Starting stock over 300 ft3 is refused", tooMuchStock::validate, "storage space");
        check("Store copy is independent", tooMuchStock.getStartingStockA() != store.getStartingStockA());
        check("Spec space: 160 A + 40 B needs 320 ft3", store.spaceUsed(160, 40) == 320);
        check("Review days with N = 4 are 4, 8, 12", store.isReviewDay(4) && store.isReviewDay(8)
                && store.isReviewDay(12) && !store.isReviewDay(5));
        check("Textbook timing: ordered day 4, lead time 2, arrives day 7",
                DeliveryTiming.TEXTBOOK.arrivalDay(4, 2) == 7);
        check("Next-morning timing: ordered day 4, lead time 1, arrives day 5",
                DeliveryTiming.NEXT_MORNING.arrivalDay(4, 1) == 5);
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
     * Records a check that a distribution's digit ranges are exactly as expected.
     *
     * @param description what is being checked
     * @param distribution the distribution to check
     * @param ranges      the expected range of each row
     */
    private static void checkRanges(String description, DiscreteDistribution distribution, String... ranges) {
        boolean ok = distribution.size() == ranges.length;
        StringBuilder actual = new StringBuilder();
        for (int i = 0; i < distribution.size(); i++) {
            actual.append(distribution.digitRange(i)).append(' ');
            ok &= i < ranges.length && distribution.digitRange(i).equals(ranges[i]);
        }
        check(description + (ok ? "" : " (got " + actual.toString().trim() + ")"), ok);
    }

    /**
     * Records a check that some code is refused with a message containing a phrase.
     *
     * @param description  what is being checked
     * @param action       the code that should fail
     * @param phrase       part of the expected error message
     */
    private static void checkThrows(String description, Runnable action, String phrase) {
        try {
            action.run();
            check(description + " (nothing was refused)", false);
        } catch (IllegalArgumentException e) {
            boolean ok = e.getMessage() != null && e.getMessage().contains(phrase);
            check(description + (ok ? "" : " (message was: " + e.getMessage() + ")"), ok);
        }
    }

    /**
     * Records a check that some code runs without being refused.
     *
     * @param description what is being checked
     * @param action      the code that should succeed
     */
    private static void checkNoThrow(String description, Runnable action) {
        try {
            action.run();
            check(description, true);
        } catch (IllegalArgumentException e) {
            check(description + " (refused: " + e.getMessage() + ")", false);
        }
    }
}
