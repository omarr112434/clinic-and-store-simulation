package sim.test;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import java.util.function.Consumer;

import sim.clinic.ClinicCalendar;
import sim.clinic.ClinicParameters;
import sim.clinic.ClinicRun;
import sim.clinic.ClinicSimulation;
import sim.clinic.DoctorRole;
import sim.clinic.Patient;
import sim.core.ChiSquareTest;
import sim.core.CombinedLcg;
import sim.core.DiscreteDistribution;
import sim.core.RandomSource;
import sim.core.RandomStreams;
import sim.core.ReplayRandomSource;
import sim.core.ReplicationRunner;
import sim.core.SummaryStatistics;

/**
 * Verification checks for the clinic model (weeks 7-8: verification). Run
 * it with test.bat; it prints PASS or FAIL for every check and exits with
 * code 1 if anything fails.
 *
 * <p>The checks follow the verification checklist: the replay test against
 * the hand calendar table, every queue rule checked patient by patient on
 * many different runs, Little's law, theory against simulation, extreme
 * cases, and common random numbers.</p>
 */
public final class ClinicSelfTest {

    /** Random digits of the hand calendar table (20 patients); the last gap digit brings patient 21. */
    private static final String HAND_DIGITS_GAP = "64 06 48 27 15 13 12 39 40 15 43 22 43 51 28 44 31 58 56 85";
    private static final String HAND_DIGITS_TYPE = "68 63 65 82 76 76 55 78 31 10 14 33 82 18 07 27 09 97 24 65";
    private static final String HAND_DIGITS_EXAM = "18 28 93 59 67 58 38 31 94 67 48 14 48 98 58 80 26 75 71 31";
    /** Only middle-age patients draw a leaving digit, so this list has 14 digits for the 14 middle-age patients. */
    private static final String HAND_DIGITS_LEAVE = "00 69 35 65 20 71 37 12 61 88 98 73 23 85";

    /**
     * The hand calendar table, one row per patient: arrival, elderly (1) or
     * middle-age (0), impatient (1 or 0), nurse start, nurse end, doctor
     * (0 = left without an exam), exam start (or the minute the patient
     * left), exam end (0 if they left), total wait.
     */
    private static final int[][] HAND_TABLE = {
        {0, 0, 0, 0, 2, 1, 2, 7, 0},
        {7, 0, 0, 7, 9, 1, 9, 16, 0},
        {9, 0, 0, 9, 11, 2, 11, 21, 0},
        {16, 1, 0, 16, 20, 2, 21, 31, 1},
        {21, 1, 0, 21, 25, 2, 31, 41, 6},
        {23, 1, 0, 25, 29, 2, 41, 51, 14},
        {25, 0, 0, 33, 35, 1, 35, 42, 8},
        {27, 1, 0, 29, 33, 2, 51, 61, 20},
        {32, 0, 1, 35, 37, 1, 42, 52, 8},
        {37, 0, 0, 37, 39, 1, 52, 62, 13},
        {39, 0, 0, 39, 41, 1, 62, 69, 21},
        {46, 0, 1, 46, 48, 0, 68, 0, 20},
        {51, 1, 0, 51, 55, 2, 61, 71, 6},
        {58, 0, 0, 58, 60, 1, 69, 79, 9},
        {65, 0, 0, 65, 67, 2, 71, 78, 4},
        {70, 0, 0, 70, 72, 2, 78, 88, 6},
        {77, 0, 0, 77, 79, 1, 79, 86, 0},
        {82, 1, 0, 82, 86, 2, 88, 103, 2},
        {89, 0, 0, 89, 91, 1, 91, 101, 0},
        {96, 0, 0, 96, 98, 1, 101, 108, 3}
    };

    /** Times are rounded to a millionth of a minute, so two times this close count as the same moment. */
    private static final double EPS = 1e-6;

    private static int passed;
    private static int failed;

    /**
     * Not used: this class only holds static test methods.
     */
    private ClinicSelfTest() {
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
        testRulesOnManyRuns();
        testMeasuresAgreeWithPatients();
        testQueueTrace();
        testFixedInputs();
        testTheoryAgainstSimulation();
        testExtremeCases();
        testThirdDoctor();
        testCommonRandomNumbers();
        testChiSquareCounts();
        testInputChecks();
        System.out.println();
        System.out.println(passed + " passed, " + failed + " failed");
        if (failed > 0) {
            System.exit(1);
        }
    }

    /**
     * Replay test: feeds the model the hand table's random digits and
     * checks every one of the 20 patients against the hand calendar table.
     */
    private static void testReplayAgainstHandTable() {
        ClinicParameters p = ClinicParameters.specDefaults();
        ClinicRun run = new ClinicSimulation(p).simulate(handStreams(), true);
        int wrongPatients = 0;
        for (int i = 0; i < HAND_TABLE.length; i++) {
            if (!matchesHandRow(run.getPatients().get(i), HAND_TABLE[i])) {
                wrongPatients++;
                System.out.println("      patient " + (i + 1) + " differs from the hand table");
            }
        }
        check("Replay test: all 20 patients match the hand calendar table", wrongPatients == 0);
        Patient p7 = run.getPatients().get(6);
        Patient p8 = run.getPatients().get(7);
        check("Hand table: elderly patient 8 (came at 27) sees the nurse before middle-age patient 7 (came at 25)",
                p8.getNurseStart() == 29 && p7.getNurseStart() == 33);
        Patient p11 = run.getPatients().get(10);
        Patient p13 = run.getPatients().get(12);
        check("Hand table: at minute 61 Doctor 2 takes elderly patient 13, not middle-age patient 11 who has waited since 41",
                p13.getDoctor() == 2 && p13.getExamStart() == 61 && p11.getDoctor() == 1 && p11.getExamStart() == 62);
        Patient p9 = run.getPatients().get(8);
        Patient p12 = run.getPatients().get(11);
        check("Hand table: impatient patient 9 is called after 5 minutes; impatient patient 12 leaves at 68 after 20",
                p9.isImpatient() && !p9.hasLeft() && p9.getDoctorWait() == 5
                        && p12.isImpatient() && p12.hasLeft() && p12.getLeftTime() == 68);
        Patient p17 = run.getPatients().get(16);
        check("Hand table: patient 17 leaves the nurse at 79, the minute Doctor 1 gets free, and waits 0 minutes",
                p17.getNurseEnd() == 79 && p17.getExamStart() == 79 && p17.getDoctorWait() == 0);

        String[] columns = ClinicCalendar.columns(2);
        String[][] rows = ClinicCalendar.rows(run.getPatients(), p, 20);
        check("Calendar table: 23 columns and 20 rows; patient 1 has no gap digits", columns.length == 23
                && rows.length == 20 && rows[0][1].equals(ClinicCalendar.EMPTY) && rows[0][3].equals("0"));
        check("Calendar table: patient 12 shows leaving digits 12, impatient, left at 68, empty doctor columns",
                rows[11][6].equals("12") && rows[11][7].equals("Yes") && rows[11][20].equals("68")
                        && rows[11][13].isEmpty() && rows[11][16].isEmpty() && rows[11][19].equals("20"));
        check("Calendar table: elderly patient 4 has no leaving digits and Doctor 2's columns read 21 / 10 / 31",
                rows[3][6].equals(ClinicCalendar.EMPTY) && rows[3][13].isEmpty() && rows[3][16].equals("21")
                        && rows[3][17].equals("10") && rows[3][18].equals("31") && rows[3][12].equals("59"));
    }

