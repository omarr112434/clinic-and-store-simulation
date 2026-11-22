package sim.gui;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;
import java.util.ArrayList;
import java.util.List;

import sim.core.Formatting;

/**
 * A chart over named categories. Each category shows one mark per series:
 * a bar that starts at zero, or (in point mode) a dot. Marks can carry a
 * whisker for a confidence interval, and the chart can show a horizontal
 * reference line.
 */
final class BarChart extends Chart {

    private static final int MAX_BAR_WIDTH = 24;
    private static final int BAR_GAP = 2;
    private static final int MAX_LABELLED_MARKS = 12;

    /** One series: a value per category, with optional interval ends. */
    private static final class Series {
        final String name;
        final Color color;
        final double[] values;
        final double[] low;
        final double[] high;

        /**
         * Creates a series.
         *
         * @param name   the series name
         * @param color  the mark colour
         * @param values one value per category
         * @param low    the lower end of each value's interval, or null
         * @param high   the upper end of each value's interval, or null
         */
        Series(String name, Color color, double[] values, double[] low, double[] high) {
            this.name = name;
            this.color = color;
            this.values = values;
            this.low = low;
            this.high = high;
        }
    }

    private final String[] categories;
    private final List<Series> seriesList = new ArrayList<>();
    private boolean pointMode;
    private int labelDecimals = -1;
    private String labelSuffix = "";
    private double referenceValue = Double.NaN;
    private String referenceLabel = "";

    /**
     * Creates an empty chart.
     *
     * @param title      the chart's heading
     * @param subtitle   one line saying what is plotted
     * @param categories the category names, left to right ("\n" starts a second line)
     */
    BarChart(String title, String subtitle, String[] categories) {
        super(title, subtitle);
        this.categories = categories.clone();
    }

    /**
     * Adds a series without intervals.
     *
     * @param name   the series name
     * @param color  the mark colour
     * @param values one value per category
     */
    void addSeries(String name, Color color, double[] values) {
        seriesList.add(new Series(name, color, values, null, null));
    }

    /**
     * Adds a series with an interval (for example a 95% confidence interval) around each value.
     *
     * @param name   the series name
     * @param color  the mark colour
     * @param values one value per category
     * @param low    the lower end of each interval
     * @param high   the upper end of each interval
     */
    void addSeries(String name, Color color, double[] values, double[] low, double[] high) {
        seriesList.add(new Series(name, color, values, low, high));
    }

    /**
     * Switches to point mode: dots instead of bars, and a y axis that zooms
     * in on the values instead of starting at zero.
     *
     * @param pointMode true for dots
     */
    void setPointMode(boolean pointMode) {
        this.pointMode = pointMode;
    }

    /**
     * Writes each value above its mark (only when the chart has few marks).
     *
     * @param decimals how many decimals to show
     * @param suffix   text after the number, e.g. "%"
     */
    void setValueLabels(int decimals, String suffix) {
        this.labelDecimals = decimals;
        this.labelSuffix = suffix;
    }

    /**
     * Adds a horizontal reference line.
     *
     * @param value the y value of the line
     * @param label the text written on it
     */
    void setReferenceLine(double value, String label) {
        this.referenceValue = value;
        this.referenceLabel = label;
    }

    /**
     * Returns the range of the y axis. Bars always include zero; points get
     * a little room around the values and intervals instead.
     *
     * @return {minimum, maximum}
     */
    @Override
    protected double[] valueRange() {
        double minimum = Double.POSITIVE_INFINITY;
        double maximum = Double.NEGATIVE_INFINITY;
        for (Series series : seriesList) {
            for (int i = 0; i < series.values.length; i++) {
                double[] candidates = {series.values[i],
                    series.low == null ? Double.NaN : series.low[i],
                    series.high == null ? Double.NaN : series.high[i]};
                for (double candidate : candidates) {
                    if (!Double.isNaN(candidate)) {
                        minimum = Math.min(minimum, candidate);
                        maximum = Math.max(maximum, candidate);
                    }
                }
            }
        }
        if (!Double.isNaN(referenceValue)) {
            minimum = Math.min(minimum, referenceValue);
            maximum = Math.max(maximum, referenceValue);
        }
        if (minimum > maximum) {
            return new double[] {0, 1};
        }
        if (!pointMode) {
            return new double[] {Math.min(0, minimum), Math.max(0, maximum) * 1.08};
        }
        double room = Math.max((maximum - minimum) * 0.15, Math.abs(maximum) * 1e-6);
        return new double[] {minimum - room, maximum + room};
    }

    /**
     * Returns one legend entry per series when there are two or more.
     *
     * @return the legend entries
     */
    @Override
    protected List<LegendEntry> legend() {
        List<LegendEntry> entries = new ArrayList<>();
        if (seriesList.size() >= 2) {
            for (Series series : seriesList) {
                entries.add(new LegendEntry(series.name, series.color));
            }
        }
        return entries;
    }

