package sim.store;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.IntConsumer;

import sim.core.PairedComparison;
import sim.core.ReplicationRunner;
import sim.core.SummaryStatistics;

/**
 * Question 5: is there a better review period N? Runs the store for every N
 * in a range, keeping every other input (mA, mB, ...) as given, all with
 * the same seed. The same seed gives every N the same daily demands and
 * lead-time digits (common random numbers), so each N is compared with the
 * given N day for day with a paired-t interval.
 */
public final class ReviewPeriodSweep {

    /** The results for one review period. */
    public static final class Point {
        private final int reviewPeriod;
        private final ReplicationRunner.Result result;
        private final SummaryStatistics versusBase;

        /**
         * Stores one review period's results.
         *
         * @param reviewPeriod N
         * @param result       the run's results
         * @param versusBase   daily profit of this N minus that of the base N, per replication
         */
        Point(int reviewPeriod, ReplicationRunner.Result result, SummaryStatistics versusBase) {
            this.reviewPeriod = reviewPeriod;
            this.result = result;
            this.versusBase = versusBase;
        }

        /**
         * Returns the review period.
         *
         * @return N in days
         */
        public int getReviewPeriod() {
            return reviewPeriod;
        }

        /**
         * Returns the run's results.
         *
         * @return every measure over all replications
         */
        public ReplicationRunner.Result getResult() {
            return result;
        }

        /**
         * Returns the average daily net profit of this N.
         *
         * @return its statistics over the replications
         */
        public SummaryStatistics getDailyProfit() {
            return result.get(StoreSimulation.AVG_DAILY_PROFIT);
        }

        /**
         * Returns how much more this N earns per day than the base N (paired).
         *
         * @return the statistics of (this N) - (base N), with their 95% interval
         */
        public SummaryStatistics getVersusBase() {
            return versusBase;
        }
    }

    private final int baseReviewPeriod;
    private final List<Point> points;

    /**
     * Stores a finished sweep.
     *
     * @param baseReviewPeriod the N everything is compared with
     * @param points           one entry per N, in increasing N
     */
    private ReviewPeriodSweep(int baseReviewPeriod, List<Point> points) {
        this.baseReviewPeriod = baseReviewPeriod;
        this.points = Collections.unmodifiableList(points);
    }

    /**
     * Runs the sweep. The base N (the one in the inputs) is always included.
     *
     * @param base     the inputs; N is replaced, everything else is kept
     * @param fromN    the smallest N to try, at least 1
     * @param toN      the largest N to try, at least fromN
     * @param progress told how many N are done (may be null)
     * @return the sweep
     * @throws IllegalArgumentException if the range or an input is invalid
     */
    public static ReviewPeriodSweep run(StoreParameters base, int fromN, int toN, IntConsumer progress) {
        if (fromN < 1 || toN < fromN) {
            throw new IllegalArgumentException("Choose a range of review periods from 1 day up, with \"from\" no more than \"to\".");
        }
        List<Integer> periods = new ArrayList<>();
        for (int n = fromN; n <= toN; n++) {
            periods.add(n);
        }
        int baseN = base.getReviewPeriod();
        if (!periods.contains(baseN)) {
            periods.add(baseN);
            Collections.sort(periods);
        }
        ReplicationRunner.Result baseResult = ReplicationRunner.run(new StoreSimulation(base), base.getReplications(),
                base.getSeed());
        double[] baseProfit = PairedComparison.values(baseResult, StoreSimulation.AVG_DAILY_PROFIT);
        List<Point> points = new ArrayList<>();
        int done = 0;
        for (int n : periods) {
            ReplicationRunner.Result result;
            if (n == baseN) {
                result = baseResult;
            } else {
                StoreParameters p = base.copy();
                p.setReviewPeriod(n);
                result = ReplicationRunner.run(new StoreSimulation(p), base.getReplications(), base.getSeed());
            }
            double[] profit = PairedComparison.values(result, StoreSimulation.AVG_DAILY_PROFIT);
            points.add(new Point(n, result, PairedComparison.differences(profit, baseProfit)));
            done++;
            if (progress != null) {
                progress.accept(done);
            }
        }
        return new ReviewPeriodSweep(baseN, points);
    }