    /**
     * Checks that the seeded run (seed 64346, replication 1) is the same run
     * as the hand table, so the Patients tab shows the hand table by default.
     */
    private static void testSeededRunMatchesHandTable() {
        ClinicParameters p = ClinicParameters.specDefaults();
        ClinicSimulation model = new ClinicSimulation(p);
        ClinicRun run = model.simulate(new RandomStreams(p.getSeed(), model.streamCount()).nextReplication(), true);
        boolean same = p.getSeed() == 64346;
        for (int i = 0; i < HAND_TABLE.length; i++) {
            same &= matchesHandRow(run.getPatients().get(i), HAND_TABLE[i]);
        }
        check("Seed 64346 (the default), run 1: the first 20 patients are the hand calendar table", same);
    }

    /**
     * Checks full-day benchmark results for replication 1 (seed 64346, run 1),
     * for 2 doctors and for both roles of a third.
     */
    private static void testRunOneBenchmark() {
        Map<String, Double> m = firstRun(ClinicParameters.specDefaults());
        check("Run 1 benchmark: run 1 has 77 patients, 1 leaves, the day lasts 492 minutes",
                m.get(ClinicSimulation.PATIENTS) == 77 && m.get(ClinicSimulation.LEFT) == 1
                        && m.get(ClinicSimulation.DAY_LENGTH) == 492);
        checkClose("Run 1 benchmark: average total wait of run 1 is 2.6104 min",
                m.get(ClinicSimulation.WAIT_TOTAL_ALL), 2.610389610, 1e-8);
        checkClose("Run 1 benchmark: nurse idle 60.9756%",
                m.get(ClinicSimulation.IDLE_NURSE), 60.975609756, 1e-8);
        checkClose("Run 1 benchmark: Doctor 1 idle 34.3496%",
                m.get(ClinicSimulation.idleMeasure(1)), 34.349593496, 1e-8);
        checkClose("Run 1 benchmark: Doctor 2 idle 33.9431%",
                m.get(ClinicSimulation.idleMeasure(2)), 33.943089431, 1e-8);
        check("Run 1 benchmark: longest queues 2 (nurse), 3 (Doctor 1's), 2 (Doctor 2's)",
                m.get(ClinicSimulation.MAX_QUEUE_NURSE) == 2 && m.get(ClinicSimulation.MAX_QUEUE_MIDDLE) == 3
                        && m.get(ClinicSimulation.MAX_QUEUE_ELDERLY) == 2);
        checkClose("Run 1 benchmark: average elderly queue 0.11382",
                m.get(ClinicSimulation.AVG_QUEUE_ELDERLY), 0.113821138, 1e-8);
        checkClose("Run 1 benchmark: average time between arrivals 6.3158 (480 min / 76 gaps)",
                m.get(ClinicSimulation.AVG_GAP), 6.315789474, 1e-8);

        Map<String, Double> middle = firstRun(threeDoctors(DoctorRole.MIDDLE_AGE_ONLY));
        checkClose("Run 1 benchmark, 3rd doctor sees middle-age only: total wait 1.0130, Doctor 3 idle 69.7154%",
                middle.get(ClinicSimulation.WAIT_TOTAL_ALL) + middle.get(ClinicSimulation.idleMeasure(3)),
                1.012987013 + 69.715447154, 1e-8);
        Map<String, Double> elderly = firstRun(threeDoctors(DoctorRole.ELDERLY_FIRST));
        checkClose("Run 1 benchmark, 3rd doctor sees elderly first: total wait 0.5195, Doctor 3 idle 81.5041%",
                elderly.get(ClinicSimulation.WAIT_TOTAL_ALL) + elderly.get(ClinicSimulation.idleMeasure(3)),
                0.519480519 + 81.504065041, 1e-8);
        checkClose("Run 1 benchmark, 3rd doctor sees elderly first: Doctor 2 does 25.8621% of middle-age exams",
                elderly.get(ClinicSimulation.HELPED), 25.862068966, 1e-8);
    }

