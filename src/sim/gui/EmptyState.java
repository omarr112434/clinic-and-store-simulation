package sim.gui;

import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;

import javax.swing.JLabel;
import javax.swing.JPanel;

/**
 * A placeholder shown in a results area before there is anything to show:
 * a title and a few lines saying what will appear there.
 */
final class EmptyState extends JPanel {

    /**
     * Creates the placeholder.
     *
     * @param title the main message, e.g. "No results yet"
     * @param lines short lines explaining what will appear and how
     */
    EmptyState(String title, String... lines) {
        super(new GridBagLayout());
        setBackground(Theme.CARD_BACKGROUND);
        GridBagConstraints c = new GridBagConstraints();
        c.gridx = 0;
        c.gridy = 0;
        c.insets = new Insets(0, 0, 10, 0);
        JLabel heading = new JLabel(title);
        heading.setFont(Theme.BOLD_FONT.deriveFont(16f));
        heading.setForeground(Theme.TEXT);
        add(heading, c);
        c.insets = new Insets(2, 0, 2, 0);
        for (String line : lines) {
            c.gridy++;
            JLabel label = new JLabel("<html><div style='width:360px;text-align:center'>"
                    + Theme.escapeHtml(line) + "</div></html>");
            label.setForeground(Theme.MUTED_TEXT);
            add(label, c);
        }
    }
}
