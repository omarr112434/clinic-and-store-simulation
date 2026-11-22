package sim.test;

import java.util.List;
import java.util.Map;

import sim.clinic.ClinicParameters;
import sim.clinic.ClinicSimulation;
import sim.clinic.DoctorComparison;
import sim.clinic.DoctorRole;
import sim.core.PairedComparison;
import sim.core.PilotStudy;
import sim.core.ReplicationRunner;
import sim.core.SummaryStatistics;
import sim.store.LevelSearch;
import sim.store.ReviewPeriodSweep;
import sim.store.StoreParameters;
import sim.store.StoreSimulation;

/**
 * Verification checks for the simulation experiments (output
 * analysis and comparing systems): the paired comparison, the pilot that
 * sets the number of replications, question 8 (2 versus 3 doctors),
 * question 5 (review period) and question 6 (order-up-to levels). Run it
 * with test.bat; it prints PASS or FAIL for every check and exits with code
 * 1 if anything fails.
 *
 * Every experiment is checked against plain runs of the models it is made
 * of, so the experiment code can only rearrange results, never change them.
 * 
 */
public final class ExperimentSelfTest {

    private static int passed;
    private static int failed;

    /**
     * Not used: this class only holds static test methods.
     */
    private ExperimentSelfTest() {
    }

    /**
     * Runs every check and prints a summary.
     *
     * @param args not used
     */
    public static void main(String[] args) {
        testPairedComparison();
        testSkippedReplications();
        testPilotStudy();
        testDoctorComparison();
        testReviewPeriodSweep();
        testLevelSearch();
        System.out.println();
        System.out.println(passed + " passed, " + failed + " failed");
        if (failed > 0) {
            System.exit(1);
        }
    }

    /**
     * The paired comparison on numbers worked out by hand.
     */
    private static void testPairedComparison() {
        double[] a = {5, 7, 9, 11};
        double[] b = {4, 5, 8, 9};
        SummaryStatistics d = PairedComparison.differences(a, b);
        // differences 1, 2, 1, 2: mean 1.5, S = 0.57735, t(3) = 3.182, half-width 3.182 x 0.57735 / 2 = 0.9186
        check("Paired differences of (5,7,9,11) and (4,5,8,9): mean 1.5, half-width 0.919",
                Math.abs(d.getMean() - 1.5) < 1e-12 && Math.abs(d.getHalfWidth() - 3.182 * Math.sqrt(1.0 / 3) / 2) < 1e-3);
        check("Interval 0.58 to 2.42 lies above 0, so A is higher", PairedComparison.direction(d) == PairedComparison.HIGHER
                && PairedComparison.direction(PairedComparison.differences(b, a)) == PairedComparison.LOWER);
        SummaryStatistics mixed = PairedComparison.differences(new double[] {1, -1, 2, -2}, new double[] {0, 0, 0, 0});
        check("Differences 1, -1, 2, -2 show no difference", PairedComparison.direction(mixed) == PairedComparison.NO_DIFFERENCE);
        SummaryStatistics withGap = PairedComparison.differences(new double[] {1, Double.NaN, 3}, new double[] {0, 5, 1});
        check("A pair with a missing value is skipped", withGap.getCount() == 2 && withGap.getMean() == 1.5);
        boolean refused = false;
        try {
            PairedComparison.differences(new double[] {1, 2}, new double[] {1});
        } catch (IllegalArgumentException e) {
            refused = true;
        }
        check("Pairing runs of different lengths is refused", refused);
    }

    /**
     * A run that skips R replications continues exactly where an R-replication run stopped.
     */
    private static void testSkippedReplications() {
        StoreSimulation model = new StoreSimulation(StoreParameters.specDefaults());
        ReplicationRunner.Result both = ReplicationRunner.run(model, 20, 777);
        ReplicationRunner.Result second = ReplicationRunner.run(model, 10, 777, 10);
        boolean same = true;
        for (int r = 0; r < 10; r++) {
            same &= both.getReplications().get(10 + r).get(StoreSimulation.TOTAL_PROFIT)
                    .equals(second.getReplications().get(r).get(StoreSimulation.TOTAL_PROFIT));
        }
        check("Skipping 10 replications gives replications 11-20 of the same seed (fresh numbers for a confirmation)", same);
    }

