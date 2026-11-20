package sim.clinic;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;

import sim.core.ChiSquareTest;
import sim.core.DiscreteDistribution;
import sim.core.RandomSource;
import sim.core.ReplicationRunner;

/**
 * The Medical Clinic model: a multi-channel queue with one nurse and two
 * (or more) doctors, simulated with an event list and the three-phase
 * method.
 *
 * <p>The clock jumps from one event time to the next. At each event time:</p>
 * <ol>
 *   <li><b>Phase A:</b> the clock moves to the time of the next event.</li>
 *   <li><b>Phase B:</b> every arrival and every end of service due at that
 *       time is carried out. These only change the state (who is waiting,
 *       who is free); nobody starts a service yet.</li>
 *   <li><b>Phase C:</b> every free server takes the next patient its rules
 *       allow: the nurse takes elderly patients first, Doctor 2 takes elderly
 *       patients first, Doctor 1 takes middle-age patients, and Doctor 2
 *       helps with middle-age patients when no elderly patient is waiting.</li>
 *   <li>Last, impatient patients whose wait for a doctor has reached the
 *       limit (20 minutes) leave.</li>
 * </ol>
 *
 * <p>Doors open at minute 0 and the first patient arrives then. Patients who
 * arrive by the closing time are all seen (or leave); the day ends when the
 * last patient goes. One object can run many replications; each call to
 * {@link #simulate(RandomSource[], boolean)} starts a new, empty day.</p>
 */
public final class ClinicSimulation implements ReplicationRunner.Model {

    /** Index of the random stream that gives the times between arrivals. */
    public static final int STREAM_GAP = 0;
    /** Index of the random stream that gives each patient's type. */
    public static final int STREAM_TYPE = 1;
    /** Index of the random stream that gives each patient's exam time. */
    public static final int STREAM_EXAM = 2;
    /** Index of the random stream that decides whether a middle-age patient is impatient. */
    public static final int STREAM_LEAVE = 3;
    /** Number of random streams one replication uses. */
    public static final int STREAM_COUNT = 4;