    /**
     * Checks every queue rule patient by patient on 30 runs of each of nine
     * very different settings: busy and quiet clinics, 2 to 5 doctors in
     * both roles, patients arriving in the same minute, times that are not
     * whole minutes, and a patience limit of 0.
     */
    private static void testRulesOnManyRuns() {
        List<ClinicParameters> settings = new ArrayList<>();
        settings.add(ClinicParameters.specDefaults());
        settings.add(threeDoctors(DoctorRole.MIDDLE_AGE_ONLY));
        settings.add(threeDoctors(DoctorRole.ELDERLY_FIRST));

        ClinicParameters together = ClinicParameters.specDefaults();
        together.setTimeBetweenArrivals(table("Gap", new double[] {0, 4, 9}, new double[] {0.3, 0.4, 0.3}));
        together.setProbabilityElderly(0.5);
        together.setProbabilityImpatient(0.5);
        together.setPatienceLimit(10);
        settings.add(together);

        ClinicParameters fractions = ClinicParameters.specDefaults();
        fractions.setTimeBetweenArrivals(table("Gap", new double[] {1.5, 4.25, 8}, new double[] {0.3, 0.4, 0.3}));
        fractions.setExamTimeMiddleAge(table("Exam", new double[] {4.5, 6.3, 9.9}, new double[] {0.2, 0.4, 0.4}));
        fractions.setExamTimeElderly(table("Exam", new double[] {6.1, 9.4, 14.2}, new double[] {0.2, 0.5, 0.3}));
        fractions.setNurseTimeMiddleAge(2.5);
        fractions.setNurseTimeElderly(3.7);
        fractions.setDoctorCount(3);
        settings.add(fractions);

        ClinicParameters noPatience = ClinicParameters.specDefaults();
        noPatience.setProbabilityImpatient(1);
        noPatience.setPatienceLimit(0);
        settings.add(noPatience);

        ClinicParameters fourDoctors = together.copy();
        fourDoctors.setDoctorCount(4);
        fourDoctors.setExtraDoctorRole(DoctorRole.MIDDLE_AGE_ONLY);
        settings.add(fourDoctors);

        ClinicParameters fiveDoctors = together.copy();
        fiveDoctors.setTimeBetweenArrivals(table("Gap", new double[] {0, 6}, new double[] {0.4, 0.6}));
        fiveDoctors.setDoctorCount(5);
        fiveDoctors.setExtraDoctorRole(DoctorRole.ELDERLY_FIRST);
        settings.add(fiveDoctors);

        ClinicParameters crowded = ClinicParameters.specDefaults();
        crowded.setTimeBetweenArrivals(table("Gap", new double[] {1, 2, 3}, new double[] {0.3, 0.4, 0.3}));
        settings.add(crowded);

        Rules rules = new Rules();
        for (ClinicParameters p : settings) {
            ClinicSimulation model = new ClinicSimulation(p);
            RandomStreams streams = new RandomStreams(777, model.streamCount());
            for (int r = 0; r < 30; r++) {
                rules.inspect(model.simulate(streams.nextReplication(), false), p);
            }
        }
        System.out.println("      checked " + rules.patients + " patients in " + 30 * settings.size() + " runs");
        check("Every patient arrives on schedule, sees the nurse, and is either examined or leaves (conservation)",
                rules.conservation == 0);
        check("The nurse sees one patient at a time and is never idle while someone waits", rules.nurseIdle == 0);
        check("The nurse never starts a middle-age patient while an elderly patient waits", rules.nursePriority == 0);
        check("Patients of the same type see the nurse in order of arrival", rules.nurseOrder == 0);
        check("Doctor 1 never examines an elderly patient; elderly patients only see elderly-first doctors",
                rules.doctor1Elderly == 0 && rules.wrongDoctor == 0);
        check("Each doctor's queue is first come, first served", rules.doctorQueueOrder == 0);
        check("No doctor who could see a waiting patient is ever idle", rules.idleDoctor == 0);
        check("Doctor 2 takes a middle-age patient only when no elderly patient is waiting", rules.helpWhileElderlyWait == 0);
        check("Doctor 1 (middle-age only) is used before Doctor 2, and lower-numbered doctors before higher ones",
                rules.doctorOrder == 0);
        check("Only impatient middle-age patients leave, exactly at the patience limit; the others who stay wait no longer",
                rules.leaving == 0);
        check("The runs really test the rules: " + rules.overtakes + " elderly overtakes, " + rules.helps
                + " middle-age exams by elderly-first doctors, " + rules.leaves + " leaving patients",
                rules.overtakes > 100 && rules.helps > 100 && rules.leaves > 100 && rules.doctorWaits > 1000);
    }

    /**
     * Checks the output measures of many runs against the patients'
     * own times: Little's law (the area under each queue's length equals
     * the waits added up), idle times from the busy minutes, the day length,
     * and the averages.
     */
    private static void testMeasuresAgreeWithPatients() {
        int littlesLaw = 0;
        int idleTimes = 0;
        int averages = 0;
        int runs = 0;
        ClinicParameters[] settings = {
            ClinicParameters.specDefaults(), threeDoctors(DoctorRole.ELDERLY_FIRST), crowdedClinic()
        };
        for (ClinicParameters p : settings) {
            ClinicSimulation model = new ClinicSimulation(p);
            RandomStreams streams = new RandomStreams(4242, model.streamCount());
            for (int r = 0; r < 40; r++) {
                ClinicRun run = model.simulate(streams.nextReplication(), false);
                Map<String, Double> m = run.getMeasures();
                double day = m.get(ClinicSimulation.DAY_LENGTH);
                double nurseWaits = 0;
                double middleWaits = 0;
                double elderlyWaits = 0;
                double nurseBusy = 0;
                double[] doctorBusy = new double[p.getDoctorCount() + 1];
                double lastDeparture = 0;
                double totalWait = 0;
                int left = 0;
                for (Patient x : run.getPatients()) {
                    nurseWaits += x.getNurseWait();
                    if (x.isElderly()) {
                        elderlyWaits += x.getDoctorWait();
                    } else {
                        middleWaits += x.getDoctorWait();
                    }
                    nurseBusy += x.getNurseTime();
                    if (x.hasLeft()) {
                        left++;
                    } else {
                        doctorBusy[x.getDoctor()] += x.getExamTime();
                    }
                    lastDeparture = Math.max(lastDeparture, x.getDepartureTime());
                    totalWait += x.getTotalWait();
                }
                int n = run.getPatients().size();
                boolean little = Math.abs(m.get(ClinicSimulation.AVG_QUEUE_NURSE) * day - nurseWaits) < 1e-6
                        && Math.abs(m.get(ClinicSimulation.AVG_QUEUE_MIDDLE) * day - middleWaits) < 1e-6
                        && Math.abs(m.get(ClinicSimulation.AVG_QUEUE_ELDERLY) * day - elderlyWaits) < 1e-6;
                boolean idle = Math.abs(m.get(ClinicSimulation.IDLE_NURSE) - 100 * (day - nurseBusy) / day) < 1e-9
                        && day == lastDeparture && day == run.getDayLength()
                        && m.get(ClinicSimulation.OVERTIME) == Math.max(0, day - p.getOpeningMinutes());
                for (int d = 1; d <= p.getDoctorCount(); d++) {
                    idle &= Math.abs(m.get(ClinicSimulation.idleMeasure(d)) - 100 * (day - doctorBusy[d]) / day) < 1e-9;
                }
                boolean sameAverages = m.get(ClinicSimulation.PATIENTS) == n
                        && m.get(ClinicSimulation.LEFT) == left
                        && Math.abs(m.get(ClinicSimulation.WAIT_TOTAL_ALL) - totalWait / n) < 1e-9;
                littlesLaw += little ? 0 : 1;
                idleTimes += idle ? 0 : 1;
                averages += sameAverages ? 0 : 1;
                runs++;
            }
        }
        check("Little's law in all " + runs + " runs: average queue x day length = waits added up, for all three queues",
                littlesLaw == 0);
        check("Idle times come from the busy minutes; the day ends when the last patient leaves", idleTimes == 0);
        check("Patients per day, patients who left and the average total wait agree with the patients' own times",
                averages == 0);
    }