    /**
     * The pilot gives the R of the formula, from the first replications of the seed.
     */
    private static void testPilotStudy() {
        ClinicParameters clinic = ClinicParameters.specDefaults();
        PilotStudy pilot = PilotStudy.run(new ClinicSimulation(clinic), 10, clinic.getSeed(), ClinicSimulation.WAIT_TOTAL_ALL, 0.3);
        SummaryStatistics first10 = ReplicationRunner.run(new ClinicSimulation(clinic), 10, clinic.getSeed())
                .get(ClinicSimulation.WAIT_TOTAL_ALL);
        check("Clinic pilot: S0 of the first 10 days is 1.288 min, and R = 74 for +/- 0.3 min (100 days are enough)",
                Math.abs(pilot.getStandardDeviation() - first10.getStandardDeviation()) < 1e-12
                        && Math.abs(pilot.getStandardDeviation() - 1.288) < 0.001 && pilot.getReplicationsNeeded() == 74
                        && pilot.getReplicationsNeeded() == SummaryStatistics.replicationsNeeded(first10.getStandardDeviation(), 0.3, 10));
        double t = SummaryStatistics.tCritical95(73);
        check("R = 74 is the smallest R with R >= (t(R-1) x S0 / 0.3)^2",
                74 >= Math.pow(t * pilot.getStandardDeviation() / 0.3, 2)
                        && 73 < Math.pow(SummaryStatistics.tCritical95(72) * pilot.getStandardDeviation() / 0.3, 2));
        StoreParameters store = StoreParameters.specDefaults();
        PilotStudy storePilot = PilotStudy.run(new StoreSimulation(store), 10, store.getSeed(),
                StoreSimulation.AVG_DAILY_PROFIT, 1.5);
        check("Store pilot: S0 = 4.143 LE per day, R = 32 for +/- 1.5 LE per day (100 runs are enough)",
                Math.abs(storePilot.getStandardDeviation() - 4.143) < 0.001 && storePilot.getReplicationsNeeded() == 32);
        PilotStudy.Check clinicCheck = pilot.check(new ClinicSimulation(clinic), 100, clinic.getSeed());
        SummaryStatistics full = ReplicationRunner.run(new ClinicSimulation(clinic), 100, clinic.getSeed())
                .get(ClinicSimulation.WAIT_TOTAL_ALL);
        check("Second stage, clinic: 100 days reach +/- 0.229 min, inside the +/- 0.3 wanted (S = 1.154, which asks for 60 days)",
                Math.abs(clinicCheck.getHalfWidth() - full.getHalfWidth()) < 1e-12
                        && Math.abs(clinicCheck.getHalfWidth() - 0.229) < 0.0005 && clinicCheck.isPrecisionMet()
                        && Math.abs(clinicCheck.getStandardDeviation() - 1.154) < 0.0005
                        && clinicCheck.getReplicationsNeeded() == 60);
        PilotStudy tight = PilotStudy.run(new StoreSimulation(store), 10, store.getSeed(), StoreSimulation.AVG_DAILY_PROFIT,
                1.0);
        PilotStudy.Check storeCheck = tight.check(new StoreSimulation(store), 100, store.getSeed());
        check("Second stage, store, +/- 1 LE: the pilot asks for 69 runs, but 100 runs reach only +/- 1.323 because S is"
                + " 6.667, not 4.143, so the check asks for 174",
                tight.getReplicationsNeeded() == 69 && !storeCheck.isPrecisionMet()
                        && Math.abs(storeCheck.getHalfWidth() - 1.323) < 0.0005
                        && Math.abs(storeCheck.getStandardDeviation() - 6.667) < 0.0005
                        && storeCheck.getReplicationsNeeded() == 174
                        && storeCheck.getReplicationsNeeded() == SummaryStatistics
                                .replicationsNeeded(storeCheck.getStandardDeviation(), 1.0, 10));
        double demandSpread = Math.sqrt((20 * 20 * 32.75 + 80 * 80 * 0.5275) / 360);
        check("The profit's spread between runs is the spread of the year's demand: S = 6.667 LE per day against 6.77"
                + " from the variances of Tables 1 and 2 alone",
                Math.abs(storeCheck.getStandardDeviation() - demandSpread) < 0.1 * demandSpread);
        boolean refused = false;
        try {
            pilot.check(new ClinicSimulation(clinic), 1, clinic.getSeed());
        } catch (IllegalArgumentException e) {
            refused = true;
        }
        check("The check refuses R = 1 (an interval needs at least 2 replications)", refused);
    }