    /** Question 1: the doctor's exam time of middle-age patients. */
    public static final String EXAM_MIDDLE = "Exam time, middle-age (min)";
    /** Question 1: the doctor's exam time of elderly patients. */
    public static final String EXAM_ELDERLY = "Exam time, elderly (min)";
    /** Questions 1 and 6: nurse plus doctor time of middle-age patients. */
    public static final String VISIT_MIDDLE = "Nurse + exam time, middle-age (min)";
    /** Questions 1 and 6: nurse plus doctor time of elderly patients. */
    public static final String VISIT_ELDERLY = "Nurse + exam time, elderly (min)";
    /** Question 2: wait for the nurse, middle-age patients. */
    public static final String WAIT_NURSE_MIDDLE = "Wait for the nurse, middle-age (min)";
    /** Question 2: wait for the nurse, elderly patients. */
    public static final String WAIT_NURSE_ELDERLY = "Wait for the nurse, elderly (min)";
    /** Question 2: wait for the nurse, all patients. */
    public static final String WAIT_NURSE_ALL = "Wait for the nurse, all patients (min)";
    /** Question 2: wait for a doctor, middle-age patients. */
    public static final String WAIT_DOCTOR_MIDDLE = "Wait for a doctor, middle-age (min)";
    /** Question 2: wait for a doctor, elderly patients. */
    public static final String WAIT_DOCTOR_ELDERLY = "Wait for a doctor, elderly (min)";
    /** Question 2: wait for a doctor, all patients. */
    public static final String WAIT_DOCTOR_ALL = "Wait for a doctor, all patients (min)";
    /** Question 2: both waits together, middle-age patients. */
    public static final String WAIT_TOTAL_MIDDLE = "Total wait, middle-age (min)";
    /** Question 2: both waits together, elderly patients. */
    public static final String WAIT_TOTAL_ELDERLY = "Total wait, elderly (min)";
    /** Question 2: both waits together, all patients. */
    public static final String WAIT_TOTAL_ALL = "Total wait, all patients (min)";
    /** Question 3: the longest the nurse's queue got in the day. */
    public static final String MAX_QUEUE_NURSE = "Longest nurse queue (patients)";
    /** Question 3: the longest the middle-age queue (Doctor 1's queue) got in the day. */
    public static final String MAX_QUEUE_MIDDLE = "Longest middle-age queue, Doctor 1's (patients)";
    /** Question 3: the longest the elderly queue (Doctor 2's queue) got in the day. */
    public static final String MAX_QUEUE_ELDERLY = "Longest elderly queue, Doctor 2's (patients)";
    /** Question 4: share of patients who waited for the nurse. */
    public static final String WAITED_NURSE = "Waited for the nurse (% of patients)";
    /** Question 4: share of middle-age patients who waited for a doctor. */
    public static final String WAITED_MIDDLE = "Waited for a doctor (% of middle-age)";
    /** Question 4: share of elderly patients who waited for a doctor. */
    public static final String WAITED_ELDERLY = "Waited for a doctor (% of elderly)";
    /** Question 5: share of the day the nurse was idle. */
    public static final String IDLE_NURSE = "Nurse idle time (%)";
    /** Question 6: the nurse's time with middle-age patients. */
    public static final String NURSE_TIME_MIDDLE = "Nurse time, middle-age (min)";
    /** Question 6: the nurse's time with elderly patients. */
    public static final String NURSE_TIME_ELDERLY = "Nurse time, elderly (min)";
    /** Question 7: the sampled times between arrivals, averaged. */
    public static final String AVG_GAP = "Time between arrivals (min)";
    /** Extra: patients who arrived in the day. */
    public static final String PATIENTS = "Patients per day";
    /** Extra: share of the patients who were elderly. */
    public static final String ELDERLY_SHARE = "Elderly patients (%)";
    /** Extra: patients who left without an exam. */
    public static final String LEFT = "Patients who left per day";
    /** Extra: share of the middle-age patients who left without an exam. */
    public static final String LEFT_SHARE = "Middle-age patients who left (%)";
    /** Extra: share of the examined middle-age patients that Doctor 2 examined. */
    public static final String HELPED = "Middle-age exams done by Doctor 2 (%)";
    /** Extra: time from arrival to leaving, middle-age patients. */
    public static final String IN_CLINIC_MIDDLE = "Time in clinic, middle-age (min)";
    /** Extra: time from arrival to leaving, elderly patients. */
    public static final String IN_CLINIC_ELDERLY = "Time in clinic, elderly (min)";
    /** Extra: time from arrival to leaving, all patients. */
    public static final String IN_CLINIC_ALL = "Time in clinic, all patients (min)";
    /** Extra: total wait of the patients who waited at all. */
    public static final String WAIT_OF_WAITERS = "Total wait of those who waited (min)";
    /** Extra: average number of patients waiting for the nurse over the day. */
    public static final String AVG_QUEUE_NURSE = "Average nurse queue (patients)";
    /** Extra: average number of middle-age patients waiting for a doctor over the day. */
    public static final String AVG_QUEUE_MIDDLE = "Average middle-age queue (patients)";
    /** Extra: average number of elderly patients waiting for a doctor over the day. */
    public static final String AVG_QUEUE_ELDERLY = "Average elderly queue (patients)";
    /** Extra: the minute the last patient left. */
    public static final String DAY_LENGTH = "Length of the clinic day (min)";
    /** Extra: how long the clinic stayed open after the doors closed. */
    public static final String OVERTIME = "Time open after the doors close (min)";

    private static final int QUEUE_NURSE = 0;
    private static final int QUEUE_MIDDLE = 1;
    private static final int QUEUE_ELDERLY = 2;
    private static final int TYPE_MIDDLE = 0;
    private static final int TYPE_ELDERLY = 1;
    private static final int ALL_TYPES = 2;

    /** Event times are rounded to a millionth of a minute, so 0.1 + 0.2 and 0.3 count as the same minute. */
    private static final double TIME_ROUNDING = 1e6;