    /**
     * Counts the review periods a sweep over a range will run.
     *
     * @param base  the inputs (their N is always included)
     * @param fromN the smallest N
     * @param toN   the largest N
     * @return the number of runs
     */
    public static int size(StoreParameters base, int fromN, int toN) {
        int count = Math.max(0, toN - fromN + 1);
        int baseN = base.getReviewPeriod();
        return baseN >= fromN && baseN <= toN ? count : count + 1;
    }

    /**
     * Returns the review period everything is compared with.
     *
     * @return the base N from the inputs
     */
    public int getBaseReviewPeriod() {
        return baseReviewPeriod;
    }

    /**
     * Returns the results for every N.
     *
     * @return one point per N, in increasing N
     */
    public List<Point> getPoints() {
        return points;
    }

    /**
     * Returns the results of the base N.
     *
     * @return the base point
     */
    public Point getBase() {
        return find(baseReviewPeriod);
    }

    /**
     * Returns the N with the highest average daily profit.
     *
     * @return the best point (the smallest N if several tie)
     */
    public Point getBest() {
        Point best = points.get(0);
        for (Point point : points) {
            if (point.getDailyProfit().getMean() > best.getDailyProfit().getMean()) {
                best = point;
            }
        }
        return best;
    }

    /**
     * Finds the best N when every order costs an extra amount. The spec
     * gives no cost per order, but shorter review periods place more orders,
     * so the best N depends on it: net = daily profit - cost x orders per day.
     *
     * @param extraCostPerOrder the extra cost of one order in LE (on top of any cost in the inputs)
     * @param days              the run length in days
     * @return the N with the highest daily profit after that cost (the smallest N if several tie)
     */
    public Point bestForOrderCost(double extraCostPerOrder, int days) {
        Point best = null;
        double bestNet = Double.NEGATIVE_INFINITY;
        for (Point point : points) {
            double ordersPerDay = point.getResult().get(StoreSimulation.ORDERS).getMean() / days;
            double net = point.getDailyProfit().getMean() - extraCostPerOrder * ordersPerDay;
            if (net > bestNet + 1e-12) {
                bestNet = net;
                best = point;
            }
        }
        return best;
    }

    /**
     * Compares one N with the best N, day by day.
     *
     * @param point the N to compare
     * @return the statistics of (this N) - (best N), with their 95% interval
     */
    public SummaryStatistics versusBest(Point point) {
        return PairedComparison.differences(
                PairedComparison.values(point.getResult(), StoreSimulation.AVG_DAILY_PROFIT),
                PairedComparison.values(getBest().getResult(), StoreSimulation.AVG_DAILY_PROFIT));
    }

    /**
     * Finds the results of one N.
     *
     * @param reviewPeriod the N wanted
     * @return its point, or null if it wasn't run
     */
    public Point find(int reviewPeriod) {
        for (Point point : points) {
            if (point.getReviewPeriod() == reviewPeriod) {
                return point;
            }
        }
        return null;
    }

    /**
     * Calculates the cost per order at which one N stops paying off against
     * the base N. Reviewing more often loses fewer sales but places more
     * orders; the spec gives no cost per order, so this says how cheap
     * ordering must be for the extra profit to survive:
     * (extra profit per day) / (extra orders per day).
     *
     * @param point an N with more orders than the base N
     * @param days  the run length in days
     * @return the break-even cost per order in LE, or NaN if the point doesn't order more often
     */
    public double breakEvenOrderCost(Point point, int days) {
        double extraOrdersPerDay = (point.getResult().get(StoreSimulation.ORDERS).getMean()
                - getBase().getResult().get(StoreSimulation.ORDERS).getMean()) / days;
        double extraProfitPerDay = point.getVersusBase().getMean();
        if (!(extraOrdersPerDay > 0)) {
            return Double.NaN;
        }
        return extraProfitPerDay / extraOrdersPerDay;
    }
}
