package sim.store;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import sim.core.ChiSquareTest;
import sim.core.RandomSource;
import sim.core.ReplicationRunner;

/**
 * The Electric Appliance Store model: a periodic-review inventory system
 * for two products that share one storage space.
 *
 * <p>Time moves one day at a time. Every day has three steps:</p>
 * <ol>
 *   <li><b>Morning:</b> orders due today are received into stock.</li>
 *   <li><b>Business hours:</b> the day's demand for A and for B is sampled
 *       and sold from stock. Demand the stock can't cover is a lost sale.</li>
 *   <li><b>Close of business:</b> ending stock and profit are recorded. On
 *       a review day (every N days) an order is placed: its size comes from
 *       the ordering rule, and it is cut if it wouldn't fit in the store.</li>
 * </ol>
 *
 * <p>One object can run many replications; each call to
 * {@link #simulate(RandomSource[], boolean)} starts again from the
 * starting stock.</p>
 */
public final class StoreSimulation implements ReplicationRunner.Model {

    /** Index of the random stream that gives the daily demand for A. */
    public static final int STREAM_DEMAND_A = 0;
    /** Index of the random stream that gives the daily demand for B. */
    public static final int STREAM_DEMAND_B = 1;
    /** Index of the random stream that gives lead times. */
    public static final int STREAM_LEAD_TIME = 2;
    /** Number of random streams one replication uses. */
    public static final int STREAM_COUNT = 3;

    /** Question 1: average stock of A at close of business. */
    public static final String AVG_ENDING_A = "Average ending stock of A (units)";
    /** Question 1: average stock of B at close of business. */
    public static final String AVG_ENDING_B = "Average ending stock of B (units)";
    /** Question 2: net profit averaged over the days of the run. */
    public static final String AVG_DAILY_PROFIT = "Average net profit per day (LE)";
    /** Question 2: net profit added up over the run. */
    public static final String TOTAL_PROFIT = "Net profit per run (LE)";
    /** Question 3: sampled demand for A, averaged over the days. */
    public static final String AVG_DEMAND_A = "Average daily demand for A (units)";
    /** Question 3: sampled demand for B, averaged over the days. */
    public static final String AVG_DEMAND_B = "Average daily demand for B (units)";
    /** Question 4: sampled lead time, averaged over the orders. */
    public static final String AVG_LEAD_TIME = "Average lead time (days)";
    /** Extra: units of A customers asked for but couldn't get, per day. */
    public static final String LOST_A = "Lost sales of A per day (units)";
    /** Extra: units of B customers asked for but couldn't get, per day. */
    public static final String LOST_B = "Lost sales of B per day (units)";
    /** Extra: share of the demand for A that was sold. */
    public static final String SERVICE_A = "Demand for A met (%)";
    /** Extra: share of the demand for B that was sold. */
    public static final String SERVICE_B = "Demand for B met (%)";
    /** Extra: share of days on which at least one sale was lost. */
    public static final String STOCKOUT_DAYS = "Days with a lost sale (%)";
    /** Extra: profit the lost sales would have earned, per day. */
    public static final String LOST_PROFIT = "Profit lost to stockouts per day (LE)";
    /** Extra: storage space taken by the stock at close, averaged over the days. */
    public static final String AVG_SPACE = "Average space used at close (ft3)";
    /** Extra: the most storage space ever taken (right after a delivery). */
    public static final String PEAK_SPACE = "Peak space used (ft3)";
    /** Extra: number of orders placed in the run. */
    public static final String ORDERS = "Orders placed per run";
    /** Extra: average units of A per order. */
    public static final String AVG_ORDER_A = "Average order size of A (units)";
    /** Extra: average units of B per order. */
    public static final String AVG_ORDER_B = "Average order size of B (units)";

    /** Tolerance for comparing amounts of space, so rounding in decimals never changes a decision. */
    private static final double EPSILON = 1e-9;

    private final StoreParameters parameters;
    private final ChiSquareTest demandAFit;
    private final ChiSquareTest demandBFit;
    private final ChiSquareTest leadTimeFit;

    // ---- State of the system (reset at the start of every run) ----
    private int stockA;
    private int stockB;
    private final List<Order> outstandingOrders = new ArrayList<>();

