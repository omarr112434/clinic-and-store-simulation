package sim.gui;

import java.awt.Cursor;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.util.Locale;

import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JSpinner;

import sim.core.Formatting;
import sim.core.PilotStudy;
import sim.core.RandomSource;
import sim.core.RandomStreams;
import sim.core.ReplayRandomSource;
import sim.core.ReplicationRunner;
import sim.store.DeliveryTiming;
import sim.store.LevelSearch;
import sim.store.OrderPolicy;
import sim.store.ReviewPeriodSweep;
import sim.store.StoreCalendar;
import sim.store.StoreParameters;
import sim.store.StoreRun;
import sim.store.StoreSimulation;

/**
 * The Electric Appliance Store tab. Every input of the store model is on
 * the left. Run simulates the store and fills the tabs on the right: the
 * answers to the questions, the calendar table of the first days, and the
 * charts.
 */
final class StorePanel extends ModelPanel {

    private static final String[] REPLAY_INPUTS = {"Demand for A", "Demand for B", "Lead time"};
    /** The default precision wanted for the average daily profit, in LE per day. */
    static final double DEFAULT_PRECISION = 1.5;
    /** The most runs (grid pairs x replications) one level search may make. */
    static final int MAX_SEARCH_RUNS = 500_000;

    private final JSpinner spaceA;
    private final JSpinner spaceB;
    private final JSpinner profitA;
    private final JSpinner profitB;
    private final JSpinner capacity;
    private final JSpinner startA;
    private final JSpinner startB;
    private final DistributionEditor demandAEditor;
    private final DistributionEditor demandBEditor;
    private final JSpinner reviewPeriod;
    private final JSpinner mA;
    private final JSpinner mB;
    private final JComboBox<OrderPolicy> orderPolicy;
    private final DistributionEditor leadTimeEditor;
    private final JComboBox<DeliveryTiming> deliveryTiming;
    private final JSpinner costPerOrder;
    private final JSpinner holdingCost;
    private final JSpinner runLength;
    private final JSpinner warmup;
    private final JSpinner replications;
    private final JSpinner seed;
    private final JSpinner precision;
    private final JSpinner sweepFrom = InputForm.integerSpinner(1, 1, 365, 1);
    private final JSpinner sweepTo = InputForm.integerSpinner(10, 1, 365, 1);
    private final JSpinner levelFromA = InputForm.integerSpinner(0, 0, 1_000_000, 10);
    private final JSpinner levelToA = InputForm.integerSpinner(300, 0, 1_000_000, 10);
    private final JSpinner levelStepA = InputForm.integerSpinner(10, 1, 1_000_000, 1);
    private final JSpinner levelFromB = InputForm.integerSpinner(0, 0, 1_000_000, 5);
    private final JSpinner levelToB = InputForm.integerSpinner(75, 0, 1_000_000, 5);
    private final JSpinner levelStepB = InputForm.integerSpinner(5, 1, 1_000_000, 1);
    private final JCheckBox onlyFitting = new JCheckBox("Only pairs that fit in the store (mA x space of A + mB x space of B"
            + " within the storage space)", true);

    private final ResultsView resultsView;
    private final CalendarView calendarView;
    private final ChartsView chartsView;
    private final ExperimentView sweepView;
    private final ExperimentView levelView;

