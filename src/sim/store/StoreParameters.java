package sim.store;

import sim.core.DiscreteDistribution;
import sim.core.Formatting;

/**
 * Every input of the store model in one place, with the spec's values as
 * the defaults. The simulation reads all of its numbers from here, so no
 * number is hard-coded in its logic.
 */
public final class StoreParameters {

    private DiscreteDistribution demandA;
    private DiscreteDistribution demandB;
    private DiscreteDistribution leadTime;
    private int reviewPeriod;
    private int mA;
    private int mB;
    private OrderPolicy orderPolicy;
    private DeliveryTiming deliveryTiming;
    private double spacePerUnitA;
    private double spacePerUnitB;
    private double storageCapacity;
    private double profitPerUnitA;
    private double profitPerUnitB;
    private int startingStockA;
    private int startingStockB;
    private double costPerOrder;
    private double holdingCostPerCubicFootDay;
    private int runLengthDays;
    private int warmupDays;
    private int replications;
    private long seed;

    /**
     * Creates the parameters exactly as the spec gives them (Tables 1 to 3,
     * 1 and 4 ft3 per unit, 20 and 80 LE profit, 300 ft3 of space, a start of
     * 100 A and 20 B, the policy N = 4, mA = 160, mB = 40), plus the choices
     * made in ASSUMPTIONS.md (order-up-to levels, textbook delivery timing,
     * 360 days, no warm-up, no extra costs, 100 replications, seed 12345).
     *
     * @return a new set of spec parameters
     */
    public static StoreParameters specDefaults() {
        StoreParameters p = new StoreParameters();
        p.demandA = new DiscreteDistribution("Table 1: daily demand for A",
                new double[] {5, 10, 15, 20, 25}, new double[] {0.05, 0.10, 0.25, 0.30, 0.30});
        p.demandB = new DiscreteDistribution("Table 2: daily demand for B",
                new double[] {3, 4, 5}, new double[] {0.50, 0.35, 0.15});
        p.leadTime = new DiscreteDistribution("Table 3: lead time",
                new double[] {1, 2, 3}, new double[] {0.40, 0.35, 0.25});
        p.reviewPeriod = 4;
        p.mA = 160;
        p.mB = 40;
        p.orderPolicy = OrderPolicy.ORDER_UP_TO;
        p.deliveryTiming = DeliveryTiming.TEXTBOOK;
        p.spacePerUnitA = 1;
        p.spacePerUnitB = 4;
        p.storageCapacity = 300;
        p.profitPerUnitA = 20;
        p.profitPerUnitB = 80;
        p.startingStockA = 100;
        p.startingStockB = 20;
        p.costPerOrder = 0;
        p.holdingCostPerCubicFootDay = 0;
        p.runLengthDays = 360;
        p.warmupDays = 0;
        p.replications = 100;
        p.seed = 12345;
        return p;
    }

    /**
     * Makes an independent copy, so a scenario (for example N = 3) can change
     * one setting without touching the original.
     *
     * @return a copy with the same values
     */
    public StoreParameters copy() {
        StoreParameters c = new StoreParameters();
        c.demandA = demandA;
        c.demandB = demandB;
        c.leadTime = leadTime;
        c.reviewPeriod = reviewPeriod;
        c.mA = mA;
        c.mB = mB;
        c.orderPolicy = orderPolicy;
        c.deliveryTiming = deliveryTiming;
        c.spacePerUnitA = spacePerUnitA;
        c.spacePerUnitB = spacePerUnitB;
        c.storageCapacity = storageCapacity;
        c.profitPerUnitA = profitPerUnitA;
        c.profitPerUnitB = profitPerUnitB;
        c.startingStockA = startingStockA;
        c.startingStockB = startingStockB;
        c.costPerOrder = costPerOrder;
        c.holdingCostPerCubicFootDay = holdingCostPerCubicFootDay;
        c.runLengthDays = runLengthDays;
        c.warmupDays = warmupDays;
        c.replications = replications;
        c.seed = seed;
        return c;
    }

