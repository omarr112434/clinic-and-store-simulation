package sim.gui;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.event.MouseEvent;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import javax.imageio.ImageIO;
import javax.swing.JPanel;
import javax.swing.ToolTipManager;

import sim.core.Formatting;

/**
 * The base of every chart in the program, drawn with plain Java 2D (no
 * outside library). It draws what all charts share: the title, the value
 * (y) axis with round tick values and light gridlines, the legend, the axis
 * titles, and tooltips. Each kind of chart (line, bar, histogram) only adds
 * its own x axis and its own marks.
 */
abstract class Chart extends JPanel {

    static final Color SURFACE = new Color(0xFCFCFB);
    static final Color INK = new Color(0x0B0B0B);
    static final Color INK_SECONDARY = new Color(0x52514E);
    static final Color INK_MUTED = new Color(0x898781);
    static final Color GRIDLINE = new Color(0xE1E0D9);
    static final Color AXIS_LINE = new Color(0xC3C2B7);
    /** Series colours, always used in this order. Checked to stay distinguishable for colour-blind readers. */
    static final Color SERIES_BLUE = new Color(0x2A78D6);
    static final Color SERIES_ORANGE = new Color(0xEB6834);
    static final Color SERIES_AQUA = new Color(0x1BAF7A);
    /** Colour of reference marks such as theoretical values. */
    static final Color REFERENCE_GRAY = new Color(0xA9A7A0);

    static final Font TITLE_FONT = Theme.BASE_FONT.deriveFont(Font.BOLD, 15f);
    static final Font LABEL_FONT = Theme.BASE_FONT.deriveFont(12f);
    static final Font TICK_FONT = Theme.BASE_FONT.deriveFont(11f);

    private static final int PADDING = 16;
    private static final int EXPORT_SCALE = 2;

    private final String title;
    private final String subtitle;
    private String xAxisTitle = "";
    private String yAxisTitle = "";
    private boolean wholeNumberAxis;
    private final List<HoverArea> hoverAreas = new ArrayList<>();

    /** One entry of the legend: a colour swatch and a name. */
    static final class LegendEntry {
        final String name;
        final Color color;

        /**
         * Creates a legend entry.
         *
         * @param name  the series name
         * @param color the series colour
         */
        LegendEntry(String name, Color color) {
            this.name = name;
            this.color = color;
        }
    }

    /** The rectangle the data is drawn in, with the value range of its y axis. */
    static final class Plot {
        final int x;
        final int y;
        final int width;
        final int height;
        final double minValue;
        final double maxValue;

        /**
         * Creates the plot area.
         *
         * @param x        left edge in pixels
         * @param y        top edge in pixels
         * @param width    width in pixels
         * @param height   height in pixels
         * @param minValue the value at the bottom edge
         * @param maxValue the value at the top edge
         */
        Plot(int x, int y, int width, int height, double minValue, double maxValue) {
            this.x = x;
            this.y = y;
            this.width = width;
            this.height = height;
            this.minValue = minValue;
            this.maxValue = maxValue;
        }

        /**
         * Converts a value to its vertical pixel position.
         *
         * @param value a value on the y axis
         * @return the pixel row (larger values are higher up)
         */
        double yPixel(double value) {
            return y + height - (value - minValue) / (maxValue - minValue) * height;
        }

        /**
         * Returns the pixel row of the bottom edge.
         *
         * @return y + height
         */
        int bottom() {
            return y + height;
        }
    }

    /** A region of the chart that shows a tooltip when the mouse is over it. */
    private static final class HoverArea {
        final Shape shape;
        final String text;

        /**
         * Creates a hover region.
         *
         * @param shape the region, in chart pixels
         * @param text  the tooltip text
         */
        HoverArea(Shape shape, String text) {
            this.shape = shape;
            this.text = text;
        }
    }

    /**
     * Creates a chart.
     *
     * @param title    the chart's heading
     * @param subtitle one line under the heading saying what is plotted
     */
    Chart(String title, String subtitle) {
        this.title = title;
        this.subtitle = subtitle;
        setBackground(SURFACE);
        setPreferredSize(new Dimension(760, 440));
        ToolTipManager.sharedInstance().registerComponent(this);
    }

