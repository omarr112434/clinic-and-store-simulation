package sim.core;

import java.util.Locale;

/**
 * A discrete probability distribution given as a table of values and
 * probabilities, exactly like the tables in the project spec.
 *
 * <p>It builds the cumulative table, gives each value its range of random
 * digits (for hand simulation), samples values by the inverse-transform
 * method, and computes the theoretical mean E[X] = sum of x * p(x).</p>
 */
public final class DiscreteDistribution {

    /** Largest allowed gap between the probability total and 1. */
    public static final double SUM_TOLERANCE = 1e-6;

    /** Cumulative probabilities are rounded to this many decimals so 0.15 + 0.25 is exactly 0.40. */
    private static final double CUMULATIVE_ROUNDING = 1e12;

    private final String name;
    private final double[] values;
    private final double[] probabilities;
    private final double[] cumulative;
    private final String[] labels;

    /**
     * Creates a numeric distribution and checks it.
     *
     * @param name          what the values are, e.g. "Time between arrivals"
     * @param values        the possible values, in table order
     * @param probabilities the probability of each value
     * @throws IllegalArgumentException if the table is invalid (see the other constructor)
     */
    public DiscreteDistribution(String name, double[] values, double[] probabilities) {
        this(name, values, probabilities, null);
    }

    /**
     * Creates a distribution whose values can carry text labels (for example
     * "Middle-age" and "Elderly"), and checks it.
     *
     * @param name          what the values are, used in error messages
     * @param values        the possible values, in table order
     * @param probabilities the probability of each value
     * @param labels        text for each value, or null to show the numbers
     * @throws IllegalArgumentException if the table is empty, the columns differ in
     *         length, a value is not a number, a probability is outside 0..1,
     *         or the probabilities don't add up to 1
     */
    public DiscreteDistribution(String name, double[] values, double[] probabilities, String[] labels) {
        if (values == null || probabilities == null || values.length == 0) {
            throw new IllegalArgumentException(name + ": the table needs at least one row.");
        }
        if (values.length != probabilities.length) {
            throw new IllegalArgumentException(name + ": every value needs exactly one probability.");
        }
        if (labels != null && labels.length != values.length) {
            throw new IllegalArgumentException(name + ": every value needs exactly one label.");
        }
        double total = 0;
        for (int i = 0; i < values.length; i++) {
            if (Double.isNaN(values[i]) || Double.isInfinite(values[i])) {
                throw new IllegalArgumentException(name + ": row " + (i + 1) + " has no valid value.");
            }
            double p = probabilities[i];
            if (!(p >= 0 && p <= 1)) {
                throw new IllegalArgumentException(name + ": the probability in row " + (i + 1)
                        + " must be between 0 and 1.");
            }
            total += p;
        }
        if (Math.abs(total - 1.0) > SUM_TOLERANCE) {
            throw new IllegalArgumentException(name + ": the probabilities add up to "
                    + Formatting.fixed(total, 4) + ", but they must add up to 1.");
        }
        this.name = name;
        this.values = values.clone();
        this.probabilities = probabilities.clone();
        this.labels = labels == null ? null : labels.clone();
        this.cumulative = buildCumulative(this.probabilities);
    }

    /**
     * Builds the cumulative column: each row holds the sum of the
     * probabilities up to and including that row. The last row is set to
     * exactly 1 so that rounding can never leave a gap.
     *
     * @param probabilities the probability column
     * @return the cumulative column
     */
    private static double[] buildCumulative(double[] probabilities) {
        double[] result = new double[probabilities.length];
        double runningTotal = 0;
        for (int i = 0; i < probabilities.length; i++) {
            runningTotal += probabilities[i];
            result[i] = Math.round(runningTotal * CUMULATIVE_ROUNDING) / CUMULATIVE_ROUNDING;
        }
        result[result.length - 1] = 1.0;
        return result;
    }

    /**
     * Turns a uniform random number into a value by the inverse-transform
     * method: returns the first value whose cumulative probability is at
     * least u.
     *
     * @param u a uniform random number, 0 &lt; u &lt;= 1
     * @return the sampled value
     */
    public double sample(double u) {
        return values[rowFor(u)];
    }

    /**
     * Draws the next random number from a source and samples a value with it.
     *
     * @param source where the random number comes from
     * @return the sampled value
     */
    public double sample(RandomSource source) {
        return sample(source.nextUniform());
    }

    /**
     * Finds the table row that a uniform random number falls into
     * (the first row whose cumulative probability is at least u).
     *
     * @param u a uniform random number, 0 &lt; u &lt;= 1
     * @return the row index, from 0 to size() - 1
     */
    public int rowFor(double u) {
        for (int i = 0; i < cumulative.length; i++) {
            if (u <= cumulative[i]) {
                return i;
            }
        }
        return cumulative.length - 1;
    }

    /**
     * Computes the theoretical mean, E[X] = sum of x * p(x).
     *
     * @return the mean of the distribution
     */
    public double theoreticalMean() {
        double mean = 0;
        for (int i = 0; i < values.length; i++) {
            mean += values[i] * probabilities[i];
        }
        return mean;
    }