    /**
     * Checks that every input makes sense and explains the first problem found.
     *
     * @throws IllegalArgumentException with a message the user can act on
     */
    public void validate() {
        requireWholeNonNegative(demandA, "Daily demand for A");
        requireWholeNonNegative(demandB, "Daily demand for B");
        requireWholeNonNegative(leadTime, "Lead time");
        if (orderPolicy == null || deliveryTiming == null) {
            throw new IllegalArgumentException("Choose an option for every model rule.");
        }
        if (deliveryTiming == DeliveryTiming.NEXT_MORNING && leadTime.minValue() < 1) {
            throw new IllegalArgumentException("With \"lead time 1 = next morning\", every lead time must be at least 1 day.");
        }
        if (reviewPeriod < 1) {
            throw new IllegalArgumentException("The review period N must be at least 1 day.");
        }
        if (mA < 0 || mB < 0) {
            throw new IllegalArgumentException("mA and mB can't be negative.");
        }
        if (!(spacePerUnitA > 0) || !(spacePerUnitB > 0)) {
            throw new IllegalArgumentException("Each unit must take up more than 0 ft3.");
        }
        if (!(storageCapacity > 0)) {
            throw new IllegalArgumentException("The storage space must be more than 0 ft3.");
        }
        if (profitPerUnitA < 0 || profitPerUnitB < 0) {
            throw new IllegalArgumentException("Profit per unit can't be negative.");
        }
        if (startingStockA < 0 || startingStockB < 0) {
            throw new IllegalArgumentException("Starting stock can't be negative.");
        }
        if (spaceUsed(startingStockA, startingStockB) > storageCapacity + 1e-9) {
            throw new IllegalArgumentException("The starting stock needs more than the "
                    + Formatting.number(storageCapacity) + " ft3 of storage space.");
        }
        if (costPerOrder < 0 || holdingCostPerCubicFootDay < 0) {
            throw new IllegalArgumentException("Costs can't be negative.");
        }
        if (runLengthDays < 1) {
            throw new IllegalArgumentException("The run must last at least 1 day.");
        }
        if (warmupDays < 0 || warmupDays >= runLengthDays) {
            throw new IllegalArgumentException("The warm-up must be at least 0 days and shorter than the run.");
        }
        if (replications < 1) {
            throw new IllegalArgumentException("Run at least one replication.");
        }
    }

    /**
     * Fails with a clear message unless a distribution exists and holds only
     * whole numbers of 0 or more (units and days can't be fractions).
     *
     * @param distribution the distribution to check
     * @param what         its name for the message
     */
    private static void requireWholeNonNegative(DiscreteDistribution distribution, String what) {
        if (distribution == null) {
            throw new IllegalArgumentException(what + " has no table.");
        }
        if (distribution.minValue() < 0 || !distribution.hasOnlyWholeValues()) {
            throw new IllegalArgumentException(what + " must be whole numbers of 0 or more.");
        }
    }

    /**
     * Works out how much storage space some stock takes.
     *
     * @param unitsA units of product A
     * @param unitsB units of product B
     * @return the space in ft3
     */
    public double spaceUsed(double unitsA, double unitsB) {
        return unitsA * spacePerUnitA + unitsB * spacePerUnitB;
    }

    /**
     * Tells whether a day is a review day (day N, 2N, 3N, ...), when an order is placed at close.
     *
     * @param day the day number, starting at 1
     * @return true on review days
     */
    public boolean isReviewDay(int day) {
        return day % reviewPeriod == 0;
    }

    /**
     * Works out the most the store can earn in a day on average: every unit
     * demanded is sold, E[demand A] x profit A + E[demand B] x profit B.
     * Simulated profit can never average more than this.
     *
     * @return the profit ceiling in LE per day
     */
    public double profitCeilingPerDay() {
        return demandA.theoreticalMean() * profitPerUnitA + demandB.theoreticalMean() * profitPerUnitB;
    }