    /**
     * Leaves room under the plot for a second line of category text.
     *
     * @return 15 pixels if any category name has two lines, else 0
     */
    @Override
    protected int xAxisExtraHeight() {
        for (String category : categories) {
            if (category.contains("\n")) {
                return 15;
            }
        }
        return 0;
    }

    /**
     * Writes the category names under their bands.
     *
     * @param g    the graphics to draw with
     * @param plot the plot area
     */
    @Override
    protected void paintXAxis(Graphics2D g, Plot plot) {
        g.setFont(LABEL_FONT);
        g.setColor(INK_SECONDARY);
        FontMetrics metrics = g.getFontMetrics();
        for (int c = 0; c < categories.length; c++) {
            String[] lines = categories[c].split("\n");
            for (int l = 0; l < lines.length; l++) {
                g.drawString(lines[l], (int) Math.round(bandCenter(plot, c) - metrics.stringWidth(lines[l]) / 2.0),
                        plot.bottom() + 18 + l * 15);
            }
        }
    }

    /**
     * Draws the reference line, then every mark with its whisker and label.
     *
     * @param g    the graphics to draw with
     * @param plot the plot area
     */
    @Override
    protected void paintMarks(Graphics2D g, Plot plot) {
        if (!Double.isNaN(referenceValue)) {
            int y = (int) Math.round(plot.yPixel(referenceValue));
            g.setColor(INK_MUTED);
            g.setStroke(new BasicStroke(1f));
            g.drawLine(plot.x, y, plot.x + plot.width, y);
        }
        List<Rectangle2D> markAreas = new ArrayList<>();

        int seriesCount = seriesList.size();
        double band = (double) plot.width / categories.length;
        double barWidth = Math.max(3, Math.min(MAX_BAR_WIDTH, (band * 0.7 - (seriesCount - 1) * BAR_GAP) / seriesCount));
        boolean labelMarks = labelDecimals >= 0 && categories.length * seriesCount <= MAX_LABELLED_MARKS;
        // Marks of one category sit side by side. When values are written above them,
        // they are spaced far enough apart for the labels not to touch.
        double slot = barWidth + BAR_GAP;
        if (labelMarks && seriesCount > 1) {
            double labelSlot = Math.max(slot, widestLabel(g) + 6);
            if ((seriesCount - 1) * labelSlot + barWidth <= band * 0.92) {
                slot = labelSlot;
            } else {
                labelMarks = false;
            }
        }
        double groupWidth = (seriesCount - 1) * slot + barWidth;
        double baseline = plot.yPixel(Math.max(plot.minValue, Math.min(plot.maxValue, 0)));

        for (int c = 0; c < categories.length; c++) {
            for (int s = 0; s < seriesCount; s++) {
                Series series = seriesList.get(s);
                double value = series.values[c];
                if (Double.isNaN(value)) {
                    continue;
                }
                double left = bandCenter(plot, c) - groupWidth / 2 + s * slot;
                double centerX = left + barWidth / 2;
                double valueY = plot.yPixel(value);
                boolean hasInterval = series.low != null && !Double.isNaN(series.low[c]) && !Double.isNaN(series.high[c]);

                if (pointMode) {
                    if (hasInterval) {
                        paintWhisker(g, centerX, plot.yPixel(series.low[c]), plot.yPixel(series.high[c]));
                    }
                    g.setColor(SURFACE);
                    g.fill(new Ellipse2D.Double(centerX - 7, valueY - 7, 14, 14));
                    g.setColor(series.color);
                    g.fill(new Ellipse2D.Double(centerX - 5, valueY - 5, 10, 10));
                } else {
                    g.setColor(series.color);
                    g.fill(barShape(left, valueY, barWidth, baseline));
                    if (hasInterval) {
                        paintWhisker(g, centerX, plot.yPixel(series.low[c]), plot.yPixel(series.high[c]));
                    }
                }

                double topY = hasInterval ? Math.min(valueY, plot.yPixel(series.high[c])) : valueY;
                double bottomY = hasInterval ? Math.max(valueY, plot.yPixel(series.low[c])) : valueY;
                markAreas.add(pointMode
                        ? new Rectangle2D.Double(centerX - 7, topY - 7, 14, bottomY - topY + 14)
                        : new Rectangle2D.Double(left, Math.min(topY, baseline), barWidth,
                                Math.max(bottomY, baseline) - Math.min(topY, baseline) + 1));
                if (labelMarks) {
                    String label = Formatting.grouped(value, labelDecimals) + labelSuffix;
                    g.setFont(TICK_FONT);
                    g.setColor(INK_SECONDARY);
                    FontMetrics metrics = g.getFontMetrics();
                    g.drawString(label, (int) Math.round(centerX - metrics.stringWidth(label) / 2.0),
                            (int) Math.round(topY) - (pointMode ? 11 : 6));
                }
                addHover(new Rectangle2D.Double(left - 4, plot.y, barWidth + 8, plot.height), hoverText(c, series, hasInterval));
            }
        }
        if (!Double.isNaN(referenceValue) && !referenceLabel.isEmpty()) {
            paintReferenceLabel(g, plot, markAreas);
        }
    }

