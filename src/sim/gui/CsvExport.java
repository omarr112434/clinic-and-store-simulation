package sim.gui;

import java.awt.Component;
import java.io.File;
import java.io.IOException;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;

import javax.swing.JFileChooser;
import javax.swing.JOptionPane;
import javax.swing.filechooser.FileNameExtensionFilter;

/**
 * Saves a table as a CSV file that Excel can open, after asking the user
 * where to put it.
 */
final class CsvExport {

    /**
     * Not used: this class only holds static methods.
     */
    private CsvExport() {
    }

    /**
     * Asks for a file name and writes the table there.
     *
     * @param parent        the component the dialogs belong to
     * @param suggestedName the file name offered at first, e.g. "store-calendar.csv"
     * @param columns       the column headings
     * @param rows          the table's rows
     */
    static void save(Component parent, String suggestedName, String[] columns, String[][] rows) {
        JFileChooser chooser = FileDialogs.chooser("Save as CSV");
        chooser.setFileFilter(new FileNameExtensionFilter("CSV files (*.csv)", "csv"));
        chooser.setSelectedFile(new File(suggestedName));
        if (chooser.showSaveDialog(parent) != JFileChooser.APPROVE_OPTION) {
            return;
        }
        File file = chooser.getSelectedFile();
        if (!file.getName().toLowerCase().endsWith(".csv")) {
            file = new File(file.getParentFile(), file.getName() + ".csv");
        }
        try {
            write(file, columns, rows);
            JOptionPane.showMessageDialog(parent, "Saved " + file.getAbsolutePath(), "Saved",
                    JOptionPane.INFORMATION_MESSAGE);
        } catch (IOException e) {
            JOptionPane.showMessageDialog(parent, "The file could not be saved: " + e.getMessage(),
                    "Not saved", JOptionPane.ERROR_MESSAGE);
        }
    }

    /**
     * Writes a table to a CSV file in UTF-8.
     *
     * @param file    the file to write
     * @param columns the column headings
     * @param rows    the table's rows
     * @throws IOException if the file can't be written
     */
    static void write(File file, String[] columns, String[][] rows) throws IOException {
        try (PrintWriter writer = new PrintWriter(file, StandardCharsets.UTF_8)) {
            writer.println(line(columns));
            for (String[] row : rows) {
                writer.println(line(row));
            }
        }
    }

    /**
     * Joins the cells of one row with commas, quoting any cell that contains a comma, a quote or a line break.
     *
     * @param cells the row's cells
     * @return the CSV line
     */
    private static String line(String[] cells) {
        StringBuilder text = new StringBuilder();
        for (int i = 0; i < cells.length; i++) {
            if (i > 0) {
                text.append(',');
            }
            String cell = cells[i] == null ? "" : cells[i];
            if (cell.contains(",") || cell.contains("\"") || cell.contains("\n")) {
                cell = "\"" + cell.replace("\"", "\"\"") + "\"";
            }
            text.append(cell);
        }
        return text.toString();
    }
}