    /**
     * Returns the daily demand distribution for product A (Table 1).
     *
     * @return the demand distribution for A
     */
    public DiscreteDistribution getDemandA() {
        return demandA;
    }

    /**
     * Sets the daily demand distribution for product A (Table 1).
     *
     * @param distribution the new distribution
     */
    public void setDemandA(DiscreteDistribution distribution) {
        this.demandA = distribution;
    }

    /**
     * Returns the daily demand distribution for product B (Table 2).
     *
     * @return the demand distribution for B
     */
    public DiscreteDistribution getDemandB() {
        return demandB;
    }

    /**
     * Sets the daily demand distribution for product B (Table 2).
     *
     * @param distribution the new distribution
     */
    public void setDemandB(DiscreteDistribution distribution) {
        this.demandB = distribution;
    }

    /**
     * Returns the lead-time distribution (Table 3).
     *
     * @return the lead-time distribution, in days
     */
    public DiscreteDistribution getLeadTime() {
        return leadTime;
    }

    /**
     * Sets the lead-time distribution (Table 3).
     *
     * @param distribution the new distribution
     */
    public void setLeadTime(DiscreteDistribution distribution) {
        this.leadTime = distribution;
    }

    /**
     * Returns the review period N.
     *
     * @return days between reviews (4 in the spec)
     */
    public int getReviewPeriod() {
        return reviewPeriod;
    }

    /**
     * Sets the review period N.
     *
     * @param days days between reviews, at least 1
     */
    public void setReviewPeriod(int days) {
        this.reviewPeriod = days;
    }

    /**
     * Returns mA: the level product A is ordered up to, or its fixed order
     * size under the fixed-quantity rule.
     *
     * @return units (160 in the spec)
     */
    public int getMA() {
        return mA;
    }

    /**
     * Sets mA.
     *
     * @param units the order-up-to level (or fixed order size) of A
     */
    public void setMA(int units) {
        this.mA = units;
    }

    /**
     * Returns mB: the level product B is ordered up to, or its fixed order
     * size under the fixed-quantity rule.
     *
     * @return units (40 in the spec)
     */
    public int getMB() {
        return mB;
    }

    /**
     * Sets mB.
     *
     * @param units the order-up-to level (or fixed order size) of B
     */
    public void setMB(int units) {
        this.mB = units;
    }

    /**
     * Returns what mA and mB mean when ordering.
     *
     * @return order-up-to levels or fixed order sizes
     */
    public OrderPolicy getOrderPolicy() {
        return orderPolicy;
    }

    /**
     * Sets what mA and mB mean when ordering.
     *
     * @param policy order-up-to levels or fixed order sizes
     */
    public void setOrderPolicy(OrderPolicy policy) {
        this.orderPolicy = policy;
    }

    /**
     * Returns the rule for the day an order arrives.
     *
     * @return the delivery timing
     */
    public DeliveryTiming getDeliveryTiming() {
        return deliveryTiming;
    }

    /**
     * Sets the rule for the day an order arrives.
     *
     * @param timing the delivery timing
     */
    public void setDeliveryTiming(DeliveryTiming timing) {
        this.deliveryTiming = timing;
    }

    /**
     * Returns the space one unit of A takes.
     *
     * @return ft3 (1 in the spec)
     */
    public double getSpacePerUnitA() {
        return spacePerUnitA;
    }

    /**
     * Sets the space one unit of A takes.
     *
     * @param cubicFeet the space per unit
     */
    public void setSpacePerUnitA(double cubicFeet) {
        this.spacePerUnitA = cubicFeet;
    }

    /**
     * Returns the space one unit of B takes.
     *
     * @return ft3 (4 in the spec)
     */
    public double getSpacePerUnitB() {
        return spacePerUnitB;
    }

    /**
     * Sets the space one unit of B takes.
     *
     * @param cubicFeet the space per unit
     */
    public void setSpacePerUnitB(double cubicFeet) {
        this.spacePerUnitB = cubicFeet;
    }

    /**
     * Returns the total storage space.
     *
     * @return ft3 (300 in the spec)
     */
    public double getStorageCapacity() {
        return storageCapacity;
    }

