package sim.core;

/**
 * The combined linear congruential generator of L'Ecuyer (1988), as given in
 * Banks et al., <i>Discrete-Event System Simulation</i>, chapter 7
 * ("Combined Linear Congruential Generators").
 *
 * <pre>
 *   X1(j+1) = 40014 * X1(j)  mod 2147483563
 *   X2(j+1) = 40692 * X2(j)  mod 2147483399
 *   X(j+1)  = (X1(j+1) - X2(j+1)) mod 2147483562
 *   R(j+1)  = X(j+1) / 2147483563          if X(j+1) &gt; 0
 *           = 2147483562 / 2147483563      if X(j+1) = 0
 * </pre>
 *
 * <p>Its period is about 2 x 10^18, far more numbers than any run here
 * needs. The same seeds always give the same numbers, so every run can be
 * repeated exactly.</p>
 */
public final class CombinedLcg implements RandomSource {

    /** Modulus of the first generator. */
    static final long MODULUS_1 = 2147483563L;
    /** Multiplier of the first generator. */
    static final long MULTIPLIER_1 = 40014L;
    /** Modulus of the second generator. */
    static final long MODULUS_2 = 2147483399L;
    /** Multiplier of the second generator. */
    static final long MULTIPLIER_2 = 40692L;

    private long x1;
    private long x2;

    /**
     * Creates a generator from its two seeds.
     *
     * @param seed1 seed of the first generator, from 1 to 2147483562
     * @param seed2 seed of the second generator, from 1 to 2147483398
     * @throws IllegalArgumentException if a seed is outside its range
     */
    public CombinedLcg(long seed1, long seed2) {
        if (seed1 < 1 || seed1 > MODULUS_1 - 1) {
            throw new IllegalArgumentException("Seed 1 must be between 1 and " + (MODULUS_1 - 1) + ".");
        }
        if (seed2 < 1 || seed2 > MODULUS_2 - 1) {
            throw new IllegalArgumentException("Seed 2 must be between 1 and " + (MODULUS_2 - 1) + ".");
        }
        this.x1 = seed1;
        this.x2 = seed2;
    }

    /**
     * Creates a generator from one seed typed by the user (any whole number).
     * The seed is folded into the valid range of each of the two generators.
     *
     * @param seed any whole number
     * @return a generator that always gives the same numbers for this seed
     */
    public static CombinedLcg fromSeed(long seed) {
        long seed1 = 1 + Math.floorMod(seed, MODULUS_1 - 1);
        long seed2 = 1 + Math.floorMod(seed, MODULUS_2 - 1);
        return new CombinedLcg(seed1, seed2);
    }

    /**
     * Advances both generators one step and combines them (steps 2 to 4 of
     * the textbook algorithm).
     *
     * @return the next uniform random number, strictly between 0 and 1
     */
    @Override
    public double nextUniform() {
        x1 = (MULTIPLIER_1 * x1) % MODULUS_1;
        x2 = (MULTIPLIER_2 * x2) % MODULUS_2;
        long combined = (x1 - x2) % (MODULUS_1 - 1);
        if (combined < 0) {
            combined += MODULUS_1 - 1;   // Java's % keeps the sign; the math "mod" is never negative
        }
        if (combined > 0) {
            return (double) combined / MODULUS_1;
        }
        return (double) (MODULUS_1 - 1) / MODULUS_1;
    }
}