    /**
     * Creates the model for one set of inputs.
     *
     * @param parameters every input of the model
     * @throws IllegalArgumentException if an input is invalid
     */
    public StoreSimulation(StoreParameters parameters) {
        parameters.validate();
        this.parameters = parameters.copy();
        this.demandAFit = new ChiSquareTest(parameters.getDemandA());
        this.demandBFit = new ChiSquareTest(parameters.getDemandB());
        this.leadTimeFit = new ChiSquareTest(parameters.getLeadTime());
    }

    /**
     * Returns how many random streams one replication uses: demand for A,
     * demand for B and lead times.
     *
     * @return 3
     */
    @Override
    public int streamCount() {
        return STREAM_COUNT;
    }

    /**
     * Runs one replication and returns its output measures.
     *
     * @param streams the replication's three random streams
     * @return each output measure by name
     */
    @Override
    public Map<String, Double> runReplication(RandomSource[] streams) {
        return simulate(streams, false).getMeasures();
    }

    /**
     * Runs one replication day by day.
     *
     * @param streams  the three random streams (demand A, demand B, lead time)
     * @param keepDays true to keep one record per day (for the calendar table and charts)
     * @return the measures, the orders and (if asked for) the daily records
     */
    public StoreRun simulate(RandomSource[] streams, boolean keepDays) {
        stockA = parameters.getStartingStockA();
        stockB = parameters.getStartingStockB();
        outstandingOrders.clear();
        List<Order> ordersPlaced = new ArrayList<>();
        List<DayRecord> days = new ArrayList<>();
        RunTotals totals = new RunTotals();

        for (int day = 1; day <= parameters.getRunLengthDays(); day++) {
            DayRecord record = new DayRecord();
            record.day = day;
            record.cycle = (day - 1) / parameters.getReviewPeriod() + 1;
            record.dayInCycle = (day - 1) % parameters.getReviewPeriod() + 1;

            receiveDeliveries(record);
            serveCustomers(record, streams);
            closeDay(record, streams[STREAM_LEAD_TIME], ordersPlaced);

            if (day > parameters.getWarmupDays()) {
                totals.add(record);
            }
            if (keepDays) {
                days.add(record);
            }
        }
        return new StoreRun(totals.toMeasures(), ordersPlaced, days);
    }

    /**
     * Step 1, morning: moves every order due today from "on order" into stock.
     *
     * @param record the day's record; its received and beginning stock are filled in
     */
    private void receiveDeliveries(DayRecord record) {
        Iterator<Order> iterator = outstandingOrders.iterator();
        while (iterator.hasNext()) {
            Order order = iterator.next();
            if (order.getArrivalDay() == record.day) {
                record.receivedA += order.getQuantityA();
                record.receivedB += order.getQuantityB();
                iterator.remove();
            }
        }
        stockA += record.receivedA;
        stockB += record.receivedB;
        record.beginningA = stockA;
        record.beginningB = stockB;
    }

    /**
     * Step 2, business hours: samples the day's demand for each product and
     * sells what the stock allows. Demand beyond the stock is a lost sale.
     *
     * @param record  the day's record; demand, sales, lost sales and ending stock are filled in
     * @param streams the replication's random streams
     */
    private void serveCustomers(DayRecord record, RandomSource[] streams) {
        record.demandARandomNumber = streams[STREAM_DEMAND_A].nextUniform();
        record.demandBRandomNumber = streams[STREAM_DEMAND_B].nextUniform();
        record.demandA = (int) Math.round(parameters.getDemandA().sample(record.demandARandomNumber));
        record.demandB = (int) Math.round(parameters.getDemandB().sample(record.demandBRandomNumber));
        demandAFit.record(parameters.getDemandA().rowFor(record.demandARandomNumber));
        demandBFit.record(parameters.getDemandB().rowFor(record.demandBRandomNumber));

        record.soldA = Math.min(stockA, record.demandA);
        record.soldB = Math.min(stockB, record.demandB);
        record.lostA = record.demandA - record.soldA;
        record.lostB = record.demandB - record.soldB;
        stockA -= record.soldA;
        stockB -= record.soldB;
        record.endingA = stockA;
        record.endingB = stockB;
    }

