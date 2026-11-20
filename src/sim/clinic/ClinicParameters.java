package sim.clinic;

import sim.core.DiscreteDistribution;

/**
 * Every input of the clinic model in one place, with the spec's values as
 * the defaults. The simulation reads all of its numbers from here, so no
 * number is hard-coded in its logic.
 */
public final class ClinicParameters {

    /** Code of a middle-age patient in the patient-type distribution. */
    public static final double MIDDLE_AGE = 0;
    /** Code of an elderly patient in the patient-type distribution. */
    public static final double ELDERLY = 1;
    /** Code of an impatient patient (leaves after the patience limit) in the impatience distribution. */
    public static final double IMPATIENT = 1;
    /** Code of a patient who waits as long as needed. */
    public static final double PATIENT = 0;

    /** The clinic's default seed: its first day shows every rule within the first 20 patients. */
    public static final long DEFAULT_SEED = 64346;

    /** Largest number of doctors the program allows. */
    public static final int MAX_DOCTORS = 6;

    private DiscreteDistribution timeBetweenArrivals;
    private DiscreteDistribution examTimeMiddleAge;
    private DiscreteDistribution examTimeElderly;
    private double probabilityElderly;
    private double nurseTimeMiddleAge;
    private double nurseTimeElderly;
    private double probabilityImpatient;
    private double patienceLimit;
    private int doctorCount;
    private DoctorRole extraDoctorRole;
    private double openingMinutes;
    private int replications;
    private long seed;

    /**
     * Creates an empty set of parameters; the GUI fills in every value from
     * its input boxes. Use {@link #specDefaults()} for the spec's values.
     */
    public ClinicParameters() {
    }

    /**
     * Creates the parameters exactly as the spec gives them (Tables 1 to 3,
     * a 0.7/0.3 patient mix, nurse times of 2 and 4 minutes, a 0.2 chance of
     * leaving after 20 minutes, two doctors), plus the run settings chosen in
     * ASSUMPTIONS.md: an 8-hour day, 100 replications and seed 64346. That
     * seed was picked because the first 20 patients of its first day show
     * every rule of the clinic, including the rare case of a patient
     * leaving, so the calendar table demonstrates all of them.
     *
     * @return a new set of spec parameters
     */
    public static ClinicParameters specDefaults() {
        ClinicParameters p = new ClinicParameters();
        p.timeBetweenArrivals = new DiscreteDistribution("Table 1: time between arrivals",
                new double[] {2, 5, 7, 10}, new double[] {0.15, 0.25, 0.30, 0.30});
        p.examTimeMiddleAge = new DiscreteDistribution("Table 2: middle-age exam time",
                new double[] {5, 7, 10}, new double[] {0.20, 0.40, 0.40});
        p.examTimeElderly = new DiscreteDistribution("Table 3: elderly exam time",
                new double[] {7, 10, 15}, new double[] {0.20, 0.50, 0.30});
        p.probabilityElderly = 0.3;
        p.nurseTimeMiddleAge = 2;
        p.nurseTimeElderly = 4;
        p.probabilityImpatient = 0.2;
        p.patienceLimit = 20;
        p.doctorCount = 2;
        p.extraDoctorRole = DoctorRole.MIDDLE_AGE_ONLY;
        p.openingMinutes = 480;
        p.replications = 100;
        p.seed = DEFAULT_SEED;
        return p;
    }

    /**
     * Makes an independent copy, so a scenario (for example 3 doctors) can
     * change one setting without touching the original.
     *
     * @return a copy with the same values
     */
    public ClinicParameters copy() {
        ClinicParameters c = new ClinicParameters();
        c.timeBetweenArrivals = timeBetweenArrivals;
        c.examTimeMiddleAge = examTimeMiddleAge;
        c.examTimeElderly = examTimeElderly;
        c.probabilityElderly = probabilityElderly;
        c.nurseTimeMiddleAge = nurseTimeMiddleAge;
        c.nurseTimeElderly = nurseTimeElderly;
        c.probabilityImpatient = probabilityImpatient;
        c.patienceLimit = patienceLimit;
        c.doctorCount = doctorCount;
        c.extraDoctorRole = extraDoctorRole;
        c.openingMinutes = openingMinutes;
        c.replications = replications;
        c.seed = seed;
        return c;
    }