    /**
     * Question 8: three clinics, same patients, paired reductions.
     */
    private static void testDoctorComparison() {
        ClinicParameters base = ClinicParameters.specDefaults();
        base.setDoctorCount(4);
        ClinicParameters[] scenarios = DoctorComparison.scenarios(base);
        check("The three clinics: 2 doctors; 3 with Doctor 3 middle-age only; 3 with Doctor 3 elderly first"
                        + " (whatever the number of doctors on the left)",
                scenarios[0].getDoctorCount() == 2 && scenarios[1].getDoctorCount() == 3
                        && scenarios[1].getExtraDoctorRole() == DoctorRole.MIDDLE_AGE_ONLY
                        && scenarios[2].getDoctorCount() == 3 && scenarios[2].getExtraDoctorRole() == DoctorRole.ELDERLY_FIRST);

        ClinicParameters p = ClinicParameters.specDefaults();
        DoctorComparison comparison = DoctorComparison.run(p, null);
        ReplicationRunner.Result plain = ReplicationRunner.run(new ClinicSimulation(p), p.getReplications(), p.getSeed());
        check("The 2-doctor clinic of the comparison is exactly the Run of the Clinic tab",
                comparison.get(0, ClinicSimulation.WAIT_TOTAL_ALL).getMean() == plain.get(ClinicSimulation.WAIT_TOTAL_ALL).getMean());
        boolean samePatients = true;
        for (int s = 1; s < 3; s++) {
            for (int r = 0; r < p.getReplications(); r++) {
                Map<String, Double> a = comparison.getResult(0).getReplications().get(r);
                Map<String, Double> b = comparison.getResult(s).getReplications().get(r);
                samePatients &= a.get(ClinicSimulation.PATIENTS).equals(b.get(ClinicSimulation.PATIENTS))
                        && a.get(ClinicSimulation.ELDERLY_SHARE).equals(b.get(ClinicSimulation.ELDERLY_SHARE))
                        && a.get(ClinicSimulation.AVG_GAP).equals(b.get(ClinicSimulation.AVG_GAP));
            }
        }
        check("All three clinics see the same patients on every day (common random numbers)", samePatients);
        SummaryStatistics cut = comparison.reduction(2, ClinicSimulation.WAIT_TOTAL_ALL);
        check("Paired reduction = difference of the two means",
                Math.abs(cut.getMean() - (comparison.get(0, ClinicSimulation.WAIT_TOTAL_ALL).getMean()
                        - comparison.get(2, ClinicSimulation.WAIT_TOTAL_ALL).getMean())) < 1e-9);
        check(String.format(java.util.Locale.US,
                "Default inputs: average total wait 1.696 min with 2 doctors, 1.092 and 0.172 with 3 (got %.3f, %.3f, %.3f)",
                comparison.get(0, ClinicSimulation.WAIT_TOTAL_ALL).getMean(),
                comparison.get(1, ClinicSimulation.WAIT_TOTAL_ALL).getMean(),
                comparison.get(2, ClinicSimulation.WAIT_TOTAL_ALL).getMean()),
                Math.abs(comparison.get(0, ClinicSimulation.WAIT_TOTAL_ALL).getMean() - 1.696) < 0.0005
                        && Math.abs(comparison.get(1, ClinicSimulation.WAIT_TOTAL_ALL).getMean() - 1.092) < 0.0005
                        && Math.abs(comparison.get(2, ClinicSimulation.WAIT_TOTAL_ALL).getMean() - 0.172) < 0.0005);
        SummaryStatistics middleCut = comparison.reduction(1, ClinicSimulation.WAIT_TOTAL_ALL);
        check(String.format(java.util.Locale.US,
                "Both third doctors cut the wait for sure: paired intervals %.2f to %.2f and %.2f to %.2f min lie above 0",
                middleCut.getLower(), middleCut.getUpper(), cut.getLower(), cut.getUpper()),
                PairedComparison.direction(middleCut) == PairedComparison.HIGHER
                        && PairedComparison.direction(cut) == PairedComparison.HIGHER);
        SummaryStatistics paired = comparison.reduction(2, ClinicSimulation.WAIT_TOTAL_ALL);
        SummaryStatistics unpairedWidth = comparison.get(0, ClinicSimulation.WAIT_TOTAL_ALL);
        check("Pairing narrows the interval: the reduction's half-width is smaller than the 2-doctor mean's alone",
                paired.getHalfWidth() < unpairedWidth.getHalfWidth());
        check("The elderly-first Doctor 3 cuts the elderly wait (3.40 to 0.18 min) far more than the middle-age-only one",
                comparison.reduction(2, ClinicSimulation.WAIT_TOTAL_ELDERLY).getMean()
                        > 5 * comparison.reduction(1, ClinicSimulation.WAIT_TOTAL_ELDERLY).getMean());
    }

