package sim.gui;

import java.awt.Color;
import java.awt.Component;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;

import javax.swing.BorderFactory;
import javax.swing.Icon;
import javax.swing.UIManager;
import javax.swing.border.Border;

/**
 * Colours, fonts and the look and feel shared by the whole program, so every
 * panel and chart looks the same.
 */
final class Theme {

    static final Color WINDOW_BACKGROUND = new Color(0xEEF1F5);
    static final Color CARD_BACKGROUND = Color.WHITE;
    static final Color BORDER = new Color(0xD3DAE3);
    static final Color TEXT = new Color(0x1E2A36);
    static final Color MUTED_TEXT = new Color(0x5F6B7A);
    static final Color ACCENT = new Color(0x1F5FAF);
    static final Color READ_ONLY_CELL = new Color(0xF2F4F7);
    static final Color OK = new Color(0x2E7D32);
    static final Color ERROR = new Color(0xC62828);
    static final Color WARNING = new Color(0xB26A00);

    static final Font BASE_FONT = new Font(Font.SANS_SERIF, Font.PLAIN, 13);
    static final Font BOLD_FONT = BASE_FONT.deriveFont(Font.BOLD);
    static final Font SMALL_FONT = BASE_FONT.deriveFont(12f);
    static final Font HEADER_FONT = BASE_FONT.deriveFont(Font.BOLD, 18f);

    /**
     * Not used: this class only holds shared constants and helpers.
     */
    private Theme() {
    }

    /**
     * Switches Swing to the Nimbus look and feel with the program's colours
     * and font. Nimbus looks the same on every operating system, so the
     * screenshots in the report match what runs on Windows. If Nimbus is
     * missing, the default look and feel stays.
     */
    static void install() {
        try {
            for (UIManager.LookAndFeelInfo info : UIManager.getInstalledLookAndFeels()) {
                if ("Nimbus".equals(info.getName())) {
                    UIManager.put("control", WINDOW_BACKGROUND);
                    UIManager.put("nimbusBase", new Color(0x2B4C73));
                    UIManager.put("nimbusBlueGrey", new Color(0xAEB9C6));
                    UIManager.put("nimbusFocus", new Color(0x6A9FD8));
                    UIManager.put("nimbusSelectionBackground", ACCENT);
                    UIManager.put("text", TEXT);
                    UIManager.put("defaultFont", BASE_FONT);
                    UIManager.setLookAndFeel(info.getClassName());
                    UIManager.getLookAndFeelDefaults().put("Table.alternateRowColor", new Color(0xF8FAFC));
                    return;
                }
            }
        } catch (Exception e) {
            // Keep Swing's default look and feel; the program still works.
        }
    }

    /**
     * Returns the border used around white cards: a thin grey line with padding inside.
     *
     * @param padding space between the line and the content, in pixels
     * @return the border
     */
    static Border cardBorder(int padding) {
        return BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(BORDER),
                BorderFactory.createEmptyBorder(padding, padding, padding, padding));
    }

    /**
     * Returns a small filled circle used as a status light next to messages.
     *
     * @param color the circle's colour (OK green, ERROR red, ...)
     * @return an icon 10 pixels wide
     */
    static Icon dot(final Color color) {
        return new Icon() {
            /**
             * Paints the circle.
             *
             * @param c the component being painted
             * @param g the graphics to paint with
             * @param x left edge
             * @param y top edge
             */
            @Override
            public void paintIcon(Component c, Graphics g, int x, int y) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(color);
                g2.fillOval(x, y + 1, 9, 9);
                g2.dispose();
            }

            /**
             * Returns the icon's width.
             *
             * @return 10 pixels
             */
            @Override
            public int getIconWidth() {
                return 10;
            }

            /**
             * Returns the icon's height.
             *
             * @return 11 pixels
             */
            @Override
            public int getIconHeight() {
                return 11;
            }
        };
    }

    /**
     * Makes text safe to show inside an HTML label (escapes &amp;, < and >).
     *
     * @param text plain text
     * @return the text with HTML special characters escaped
     */
    static String escapeHtml(String text) {
        return text.replace("&", "&amp;").replace("<", "<").replace(">", ">");
    }
}