    /**
     * Builds the tab and fills every input with the spec's values.
     */
    StorePanel() {
        super("Electric Appliance Store",
                "Two products share 300 ft\u00b3 and are reordered every N days. Estimates stock and profit, then searches for better N, mA and mB.");
        StoreParameters spec = StoreParameters.specDefaults();
        spaceA = InputForm.decimalSpinner(spec.getSpacePerUnitA(), 0.01, 1000, 1, "0.##");
        spaceB = InputForm.decimalSpinner(spec.getSpacePerUnitB(), 0.01, 1000, 1, "0.##");
        profitA = InputForm.decimalSpinner(spec.getProfitPerUnitA(), 0, 1_000_000, 5, "0.##");
        profitB = InputForm.decimalSpinner(spec.getProfitPerUnitB(), 0, 1_000_000, 5, "0.##");
        capacity = InputForm.decimalSpinner(spec.getStorageCapacity(), 1, 1_000_000, 10, "0.##");
        startA = InputForm.integerSpinner(spec.getStartingStockA(), 0, 1_000_000, 10);
        startB = InputForm.integerSpinner(spec.getStartingStockB(), 0, 1_000_000, 5);
        demandAEditor = new DistributionEditor("Table 1: daily demand for A", "Units", "units/day", spec.getDemandA());
        demandBEditor = new DistributionEditor("Table 2: daily demand for B", "Units", "units/day", spec.getDemandB());
        reviewPeriod = InputForm.integerSpinner(spec.getReviewPeriod(), 1, 365, 1);
        mA = InputForm.integerSpinner(spec.getMA(), 0, 1_000_000, 10);
        mB = InputForm.integerSpinner(spec.getMB(), 0, 1_000_000, 5);
        orderPolicy = new JComboBox<>(OrderPolicy.values());
        orderPolicy.setSelectedItem(spec.getOrderPolicy());
        leadTimeEditor = new DistributionEditor("Table 3: lead time", "Days", "days", spec.getLeadTime());
        deliveryTiming = new JComboBox<>(DeliveryTiming.values());
        deliveryTiming.setSelectedItem(spec.getDeliveryTiming());
        costPerOrder = InputForm.decimalSpinner(spec.getCostPerOrder(), 0, 1_000_000, 10, "0.##");
        holdingCost = InputForm.decimalSpinner(spec.getHoldingCostPerCubicFootDay(), 0, 1_000, 0.1, "0.###");
        runLength = InputForm.integerSpinner(spec.getRunLengthDays(), 1, 100_000, 30);
        warmup = InputForm.integerSpinner(spec.getWarmupDays(), 0, 100_000, 1);
        replications = InputForm.integerSpinner(spec.getReplications(), 1, 10_000, 10);
        seed = InputForm.seedSpinner(spec.getSeed());
        precision = InputForm.decimalSpinner(DEFAULT_PRECISION, 0.01, 1_000_000, 0.5, "0.##");
        JButton pilot = new JButton("Work out R");
        pilot.setToolTipText("Runs a 10-run pilot and finds the smallest R with R >= (t x S0 / precision)^2");
        pilot.addActionListener(e -> workOutReplications());

        InputForm form = new InputForm();
        form.addSection("Products and space");
        form.addRow("Space per unit of A (ft\u00b3)", spaceA, "Product A, e.g. a microwave (1 in the spec)");
        form.addRow("Space per unit of B (ft\u00b3)", spaceB, "Product B, e.g. a refrigerator (4 in the spec)");
        form.addRow("Net profit per unit of A (LE)", profitA, "20 in the spec");
        form.addRow("Net profit per unit of B (LE)", profitB, "80 in the spec");
        form.addRow("Storage space (ft\u00b3)", capacity, "300 in the spec");
        form.addRow("Starting stock of A (units)", startA, "100 in the spec");
        form.addRow("Starting stock of B (units)", startB, "20 in the spec");
        form.addSection("Daily demand");
        form.addWide(demandAEditor);
        form.addWide(demandBEditor);
        form.addSection("Ordering policy");
        form.addRow("Review period N (days)", reviewPeriod, "An order is placed at the close of day N, 2N, 3N, ...");
        form.addRow("mA (units of A)", mA, "160 in the spec");
        form.addRow("mB (units of B)", mB, "40 in the spec");
        form.addStackedRow("What mA and mB mean", orderPolicy,
                "The spec can be read both ways. Order-up-to: order m minus the stock on hand and on order.");
        form.addWide(leadTimeEditor);
        form.addStackedRow("An order placed at the close of day t with lead time L arrives at the",
                deliveryTiming, "The spec doesn't say which; the textbook's (M, N) table uses t + L + 1");
        form.addSection("Optional costs (extra feature)");
        form.addRow("Cost per order (LE)", costPerOrder, "Fixed cost of placing one order; 0 = as in the spec");
        form.addRow("Holding cost (LE per ft\u00b3 per day)", holdingCost,
                "Cost of the space taken by ending stock each day; 0 = as in the spec");
        form.addSection("Run settings");
        form.addRow("Run length (days)", runLength, "360 = a business year of 12 x 30 days");
        form.addRow("Warm-up left out (days)", warmup, "Days at the start left out of the averages; 0 = none");
        form.addRow("Replications (R)", replications, "Independent runs to simulate");
        form.addRow("Seed", seed, "The same seed always gives the same random numbers");
        form.addRow("Precision wanted (+/- LE/day)", InputForm.withButton(precision, pilot),
                "For the average daily profit; Work out R runs a pilot to find the replications needed");
        form.finish();

        JButton run = new JButton("Run");
        run.setFont(Theme.BOLD_FONT);
        run.setToolTipText("Simulate the store with these inputs");
        run.addActionListener(e -> runSimulation());
        JButton check = new JButton("Check inputs");
        check.addActionListener(e -> checkInputs());
        JButton reset = new JButton("Reset to spec values");
        reset.addActionListener(e -> showParameters(StoreParameters.specDefaults()));

        resultsView = new ResultsView("Press Run to simulate the store.\n\n"
                + "This tab then answers questions 1 to 4: the average ending stock of A and B, the average net profit,"
                + " and whether the simulated demand and lead time match their theoretical means. Every number comes"
                + " with a 95% confidence interval over the replications.", "store-results.csv");
        calendarView = new CalendarView("Days", 15, REPLAY_INPUTS, "store-calendar.csv", this::runSimulation);
        chartsView = new ChartsView("Press Run to draw the charts: stock over time, storage space, profit histograms,"
                + " and theory against simulation for demand and lead time.", "store");
        outputTabs.addTab("Results", resultsView);
        outputTabs.addTab("Calendar table", calendarView);
        outputTabs.addTab("Charts", chartsView);
        sweepView = new ExperimentView("Question 5: is there a better review period N? The store is run for every N"
                + " in the range below, keeping mA, mB and every other input on the left, with the same seed for all, so"
                + " each N faces exactly the same demand and is compared with the N on the left day by day.",
                settingsPanel(settingsLine(new JLabel("Try N from"), sweepFrom, new JLabel("to"), sweepTo,
                        new JLabel("days."))),
                "Find the best N",
                new ResultsView("Press \"Find the best N\" to answer question 5.", "store-best-n.csv",
                        StoreExperimentOutputs.SWEEP_COLUMNS, StoreExperimentOutputs.SWEEP_WIDTHS, 1, 8),
                new ChartsView("Press \"Find the best N\" to draw profit and lost sales for each review period.",
                        "store-n"));
        sweepView.setAction(this::sweepReviewPeriods);
        levelView = new ExperimentView("Question 6: are there better values for mA and mB? Every pair on the grid below"
                + " is run with N and every other input on the left, all with the same seed. The best pair is then"
                + " checked again against the mA and mB on the left on fresh random numbers, because the best of many"
                + " noisy results is usually a little lucky.",
                settingsPanel(settingsLine(new JLabel("mA from"), levelFromA, new JLabel("to"), levelToA,
                        new JLabel("in steps of"), levelStepA),
                        settingsLine(new JLabel("mB from"), levelFromB, new JLabel("to"), levelToB,
                                new JLabel("in steps of"), levelStepB),
                        settingsLine(onlyFitting)),
                "Search mA and mB",
                new ResultsView("Press \"Search mA and mB\" to answer question 6.", "store-best-levels.csv",
                        StoreExperimentOutputs.LEVEL_COLUMNS, StoreExperimentOutputs.LEVEL_WIDTHS, 1, 6),
                new ChartsView("Press \"Search mA and mB\" to draw the profit heatmap, the best pairs and the"
                        + " confirmation run.", "store-levels"));
        levelView.setAction(this::searchLevels);
        outputTabs.addTab("Best N (Q5)", sweepView);
        outputTabs.addTab("Best mA, mB (Q6)", levelView);

        assemble(form, run, check, reset);
        showOk("Spec values loaded. Press Run to simulate.");
    }