    /**
     * Question 5: the review-period sweep.
     */
    private static void testReviewPeriodSweep() {
        StoreParameters p = StoreParameters.specDefaults();
        ReviewPeriodSweep sweep = ReviewPeriodSweep.run(p, 1, 10, null);
        List<ReviewPeriodSweep.Point> points = sweep.getPoints();
        check("N = 1 to 10 run once each; the given N = 4 is the base with a change of exactly 0",
                points.size() == 10 && sweep.getBase().getReviewPeriod() == 4
                        && sweep.getBase().getVersusBase().getMean() == 0 && sweep.getBase().getVersusBase().getMax() == 0);
        StoreParameters two = p.copy();
        two.setReviewPeriod(2);
        ReplicationRunner.Result plain = ReplicationRunner.run(new StoreSimulation(two), p.getReplications(), p.getSeed());
        check("N = 2 in the sweep is exactly a Run with N = 2",
                sweep.find(2).getDailyProfit().getMean() == plain.get(StoreSimulation.AVG_DAILY_PROFIT).getMean());
        check("Paired change = difference of the means",
                Math.abs(sweep.find(2).getVersusBase().getMean()
                        - (sweep.find(2).getDailyProfit().getMean() - sweep.getBase().getDailyProfit().getMean())) < 1e-9);
        boolean sameDemand = true;
        for (ReviewPeriodSweep.Point point : points) {
            for (int r = 0; r < p.getReplications(); r++) {
                sameDemand &= point.getResult().getReplications().get(r).get(StoreSimulation.AVG_DEMAND_A)
                        .equals(sweep.getBase().getResult().getReplications().get(r).get(StoreSimulation.AVG_DEMAND_A));
            }
        }
        check("Every N faces the same demand on every run (common random numbers)", sameDemand);
        boolean shorterBetter = true;
        for (int n = 1; n <= 3; n++) {
            shorterBetter &= PairedComparison.direction(sweep.find(n).getVersusBase()) == PairedComparison.HIGHER;
        }
        boolean longerWorse = true;
        for (int n = 5; n <= 10; n++) {
            longerWorse &= PairedComparison.direction(sweep.find(n).getVersusBase()) == PairedComparison.LOWER;
        }
        check(String.format(java.util.Locale.US,
                "Default inputs: best N = 1 (662.45 LE per day, +2.09 on N = 4); N = 1-3 earn more, N = 5-10 less (got N = %d, %.2f)",
                sweep.getBest().getReviewPeriod(), sweep.getBest().getDailyProfit().getMean()),
                sweep.getBest().getReviewPeriod() == 1 && Math.abs(sweep.getBest().getDailyProfit().getMean() - 662.45) < 0.005
                        && Math.abs(sweep.getBest().getVersusBase().getMean() - 2.09) < 0.005 && shorterBetter && longerWorse);
        double breakEven = sweep.breakEvenOrderCost(sweep.find(1), p.getRunLengthDays());
        double expected = sweep.find(1).getVersusBase().getMean()
                / ((sweep.find(1).getResult().get(StoreSimulation.ORDERS).getMean()
                        - sweep.getBase().getResult().get(StoreSimulation.ORDERS).getMean()) / p.getRunLengthDays());
        check(String.format(java.util.Locale.US, "Break-even cost per order of N = 1 against N = 4: %.2f LE (2.09 LE a day / 0.75 more orders a day)",
                breakEven), Math.abs(breakEven - expected) < 1e-9 && Math.abs(breakEven - 2.79) < 0.01);
        int previous = 0;
        boolean monotone = true;
        for (int cost = 0; cost <= 300; cost++) {
            int n = sweep.bestForOrderCost(cost, p.getRunLengthDays()).getReviewPeriod();
            monotone &= n >= previous;
            previous = n;
        }
        check("Higher order cost leads to a longer optimal review period", monotone
                && sweep.bestForOrderCost(0, p.getRunLengthDays()) == sweep.getBest());
        StoreParameters seven = p.copy();
        seven.setReviewPeriod(7);
        check("A given N outside the range is added to the sweep", ReviewPeriodSweep.run(seven, 1, 3, null).getPoints().size() == 4
                && ReviewPeriodSweep.size(seven, 1, 3) == 4);
    }

