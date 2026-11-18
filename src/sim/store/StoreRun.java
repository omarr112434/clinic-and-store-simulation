package sim.store;

import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * Everything one replication of the store produced: the output measures,
 * every order, and (when asked for) one record per day for the calendar
 * table and the charts.
 */
public final class StoreRun {

    private final Map<String, Double> measures;
    private final List<Order> orders;
    private final List<DayRecord> days;

    /**
     * Stores the results of one replication.
     *
     * @param measures each output measure by name
     * @param orders   every order placed, in order
     * @param days     one record per day, or an empty list if days weren't kept
     */
    StoreRun(Map<String, Double> measures, List<Order> orders, List<DayRecord> days) {
        this.measures = Collections.unmodifiableMap(measures);
        this.orders = Collections.unmodifiableList(orders);
        this.days = Collections.unmodifiableList(days);
    }

    /**
     * Returns the output measures of the replication.
     *
     * @return measure name to value
     */
    public Map<String, Double> getMeasures() {
        return measures;
    }

    /**
     * Returns every order placed during the run.
     *
     * @return the orders, first to last
     */
    public List<Order> getOrders() {
        return orders;
    }

    /**
     * Returns one record per day (only if the run was asked to keep them).
     *
     * @return the days, first to last
     */
    public List<DayRecord> getDays() {
        return days;
    }
}