    /**
     * Reads every input into a parameter set and checks it.
     *
     * @return the checked parameters
     * @throws IllegalArgumentException with a message the user can act on
     */
    StoreParameters readParameters() {
        StoreParameters p = new StoreParameters();
        p.setSpacePerUnitA(InputForm.read(spaceA, "Space per unit of A").doubleValue());
        p.setSpacePerUnitB(InputForm.read(spaceB, "Space per unit of B").doubleValue());
        p.setProfitPerUnitA(InputForm.read(profitA, "Profit per unit of A").doubleValue());
        p.setProfitPerUnitB(InputForm.read(profitB, "Profit per unit of B").doubleValue());
        p.setStorageCapacity(InputForm.read(capacity, "Storage space").doubleValue());
        p.setStartingStockA(InputForm.read(startA, "Starting stock of A").intValue());
        p.setStartingStockB(InputForm.read(startB, "Starting stock of B").intValue());
        p.setDemandA(demandAEditor.getDistribution());
        p.setDemandB(demandBEditor.getDistribution());
        p.setReviewPeriod(InputForm.read(reviewPeriod, "Review period N").intValue());
        p.setMA(InputForm.read(mA, "mA").intValue());
        p.setMB(InputForm.read(mB, "mB").intValue());
        p.setOrderPolicy((OrderPolicy) orderPolicy.getSelectedItem());
        p.setLeadTime(leadTimeEditor.getDistribution());
        p.setDeliveryTiming((DeliveryTiming) deliveryTiming.getSelectedItem());
        p.setCostPerOrder(InputForm.read(costPerOrder, "Cost per order").doubleValue());
        p.setHoldingCostPerCubicFootDay(InputForm.read(holdingCost, "Holding cost").doubleValue());
        p.setRunLengthDays(InputForm.read(runLength, "Run length").intValue());
        p.setWarmupDays(InputForm.read(warmup, "Warm-up").intValue());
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
    private void showParameters(StoreParameters p) {
        spaceA.setValue(p.getSpacePerUnitA());
        spaceB.setValue(p.getSpacePerUnitB());
        profitA.setValue(p.getProfitPerUnitA());
        profitB.setValue(p.getProfitPerUnitB());
        capacity.setValue(p.getStorageCapacity());
        startA.setValue(p.getStartingStockA());
        startB.setValue(p.getStartingStockB());
        demandAEditor.setDistribution(p.getDemandA());
        demandBEditor.setDistribution(p.getDemandB());
        reviewPeriod.setValue(p.getReviewPeriod());
        mA.setValue(p.getMA());
        mB.setValue(p.getMB());
        orderPolicy.setSelectedItem(p.getOrderPolicy());
        leadTimeEditor.setDistribution(p.getLeadTime());
        deliveryTiming.setSelectedItem(p.getDeliveryTiming());
        costPerOrder.setValue(p.getCostPerOrder());
        holdingCost.setValue(p.getHoldingCostPerCubicFootDay());
        runLength.setValue(p.getRunLengthDays());
        warmup.setValue(p.getWarmupDays());
        replications.setValue(p.getReplications());
        seed.setValue(p.getSeed());
        showOk("Spec values restored. Press Run to simulate.");
    }

    /**
     * Checks every input and reports the first problem, or confirms that all
     * is valid and says when the order levels can't both fit in the store.
     */
    private void checkInputs() {
        try {
            StoreParameters p = readParameters();
            double needed = p.spaceUsed(p.getMA(), p.getMB());
            if (needed > p.getStorageCapacity()) {
                showOk("All inputs are valid. Note: mA and mB together need " + Formatting.number(needed)
                        + " ft\u00b3, more than the " + Formatting.number(p.getStorageCapacity())
                        + " ft\u00b3 available, so each order is cut in proportion to fit the space.");
            } else {
                showOk("All inputs are valid. mA and mB together need " + Formatting.number(needed)
                        + " ft\u00b3 of the " + Formatting.number(p.getStorageCapacity()) + " ft\u00b3 available.");
            }
        } catch (IllegalArgumentException e) {
            showError(e.getMessage());
        }
    }

    /**
     * Runs the experiment: R replications for the results, plus one run kept
     * day by day for the calendar table and the charts. Any problem with the
     * inputs is shown under them instead.
     */
    private void runSimulation() {
        StoreParameters p;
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
            StoreSimulation model = new StoreSimulation(p);
            ReplicationRunner.Result result = ReplicationRunner.run(model, p.getReplications(), p.getSeed());
            StoreRun shownRun = new StoreSimulation(p).simulate(calendarStreams, true);
            double seconds = (System.nanoTime() - started) / 1e9;

            boolean replayed = calendarView.hasReplayDigits();
            String runLabel = replayed ? "Replayed run" : "Run 1";
            resultsView.showResults(StoreOutputs.summary(p, result, model), StoreOutputs.rows(p, result, model));
            calendarView.showTable(StoreCalendar.columns(), StoreCalendar.rows(shownRun.getDays(), p, rowLimit),
                    (replayed ? "Replayed run: your digits first, then the seeded numbers of run 1 (seed "
                            : "Run 1 of the experiment (seed ") + p.getSeed()
                            + "). RD = random digits. Days until delivery: 0 means the order arrives tomorrow morning.");
            chartsView.showCharts(StoreOutputs.charts(p, result, model, shownRun, runLabel));
            showOk("Simulated " + p.getReplications() + (p.getReplications() == 1 ? " run of " : " runs of ")
                    + p.getRunLengthDays() + (p.getRunLengthDays() == 1 ? " day in " : " days in ")
                    + String.format(Locale.US, "%.2f", seconds)
                    + " s. Results, calendar table and charts are up to date.");
        } finally {
            setCursor(Cursor.getDefaultCursor());
        }
    }

