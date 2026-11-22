package sim.gui;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.util.ArrayList;
import java.util.List;

import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.ListSelectionModel;
import javax.swing.ScrollPaneConstants;
import javax.swing.table.AbstractTableModel;
import javax.swing.table.DefaultTableCellRenderer;

import sim.core.DiscreteDistribution;
import sim.core.Formatting;

/**
 * An editable probability table: the user types values and probabilities,
 * and the editor fills in the cumulative probabilities and random-digit
 * ranges (the hand-simulation table) and shows the theoretical mean. It
 * flags a table whose probabilities don't add up to 1.
 */
final class DistributionEditor extends JPanel {

    private static final int ROW_HEIGHT = 22;

    private final String title;
    private final String unit;
    private final RowsModel model;
    private final JTable table;
    private final JScrollPane scroll;
    private final JLabel summary = new JLabel();
    private DiscreteDistribution current;

    /**
     * Creates an editor filled with a starting distribution.
     *
     * @param title       the table's name, e.g. "Table 1: time between arrivals"
     * @param valueHeader the heading of the value column, e.g. "Minutes"
     * @param unit        the unit shown after the mean, e.g. "min"
     * @param initial     the distribution to show first
     */
    DistributionEditor(String title, String valueHeader, String unit, DiscreteDistribution initial) {
        super(new BorderLayout(0, 4));
        setOpaque(false);
        this.title = title;
        this.unit = unit;
        this.model = new RowsModel(valueHeader);
        this.table = new JTable(model);
        table.setRowHeight(ROW_HEIGHT);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.getTableHeader().setReorderingAllowed(false);
        table.putClientProperty("terminateEditOnFocusLost", Boolean.TRUE);
        CellRenderer renderer = new CellRenderer();
        for (int column = 0; column < model.getColumnCount(); column++) {
            table.getColumnModel().getColumn(column).setCellRenderer(renderer);
        }
        scroll = new JScrollPane(table, ScrollPaneConstants.VERTICAL_SCROLLBAR_NEVER,
                ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);

        JLabel heading = new JLabel(title);
        heading.setFont(Theme.BOLD_FONT);
        JButton addRow = new JButton("Add row");
        addRow.setToolTipText("Add a row with probability 0");
        addRow.addActionListener(e -> addRow());
        JButton removeRow = new JButton("Remove row");
        removeRow.setToolTipText("Remove the selected row, or the last row if none is selected");
        removeRow.addActionListener(e -> removeRow());
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 4, 0));
        buttons.setOpaque(false);
        buttons.add(addRow);
        buttons.add(removeRow);
        JPanel top = new JPanel(new BorderLayout());
        top.setOpaque(false);
        top.add(heading, BorderLayout.WEST);
        top.add(buttons, BorderLayout.EAST);

        summary.setFont(Theme.SMALL_FONT);
        add(top, BorderLayout.NORTH);
        add(scroll, BorderLayout.CENTER);
        add(summary, BorderLayout.SOUTH);

        model.addTableModelListener(e -> refresh());
        setDistribution(initial);
    }

    /**
     * Returns the distribution typed in the table.
     *
     * @return the distribution
     * @throws IllegalArgumentException if the table is not a valid distribution
     */
    DiscreteDistribution getDistribution() {
        if (table.isEditing()) {
            table.getCellEditor().stopCellEditing();
        }
        return build();
    }

    /**
     * Replaces the table's rows with a distribution (used by "Reset to spec values").
     *
     * @param distribution the distribution to show
     */
    void setDistribution(DiscreteDistribution distribution) {
        if (table.isEditing()) {
            table.getCellEditor().cancelCellEditing();
        }
        model.setRows(distribution.getValues(), distribution.getProbabilities());
        fitHeightToRows();
    }

    /**
     * Builds a distribution from the rows in the table.
     *
     * @return the distribution
     * @throws IllegalArgumentException if the table is not valid
     */
    private DiscreteDistribution build() {
        int n = model.rows.size();
        double[] values = new double[n];
        double[] probabilities = new double[n];
        for (int i = 0; i < n; i++) {
            values[i] = model.rows.get(i)[0];
            probabilities[i] = model.rows.get(i)[1];
        }
        return new DiscreteDistribution(title, values, probabilities);
    }

    /**
     * Re-checks the table after every change, then shows either the mean or what is wrong.
     */
    private void refresh() {
        try {
            current = build();
            summary.setIcon(Theme.dot(Theme.OK));
            summary.setForeground(Theme.MUTED_TEXT);
            summary.setText(" Mean E[X] = " + Formatting.number(current.theoreticalMean()) + " " + unit
                    + " | probabilities add up to 1");
        } catch (IllegalArgumentException e) {
            current = null;
            String message = e.getMessage();
            if (message.startsWith(title + ": ")) {
                message = message.substring(title.length() + 2);
            }
            summary.setIcon(Theme.dot(Theme.ERROR));
            summary.setForeground(Theme.ERROR);
            summary.setText(" " + Character.toUpperCase(message.charAt(0)) + message.substring(1));
        }
        table.repaint();
    }

    /**
     * Adds a row with probability 0 under the last row, then selects it.
     */
    private void addRow() {
        double lastValue = model.rows.isEmpty() ? 0 : model.rows.get(model.rows.size() - 1)[0];
        model.rows.add(new double[] {lastValue + 1, 0});
        model.fireTableDataChanged();
        fitHeightToRows();
        table.setRowSelectionInterval(model.rows.size() - 1, model.rows.size() - 1);
    }

    /**
     * Removes the selected row, or the last row if none is selected. The table keeps at least one row.
     */
    private void removeRow() {
        if (model.rows.size() <= 1) {
            return;
        }
        if (table.isEditing()) {
            table.getCellEditor().cancelCellEditing();
        }
        int selected = table.getSelectedRow();
        model.rows.remove(selected >= 0 ? selected : model.rows.size() - 1);
        model.fireTableDataChanged();
        fitHeightToRows();
    }

    /**
     * Sizes the table so all rows show without a scroll bar.
     */
    private void fitHeightToRows() {
        table.setPreferredScrollableViewportSize(new Dimension(300, model.rows.size() * ROW_HEIGHT));
        revalidate();
        repaint();
    }

    /**
     * The rows behind the table. Values and probabilities are typed in;
     * the cumulative and random-digit columns are worked out from them.
     */
    private final class RowsModel extends AbstractTableModel {

        private final String valueHeader;
        private final List<double[]> rows = new ArrayList<>();

        /**
         * Creates an empty model.
         *
         * @param valueHeader the heading of the value column
         */
        RowsModel(String valueHeader) {
            this.valueHeader = valueHeader;
        }

        /**
         * Replaces every row.
         *
         * @param values        the value column
         * @param probabilities the probability column
         */
        void setRows(double[] values, double[] probabilities) {
            rows.clear();
            for (int i = 0; i < values.length; i++) {
                rows.add(new double[] {values[i], probabilities[i]});
            }
            fireTableDataChanged();
        }

        /**
         * Returns the number of rows.
         *
         * @return the row count
         */
        @Override
        public int getRowCount() {
            return rows.size();
        }

        /**
         * Returns the number of columns: value, probability, cumulative, random digits.
         *
         * @return 4
         */
        @Override
        public int getColumnCount() {
            return 4;
        }

        /**
         * Returns a column's heading.
         *
         * @param column the column index
         * @return the heading text
         */
        @Override
        public String getColumnName(int column) {
            switch (column) {
                case 0:
                    return valueHeader;
                case 1:
                    return "Probability";
                case 2:
                    return "Cumulative";
                default:
                    return "Random digits";
            }
        }

        /**
         * Returns the type of a column, so Swing uses a number editor for the typed columns.
         *
         * @param column the column index
         * @return Double for the number columns, String for the digit ranges
         */
        @Override
        public Class<?> getColumnClass(int column) {
            return column == 3 ? String.class : Double.class;
        }

        /**
         * Only values and probabilities can be typed; the other columns are calculated.
         *
         * @param row    the row index
         * @param column the column index
         * @return true for the value and probability columns
         */
        @Override
        public boolean isCellEditable(int row, int column) {
            return column < 2;
        }

        /**
         * Returns what a cell shows.
         *
         * @param row    the row index
         * @param column the column index
         * @return the value, probability, running total or digit range
         */
        @Override
        public Object getValueAt(int row, int column) {
            if (column < 2) {
                return rows.get(row)[column];
            }
            if (column == 2) {
                double total = 0;
                for (int i = 0; i <= row; i++) {
                    total += rows.get(i)[1];
                }
                return Math.round(total * 1e10) / 1e10;
            }
            return current == null ? "-" : current.digitRange(row);
        }

        /**
         * Stores a typed value or probability, then updates the calculated columns.
         *
         * @param value  the typed number
         * @param row    the row index
         * @param column the column index
         */
        @Override
        public void setValueAt(Object value, int row, int column) {
            if (!(value instanceof Number)) {
                return;
            }
            rows.get(row)[column] = ((Number) value).doubleValue();
            fireTableRowsUpdated(0, rows.size() - 1);
        }
    }

    /**
     * Draws the cells: numbers without trailing zeros, probabilities with two
     * decimals, and calculated columns greyed out so it's clear they can't be typed in.
     */
    private final class CellRenderer extends DefaultTableCellRenderer {

        /**
         * Prepares one cell for drawing.
         *
         * @param table      the table
         * @param value      the cell's value
         * @param isSelected whether the row is selected
         * @param hasFocus   whether the cell has keyboard focus
         * @param row        the row index
         * @param column     the column index
         * @return this renderer, set up for the cell
         */
        @Override
        public Component getTableCellRendererComponent(JTable table, Object value, boolean isSelected,
                boolean hasFocus, int row, int column) {
            String text;
            if (value instanceof Double) {
                double number = (Double) value;
                text = column == 0 ? Formatting.number(number) : Formatting.probability(number);
            } else {
                text = String.valueOf(value);
            }
            super.getTableCellRendererComponent(table, text, isSelected, hasFocus, row, column);
            setHorizontalAlignment(CENTER);
            if (!isSelected) {
                setBackground(column >= 2 ? Theme.READ_ONLY_CELL : Theme.CARD_BACKGROUND);
                setForeground(column >= 2 ? Theme.MUTED_TEXT : Theme.TEXT);
            }
            return this;
        }
    }
}
