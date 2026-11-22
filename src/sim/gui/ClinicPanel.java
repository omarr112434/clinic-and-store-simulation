package sim.gui;

import java.awt.Cursor;
import java.util.Locale;

import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JSpinner;

import sim.clinic.ClinicCalendar;
import sim.clinic.ClinicParameters;
import sim.clinic.ClinicRun;
import sim.clinic.ClinicSimulation;
import sim.clinic.DoctorComparison;
import sim.clinic.DoctorRole;
import sim.core.Formatting;
import sim.core.PilotStudy;
import sim.core.RandomSource;
import sim.core.RandomStreams;
import sim.core.ReplayRandomSource;
import sim.core.ReplicationRunner;

/**
 * The Medical Clinic tab. Every input of the clinic model is on the left.
 * Run simulates the clinic and fills the tabs on the right: the answers to
 * the questions, the calendar table of the first patients, and the charts.
 */
final class ClinicPanel extends ModelPanel {

    /** The default precision wanted for the average total wait, in minutes. */
    static final double DEFAULT_PRECISION = 0.3;

    private static final String[] REPLAY_INPUTS = {
        "Time between arrivals", "Patient type", "Exam time", "Leaving (middle-age)"
    };

    private final DistributionEditor arrivalsEditor;
    private final DistributionEditor middleAgeExamEditor;
    private final DistributionEditor elderlyExamEditor;
    private final JSpinner elderlyShare;
    private final JSpinner nurseTimeMiddleAge;
    private final JSpinner nurseTimeElderly;
    private final JSpinner leavingShare;
    private final JSpinner patienceLimit;
    private final JSpinner doctorCount;
    private final JComboBox<DoctorRole> extraDoctorRole;
    private final JSpinner openingMinutes;
    private final JSpinner replications;
    private final JSpinner seed;
    private final JSpinner precision;

    private final ResultsView resultsView;
    private final CalendarView calendarView;
    private final ChartsView chartsView;
    private final ExperimentView doctorsView;