    /** The order in which doctors are offered a middle-age patient: Doctor 1's role first. */
    private static final DoctorRole[] MIDDLE_AGE_ORDER = {DoctorRole.MIDDLE_AGE_ONLY, DoctorRole.ELDERLY_FIRST};

    private final ClinicParameters parameters;
    private final DiscreteDistribution patientTypes;
    private final DiscreteDistribution impatience;
    private final DoctorRole[] roles;
    private final ChiSquareTest gapFit;
    private final ChiSquareTest typeFit;
    private final ChiSquareTest examMiddleFit;
    private final ChiSquareTest examElderlyFit;
    private final ChiSquareTest impatienceFit;
    private final List<Double> totalWaitsMiddle = new ArrayList<>();
    private final List<Double> totalWaitsElderly = new ArrayList<>();

    // ---- State of the system (reset at the start of every run) ----
    private final PriorityQueue<ClinicEvent> eventList = new PriorityQueue<>();
    private final Deque<Patient> nurseQueueElderly = new ArrayDeque<>();
    private final Deque<Patient> nurseQueueMiddle = new ArrayDeque<>();
    private final Deque<Patient> doctorQueueElderly = new ArrayDeque<>();
    private final Deque<Patient> doctorQueueMiddle = new ArrayDeque<>();
    private Patient withNurse;
    private Patient[] withDoctor;
    private double clock;
    private long nextSequence;
    private RandomSource[] streams;

    // ---- Statistics of the current run ----
    private List<Patient> patients;
    private double gapTotal;
    private int gapCount;
    private double nurseBusy;
    private double[] doctorBusy;
    private int[] queueLength;
    private int[] longestQueue;
    private double[] queueArea;
    private double lastDeparture;
    private List<double[]> trace;

    /**
     * Creates the model for one set of inputs.
     *
     * @param parameters every input of the model
     * @throws IllegalArgumentException if an input is invalid
     */
    public ClinicSimulation(ClinicParameters parameters) {
        parameters.validate();
        this.parameters = parameters.copy();
        this.patientTypes = this.parameters.patientTypeDistribution();
        this.impatience = this.parameters.impatienceDistribution();
        this.roles = new DoctorRole[this.parameters.getDoctorCount()];
        for (int d = 0; d < roles.length; d++) {
            roles[d] = this.parameters.roleOfDoctor(d + 1);
        }
        this.gapFit = new ChiSquareTest(this.parameters.getTimeBetweenArrivals());
        this.typeFit = new ChiSquareTest(patientTypes);
        this.examMiddleFit = new ChiSquareTest(this.parameters.getExamTimeMiddleAge());
        this.examElderlyFit = new ChiSquareTest(this.parameters.getExamTimeElderly());
        this.impatienceFit = new ChiSquareTest(impatience);
    }

    /**
     * Returns how many random streams one replication uses: gaps, types,
     * exam times and the leaving decision.
     *
     * @return 4
     */
    @Override
    public int streamCount() {
        return STREAM_COUNT;
    }

    /**
     * Runs one replication (one clinic day) and returns its output measures.
     *
     * @param streams the replication's four random streams
     * @return each output measure by name
     */
    @Override
    public Map<String, Double> runReplication(RandomSource[] streams) {
        return simulate(streams, false).getMeasures();
    }

    /**
     * Runs one clinic day with the three-phase method.
     *
     * @param streams     the four random streams (gaps, types, exam times, leaving)
     * @param keepDetails true to keep the queue lengths over the day (for the chart)
     * @return the measures, every patient's visit and (if asked for) the queue trace
     * @throws IllegalArgumentException if fewer than four streams are given
     */
    public ClinicRun simulate(RandomSource[] streams, boolean keepDetails) {
        reset(streams, keepDetails);
        schedule(0, ClinicEvent.Kind.ARRIVAL, new Patient(1, 0, Double.NaN, Double.NaN), 0);
        while (!eventList.isEmpty()) {
            double now = eventList.peek().time;
            advanceClock(now);
            while (!eventList.isEmpty() && eventList.peek().time == now && !eventList.peek().isLeave()) {
                handle(eventList.poll());
            }
            startServices();
            while (!eventList.isEmpty() && eventList.peek().time == now && eventList.peek().isLeave()) {
                leave(eventList.poll().patient);
            }
            recordQueues(keepDetails);
        }
        if (keepDetails && (trace.isEmpty() || trace.get(trace.size() - 1)[0] < lastDeparture)) {
            trace.add(new double[] {lastDeparture, 0, 0, 0});
        }
        return new ClinicRun(measures(), patients, keepDetails ? trace : new ArrayList<>(), lastDeparture);
    }

