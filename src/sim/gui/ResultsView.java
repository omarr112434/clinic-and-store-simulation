package sim.gui;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.FlowLayout;
import java.util.List;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;

/**
 * The Results tab of a model: the answers to the questions in plain
 * sentences at the top, and under them a table with every measure, its
 * 95% confidence interval and the theoretical value it is compared with.
 */
final class ResultsView extends JPanel {

    /** Footnote for intervals whose low end is shown as 0* (see ResultRow.intervalText). */
    static final String CUT_AT_ZERO_NOTE = "In the table, 0* means the 95% interval would start below 0; the measure"
            + " can't be negative (it counts a rare event, such as a patient leaving), so it is shown from 0.";

    private static final String[] COLUMNS = {
        "Question", "Measure", "Value (mean)", "95% confidence interval", "Std dev", "Theory / limit", "Verdict"
    };
    private static final int[] COLUMN_WIDTHS = {86, 262, 100, 176, 74, 150, 92};

    private final String exportName;
    private final String[] columns;
    private final JTextArea summary = new JTextArea();
    private final DefaultTableModel tableModel;
    private final JTable table;
    private String[][] currentRows = new String[0][];

    /**
     * Creates the view with a hint shown until the first run, and the
     * standard columns (question, measure, value, interval, standard
     * deviation, theory, verdict).
     *
     * @param hint       what will appear here, shown before the first run
     * @param exportName the file name offered when the table is exported, e.g. "store-results.csv"
     */
    ResultsView(String hint, String exportName) {
        this(hint, exportName, COLUMNS, COLUMN_WIDTHS, 2, 5);
    }

    /**
     * Creates the view with its own columns, for the experiment tabs.
     *
     * @param hint             what will appear here, shown before the first run
     * @param exportName       the file name offered when the table is exported
     * @param columns          the column headings
     * @param widths           the preferred width of each column in pixels
     * @param firstRightColumn the first column holding numbers (right-aligned)
     * @param lastRightColumn  the last column holding numbers
     */
    ResultsView(String hint, String exportName, String[] columns, int[] widths, int firstRightColumn,
            int lastRightColumn) {
        super(new BorderLayout(0, 8));
        this.exportName = exportName;
        this.columns = columns.clone();
        this.tableModel = new ReadOnlyTableModel(this.columns);
        this.table = new JTable(tableModel);
        setBackground(Theme.CARD_BACKGROUND);
        setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));

        summary.setEditable(false);
        summary.setLineWrap(true);
        summary.setWrapStyleWord(true);
        summary.setFont(Theme.BASE_FONT);
        summary.setForeground(Theme.TEXT);
        summary.setBackground(Theme.CARD_BACKGROUND);
        summary.setBorder(BorderFactory.createEmptyBorder(8, 10, 8, 10));
        summary.setText(hint);
        summary.setRows(14);
        JScrollPane summaryScroll = new JScrollPane(summary);
        summaryScroll.setBorder(BorderFactory.createLineBorder(Theme.BORDER));

        JLabel heading = new JLabel("Answers");
        heading.setFont(Theme.BOLD_FONT);
        JPanel top = new JPanel(new BorderLayout(0, 4));
        top.setOpaque(false);
        top.add(heading, BorderLayout.NORTH);
        top.add(summaryScroll, BorderLayout.CENTER);

        table.setRowHeight(22);
        table.getTableHeader().setReorderingAllowed(false);
        table.setFillsViewportHeight(true);
        for (int i = 0; i < widths.length && i < this.columns.length; i++) {
            table.getColumnModel().getColumn(i).setPreferredWidth(widths[i]);
        }
        if (columns != COLUMNS) {
            // Experiment tables are wide: keep every column readable and scroll sideways instead of squeezing.
            table.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);
        }
        DefaultTableCellRenderer rightAligned = new DefaultTableCellRenderer();
        rightAligned.setHorizontalAlignment(DefaultTableCellRenderer.RIGHT);
        for (int column = firstRightColumn; column <= lastRightColumn && column < this.columns.length; column++) {
            table.getColumnModel().getColumn(column).setCellRenderer(rightAligned);
        }
        JScrollPane tableScroll = new JScrollPane(table);
        tableScroll.setBorder(BorderFactory.createLineBorder(Theme.BORDER));

        JLabel tableHeading = new JLabel("All measures");
        tableHeading.setFont(Theme.BOLD_FONT);
        JButton export = new JButton("Export table (CSV)");
        export.addActionListener(e -> exportTable(this));
        JPanel tableTop = new JPanel(new BorderLayout());
        tableTop.setOpaque(false);
        tableTop.add(tableHeading, BorderLayout.WEST);
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        buttons.setOpaque(false);
        buttons.add(export);
        tableTop.add(buttons, BorderLayout.EAST);

        JPanel center = new JPanel(new BorderLayout(0, 4));
        center.setOpaque(false);
        center.add(tableTop, BorderLayout.NORTH);
        center.add(tableScroll, BorderLayout.CENTER);

        add(top, BorderLayout.NORTH);
        add(center, BorderLayout.CENTER);
    }

    /**
     * Shows the results of a run.
     *
     * @param summaryText the answers in plain sentences
     * @param rows        one row per measure
     */
    void showResults(String summaryText, List<ResultRow> rows) {
        String[][] cells = new String[rows.size()][];
        for (int i = 0; i < rows.size(); i++) {
            cells[i] = rows.get(i).cells();
        }
        showTable(summaryText, cells);
    }

    /**
     * Shows answers and a table of any shape (one array of cells per row, in
     * column order). If a cell starts with "0*", a footnote explains it.
     *
     * @param summaryText the answers in plain sentences
     * @param rows        the table's rows
     */
    void showTable(String summaryText, String[][] rows) {
        boolean cutAtZero = false;
        for (String[] row : rows) {
            for (String cell : row) {
                cutAtZero |= cell != null && cell.startsWith("0*");
            }
        }
        summary.setText(cutAtZero ? summaryText + "\n\n* " + CUT_AT_ZERO_NOTE : summaryText);
        summary.setCaretPosition(0);
        tableModel.setRowCount(0);
        currentRows = new String[rows.length][];
        for (int i = 0; i < rows.length; i++) {
            currentRows[i] = rows[i].clone();
            tableModel.addRow(currentRows[i]);
        }
    }

    /**
     * Returns the rows currently in the table (used by tests).
     *
     * @return a copy of the cells, row by row
     */
    String[][] getRows() {
        String[][] copy = new String[currentRows.length][];
        for (int i = 0; i < copy.length; i++) {
            copy[i] = currentRows[i].clone();
        }
        return copy;
    }

    /**
     * Returns the answers text currently shown (used by tests).
     *
     * @return the summary text
     */
    String getSummaryText() {
        return summary.getText();
    }

    /**
     * Saves the table as a CSV file, if there is anything to save.
     *
     * @param parent the component the dialogs belong to
     */
    private void exportTable(Component parent) {
        if (currentRows.length > 0) {
            CsvExport.save(parent, exportName, columns, currentRows);
        }
    }

    /** A table model whose cells can be read and copied but not typed over. */
    private static final class ReadOnlyTableModel extends DefaultTableModel {
        private static final long serialVersionUID = 1L;

        /**
         * Creates an empty model with the given columns.
         *
         * @param columns the column headings
         */
        ReadOnlyTableModel(String[] columns) {
            super(columns, 0);
        }

        /**
         * Results can be read and copied but not typed over.
         *
         * @param row    the row index
         * @param column the column index
         * @return false for every cell
         */
        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }
    }
}
