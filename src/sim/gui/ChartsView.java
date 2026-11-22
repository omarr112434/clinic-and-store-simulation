package sim.gui;

import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.filechooser.FileNameExtensionFilter;

/**
 * The Charts tab of a model: a list to pick a chart from, the chosen chart
 * drawn large, and buttons to save one chart or all of them as PNG
 * pictures for the report.
 */
final class ChartsView extends JPanel {

    private static final int EXPORT_WIDTH = 900;
    private static final int EXPORT_HEIGHT = 520;

    private final String filePrefix;
    private final JComboBox<String> picker = new JComboBox<>();
    private final JPanel chartHolder = new JPanel(new BorderLayout());
    private final List<Chart> charts = new ArrayList<>();
    private boolean refreshing;

    /**
     * Creates the view with a hint shown until the first run.
     *
     * @param hint       what will appear here, shown before the first run
     * @param filePrefix the start of exported file names, e.g. "store"
     */
    ChartsView(String hint, String filePrefix) {
        super(new BorderLayout(0, 8));
        this.filePrefix = filePrefix;
        setBackground(Theme.CARD_BACKGROUND);
        setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));

        JButton saveOne = new JButton("Save chart (PNG)");
        saveOne.addActionListener(e -> saveSelected());
        JButton saveAll = new JButton("Save all charts");
        saveAll.addActionListener(e -> saveAll());
        JPanel controls = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        controls.setOpaque(false);
        controls.add(new JLabel("Chart  "));
        controls.add(picker);
        controls.add(javax.swing.Box.createHorizontalStrut(12));
        controls.add(saveOne);
        controls.add(javax.swing.Box.createHorizontalStrut(6));
        controls.add(saveAll);
        picker.addActionListener(e -> showSelected());

        chartHolder.setBackground(Chart.SURFACE);
        chartHolder.setBorder(BorderFactory.createLineBorder(Theme.BORDER));
        chartHolder.add(new EmptyState("Charts", hint), BorderLayout.CENTER);

        add(controls, BorderLayout.NORTH);
        add(chartHolder, BorderLayout.CENTER);
    }

    /**
     * Replaces the charts with those of a new run, keeping the same chart selected when possible.
     *
     * @param newCharts the charts to offer, in list order
     */
    void showCharts(List<Chart> newCharts) {
        int selected = Math.max(0, picker.getSelectedIndex());
        refreshing = true;
        charts.clear();
        charts.addAll(newCharts);
        picker.removeAllItems();
        for (Chart chart : charts) {
            picker.addItem(chart.getTitle());
        }
        refreshing = false;
        if (!charts.isEmpty()) {
            picker.setSelectedIndex(Math.min(selected, charts.size() - 1));
            showSelected();
        }
    }

    /**
     * Returns the charts currently offered (used by tests).
     *
     * @return the charts
     */
    List<Chart> getCharts() {
        return charts;
    }

    /**
     * Puts the chart chosen in the list on screen.
     */
    private void showSelected() {
        int index = picker.getSelectedIndex();
        if (refreshing || index < 0 || index >= charts.size()) {
            return;
        }
        chartHolder.removeAll();
        chartHolder.add(charts.get(index), BorderLayout.CENTER);
        chartHolder.revalidate();
        chartHolder.repaint();
    }

    /**
     * Saves the chart on screen as a PNG picture, after asking where to put it.
     */
    private void saveSelected() {
        int index = picker.getSelectedIndex();
        if (index < 0 || index >= charts.size()) {
            return;
        }
        JFileChooser chooser = FileDialogs.chooser("Save chart as PNG");
        chooser.setFileFilter(new FileNameExtensionFilter("PNG pictures (*.png)", "png"));
        chooser.setSelectedFile(new File(fileName(index)));
        if (chooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) {
            return;
        }
        File file = chooser.getSelectedFile();
        if (!file.getName().toLowerCase().endsWith(".png")) {
            file = new File(file.getParentFile(), file.getName() + ".png");
        }
        try {
            charts.get(index).saveAsPng(file, EXPORT_WIDTH, EXPORT_HEIGHT);
            JOptionPane.showMessageDialog(this, "Saved " + file.getAbsolutePath(), "Saved", JOptionPane.INFORMATION_MESSAGE);
        } catch (IOException e) {
            JOptionPane.showMessageDialog(this, "The chart could not be saved: " + e.getMessage(),
                    "Not saved", JOptionPane.ERROR_MESSAGE);
        }
    }

    /**
     * Saves every chart as a PNG picture into a folder the user picks.
     */
    private void saveAll() {
        if (charts.isEmpty()) {
            return;
        }
        JFileChooser chooser = FileDialogs.chooser("Choose a folder for the charts");
        chooser.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
        if (chooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) {
            return;
        }
        try {
            saveAllTo(chooser.getSelectedFile());
            JOptionPane.showMessageDialog(this, charts.size() + " charts saved in " + chooser.getSelectedFile().getAbsolutePath(),
                    "Saved", JOptionPane.INFORMATION_MESSAGE);
        } catch (IOException e) {
            JOptionPane.showMessageDialog(this, "The charts could not be saved: " + e.getMessage(),
                    "Not saved", JOptionPane.ERROR_MESSAGE);
        }
    }

    /**
     * Writes every chart as a PNG picture into a folder.
     *
     * @param folder the folder to write into
     * @throws IOException if a file can't be written
     */
    void saveAllTo(File folder) throws IOException {
        for (int i = 0; i < charts.size(); i++) {
            charts.get(i).saveAsPng(new File(folder, fileName(i)), EXPORT_WIDTH, EXPORT_HEIGHT);
        }
    }

    /**
     * Builds the file name of a chart from its position and title, e.g. "store-1-ending-stock-over-time.png".
     *
     * @param index the chart's position in the list
     * @return a file name without spaces or symbols
     */
    private String fileName(int index) {
        String slug = charts.get(index).getTitle().toLowerCase().replaceAll("[^a-z0-9]+", "-").replaceAll("(^-|-$)", "");
        return filePrefix + "-" + (index + 1) + "-" + slug + ".png";
    }
}