    /**
     * Empties the clinic for a new day and clears the run's statistics.
     *
     * @param newStreams  the random streams of the new run
     * @param keepDetails whether to keep the queue trace
     */
    private void reset(RandomSource[] newStreams, boolean keepDetails) {
        if (newStreams == null || newStreams.length < STREAM_COUNT) {
            throw new IllegalArgumentException("The clinic needs " + STREAM_COUNT + " random streams.");
        }
        streams = newStreams;
        eventList.clear();
        nurseQueueElderly.clear();
        nurseQueueMiddle.clear();
        doctorQueueElderly.clear();
        doctorQueueMiddle.clear();
        withNurse = null;
        withDoctor = new Patient[roles.length];
        clock = 0;
        nextSequence = 0;
        patients = new ArrayList<>();
        gapTotal = 0;
        gapCount = 0;
        nurseBusy = 0;
        doctorBusy = new double[roles.length];
        queueLength = new int[3];
        longestQueue = new int[3];
        queueArea = new double[3];
        lastDeparture = 0;
        trace = keepDetails ? new ArrayList<>() : null;
    }

    /**
     * Phase A: moves the clock to the next event time, first adding the
     * time that has passed to each queue's running total of
     * "patients waiting x minutes" (used for the average queue length).
     *
     * @param now the time of the next event
     */
    private void advanceClock(double now) {
        for (int q = 0; q < 3; q++) {
            queueArea[q] += queueLength[q] * (now - clock);
        }
        clock = now;
    }

    /**
     * Phase B: carries out one arrival or end of service.
     *
     * @param event the event to carry out
     */
    private void handle(ClinicEvent event) {
        switch (event.kind) {
            case ARRIVAL:
                arrive(event.patient);
                break;
            case NURSE_DONE:
                finishNurse(event.patient);
                break;
            case EXAM_DONE:
                finishExam(event.patient, event.doctor);
                break;
            default:
                throw new IllegalStateException("Leaving is handled after phase C.");
        }
    }

    /**
     * A patient arrives: draws their type, exam time and (for a middle-age
     * patient) whether they are impatient, puts them in the nurse's queue,
     * and schedules the next arrival.
     *
     * @param p the arriving patient
     */
    private void arrive(Patient p) {
        p.typeRandomNumber = streams[STREAM_TYPE].nextUniform();
        int typeRow = patientTypes.rowFor(p.typeRandomNumber);
        p.elderly = patientTypes.getValue(typeRow) == ClinicParameters.ELDERLY;
        typeFit.record(typeRow);

        p.examRandomNumber = streams[STREAM_EXAM].nextUniform();
        p.examTime = parameters.examTimeFor(p.elderly).sample(p.examRandomNumber);
        p.nurseTime = parameters.nurseTimeFor(p.elderly);

        if (!p.elderly) {
            p.leaveRandomNumber = streams[STREAM_LEAVE].nextUniform();
            int leaveRow = impatience.rowFor(p.leaveRandomNumber);
            p.impatient = impatience.getValue(leaveRow) == ClinicParameters.IMPATIENT;
            impatienceFit.record(leaveRow);
        }

        patients.add(p);
        (p.elderly ? nurseQueueElderly : nurseQueueMiddle).addLast(p);
        scheduleNextArrival(p);
    }

