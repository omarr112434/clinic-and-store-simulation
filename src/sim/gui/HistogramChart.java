package sim.gui;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;
import java.util.ArrayList;
import java.util.List;

import sim.core.Formatting;

/**
 * A histogram: sorts values into equal-width bins with round edges and
 * draws a bar per bin, as tall as the number of values in it. It can show
 * one series (counts) or several series side by side in each bin (shares,
 * so groups of different size can be compared), and it can mark one value
 * (for example the mean) with a vertical line.
 */
final class HistogramChart extends Chart {

    private static final int BAR_GAP = 2;

    private final double[] edges;
    private final String[] names;
    private final Color[] colors;
    private final int[][] counts;
    private final int[] totals;
    private final boolean asShares;
    private final String unit;
    private final String countName;
    private double markerValue = Double.NaN;
    private String markerLabel = "";

    /**
     * Creates a histogram of one list of values, counting the values in each bin.
     *
     * @param title      the chart's heading
     * @param subtitle   one line saying what is plotted
     * @param values     the values to sort into bins
     * @param targetBins roughly how many bins are wanted
     * @param unit       the unit of the values, e.g. "LE"
     * @param countName  what is being counted, e.g. "days"
     */
    HistogramChart(String title, String subtitle, double[] values, int targetBins, String unit, String countName) {
        this(title, subtitle, new String[] {""}, new Color[] {SERIES_BLUE}, new double[][] {values},
                targetBins, unit, countName, false);
    }

    /**
     * Creates a histogram of several lists of values that share the same bins.
     *
     * @param title      the chart's heading
     * @param subtitle   one line saying what is plotted
     * @param names      the name of each list, for the legend
     * @param colors     the colour of each list
     * @param values     the lists of values
     * @param targetBins roughly how many bins are wanted
     * @param unit       the unit of the values, e.g. "min"
     * @param countName  what is being counted, e.g. "patients"
     * @param asShares   true to show each bin as a percentage of its list, false to show counts
     */
    HistogramChart(String title, String subtitle, String[] names, Color[] colors, double[][] values,
            int targetBins, String unit, String countName, boolean asShares) {
        super(title, subtitle);
        this.names = names.clone();
        this.colors = colors.clone();
        this.unit = unit;
        this.countName = countName;
        this.asShares = asShares;
        double minimum = Double.POSITIVE_INFINITY;
        double maximum = Double.NEGATIVE_INFINITY;
        for (double[] list : values) {
            for (double value : list) {
                minimum = Math.min(minimum, value);
                maximum = Math.max(maximum, value);
            }
        }
        if (minimum > maximum) {
            minimum = 0;
            maximum = 1;
        }
        this.edges = niceTicks(minimum, maximum, targetBins);
        this.counts = new int[values.length][edges.length - 1];
        this.totals = new int[values.length];
        double width = edges[1] - edges[0];
        for (int s = 0; s < values.length; s++) {
            for (double value : values[s]) {
                int bin = (int) Math.floor((value - edges[0]) / width + 1e-9);
                counts[s][Math.max(0, Math.min(edges.length - 2, bin))]++;
            }
            totals[s] = values[s].length;
        }
    }

    /**
     * Marks one value with a vertical line and a label.
     *
     * @param value the value to mark
     * @param label the text written next to the line, e.g. "mean 660.4"
     */
    void setMarker(double value, String label) {
        this.markerValue = value;
        this.markerLabel = label;
    }

    /**
     * Returns the height a bar is drawn at: its count, or its share of its list in percent.
     *
     * @param series the list's index
     * @param bin    the bin's index
     * @return the bar's value
     */
    private double barValue(int series, int bin) {
        if (!asShares) {
            return counts[series][bin];
        }
        return totals[series] == 0 ? 0 : 100.0 * counts[series][bin] / totals[series];
    }

    /**
     * Returns the range of the y axis: from 0 to the tallest bar.
     *
     * @return {0, tallest bar}
     */
    @Override
    protected double[] valueRange() {
        double tallest = 1;
        for (int s = 0; s < counts.length; s++) {
            for (int b = 0; b < counts[s].length; b++) {
                tallest = Math.max(tallest, barValue(s, b));
            }
        }
        return new double[] {0, tallest};
    }

    /**
     * Returns one legend entry per list when there are two or more.
     *
     * @return the legend entries
     */
    @Override
    protected List<LegendEntry> legend() {
        List<LegendEntry> entries = new ArrayList<>();
        if (names.length >= 2) {
            for (int s = 0; s < names.length; s++) {
                entries.add(new LegendEntry(names[s], colors[s]));
            }
        }
        return entries;
    }

