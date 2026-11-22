package sim.store;

/**
 * When an order placed at the close of day t arrives, given its lead time L.
 * The spec only says orders "arrive at the start of a business day, set by
 * the lead time", so both readings are offered.
 */
public enum DeliveryTiming {

    /**
     * Arrives at the start of day t + L + 1, as in the textbook's (M, N)
     * table: "days until order arrives" counts down to 0, and the order is
     * there the next morning. This is the default.
     */
    TEXTBOOK("Start of day t + L + 1 (textbook (M, N) table)"),

    /** Arrives at the start of day t + L, so a lead time of 1 means the next morning. */
    NEXT_MORNING("Start of day t + L (lead time 1 = next morning)");

    private final String description;

    /**
     * Gives the timing rule the text shown in the program.
     *
     * @param description the text for drop-down lists and reports
     */
    DeliveryTiming(String description) {
        this.description = description;
    }

    /**
     * Calculates the day an order arrives.
     *
     * @param orderDay the day the order was placed (at close of business)
     * @param leadTime the lead time L in days
     * @return the day at whose start the order is received
     */
    public int arrivalDay(int orderDay, int leadTime) {
        return this == TEXTBOOK ? orderDay + leadTime + 1 : orderDay + leadTime;
    }

    /**
     * Returns the text shown for this rule.
     *
     * @return the rule's description
     */
    @Override
    public String toString() {
        return description;
    }
}