    /**
     * Question 5: runs every review period in the chosen range in the
     * background, then shows which earns most.
     */
    private void sweepReviewPeriods() {
        StoreParameters p;
        int from;
        int to;
        try {
            p = readParameters();
            from = InputForm.read(sweepFrom, "N from").intValue();
            to = InputForm.read(sweepTo, "N to").intValue();
            if (to < from) {
                throw new IllegalArgumentException("The N range must go from a smaller to a larger value.");
            }
        } catch (IllegalArgumentException e) {
            showError(e.getMessage());
            return;
        }
        int steps = ReviewPeriodSweep.size(p, from, to);
        showOk("Trying review periods N = " + from + " to " + to + "...");
        sweepView.start("Running " + steps + " review periods x " + p.getReplications() + " runs", steps,
                progress -> ReviewPeriodSweep.run(p, from, to, progress),
                sweep -> {
                    sweepView.show(StoreExperimentOutputs.sweepSummary(sweep, p), StoreExperimentOutputs.sweepRows(sweep, p),
                            StoreExperimentOutputs.sweepCharts(sweep, p));
                    showOk("Tried N = " + from + " to " + to + ": the highest profit is at N = "
                            + sweep.getBest().getReviewPeriod() + " (\"Best N\" tab).");
                },
                this::showError);
    }

