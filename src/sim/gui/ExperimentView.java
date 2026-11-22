package sim.gui;

import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.function.Consumer;
import java.util.function.IntConsumer;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.JTabbedPane;
import javax.swing.JTextArea;
import javax.swing.SwingWorker;

/**
 * One experiment tab (2 vs 3 doctors, best N, best mA and mB): a short
 * description, optional settings, a button that starts the experiment, a
 * progress bar, and the results in two inner tabs (answers and table,
 * charts).
 *
 * Experiments can take a few seconds, so they run on a background thread
 * (a SwingWorker) while the window stays responsive; the progress bar counts
 * the runs done. The experiment works on its own copy of the inputs, so it
 * never touches anything the window is using.
 */
final class ExperimentView extends JPanel {

    private static final long serialVersionUID = 1L;

    /**
     * The work an experiment does in the background.
     *
     * @param <T> what the experiment produces
     */
    interface Task<T> {
        /**
         * Runs the experiment.
         *
         * @param progress to be told how many runs are done
         * @return the experiment's results
         * @throws Exception if the experiment fails
         */
        T run(IntConsumer progress) throws Exception;
    }

    private final JButton button;
    private final JProgressBar progress = new JProgressBar();
    private final ResultsView resultsView;
    private final ChartsView chartsView;
    private final JTabbedPane outputs = new JTabbedPane();
    private volatile boolean busy;

    /**
     * Creates the tab.
     *
     * @param description what the experiment does, in a sentence or two
     * @param settings    the experiment's own inputs, or null if it has none
     * @param buttonText  the text of the button that starts it
     * @param resultsView where the answers and the table go
     * @param chartsView  where the charts go
     */
    ExperimentView(String description, JComponent settings, String buttonText, ResultsView resultsView,
            ChartsView chartsView) {
        super(new BorderLayout(0, 8));
        this.resultsView = resultsView;
        this.chartsView = chartsView;
        setBackground(Theme.CARD_BACKGROUND);
        setBorder(BorderFactory.createEmptyBorder(12, 12, 4, 12));

        JTextArea text = new JTextArea(description);
        text.setEditable(false);
        text.setLineWrap(true);
        text.setWrapStyleWord(true);
        text.setOpaque(false);
        text.setFont(Theme.BASE_FONT);
        text.setForeground(Theme.TEXT);
        text.setBorder(BorderFactory.createEmptyBorder());

        button = new JButton(buttonText);
        button.setFont(Theme.BOLD_FONT);
        progress.setStringPainted(true);
        progress.setString("");
        progress.setVisible(false);
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        actions.setOpaque(false);
        actions.add(button);
        actions.add(javax.swing.Box.createHorizontalStrut(12));
        actions.add(progress);

        JPanel top = new JPanel(new BorderLayout(0, 8));
        top.setOpaque(false);
        top.add(text, BorderLayout.NORTH);
        if (settings != null) {
            settings.setOpaque(false);
            top.add(settings, BorderLayout.CENTER);
        }
        top.add(actions, BorderLayout.SOUTH);

        outputs.addTab("Answer and table", resultsView);
        outputs.addTab("Charts", chartsView);
        add(top, BorderLayout.NORTH);
        add(outputs, BorderLayout.CENTER);
    }

    /**
     * Sets what the button does.
     *
     * @param action called on the event thread when the button is pressed
     */
    void setAction(Runnable action) {
        button.addActionListener(e -> action.run());
    }

    /**
     * Starts an experiment in the background. The button is disabled and the
     * progress bar counts the runs until it finishes.
     *
     * @param <T>     what the experiment produces
     * @param label   what the progress bar says, e.g. "Running 257 grid points"
     * @param steps   how many runs the experiment will report
     * @param task    the experiment
     * @param onDone  called on the event thread with the results
     * @param onError called on the event thread with a message if the experiment fails
     */
    <T> void start(String label, int steps, Task<T> task, Consumer<T> onDone, Consumer<String> onError) {
        busy = true;
        button.setEnabled(false);
        progress.setMinimum(0);
        progress.setMaximum(Math.max(1, steps));
        progress.setValue(0);
        progress.setString(label);
        progress.setVisible(true);
        revalidate();
        new SwingWorker<T, Integer>() {
            /**
             * Runs the experiment off the event thread.
             *
             * @return the experiment's results
             * @throws Exception if the experiment fails
             */
            @Override
            protected T doInBackground() throws Exception {
                return task.run(this::publish);
            }

            /**
             * Moves the progress bar (on the event thread).
             *
             * @param counts the run counts reported since the last update
             */
            @Override
            protected void process(List<Integer> counts) {
                progress.setValue(counts.get(counts.size() - 1));
            }

            /**
             * Hands over the results or the error (on the event thread).
             */
            @Override
            protected void done() {
                progress.setVisible(false);
                button.setEnabled(true);
                busy = false;
                try {
                    onDone.accept(get());
                } catch (ExecutionException e) {
                    Throwable cause = e.getCause();
                    onError.accept(cause instanceof IllegalArgumentException ? cause.getMessage()
                            : "The experiment stopped: " + cause);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            }
        }.execute();
    }

    /**
     * Shows the experiment's answers, table and charts, and brings the answers to the front.
     *
     * @param summary the answers in sentences
     * @param rows    the table's rows
     * @param charts  the charts
     */
    void show(String summary, String[][] rows, List<Chart> charts) {
        resultsView.showTable(summary, rows);
        chartsView.showCharts(charts);
        outputs.setSelectedIndex(0);
    }

    /**
     * Checks if an experiment is running (used by tests).
     *
     * @return true while the background work has not finished
     */
    boolean isBusy() {
        return busy;
    }

    /**
     * Returns the view with the answers and the table.
     *
     * @return the results view
     */
    ResultsView getResultsView() {
        return resultsView;
    }

    /**
     * Returns the view with the charts.
     *
     * @return the charts view
     */
    ChartsView getChartsView() {
        return chartsView;
    }
}