    /**
     * Checks that every input makes sense and explains the first problem found.
     *
     * @throws IllegalArgumentException with a message the user can act on
     */
    public void validate() {
        requireDistribution(timeBetweenArrivals, "Time between arrivals");
        requireDistribution(examTimeMiddleAge, "Middle-age exam time");
        requireDistribution(examTimeElderly, "Elderly exam time");
        if (timeBetweenArrivals.minValue() < 0) {
            throw new IllegalArgumentException("Times between arrivals can't be negative.");
        }
        if (!(timeBetweenArrivals.theoreticalMean() > 0)) {
            throw new IllegalArgumentException("The average time between arrivals must be more than 0.");
        }
        if (examTimeMiddleAge.minValue() <= 0 || examTimeElderly.minValue() <= 0) {
            throw new IllegalArgumentException("Every exam time must be more than 0 minutes.");
        }
        requireProbability(probabilityElderly, "The share of elderly patients");
        requireProbability(probabilityImpatient, "The share of middle-age patients who leave");
        if (!(nurseTimeMiddleAge > 0) || !(nurseTimeElderly > 0)) {
            throw new IllegalArgumentException("Nurse times must be more than 0 minutes.");
        }
        if (!(patienceLimit >= 0)) {
            throw new IllegalArgumentException("The patience limit can't be negative.");
        }
        if (doctorCount < 2 || doctorCount > MAX_DOCTORS) {
            throw new IllegalArgumentException("The clinic needs between 2 and " + MAX_DOCTORS
                    + " doctors (Doctor 2 is the only one who sees elderly patients).");
        }
        if (extraDoctorRole == null) {
            throw new IllegalArgumentException("Choose a role for the extra doctors.");
        }
        if (!(openingMinutes > 0)) {
            throw new IllegalArgumentException("The clinic must be open for more than 0 minutes.");
        }
        if (replications < 1) {
            throw new IllegalArgumentException("Run at least one replication.");
        }
    }

    /**
     * Fails with a clear message if a distribution is missing.
     *
     * @param distribution the distribution to check
     * @param what         its name for the message
     */
    private static void requireDistribution(DiscreteDistribution distribution, String what) {
        if (distribution == null) {
            throw new IllegalArgumentException(what + " has no table.");
        }
    }

    /**
     * Fails with a clear message if a number is not a probability.
     *
     * @param value the number to check
     * @param what  its name for the message
     */
    private static void requireProbability(double value, String what) {
        if (!(value >= 0 && value <= 1)) {
            throw new IllegalArgumentException(what + " must be between 0 and 1.");
        }
    }

    /**
     * Returns the role of a doctor: Doctor 1 sees middle-age patients only,
     * Doctor 2 sees elderly first, and extra doctors take the chosen role.
     *
     * @param doctorNumber the doctor's number, starting at 1
     * @return that doctor's role
     */
    public DoctorRole roleOfDoctor(int doctorNumber) {
        if (doctorNumber == 1) {
            return DoctorRole.MIDDLE_AGE_ONLY;
        }
        if (doctorNumber == 2) {
            return DoctorRole.ELDERLY_FIRST;
        }
        return extraDoctorRole;
    }