    /**
     * Checks the queue-length trace (behind the queue chart) against the
     * patients' times at every moment something happens, and the longest
     * queues against the trace.
     */
    private static void testQueueTrace() {
        int wrongSteps = 0;
        int wrongLongest = 0;
        ClinicParameters[] settings = {ClinicParameters.specDefaults(), crowdedClinic()};
        for (ClinicParameters p : settings) {
            ClinicSimulation model = new ClinicSimulation(p);
            RandomStreams streams = new RandomStreams(31, model.streamCount());
            for (int r = 0; r < 15; r++) {
                ClinicRun run = model.simulate(streams.nextReplication(), true);
                wrongSteps += traceMismatches(run);
                double[] longest = new double[4];
                for (double[] step : run.getQueueTrace()) {
                    for (int q = 1; q <= 3; q++) {
                        longest[q] = Math.max(longest[q], step[q]);
                    }
                }
                Map<String, Double> m = run.getMeasures();
                if (m.get(ClinicSimulation.MAX_QUEUE_NURSE) != longest[ClinicRun.TRACE_NURSE]
                        || m.get(ClinicSimulation.MAX_QUEUE_MIDDLE) != longest[ClinicRun.TRACE_MIDDLE]
                        || m.get(ClinicSimulation.MAX_QUEUE_ELDERLY) != longest[ClinicRun.TRACE_ELDERLY]) {
                    wrongLongest++;
                }
            }
        }
        check("Queue chart data: the queue lengths are right at every moment of 30 runs", wrongSteps == 0);
        check("The longest queues are the highest points of the queue chart", wrongLongest == 0);
    }

    /**
     * A day with no randomness left, worked out by hand: a middle-age
     * patient every 10 minutes, 2 minutes with the nurse, 5 with Doctor 1.
     */
    private static void testFixedInputs() {
        ClinicParameters p = ClinicParameters.specDefaults();
        p.setTimeBetweenArrivals(table("Gap", new double[] {10}, new double[] {1}));
        p.setExamTimeMiddleAge(table("Exam", new double[] {5}, new double[] {1}));
        p.setProbabilityElderly(0);
        Map<String, Double> m = firstRun(p);
        check("Fixed inputs: patients at 0, 10, ..., 480 = 49; nobody waits; the last leaves at 487",
                m.get(ClinicSimulation.PATIENTS) == 49 && m.get(ClinicSimulation.WAIT_TOTAL_ALL) == 0
                        && m.get(ClinicSimulation.DAY_LENGTH) == 487 && m.get(ClinicSimulation.OVERTIME) == 7);
        checkClose("Fixed inputs: the nurse is idle 100 x (487 - 49 x 2) / 487 = 79.877% of the day",
                m.get(ClinicSimulation.IDLE_NURSE), 100.0 * (487 - 98) / 487, 1e-9);
        checkClose("Fixed inputs: Doctor 1 is idle 100 x (487 - 49 x 5) / 487 = 49.692% of the day",
                m.get(ClinicSimulation.idleMeasure(1)), 100.0 * (487 - 245) / 487, 1e-9);
        check("Fixed inputs: Doctor 2 is never needed (idle 100%, no middle-age exams)",
                m.get(ClinicSimulation.idleMeasure(2)) == 100 && m.get(ClinicSimulation.HELPED) == 0);
    }

    /**
     * Theory against simulation over the default 100 days: each theoretical
     * value must lie inside the 95% confidence interval.
     */
    private static void testTheoryAgainstSimulation() {
        ClinicParameters p = ClinicParameters.specDefaults();
        ReplicationRunner.Result result = ReplicationRunner.run(new ClinicSimulation(p), p.getReplications(), p.getSeed());
        checkInside("Theory 6.65 min between arrivals is inside the 95% interval",
                result.get(ClinicSimulation.AVG_GAP), p.getTimeBetweenArrivals().theoreticalMean());
        checkInside("Theory 30% elderly patients is inside the 95% interval",
                result.get(ClinicSimulation.ELDERLY_SHARE), 100 * p.getProbabilityElderly());
        checkInside("Theory 7.8 min middle-age exam is inside the 95% interval",
                result.get(ClinicSimulation.EXAM_MIDDLE), p.getExamTimeMiddleAge().theoreticalMean());
        checkInside("Theory 10.9 min elderly exam is inside the 95% interval",
                result.get(ClinicSimulation.EXAM_ELDERLY), p.getExamTimeElderly().theoreticalMean());
        double expected = p.expectedPatientsPerDay();
        checkClose("Renewal equation: " + String.format(java.util.Locale.US, "%.4f", expected)
                + " patients expected per day",
                expected, 72.838487195, 1e-8);
        checkInside("Theory " + String.format(java.util.Locale.US, "%.2f", expected)
                + " patients per day is inside the 95% interval", result.get(ClinicSimulation.PATIENTS), expected);
        ClinicParameters together = ClinicParameters.specDefaults();
        together.setTimeBetweenArrivals(table("Gap", new double[] {0, 2}, new double[] {0.5, 0.5}));
        together.setOpeningMinutes(6);
        checkClose("Renewal equation with gaps of 0 (patients arriving together): a 6-minute day with gaps 0 or 2"
                + " expects 4 arrival minutes x 2 patients = 8", together.expectedPatientsPerDay(), 8, 1e-9);
        together.setTimeBetweenArrivals(table("Gap", new double[] {0, 4, 9}, new double[] {0.3, 0.4, 0.3}));
        together.setOpeningMinutes(480);
        double expectedTogether = together.expectedPatientsPerDay();
        checkClose("Renewal equation, gaps 0 / 4 / 9 min: 112.5744 patients a day",
                expectedTogether, 112.5743641266, 1e-8);
        checkInside("Theory 112.57 patients per day (with patients arriving together) is inside the 95% interval",
                run(together, 200).get(ClinicSimulation.PATIENTS), expectedTogether);
        check("Nurse times are exactly 2 min (middle-age) and 4 min (elderly) in every run",
                result.get(ClinicSimulation.NURSE_TIME_MIDDLE).getMin() == 2
                        && result.get(ClinicSimulation.NURSE_TIME_MIDDLE).getMax() == 2
                        && result.get(ClinicSimulation.NURSE_TIME_ELDERLY).getMin() == 4
                        && result.get(ClinicSimulation.NURSE_TIME_ELDERLY).getMax() == 4);
    }

