package sim.clinic;

import java.util.function.IntConsumer;

import sim.core.PairedComparison;
import sim.core.ReplicationRunner;
import sim.core.SummaryStatistics;

/**
 * Question 8: what happens to the waits if the clinic adds one doctor in a
 * new examination room? The spec doesn't say whom the new doctor sees, so
 * both cases are run: Doctor 3 sees middle-age
 * patients only, like Doctor 1, or elderly patients first, like Doctor 2.
 *
 * <p>All three clinics are run with the same seed. Every patient draws all of
 * their random numbers when they arrive (gap, type, exam time, patience), so
 * the three clinics see exactly the same patients and only the doctors
 * differ (common random numbers). Changes are measured replication by
 * replication with a paired-t interval ({@link PairedComparison}).</p>
 */
public final class DoctorComparison {

    /** Index of the clinic as the spec describes it: two doctors. */
    public static final int TWO_DOCTORS = 0;
    /** Index of the clinic with a third doctor who sees middle-age patients only. */
    public static final int THIRD_SEES_MIDDLE_AGE = 1;
    /** Index of the clinic with a third doctor who sees elderly patients first. */
    public static final int THIRD_SEES_ELDERLY_FIRST = 2;
    /** Short names of the three clinics, in index order. */
    public static final String[] NAMES = {
        "2 doctors", "3 doctors, Doctor 3 sees middle-age only", "3 doctors, Doctor 3 sees elderly first"
    };

    private final ClinicParameters[] parameters;
    private final ClinicSimulation[] models;
    private final ReplicationRunner.Result[] results;

    /**
     * Stores the three runs.
     *
     * @param parameters the inputs of the three clinics
     * @param models     the models after their runs (they hold the pooled counts)
     * @param results    the results of the three runs
     */
    private DoctorComparison(ClinicParameters[] parameters, ClinicSimulation[] models,
            ReplicationRunner.Result[] results) {
        this.parameters = parameters;
        this.models = models;
        this.results = results;
    }

    /**
     * Builds the inputs of the three clinics from one set of inputs. Only the
     * number of doctors and the new doctor's role change.
     *
     * @param base the inputs (any number of doctors)
     * @return the inputs for 2 doctors, 3 with a middle-age-only Doctor 3, and 3 with an elderly-first Doctor 3
     */
    public static ClinicParameters[] scenarios(ClinicParameters base) {
        ClinicParameters two = base.copy();
        two.setDoctorCount(2);
        ClinicParameters middle = base.copy();
        middle.setDoctorCount(3);
        middle.setExtraDoctorRole(DoctorRole.MIDDLE_AGE_ONLY);
        ClinicParameters elderly = base.copy();
        elderly.setDoctorCount(3);
        elderly.setExtraDoctorRole(DoctorRole.ELDERLY_FIRST);
        return new ClinicParameters[] {two, middle, elderly};
    }

    /**
     * Runs the three clinics with the same seed and number of days.
     *
     * @param base     the inputs; their replications and seed are used
     * @param progress told how many of the three clinics are done (may be null)
     * @return the comparison
     * @throws IllegalArgumentException if an input is invalid
     */
    public static DoctorComparison run(ClinicParameters base, IntConsumer progress) {
        ClinicParameters[] parameters = scenarios(base);
        ClinicSimulation[] models = new ClinicSimulation[parameters.length];
        ReplicationRunner.Result[] results = new ReplicationRunner.Result[parameters.length];
        for (int i = 0; i < parameters.length; i++) {
            models[i] = new ClinicSimulation(parameters[i]);
            results[i] = ReplicationRunner.run(models[i], base.getReplications(), base.getSeed());
            if (progress != null) {
                progress.accept(i + 1);
            }
        }
        return new DoctorComparison(parameters, models, results);
    }

    /**
     * Returns how many clinics were compared.
     *
     * @return 3
     */
    public int size() {
        return results.length;
    }

    /**
     * Returns the inputs of one clinic.
     *
     * @param scenario TWO_DOCTORS, THIRD_SEES_MIDDLE_AGE or THIRD_SEES_ELDERLY_FIRST
     * @return its inputs
     */
    public ClinicParameters getParameters(int scenario) {
        return parameters[scenario];
    }

    /**
     * Returns the model of one clinic after its run (for its pooled waits).
     *
     * @param scenario the clinic's index
     * @return its model
     */
    public ClinicSimulation getModel(int scenario) {
        return models[scenario];
    }

    /**
     * Returns the results of one clinic.
     *
     * @param scenario the clinic's index
     * @return its results over all days
     */
    public ReplicationRunner.Result getResult(int scenario) {
        return results[scenario];
    }

    /**
     * Returns one clinic's statistics for a measure.
     *
     * @param scenario the clinic's index
     * @param measure  the measure's name
     * @return mean, interval and so on (empty if the clinic doesn't produce the measure)
     */
    public SummaryStatistics get(int scenario, String measure) {
        SummaryStatistics stats = results[scenario].get(measure);
        return stats == null ? new SummaryStatistics() : stats;
    }

    /**
     * Works out how much a clinic lowers a measure compared with 2 doctors,
     * day by day: (2 doctors) - (this clinic). A positive value is a reduction.
     *
     * @param scenario the clinic's index
     * @param measure  the measure's name
     * @return the statistics of the daily reductions, with their 95% interval
     */
    public SummaryStatistics reduction(int scenario, String measure) {
        return PairedComparison.differences(results[TWO_DOCTORS], results[scenario], measure);
    }
}
