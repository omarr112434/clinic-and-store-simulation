package sim.core;

/**
 * Hands out independent random-number streams, one set per replication.
 *
 * <p>Each random input of a model gets its own stream. For the clinic: gaps
 * between arrivals, patient types, exam times and the leaving decision. For
 * the store: demand for A, demand for B and lead times. A master generator,
 * seeded with the user's seed, supplies the two seeds of every stream in a
 * fixed order: replication 1 gets the first set, replication 2 the next set,
 * and so on.</p>
 *
 * <p>Because that order never changes, two scenarios run with the same seed
 * (2 vs 3 doctors, N = 3 vs N = 4) see exactly the same patients or the same
 * demands in every replication. This is the "common random numbers" idea
 * used for fair comparisons.</p>
 */
public final class RandomStreams {

    private final CombinedLcg master;
    private final int streamsPerReplication;

    /**
     * Prepares the streams for a batch of replications.
     *
     * @param seed                  the user's seed (any whole number)
     * @param streamsPerReplication how many random inputs one replication has
     * @throws IllegalArgumentException if streamsPerReplication is less than 1
     */
    public RandomStreams(long seed, int streamsPerReplication) {
        if (streamsPerReplication < 1) {
            throw new IllegalArgumentException("A replication needs at least one random stream.");
        }
        this.master = CombinedLcg.fromSeed(seed);
        this.streamsPerReplication = streamsPerReplication;
    }

    /**
     * Creates the streams of the next replication. Each stream is a new
     * combined generator whose two seeds are drawn from the master generator.
     *
     * @return one independent random source per random input of the model
     */
    public RandomSource[] nextReplication() {
        RandomSource[] streams = new RandomSource[streamsPerReplication];
        for (int k = 0; k < streamsPerReplication; k++) {
            long seed1 = 1 + (long) (master.nextUniform() * (CombinedLcg.MODULUS_1 - 1));
            long seed2 = 1 + (long) (master.nextUniform() * (CombinedLcg.MODULUS_2 - 1));
            streams[k] = new CombinedLcg(seed1, seed2);
        }
        return streams;
    }

    /**
     * Returns how many streams every replication gets.
     *
     * @return the number of streams per replication
     */
    public int getStreamsPerReplication() {
        return streamsPerReplication;
    }
}