    /**
     * Extreme cases with known answers.
     */
    private static void testExtremeCases() {
        ClinicParameters nobodyLeaves = ClinicParameters.specDefaults();
        nobodyLeaves.setProbabilityImpatient(0);
        check("Nobody impatient: nobody leaves in 50 days",
                run(nobodyLeaves, 50).get(ClinicSimulation.LEFT).getMax() == 0);

        ClinicParameters noPatience = ClinicParameters.specDefaults();
        noPatience.setProbabilityImpatient(1);
        noPatience.setPatienceLimit(0);
        ReplicationRunner.Result zero = run(noPatience, 50);
        check("Everyone impatient with a limit of 0 min: no middle-age patient ever waits for a doctor, some leave",
                zero.get(ClinicSimulation.WAIT_DOCTOR_MIDDLE).getMax() == 0
                        && zero.get(ClinicSimulation.LEFT).getMean() > 0);

        ClinicParameters endless = ClinicParameters.specDefaults();
        endless.setProbabilityImpatient(1);
        endless.setPatienceLimit(100000);
        check("Everyone impatient but with endless patience: nobody leaves",
                run(endless, 50).get(ClinicSimulation.LEFT).getMax() == 0);

        ClinicParameters quiet = ClinicParameters.specDefaults();
        quiet.setTimeBetweenArrivals(table("Gap", new double[] {100}, new double[] {1}));
        ReplicationRunner.Result calm = run(quiet, 50);
        check("A patient every 100 minutes: 5 patients a day (0, 100, ..., 400) and nobody ever waits",
                calm.get(ClinicSimulation.PATIENTS).getMin() == 5 && calm.get(ClinicSimulation.PATIENTS).getMax() == 5
                        && calm.get(ClinicSimulation.WAIT_TOTAL_ALL).getMax() == 0
                        && calm.get(ClinicSimulation.MAX_QUEUE_NURSE).getMax() == 0);

        ClinicParameters onlyMiddle = ClinicParameters.specDefaults();
        onlyMiddle.setProbabilityElderly(0);
        ReplicationRunner.Result middle = run(onlyMiddle, 50);
        check("No elderly patients: no elderly results, Doctor 2 helps with middle-age, the nurse never has a queue",
                middle.get(ClinicSimulation.ELDERLY_SHARE).getMax() == 0
                        && middle.get(ClinicSimulation.EXAM_ELDERLY).getCount() == 0
                        && middle.get(ClinicSimulation.HELPED).getMean() > 0
                        && middle.get(ClinicSimulation.WAIT_NURSE_ALL).getMax() == 0);

        ClinicParameters onlyElderly = ClinicParameters.specDefaults();
        onlyElderly.setProbabilityElderly(1);
        ReplicationRunner.Result elderly = run(onlyElderly, 50);
        check("Only elderly patients: Doctor 1 is idle all day and nobody leaves",
                elderly.get(ClinicSimulation.idleMeasure(1)).getMin() == 100
                        && elderly.get(ClinicSimulation.LEFT).getMax() == 0
                        && elderly.get(ClinicSimulation.WAIT_TOTAL_MIDDLE).getCount() == 0);

        ClinicParameters oneMinute = ClinicParameters.specDefaults();
        oneMinute.setOpeningMinutes(1);
        ReplicationRunner.Result single = run(oneMinute, 20);
        check("Doors open for 1 minute: exactly one patient a day, who never waits",
                single.get(ClinicSimulation.PATIENTS).getMax() == 1
                        && single.get(ClinicSimulation.WAIT_TOTAL_ALL).getMax() == 0);
    }

    /**
     * A third doctor, run with the same seed as two doctors (common random
     * numbers), must shorten the waits in either role.
     */
    private static void testThirdDoctor() {
        ClinicParameters two = ClinicParameters.specDefaults();
        double base = run(two, 100).get(ClinicSimulation.WAIT_TOTAL_ALL).getMean();
        ReplicationRunner.Result middle = run(threeDoctors(DoctorRole.MIDDLE_AGE_ONLY), 100);
        ReplicationRunner.Result elderly = run(threeDoctors(DoctorRole.ELDERLY_FIRST), 100);
        double withMiddle = middle.get(ClinicSimulation.WAIT_TOTAL_ALL).getMean();
        double withElderly = elderly.get(ClinicSimulation.WAIT_TOTAL_ALL).getMean();
        check(String.format(java.util.Locale.US,
                "A 3rd doctor shortens the average total wait: %.3f min with 2 doctors, %.3f (middle-age only), %.3f (elderly first)",
                base, withMiddle, withElderly), withMiddle < base && withElderly < base);
        check("An elderly-first 3rd doctor cuts the elderly wait more than a middle-age-only one",
                elderly.get(ClinicSimulation.WAIT_TOTAL_ELDERLY).getMean()
                        < middle.get(ClinicSimulation.WAIT_TOTAL_ELDERLY).getMean());

        ClinicParameters p = threeDoctors(DoctorRole.ELDERLY_FIRST);
        ClinicSimulation model = new ClinicSimulation(p);
        ClinicRun run = model.simulate(new RandomStreams(p.getSeed(), model.streamCount()).nextReplication(), false);
        String[] columns = ClinicCalendar.columns(3);
        String[][] rows = ClinicCalendar.rows(run.getPatients(), p, run.getPatients().size());
        boolean shown = false;
        for (int i = 0; i < rows.length; i++) {
            Patient x = run.getPatients().get(i);
            if (x.getDoctor() == 3) {
                shown = rows[i][19].equals(sim.core.Formatting.number(x.getExamStart())) && rows[i][13].isEmpty()
                        && rows[i][16].isEmpty();
                break;
            }
        }
        check("Calendar table with 3 doctors: 26 columns, and Doctor 3's exams appear in Doctor 3's columns",
                columns.length == 26 && columns[19].equals("Doctor 3 start") && shown);
    }

    /**
     * Common random numbers: two settings run with one seed see exactly the same patients.
     */
    private static void testCommonRandomNumbers() {
        ClinicSimulation two = new ClinicSimulation(ClinicParameters.specDefaults());
        ClinicSimulation three = new ClinicSimulation(threeDoctors(DoctorRole.ELDERLY_FIRST));
        RandomStreams a = new RandomStreams(99, two.streamCount());
        RandomStreams b = new RandomStreams(99, three.streamCount());
        boolean same = true;
        for (int r = 0; r < 25; r++) {
            List<Patient> pa = two.simulate(a.nextReplication(), false).getPatients();
            List<Patient> pb = three.simulate(b.nextReplication(), false).getPatients();
            same &= pa.size() == pb.size();
            for (int i = 0; same && i < pa.size(); i++) {
                Patient x = pa.get(i);
                Patient y = pb.get(i);
                same &= x.getArrivalTime() == y.getArrivalTime() && x.isElderly() == y.isElderly()
                        && x.getExamTime() == y.getExamTime() && x.isImpatient() == y.isImpatient();
            }
        }
        check("Same seed: 2 and 3 doctors see the same patients (arrival, type, exam time, patience) in all 25 days", same);
        ClinicParameters p = ClinicParameters.specDefaults();
        double first = run(p, 25).get(ClinicSimulation.WAIT_TOTAL_ALL).getMean();
        double again = run(p, 25).get(ClinicSimulation.WAIT_TOTAL_ALL).getMean();
        check("Same seed and inputs: identical results", first == again);
    }

