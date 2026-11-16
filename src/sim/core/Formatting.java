package sim.core;

import java.util.Locale;

/**
 * Turns numbers into text the same way everywhere (tables, results,
 * charts), always with a dot as the decimal point, whatever the language
 * settings of the computer.
 */
public final class Formatting {

    /**
     * Not used: this class only holds static helpers.
     */
    private Formatting() {
    }

    /**
     * Writes a number without trailing zeros: 7.0 becomes "7", 6.650 becomes "6.65".
     *
     * @param value the number to write
     * @return the number as text, with at most four decimals ("-" if it isn't a number)
     */
    public static String number(double value) {
        if (Double.isNaN(value) || Double.isInfinite(value)) {
            return "-";
        }
        if (value == Math.rint(value) && Math.abs(value) < 1e15) {
            return String.format(Locale.US, "%d", (long) value);
        }
        String text = String.format(Locale.US, "%.4f", value);
        text = text.replaceAll("0+$", "");
        if (text.endsWith(".")) {
            text = text.substring(0, text.length() - 1);
        }
        return text.equals("-0") ? "0" : text;
    }

    /**
     * Writes a number with a fixed number of decimals, e.g. fixed(6.6532, 2) = "6.65".
     *
     * @param value    the number to write
     * @param decimals how many decimals to show
     * @return the number as text ("-" if it isn't a number)
     */
    public static String fixed(double value, int decimals) {
        if (Double.isNaN(value) || Double.isInfinite(value)) {
            return "-";
        }
        return String.format(Locale.US, "%." + decimals + "f", value);
    }

    /**
     * Writes a number with thousands separators and a fixed number of decimals,
     * e.g. grouped(238980, 0) = "238,980".
     *
     * @param value    the number to write
     * @param decimals how many decimals to show
     * @return the number as text ("-" if it isn't a number)
     */
    public static String grouped(double value, int decimals) {
        if (Double.isNaN(value) || Double.isInfinite(value)) {
            return "-";
        }
        return String.format(Locale.US, "%,." + decimals + "f", value);
    }

    /**
     * Writes a share between 0 and 1 as a percentage, e.g. percent(0.391, 1) = "39.1%".
     *
     * @param share    the share, usually between 0 and 1
     * @param decimals how many decimals to show
     * @return the percentage as text ("-" if it isn't a number)
     */
    public static String percent(double share, int decimals) {
        if (Double.isNaN(share) || Double.isInfinite(share)) {
            return "-";
        }
        return String.format(Locale.US, "%." + decimals + "f%%", share * 100);
    }

    /**
     * Writes a probability with at least two decimals ("0.15", "1.00", "0.125").
     *
     * @param probability the probability to write
     * @return the probability as text
     */
    public static String probability(double probability) {
        String shortest = number(probability);
        int dot = shortest.indexOf('.');
        int decimals = dot < 0 ? 0 : shortest.length() - dot - 1;
        return fixed(probability, Math.max(2, decimals));
    }
}