    /**
     * Works out how many patients a day to expect, with the renewal equation
     * of the arrival process. Let m(t) be the expected number of arrivals
     * after patient 1 up to minute t; the first gap g either passes t
     * (no arrival) or brings one patient, after which the process starts
     * again: m(t) = sum over gaps g up to t of P(g) x (1 + m(t - g)). A day
     * has patient 1 at opening plus m(closing time) more. A gap of 0
     * (patients arriving together) puts m(t) on both sides, so that part is
     * solved for m(t). The equation is worked out minute by minute, so it
     * needs gaps and an opening time in whole minutes.
     *
     * <p>This is the theory for "patients per day": the simple estimate
     * opening / average gap is a little off, because the day starts with a
     * patient and ends part-way through a gap.</p>
     *
     * @return the expected number of patients per day, or NaN if the gaps
     *         or the opening time are not whole minutes
     */
    public double expectedPatientsPerDay() {
        DiscreteDistribution gaps = timeBetweenArrivals;
        if (gaps == null || !gaps.hasOnlyWholeValues() || gaps.minValue() < 0
                || openingMinutes != Math.rint(openingMinutes) || openingMinutes < 0 || openingMinutes > 100_000) {
            return Double.NaN;
        }
        double sameMinute = 0;
        for (int row = 0; row < gaps.size(); row++) {
            if (gaps.getValue(row) == 0) {
                sameMinute += gaps.getProbability(row);
            }
        }
        if (sameMinute >= 1) {
            return Double.NaN;
        }
        int closing = (int) openingMinutes;
        double[] m = new double[closing + 1];
        for (int t = 0; t <= closing; t++) {
            double sum = sameMinute;
            for (int row = 0; row < gaps.size(); row++) {
                int g = (int) gaps.getValue(row);
                if (g >= 1 && g <= t) {
                    sum += gaps.getProbability(row) * (1 + m[t - g]);
                }
            }
            m[t] = sum / (1 - sameMinute);
        }
        return 1 + m[closing];
    }

    /**
     * Builds the patient-type distribution from the share of elderly
     * patients: middle-age first (random digits 01-70), then elderly (71-00).
     *
     * @return the patient-type distribution
     */
    public DiscreteDistribution patientTypeDistribution() {
        return new DiscreteDistribution("Patient type",
                new double[] {MIDDLE_AGE, ELDERLY},
                new double[] {1 - probabilityElderly, probabilityElderly},
                new String[] {"Middle-age", "Elderly"});
    }

    /**
     * Builds the leaving distribution for middle-age patients: "leaves after
     * the limit" first (random digits 01-20), then "waits" (21-00).
     *
     * @return the impatience distribution
     */
    public DiscreteDistribution impatienceDistribution() {
        return new DiscreteDistribution("Leaves if the wait passes the limit",
                new double[] {IMPATIENT, PATIENT},
                new double[] {probabilityImpatient, 1 - probabilityImpatient},
                new String[] {"Yes (impatient)", "No"});
    }

    /**
     * Returns the nurse's time for a patient type.
     *
     * @param elderly true for an elderly patient
     * @return the vitals time in minutes
     */
    public double nurseTimeFor(boolean elderly) {
        return elderly ? nurseTimeElderly : nurseTimeMiddleAge;
    }

    /**
     * Returns the exam-time distribution for a patient type.
     *
     * @param elderly true for an elderly patient
     * @return Table 3 for elderly patients, Table 2 for middle-age patients
     */
    public DiscreteDistribution examTimeFor(boolean elderly) {
        return elderly ? examTimeElderly : examTimeMiddleAge;
    }

    /**
     * Returns the distribution of the time between arrivals (Table 1).
     *
     * @return the time-between-arrivals distribution
     */
    public DiscreteDistribution getTimeBetweenArrivals() {
        return timeBetweenArrivals;
    }

    /**
     * Sets the distribution of the time between arrivals (Table 1).
     *
     * @param distribution the new distribution
     */
    public void setTimeBetweenArrivals(DiscreteDistribution distribution) {
        this.timeBetweenArrivals = distribution;
    }

    /**
     * Returns the middle-age exam-time distribution (Table 2).
     *
     * @return the middle-age exam-time distribution
     */
    public DiscreteDistribution getExamTimeMiddleAge() {
        return examTimeMiddleAge;
    }

    /**
     * Sets the middle-age exam-time distribution (Table 2).
     *
     * @param distribution the new distribution
     */
    public void setExamTimeMiddleAge(DiscreteDistribution distribution) {
        this.examTimeMiddleAge = distribution;
    }

    /**
     * Returns the elderly exam-time distribution (Table 3).
     *
     * @return the elderly exam-time distribution
     */
    public DiscreteDistribution getExamTimeElderly() {
        return examTimeElderly;
    }

