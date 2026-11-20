package sim.clinic;

import java.util.ArrayList;
import java.util.List;

import sim.core.DiscreteDistribution;
import sim.core.Formatting;

/**
 * Turns the patients of a clinic day into the rows of a calendar table,
 * laid out like the multi-channel queue table of Lab 3: the patient's
 * arrival and random digits, the nurse, then one group of columns per
 * doctor (start, exam time, end) filled in only under the doctor who
 * examined the patient.
 */
public final class ClinicCalendar {

    /** Text shown in a cell that has nothing to report. */
    public static final String EMPTY = "-";

    /**
     * Not used: this class only holds static methods.
     */
    private ClinicCalendar() {
    }

    /**
     * Returns the column headings of the calendar table.
     *
     * @param doctorCount how many doctors the clinic has
     * @return the headings, left to right
     */
    public static String[] columns(int doctorCount) {
        List<String> columns = new ArrayList<>();
        String[] start = {
            "Patient", "RD gap", "Gap (min)", "Arrival", "RD type", "Type", "RD leave", "Impatient",
            "Nurse start", "Nurse time", "Nurse end", "Nurse wait", "RD exam"
        };
        for (String column : start) {
            columns.add(column);
        }
        for (int d = 1; d <= doctorCount; d++) {
            columns.add("Doctor " + d + " start");
            columns.add("Doctor " + d + " exam");
            columns.add("Doctor " + d + " end");
        }
        String[] end = {"Doctor wait", "Left at", "Total wait", "Time in clinic"};
        for (String column : end) {
            columns.add(column);
        }
        return columns.toArray(new String[0]);
    }

    /**
     * Builds the rows of the calendar table for the first patients of a day.
     * Random numbers are shown as random digits (for example 0.37 as "37").
     *
     * @param patients   the day's patients, in order of arrival
     * @param parameters the inputs the run used (for the random-digit ranges)
     * @param maxRows    how many patients to show at most
     * @return one row of text per patient, in the order of {@link #columns(int)}
     */
    public static String[][] rows(List<Patient> patients, ClinicParameters parameters, int maxRows) {
        int count = Math.min(maxRows, patients.size());
        String[][] rows = new String[count][];
        DiscreteDistribution types = parameters.patientTypeDistribution();
        DiscreteDistribution impatience = parameters.impatienceDistribution();
        for (int i = 0; i < count; i++) {
            rows[i] = row(patients.get(i), parameters, types, impatience);
        }
        return rows;
    }

    /**
     * Builds one row of the calendar table.
     *
     * @param p          the patient
     * @param parameters the inputs the run used
     * @param types      the patient-type distribution
     * @param impatience the leaving distribution
     * @return the row's cells as text
     */
    private static String[] row(Patient p, ClinicParameters parameters, DiscreteDistribution types,
            DiscreteDistribution impatience) {
        List<String> cells = new ArrayList<>();
        boolean first = Double.isNaN(p.getGap());
        cells.add(String.valueOf(p.getNumber()));
        cells.add(first ? EMPTY : parameters.getTimeBetweenArrivals().digitsFor(p.getGapRandomNumber()));
        cells.add(first ? EMPTY : Formatting.number(p.getGap()));
        cells.add(Formatting.number(p.getArrivalTime()));
        cells.add(types.digitsFor(p.getTypeRandomNumber()));
        cells.add(p.isElderly() ? "Elderly" : "Middle-age");
        cells.add(p.isElderly() ? EMPTY : impatience.digitsFor(p.getLeaveRandomNumber()));
        cells.add(p.isElderly() ? EMPTY : (p.isImpatient() ? "Yes" : "No"));
        cells.add(Formatting.number(p.getNurseStart()));
        cells.add(Formatting.number(p.getNurseTime()));
        cells.add(Formatting.number(p.getNurseEnd()));
        cells.add(Formatting.number(p.getNurseWait()));
        cells.add(parameters.examTimeFor(p.isElderly()).digitsFor(p.getExamRandomNumber()));
        for (int d = 1; d <= parameters.getDoctorCount(); d++) {
            boolean thisDoctor = p.getDoctor() == d;
            cells.add(thisDoctor ? Formatting.number(p.getExamStart()) : "");
            cells.add(thisDoctor ? Formatting.number(p.getExamTime()) : "");
            cells.add(thisDoctor ? Formatting.number(p.getExamEnd()) : "");
        }
        cells.add(Formatting.number(p.getDoctorWait()));
        cells.add(p.hasLeft() ? Formatting.number(p.getLeftTime()) : EMPTY);
        cells.add(Formatting.number(p.getTotalWait()));
        cells.add(Formatting.number(p.getTimeInClinic()));
        return cells.toArray(new String[0]);
    }
}