    /**
     * Draws the time until the next patient and schedules their arrival if
     * it is no later than the closing time.
     *
     * <p>The day's average time between arrivals uses only the gaps between
     * patients who were let in: (arrivals - 1) gaps, as in the lab formula.
     * The goodness-of-fit counts take every gap drawn, including the last
     * one that would bring a patient after closing. Pooled over many days,
     * leaving that last gap out would over-count short gaps, because busy
     * days contribute more of them.</p>
     *
     * @param previous the patient who just arrived
     */
    private void scheduleNextArrival(Patient previous) {
        double u = streams[STREAM_GAP].nextUniform();
        DiscreteDistribution gaps = parameters.getTimeBetweenArrivals();
        double gap = gaps.sample(u);
        gapFit.record(gaps.rowFor(u));
        double next = roundTime(clock + gap);
        if (next <= parameters.getOpeningMinutes()) {
            gapTotal += gap;
            gapCount++;
            schedule(next, ClinicEvent.Kind.ARRIVAL, new Patient(previous.number + 1, next, u, gap), 0);
        }
    }

    /**
     * The nurse finishes: the nurse is free, and the patient joins the
     * queue for a doctor. An impatient middle-age patient gets a leaving
     * event at the moment their wait would reach the limit; it is
     * cancelled if a doctor calls them in first.
     *
     * @param p the patient the nurse just finished with
     */
    private void finishNurse(Patient p) {
        withNurse = null;
        p.nurseEnd = clock;
        if (p.elderly) {
            doctorQueueElderly.addLast(p);
        } else {
            doctorQueueMiddle.addLast(p);
            if (p.impatient) {
                p.pendingLeave = schedule(clock + parameters.getPatienceLimit(), ClinicEvent.Kind.LEAVE, p, 0);
            }
        }
    }

    /**
     * A doctor finishes an exam: the doctor is free and the patient goes home.
     *
     * @param p      the patient who was examined
     * @param doctor the doctor's index (0 for Doctor 1)
     */
    private void finishExam(Patient p, int doctor) {
        withDoctor[doctor] = null;
        p.examEnd = clock;
        depart(p);
    }

    /**
     * Phase C: every free server takes the next patient its rules allow.
     * The nurse takes elderly patients first. Elderly patients go to the
     * doctors who see elderly patients first (Doctor 2). Middle-age patients
     * go first to the doctors who see only middle-age patients (Doctor 1)
     * and then to Doctor 2, who by then is free only if no elderly patient
     * is waiting. Doctors are always tried in number order.
     */
    private void startServices() {
        if (withNurse == null) {
            Patient next = nurseQueueElderly.isEmpty() ? nurseQueueMiddle.pollFirst() : nurseQueueElderly.pollFirst();
            if (next != null) {
                startNurse(next);
            }
        }
        for (int d = 0; d < roles.length; d++) {
            if (withDoctor[d] == null && roles[d] == DoctorRole.ELDERLY_FIRST && !doctorQueueElderly.isEmpty()) {
                startExam(doctorQueueElderly.pollFirst(), d);
            }
        }
        for (DoctorRole role : MIDDLE_AGE_ORDER) {
            for (int d = 0; d < roles.length; d++) {
                if (withDoctor[d] == null && roles[d] == role && !doctorQueueMiddle.isEmpty()) {
                    startExam(doctorQueueMiddle.pollFirst(), d);
                }
            }
        }
    }

    /**
     * The nurse starts the vitals of a patient.
     *
     * @param p the patient
     */
    private void startNurse(Patient p) {
        withNurse = p;
        p.nurseStart = clock;
        nurseBusy += p.nurseTime;
        schedule(clock + p.nurseTime, ClinicEvent.Kind.NURSE_DONE, p, 0);
    }

    /**
     * A doctor starts an exam. An impatient patient who is called in no longer leaves.
     *
     * @param p      the patient
     * @param doctor the doctor's index (0 for Doctor 1)
     */
    private void startExam(Patient p, int doctor) {
        if (p.pendingLeave != null) {
            eventList.remove(p.pendingLeave);
            p.pendingLeave = null;
        }
        withDoctor[doctor] = p;
        p.doctor = doctor + 1;
        p.examStart = clock;
        doctorBusy[doctor] += p.examTime;
        DiscreteDistribution table = parameters.examTimeFor(p.elderly);
        (p.elderly ? examElderlyFit : examMiddleFit).record(table.rowFor(p.examRandomNumber));
        schedule(clock + p.examTime, ClinicEvent.Kind.EXAM_DONE, p, doctor);
    }

