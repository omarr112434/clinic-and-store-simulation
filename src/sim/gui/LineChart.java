package sim.gui;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;
import java.util.ArrayList;
import java.util.List;

import sim.core.Formatting;

/**
 * A line chart: one or more series of values over a numeric x axis (for
 * example stock over the days of a run), with optional horizontal
 * reference lines (for example the storage limit).
 */
final class LineChart extends Chart {

    /** One line of the chart. */
    private static final class Series {
        final String name;
        final Color color;
        final double[] x;
        final double[] y;

        /**
         * Creates a series.
         *
         * @param name  the series name, shown in the legend and at the end of the line
         * @param color the line colour
         * @param x     the x values, in increasing order
         * @param y     the y value at each x
         */
        Series(String name, Color color, double[] x, double[] y) {
            this.name = name;
            this.color = color;
            this.x = x;
            this.y = y;
        }
    }

    /** A horizontal line at a fixed value, with a label. */
    private static final class ReferenceLine {
        final double value;
        final String label;

        /**
         * Creates a reference line.
         *
         * @param value the y value of the line
         * @param label the text written on it
         */
        ReferenceLine(double value, String label) {
            this.value = value;
            this.label = label;
        }
    }

    private final String xName;
    private final List<Series> seriesList = new ArrayList<>();
    private final List<ReferenceLine> referenceLines = new ArrayList<>();
    private boolean stepped;

    /**
     * Creates an empty line chart.
     *
     * @param title    the chart's heading
     * @param subtitle one line saying what is plotted
     * @param xName    what one x step is called in tooltips, e.g. "Day"
     */
    LineChart(String title, String subtitle, String xName) {
        super(title, subtitle);
        this.xName = xName;
    }

    /**
     * Adds a line.
     *
     * @param name  the series name
     * @param color the line colour
     * @param x     the x values, in increasing order
     * @param y     the y value at each x
     */
    void addSeries(String name, Color color, double[] x, double[] y) {
        seriesList.add(new Series(name, color, x, y));
    }

    /**
     * Switches to steps: each value holds until the next x value, then the
     * line jumps straight up or down. Use it for counts that change at an
     * instant, such as queue lengths.
     *
     * @param stepped true for steps, false for straight lines between points
     */
    void setStepped(boolean stepped) {
        this.stepped = stepped;
    }

    /**
     * Adds a horizontal reference line.
     *
     * @param value the y value of the line
     * @param label the text written on it
     */
    void addReferenceLine(double value, String label) {
        referenceLines.add(new ReferenceLine(value, label));
    }