    /**
     * Checks what the goodness-of-fit tests count, on one day and on the default 100 days.
     */
    private static void testChiSquareCounts() {
        ClinicParameters p = ClinicParameters.specDefaults();
        ClinicSimulation model = new ClinicSimulation(p);
        ClinicRun run = model.simulate(new RandomStreams(p.getSeed(), model.streamCount()).nextReplication(), false);
        List<Patient> patients = run.getPatients();
        int n = patients.size();
        int middle = 0;
        int examinedMiddle = 0;
        int examinedElderly = 0;
        for (Patient x : patients) {
            if (!x.isElderly()) {
                middle++;
            }
            if (!x.hasLeft()) {
                if (x.isElderly()) {
                    examinedElderly++;
                } else {
                    examinedMiddle++;
                }
            }
        }
        double lastArrival = patients.get(n - 1).getArrivalTime();
        check("Average gap of a day = last arrival / (patients - 1): 480 / 76 for run 1",
                Math.abs(run.getMeasures().get(ClinicSimulation.AVG_GAP) * (n - 1) - lastArrival) < 1e-9
                        && lastArrival == 480);
        check("Gap test counts every gap drawn (77, including the one past closing); type test counts 77 patients",
                model.getGapFit().getTotal() == n && model.getTypeFit().getTotal() == n);
        check("Exam tests count examined patients only; the leaving test counts middle-age patients",
                model.getExamMiddleFit().getTotal() == examinedMiddle
                        && model.getExamElderlyFit().getTotal() == examinedElderly
                        && model.getImpatienceFit().getTotal() == middle);

        ClinicSimulation pooled = new ClinicSimulation(p);
        ReplicationRunner.run(pooled, p.getReplications(), p.getSeed());
        check("Over 100 days all five inputs pass the chi-square test at the 5% level: gaps " + describe(pooled.getGapFit())
                + ", types " + describe(pooled.getTypeFit()) + ", exams " + describe(pooled.getExamMiddleFit())
                + " and " + describe(pooled.getExamElderlyFit()) + ", leaving " + describe(pooled.getImpatienceFit()),
                pooled.getGapFit().passes() && pooled.getTypeFit().passes() && pooled.getExamMiddleFit().passes()
                        && pooled.getExamElderlyFit().passes() && pooled.getImpatienceFit().passes());
    }

    /**
     * Inputs that make no sense are refused with a clear message.
     */
    private static void testInputChecks() {
        refuses("Refused: a share of elderly patients of 1.5", p -> p.setProbabilityElderly(1.5));
        refuses("Refused: 1 doctor (only Doctor 2 sees elderly patients)", p -> p.setDoctorCount(1));
        refuses("Refused: more than " + ClinicParameters.MAX_DOCTORS + " doctors",
                p -> p.setDoctorCount(ClinicParameters.MAX_DOCTORS + 1));
        refuses("Refused: a nurse time of 0 minutes", p -> p.setNurseTimeMiddleAge(0));
        refuses("Refused: a negative patience limit", p -> p.setPatienceLimit(-1));
        refuses("Refused: a clinic open for 0 minutes", p -> p.setOpeningMinutes(0));
        refuses("Refused: an exam time of 0 minutes",
                p -> p.setExamTimeElderly(table("Exam", new double[] {0, 10}, new double[] {0.5, 0.5})));
        refuses("Refused: a negative time between arrivals",
                p -> p.setTimeBetweenArrivals(table("Gap", new double[] {-2, 5}, new double[] {0.5, 0.5})));
        boolean accepted = true;
        try {
            new ClinicSimulation(ClinicParameters.specDefaults());
        } catch (IllegalArgumentException e) {
            accepted = false;
        }
        check("The spec's own inputs are accepted", accepted);
    }

    /**
     * Counts broken queue rules, patient by patient, and how often each
     * rule came into play (so a rule that never mattered can't pass by luck).
     */
    private static final class Rules {
        int conservation;
        int nurseIdle;
        int nursePriority;
        int nurseOrder;
        int doctor1Elderly;
        int wrongDoctor;
        int doctorQueueOrder;
        int idleDoctor;
        int helpWhileElderlyWait;
        int doctorOrder;
        int leaving;
        int overtakes;
        int helps;
        int leaves;
        int doctorWaits;
        int patients;

        /**
         * Checks one run against every rule.
         *
         * @param run the run
         * @param p   the inputs it was run with
         */
        void inspect(ClinicRun run, ClinicParameters p) {
            List<Patient> ps = run.getPatients();
            int doctors = p.getDoctorCount();
            DoctorRole[] roles = new DoctorRole[doctors + 1];
            List<List<double[]>> busy = new ArrayList<>();
            busy.add(new ArrayList<>());
            for (int d = 1; d <= doctors; d++) {
                roles[d] = p.roleOfDoctor(d);
                busy.add(new ArrayList<>());
            }
            patients += ps.size();
            checkConservation(ps, p);
            for (Patient x : ps) {
                if (!x.hasLeft() && x.getDoctor() >= 1 && x.getDoctor() <= doctors) {
                    busy.get(x.getDoctor()).add(new double[] {x.getExamStart(), x.getExamEnd()});
                }
            }
            for (List<double[]> intervals : busy) {
                intervals.sort(Comparator.comparingDouble(iv -> iv[0]));
            }
            checkNurse(ps);
            for (Patient x : ps) {
                checkDoctorRules(x, ps, p, roles, busy);
            }
            checkDoctorQueues(ps);
        }