    /**
     * Sets the elderly exam-time distribution (Table 3).
     *
     * @param distribution the new distribution
     */
    public void setExamTimeElderly(DiscreteDistribution distribution) {
        this.examTimeElderly = distribution;
    }

    /**
     * Returns the share of patients who are elderly.
     *
     * @return a probability (0.3 in the spec)
     */
    public double getProbabilityElderly() {
        return probabilityElderly;
    }

    /**
     * Sets the share of patients who are elderly.
     *
     * @param probability a probability between 0 and 1
     */
    public void setProbabilityElderly(double probability) {
        this.probabilityElderly = probability;
    }

    /**
     * Returns the nurse's time for a middle-age patient.
     *
     * @return minutes (2 in the spec)
     */
    public double getNurseTimeMiddleAge() {
        return nurseTimeMiddleAge;
    }

    /**
     * Sets the nurse's time for a middle-age patient.
     *
     * @param minutes the vitals time
     */
    public void setNurseTimeMiddleAge(double minutes) {
        this.nurseTimeMiddleAge = minutes;
    }

    /**
     * Returns the nurse's time for an elderly patient.
     *
     * @return minutes (4 in the spec)
     */
    public double getNurseTimeElderly() {
        return nurseTimeElderly;
    }

    /**
     * Sets the nurse's time for an elderly patient.
     *
     * @param minutes the vitals time
     */
    public void setNurseTimeElderly(double minutes) {
        this.nurseTimeElderly = minutes;
    }

    /**
     * Returns the share of middle-age patients who leave once their wait passes the limit.
     *
     * @return a probability (0.2 in the spec)
     */
    public double getProbabilityImpatient() {
        return probabilityImpatient;
    }

    /**
     * Sets the share of middle-age patients who leave once their wait passes the limit.
     *
     * @param probability a probability between 0 and 1
     */
    public void setProbabilityImpatient(double probability) {
        this.probabilityImpatient = probability;
    }

    /**
     * Returns the doctor-queue wait after which impatient patients leave.
     *
     * @return minutes (20 in the spec)
     */
    public double getPatienceLimit() {
        return patienceLimit;
    }

    /**
     * Sets the doctor-queue wait after which impatient patients leave.
     *
     * @param minutes the patience limit
     */
    public void setPatienceLimit(double minutes) {
        this.patienceLimit = minutes;
    }

    /**
     * Returns the number of doctors.
     *
     * @return 2 in the spec, 3 for question 8
     */
    public int getDoctorCount() {
        return doctorCount;
    }

    /**
     * Sets the number of doctors.
     *
     * @param count between 2 and MAX_DOCTORS
     */
    public void setDoctorCount(int count) {
        this.doctorCount = count;
    }

    /**
     * Returns the role given to doctors 3 and above.
     *
     * @return the extra doctors' role
     */
    public DoctorRole getExtraDoctorRole() {
        return extraDoctorRole;
    }

    /**
     * Sets the role given to doctors 3 and above.
     *
     * @param role the extra doctors' role
     */
    public void setExtraDoctorRole(DoctorRole role) {
        this.extraDoctorRole = role;
    }

    /**
     * Returns how long the doors stay open for new patients.
     *
     * @return minutes from opening (480 = 8 hours)
     */
    public double getOpeningMinutes() {
        return openingMinutes;
    }

    /**
     * Sets how long the doors stay open for new patients.
     *
     * @param minutes minutes from opening
     */
    public void setOpeningMinutes(double minutes) {
        this.openingMinutes = minutes;
    }

    /**
     * Returns the number of replications (independent clinic days) to run.
     *
     * @return R
     */
    public int getReplications() {
        return replications;
    }

    /**
     * Sets the number of replications to run.
     *
     * @param count R, at least 1
     */
    public void setReplications(int count) {
        this.replications = count;
    }

    /**
     * Returns the seed that fixes every random number of a run.
     *
     * @return the seed
     */
    public long getSeed() {
        return seed;
    }

    /**
     * Sets the seed that fixes every random number of a run.
     *
     * @param seed any whole number
     */
    public void setSeed(long seed) {
        this.seed = seed;
    }
}