    /**
     * Question 6: the level search with its confirmation.
     */
    private static void testLevelSearch() {
        StoreParameters p = StoreParameters.specDefaults();
        List<int[]> grid = LevelSearch.grid(p, 0, 300, 10, 0, 75, 5, true);
        boolean allFit = true;
        boolean hasGiven = false;
        for (int[] pair : grid) {
            boolean given = pair[0] == 160 && pair[1] == 40;
            hasGiven |= given;
            allFit &= given || LevelSearch.fits(p, pair[0], pair[1]);
        }
        check("Grid of the defaults: 256 pairs that fit in 300 ft3, plus the given 160/40 (320 ft3) = 257",
                grid.size() == 257 && allFit && hasGiven);
        check("180/30 needs exactly 300 ft3 and fits; 160/40 needs 320 and doesn't",
                LevelSearch.fits(p, 180, 30) && !LevelSearch.fits(p, 160, 40));

        LevelSearch search = LevelSearch.run(p, 0, 300, 10, 0, 75, 5, true, null);
        LevelSearch.Cell best = search.getBest();
        boolean isMaximum = true;
        for (LevelSearch.Cell cell : search.getCells()) {
            isMaximum &= cell.getDailyProfit().getMean() <= best.getDailyProfit().getMean();
        }
        check(String.format(java.util.Locale.US, "The screening's best pair has the highest mean: %d/%d, %.2f LE per day",
                best.getLevelA(), best.getLevelB(), best.getDailyProfit().getMean()),
                isMaximum && best.getLevelA() == 180 && best.getLevelB() == 30);

        StoreParameters bestInputs = p.copy();
        bestInputs.setMA(best.getLevelA());
        bestInputs.setMB(best.getLevelB());
        ReplicationRunner.Result plainBest = ReplicationRunner.run(new StoreSimulation(bestInputs), p.getReplications(), p.getSeed());
        ReplicationRunner.Result plainBase = ReplicationRunner.run(new StoreSimulation(p), p.getReplications(), p.getSeed());
        SummaryStatistics expected = PairedComparison.differences(plainBest, plainBase, StoreSimulation.AVG_DAILY_PROFIT);
        check("Screening difference = paired difference of two plain Runs (+0.77 LE per day)",
                Math.abs(search.getScreeningDifference().getMean() - expected.getMean()) < 1e-12
                        && Math.abs(expected.getMean() - 0.77) < 0.005);

        ReplicationRunner.Result freshBest = ReplicationRunner.run(new StoreSimulation(bestInputs), p.getReplications(),
                p.getSeed(), p.getReplications());
        check("The confirmation is runs 101-200 of the seed: fresh numbers the screening never used",
                search.getConfirmedBest().get(StoreSimulation.AVG_DAILY_PROFIT).getMean()
                        == freshBest.get(StoreSimulation.AVG_DAILY_PROFIT).getMean()
                        && search.getConfirmedBase().get(StoreSimulation.AVG_DAILY_PROFIT).getMean()
                                != search.getBase().getDailyProfit().getMean());
        SummaryStatistics confirmed = search.getConfirmedDifference();
        check(String.format(java.util.Locale.US,
                "Confirmed on fresh numbers: 180/30 earns %.2f LE per day more than 160/40 (paired 95%% CI %.2f to %.2f)",
                confirmed.getMean(), confirmed.getLower(), confirmed.getUpper()),
                PairedComparison.direction(confirmed) == PairedComparison.HIGHER && Math.abs(confirmed.getMean() - 0.65) < 0.005);

        boolean refused = false;
        try {
            LevelSearch.grid(p, 0, 300, 0, 0, 75, 5, true);
        } catch (IllegalArgumentException e) {
            refused = true;
        }
        boolean refusedRange = false;
        try {
            LevelSearch.grid(p, 200, 100, 10, 0, 75, 5, true);
        } catch (IllegalArgumentException e) {
            refusedRange = true;
        }
        check("A step of 0 and a range that runs backwards are refused", refused && refusedRange);
        LevelSearch.Cell top = search.getTop(1).get(0);
        check("The top of the sorted list is the best pair", top == best && search.getTop(5).size() == 5);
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
}