    /**
     * Sets the total storage space.
     *
     * @param cubicFeet the space available
     */
    public void setStorageCapacity(double cubicFeet) {
        this.storageCapacity = cubicFeet;
    }

    /**
     * Returns the net profit on one unit of A.
     *
     * @return LE (20 in the spec)
     */
    public double getProfitPerUnitA() {
        return profitPerUnitA;
    }

    /**
     * Sets the net profit on one unit of A.
     *
     * @param pounds profit per unit in LE
     */
    public void setProfitPerUnitA(double pounds) {
        this.profitPerUnitA = pounds;
    }

    /**
     * Returns the net profit on one unit of B.
     *
     * @return LE (80 in the spec)
     */
    public double getProfitPerUnitB() {
        return profitPerUnitB;
    }

    /**
     * Sets the net profit on one unit of B.
     *
     * @param pounds profit per unit in LE
     */
    public void setProfitPerUnitB(double pounds) {
        this.profitPerUnitB = pounds;
    }

    /**
     * Returns the stock of A on the morning of day 1.
     *
     * @return units (100 in the spec)
     */
    public int getStartingStockA() {
        return startingStockA;
    }

    /**
     * Sets the stock of A on the morning of day 1.
     *
     * @param units starting stock
     */
    public void setStartingStockA(int units) {
        this.startingStockA = units;
    }

    /**
     * Returns the stock of B on the morning of day 1.
     *
     * @return units (20 in the spec)
     */
    public int getStartingStockB() {
        return startingStockB;
    }

    /**
     * Sets the stock of B on the morning of day 1.
     *
     * @param units starting stock
     */
    public void setStartingStockB(int units) {
        this.startingStockB = units;
    }

    /**
     * Returns the optional fixed cost of placing one order (an extra feature).
     *
     * @return LE per order (0 by default)
     */
    public double getCostPerOrder() {
        return costPerOrder;
    }

    /**
     * Sets the optional fixed cost of placing one order.
     *
     * @param pounds LE per order
     */
    public void setCostPerOrder(double pounds) {
        this.costPerOrder = pounds;
    }

    /**
     * Returns the optional cost of keeping stock (an extra feature).
     *
     * @return LE per ft3 of ending stock per day (0 by default)
     */
    public double getHoldingCostPerCubicFootDay() {
        return holdingCostPerCubicFootDay;
    }

    /**
     * Sets the optional cost of keeping stock.
     *
     * @param pounds LE per ft3 of ending stock per day
     */
    public void setHoldingCostPerCubicFootDay(double pounds) {
        this.holdingCostPerCubicFootDay = pounds;
    }

    /**
     * Returns the length of one run.
     *
     * @return days (360 by default)
     */
    public int getRunLengthDays() {
        return runLengthDays;
    }

    /**
     * Sets the length of one run.
     *
     * @param days at least 1
     */
    public void setRunLengthDays(int days) {
        this.runLengthDays = days;
    }

    /**
     * Returns how many days at the start of each run are left out of the averages.
     *
     * @return warm-up days (0 by default)
     */
    public int getWarmupDays() {
        return warmupDays;
    }

    /**
     * Sets how many days at the start of each run are left out of the averages.
     *
     * @param days at least 0 and shorter than the run
     */
    public void setWarmupDays(int days) {
        this.warmupDays = days;
    }

    /**
     * Returns the number of replications to run.
     *
     * @return R
     */
    public int getReplications() {
        return replications;
    }

    /**
     * Sets the number of replications to run.
     *
     * @param count R, at least 1
     */
    public void setReplications(int count) {
        this.replications = count;
    }

    /**
     * Returns the seed that fixes every random number of a run.
     *
     * @return the seed
     */
    public long getSeed() {
        return seed;
    }

    /**
     * Sets the seed that fixes every random number of a run.
     *
     * @param seed any whole number
     */
    public void setSeed(long seed) {
        this.seed = seed;
    }
}