    /**
     * Sets the titles written along the axes.
     *
     * @param xTitle what the x axis shows, e.g. "Day"
     * @param yTitle what the y axis shows, e.g. "Units in stock"
     */
    void setAxisTitles(String xTitle, String yTitle) {
        this.xAxisTitle = xTitle;
        this.yAxisTitle = yTitle;
    }

    /**
     * Makes the value axis count in whole numbers (for counts such as
     * patients waiting), so it never shows ticks like 0.5.
     *
     * @param wholeNumbers true for whole-number ticks
     */
    void setWholeNumberAxis(boolean wholeNumbers) {
        this.wholeNumberAxis = wholeNumbers;
    }

    /**
     * Returns the chart's heading.
     *
     * @return the title
     */
    String getTitle() {
        return title;
    }

    /**
     * Returns the smallest and largest value the y axis must show.
     *
     * @return {minimum, maximum}
     */
    protected abstract double[] valueRange();

    /**
     * Returns the legend entries. A chart with one series returns none: its title already names it.
     *
     * @return the entries, in series order
     */
    protected abstract List<LegendEntry> legend();

    /**
     * Draws the x axis: its tick marks and labels under the plot.
     *
     * @param g    the graphics to draw with
     * @param plot the plot area
     */
    protected abstract void paintXAxis(Graphics2D g, Plot plot);

    /**
     * Draws the data marks (lines, bars, dots) inside the plot.
     *
     * @param g    the graphics to draw with
     * @param plot the plot area
     */
    protected abstract void paintMarks(Graphics2D g, Plot plot);