        /**
         * Arrivals follow the gaps, every patient sees the nurse for the right
         * time, and is either examined (once) or leaves.
         *
         * @param ps the run's patients
         * @param p  the inputs
         */
        private void checkConservation(List<Patient> ps, ClinicParameters p) {
            double previous = 0;
            for (int i = 0; i < ps.size(); i++) {
                Patient x = ps.get(i);
                boolean ok = x.getNumber() == i + 1
                        && (i == 0 ? x.getArrivalTime() == 0 : same(x.getArrivalTime(), previous + x.getGap()))
                        && x.getArrivalTime() <= p.getOpeningMinutes() + EPS
                        && x.getNurseStart() >= x.getArrivalTime() - EPS
                        && same(x.getNurseTime(), p.nurseTimeFor(x.isElderly()))
                        && same(x.getNurseEnd(), x.getNurseStart() + x.getNurseTime())
                        && (x.hasLeft()
                                ? x.getDoctor() == 0 && x.getLeftTime() >= x.getNurseEnd() - EPS
                                : x.getDoctor() >= 1 && x.getDoctor() <= p.getDoctorCount()
                                        && x.getExamStart() >= x.getNurseEnd() - EPS
                                        && same(x.getExamEnd(), x.getExamStart() + x.getExamTime()));
                if (!ok) {
                    conservation++;
                }
                previous = x.getArrivalTime();
            }
        }

        /**
         * The nurse: one patient at a time, never idle while someone waits,
         * elderly first, and first come first served within a type.
         *
         * @param ps the run's patients
         */
        private void checkNurse(List<Patient> ps) {
            List<Patient> byNurse = new ArrayList<>(ps);
            byNurse.sort(Comparator.comparingDouble(Patient::getNurseStart));
            for (int i = 0; i < byNurse.size(); i++) {
                Patient b = byNurse.get(i);
                double expected = i == 0 ? b.getArrivalTime()
                        : Math.max(byNurse.get(i - 1).getNurseEnd(), b.getArrivalTime());
                if (!same(b.getNurseStart(), expected)) {
                    nurseIdle++;
                }
            }
            for (Patient m : ps) {
                for (Patient e : ps) {
                    if (m == e) {
                        continue;
                    }
                    if (m.isElderly() == e.isElderly() && m.getNumber() < e.getNumber()
                            && m.getNurseStart() > e.getNurseStart() + EPS) {
                        nurseOrder++;
                    }
                    if (!m.isElderly() && e.isElderly()) {
                        double t = m.getNurseStart();
                        if (e.getArrivalTime() <= t + EPS && e.getNurseStart() > t + EPS) {
                            nursePriority++;
                        }
                        if (e.getArrivalTime() > m.getArrivalTime() + EPS && e.getNurseStart() < m.getNurseStart() - EPS) {
                            overtakes++;
                        }
                    }
                }
            }
        }

        /**
         * The doctors' rules for one patient: who may see them, which doctor
         * is used first, no capable doctor idle while they wait, and the leaving rule.
         *
         * @param x     the patient
         * @param ps    every patient of the run
         * @param p     the inputs
         * @param roles each doctor's role (index 1 = Doctor 1)
         * @param busy  each doctor's exams as [start, end) sorted by start
         */
        private void checkDoctorRules(Patient x, List<Patient> ps, ClinicParameters p, DoctorRole[] roles,
                List<List<double[]>> busy) {
            int doctors = p.getDoctorCount();
            double wait = x.getDoctorWait();
            if (wait > EPS) {
                doctorWaits++;
            }
            if (x.hasLeft()) {
                leaves++;
                if (x.isElderly() || !x.isImpatient() || !same(x.getLeftTime(), x.getNurseEnd() + p.getPatienceLimit())) {
                    leaving++;
                }
            } else {
                if (x.isImpatient() && wait > p.getPatienceLimit() + EPS) {
                    leaving++;
                }
                int d = x.getDoctor();
                if (d < 1 || d > doctors) {
                    return;
                }
                if (x.isElderly() && d == 1) {
                    doctor1Elderly++;
                }
                if (x.isElderly() && roles[d] != DoctorRole.ELDERLY_FIRST) {
                    wrongDoctor++;
                }
                double t = x.getExamStart();
                for (int j = 1; j <= doctors; j++) {
                    boolean mustBeBusy = (j < d && roles[j] == roles[d])
                            || (!x.isElderly() && roles[d] == DoctorRole.ELDERLY_FIRST
                                    && roles[j] == DoctorRole.MIDDLE_AGE_ONLY);
                    if (mustBeBusy && !busyAt(busy.get(j), t)) {
                        doctorOrder++;
                    }
                }
                if (!x.isElderly() && roles[d] == DoctorRole.ELDERLY_FIRST) {
                    helps++;
                    for (Patient e : ps) {
                        if (e.isElderly() && e.getNurseEnd() <= t + EPS && e.getExamStart() > t + EPS) {
                            helpWhileElderlyWait++;
                        }
                    }
                }
            }
            if (wait > EPS || x.hasLeft()) {
                double from = x.getNurseEnd();
                double to = x.hasLeft() ? x.getLeftTime() : x.getExamStart();
                for (int j = 1; j <= doctors; j++) {
                    boolean capable = !x.isElderly() || roles[j] == DoctorRole.ELDERLY_FIRST;
                    if (capable && (!busyThroughout(busy.get(j), from, to) || (x.hasLeft() && !busyAt(busy.get(j), to)))) {
                        idleDoctor++;
                    }
                }
            }
        }

        /**
         * First come, first served in each doctor queue: nobody is called in
         * while a patient of the same type who joined earlier is still waiting.
         *
         * @param ps the run's patients
         */
        private void checkDoctorQueues(List<Patient> ps) {
            for (Patient b : ps) {
                if (b.hasLeft()) {
                    continue;
                }
                double t = b.getExamStart();
                for (Patient a : ps) {
                    if (a == b || a.isElderly() != b.isElderly() || !(a.getNurseEnd() < b.getNurseEnd() - EPS)) {
                        continue;
                    }
                    boolean stillWaiting = a.hasLeft() ? a.getLeftTime() >= t - EPS : a.getExamStart() > t + EPS;
                    if (stillWaiting) {
                        doctorQueueOrder++;
                    }
                }
            }
        }
    }

