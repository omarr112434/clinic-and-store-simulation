package sim.clinic;

/**
 * Which patients a doctor examines. Doctor 1 and Doctor 2 have fixed roles
 * from the spec; any extra doctor (question 8) takes one of these roles.
 */
public enum DoctorRole {

    /** Examines middle-age patients only, like Doctor 1. */
    MIDDLE_AGE_ONLY("Middle-age only (like Doctor 1)"),

    /** Examines elderly patients first, and middle-age patients when no elderly patient waits, like Doctor 2. */
    ELDERLY_FIRST("Elderly first, then middle-age (like Doctor 2)");

    private final String description;

    /**
     * Gives the role the text shown in the program.
     *
     * @param description the text for drop-down lists and reports
     */
    DoctorRole(String description) {
        this.description = description;
    }

    /**
     * Returns the text shown for this role.
     *
     * @return the role's description
     */
    @Override
    public String toString() {
        return description;
    }
}
