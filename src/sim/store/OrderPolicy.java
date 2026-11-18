package sim.store;

/**
 * What mA and mB mean when an order is placed. The spec can be read
 * either way, so both are offered; the order-up-to policy is the default.
 */
public enum OrderPolicy {

    /** mA and mB are levels to order up to: order = m - (stock on hand + on order). The textbook's (M, N) system. */
    ORDER_UP_TO("Order-up-to levels: order m minus stock (textbook)"),

    /** mA and mB are fixed amounts ordered every review day. */
    FIXED_QUANTITY("Fixed order sizes: order m every N days");

    private final String description;

    /**
     * Gives the policy the text shown in the program.
     *
     * @param description the text for drop-down lists and reports
     */
    OrderPolicy(String description) {
        this.description = description;
    }

    /**
     * Returns the text shown for this policy.
     *
     * @return the policy's description
     */
    @Override
    public String toString() {
        return description;
    }
}