    /**
     * An impatient patient's wait for a doctor has reached the limit with
     * no doctor free, so they leave without an exam.
     *
     * @param p the patient who leaves
     */
    private void leave(Patient p) {
        doctorQueueMiddle.remove(p);
        p.pendingLeave = null;
        p.left = true;
        p.leftTime = clock;
        depart(p);
    }

    /**
     * Records that a patient has gone (examined or not).
     *
     * @param p the departing patient
     */
    private void depart(Patient p) {
        lastDeparture = Math.max(lastDeparture, clock);
        (p.elderly ? totalWaitsElderly : totalWaitsMiddle).add(p.getTotalWait());
    }

    /**
     * After all events of a minute are done, records the queue lengths:
     * the longest so far, and (if asked for) any change for the chart.
     *
     * @param keepDetails whether to keep the queue trace
     */
    private void recordQueues(boolean keepDetails) {
        int[] lengths = {
            nurseQueueElderly.size() + nurseQueueMiddle.size(),
            doctorQueueMiddle.size(),
            doctorQueueElderly.size()
        };
        boolean changed = false;
        for (int q = 0; q < 3; q++) {
            longestQueue[q] = Math.max(longestQueue[q], lengths[q]);
            changed |= lengths[q] != queueLength[q];
            queueLength[q] = lengths[q];
        }
        if (keepDetails && (changed || trace.isEmpty())) {
            trace.add(new double[] {clock, lengths[0], lengths[1], lengths[2]});
        }
    }

    /**
     * Adds an event to the event list.
     *
     * @param time    when it happens (rounded to a millionth of a minute)
     * @param kind    what happens
     * @param patient who it happens to
     * @param doctor  the doctor's index for an end of exam, otherwise 0
     * @return the event, so a leaving event can be cancelled later
     */
    private ClinicEvent schedule(double time, ClinicEvent.Kind kind, Patient patient, int doctor) {
        ClinicEvent event = new ClinicEvent(roundTime(time), kind, patient, doctor, nextSequence++);
        eventList.add(event);
        return event;
    }

    /**
     * Rounds a time to a millionth of a minute.
     *
     * @param time a time in minutes
     * @return the rounded time
     */
    private static double roundTime(double time) {
        return Math.rint(time * TIME_ROUNDING) / TIME_ROUNDING;
    }