    /**
     * Step 3, close of business: works out the day's profit and, on a review
     * day, places an order.
     *
     * @param record         the day's record; profit and order details are filled in
     * @param leadTimeStream the random stream for lead times
     * @param ordersPlaced   the run's list of orders, which a new order is added to
     */
    private void closeDay(DayRecord record, RandomSource leadTimeStream, List<Order> ordersPlaced) {
        record.profit = record.soldA * parameters.getProfitPerUnitA()
                + record.soldB * parameters.getProfitPerUnitB()
                - parameters.getHoldingCostPerCubicFootDay() * parameters.spaceUsed(stockA, stockB);

        if (parameters.isReviewDay(record.day)) {
            Order order = decideOrder(record.day, ordersPlaced.size() + 1, leadTimeStream);
            if (order != null) {
                outstandingOrders.add(order);
                ordersPlaced.add(order);
                record.orderPlaced = order;
                record.profit -= parameters.getCostPerOrder();
            }
        }
        record.daysUntilNextDelivery = daysUntilNextDelivery(record.day);
    }

    /**
     * Decides what to order on a review day.
     *
     * <p>The inventory position of a product is its stock on hand plus what
     * is already on order. Under the order-up-to rule the store wants
     * m - position (never less than 0); under the fixed-quantity rule it
     * wants m. The wanted order is then cut to fit the storage space, and a
     * lead time is sampled for it.</p>
     *
     * @param day            the review day
     * @param orderNumber    the number this order gets
     * @param leadTimeStream the random stream for lead times
     * @return the order, or null if nothing is ordered (no lead time is sampled then)
     */
    private Order decideOrder(int day, int orderNumber, RandomSource leadTimeStream) {
        int positionA = stockA;
        int positionB = stockB;
        for (Order order : outstandingOrders) {
            positionA += order.getQuantityA();
            positionB += order.getQuantityB();
        }

        int wantedA;
        int wantedB;
        if (parameters.getOrderPolicy() == OrderPolicy.ORDER_UP_TO) {
            wantedA = Math.max(0, parameters.getMA() - positionA);
            wantedB = Math.max(0, parameters.getMB() - positionB);
        } else {
            wantedA = parameters.getMA();
            wantedB = parameters.getMB();
        }

        int[] fitted = cutToFit(wantedA, wantedB, positionA, positionB);
        if (fitted[0] == 0 && fitted[1] == 0) {
            return null;
        }

        double randomNumber = leadTimeStream.nextUniform();
        int leadTime = (int) Math.round(parameters.getLeadTime().sample(randomNumber));
        leadTimeFit.record(parameters.getLeadTime().rowFor(randomNumber));
        int arrivalDay = parameters.getDeliveryTiming().arrivalDay(day, leadTime);
        return new Order(orderNumber, day, wantedA, wantedB, fitted[0], fitted[1],
                randomNumber, leadTime, arrivalDay);
    }

    /**
     * Applies the storage limit to a wanted order. Stock on hand, orders on
     * the way and the new order must all fit in the store together, so the
     * space is never exceeded when a delivery arrives. If the wanted order
     * needs more than the free space, both products are cut by the same
     * share and rounded down to whole units.
     *
     * @param wantedA   units of A wanted
     * @param wantedB   units of B wanted
     * @param positionA stock of A on hand plus on order
     * @param positionB stock of B on hand plus on order
     * @return the units of A and of B to order
     */
    private int[] cutToFit(int wantedA, int wantedB, int positionA, int positionB) {
        double freeSpace = parameters.getStorageCapacity() - parameters.spaceUsed(positionA, positionB);
        double wantedSpace = parameters.spaceUsed(wantedA, wantedB);
        if (wantedSpace <= freeSpace + EPSILON) {
            return new int[] {wantedA, wantedB};
        }
        double share = Math.max(0, freeSpace) / wantedSpace;
        return new int[] {
            (int) Math.floor(wantedA * share + EPSILON),
            (int) Math.floor(wantedB * share + EPSILON)
        };
    }

    /**
     * Counts the days left until the next delivery, as the textbook's
     * calendar table does at close of business: 0 means it arrives tomorrow
     * morning.
     *
     * @param day today
     * @return days until the soonest outstanding order arrives, or -1 if nothing is on order
     */
    private int daysUntilNextDelivery(int day) {
        int soonest = -1;
        for (Order order : outstandingOrders) {
            int daysLeft = order.getArrivalDay() - day - 1;
            if (soonest < 0 || daysLeft < soonest) {
                soonest = daysLeft;
            }
        }
        return soonest;
    }

