package sim.gui;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.util.Locale;

import javax.swing.BorderFactory;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JMenu;
import javax.swing.JMenuBar;
import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import javax.swing.JTabbedPane;
import javax.swing.SwingUtilities;

/**
 * The program's main window: one tab per problem (Medical Clinic and
 * Electric Appliance Store), a menu, and a status bar. Start the program
 * from here.
 */
public final class MainWindow extends JFrame {

    /** Version shown in the window and the About box. */
    static final String VERSION = "1.0";

    /**
     * Builds the window with both tabs.
     */
    public MainWindow() {
        super("Modelling & Simulation: Medical Clinic and Electric Appliance Store");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);

        JTabbedPane problems = new JTabbedPane();
        problems.setFont(Theme.BOLD_FONT);
        problems.addTab("  Medical Clinic  ", new ClinicPanel());
        problems.addTab("  Electric Appliance Store  ", new StorePanel());

        JLabel statusBar = new JLabel("  26CSCI02H Modelling & Simulation | Medical Clinic (Q1-Q8) & Electric Appliance Store (Q1-Q6)"
                + " | Omar Hany (239372)");
        statusBar.setFont(Theme.SMALL_FONT);
        statusBar.setForeground(Theme.MUTED_TEXT);
        statusBar.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, Theme.BORDER),
                BorderFactory.createEmptyBorder(4, 6, 4, 6)));

        getContentPane().setBackground(Theme.WINDOW_BACKGROUND);
        getContentPane().add(problems, BorderLayout.CENTER);
        getContentPane().add(statusBar, BorderLayout.SOUTH);
        setJMenuBar(buildMenuBar());

        setMinimumSize(new Dimension(1050, 680));
        setSize(1320, 860);
        setLocationRelativeTo(null);
    }

    /**
     * Builds the menu bar: File (Exit) and Help (How to use, About).
     *
     * @return the menu bar
     */
    private JMenuBar buildMenuBar() {
        JMenuItem exit = new JMenuItem("Exit");
        exit.addActionListener(e -> dispose());
        JMenu file = new JMenu("File");
        file.add(exit);

        JMenuItem howTo = new JMenuItem("How to use");
        howTo.addActionListener(e -> JOptionPane.showMessageDialog(this,
                "1. Pick a tab: Medical Clinic or Electric Appliance Store.\n"
                        + "2. Change any input on the left. Probability tables fill in their\n"
                        + "   cumulative column, random-digit ranges and mean as you type.\n"
                        + "3. Press Run. The tabs on the right fill in: Results answers the\n"
                        + "   questions, Calendar table shows the first rows of one run, Charts\n"
                        + "   draws the graphs (point at a mark to read its value).\n"
                        + "4. Check inputs validates everything without running.\n"
                        + "5. Reset to spec values brings back the numbers from the project spec.\n"
                        + "6. Calendar table > Replay mode: type the random digits of a hand table\n"
                        + "   to check the program against it row by row.\n"
                        + "7. The experiment tabs (2 vs 3 doctors, Best N, Best mA, mB) have their\n"
                        + "   own button; they use the inputs on the left, including R and the seed.\n"
                        + "8. Work out R (next to Precision wanted) runs a 10-run pilot and says how\n"
                        + "   many replications give that precision.",
                "How to use", JOptionPane.INFORMATION_MESSAGE));
        JMenuItem about = new JMenuItem("About");
        about.addActionListener(e -> JOptionPane.showMessageDialog(this,
                "Modelling & Simulation project\n"
                        + "Medical Clinic and Electric Appliance Store simulators\n\n"
                        + "Omar Hany, ID 239372\n"
                        + "Java Swing, no outside libraries\n"
                        + "Version: " + VERSION,
                "About", JOptionPane.INFORMATION_MESSAGE));
        JMenu help = new JMenu("Help");
        help.add(howTo);
        help.add(about);

        JMenuBar bar = new JMenuBar();
        bar.add(file);
        bar.add(help);
        return bar;
    }

    /**
     * Starts the program. Numbers always use a dot as the decimal point,
     * whatever the computer's language settings.
     *
     * @param args not used
     */
    public static void main(String[] args) {
        Locale.setDefault(Locale.US);
        SwingUtilities.invokeLater(() -> {
            Theme.install();
            new MainWindow().setVisible(true);
        });
    }
}
