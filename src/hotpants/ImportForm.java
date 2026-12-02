package hotpants;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.Enumeration;
import java.util.Hashtable;
import java.util.Vector;
import javax.microedition.io.Connector;
import javax.microedition.io.file.FileConnection;
import javax.microedition.io.file.FileSystemRegistry;
import javax.microedition.lcdui.Alert;
import javax.microedition.lcdui.AlertType;
import javax.microedition.lcdui.Command;
import javax.microedition.lcdui.CommandListener;
import javax.microedition.lcdui.Display;
import javax.microedition.lcdui.Displayable;
import javax.microedition.lcdui.List;

/**
 * Minimal JSR-75 file browser that imports sym2fa .txt key exports.
 *
 * The export is one otpauth:// URI per line (see OtpUriParser). Comments
 * starting with '#' and empty lines are ignored, so the file can carry a
 * header from the web exporter.
 */
public class ImportForm extends List implements CommandListener {
    private static final int MAX_FILE_BYTES = 256 * 1024;

    private final Midlet midlet;
    private final Command openCommand;
    private final Command upCommand;
    private String currentPath = "";

    public ImportForm(Midlet midlet) {
        super("Import TXT", List.IMPLICIT);
        this.midlet = midlet;
        openCommand = new Command("Open", Command.OK, 1);
        upCommand = new Command("Back", Command.BACK, 1);
        addCommand(openCommand);
        addCommand(upCommand);
        setCommandListener(this);
        loadRoots();
    }

    private void loadRoots() {
        currentPath = "";
        deleteAll();
        try {
            Enumeration roots = FileSystemRegistry.listRoots();
            while (roots != null && roots.hasMoreElements()) {
                append((String) roots.nextElement(), null);
            }
        } catch (Throwable t) {
            append("(filesystem not available)", null);
        }
        if (size() == 0) {
            append("(no filesystem roots)", null);
        }
        setTitle("Import TXT - choose drive");
    }

    private void listDirectory() {
        deleteAll();
        Vector dirs = new Vector();
        Vector files = new Vector();
        try {
            FileConnection fc = (FileConnection) Connector.open(
                    "file:///" + currentPath, Connector.READ);
            try {
                if (!fc.isDirectory()) {
                    throw new java.io.IOException("not a directory");
                }
                Enumeration entries = fc.list();
                while (entries.hasMoreElements()) {
                    String name = (String) entries.nextElement();
                    if (name.endsWith("/")) {
                        dirs.addElement(name);
                    } else if (name.toLowerCase().endsWith(".txt")) {
                        files.addElement(name);
                    }
                }
            } finally {
                fc.close();
            }
        } catch (Throwable t) {
            showAlert("Cannot read " + currentPath + ": " + t.getMessage());
            goUp();
            return;
        }

        sort(dirs);
        sort(files);
        for (int i = 0; i < dirs.size(); i++) {
            append((String) dirs.elementAt(i), null);
        }
        for (int i = 0; i < files.size(); i++) {
            append((String) files.elementAt(i), null);
        }
        if (size() == 0) {
            append("(no .txt files here)", null);
        }
        setTitle("TXT: " + currentPath);
    }

    private static void sort(Vector v) {
        for (int i = 1; i < v.size(); i++) {
            String item = (String) v.elementAt(i);
            int j = i - 1;
            while (j >= 0 && ((String) v.elementAt(j)).compareTo(item) > 0) {
                v.setElementAt(v.elementAt(j), j + 1);
                j--;
            }
            v.setElementAt(item, j + 1);
        }
    }

    public void commandAction(Command c, Displayable d) {
        if (c == upCommand) {
            goUp();
        } else if (c == openCommand) {
            openSelection();
        }
    }

    private void openSelection() {
        int index = getSelectedIndex();
        if (index < 0) {
            return;
        }
        String name = getString(index);
        if (name.startsWith("(")) {
            return;
        }
        if (name.endsWith("/")) {
            currentPath = currentPath + name;
            listDirectory();
            return;
        }
        importFile(currentPath + name);
    }

    private void goUp() {
        if (currentPath.length() == 0) {
            midlet.showMainForm();
            return;
        }
        String path = currentPath;
        if (path.endsWith("/")) {
            path = path.substring(0, path.length() - 1);
        }
        int slash = path.lastIndexOf('/');
        if (slash < 0) {
            loadRoots();
        } else {
            currentPath = path.substring(0, slash + 1);
            listDirectory();
        }
    }

    private void importFile(String path) {
        String text;
        try {
            text = readFile(path);
        } catch (Throwable t) {
            showAlert("Cannot read " + path + ": " + t.getMessage());
            return;
        }

        int imported = 0;
        int duplicates = 0;
        int failed = 0;
        String firstError = null;
        int position = 0;
        while (position <= text.length()) {
            int newline = text.indexOf('\n', position);
            if (newline < 0) {
                newline = text.length();
            }
            String line = text.substring(position, newline).trim();
            if (line.length() > 0 && line.charAt(0) != '#') {
                try {
                    Otp entry = OtpUriParser.parse(line);
                    if (isDuplicate(entry)) {
                        duplicates++;
                    } else {
                        midlet.addEntry(entry);
                        imported++;
                    }
                } catch (IllegalArgumentException e) {
                    failed++;
                    if (firstError == null) {
                        firstError = e.getMessage();
                    }
                }
            }
            if (newline >= text.length()) {
                break;
            }
            position = newline + 1;
        }

        StringBuffer message = new StringBuffer();
        message.append("Imported ").append(imported).append(" key(s).");
        if (duplicates > 0) {
            message.append("\nSkipped ").append(duplicates).append(" duplicate(s).");
        }
        if (failed > 0) {
            message.append("\nSkipped ").append(failed).append(" invalid line(s)");
            if (firstError != null) {
                message.append(": ").append(firstError);
            }
        }
        Alert alert = new Alert("Import TXT", message.toString(), null,
                failed > 0 ? AlertType.WARNING : AlertType.INFO);
        alert.setTimeout(Alert.FOREVER);
        Display.getDisplay(midlet).setCurrent(alert, midlet.getMainForm());
    }

    private String readFile(String path) throws Exception {
        FileConnection fc = (FileConnection) Connector.open(
                "file:///" + path, Connector.READ);
        try {
            InputStream in = fc.openInputStream();
            try {
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                byte[] buffer = new byte[1024];
                int total = 0;
                int read;
                while ((read = in.read(buffer)) > 0) {
                    total += read;
                    if (total > MAX_FILE_BYTES) {
                        throw new java.io.IOException("file is too large");
                    }
                    out.write(buffer, 0, read);
                }
                return new String(out.toByteArray());
            } finally {
                in.close();
            }
        } finally {
            fc.close();
        }
    }

    private boolean isDuplicate(Otp entry) {
        Hashtable entries = Configuration.getInstance().getEntries();
        Enumeration values = entries.elements();
        while (values.hasMoreElements()) {
            Otp existing = (Otp) values.nextElement();
            if (existing.getLabel().equals(entry.getLabel())
                    && existing.getSecret().equalsIgnoreCase(entry.getSecret())) {
                return true;
            }
        }
        return false;
    }

    private void showAlert(String text) {
        Alert alert = new Alert("Import TXT", text, null, AlertType.WARNING);
        alert.setTimeout(Alert.FOREVER);
        Display.getDisplay(midlet).setCurrent(alert, this);
    }
}