    /**
     * Works out the run's output measures from the patients' visits and the
     * servers' busy times. Averages over no patients (for example elderly
     * waits on a day without elderly patients) are NaN, which the
     * statistics skip.
     *
     * @return each measure by name, always in the same order
     */
    private Map<String, Double> measures() {
        Mean examMiddle = new Mean();
        Mean examElderly = new Mean();
        Mean visitMiddle = new Mean();
        Mean visitElderly = new Mean();
        Mean nurseMiddle = new Mean();
        Mean nurseElderly = new Mean();
        Mean[] nurseWait = {new Mean(), new Mean(), new Mean()};
        Mean[] doctorWait = {new Mean(), new Mean(), new Mean()};
        Mean[] totalWait = {new Mean(), new Mean(), new Mean()};
        Mean[] inClinic = {new Mean(), new Mean(), new Mean()};
        Mean waitOfWaiters = new Mean();
        int[] count = new int[2];
        int waitedNurse = 0;
        int[] waitedDoctor = new int[2];
        int left = 0;
        int examinedMiddle = 0;
        int helped = 0;

        for (Patient p : patients) {
            int type = p.elderly ? TYPE_ELDERLY : TYPE_MIDDLE;
            count[type]++;
            addToTypeAndAll(nurseWait, type, p.getNurseWait());
            addToTypeAndAll(doctorWait, type, p.getDoctorWait());
            addToTypeAndAll(totalWait, type, p.getTotalWait());
            addToTypeAndAll(inClinic, type, p.getTimeInClinic());
            if (p.getNurseWait() > 0) {
                waitedNurse++;
            }
            if (p.getDoctorWait() > 0) {
                waitedDoctor[type]++;
            }
            if (p.getTotalWait() > 0) {
                waitOfWaiters.add(p.getTotalWait());
            }
            (p.elderly ? nurseElderly : nurseMiddle).add(p.nurseTime);
            if (p.left) {
                left++;
            } else {
                (p.elderly ? examElderly : examMiddle).add(p.examTime);
                (p.elderly ? visitElderly : visitMiddle).add(p.nurseTime + p.examTime);
                if (!p.elderly) {
                    examinedMiddle++;
                    if (p.doctor == 2) {
                        helped++;
                    }
                }
            }
        }

        double day = lastDeparture;
        Map<String, Double> m = new LinkedHashMap<>();
        m.put(EXAM_MIDDLE, examMiddle.value());
        m.put(EXAM_ELDERLY, examElderly.value());
        m.put(VISIT_MIDDLE, visitMiddle.value());
        m.put(VISIT_ELDERLY, visitElderly.value());
        m.put(WAIT_NURSE_MIDDLE, nurseWait[TYPE_MIDDLE].value());
        m.put(WAIT_NURSE_ELDERLY, nurseWait[TYPE_ELDERLY].value());
        m.put(WAIT_NURSE_ALL, nurseWait[ALL_TYPES].value());
        m.put(WAIT_DOCTOR_MIDDLE, doctorWait[TYPE_MIDDLE].value());
        m.put(WAIT_DOCTOR_ELDERLY, doctorWait[TYPE_ELDERLY].value());
        m.put(WAIT_DOCTOR_ALL, doctorWait[ALL_TYPES].value());
        m.put(WAIT_TOTAL_MIDDLE, totalWait[TYPE_MIDDLE].value());
        m.put(WAIT_TOTAL_ELDERLY, totalWait[TYPE_ELDERLY].value());
        m.put(WAIT_TOTAL_ALL, totalWait[ALL_TYPES].value());
        m.put(MAX_QUEUE_NURSE, (double) longestQueue[QUEUE_NURSE]);
        m.put(MAX_QUEUE_MIDDLE, (double) longestQueue[QUEUE_MIDDLE]);
        m.put(MAX_QUEUE_ELDERLY, (double) longestQueue[QUEUE_ELDERLY]);
        m.put(WAITED_NURSE, percent(waitedNurse, patients.size()));
        m.put(WAITED_MIDDLE, percent(waitedDoctor[TYPE_MIDDLE], count[TYPE_MIDDLE]));
        m.put(WAITED_ELDERLY, percent(waitedDoctor[TYPE_ELDERLY], count[TYPE_ELDERLY]));
        m.put(IDLE_NURSE, 100 * (day - nurseBusy) / day);
        for (int d = 0; d < roles.length; d++) {
            m.put(idleMeasure(d + 1), 100 * (day - doctorBusy[d]) / day);
        }
        m.put(NURSE_TIME_MIDDLE, nurseMiddle.value());
        m.put(NURSE_TIME_ELDERLY, nurseElderly.value());
        m.put(AVG_GAP, gapCount == 0 ? Double.NaN : gapTotal / gapCount);
        m.put(PATIENTS, (double) patients.size());
        m.put(ELDERLY_SHARE, percent(count[TYPE_ELDERLY], patients.size()));
        m.put(LEFT, (double) left);
        m.put(LEFT_SHARE, percent(left, count[TYPE_MIDDLE]));
        m.put(HELPED, percent(helped, examinedMiddle));
        m.put(IN_CLINIC_MIDDLE, inClinic[TYPE_MIDDLE].value());
        m.put(IN_CLINIC_ELDERLY, inClinic[TYPE_ELDERLY].value());
        m.put(IN_CLINIC_ALL, inClinic[ALL_TYPES].value());
        m.put(WAIT_OF_WAITERS, waitOfWaiters.value());
        m.put(AVG_QUEUE_NURSE, queueArea[QUEUE_NURSE] / day);
        m.put(AVG_QUEUE_MIDDLE, queueArea[QUEUE_MIDDLE] / day);
        m.put(AVG_QUEUE_ELDERLY, queueArea[QUEUE_ELDERLY] / day);
        m.put(DAY_LENGTH, day);
        m.put(OVERTIME, Math.max(0, day - parameters.getOpeningMinutes()));
        return m;
    }

