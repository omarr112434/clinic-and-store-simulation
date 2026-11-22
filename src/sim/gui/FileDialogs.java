package sim.gui;

import java.io.File;

import javax.swing.JFileChooser;

/**
 * Creates the program's save dialogs. They open in the program's own
 * folder (where run.bat starts it), not in the user's Documents folder, so
 * exported tables and charts stay next to the project.
 */
final class FileDialogs {

    /**
     * Not used: this class only holds static helpers.
     */
    private FileDialogs() {
    }

    /**
     * Creates a save dialog that opens in the program's folder.
     *
     * @param title the dialog's title
     * @return the dialog, not yet shown
     */
    static JFileChooser chooser(String title) {
        JFileChooser chooser = new JFileChooser(new File(System.getProperty("user.dir")));
        chooser.setDialogTitle(title);
        return chooser;
    }
}
