package sim.store;

/**
 * One order placed at the close of a review day: how much of A and B was
 * wanted, how much was actually ordered after the space check, its lead
 * time, and the day it arrives.
 */
public final class Order {

    private final int number;
    private final int dayPlaced;
    private final int wantedA;
    private final int wantedB;
    private final int quantityA;
    private final int quantityB;
    private final double leadTimeRandomNumber;
    private final int leadTime;
    private final int arrivalDay;

    /**
     * Creates an order.
     *
     * @param number               1 for the first order of a run, 2 for the next, ...
     * @param dayPlaced            the day at whose close the order was placed
     * @param wantedA              units of A the ordering rule asked for
     * @param wantedB              units of B the ordering rule asked for
     * @param quantityA            units of A ordered after the space check
     * @param quantityB            units of B ordered after the space check
     * @param leadTimeRandomNumber the uniform random number that gave the lead time
     * @param leadTime             the lead time L in days
     * @param arrivalDay           the day at whose start the order is received
     */
    public Order(int number, int dayPlaced, int wantedA, int wantedB, int quantityA, int quantityB,
            double leadTimeRandomNumber, int leadTime, int arrivalDay) {
        this.number = number;
        this.dayPlaced = dayPlaced;
        this.wantedA = wantedA;
        this.wantedB = wantedB;
        this.quantityA = quantityA;
        this.quantityB = quantityB;
        this.leadTimeRandomNumber = leadTimeRandomNumber;
        this.leadTime = leadTime;
        this.arrivalDay = arrivalDay;
    }

    /**
     * Returns the order's number within its run.
     *
     * @return 1, 2, 3, ...
     */
    public int getNumber() {
        return number;
    }

    /**
     * Returns the day the order was placed.
     *
     * @return the review day, at close of business
     */
    public int getDayPlaced() {
        return dayPlaced;
    }

    /**
     * Returns the units of A the ordering rule asked for, before the space check.
     *
     * @return units of A wanted
     */
    public int getWantedA() {
        return wantedA;
    }

    /**
     * Returns the units of B the ordering rule asked for, before the space check.
     *
     * @return units of B wanted
     */
    public int getWantedB() {
        return wantedB;
    }

    /**
     * Returns the units of A actually ordered.
     *
     * @return units of A
     */
    public int getQuantityA() {
        return quantityA;
    }

    /**
     * Returns the units of B actually ordered.
     *
     * @return units of B
     */
    public int getQuantityB() {
        return quantityB;
    }

    /**
     * Tells whether the space check cut this order below what was wanted.
     *
     * @return true if less was ordered than the rule asked for
     */
    public boolean wasCut() {
        return quantityA < wantedA || quantityB < wantedB;
    }

    /**
     * Returns the uniform random number used to draw the lead time.
     *
     * @return u in (0, 1]
     */
    public double getLeadTimeRandomNumber() {
        return leadTimeRandomNumber;
    }

    /**
     * Returns the lead time.
     *
     * @return L in days
     */
    public int getLeadTime() {
        return leadTime;
    }

    /**
     * Returns the day the order arrives.
     *
     * @return the day at whose start the units are received
     */
    public int getArrivalDay() {
        return arrivalDay;
    }
}
