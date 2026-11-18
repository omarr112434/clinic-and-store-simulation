package sim.store;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.function.IntConsumer;

import sim.core.PairedComparison;
import sim.core.ReplicationRunner;
import sim.core.SummaryStatistics;

/**
 * Question 6: are there better order-up-to levels mA and mB? A grid search
 * in two steps:
 *
 * <ol>
 * <li><b>Screening.</b> Every (mA, mB) on the grid is run with the same seed
 *     (common random numbers), and the one with the highest average daily
 *     profit is picked.</li>
 * <li><b>Confirmation.</b> Picking the best of many noisy estimates favours a
 *     level that was lucky in the screening. So the winner and the given
 *     levels are run again on fresh random numbers (the next R replications
 *     of the same seed, which the screening never used), and the difference
 *     is judged with a paired-t interval on those new runs only.</li>
 * </ol>
 *
 * <p>The grid normally keeps only levels that fit in the store
 * (mA x space of A + mB x space of B within the capacity): higher levels
 * can never be stocked in full. The given levels are always run as well,
 * even when they don't fit (the spec's 160 and 40 need 320 ft3).</p>
 */
public final class LevelSearch {

    /** One grid point: a pair of levels and its screening results. */
    public static final class Cell {
        private final int levelA;
        private final int levelB;
        private final boolean fits;
        private final SummaryStatistics dailyProfit;
        private final double[] dailyProfitByReplication;

        /**
         * Stores one grid point's results.
         *
         * @param levelA      mA
         * @param levelB      mB
         * @param fits        whether both levels fit in the store together
         * @param dailyProfit the average daily profit's statistics
         * @param byReplication the average daily profit of each replication (for pairing)
         */
        Cell(int levelA, int levelB, boolean fits, SummaryStatistics dailyProfit, double[] byReplication) {
            this.levelA = levelA;
            this.levelB = levelB;
            this.fits = fits;
            this.dailyProfit = dailyProfit;
            this.dailyProfitByReplication = byReplication;
        }

        /**
         * Returns the order-up-to level of A.
         *
         * @return mA in units
         */
        public int getLevelA() {
            return levelA;
        }

        /**
         * Returns the order-up-to level of B.
         *
         * @return mB in units
         */
        public int getLevelB() {
            return levelB;
        }

        /**
         * Tells whether both levels fit in the store together.
         *
         * @return true if mA and mB need no more than the storage capacity
         */
        public boolean fits() {
            return fits;
        }

        /**
         * Returns the average daily profit of these levels in the screening.
         *
         * @return its statistics over the replications
         */
        public SummaryStatistics getDailyProfit() {
            return dailyProfit;
        }

        /**
         * Returns each replication's average daily profit in the screening.
         *
         * @return one value per replication
         */
        double[] getDailyProfitByReplication() {
            return dailyProfitByReplication;
        }
    }

    private final List<Cell> cells;
    private final Cell base;
    private final Cell best;
    private final SummaryStatistics screeningDifference;
    private final ReplicationRunner.Result confirmedBest;
    private final ReplicationRunner.Result confirmedBase;
    private final SummaryStatistics confirmedDifference;

    /**
     * Stores a finished search.
     *
     * @param cells               every grid point, plus the given levels
     * @param base                the given levels
     * @param best                the screening winner
     * @param screeningDifference best minus given, per replication, in the screening
     * @param confirmedBest       the winner's confirmation run
     * @param confirmedBase       the given levels' confirmation run
     * @param confirmedDifference best minus given, per replication, in the confirmation
     */
    private LevelSearch(List<Cell> cells, Cell base, Cell best, SummaryStatistics screeningDifference,
            ReplicationRunner.Result confirmedBest, ReplicationRunner.Result confirmedBase,
            SummaryStatistics confirmedDifference) {
        this.cells = Collections.unmodifiableList(cells);
        this.base = base;
        this.best = best;
        this.screeningDifference = screeningDifference;
        this.confirmedBest = confirmedBest;
        this.confirmedBase = confirmedBase;
        this.confirmedDifference = confirmedDifference;
    }

