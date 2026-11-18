package sim.store;

import java.util.List;

import sim.core.Formatting;

/**
 * Turns the daily records of a store run into the rows of a calendar
 * table, laid out like the textbook's (M, N) inventory table but with two
 * products: beginning stock, random digits and demand, sales, lost sales,
 * ending stock, profit, the order and its lead time, and the days until
 * the next delivery.
 */
public final class StoreCalendar {

    /** Text shown in a cell that has nothing to report. */
    public static final String EMPTY = "-";

    private static final String[] COLUMNS = {
        "Day", "Cycle", "Day in cycle",
        "Received A", "Received B", "Begin A", "Begin B",
        "RD demand A", "Demand A", "RD demand B", "Demand B",
        "Sold A", "Sold B", "Lost A", "Lost B", "End A", "End B", "Profit (LE)",
        "Wanted A", "Wanted B", "Order A", "Order B",
        "RD lead time", "Lead time (days)", "Days until delivery"
    };

    /**
     * Not used: this class only holds static methods.
     */
    private StoreCalendar() {
    }

    /**
     * Returns the column headings of the calendar table.
     *
     * @return the headings, left to right
     */
    public static String[] columns() {
        return COLUMNS.clone();
    }

    /**
     * Builds the rows of the calendar table for the first days of a run.
     * Random numbers are shown as random digits (for example 0.37 as "37").
     *
     * @param days       the run's daily records
     * @param parameters the inputs the run used (for the random-digit ranges)
     * @param maxDays    how many days to show at most
     * @return one row of text per day, in the order of {@link #columns()}
     */
    public static String[][] rows(List<DayRecord> days, StoreParameters parameters, int maxDays) {
        int count = Math.min(maxDays, days.size());
        String[][] rows = new String[count][];
        for (int i = 0; i < count; i++) {
            rows[i] = row(days.get(i), parameters);
        }
        return rows;
    }

    /**
     * Builds one row of the calendar table.
     *
     * @param day        the day's record
     * @param parameters the inputs the run used
     * @return the row's cells as text
     */
    private static String[] row(DayRecord day, StoreParameters parameters) {
        Order order = day.getOrderPlaced();
        boolean anyOrderOnTheWay = day.getDaysUntilNextDelivery() >= 0;
        return new String[] {
            String.valueOf(day.getDay()),
            String.valueOf(day.getCycle()),
            String.valueOf(day.getDayInCycle()),
            day.getReceivedA() > 0 || day.getReceivedB() > 0 ? String.valueOf(day.getReceivedA()) : EMPTY,
            day.getReceivedA() > 0 || day.getReceivedB() > 0 ? String.valueOf(day.getReceivedB()) : EMPTY,
            String.valueOf(day.getBeginningA()),
            String.valueOf(day.getBeginningB()),
            parameters.getDemandA().digitsFor(day.getDemandARandomNumber()),
            String.valueOf(day.getDemandA()),
            parameters.getDemandB().digitsFor(day.getDemandBRandomNumber()),
            String.valueOf(day.getDemandB()),
            String.valueOf(day.getSoldA()),
            String.valueOf(day.getSoldB()),
            String.valueOf(day.getLostA()),
            String.valueOf(day.getLostB()),
            String.valueOf(day.getEndingA()),
            String.valueOf(day.getEndingB()),
            Formatting.number(day.getProfit()),
            order == null ? EMPTY : String.valueOf(order.getWantedA()),
            order == null ? EMPTY : String.valueOf(order.getWantedB()),
            order == null ? EMPTY : String.valueOf(order.getQuantityA()),
            order == null ? EMPTY : String.valueOf(order.getQuantityB()),
            order == null ? EMPTY : parameters.getLeadTime().digitsFor(order.getLeadTimeRandomNumber()),
            order == null ? EMPTY : String.valueOf(order.getLeadTime()),
            anyOrderOnTheWay ? String.valueOf(day.getDaysUntilNextDelivery()) : EMPTY
        };
    }
}