    /**
     * Builds the tab and fills every input with the spec's values.
     */
    ClinicPanel() {
        super("Medical Clinic",
                "One nurse and two doctors. Estimates waits, queue lengths and idle time, then tests a third doctor.");
        ClinicParameters spec = ClinicParameters.specDefaults();
        arrivalsEditor = new DistributionEditor("Table 1: time between arrivals", "Minutes", "min",
                spec.getTimeBetweenArrivals());
        middleAgeExamEditor = new DistributionEditor("Table 2: middle-age exam time", "Minutes", "min",
                spec.getExamTimeMiddleAge());
        elderlyExamEditor = new DistributionEditor("Table 3: elderly exam time", "Minutes", "min",
                spec.getExamTimeElderly());
        elderlyShare = InputForm.decimalSpinner(spec.getProbabilityElderly(), 0, 1, 0.05, "0.00");
        nurseTimeMiddleAge = InputForm.decimalSpinner(spec.getNurseTimeMiddleAge(), 0.1, 600, 1, "0.##");
        nurseTimeElderly = InputForm.decimalSpinner(spec.getNurseTimeElderly(), 0.1, 600, 1, "0.##");
        leavingShare = InputForm.decimalSpinner(spec.getProbabilityImpatient(), 0, 1, 0.05, "0.00");
        patienceLimit = InputForm.decimalSpinner(spec.getPatienceLimit(), 0, 600, 1, "0.##");
        doctorCount = InputForm.integerSpinner(spec.getDoctorCount(), 2, ClinicParameters.MAX_DOCTORS, 1);
        extraDoctorRole = new JComboBox<>(DoctorRole.values());
        extraDoctorRole.setSelectedItem(spec.getExtraDoctorRole());
        openingMinutes = InputForm.decimalSpinner(spec.getOpeningMinutes(), 1, 1440, 30, "0.##");
        replications = InputForm.integerSpinner(spec.getReplications(), 1, 10_000, 10);
        seed = InputForm.seedSpinner(spec.getSeed());
        precision = InputForm.decimalSpinner(DEFAULT_PRECISION, 0.01, 60, 0.05, "0.##");
        JButton pilot = new JButton("Work out R");
        pilot.setToolTipText("Runs a 10-day pilot and finds the smallest R with R >= (t x S0 / precision)^2");
        pilot.addActionListener(e -> workOutReplications());

        InputForm form = new InputForm();
        form.addSection("Arrivals");
        form.addWide(arrivalsEditor);
        form.addRow("Share of elderly patients", elderlyShare,
                "Probability that a patient is over 60 (0.3 in the spec)");
        form.addSection("Nurse (vitals)");
        form.addRow("Middle-age patient (min)", nurseTimeMiddleAge, "Vitals time for a patient under 60 (2 in the spec)");
        form.addRow("Elderly patient (min)", nurseTimeElderly, "Vitals time for a patient over 60 (4 in the spec)");
        form.addSection("Doctors");
        form.addWide(middleAgeExamEditor);
        form.addWide(elderlyExamEditor);
        form.addRow("Number of doctors", doctorCount, "2 in the spec; 3 for question 8");
        form.addStackedRow("Role of doctors 3 and above", extraDoctorRole,
                "Question 8: what the extra doctor does. Doctor 1 and Doctor 2 keep their spec roles.");
        form.addSection("Leaving rule (middle-age patients)");
        form.addRow("Share who leave after the limit", leavingShare,
                "Probability that a middle-age patient leaves once the doctor-queue wait passes the limit (0.2)");
        form.addRow("Wait limit in doctor queue (min)", patienceLimit, "20 in the spec");
        form.addSection("Run settings");
        form.addRow("Doors open for (min)", openingMinutes,
                "Patients arriving within this time are admitted; 480 = an 8-hour day");
        form.addRow("Replications (R)", replications, "Independent clinic days to simulate");
        form.addRow("Seed", seed, "The same seed always gives the same random numbers");
        form.addRow("Precision wanted (+/- min)", InputForm.withButton(precision, pilot),
                "For the average total wait; Work out R runs a pilot to find the replications needed");
        form.finish();

        JButton run = new JButton("Run");
        run.setFont(Theme.BOLD_FONT);
        run.setToolTipText("Simulate the clinic with these inputs");
        run.addActionListener(e -> runSimulation());
        JButton check = new JButton("Check inputs");
        check.addActionListener(e -> checkInputs());
        JButton reset = new JButton("Reset to spec values");
        reset.addActionListener(e -> showParameters(ClinicParameters.specDefaults()));

        resultsView = new ResultsView("Press Run to simulate the clinic.\n\n"
                + "This tab then answers questions 1 to 7: exam times, waits in each queue for each type of patient,"
                + " the longest queues, the chance of waiting, idle time, and whether the simulated exam times and"
                + " times between arrivals match their theoretical means. Every number comes with a 95% confidence"
                + " interval over the simulated days.", "clinic-results.csv");
        calendarView = new CalendarView("Patients", 20, REPLAY_INPUTS, "clinic-calendar.csv", this::runSimulation);
        chartsView = new ChartsView("Press Run to draw the charts: queue lengths over a day, longest queues, chance of"
                + " waiting, waits by patient type, idle time, and theory against simulation.", "clinic");
        outputTabs.addTab("Results", resultsView);
        outputTabs.addTab("Calendar table", calendarView);
        outputTabs.addTab("Charts", chartsView);
        doctorsView = new ExperimentView("Question 8: how does one more doctor in a new examination room change the"
                + " waits? The spec doesn't say whom the new doctor sees, so both cases are run: Doctor 3 sees"
                + " middle-age patients only (like Doctor 1), or elderly patients first (like Doctor 2). All three"
                + " clinics use the inputs on the left, including R and the seed, and see exactly the same patients,"
                + " so every difference comes from the doctors.", null, "Compare 2 and 3 doctors",
                new ResultsView("Press \"Compare 2 and 3 doctors\" to answer question 8.",
                        "clinic-2-vs-3-doctors.csv", DoctorComparisonOutputs.COLUMNS, DoctorComparisonOutputs.WIDTHS, 1, 5),
                new ChartsView("Press \"Compare 2 and 3 doctors\" to draw the comparison: waits by patient type, how"
                        + " much a third doctor saves, chance of waiting, long waits and idle time.", "clinic-doctors"));
        doctorsView.setAction(this::compareDoctors);
        outputTabs.addTab("2 vs 3 doctors", doctorsView);

        assemble(form, run, check, reset);
        showOk("Spec values loaded. Press Run to simulate.");
    }