    /**
     * Adds a value to the average of the patient's type and to the average of all patients.
     *
     * @param means the averages: middle-age, elderly, all
     * @param type  the patient's type (0 middle-age, 1 elderly)
     * @param value the value to add
     */
    private static void addToTypeAndAll(Mean[] means, int type, double value) {
        means[type].add(value);
        means[ALL_TYPES].add(value);
    }

    /**
     * Works out a percentage.
     *
     * @param part  how many have the property
     * @param whole how many there are
     * @return 100 x part / whole, or NaN if whole is 0
     */
    private static double percent(int part, int whole) {
        return whole == 0 ? Double.NaN : 100.0 * part / whole;
    }

    /**
     * Returns the name of the idle-time measure of one doctor.
     *
     * @param doctorNumber 1, 2, 3, ...
     * @return for example "Doctor 2 idle time (%)"
     */
    public static String idleMeasure(int doctorNumber) {
        return "Doctor " + doctorNumber + " idle time (%)";
    }

    /**
     * Returns the inputs this model runs with.
     *
     * @return a copy of the parameters
     */
    public ClinicParameters getParameters() {
        return parameters.copy();
    }

    /**
     * Returns the goodness-of-fit counts of the times between arrivals,
     * over every replication this object has run.
     *
     * @return the chi-square test for Table 1
     */
    public ChiSquareTest getGapFit() {
        return gapFit;
    }

    /**
     * Returns the goodness-of-fit counts of the patient types.
     *
     * @return the chi-square test for the 0.7 / 0.3 split
     */
    public ChiSquareTest getTypeFit() {
        return typeFit;
    }

    /**
     * Returns the goodness-of-fit counts of the middle-age exam times
     * (patients who were examined).
     *
     * @return the chi-square test for Table 2
     */
    public ChiSquareTest getExamMiddleFit() {
        return examMiddleFit;
    }

    /**
     * Returns the goodness-of-fit counts of the elderly exam times.
     *
     * @return the chi-square test for Table 3
     */
    public ChiSquareTest getExamElderlyFit() {
        return examElderlyFit;
    }

    /**
     * Returns the goodness-of-fit counts of the impatience decisions of middle-age patients.
     *
     * @return the chi-square test for the 0.2 / 0.8 split
     */
    public ChiSquareTest getImpatienceFit() {
        return impatienceFit;
    }

    /**
     * Returns every middle-age patient's total wait, over every replication this object has run.
     *
     * @return the waits in minutes
     */
    public double[] getTotalWaitsMiddle() {
        return toArray(totalWaitsMiddle);
    }

    /**
     * Returns every elderly patient's total wait, over every replication this object has run.
     *
     * @return the waits in minutes
     */
    public double[] getTotalWaitsElderly() {
        return toArray(totalWaitsElderly);
    }

    /**
     * Copies a list of numbers into an array.
     *
     * @param values the list
     * @return the numbers in the same order
     */
    private static double[] toArray(List<Double> values) {
        double[] array = new double[values.size()];
        for (int i = 0; i < array.length; i++) {
            array[i] = values.get(i);
        }
        return array;
    }

    /** A running average of a list of numbers. */
    private static final class Mean {

        private double sum;
        private int count;

        /**
         * Adds a number.
         *
         * @param value the number
         */
        void add(double value) {
            sum += value;
            count++;
        }

        /**
         * Returns the average.
         *
         * @return the average, or NaN if no number was added
         */
        double value() {
            return count == 0 ? Double.NaN : sum / count;
        }
    }
}