    /**
     * Lists the grid points a search will run: every mA and mB in the two
     * ranges (both ends included), keeping only pairs that fit if asked,
     * plus the given levels if they are not on the grid.
     *
     * @param base        the inputs (their mA and mB are the given levels)
     * @param fromA       the smallest mA
     * @param toA         the largest mA
     * @param stepA       the step between mA values, at least 1
     * @param fromB       the smallest mB
     * @param toB         the largest mB
     * @param stepB       the step between mB values, at least 1
     * @param onlyFitting true to skip pairs that don't fit in the store
     * @return the (mA, mB) pairs, as two-element arrays
     * @throws IllegalArgumentException if a range or step is invalid
     */
    public static List<int[]> grid(StoreParameters base, int fromA, int toA, int stepA, int fromB, int toB, int stepB,
            boolean onlyFitting) {
        if (fromA < 0 || toA < fromA || fromB < 0 || toB < fromB) {
            throw new IllegalArgumentException("Each range needs \"from\" of at least 0 and no more than \"to\".");
        }
        if (stepA < 1 || stepB < 1) {
            throw new IllegalArgumentException("Steps must be at least 1 unit.");
        }
        List<int[]> pairs = new ArrayList<>();
        boolean hasBase = false;
        for (int b = fromB; b <= toB; b += stepB) {
            for (int a = fromA; a <= toA; a += stepA) {
                if (onlyFitting && !fits(base, a, b)) {
                    continue;
                }
                pairs.add(new int[] {a, b});
                hasBase |= a == base.getMA() && b == base.getMB();
            }
        }
        if (!hasBase) {
            pairs.add(new int[] {base.getMA(), base.getMB()});
        }
        return pairs;
    }

    /**
     * Runs the search: screening on the grid, then a confirmation of the winner.
     *
     * @param base        the inputs; mA and mB are replaced, everything else is kept
     * @param fromA       the smallest mA
     * @param toA         the largest mA
     * @param stepA       the step between mA values
     * @param fromB       the smallest mB
     * @param toB         the largest mB
     * @param stepB       the step between mB values
     * @param onlyFitting true to skip pairs that don't fit in the store
     * @param progress    told how many runs are done (grid points, then 2 confirmation runs); may be null
     * @return the search
     * @throws IllegalArgumentException if a range, a step or an input is invalid
     */
    public static LevelSearch run(StoreParameters base, int fromA, int toA, int stepA, int fromB, int toB, int stepB,
            boolean onlyFitting, IntConsumer progress) {
        List<int[]> pairs = grid(base, fromA, toA, stepA, fromB, toB, stepB, onlyFitting);
        int replications = base.getReplications();
        long seed = base.getSeed();
        List<Cell> cells = new ArrayList<>();
        Cell baseCell = null;
        int done = 0;
        for (int[] pair : pairs) {
            StoreParameters p = withLevels(base, pair[0], pair[1]);
            ReplicationRunner.Result result = ReplicationRunner.run(new StoreSimulation(p), replications, seed);
            Cell cell = new Cell(pair[0], pair[1], fits(base, pair[0], pair[1]),
                    result.get(StoreSimulation.AVG_DAILY_PROFIT),
                    PairedComparison.values(result, StoreSimulation.AVG_DAILY_PROFIT));
            cells.add(cell);
            if (pair[0] == base.getMA() && pair[1] == base.getMB()) {
                baseCell = cell;
            }
            done++;
            if (progress != null) {
                progress.accept(done);
            }
        }
        Cell bestCell = cells.get(0);
        for (Cell cell : cells) {
            if (cell.getDailyProfit().getMean() > bestCell.getDailyProfit().getMean()) {
                bestCell = cell;
            }
        }
        SummaryStatistics screening = PairedComparison.differences(bestCell.getDailyProfitByReplication(),
                baseCell.getDailyProfitByReplication());

        ReplicationRunner.Result confirmedBest = ReplicationRunner.run(
                new StoreSimulation(withLevels(base, bestCell.getLevelA(), bestCell.getLevelB())), replications, seed,
                replications);
        if (progress != null) {
            progress.accept(++done);
        }
        ReplicationRunner.Result confirmedBase = ReplicationRunner.run(new StoreSimulation(base), replications, seed,
                replications);
        if (progress != null) {
            progress.accept(++done);
        }
        SummaryStatistics confirmed = PairedComparison.differences(confirmedBest, confirmedBase,
                StoreSimulation.AVG_DAILY_PROFIT);
        return new LevelSearch(cells, baseCell, bestCell, screening, confirmedBest, confirmedBase, confirmed);
    }