    /**
     * Writes the reference line's label just above the line, at the left or
     * the right end, whichever covers fewer marks, on a small background so
     * it stays readable.
     *
     * @param g         the graphics to draw with
     * @param plot      the plot area
     * @param markAreas the areas the marks cover
     */
    private void paintReferenceLabel(Graphics2D g, Plot plot, List<Rectangle2D> markAreas) {
        g.setFont(TICK_FONT);
        FontMetrics metrics = g.getFontMetrics();
        int width = metrics.stringWidth(referenceLabel);
        int y = (int) Math.round(plot.yPixel(referenceValue));
        Rectangle2D leftBox = new Rectangle2D.Double(plot.x + 4, y - 17, width + 6, 15);
        Rectangle2D rightBox = new Rectangle2D.Double(plot.x + plot.width - width - 10, y - 17, width + 6, 15);
        Rectangle2D box = overlaps(rightBox, markAreas) < overlaps(leftBox, markAreas) ? rightBox : leftBox;
        g.setColor(SURFACE);
        g.fillRoundRect((int) box.getX(), (int) box.getY(), (int) box.getWidth(), (int) box.getHeight(), 4, 4);
        g.setColor(INK_SECONDARY);
        g.drawString(referenceLabel, (int) box.getX() + 3, y - 5);
    }

    /**
     * Counts the marks a label box would cover.
     *
     * @param box       the label's box
     * @param markAreas the areas the marks cover
     * @return how many of them the box touches
     */
    private static int overlaps(Rectangle2D box, List<Rectangle2D> markAreas) {
        int count = 0;
        for (Rectangle2D area : markAreas) {
            if (area.intersects(box)) {
                count++;
            }
        }
        return count;
    }

    /**
     * Measures the widest value label of the chart.
     *
     * @param g the graphics the labels will be drawn with
     * @return the width in pixels
     */
    private int widestLabel(Graphics2D g) {
        FontMetrics metrics = g.getFontMetrics(TICK_FONT);
        int widest = 0;
        for (Series series : seriesList) {
            for (double value : series.values) {
                if (!Double.isNaN(value)) {
                    widest = Math.max(widest, metrics.stringWidth(Formatting.grouped(value, labelDecimals) + labelSuffix));
                }
            }
        }
        return widest;
    }

    /**
     * Builds the tooltip of one mark.
     *
     * @param category    the category index
     * @param series      the mark's series
     * @param hasInterval whether the mark has an interval
     * @return text such as "Demand A - Simulation: 18.52 (18.47 to 18.58)"
     */
    private String hoverText(int category, Series series, boolean hasInterval) {
        int decimals = Math.max(2, labelDecimals);
        String text = categories[category].replace('\n', ' ')
                + (seriesList.size() >= 2 ? "  -  " + series.name : "") + ":  "
                + Formatting.grouped(series.values[category], decimals) + labelSuffix;
        if (hasInterval) {
            text += "  (" + Formatting.grouped(series.low[category], decimals) + " to "
                    + Formatting.grouped(series.high[category], decimals) + ")";
        }
        return text;
    }

    /**
     * Draws an interval whisker: a vertical line with a short cap at each end.
     *
     * @param g       the graphics to draw with
     * @param centerX the horizontal position
     * @param lowY    the pixel row of the lower end
     * @param highY   the pixel row of the upper end
     */
    private static void paintWhisker(Graphics2D g, double centerX, double lowY, double highY) {
        g.setColor(INK_SECONDARY);
        g.setStroke(new BasicStroke(1.4f));
        g.draw(new Line2D.Double(centerX, lowY, centerX, highY));
        g.draw(new Line2D.Double(centerX - 4, lowY, centerX + 4, lowY));
        g.draw(new Line2D.Double(centerX - 4, highY, centerX + 4, highY));
    }

    /**
     * Builds the outline of a bar: square at the baseline, rounded at the value end.
     *
     * @param left     the bar's left edge
     * @param valueY   the pixel row of the bar's value
     * @param width    the bar's width
     * @param baseline the pixel row of zero
     * @return the bar's shape
     */
    private static Path2D barShape(double left, double valueY, double width, double baseline) {
        double radius = Math.min(4, Math.min(width / 2, Math.abs(baseline - valueY)));
        double direction = valueY <= baseline ? 1 : -1;
        Path2D path = new Path2D.Double();
        path.moveTo(left, baseline);
        path.lineTo(left, valueY + direction * radius);
        path.quadTo(left, valueY, left + radius, valueY);
        path.lineTo(left + width - radius, valueY);
        path.quadTo(left + width, valueY, left + width, valueY + direction * radius);
        path.lineTo(left + width, baseline);
        path.closePath();
        return path;
    }

    /**
     * Returns the horizontal centre of a category's band.
     *
     * @param plot     the plot area
     * @param category the category index
     * @return the pixel column
     */
    private double bandCenter(Plot plot, int category) {
        return plot.x + (category + 0.5) * plot.width / categories.length;
    }
}
