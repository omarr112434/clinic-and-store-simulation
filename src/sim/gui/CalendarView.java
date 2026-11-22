package sim.gui;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableColumn;

/**
 * The Calendar table tab of a model: the first rows of one run, laid out
 * like a hand simulation table with the random digits that were used.
 *
 * Replay mode: type the random digits of a hand table into the boxes
 * and the run uses exactly those digits (then seeded numbers once they run
 * out), so the program's rows can be checked against the hand table.
 */
final class CalendarView extends JPanel {

    private final String exportName;
    private final JSpinner rowLimit;
    private final JTextField[] replayFields;
    private final String[] replayLabels;
    private final DefaultTableModel tableModel = new DefaultTableModel() {
        /**
         * The table can be read and copied but not typed over.
         *
         * @param row    the row index
         * @param column the column index
         * @return false for every cell
         */
        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }
    };
    private final JTable table = new JTable(tableModel);
    private final JLabel caption = new JLabel(" ");
    private String[] currentColumns = new String[0];
    private String[][] currentRows = new String[0][];

    /**
     * Creates the view.
     *
     * @param rowName      what one row is, e.g. "Days" or "Patients"
     * @param defaultRows  how many rows to show at first (15 days or 20 patients)
     * @param replayLabels one label per random input whose digits can be replayed
     * @param exportName   the file name offered when the table is exported
     * @param onUpdate     what to do when the user asks for the table to be rebuilt
     */
    CalendarView(String rowName, int defaultRows, String[] replayLabels, String exportName, Runnable onUpdate) {
        super(new BorderLayout(0, 8));
        this.exportName = exportName;
        this.replayLabels = replayLabels.clone();
        setBackground(Theme.CARD_BACKGROUND);
        setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));

        rowLimit = InputForm.integerSpinner(defaultRows, 1, 2000, 5);
        replayFields = new JTextField[replayLabels.length];

        JPanel replay = new JPanel(new GridBagLayout());
        replay.setOpaque(false);
        GridBagConstraints c = new GridBagConstraints();
        c.insets = new Insets(2, 0, 2, 8);
        c.anchor = GridBagConstraints.WEST;
        JLabel replayHeading = new JLabel("Replay mode: random digits from a hand table (optional, e.g. 53 14 35)");
        replayHeading.setFont(Theme.BOLD_FONT);
        c.gridx = 0;
        c.gridy = 0;
        c.gridwidth = 2;
        replay.add(replayHeading, c);
        c.gridwidth = 1;
        for (int i = 0; i < replayLabels.length; i++) {
            c.gridy = i + 1;
            c.gridx = 0;
            c.weightx = 0;
            c.fill = GridBagConstraints.NONE;
            replay.add(new JLabel(replayLabels[i]), c);
            replayFields[i] = new JTextField();
            replayFields[i].setToolTipText("Leave empty to use the seeded random numbers of run 1");
            c.gridx = 1;
            c.weightx = 1;
            c.fill = GridBagConstraints.HORIZONTAL;
            replay.add(replayFields[i], c);
        }

        JButton update = new JButton("Update table");
        update.addActionListener(e -> onUpdate.run());
        JButton export = new JButton("Export table (CSV)");
        export.addActionListener(e -> exportTable(this));
        JPanel controls = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        controls.setOpaque(false);
        controls.add(new JLabel(rowName + " shown  "));
        controls.add(rowLimit);
        controls.add(javax.swing.Box.createHorizontalStrut(12));
        controls.add(update);
        controls.add(javax.swing.Box.createHorizontalStrut(6));
        controls.add(export);

        JPanel top = new JPanel(new BorderLayout(0, 8));
        top.setOpaque(false);
        top.add(replay, BorderLayout.NORTH);
        top.add(controls, BorderLayout.SOUTH);

        table.setRowHeight(22);
        table.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);
        table.getTableHeader().setReorderingAllowed(false);
        table.setFillsViewportHeight(true);
        JScrollPane scroll = new JScrollPane(table);
        scroll.setBorder(BorderFactory.createLineBorder(Theme.BORDER));

        caption.setFont(Theme.SMALL_FONT);
        caption.setForeground(Theme.MUTED_TEXT);
        caption.setText("Press Run to fill this table.");

        add(top, BorderLayout.NORTH);
        add(scroll, BorderLayout.CENTER);
        add(caption, BorderLayout.SOUTH);
    }

    /**
     * Returns how many rows the user wants to see.
     *
     * @return the row limit
     */
    int getRowLimit() {
        return InputForm.read(rowLimit, "Rows shown").intValue();
    }

    /**
     * Returns the digits typed for one random input.
     *
     * @param index the input's position in the list given to the constructor
     * @return the typed text, trimmed (empty if nothing was typed)
     */
    String getReplayText(int index) {
        return replayFields[index].getText().trim();
    }

    /**
     * Returns the label of one random input (for error messages).
     *
     * @param index the input's position
     * @return its label
     */
    String getReplayLabel(int index) {
        return replayLabels[index];
    }

    /**
     * Checks if any replay digits were typed.
     *
     * @return true if at least one box is not empty
     */
    boolean hasReplayDigits() {
        for (JTextField field : replayFields) {
            if (!field.getText().trim().isEmpty()) {
                return true;
            }
        }
        return false;
    }

    /**
     * Shows a calendar table.
     *
     * @param columns     the column headings
     * @param rows        the rows
     * @param captionText one line under the table saying which run it is
     */
    void showTable(String[] columns, String[][] rows, String captionText) {
        currentColumns = columns.clone();
        currentRows = rows;
        tableModel.setDataVector(rows, columns);
        DefaultTableCellRenderer centered = new DefaultTableCellRenderer();
        centered.setHorizontalAlignment(DefaultTableCellRenderer.CENTER);
        java.awt.FontMetrics headerMetrics = table.getFontMetrics(table.getTableHeader().getFont());
        java.awt.FontMetrics cellMetrics = table.getFontMetrics(table.getFont());
        for (int i = 0; i < columns.length; i++) {
            TableColumn column = table.getColumnModel().getColumn(i);
            column.setCellRenderer(centered);
            int widest = headerMetrics.stringWidth(columns[i]);
            for (String[] row : rows) {
                widest = Math.max(widest, cellMetrics.stringWidth(row[i]));
            }
            column.setPreferredWidth(Math.max(56, widest + 22));
        }
        caption.setText(captionText);
    }

    /**
     * Returns the rows currently shown (used by tests).
     *
     * @return the table's rows
     */
    String[][] getRows() {
        return currentRows;
    }

    /**
     * Saves the table as a CSV file, if there is anything to save.
     *
     * @param parent the component the dialogs belong to
     */
    private void exportTable(Component parent) {
        if (currentRows.length > 0) {
            CsvExport.save(parent, exportName, currentColumns, currentRows);
        }
    }
}