    /**
     * Checks whether two levels fit in the store together.
     *
     * @param p      the inputs (space per unit and capacity)
     * @param levelA mA
     * @param levelB mB
     * @return true if mA x space of A + mB x space of B is within the capacity
     */
    public static boolean fits(StoreParameters p, int levelA, int levelB) {
        return levelA * p.getSpacePerUnitA() + levelB * p.getSpacePerUnitB() <= p.getStorageCapacity() + 1e-9;
    }

    /**
     * Copies the inputs with other order-up-to levels.
     *
     * @param base   the inputs
     * @param levelA the new mA
     * @param levelB the new mB
     * @return the copy
     */
    private static StoreParameters withLevels(StoreParameters base, int levelA, int levelB) {
        StoreParameters p = base.copy();
        p.setMA(levelA);
        p.setMB(levelB);
        return p;
    }

    /**
     * Returns every grid point (plus the given levels).
     *
     * @return the cells in the order they were run
     */
    public List<Cell> getCells() {
        return cells;
    }

    /**
     * Returns the given levels' screening results.
     *
     * @return the base cell
     */
    public Cell getBase() {
        return base;
    }

    /**
     * Returns the screening winner.
     *
     * @return the cell with the highest average daily profit (the first found if several tie)
     */
    public Cell getBest() {
        return best;
    }

    /**
     * Returns the cells sorted from the highest average daily profit down.
     *
     * @param count how many to return at most
     * @return the top cells
     */
    public List<Cell> getTop(int count) {
        List<Cell> sorted = new ArrayList<>(cells);
        sorted.sort(Comparator.comparingDouble((Cell c) -> c.getDailyProfit().getMean()).reversed());
        return sorted.subList(0, Math.min(count, sorted.size()));
    }

    /**
     * Compares one pair with the given levels in the screening, day by day.
     *
     * @param cell the pair
     * @return the statistics of (this pair) - (given levels), with their 95% interval
     */
    public SummaryStatistics versusBase(Cell cell) {
        return PairedComparison.differences(cell.getDailyProfitByReplication(), base.getDailyProfitByReplication());
    }

    /**
     * Returns how much more the winner earned per day than the given levels in the screening (paired).
     *
     * @return the statistics of (winner) - (given levels)
     */
    public SummaryStatistics getScreeningDifference() {
        return screeningDifference;
    }

    /**
     * Returns the winner's confirmation run.
     *
     * @return its results on fresh random numbers
     */
    public ReplicationRunner.Result getConfirmedBest() {
        return confirmedBest;
    }

    /**
     * Returns the given levels' confirmation run.
     *
     * @return their results on the same fresh random numbers
     */
    public ReplicationRunner.Result getConfirmedBase() {
        return confirmedBase;
    }

    /**
     * Returns how much more the winner earns per day than the given levels on the fresh random numbers.
     *
     * @return the statistics of (winner) - (given levels), with their 95% interval
     */
    public SummaryStatistics getConfirmedDifference() {
        return confirmedDifference;
    }
}
