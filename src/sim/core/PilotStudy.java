package sim.core;

/**
 * Works out how many replications an experiment needs (experimental design,
 * weeks 9-10). A short pilot run of R0 replications estimates the standard
 * deviation S0 of the key measure; the number needed for a 95% confidence
 * interval of +/- epsilon is then the smallest R with
 * R &gt;= (t(0.025, R-1) S0 / epsilon)^2.
 *
 * <p>A pilot of 10 gives only a rough S0, so {@link #check} is the second
 * stage: it runs the R actually chosen and reports the half-width reached.
 * If that is still wider than epsilon, the formula is applied again with the
 * standard deviation of all R replications, the better estimate.</p>
 */
public final class PilotStudy {

    /** The usual pilot size: 10 replications. */
    public static final int DEFAULT_PILOT_RUNS = 10;

    private final String measure;
    private final int pilotRuns;
    private final double mean;
    private final double standardDeviation;
    private final double targetHalfWidth;
    private final int replicationsNeeded;

    /**
     * Stores the outcome of a pilot.
     *
     * @param measure            the key measure
     * @param pilotRuns          R0, the pilot size
     * @param mean               the pilot's mean of the measure
     * @param standardDeviation  S0, the pilot's standard deviation of the measure
     * @param targetHalfWidth    epsilon, the half-width wanted
     * @param replicationsNeeded the R the formula gives
     */
    private PilotStudy(String measure, int pilotRuns, double mean, double standardDeviation, double targetHalfWidth,
            int replicationsNeeded) {
        this.measure = measure;
        this.pilotRuns = pilotRuns;
        this.mean = mean;
        this.standardDeviation = standardDeviation;
        this.targetHalfWidth = targetHalfWidth;
        this.replicationsNeeded = replicationsNeeded;
    }

    /**
     * Runs a pilot and applies the replication formula. The pilot uses the
     * first R0 replications of the seed, the same ones the real run starts with.
     *
     * @param model           the model with the experiment's inputs
     * @param pilotRuns       R0, at least 2
     * @param seed            the seed of the experiment
     * @param measure         the key measure (it must be produced by the model)
     * @param targetHalfWidth epsilon, the half-width wanted, greater than 0
     * @return the pilot's outcome
     * @throws IllegalArgumentException if R0 is below 2, epsilon is not positive or the measure is unknown
     */
    public static PilotStudy run(ReplicationRunner.Model model, int pilotRuns, long seed, String measure,
            double targetHalfWidth) {
        if (pilotRuns < 2) {
            throw new IllegalArgumentException("A pilot needs at least 2 replications.");
        }
        if (!(targetHalfWidth > 0)) {
            throw new IllegalArgumentException("The precision wanted must be more than 0.");
        }
        SummaryStatistics stats = ReplicationRunner.run(model, pilotRuns, seed).get(measure);
        if (stats == null || stats.getCount() < 2) {
            throw new IllegalArgumentException("The pilot gave too few values of \"" + measure + "\".");
        }
        int needed = SummaryStatistics.replicationsNeeded(stats.getStandardDeviation(), targetHalfWidth, pilotRuns);
        return new PilotStudy(measure, pilotRuns, stats.getMean(), stats.getStandardDeviation(), targetHalfWidth, needed);
    }

    /**
     * The second stage: runs the experiment with the R actually chosen and
     * checks the precision it reaches. The run uses the same seed, so its
     * first R0 replications are the pilot's.
     *
     * @param model        the model the pilot ran
     * @param replications R, the number of replications chosen (at least 2)
     * @param seed         the seed of the experiment
     * @return the half-width reached and, with the standard deviation of all R
     *         replications, the R the formula gives
     * @throws IllegalArgumentException if R is below 2 or the run gives too few values
     */
    public Check check(ReplicationRunner.Model model, int replications, long seed) {
        if (replications < 2) {
            throw new IllegalArgumentException("A confidence interval needs at least 2 replications.");
        }
        SummaryStatistics stats = ReplicationRunner.run(model, replications, seed).get(measure);
        if (stats == null || stats.getCount() < 2) {
            throw new IllegalArgumentException("The run gave too few values of \"" + measure + "\".");
        }
        int needed = SummaryStatistics.replicationsNeeded(stats.getStandardDeviation(), targetHalfWidth, pilotRuns);
        return new Check(replications, stats.getHalfWidth(), stats.getStandardDeviation(), needed,
                stats.getHalfWidth() <= targetHalfWidth);
    }

    /**
     * Returns the key measure.
     *
     * @return the measure's name
     */
    public String getMeasure() {
        return measure;
    }

    /**
     * Returns the pilot size.
     *
     * @return R0
     */
    public int getPilotRuns() {
        return pilotRuns;
    }

    /**
     * Returns the pilot's mean of the key measure.
     *
     * @return the mean
     */
    public double getMean() {
        return mean;
    }

    /**
     * Returns the pilot's standard deviation of the key measure.
     *
     * @return S0
     */
    public double getStandardDeviation() {
        return standardDeviation;
    }

    /**
     * Returns the half-width wanted.
     *
     * @return epsilon
     */
    public double getTargetHalfWidth() {
        return targetHalfWidth;
    }

    /**
     * Returns the number of replications the formula gives.
     *
     * @return R, at least R0
     */
    public int getReplicationsNeeded() {
        return replicationsNeeded;
    }

    /**
     * What the second stage found: the precision reached with the R chosen.
     */
    public static final class Check {

        private final int replications;
        private final double halfWidth;
        private final double standardDeviation;
        private final int replicationsNeeded;
        private final boolean precisionMet;

        /**
         * Stores the outcome of the check.
         *
         * @param replications       the R that was run
         * @param halfWidth          the half-width of the 95% interval reached
         * @param standardDeviation  S over all R replications
         * @param replicationsNeeded the R the formula gives with that S
         * @param precisionMet       whether the half-width is within epsilon
         */
        private Check(int replications, double halfWidth, double standardDeviation, int replicationsNeeded,
                boolean precisionMet) {
            this.replications = replications;
            this.halfWidth = halfWidth;
            this.standardDeviation = standardDeviation;
            this.replicationsNeeded = replicationsNeeded;
            this.precisionMet = precisionMet;
        }

        /**
         * Returns the R that was run.
         *
         * @return R
         */
        public int getReplications() {
            return replications;
        }

        /**
         * Returns the half-width of the 95% interval reached.
         *
         * @return t(0.025, R-1) S / sqrt(R)
         */
        public double getHalfWidth() {
            return halfWidth;
        }

        /**
         * Returns the standard deviation over all R replications.
         *
         * @return S
         */
        public double getStandardDeviation() {
            return standardDeviation;
        }

        /**
         * Returns the R the formula gives with S in place of S0.
         *
         * @return R, at least R0
         */
        public int getReplicationsNeeded() {
            return replicationsNeeded;
        }

        /**
         * Says whether the run reached the precision wanted.
         *
         * @return true if the half-width is at most epsilon
         */
        public boolean isPrecisionMet() {
            return precisionMet;
        }
    }
}