    /**
     * Leaves room right of the plot for half of the last edge's label.
     *
     * @return the width needed in pixels
     */
    @Override
    protected int rightMargin() {
        String last = tickLabel(edges[edges.length - 1], edges[1] - edges[0]);
        return getFontMetrics(TICK_FONT).stringWidth(last) / 2 + 2;
    }

    /**
     * Labels the bin edges along the x axis, skipping some when they would overlap.
     *
     * @param g    the graphics to draw with
     * @param plot the plot area
     */
    @Override
    protected void paintXAxis(Graphics2D g, Plot plot) {
        g.setFont(TICK_FONT);
        FontMetrics metrics = g.getFontMetrics();
        double step = edges[1] - edges[0];
        int widest = 0;
        for (double edge : edges) {
            widest = Math.max(widest, metrics.stringWidth(tickLabel(edge, step)));
        }
        int every = Math.max(1, (int) Math.ceil((widest + 14.0) * (edges.length - 1) / plot.width));
        for (int i = 0; i < edges.length; i += every) {
            int x = (int) Math.round(xPixel(plot, edges[i]));
            g.setColor(AXIS_LINE);
            g.drawLine(x, plot.bottom(), x, plot.bottom() + 4);
            g.setColor(INK_MUTED);
            String label = tickLabel(edges[i], step);
            g.drawString(label, x - metrics.stringWidth(label) / 2, plot.bottom() + 18);
        }
    }

    /**
     * Draws the bars of every bin (side by side when there are several
     * lists, with a small gap between neighbours), then the marker line.
     *
     * @param g    the graphics to draw with
     * @param plot the plot area
     */
    @Override
    protected void paintMarks(Graphics2D g, Plot plot) {
        int seriesCount = counts.length;
        for (int b = 0; b < edges.length - 1; b++) {
            double binLeft = xPixel(plot, edges[b]) + 1;
            double binRight = xPixel(plot, edges[b + 1]) - 1;
            double barWidth = Math.max(1, (binRight - binLeft - (seriesCount - 1) * BAR_GAP) / seriesCount);
            for (int s = 0; s < seriesCount; s++) {
                double left = binLeft + s * (barWidth + BAR_GAP);
                double value = barValue(s, b);
                if (counts[s][b] > 0) {
                    double top = plot.yPixel(value);
                    g.setColor(colors[s]);
                    g.fill(new RoundRectangle2D.Double(left, top, barWidth, plot.bottom() - top + 4, 6, 6));
                }
                addHover(new Rectangle2D.Double(left, plot.y, barWidth + BAR_GAP, plot.height), hoverText(s, b));
            }
        }
        // The bars are drawn 4 pixels too long and then covered below the baseline,
        // so only their top corners look rounded.
        g.setColor(SURFACE);
        g.fill(new Rectangle2D.Double(plot.x, plot.bottom(), plot.width, 5));

        if (!Double.isNaN(markerValue) && markerValue >= edges[0] && markerValue <= edges[edges.length - 1]) {
            int x = (int) Math.round(xPixel(plot, markerValue));
            g.setColor(INK);
            g.setStroke(new BasicStroke(1.5f));
            g.drawLine(x, plot.y - 4, x, plot.bottom());
            g.setFont(TICK_FONT);
            FontMetrics metrics = g.getFontMetrics();
            int labelWidth = metrics.stringWidth(markerLabel);
            int labelX = x + 6 + labelWidth > plot.x + plot.width ? x - 6 - labelWidth : x + 6;
            g.setColor(SURFACE);
            g.fillRect(labelX - 2, plot.y - 8, labelWidth + 4, 14);
            g.setColor(INK);
            g.drawString(markerLabel, labelX, plot.y + 3);
        }
    }

    /**
     * Builds the tooltip of one bar, e.g. "Elderly, 5 to under 10 min: 312 patients (21.4%)".
     *
     * @param series the list's index
     * @param bin    the bin's index
     * @return the tooltip text
     */
    private String hoverText(int series, int bin) {
        String share = totals[series] == 0 ? "" : " (" + Formatting.percent((double) counts[series][bin] / totals[series], 1) + ")";
        String prefix = names.length >= 2 ? names[series] + ", " : "";
        return prefix + Formatting.grouped(edges[bin], 0) + " to under " + Formatting.grouped(edges[bin + 1], 0) + " " + unit
                + ":  " + Formatting.grouped(counts[series][bin], 0) + " " + countName + share;
    }

    /**
     * Converts a value to its horizontal pixel position.
     *
     * @param plot  the plot area
     * @param value a value on the x axis
     * @return the pixel column
     */
    private double xPixel(Plot plot, double value) {
        return plot.x + (value - edges[0]) / (edges[edges.length - 1] - edges[0]) * plot.width;
    }
}
