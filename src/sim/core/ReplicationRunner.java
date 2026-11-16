package sim.core;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Runs one simulation model R times with independent random numbers and
 * summarises every output measure across the replications.
 *
 * <p>Replication r always gets the same random streams for the same seed,
 * so two scenarios run with one seed are compared on identical random
 * inputs (common random numbers).</p>
 */
public final class ReplicationRunner {

    /**
     * One replication of a simulation model. The clinic and the store each
     * provide one of these.
     */
    public interface Model {

        /**
         * Returns how many independent random inputs one replication uses.
         *
         * @return the number of random streams needed
         */
        int streamCount();

        /**
         * Runs one complete replication.
         *
         * @param streams the replication's random streams, one per random input
         * @return each output measure by name, always in the same order
         */
        Map<String, Double> runReplication(RandomSource[] streams);
    }

    /** What a batch of replications produced. */
    public static final class Result {

        private final Map<String, SummaryStatistics> summaries;
        private final List<Map<String, Double>> replications;

        /**
         * Stores the summaries and the raw values of a batch.
         *
         * @param summaries    mean, standard deviation and CI of each measure
         * @param replications every replication's measures, in run order
         */
        Result(Map<String, SummaryStatistics> summaries, List<Map<String, Double>> replications) {
            this.summaries = Collections.unmodifiableMap(summaries);
            this.replications = Collections.unmodifiableList(replications);
        }

        /**
         * Returns the summary of every measure, in the order the model reports them.
         *
         * @return measure name to its statistics
         */
        public Map<String, SummaryStatistics> getSummaries() {
            return summaries;
        }

        /**
         * Returns the summary of one measure.
         *
         * @param measure the measure's name
         * @return its statistics, or null if the model never reported it
         */
        public SummaryStatistics get(String measure) {
            return summaries.get(measure);
        }

        /**
         * Returns every replication's raw measures (used for histograms across replications).
         *
         * @return one map per replication, in run order
         */
        public List<Map<String, Double>> getReplications() {
            return replications;
        }
    }

    /**
     * Not used: this class only holds static methods.
     */
    private ReplicationRunner() {
    }

    /**
     * Runs a model for a number of replications and summarises every output
     * measure. Replication r uses the r-th set of streams of the seed, so the
     * same seed always gives the same results, and two models run with the
     * same seed see the same random numbers (common random numbers).
     *
     * @param model        the model to run
     * @param replications how many independent replications (R)
     * @param seed         the seed of the random-number streams
     * @return the per-replication values and their summaries
     * @throws IllegalArgumentException if replications is less than 1
     */
    public static Result run(Model model, int replications, long seed) {
        return run(model, replications, seed, 0);
    }

    /**
     * Runs replications skip + 1 to skip + replications of a seed's streams.
     * A confirmation run uses this to get fresh random numbers that an
     * earlier run with the same seed never used: with skip = R it continues
     * where an R-replication run stopped.
     *
     * @param model        the model to run
     * @param replications how many independent replications (R)
     * @param seed         the seed of the random-number streams
     * @param skip         how many replications' streams to pass over first
     * @return the per-replication values and their summaries
     * @throws IllegalArgumentException if replications is less than 1 or skip is negative
     */
    public static Result run(Model model, int replications, long seed, int skip) {
        if (replications < 1) {
            throw new IllegalArgumentException("Run at least one replication.");
        }
        if (skip < 0) {
            throw new IllegalArgumentException("The number of replications to skip can't be negative.");
        }
        RandomStreams streams = new RandomStreams(seed, model.streamCount());
        for (int r = 0; r < skip; r++) {
            streams.nextReplication();
        }
        Map<String, SummaryStatistics> summaries = new LinkedHashMap<>();
        List<Map<String, Double>> all = new ArrayList<>();
        for (int r = 0; r < replications; r++) {
            Map<String, Double> measures = model.runReplication(streams.nextReplication());
            for (Map.Entry<String, Double> entry : measures.entrySet()) {
                SummaryStatistics stats = summaries.get(entry.getKey());
                if (stats == null) {
                    stats = new SummaryStatistics();
                    summaries.put(entry.getKey(), stats);
                }
                stats.add(entry.getValue());
            }
            all.add(measures);
        }
        return new Result(summaries, all);
    }
}