    /**
     * Question 6: runs every pair of levels on the chosen grid in the
     * background, confirms the best pair on fresh random numbers, then shows the result.
     */
    private void searchLevels() {
        StoreParameters p;
        int fromA;
        int toA;
        int stepA;
        int fromB;
        int toB;
        int stepB;
        boolean fitting = onlyFitting.isSelected();
        int pairs;
        try {
            p = readParameters();
            fromA = InputForm.read(levelFromA, "mA from").intValue();
            toA = InputForm.read(levelToA, "mA to").intValue();
            stepA = InputForm.read(levelStepA, "mA step").intValue();
            fromB = InputForm.read(levelFromB, "mB from").intValue();
            toB = InputForm.read(levelToB, "mB to").intValue();
            stepB = InputForm.read(levelStepB, "mB step").intValue();
            pairs = LevelSearch.grid(p, fromA, toA, stepA, fromB, toB, stepB, fitting).size();
            long runs = (long) pairs * p.getReplications();
            if (runs > MAX_SEARCH_RUNS) {
                throw new IllegalArgumentException("That grid has " + pairs + " pairs x " + p.getReplications() + " runs = "
                        + runs + " runs. Use bigger steps or smaller ranges (at most " + MAX_SEARCH_RUNS + " runs).");
            }
        } catch (IllegalArgumentException e) {
            showError(e.getMessage());
            return;
        }
        String description = "mA from " + fromA + " to " + toA + " in steps of " + stepA + ", mB from " + fromB + " to "
                + toB + " in steps of " + stepB + (fitting ? ", only pairs that fit in "
                        + Formatting.number(p.getStorageCapacity()) + " ft3" : "") + ", plus the given "
                + p.getMA() + "/" + p.getMB();
        int[] levelsA = gridValues(fromA, toA, stepA, p.getMA());
        int[] levelsB = gridValues(fromB, toB, stepB, p.getMB());
        showOk("Searching " + pairs + " pairs of mA and mB...");
        levelView.start("Running " + pairs + " pairs x " + p.getReplications() + " runs", pairs + 2,
                progress -> LevelSearch.run(p, fromA, toA, stepA, fromB, toB, stepB, fitting, progress),
                search -> {
                    levelView.show(StoreExperimentOutputs.levelSummary(search, p, description),
                            StoreExperimentOutputs.levelRows(search, p),
                            StoreExperimentOutputs.levelCharts(search, p, levelsA, levelsB));
                    showOk("Searched " + search.getCells().size() + " pairs: the best is mA = " + search.getBest().getLevelA()
                            + ", mB = " + search.getBest().getLevelB() + " (\"Best mA, mB\" tab).");
                },
                this::showError);
    }

