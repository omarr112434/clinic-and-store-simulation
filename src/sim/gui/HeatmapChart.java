package sim.gui;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;
import java.util.ArrayList;
import java.util.List;

/**
 * A heatmap: a grid of cells, one per (column, row) pair, each coloured by
 * its value. Used for the store's mA and mB search, where the columns are
 * the levels of A and the rows the levels of B.
 *
 * The colours are the steps of one blue ramp, light for low values and
 * dark for high ones, split into a few bins named in the legend (a
 * sequential scale: one hue, light to dark). Empty cells (NaN) are left
 * blank. Up to two cells can be marked, for example the best one and the
 * one the spec uses.
 */
final class HeatmapChart extends Chart {

    private static final long serialVersionUID = 1L;

    /** The blue ramp from light to dark (steps 250 to 650 of the palette). */
    static final Color[] BLUES = {
        new Color(0x86B6EF), new Color(0x5598E7), new Color(0x2A78D6), new Color(0x1C5CAB), new Color(0x104281)
    };

    private final String[] columns;
    private final String[] rows;
    private final double[][] values;
    private final String[][] tooltips;
    private final double[] thresholds;
    private final Color[] colors;
    private final String[] binNames;
    private final List<int[]> marks = new ArrayList<>();
    private final List<String> markLabels = new ArrayList<>();

    /**
     * Creates a heatmap.
     *
     * @param title      the chart's heading
     * @param subtitle   one line saying what is plotted
     * @param columns    the column names, left to right
     * @param rows       the row names, bottom to top
     * @param values     values[row][column]; NaN leaves a cell blank
     * @param tooltips   tooltips[row][column], the text shown when the mouse is over a cell
     * @param thresholds the bin edges, increasing: a value below thresholds[0] is in bin 0
     * @param colors     one colour per bin (thresholds.length + 1), light to dark
     * @param binNames   one legend name per bin, in the same order
     */
    HeatmapChart(String title, String subtitle, String[] columns, String[] rows, double[][] values,
            String[][] tooltips, double[] thresholds, Color[] colors, String[] binNames) {
        super(title, subtitle);
        if (colors.length != thresholds.length + 1 || binNames.length != colors.length) {
            throw new IllegalArgumentException("A heatmap needs one colour and one name per bin.");
        }
        this.columns = columns.clone();
        this.rows = rows.clone();
        this.values = values;
        this.tooltips = tooltips;
        this.thresholds = thresholds.clone();
        this.colors = colors.clone();
        this.binNames = binNames.clone();
    }

    /**
     * Outlines one cell and writes a short label next to it.
     *
     * @param column the cell's column
     * @param row    the cell's row
     * @param label  the label, e.g. "best"
     */
    void markCell(int column, int row, String label) {
        marks.add(new int[] {column, row});
        markLabels.add(label);
    }

    /**
     * Finds the bin of a value.
     *
     * @param value the value
     * @return the bin index, 0 for the lowest bin
     */
    int binOf(double value) {
        int bin = 0;
        while (bin < thresholds.length && value >= thresholds[bin]) {
            bin++;
        }
        return bin;
    }

    /**
     * Returns the row names, so the y axis is drawn as named rows.
     *
     * @return the row names, bottom row first
     */
    @Override
    protected String[] yCategories() {
        return rows;
    }

    /**
     * Returns the range of the row axis: row i spans i to i + 1.
     *
     * @return {0, number of rows}
     */
    @Override
    protected double[] valueRange() {
        return new double[] {0, rows.length};
    }

    /**
     * Returns one legend entry per bin, darkest (highest values) first.
     *
     * @return the legend entries
     */
    @Override
    protected List<LegendEntry> legend() {
        List<LegendEntry> entries = new ArrayList<>();
        for (int bin = colors.length - 1; bin >= 0; bin--) {
            entries.add(new LegendEntry(binNames[bin], colors[bin]));
        }
        return entries;
    }

    /**
     * Returns the left edge of a column in pixels.
     *
     * @param plot   the plot area
     * @param column the column index (may equal the number of columns for the right edge)
     * @return the pixel column
     */
    private double columnX(Plot plot, int column) {
        return plot.x + (double) plot.width * column / columns.length;
    }

    /**
     * Writes the column names under the grid, skipping some when they would crowd.
     *
     * @param g    the graphics to draw with
     * @param plot the plot area
     */
    @Override
    protected void paintXAxis(Graphics2D g, Plot plot) {
        g.setFont(TICK_FONT);
        FontMetrics metrics = g.getFontMetrics();
        int widest = 0;
        for (String column : columns) {
            widest = Math.max(widest, metrics.stringWidth(column));
        }
        double cellWidth = (double) plot.width / columns.length;
        int every = Math.max(1, (int) Math.ceil((widest + 8) / cellWidth));
        g.setColor(INK_MUTED);
        for (int c = 0; c < columns.length; c += every) {
            double center = columnX(plot, c) + cellWidth / 2;
            g.drawString(columns[c], (int) Math.round(center - metrics.stringWidth(columns[c]) / 2.0), plot.bottom() + 16);
        }
    }

    /**
     * Draws the cells, then the outlines and labels of the marked cells.
     *
     * @param g    the graphics to draw with
     * @param plot the plot area
     */
    @Override
    protected void paintMarks(Graphics2D g, Plot plot) {
        double cellWidth = (double) plot.width / columns.length;
        double cellHeight = (double) plot.height / rows.length;
        double gap = cellWidth > 6 && cellHeight > 6 ? 1 : 0;
        for (int r = 0; r < rows.length; r++) {
            for (int c = 0; c < columns.length; c++) {
                double value = values[r][c];
                if (Double.isNaN(value)) {
                    continue;
                }
                double x = columnX(plot, c);
                double y = plot.yPixel(r + 1);
                g.setColor(colors[binOf(value)]);
                g.fill(new Rectangle2D.Double(x + gap, y + gap, cellWidth - 2 * gap, cellHeight - 2 * gap));
                addHover(new Rectangle2D.Double(x, y, cellWidth, cellHeight), tooltips[r][c]);
            }
        }
        g.setFont(LABEL_FONT);
        FontMetrics metrics = g.getFontMetrics();
        for (int i = 0; i < marks.size(); i++) {
            int c = marks.get(i)[0];
            int r = marks.get(i)[1];
            double x = columnX(plot, c);
            double y = plot.yPixel(r + 1);
            g.setStroke(new BasicStroke(3f));
            g.setColor(SURFACE);
            g.draw(new RoundRectangle2D.Double(x - 1, y - 1, cellWidth + 2, cellHeight + 2, 4, 4));
            g.setStroke(new BasicStroke(2f));
            g.setColor(INK);
            g.draw(new RoundRectangle2D.Double(x - 1, y - 1, cellWidth + 2, cellHeight + 2, 4, 4));
            String label = markLabels.get(i);
            int labelWidth = metrics.stringWidth(label);
            int textX = (int) Math.round(x + cellWidth + 6);
            if (textX + labelWidth > plot.x + plot.width) {
                textX = (int) Math.round(x - 6 - labelWidth);
            }
            int textY = (int) Math.round(y + cellHeight / 2 + 4);
            g.setColor(SURFACE);
            g.fillRoundRect(textX - 3, textY - 12, labelWidth + 6, 16, 4, 4);
            g.setColor(INK);
            g.drawString(label, textX, textY);
        }
    }
}