    /**
     * Returns the goodness-of-fit counts of the demand for A, over every
     * day this object has simulated.
     *
     * @return the chi-square test for Table 1
     */
    public ChiSquareTest getDemandAFit() {
        return demandAFit;
    }

    /**
     * Returns the goodness-of-fit counts of the demand for B, over every
     * day this object has simulated.
     *
     * @return the chi-square test for Table 2
     */
    public ChiSquareTest getDemandBFit() {
        return demandBFit;
    }

    /**
     * Returns the goodness-of-fit counts of the lead times, over every
     * order this object has placed.
     *
     * @return the chi-square test for Table 3
     */
    public ChiSquareTest getLeadTimeFit() {
        return leadTimeFit;
    }

    /**
     * Adds up one run's daily records and turns the totals into the output
     * measures. Days inside the warm-up are never added.
     */
    private final class RunTotals {

        private int days;
        private long endingA;
        private long endingB;
        private long demandA;
        private long demandB;
        private long soldA;
        private long soldB;
        private long lostA;
        private long lostB;
        private int daysWithLostSale;
        private double profit;
        private double spaceAtClose;
        private double peakSpace;
        private int orders;
        private long leadTimeDays;
        private long orderedA;
        private long orderedB;

        /**
         * Adds one day to the totals.
         *
         * @param record the day's record
         */
        void add(DayRecord record) {
            days++;
            endingA += record.endingA;
            endingB += record.endingB;
            demandA += record.demandA;
            demandB += record.demandB;
            soldA += record.soldA;
            soldB += record.soldB;
            lostA += record.lostA;
            lostB += record.lostB;
            if (record.lostA > 0 || record.lostB > 0) {
                daysWithLostSale++;
            }
            profit += record.profit;
            spaceAtClose += parameters.spaceUsed(record.endingA, record.endingB);
            peakSpace = Math.max(peakSpace, parameters.spaceUsed(record.beginningA, record.beginningB));
            if (record.orderPlaced != null) {
                orders++;
                leadTimeDays += record.orderPlaced.getLeadTime();
                orderedA += record.orderPlaced.getQuantityA();
                orderedB += record.orderPlaced.getQuantityB();
            }
        }

        /**
         * Turns the totals into the run's output measures. An average over
         * nothing (for example the lead time in a run with no orders) is
         * NaN, which the statistics skip.
         *
         * @return each measure by name, always in the same order
         */
        Map<String, Double> toMeasures() {
            Map<String, Double> measures = new LinkedHashMap<>();
            measures.put(AVG_ENDING_A, (double) endingA / days);
            measures.put(AVG_ENDING_B, (double) endingB / days);
            measures.put(AVG_DAILY_PROFIT, profit / days);
            measures.put(TOTAL_PROFIT, profit);
            measures.put(AVG_DEMAND_A, (double) demandA / days);
            measures.put(AVG_DEMAND_B, (double) demandB / days);
            measures.put(AVG_LEAD_TIME, orders == 0 ? Double.NaN : (double) leadTimeDays / orders);
            measures.put(LOST_A, (double) lostA / days);
            measures.put(LOST_B, (double) lostB / days);
            measures.put(SERVICE_A, demandA == 0 ? Double.NaN : 100.0 * soldA / demandA);
            measures.put(SERVICE_B, demandB == 0 ? Double.NaN : 100.0 * soldB / demandB);
            measures.put(STOCKOUT_DAYS, 100.0 * daysWithLostSale / days);
            measures.put(LOST_PROFIT, (lostA * parameters.getProfitPerUnitA()
                    + lostB * parameters.getProfitPerUnitB()) / days);
            measures.put(AVG_SPACE, spaceAtClose / days);
            measures.put(PEAK_SPACE, peakSpace);
            measures.put(ORDERS, (double) orders);
            measures.put(AVG_ORDER_A, orders == 0 ? Double.NaN : (double) orderedA / orders);
            measures.put(AVG_ORDER_B, orders == 0 ? Double.NaN : (double) orderedB / orders);
            return measures;
        }
    }
}
