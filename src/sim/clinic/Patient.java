package sim.clinic;

/**
 * One patient's visit to the clinic: who the patient is (type, exam time,
 * whether they are impatient), the random numbers that decided it, and
 * what happened (when they saw the nurse and a doctor, or when they left).
 *
 * <p>The simulation fills in the fields (they are visible inside this
 * package only); the rest of the program reads them through the getters.
 * Times are in minutes from the opening of the clinic.</p>
 */
public final class Patient {

    final int number;
    final double arrivalTime;
    final double gapRandomNumber;
    final double gap;
    boolean elderly;
    double typeRandomNumber;
    double examRandomNumber;
    double examTime;
    double leaveRandomNumber = Double.NaN;
    boolean impatient;
    double nurseTime;
    double nurseStart = Double.NaN;
    double nurseEnd = Double.NaN;
    int doctor;
    double examStart = Double.NaN;
    double examEnd = Double.NaN;
    boolean left;
    double leftTime = Double.NaN;
    ClinicEvent pendingLeave;

    /**
     * Creates a patient who arrives at a given time. The rest of their
     * details are filled in when they arrive.
     *
     * @param number          1 for the first patient of the day, 2 for the next, ...
     * @param arrivalTime     the minute the patient arrives
     * @param gapRandomNumber the random number that gave the time since the previous patient (NaN for patient 1)
     * @param gap             the time since the previous patient (NaN for patient 1)
     */
    Patient(int number, double arrivalTime, double gapRandomNumber, double gap) {
        this.number = number;
        this.arrivalTime = arrivalTime;
        this.gapRandomNumber = gapRandomNumber;
        this.gap = gap;
    }

    /**
     * Returns the patient's number in order of arrival.
     *
     * @return 1, 2, 3, ...
     */
    public int getNumber() {
        return number;
    }

    /**
     * Returns the minute the patient arrived.
     *
     * @return the arrival time
     */
    public double getArrivalTime() {
        return arrivalTime;
    }

    /**
     * Returns the random number that gave the time since the previous patient.
     *
     * @return u in (0, 1], or NaN for the first patient
     */
    public double getGapRandomNumber() {
        return gapRandomNumber;
    }

    /**
     * Returns the time since the previous patient arrived.
     *
     * @return minutes, or NaN for the first patient
     */
    public double getGap() {
        return gap;
    }

    /**
     * Tells whether the patient is elderly (over 60).
     *
     * @return true for an elderly patient, false for a middle-age patient
     */
    public boolean isElderly() {
        return elderly;
    }

    /**
     * Returns the random number that decided the patient's type.
     *
     * @return u in (0, 1]
     */
    public double getTypeRandomNumber() {
        return typeRandomNumber;
    }

    /**
     * Returns the random number that gave the exam time.
     *
     * @return u in (0, 1]
     */
    public double getExamRandomNumber() {
        return examRandomNumber;
    }

    /**
     * Returns the doctor's exam time drawn for this patient (drawn on
     * arrival, even if the patient later leaves).
     *
     * @return minutes
     */
    public double getExamTime() {
        return examTime;
    }

    /**
     * Returns the random number that decided whether a middle-age patient is impatient.
     *
     * @return u in (0, 1], or NaN for an elderly patient
     */
    public double getLeaveRandomNumber() {
        return leaveRandomNumber;
    }

    /**
     * Tells whether the patient leaves once their wait for a doctor passes the limit.
     *
     * @return true for an impatient middle-age patient
     */
    public boolean isImpatient() {
        return impatient;
    }

    /**
     * Returns the nurse's time with this patient (vitals).
     *
     * @return minutes
     */
    public double getNurseTime() {
        return nurseTime;
    }

    /**
     * Returns the minute the nurse started with this patient.
     *
     * @return the nurse start time
     */
    public double getNurseStart() {
        return nurseStart;
    }

    /**
     * Returns the minute the nurse finished, which is also when the patient
     * joined the queue for a doctor.
     *
     * @return the nurse end time
     */
    public double getNurseEnd() {
        return nurseEnd;
    }

    /**
     * Returns the doctor who examined the patient.
     *
     * @return 1, 2, 3, ..., or 0 if the patient left without an exam
     */
    public int getDoctor() {
        return doctor;
    }

    /**
     * Returns the minute the exam started.
     *
     * @return the exam start time, or NaN if the patient left
     */
    public double getExamStart() {
        return examStart;
    }

    /**
     * Returns the minute the exam ended.
     *
     * @return the exam end time, or NaN if the patient left
     */
    public double getExamEnd() {
        return examEnd;
    }

    /**
     * Tells whether the patient left without seeing a doctor.
     *
     * @return true if the patient left
     */
    public boolean hasLeft() {
        return left;
    }

    /**
     * Returns the minute the patient left without an exam.
     *
     * @return the leaving time, or NaN if the patient was examined
     */
    public double getLeftTime() {
        return leftTime;
    }

    /**
     * Returns the time spent waiting for the nurse.
     *
     * @return nurse start minus arrival, in minutes
     */
    public double getNurseWait() {
        return nurseStart - arrivalTime;
    }

    /**
     * Returns the time spent waiting for a doctor: until the exam started,
     * or until the patient left.
     *
     * @return minutes in the doctor queue
     */
    public double getDoctorWait() {
        return (left ? leftTime : examStart) - nurseEnd;
    }

    /**
     * Returns the total time spent waiting in both queues.
     *
     * @return nurse wait plus doctor wait, in minutes
     */
    public double getTotalWait() {
        return getNurseWait() + getDoctorWait();
    }

    /**
     * Returns the minute the patient left the clinic, examined or not.
     *
     * @return the exam end time, or the leaving time
     */
    public double getDepartureTime() {
        return left ? leftTime : examEnd;
    }

    /**
     * Returns the time from arrival to leaving the clinic.
     *
     * @return minutes in the clinic
     */
    public double getTimeInClinic() {
        return getDepartureTime() - arrivalTime;
    }
}