    /**
     * Paints the chart on screen.
     *
     * @param g the graphics Swing provides
     */
    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        render((Graphics2D) g.create(), getWidth(), getHeight());
    }

    /**
     * Draws the whole chart into a rectangle of the given size: title,
     * legend, y axis and gridlines, then the x axis and marks of the subclass.
     *
     * @param g      the graphics to draw with
     * @param width  the width available
     * @param height the height available
     */
    void render(Graphics2D g, int width, int height) {
        hoverAreas.clear();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        g.setColor(SURFACE);
        g.fillRect(0, 0, width, height);

        int top = paintHeader(g, width);

        String[] rows = yCategories();
        if (rows != null) {
            renderCategoryRows(g, width, height, top, rows);
            return;
        }

        double[] range = valueRange();
        double[] ticks = niceTicks(range[0], range[1], Math.max(3, (height - top - 70) / 55));
        if (wholeNumberAxis && ticks.length > 1 && ticks[1] - ticks[0] < 1) {
            ticks = niceTicks(Math.floor(range[0]), Math.max(Math.ceil(range[1]), Math.floor(range[0]) + 1),
                    (int) Math.max(1, Math.ceil(range[1]) - Math.floor(range[0])));
        }
        double step = ticks.length > 1 ? ticks[1] - ticks[0] : 1;
        FontMetrics tickMetrics = g.getFontMetrics(TICK_FONT);
        int widestTick = 0;
        for (double tick : ticks) {
            widestTick = Math.max(widestTick, tickMetrics.stringWidth(tickLabel(tick, step)));
        }
        int left = PADDING + (yAxisTitle.isEmpty() ? 0 : 20) + widestTick + 8;
        int bottomBand = 24 + (xAxisTitle.isEmpty() ? 0 : 20) + xAxisExtraHeight();
        Plot plot = new Plot(left, top, Math.max(50, width - left - PADDING - rightMargin()),
                Math.max(50, height - top - bottomBand - 6), ticks[0], ticks[ticks.length - 1]);

        g.setFont(TICK_FONT);
        for (double tick : ticks) {
            int y = (int) Math.round(plot.yPixel(tick));
            g.setColor(GRIDLINE);
            g.setStroke(new BasicStroke(1f));
            g.drawLine(plot.x, y, plot.x + plot.width, y);
            g.setColor(INK_MUTED);
            String label = tickLabel(tick, step);
            g.drawString(label, plot.x - 8 - tickMetrics.stringWidth(label), y + 4);
        }

        paintMarks(g, plot);

        g.setColor(AXIS_LINE);
        g.setStroke(new BasicStroke(1f));
        g.drawLine(plot.x, plot.bottom(), plot.x + plot.width, plot.bottom());
        paintXAxis(g, plot);
        paintAxisTitles(g, plot, height);
        g.dispose();
    }

    /**
     * Finishes drawing a chart whose y axis is a list of named rows (a
     * heatmap): row names on the left, centred on their rows, no gridlines.
     * The plot's value range is 0 at the bottom to the number of rows at the
     * top, so row i spans values i to i + 1.
     *
     * @param g      the graphics to draw with
     * @param width  the chart's width
     * @param height the chart's height
     * @param top    the pixel row where the plot area starts
     * @param rows   the row names, bottom row first
     */
    private void renderCategoryRows(Graphics2D g, int width, int height, int top, String[] rows) {
        FontMetrics tickMetrics = g.getFontMetrics(TICK_FONT);
        int widestRow = 0;
        for (String row : rows) {
            widestRow = Math.max(widestRow, tickMetrics.stringWidth(row));
        }
        int left = PADDING + (yAxisTitle.isEmpty() ? 0 : 20) + widestRow + 8;
        int bottomBand = 24 + (xAxisTitle.isEmpty() ? 0 : 20) + xAxisExtraHeight();
        Plot plot = new Plot(left, top, Math.max(50, width - left - PADDING - rightMargin()),
                Math.max(50, height - top - bottomBand - 6), 0, rows.length);
        g.setFont(TICK_FONT);
        g.setColor(INK_MUTED);
        int every = Math.max(1, (int) Math.ceil(rows.length * 14.0 / plot.height));
        for (int i = 0; i < rows.length; i += every) {
            int y = (int) Math.round(plot.yPixel(i + 0.5));
            g.drawString(rows[i], plot.x - 8 - tickMetrics.stringWidth(rows[i]), y + 4);
        }
        paintMarks(g, plot);
        paintXAxis(g, plot);
        paintAxisTitles(g, plot, height);
        g.dispose();
    }

    /**
     * Returns the names of the rows of a chart whose y axis is a list of
     * categories (bottom row first), or null for the usual numeric y axis.
     *
     * @return null by default
     */
    protected String[] yCategories() {
        return null;
    }

    /**
     * Draws the title, the subtitle and the legend at the top.
     *
     * @param g     the graphics to draw with
     * @param width the chart's width
     * @return the pixel row where the plot area can start
     */
    private int paintHeader(Graphics2D g, int width) {
        int y = PADDING + 14;
        g.setFont(TITLE_FONT);
        g.setColor(INK);
        g.drawString(title, PADDING, y);
        if (subtitle != null && !subtitle.isEmpty()) {
            y += 19;
            g.setFont(LABEL_FONT);
            g.setColor(INK_SECONDARY);
            g.drawString(subtitle, PADDING, y);
        }
        List<LegendEntry> entries = legend();
        if (!entries.isEmpty()) {
            y += 22;
            int x = PADDING;
            g.setFont(LABEL_FONT);
            FontMetrics metrics = g.getFontMetrics();
            for (LegendEntry entry : entries) {
                g.setColor(entry.color);
                g.fillRoundRect(x, y - 10, 11, 11, 4, 4);
                g.setColor(INK_SECONDARY);
                g.drawString(entry.name, x + 17, y);
                x += 17 + metrics.stringWidth(entry.name) + 22;
            }
        }
        return y + 22;
    }

    /**
     * Draws the axis titles: the x title under the plot, the y title turned sideways on the left.
     *
     * @param g      the graphics to draw with
     * @param plot   the plot area
     * @param height the chart's height
     */
    private void paintAxisTitles(Graphics2D g, Plot plot, int height) {
        g.setFont(LABEL_FONT);
        g.setColor(INK_SECONDARY);
        FontMetrics metrics = g.getFontMetrics();
        if (!xAxisTitle.isEmpty()) {
            g.drawString(xAxisTitle, plot.x + (plot.width - metrics.stringWidth(xAxisTitle)) / 2, height - 10);
        }
        if (!yAxisTitle.isEmpty()) {
            AffineTransform saved = g.getTransform();
            g.rotate(-Math.PI / 2, PADDING + 10, plot.y + plot.height / 2.0);
            g.drawString(yAxisTitle, PADDING + 10 - metrics.stringWidth(yAxisTitle) / 2, plot.y + plot.height / 2 + 4);
            g.setTransform(saved);
        }
    }

    /**
     * Returns extra space the subclass needs under the plot (for example for two-line category labels).
     *
     * @return extra pixels, 0 by default
     */
    protected int xAxisExtraHeight() {
        return 0;
    }

    /**
     * Returns extra space the subclass needs right of the plot (for example for labels at the end of lines).
     *
     * @return extra pixels, 0 by default
     */
    protected int rightMargin() {
        return 0;
    }

    /**
     * Registers a region that shows a tooltip, so exact values can be read by pointing at a mark.
     *
     * @param shape the region, in chart pixels
     * @param text  the tooltip text
     */
    protected void addHover(Shape shape, String text) {
        hoverAreas.add(new HoverArea(shape, text));
    }

    /**
     * Returns the tooltip for the mark under the mouse, if any.
     *
     * @param event the mouse position
     * @return the tooltip text, or null when the mouse is not over a mark
     */
    @Override
    public String getToolTipText(MouseEvent event) {
        for (int i = hoverAreas.size() - 1; i >= 0; i--) {
            if (hoverAreas.get(i).shape.contains(event.getPoint())) {
                return hoverAreas.get(i).text;
            }
        }
        return null;
    }

    /**
     * Saves the chart as a PNG picture, drawn at twice the size so it stays sharp in a report.
     *
     * @param file   the file to write
     * @param width  the chart's width in points
     * @param height the chart's height in points
     * @throws IOException if the file can't be written
     */
    void saveAsPng(File file, int width, int height) throws IOException {
        BufferedImage image = new BufferedImage(width * EXPORT_SCALE, height * EXPORT_SCALE, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();
        g.scale(EXPORT_SCALE, EXPORT_SCALE);
        render(g, width, height);
        ImageIO.write(image, "png", file);
        repaint();
    }

    /**
     * Chooses round tick values (steps of 1, 2 or 5 times a power of ten)
     * that cover a range.
     *
     * @param minimum     the smallest value to cover
     * @param maximum     the largest value to cover
     * @param targetCount roughly how many steps are wanted
     * @return the tick values from the first at or below minimum to the first at or above maximum
     */
    static double[] niceTicks(double minimum, double maximum, int targetCount) {
        if (!(maximum > minimum)) {
            maximum = minimum + 1;
        }
        double roughStep = (maximum - minimum) / Math.max(1, targetCount);
        double magnitude = Math.pow(10, Math.floor(Math.log10(roughStep)));
        double fraction = roughStep / magnitude;
        double step = (fraction <= 1 ? 1 : fraction <= 2 ? 2 : fraction <= 5 ? 5 : 10) * magnitude;
        double first = Math.floor(minimum / step + 1e-9) * step;
        double last = Math.ceil(maximum / step - 1e-9) * step;
        int count = (int) Math.round((last - first) / step) + 1;
        double[] ticks = new double[count];
        for (int i = 0; i < count; i++) {
            ticks[i] = first + i * step;
        }
        return ticks;
    }

    /**
     * Writes a tick value with as many decimals as its step needs, and with thousands separators.
     *
     * @param value the tick value
     * @param step  the distance between ticks
     * @return the label
     */
    static String tickLabel(double value, double step) {
        int decimals = step >= 1 ? 0 : (int) Math.min(6, Math.ceil(-Math.log10(step) - 1e-9));
        return Formatting.grouped(Math.abs(value) < 1e-12 ? 0 : value, decimals);
    }
}
