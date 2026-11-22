package sim.gui;

import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.text.ParseException;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JFormattedTextField;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JSpinner;
import javax.swing.SpinnerNumberModel;
import javax.swing.text.DefaultFormatter;

/**
 * A form that stacks labelled inputs in rows, grouped under section titles.
 * Every input panel in the program is laid out with it, so they all look the
 * same. It also makes the number spinners and reads them safely.
 */
final class InputForm extends JPanel {

    private int row;

    /**
     * Creates an empty form.
     */
    InputForm() {
        super(new GridBagLayout());
        setOpaque(false);
    }

    /**
     * Adds a section title with a thin line under it.
     *
     * @param title the section's name, e.g. "Arrivals"
     */
    void addSection(String title) {
        JLabel label = new JLabel(title);
        label.setFont(Theme.BOLD_FONT);
        label.setForeground(Theme.ACCENT);
        label.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, Theme.BORDER),
                BorderFactory.createEmptyBorder(0, 0, 3, 0)));
        GridBagConstraints c = constraints(0, 2);
        c.insets = new Insets(row == 0 ? 0 : 16, 0, 6, 0);
        add(label, c);
        row++;
    }

    /**
     * Adds a row with a label on the left and an input on the right.
     *
     * @param labelText what the input is
     * @param input     the input component (usually a spinner)
     * @param tooltip   a longer explanation shown on hover, or null
     */
    void addRow(String labelText, JComponent input, String tooltip) {
        JLabel label = new JLabel(labelText);
        label.setLabelFor(input);
        if (tooltip != null) {
            label.setToolTipText(tooltip);
            input.setToolTipText(tooltip);
        }
        GridBagConstraints left = constraints(0, 1);
        left.insets = new Insets(3, 0, 3, 10);
        add(label, left);
        GridBagConstraints right = constraints(1, 1);
        right.weightx = 0;
        right.fill = GridBagConstraints.NONE;
        right.anchor = GridBagConstraints.EAST;
        right.insets = new Insets(3, 0, 3, 0);
        add(input, right);
        row++;
    }

    /**
     * Adds a label on one line and a wide input under it (for drop-down lists with long text).
     *
     * @param labelText what the input is
     * @param input     the input component
     * @param tooltip   a longer explanation shown on hover, or null
     */
    void addStackedRow(String labelText, JComponent input, String tooltip) {
        JLabel label = new JLabel(labelText);
        label.setLabelFor(input);
        if (tooltip != null) {
            label.setToolTipText(tooltip);
            input.setToolTipText(tooltip);
        }
        GridBagConstraints top = constraints(0, 2);
        top.insets = new Insets(3, 0, 2, 0);
        add(label, top);
        row++;
        addWide(input);
    }

    /**
     * Adds a component that spans both columns (for example a distribution table).
     *
     * @param component the component to add
     */
    void addWide(JComponent component) {
        GridBagConstraints c = constraints(0, 2);
        c.insets = new Insets(3, 0, 6, 0);
        add(component, c);
        row++;
    }

    /**
     * Ends the form: pushes all rows to the top when there is spare height.
     */
    void finish() {
        GridBagConstraints c = constraints(0, 2);
        c.weighty = 1;
        add(Box.createVerticalGlue(), c);
        row++;
    }

    /**
     * Builds layout constraints for the next row.
     *
     * @param column first column of the cell (0 or 1)
     * @param width  how many columns the cell spans
     * @return constraints that fill the cell horizontally
     */
    private GridBagConstraints constraints(int column, int width) {
        GridBagConstraints c = new GridBagConstraints();
        c.gridx = column;
        c.gridy = row;
        c.gridwidth = width;
        c.weightx = 1;
        c.fill = GridBagConstraints.HORIZONTAL;
        c.anchor = GridBagConstraints.WEST;
        return c;
    }

    /**
     * Makes a spinner for whole numbers that refuses values outside its range.
     *
     * @param value   the starting value
     * @param minimum the smallest allowed value
     * @param maximum the largest allowed value
     * @param step    how much the arrows change the value
     * @return the spinner
     */
    static JSpinner integerSpinner(int value, int minimum, int maximum, int step) {
        return prepare(new JSpinner(new SpinnerNumberModel(value, minimum, maximum, step)), 7);
    }

    /**
     * Makes a spinner for decimal numbers that refuses values outside its range.
     *
     * @param value   the starting value
     * @param minimum the smallest allowed value
     * @param maximum the largest allowed value
     * @param step    how much the arrows change the value
     * @param pattern how the number is shown, e.g. "0.00"
     * @return the spinner
     */
    static JSpinner decimalSpinner(double value, double minimum, double maximum, double step, String pattern) {
        JSpinner spinner = new JSpinner(new SpinnerNumberModel(value, minimum, maximum, step));
        spinner.setEditor(new JSpinner.NumberEditor(spinner, pattern));
        return prepare(spinner, 7);
    }

    /**
     * Makes a spinner for the random seed (any whole number).
     *
     * @param value the starting seed
     * @return the spinner
     */
    static JSpinner seedSpinner(long value) {
        JSpinner spinner = new JSpinner(new SpinnerNumberModel(Long.valueOf(value),
                Long.valueOf(Long.MIN_VALUE / 2), Long.valueOf(Long.MAX_VALUE / 2), Long.valueOf(1)));
        spinner.setEditor(new JSpinner.NumberEditor(spinner, "0"));
        return prepare(spinner, 9);
    }

    /**
     * Gives a spinner a fixed width and makes typed values count as soon as they are valid.
     *
     * @param spinner the spinner to prepare
     * @param columns the width of its text box in characters
     * @return the same spinner
     */
    private static JSpinner prepare(JSpinner spinner, int columns) {
        JFormattedTextField field = ((JSpinner.DefaultEditor) spinner.getEditor()).getTextField();
        field.setColumns(columns);
        field.setHorizontalAlignment(JFormattedTextField.RIGHT);
        if (field.getFormatter() instanceof DefaultFormatter) {
            ((DefaultFormatter) field.getFormatter()).setCommitsOnValidEdit(true);
        }
        return spinner;
    }

    /**
     * Puts a button to the right of an input, for a row whose value the
     * button can work out or use (for example "Work out R" next to the
     * precision wanted).
     *
     * @param input  the input
     * @param button the button
     * @return a small panel holding both
     */
    static JComponent withButton(JComponent input, JButton button) {
        JPanel panel = new JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.RIGHT, 0, 0));
        panel.setOpaque(false);
        panel.add(input);
        panel.add(Box.createHorizontalStrut(6));
        panel.add(button);
        return panel;
    }

    /**
     * Reads a spinner's number, first accepting whatever is typed in it.
     *
     * @param spinner the spinner to read
     * @param name    the input's name for the error message
     * @return the number in the spinner
     * @throws IllegalArgumentException if the typed text is not a valid number in range
     */
    static Number read(JSpinner spinner, String name) {
        try {
            spinner.commitEdit();
        } catch (ParseException e) {
            throw new IllegalArgumentException(name + ": \""
                    + ((JSpinner.DefaultEditor) spinner.getEditor()).getTextField().getText()
                    + "\" is not a valid number in the allowed range.");
        }
        return (Number) spinner.getValue();
    }
}