    /**
     * Compares the stepped queue trace with the queue lengths worked out
     * from the patients' times, at every moment something happens.
     *
     * @param run a run kept with details
     * @return how many moments disagree
     */
    private static int traceMismatches(ClinicRun run) {
        List<Patient> ps = run.getPatients();
        List<double[]> trace = run.getQueueTrace();
        TreeSet<Double> moments = new TreeSet<>();
        for (Patient x : ps) {
            moments.add(x.getArrivalTime());
            moments.add(x.getNurseStart());
            moments.add(x.getNurseEnd());
            moments.add(x.getDepartureTime());
            if (!x.hasLeft()) {
                moments.add(x.getExamStart());
            }
        }
        int wrong = 0;
        int k = 0;
        for (double t : moments) {
            while (k + 1 < trace.size() && trace.get(k + 1)[0] <= t + EPS) {
                k++;
            }
            double[] step = trace.get(k);
            int nurse = 0;
            int middle = 0;
            int elderly = 0;
            for (Patient x : ps) {
                if (x.getArrivalTime() <= t + EPS && x.getNurseStart() > t + EPS) {
                    nurse++;
                }
                double called = x.hasLeft() ? x.getLeftTime() : x.getExamStart();
                if (x.getNurseEnd() <= t + EPS && called > t + EPS) {
                    if (x.isElderly()) {
                        elderly++;
                    } else {
                        middle++;
                    }
                }
            }
            if (step[0] > t + EPS || step[ClinicRun.TRACE_NURSE] != nurse || step[ClinicRun.TRACE_MIDDLE] != middle
                    || step[ClinicRun.TRACE_ELDERLY] != elderly) {
                wrong++;
            }
        }
        return wrong;
    }

    /**
     * Checks whether a doctor is busy at a moment, after that moment's events.
     *
     * @param intervals the doctor's exams as [start, end)
     * @param t         the moment
     * @return true if an exam is going on
     */
    private static boolean busyAt(List<double[]> intervals, double t) {
        for (double[] iv : intervals) {
            if (iv[0] <= t + EPS && t < iv[1] - EPS) {
                return true;
            }
        }
        return false;
    }

    /**
     * Checks whether a doctor is busy without a break from one moment to another.
     *
     * @param intervals the doctor's exams as [start, end), sorted by start
     * @param from      the start of the stretch
     * @param to        the end of the stretch
     * @return true if back-to-back exams cover the whole stretch
     */
    private static boolean busyThroughout(List<double[]> intervals, double from, double to) {
        double covered = from;
        for (double[] iv : intervals) {
            if (covered >= to - EPS) {
                break;
            }
            if (iv[0] <= covered + EPS && covered < iv[1] - EPS) {
                covered = iv[1];
            }
        }
        return covered >= to - EPS;
    }

    /**
     * Makes the four replay streams of the hand table, in the model's stream order.
     *
     * @return the streams
     */
    private static RandomSource[] handStreams() {
        RandomSource fallback = CombinedLcg.fromSeed(1);
        RandomSource[] streams = new RandomSource[ClinicSimulation.STREAM_COUNT];
        streams[ClinicSimulation.STREAM_GAP] = replay(HAND_DIGITS_GAP, fallback);
        streams[ClinicSimulation.STREAM_TYPE] = replay(HAND_DIGITS_TYPE, fallback);
        streams[ClinicSimulation.STREAM_EXAM] = replay(HAND_DIGITS_EXAM, fallback);
        streams[ClinicSimulation.STREAM_LEAVE] = replay(HAND_DIGITS_LEAVE, fallback);
        return streams;
    }

    /**
     * Makes a stream that replays typed random digits, then carries on with a fallback.
     *
     * @param digits   two-digit random numbers separated by spaces
     * @param fallback where numbers come from after the typed ones
     * @return the stream
     */
    private static RandomSource replay(String digits, RandomSource fallback) {
        return new ReplayRandomSource(ReplayRandomSource.parseRandomNumbers(digits), fallback);
    }

    /**
     * Compares one simulated patient with one row of the hand table.
     *
     * @param x   the simulated patient
     * @param row the hand table's row
     * @return true if every number agrees
     */
    private static boolean matchesHandRow(Patient x, int[] row) {
        boolean examined = row[5] > 0;
        return same(x.getArrivalTime(), row[0]) && x.isElderly() == (row[1] == 1)
                && x.isImpatient() == (row[2] == 1)
                && same(x.getNurseStart(), row[3]) && same(x.getNurseEnd(), row[4])
                && x.hasLeft() == !examined
                && (examined
                        ? x.getDoctor() == row[5] && same(x.getExamStart(), row[6]) && same(x.getExamEnd(), row[7])
                        : same(x.getLeftTime(), row[6]))
                && same(x.getTotalWait(), row[8]);
    }

    /**
     * The spec's inputs with a third doctor in the given role.
     *
     * @param role the third doctor's role
     * @return the inputs
     */
    private static ClinicParameters threeDoctors(DoctorRole role) {
        ClinicParameters p = ClinicParameters.specDefaults();
        p.setDoctorCount(3);
        p.setExtraDoctorRole(role);
        return p;
    }

    /**
     * The spec's inputs with a patient every 1 to 3 minutes, so queues get long.
     *
     * @return the inputs
     */
    private static ClinicParameters crowdedClinic() {
        ClinicParameters p = ClinicParameters.specDefaults();
        p.setTimeBetweenArrivals(table("Gap", new double[] {1, 2, 3}, new double[] {0.3, 0.4, 0.3}));
        return p;
    }

    /**
     * Shorthand for a probability table.
     *
     * @param name          the table's name
     * @param values        the values
     * @param probabilities their probabilities
     * @return the table
     */
    private static DiscreteDistribution table(String name, double[] values, double[] probabilities) {
        return new DiscreteDistribution(name, values, probabilities);
    }

    /**
     * Runs replication 1 (with the inputs' seed) and returns its measures.
     *
     * @param p the inputs
     * @return the run's measures
     */
    private static Map<String, Double> firstRun(ClinicParameters p) {
        ClinicSimulation model = new ClinicSimulation(p);
        return model.runReplication(new RandomStreams(p.getSeed(), model.streamCount()).nextReplication());
    }

    /**
     * Runs several replications with the inputs' seed.
     *
     * @param p            the inputs
     * @param replications how many days
     * @return the results
     */
    private static ReplicationRunner.Result run(ClinicParameters p, int replications) {
        return ReplicationRunner.run(new ClinicSimulation(p), replications, p.getSeed());
    }

    /**
     * Checks that a refused input really is refused.
     *
     * @param description what is being checked
     * @param change      the change that makes the inputs invalid
     */
    private static void refuses(String description, Consumer<ClinicParameters> change) {
        boolean refused = false;
        try {
            ClinicParameters p = ClinicParameters.specDefaults();
            change.accept(p);
            new ClinicSimulation(p);
        } catch (IllegalArgumentException e) {
            refused = true;
        }
        check(description, refused);
    }

    /**
     * Two times count as the same moment if they are within a millionth of a minute.
     *
     * @param a one time
     * @param b the other
     * @return true if they are the same moment
     */
    private static boolean same(double a, double b) {
        return Math.abs(a - b) <= EPS;
    }

    /**
     * Describes a chi-square result in a few words.
     *
     * @param test the test to describe
     * @return text such as "2.40 &lt; 7.81"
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