    /**
     * Returns the range of the y axis: from 0 to the largest value plotted.
     *
     * @return {0, maximum}
     */
    @Override
    protected double[] valueRange() {
        double maximum = 0;
        for (Series series : seriesList) {
            for (double value : series.y) {
                maximum = Math.max(maximum, value);
            }
        }
        for (ReferenceLine line : referenceLines) {
            maximum = Math.max(maximum, line.value);
        }
        return new double[] {0, maximum};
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
     * Leaves room right of the plot for the names written at the end of the lines.
     *
     * @return the width needed in pixels
     */
    @Override
    protected int rightMargin() {
        if (seriesList.size() < 2 || endsTooClose()) {
            return 0;
        }
        int widest = 0;
        FontMetrics metrics = getFontMetrics(LABEL_FONT);
        for (Series series : seriesList) {
            widest = Math.max(widest, metrics.stringWidth(series.name));
        }
        return widest + 10;
    }

    /**
     * Checks if two lines end so close together that their end labels
     * would collide (closer than 6% of the value range). The legend still
     * names the lines then.
     *
     * @return true if end labels should not be drawn
     */
    private boolean endsTooClose() {
        double[] range = valueRange();
        double span = Math.max(1e-12, range[1] - range[0]);
        for (int i = 0; i < seriesList.size(); i++) {
            for (int j = i + 1; j < seriesList.size(); j++) {
                double[] a = seriesList.get(i).y;
                double[] b = seriesList.get(j).y;
                if (Math.abs(a[a.length - 1] - b[b.length - 1]) < 0.06 * span) {
                    return true;
                }
            }
        }
        return false;
    }

    /**
     * Draws round tick values along the x axis.
     *
     * @param g    the graphics to draw with
     * @param plot the plot area
     */
    @Override
    protected void paintXAxis(Graphics2D g, Plot plot) {
        double[] range = xRange();
        double[] ticks = niceTicks(range[0], range[1], Math.max(2, plot.width / 90));
        double step = ticks.length > 1 ? ticks[1] - ticks[0] : 1;
        g.setFont(TICK_FONT);
        FontMetrics metrics = g.getFontMetrics();
        for (double tick : ticks) {
            if (tick < range[0] - 1e-9 || tick > range[1] + 1e-9) {
                continue;
            }
            int x = (int) Math.round(xPixel(plot, tick, range));
            g.setColor(AXIS_LINE);
            g.drawLine(x, plot.bottom(), x, plot.bottom() + 4);
            g.setColor(INK_MUTED);
            String label = tickLabel(tick, step);
            g.drawString(label, x - metrics.stringWidth(label) / 2, plot.bottom() + 18);
        }
    }

    /**
     * Draws the reference lines, then every series as a 2-pixel line with its name at the end.
     *
     * @param g    the graphics to draw with
     * @param plot the plot area
     */
    @Override
    protected void paintMarks(Graphics2D g, Plot plot) {
        double[] range = xRange();
        g.setFont(TICK_FONT);
        for (ReferenceLine line : referenceLines) {
            int y = (int) Math.round(plot.yPixel(line.value));
            g.setColor(INK_MUTED);
            g.setStroke(new BasicStroke(1f));
            g.drawLine(plot.x, y, plot.x + plot.width, y);
            g.setColor(INK_SECONDARY);
            g.drawString(line.label, plot.x + 6, y - 5);
        }

        g.setStroke(new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        for (Series series : seriesList) {
            Path2D path = new Path2D.Double();
            for (int i = 0; i < series.x.length; i++) {
                double px = xPixel(plot, series.x[i], range);
                double py = plot.yPixel(series.y[i]);
                if (i == 0) {
                    path.moveTo(px, py);
                } else {
                    if (stepped) {
                        path.lineTo(px, plot.yPixel(series.y[i - 1]));
                    }
                    path.lineTo(px, py);
                }
            }
            g.setColor(series.color);
            g.draw(path);
        }
        paintEndLabels(g, plot);
        addHoverStrips(plot, range);
    }

    /**
     * Writes each series name at the right end of its line, unless two names would overlap
     * (the legend still identifies them).
     *
     * @param g    the graphics to draw with
     * @param plot the plot area
     */
    private void paintEndLabels(Graphics2D g, Plot plot) {
        if (seriesList.size() < 2 || endsTooClose()) {
            return;
        }
        double[] ends = new double[seriesList.size()];
        for (int i = 0; i < ends.length; i++) {
            double[] y = seriesList.get(i).y;
            ends[i] = plot.yPixel(y[y.length - 1]);
        }
        for (int i = 0; i < ends.length; i++) {
            for (int j = i + 1; j < ends.length; j++) {
                if (Math.abs(ends[i] - ends[j]) < 14) {
                    return;
                }
            }
        }
        g.setFont(LABEL_FONT);
        g.setColor(INK_SECONDARY);
        for (int i = 0; i < ends.length; i++) {
            g.drawString(seriesList.get(i).name, plot.x + plot.width + 6, (int) Math.round(ends[i]) + 4);
        }
    }

    /**
     * Registers one tooltip strip per x value, listing every series' value
     * there. For lines the strip is centred on the point; for steps it runs
     * from the point to the next one, while the value holds.
     *
     * @param plot  the plot area
     * @param range the x range
     */
    private void addHoverStrips(Plot plot, double[] range) {
        if (seriesList.isEmpty()) {
            return;
        }
        double[] x = seriesList.get(0).x;
        for (int i = 0; i < x.length; i++) {
            double center = xPixel(plot, x[i], range);
            double left;
            double right;
            if (stepped) {
                left = center;
                right = i == x.length - 1 ? plot.x + plot.width : xPixel(plot, x[i + 1], range);
            } else {
                left = i == 0 ? plot.x : (xPixel(plot, x[i - 1], range) + center) / 2;
                right = i == x.length - 1 ? plot.x + plot.width : (center + xPixel(plot, x[i + 1], range)) / 2;
            }
            StringBuilder text = new StringBuilder(xName).append(' ').append(Formatting.number(x[i])).append(":  ");
            for (int s = 0; s < seriesList.size(); s++) {
                Series series = seriesList.get(s);
                if (i < series.y.length) {
                    text.append(s > 0 ? "   " : "").append(series.name).append(' ').append(Formatting.number(series.y[i]));
                }
            }
            addHover(new Rectangle2D.Double(left, plot.y, Math.max(1, right - left), plot.height), text.toString());
        }
    }

    /**
     * Returns the smallest and largest x value of all series.
     *
     * @return {minimum, maximum}
     */
    private double[] xRange() {
        double minimum = Double.POSITIVE_INFINITY;
        double maximum = Double.NEGATIVE_INFINITY;
        for (Series series : seriesList) {
            for (double value : series.x) {
                minimum = Math.min(minimum, value);
                maximum = Math.max(maximum, value);
            }
        }
        if (!(maximum > minimum)) {
            return new double[] {0, 1};
        }
        return new double[] {minimum, maximum};
    }

    /**
     * Converts an x value to its horizontal pixel position.
     *
     * @param plot  the plot area
     * @param value the x value
     * @param range the x range
     * @return the pixel column
     */
    private static double xPixel(Plot plot, double value, double[] range) {
        return plot.x + (value - range[0]) / (range[1] - range[0]) * plot.width;
    }
}
