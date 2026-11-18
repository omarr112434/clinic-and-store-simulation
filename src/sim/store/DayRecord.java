package sim.store;

/**
 * One row of the store's calendar table: what happened on one day. The
 * simulation fills it in (the fields are visible inside this package only);
 * the rest of the program reads it through the getters.
 */
public final class DayRecord {

    int day;
    int cycle;
    int dayInCycle;
    int receivedA;
    int receivedB;
    int beginningA;
    int beginningB;
    double demandARandomNumber;
    int demandA;
    double demandBRandomNumber;
    int demandB;
    int soldA;
    int soldB;
    int lostA;
    int lostB;
    int endingA;
    int endingB;
    double profit;
    Order orderPlaced;
    int daysUntilNextDelivery = -1;

    /**
     * Returns the day number.
     *
     * @return 1, 2, 3, ...
     */
    public int getDay() {
        return day;
    }

    /**
     * Returns the review cycle the day belongs to (cycle 1 is days 1 to N).
     *
     * @return the cycle number
     */
    public int getCycle() {
        return cycle;
    }

    /**
     * Returns the day's position inside its cycle.
     *
     * @return 1 to N
     */
    public int getDayInCycle() {
        return dayInCycle;
    }

    /**
     * Returns the units of A received at the start of the day.
     *
     * @return units delivered this morning
     */
    public int getReceivedA() {
        return receivedA;
    }

    /**
     * Returns the units of B received at the start of the day.
     *
     * @return units delivered this morning
     */
    public int getReceivedB() {
        return receivedB;
    }

    /**
     * Returns the stock of A at the start of business, after the morning delivery.
     *
     * @return beginning units of A
     */
    public int getBeginningA() {
        return beginningA;
    }

    /**
     * Returns the stock of B at the start of business, after the morning delivery.
     *
     * @return beginning units of B
     */
    public int getBeginningB() {
        return beginningB;
    }

    /**
     * Returns the uniform random number that gave the day's demand for A.
     *
     * @return u in (0, 1]
     */
    public double getDemandARandomNumber() {
        return demandARandomNumber;
    }

    /**
     * Returns the day's demand for A.
     *
     * @return units asked for
     */
    public int getDemandA() {
        return demandA;
    }

    /**
     * Returns the uniform random number that gave the day's demand for B.
     *
     * @return u in (0, 1]
     */
    public double getDemandBRandomNumber() {
        return demandBRandomNumber;
    }

    /**
     * Returns the day's demand for B.
     *
     * @return units asked for
     */
    public int getDemandB() {
        return demandB;
    }

    /**
     * Returns the units of A sold today.
     *
     * @return units of A sold
     */
    public int getSoldA() {
        return soldA;
    }

    /**
     * Returns the units of B sold today.
     *
     * @return units of B sold
     */
    public int getSoldB() {
        return soldB;
    }

    /**
     * Returns the demand for A that the stock couldn't cover (a lost sale).
     *
     * @return units of A not sold
     */
    public int getLostA() {
        return lostA;
    }

    /**
     * Returns the demand for B that the stock couldn't cover (a lost sale).
     *
     * @return units of B not sold
     */
    public int getLostB() {
        return lostB;
    }

    /**
     * Returns the stock of A at the close of business.
     *
     * @return ending units of A
     */
    public int getEndingA() {
        return endingA;
    }

    /**
     * Returns the stock of B at the close of business.
     *
     * @return ending units of B
     */
    public int getEndingB() {
        return endingB;
    }

    /**
     * Returns the day's net profit: units sold times unit profit, minus any optional costs.
     *
     * @return profit in LE
     */
    public double getProfit() {
        return profit;
    }

    /**
     * Returns the order placed at today's close, if any.
     *
     * @return the order, or null on days without an order
     */
    public Order getOrderPlaced() {
        return orderPlaced;
    }

    /**
     * Returns how many more days pass before the next delivery, counted at
     * close as in the textbook's table (0 means it arrives tomorrow morning).
     *
     * @return days until the next delivery, or -1 if nothing is on order
     */
    public int getDaysUntilNextDelivery() {
        return daysUntilNextDelivery;
    }
}
