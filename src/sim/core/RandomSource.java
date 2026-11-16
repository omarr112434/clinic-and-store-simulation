package sim.core;

/**
 * A source of uniform random numbers between 0 and 1.
 *
 * <p>Every random input of a model (a gap between arrivals, an exam time, a
 * day's demand) starts as one of these numbers and is turned into a value by
 * {@link DiscreteDistribution#sample(double)}.</p>
 */
public interface RandomSource {

    /**
     * Returns the next uniform random number.
     *
     * @return a number u with 0 &lt; u &lt;= 1
     */
    double nextUniform();
}
