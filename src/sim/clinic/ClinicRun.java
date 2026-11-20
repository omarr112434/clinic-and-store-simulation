package sim.clinic;

import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * Everything one replication of the clinic produced: the output measures,
 * every patient's visit, and (when asked for) how the queues changed
 * during the day.
 */
public final class ClinicRun {

    /** Position of the nurse queue in each queue-trace entry. */
    public static final int TRACE_NURSE = 1;
    /** Position of the middle-age doctor queue in each queue-trace entry. */
    public static final int TRACE_MIDDLE = 2;
    /** Position of the elderly doctor queue in each queue-trace entry. */
    public static final int TRACE_ELDERLY = 3;

    private final Map<String, Double> measures;
    private final List<Patient> patients;
    private final List<double[]> queueTrace;
    private final double dayLength;

    /**
     * Stores the results of one replication.
     *
     * @param measures   each output measure by name
     * @param patients   every patient, in order of arrival
     * @param queueTrace queue lengths after each change: {minute, nurse, middle-age, elderly}
     * @param dayLength  the minute the last patient left
     */
    ClinicRun(Map<String, Double> measures, List<Patient> patients, List<double[]> queueTrace, double dayLength) {
        this.measures = Collections.unmodifiableMap(measures);
        this.patients = Collections.unmodifiableList(patients);
        this.queueTrace = Collections.unmodifiableList(queueTrace);
        this.dayLength = dayLength;
    }

    /**
     * Returns the output measures of the replication.
     *
     * @return measure name to value
     */
    public Map<String, Double> getMeasures() {
        return measures;
    }

    /**
     * Returns every patient of the day.
     *
     * @return the patients, in order of arrival
     */
    public List<Patient> getPatients() {
        return patients;
    }

    /**
     * Returns the queue lengths after each change during the day (only if
     * the run was asked to keep them). Each entry is {minute, patients
     * waiting for the nurse, middle-age patients waiting for a doctor,
     * elderly patients waiting for a doctor}.
     *
     * @return the entries in time order
     */
    public List<double[]> getQueueTrace() {
        return queueTrace;
    }

    /**
     * Returns the length of the clinic day: the minute the last patient left.
     *
     * @return minutes from opening
     */
    public double getDayLength() {
        return dayLength;
    }
}