    /**
     * Experimental design: runs a 10-run pilot with the current inputs and
     * Calculates how many runs are needed for the average daily profit to be
     * known within the precision wanted.
     */
    private void workOutReplications() {
        setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
        try {
            StoreParameters p = readParameters();
            double epsilon = InputForm.read(precision, "Precision wanted").doubleValue();
            PilotStudy pilot = PilotStudy.run(new StoreSimulation(p), PilotStudy.DEFAULT_PILOT_RUNS, p.getSeed(),
                    StoreSimulation.AVG_DAILY_PROFIT, epsilon);
            PilotStudy.Check check = pilot.check(new StoreSimulation(p), p.getReplications(), p.getSeed());
            String report = replicationReport(pilot, check, "average daily profit", "LE", "runs");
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
     * Lists the values of one grid axis: from, from + step, ... up to to,
     * plus an extra value (the given level) if it is not on the grid.
     *
     * @param from  the first value
     * @param to    the last value allowed
     * @param step  the step
     * @param extra a value that must be included
     * @return the values in increasing order
     */
    private static int[] gridValues(int from, int to, int step, int extra) {
        java.util.TreeSet<Integer> values = new java.util.TreeSet<>();
        for (int v = from; v <= to; v += step) {
            values.add(v);
        }
        values.add(extra);
        return values.stream().mapToInt(Integer::intValue).toArray();
    }

    /**
     * Stacks a few lines of experiment settings.
     *
     * @param lines the lines, top to bottom
     * @return a panel holding them
     */
    private static JComponent settingsPanel(JComponent... lines) {
        JPanel panel = new JPanel(new GridLayout(lines.length, 1, 0, 4));
        panel.setOpaque(false);
        for (JComponent line : lines) {
            panel.add(line);
        }
        return panel;
    }

    /**
     * Lays out labels and inputs on one line, left to right.
     *
     * @param parts the labels and inputs
     * @return a panel holding them
     */
    private static JComponent settingsLine(JComponent... parts) {
        JPanel line = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        line.setOpaque(false);
        for (JComponent part : parts) {
            part.setOpaque(false);
            line.add(part);
        }
        return line;
    }

    /**
     * Prepares the random streams of the run shown in the calendar table:
     * the seeded streams of run 1, with any typed hand-table digits replayed
     * first.
     *
     * @param p the checked parameters
     * @return the three streams (demand A, demand B, lead time)
     * @throws IllegalArgumentException if typed digits can't be read
     */
    private RandomSource[] calendarStreams(StoreParameters p) {
        RandomSource[] streams = new RandomStreams(p.getSeed(), StoreSimulation.STREAM_COUNT).nextReplication();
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
