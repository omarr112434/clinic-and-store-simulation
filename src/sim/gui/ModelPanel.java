package sim.gui;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTabbedPane;
import javax.swing.JTextArea;
import javax.swing.ScrollPaneConstants;

import sim.core.Formatting;
import sim.core.PilotStudy;

/**
 * The layout shared by the Clinic and Store tabs: a heading at the top,
 * every input in a scrolling column on the left with a status line and the
 * action buttons under it, and the outputs (results, calendar table,
 * charts, experiments) in tabs on the right.
 */
abstract class ModelPanel extends JPanel {

    private static final int INPUT_COLUMN_WIDTH = 410;

    /** The output tabs on the right; each model adds its own. */
    protected final JTabbedPane outputTabs = new JTabbedPane();

    private final JLabel statusLight = new JLabel();
    private final JTextArea statusText = new JTextArea(" ");

    /**
     * Creates the panel with its heading.
     *
     * @param heading     the problem's name, e.g. "Medical Clinic"
     * @param description one line saying what the model estimates
     */
    ModelPanel(String heading, String description) {
        super(new BorderLayout(12, 12));
        setBackground(Theme.WINDOW_BACKGROUND);
        setBorder(BorderFactory.createEmptyBorder(14, 14, 10, 14));

        JLabel title = new JLabel(heading);
        title.setFont(Theme.HEADER_FONT);
        title.setForeground(Theme.TEXT);
        JLabel subtitle = new JLabel(description);
        subtitle.setForeground(Theme.MUTED_TEXT);
        JPanel header = new JPanel(new BorderLayout(0, 2));
        header.setOpaque(false);
        header.add(title, BorderLayout.NORTH);
        header.add(subtitle, BorderLayout.SOUTH);
        add(header, BorderLayout.NORTH);
    }

    /**
     * Puts the finished input form and the action buttons on the left and the
     * output tabs on the right. Subclasses call this at the end of their constructor.
     *
     * @param form    the model's input form
     * @param actions the buttons under the form, left to right
     */
    protected void assemble(InputForm form, JButton... actions) {
        JPanel formCard = new JPanel(new BorderLayout());
        formCard.setBackground(Theme.CARD_BACKGROUND);
        formCard.setBorder(BorderFactory.createEmptyBorder(12, 14, 12, 14));
        formCard.add(form, BorderLayout.NORTH);
        JScrollPane scroll = new JScrollPane(formCard,
                ScrollPaneConstants.VERTICAL_SCROLLBAR_ALWAYS, ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.setBorder(BorderFactory.createLineBorder(Theme.BORDER));
        scroll.getVerticalScrollBar().setUnitIncrement(18);

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        buttons.setOpaque(false);
        for (int i = 0; i < actions.length; i++) {
            if (i > 0) {
                buttons.add(javax.swing.Box.createHorizontalStrut(6));
            }
            buttons.add(actions[i]);
        }
        statusText.setName("status");
        statusText.setFont(Theme.SMALL_FONT);
        statusText.setLineWrap(true);
        statusText.setWrapStyleWord(true);
        statusText.setEditable(false);
        statusText.setFocusable(false);
        statusText.setOpaque(false);
        statusText.setBackground(Theme.WINDOW_BACKGROUND);
        statusText.setBorder(BorderFactory.createEmptyBorder());
        statusLight.setVerticalAlignment(JLabel.TOP);
        statusLight.setBorder(BorderFactory.createEmptyBorder(2, 0, 0, 6));
        JPanel status = new JPanel(new BorderLayout());
        status.setOpaque(false);
        status.add(statusLight, BorderLayout.WEST);
        status.add(statusText, BorderLayout.CENTER);
        JPanel bottom = new JPanel(new BorderLayout(0, 6));
        bottom.setOpaque(false);
        bottom.add(status, BorderLayout.NORTH);
        bottom.add(buttons, BorderLayout.SOUTH);

        JPanel left = new JPanel(new BorderLayout(0, 8));
        left.setOpaque(false);
        left.setPreferredSize(new Dimension(INPUT_COLUMN_WIDTH, 100));
        left.add(scroll, BorderLayout.CENTER);
        left.add(bottom, BorderLayout.SOUTH);

        add(left, BorderLayout.WEST);
        add(outputTabs, BorderLayout.CENTER);
    }

    /**
     * Shows a green status message under the inputs.
     *
     * @param message what went well
     */
    protected void showOk(String message) {
        showStatus(message, Theme.OK);
    }

    /**
     * Shows a red status message under the inputs.
     *
     * @param message what is wrong and how to fix it
     */
    protected void showError(String message) {
        showStatus(message, Theme.ERROR);
    }

    /**
     * Shows an amber status message under the inputs: nothing failed, but
     * the result needs attention.
     *
     * @param message what to look at and what to change
     */
    protected void showWarning(String message) {
        showStatus(message, Theme.WARNING);
    }

    /**
     * Writes the outcome of "Work out R" (shared by both tabs): the pilot,
     * the replication formula, and the check with the R chosen.
     *
     * @param pilot   the pilot
     * @param check   the run with the R chosen
     * @param measure the key measure in words, such as "average total wait"
     * @param unit    its unit, such as "min"
     * @param runs    what one batch of replications is called, such as "days"
     * @return the message for the status line
     */
    protected static String replicationReport(PilotStudy pilot, PilotStudy.Check check, String measure, String unit,
            String runs) {
        String epsilon = Formatting.number(pilot.getTargetHalfWidth());
        StringBuilder text = new StringBuilder();
        text.append("Pilot of ").append(pilot.getPilotRuns()).append(' ').append(runs).append(": ").append(measure)
                .append(' ').append(Formatting.fixed(pilot.getMean(), 2)).append(' ').append(unit).append(", S0 = ")
                .append(Formatting.fixed(pilot.getStandardDeviation(), 3)).append(' ').append(unit)
                .append(". R >= (t x S0 / ").append(epsilon).append(")^2 gives R = ")
                .append(pilot.getReplicationsNeeded()).append(". Check with your R = ").append(check.getReplications())
                .append(": +/- ").append(Formatting.fixed(check.getHalfWidth(), 3)).append(' ').append(unit);
        if (check.isPrecisionMet()) {
            text.append(", within +/- ").append(epsilon).append(", so your R = ").append(check.getReplications())
                    .append(" is enough.");
        } else {
            text.append(", wider than +/- ").append(epsilon).append(". Over ").append(check.getReplications())
                    .append(' ').append(runs).append(" S = ").append(Formatting.fixed(check.getStandardDeviation(), 3))
                    .append(' ').append(unit).append(", and with that S the formula gives R = ")
                    .append(check.getReplicationsNeeded()).append(": set Replications (R) to at least ")
                    .append(check.getReplicationsNeeded()).append('.');
        }
        return text.toString();
    }

    /**
     * Shows a status message with a coloured light, wrapping long text.
     *
     * @param message the text to show
     * @param color   the colour of the light and the text
     */
    private void showStatus(String message, Color color) {
        statusLight.setIcon(Theme.dot(color));
        statusText.setForeground(color);
        statusText.setText(message.replace("ft3", "ft\u00b3"));
    }
}
