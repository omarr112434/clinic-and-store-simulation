package sim.clinic;

/**
 * One entry of the clinic's event list: something that will happen to a
 * patient at a known time.
 *
 * <p>Events are ordered by time. At the same minute, every arrival and
 * every end of service comes before a patient leaves the queue, so a
 * patient whose 20 minutes run out just as a doctor becomes free is
 * examined (their wait is not "more than 20 minutes"). Events of the same
 * kind and minute keep the order in which they were scheduled.</p>
 */
final class ClinicEvent implements Comparable<ClinicEvent> {

    /** What happens at the event. */
    enum Kind {
        /** A patient arrives and joins the nurse's queue. */
        ARRIVAL,
        /** The nurse finishes the vitals; the patient joins a doctor queue. */
        NURSE_DONE,
        /** A doctor finishes an exam; the patient goes home. */
        EXAM_DONE,
        /** An impatient patient's wait for a doctor reaches the limit and they leave. */
        LEAVE
    }

    final double time;
    final Kind kind;
    final Patient patient;
    final int doctor;
    final long sequence;

    /**
     * Creates an event.
     *
     * @param time     the minute it happens
     * @param kind     what happens
     * @param patient  the patient it happens to
     * @param doctor   the doctor's index (0 for Doctor 1) for an end of exam, otherwise 0
     * @param sequence a counter that keeps events of the same minute in scheduling order
     */
    ClinicEvent(double time, Kind kind, Patient patient, int doctor, long sequence) {
        this.time = time;
        this.kind = kind;
        this.patient = patient;
        this.doctor = doctor;
        this.sequence = sequence;
    }

    /**
     * Tells whether this is a leaving event (handled after everything else at the same minute).
     *
     * @return true for a LEAVE event
     */
    boolean isLeave() {
        return kind == Kind.LEAVE;
    }

    /**
     * Orders events by time, then puts leaving after everything else at the
     * same minute, then keeps scheduling order.
     *
     * @param other the event to compare with
     * @return a negative number if this event comes first, positive if it comes later
     */
    @Override
    public int compareTo(ClinicEvent other) {
        int byTime = Double.compare(time, other.time);
        if (byTime != 0) {
            return byTime;
        }
        int byPhase = Boolean.compare(isLeave(), other.isLeave());
        if (byPhase != 0) {
            return byPhase;
        }
        return Long.compare(sequence, other.sequence);
    }
}
