package sim.core;

import java.util.ArrayList;
import java.util.List;

/**
 * Replays a fixed list of random numbers, then hands over to another source.
 *
 * <p>This is the "replay mode" used for verification: type in the random
 * digits of a hand-made calendar table and the program uses exactly those
 * numbers, so every row it prints can be checked against the hand table.
 * Once the list runs out, numbers come from the fallback source.</p>
 */
public final class ReplayRandomSource implements RandomSource {

    private final double[] numbers;
    private final RandomSource fallback;
    private int nextIndex;

    /**
     * Creates a source that replays the given numbers first.
     *
     * @param numbers  the random numbers to replay, each with 0 &lt; u &lt;= 1
     * @param fallback where numbers come from once the list runs out
     * @throws IllegalArgumentException if a number is outside (0, 1] or the fallback is missing
     */
    public ReplayRandomSource(double[] numbers, RandomSource fallback) {
        if (fallback == null) {
            throw new IllegalArgumentException("Replay mode needs a fallback random source.");
        }
        for (double u : numbers) {
            if (!(u > 0 && u <= 1)) {
                throw new IllegalArgumentException("Replayed random numbers must be greater than 0 and at most 1.");
            }
        }
        this.numbers = numbers.clone();
        this.fallback = fallback;
    }

    /**
     * Returns the next replayed number, or a fallback number once the list is used up.
     *
     * @return the next uniform random number in (0, 1]
     */
    @Override
    public double nextUniform() {
        if (nextIndex < numbers.length) {
            return numbers[nextIndex++];
        }
        return fallback.nextUniform();
    }

    /**
     * Returns how many of the replayed numbers have been used so far.
     *
     * @return a count between 0 and the length of the list
     */
    public int getReplayedCount() {
        return nextIndex;
    }

    /**
     * Tells whether every replayed number has been used.
     *
     * @return true once later numbers come from the fallback source
     */
    public boolean isExhausted() {
        return nextIndex >= numbers.length;
    }

    /**
     * Reads random numbers typed the way they appear in a hand table.
     *
     * <p>Whole numbers are two-digit random digits, as in the textbook:
     * "37" means 0.37, "5" or "05" means 0.05, and "00" (or "100") means 1.00.
     * Numbers with a decimal point are used as they are ("0.375"). Numbers
     * can be separated by spaces, commas, semicolons or new lines.</p>
     *
     * @param text the typed numbers
     * @return the numbers as uniform values in (0, 1], in the order typed
     * @throws IllegalArgumentException if a number can't be read or is out of range
     */
    public static double[] parseRandomNumbers(String text) {
        List<Double> parsed = new ArrayList<>();
        for (String token : text.trim().split("[\\s,;]+")) {
            if (token.isEmpty()) {
                continue;
            }
            double u;
            if (token.matches("\\d+")) {
                long digits = Long.parseLong(token);
                if (digits > 100) {
                    throw new IllegalArgumentException("\"" + token + "\" has too many digits. "
                            + "Type two-digit random numbers (00 to 99) or decimals such as 0.375.");
                }
                u = (digits == 0 || digits == 100) ? 1.0 : digits / 100.0;
            } else {
                try {
                    u = Double.parseDouble(token);
                } catch (NumberFormatException e) {
                    throw new IllegalArgumentException("\"" + token + "\" is not a random number.");
                }
                if (!(u > 0 && u <= 1)) {
                    throw new IllegalArgumentException("\"" + token + "\" must be greater than 0 and at most 1.");
                }
            }
            parsed.add(u);
        }
        double[] result = new double[parsed.size()];
        for (int i = 0; i < result.length; i++) {
            result[i] = parsed.get(i);
        }
        return result;
    }
}