    /**
     * Reads every input into a parameter set and checks it.
     *
     * @return the checked parameters
     * @throws IllegalArgumentException with a message the user can act on
     */
    ClinicParameters readParameters() {
        ClinicParameters p = new ClinicParameters();
        p.setTimeBetweenArrivals(arrivalsEditor.getDistribution());
        p.setExamTimeMiddleAge(middleAgeExamEditor.getDistribution());
        p.setExamTimeElderly(elderlyExamEditor.getDistribution());
        p.setProbabilityElderly(InputForm.read(elderlyShare, "Share of elderly patients").doubleValue());
        p.setNurseTimeMiddleAge(InputForm.read(nurseTimeMiddleAge, "Nurse time, middle-age").doubleValue());
        p.setNurseTimeElderly(InputForm.read(nurseTimeElderly, "Nurse time, elderly").doubleValue());
        p.setProbabilityImpatient(InputForm.read(leavingShare, "Share who leave").doubleValue());
        p.setPatienceLimit(InputForm.read(patienceLimit, "Wait limit").doubleValue());
        p.setDoctorCount(InputForm.read(doctorCount, "Number of doctors").intValue());
        p.setExtraDoctorRole((DoctorRole) extraDoctorRole.getSelectedItem());
        p.setOpeningMinutes(InputForm.read(openingMinutes, "Doors open for").doubleValue());
        p.setReplications(InputForm.read(replications, "Replications").intValue());
        p.setSeed(InputForm.read(seed, "Seed").longValue());
        p.validate();
        return p;
    }

    /**
     * Fills every input from a parameter set.
     *
     * @param p the parameters to show
     */
    private void showParameters(ClinicParameters p) {
        arrivalsEditor.setDistribution(p.getTimeBetweenArrivals());
        middleAgeExamEditor.setDistribution(p.getExamTimeMiddleAge());
        elderlyExamEditor.setDistribution(p.getExamTimeElderly());
        elderlyShare.setValue(p.getProbabilityElderly());
        nurseTimeMiddleAge.setValue(p.getNurseTimeMiddleAge());
        nurseTimeElderly.setValue(p.getNurseTimeElderly());
        leavingShare.setValue(p.getProbabilityImpatient());
        patienceLimit.setValue(p.getPatienceLimit());
        doctorCount.setValue(p.getDoctorCount());
        extraDoctorRole.setSelectedItem(p.getExtraDoctorRole());
        openingMinutes.setValue(p.getOpeningMinutes());
        replications.setValue(p.getReplications());
        seed.setValue(p.getSeed());
        showOk("Spec values restored. Press Run to simulate.");
    }

    /**
     * Checks every input and reports the first problem, or confirms that all is valid.
     */
    private void checkInputs() {
        try {
            ClinicParameters p = readParameters();
            double expected = p.expectedPatientsPerDay();
            double gap = p.getTimeBetweenArrivals().theoreticalMean();
            showOk("All inputs are valid. Average gap " + Formatting.number(gap) + " min, so "
                    + (Double.isNaN(expected)
                            ? "about " + Math.round(1 + p.getOpeningMinutes() / gap) + " patients a day."
                            : Formatting.fixed(expected, 1) + " patients a day are expected."));
        } catch (IllegalArgumentException e) {
            showError(e.getMessage());
        }
    }