    /**
     * Computes the theoretical variance, Var[X] = E[X^2] - (E[X])^2.
     *
     * @return the variance of the distribution
     */
    public double theoreticalVariance() {
        double meanOfSquares = 0;
        for (int i = 0; i < values.length; i++) {
            meanOfSquares += values[i] * values[i] * probabilities[i];
        }
        double mean = theoreticalMean();
        return Math.max(0, meanOfSquares - mean * mean);
    }

    /**
     * Works out how many random digits a hand table needs so that every
     * cumulative probability is a whole number of digit steps: 2 digits
     * (01 to 00) when every probability has at most two decimals, else 3 or 4.
     *
     * @return 2, 3 or 4
     */
    public int randomDigitCount() {
        for (int digits = 2; digits <= 4; digits++) {
            double scale = Math.pow(10, digits);
            boolean fits = true;
            for (double c : cumulative) {
                double scaled = c * scale;
                if (Math.abs(scaled - Math.rint(scaled)) > 1e-6) {
                    fits = false;
                    break;
                }
            }
            if (fits) {
                return digits;
            }
        }
        return 4;
    }

    /**
     * Gives the random-digit range of one row for hand simulation, e.g.
     * "16-40" or "71-00" (00 stands for 100). A row with probability 0 has
     * no digits and is shown as "-".
     *
     * @param row the row index
     * @return the range as text
     */
    public String digitRange(int row) {
        int digits = randomDigitCount();
        long scale = Math.round(Math.pow(10, digits));
        long low = (row == 0 ? 0 : Math.round(cumulative[row - 1] * scale)) + 1;
        long high = Math.round(cumulative[row] * scale);
        if (high < low) {
            return "-";
        }
        return formatDigits(low, digits, scale) + "-" + formatDigits(high, digits, scale);
    }

    /**
     * Shows a uniform random number the way a hand table writes it, e.g.
     * 0.37 as "37" and 1.00 as "00". The digits always fall inside the
     * range of the row that the number samples.
     *
     * @param u a uniform random number, 0 &lt; u &lt;= 1
     * @return the random digits as text
     */
    public String digitsFor(double u) {
        int digits = randomDigitCount();
        long scale = Math.round(Math.pow(10, digits));
        long shown = (long) Math.ceil(u * scale - 1e-9);
        int row = rowFor(u);
        long low = (row == 0 ? 0 : Math.round(cumulative[row - 1] * scale)) + 1;
        long high = Math.round(cumulative[row] * scale);
        shown = Math.max(low, Math.min(high, shown));
        return formatDigits(shown, digits, scale);
    }

    /**
     * Writes a digit count with leading zeros, showing the top value as zeros
     * (100 as "00"), as random-digit tables do.
     *
     * @param number the number to write
     * @param digits how many digits to show
     * @param scale  10 to the power of digits
     * @return the zero-padded text
     */
    private static String formatDigits(long number, int digits, long scale) {
        long shown = number == scale ? 0 : number;
        return String.format(Locale.US, "%0" + digits + "d", shown);
    }

    /**
     * Returns the number of rows in the table.
     *
     * @return the number of possible values
     */
    public int size() {
        return values.length;
    }

    /**
     * Returns one value of the table.
     *
     * @param row the row index
     * @return the value in that row
     */
    public double getValue(int row) {
        return values[row];
    }

    /**
     * Returns the probability of one row.
     *
     * @param row the row index
     * @return the probability in that row
     */
    public double getProbability(int row) {
        return probabilities[row];
    }

    /**
     * Returns the cumulative probability of one row.
     *
     * @param row the row index
     * @return the sum of the probabilities up to and including that row
     */
    public double getCumulative(int row) {
        return cumulative[row];
    }

    /**
     * Returns the text shown for one row's value: its label if it has one,
     * otherwise the number.
     *
     * @param row the row index
     * @return the label or the formatted value
     */
    public String getLabel(int row) {
        return labels != null ? labels[row] : Formatting.number(values[row]);
    }

    /**
     * Returns the smallest value in the table.
     *
     * @return the minimum value
     */
    public double minValue() {
        double min = values[0];
        for (double v : values) {
            min = Math.min(min, v);
        }
        return min;
    }

    /**
     * Tells whether every value is a whole number (needed for days and units).
     *
     * @return true if no value has a fractional part
     */
    public boolean hasOnlyWholeValues() {
        for (double v : values) {
            if (v != Math.rint(v)) {
                return false;
            }
        }
        return true;
    }

    /**
     * Returns a copy of the value column.
     *
     * @return the values, in table order
     */
    public double[] getValues() {
        return values.clone();
    }

    /**
     * Returns a copy of the probability column.
     *
     * @return the probabilities, in table order
     */
    public double[] getProbabilities() {
        return probabilities.clone();
    }

    /**
     * Returns the name given to this distribution.
     *
     * @return the name, e.g. "Time between arrivals"
     */
    public String getName() {
        return name;
    }

    /**
     * Describes the distribution in one line, for logs and debugging.
     *
     * @return text such as "Lead time: 1 (0.4), 2 (0.35), 3 (0.25)"
     */
    @Override
    public String toString() {
        StringBuilder text = new StringBuilder(name).append(": ");
        for (int i = 0; i < values.length; i++) {
            if (i > 0) {
                text.append(", ");
            }
            text.append(getLabel(i)).append(" (").append(Formatting.number(probabilities[i])).append(")");
        }
        return text.toString();
    }
}