    /**
     * Runs the experiment: R clinic days for the results, plus day 1 once more
     * with its queue lengths kept, for the calendar table and the charts. Any
     * problem with the inputs is shown under them instead.
     */
    private void runSimulation() {
        ClinicParameters p;
        RandomSource[] calendarStreams;
        int rowLimit;
        try {
            p = readParameters();
            rowLimit = calendarView.getRowLimit();
            calendarStreams = calendarStreams(p);
        } catch (IllegalArgumentException e) {
            showError(e.getMessage());
            return;
        }

        setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
        try {
            long started = System.nanoTime();
            ClinicSimulation model = new ClinicSimulation(p);
            ReplicationRunner.Result result = ReplicationRunner.run(model, p.getReplications(), p.getSeed());
            ClinicRun shownRun = new ClinicSimulation(p).simulate(calendarStreams, true);
            double seconds = (System.nanoTime() - started) / 1e9;

            boolean replayed = calendarView.hasReplayDigits();
            resultsView.showResults(ClinicOutputs.summary(p, result, model), ClinicOutputs.rows(p, result, model));
            calendarView.showTable(ClinicCalendar.columns(p.getDoctorCount()),
                    ClinicCalendar.rows(shownRun.getPatients(), p, rowLimit),
                    (replayed ? "Replayed day: your digits first, then the seeded numbers of day 1 (seed "
                            : "Day 1 of the experiment (seed ") + p.getSeed()
                            + "). RD = random digits. Each doctor's columns are filled only for the patients that doctor examined.");
            chartsView.showCharts(ClinicOutputs.charts(p, result, model, shownRun, replayed ? "Replayed day" : "Day 1"));
            showOk("Simulated " + p.getReplications() + (p.getReplications() == 1 ? " clinic day in " : " clinic days in ")
                    + String.format(Locale.US, "%.2f", seconds)
                    + " s. Results, calendar table and charts are up to date.");
        } finally {
            setCursor(Cursor.getDefaultCursor());
        }
    }

    /**
     * Question 8: runs 2 doctors and both kinds of 3 doctors on the same
     * patients in the background, then shows the comparison.
     */
    private void compareDoctors() {
        ClinicParameters p;
        try {
            p = readParameters();
        } catch (IllegalArgumentException e) {
            showError(e.getMessage());
            return;
        }
        showOk("Comparing 2 and 3 doctors...");
        doctorsView.start("Running 3 clinics x " + p.getReplications() + " days", 3,
                progress -> DoctorComparison.run(p, progress),
                comparison -> {
                    doctorsView.show(DoctorComparisonOutputs.summary(comparison), DoctorComparisonOutputs.rows(comparison),
                            DoctorComparisonOutputs.charts(comparison));
                    showOk("Compared 2 and 3 doctors over " + p.getReplications()
                            + (p.getReplications() == 1 ? " day" : " days") + " each (\"2 vs 3 doctors\" tab).");
                },
                this::showError);
    }

    /**
     * Experimental design: runs a 10-day pilot with the current inputs and
     * Calculates how many days are needed for the average total wait to be
     * known within the precision wanted.
     */
    private void workOutReplications() {
        setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
        try {
            ClinicParameters p = readParameters();
            double epsilon = InputForm.read(precision, "Precision wanted").doubleValue();
            PilotStudy pilot = PilotStudy.run(new ClinicSimulation(p), PilotStudy.DEFAULT_PILOT_RUNS, p.getSeed(),
                    ClinicSimulation.WAIT_TOTAL_ALL, epsilon);
            PilotStudy.Check check = pilot.check(new ClinicSimulation(p), p.getReplications(), p.getSeed());
            String report = replicationReport(pilot, check, "average total wait", "min", "days");
            if (check.isPrecisionMet()) {
                showOk(report);
            } else {
                showWarning(report);
            }
        } catch (IllegalArgumentException e) {
            showError(e.getMessage());
        } finally {
            setCursor(Cursor.getDefaultCursor());
        }
    }

    /**
     * Prepares the random streams of the day shown in the calendar table:
     * the seeded streams of day 1, with any typed hand-table digits replayed
     * first.
     *
     * @param p the checked parameters
     * @return the four streams (gaps, types, exam times, leaving)
     * @throws IllegalArgumentException if typed digits can't be read
     */
    private RandomSource[] calendarStreams(ClinicParameters p) {
        RandomSource[] streams = new RandomStreams(p.getSeed(), ClinicSimulation.STREAM_COUNT).nextReplication();
        for (int i = 0; i < streams.length; i++) {
            String digits = calendarView.getReplayText(i);
            if (!digits.isEmpty()) {
                try {
                    streams[i] = new ReplayRandomSource(ReplayRandomSource.parseRandomNumbers(digits), streams[i]);
                } catch (IllegalArgumentException e) {
                    throw new IllegalArgumentException("Replay digits for " + calendarView.getReplayLabel(i)
                            + ": " + e.getMessage());
                }
            }
        }
        return streams;
    }
}
