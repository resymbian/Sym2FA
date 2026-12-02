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
 * TXT key import. It starts by looking for files in the folders where S60
 * keeps what arrives over Bluetooth (Others, Received files, Downloads), most
 * recent first, and still offers a normal drive browser for anything else.
 *
 * The export is one otpauth:// URI per line (see OtpUriParser). Comments
 * starting with '#' and empty lines are ignored, so the file can carry a
 * header from the web exporter.
 */
public class ImportForm extends List implements CommandListener {
    private static final int MAX_FILE_BYTES = 256 * 1024;
    private static final int MAX_RESULTS = 30;

    /**
     * Where a Bluetooth transfer usually ends up on S60 3rd Edition once it is
     * saved from Messaging, plus the memory-card roots people use instead.
     */
    private static final String[] RECEIVED_DIRS = {
        "C:/Data/Others/",
        "E:/Others/",
        "C:/Others/",
        "E:/Received files/",
        "C:/Data/Received files/",
        "C:/Data/Downloads/",
        "E:/Downloads/",
        "C:/Data/",
        "E:/Documents/",
        "C:/Documents/",
        "E:/"
    };

    private static final class Found {
        String path;
        String name;
        String folder;
        long modified;
    }

    private final Midlet midlet;
    private final Command openCommand;
    private final Command browseCommand;
    private final Command rescanCommand;
    private final Command upCommand;
    private final Vector paths = new Vector();
    private String currentPath = "";
    private boolean browsing;

    public ImportForm(Midlet midlet) {
        super("Import TXT", List.IMPLICIT);
        this.midlet = midlet;
        openCommand = new Command("Import", Command.OK, 1);
        browseCommand = new Command("Browse files", Command.SCREEN, 1);
        rescanCommand = new Command("Search again", Command.SCREEN, 2);
        upCommand = new Command("Back", Command.BACK, 1);
        addCommand(openCommand);
        addCommand(browseCommand);
        addCommand(rescanCommand);
        addCommand(upCommand);
        setCommandListener(this);
        findReceived();
    }

    // --- received files -----------------------------------------------------

    private void findReceived() {
        browsing = false;
        currentPath = "";
        deleteAll();
        paths.removeAllElements();
        setTitle("Import TXT - received");

        Vector found = new Vector();
        Hashtable seen = new Hashtable();
        for (int i = 0; i < RECEIVED_DIRS.length && found.size() < MAX_RESULTS; i++) {
            scanDirectory(RECEIVED_DIRS[i], found, seen);
        }
        sortByDate(found);

        if (found.size() == 0) {
            append("(no .txt found in the usual folders)", null);
            paths.addElement(null);
        } else {
            for (int i = 0; i < found.size() && i < MAX_RESULTS; i++) {
                Found item = (Found) found.elementAt(i);
                append(item.name + " · " + item.folder + " " + date(item.modified),
                        null);
                paths.addElement(item.path);
            }
        }
        append("Browse for a file…", null);
        paths.addElement(null);
    }

    private void scanDirectory(String directory, Vector found, Hashtable seen) {
        FileConnection fc = null;
        try {
            fc = (FileConnection) Connector.open("file:///" + directory,
                    Connector.READ);
            if (!fc.exists() || !fc.isDirectory()) {
                return;
            }
            Enumeration entries = fc.list();
            while (entries.hasMoreElements() && found.size() < MAX_RESULTS) {
                String name = (String) entries.nextElement();
                String lower = name.toLowerCase();
                if (name.endsWith("/") || !lower.endsWith(".txt")) {
                    continue;
                }
                String path = directory + name;
                if (seen.containsKey(path)) {
                    continue;
                }
                seen.put(path, path);
                Found item = new Found();
                item.path = path;
                item.name = name;
                item.folder = shortFolder(directory);
                item.modified = modified(path);
                found.addElement(item);
            }
        } catch (Throwable t) {
            // Folder missing or not readable: try the next candidate.
        } finally {
            close(fc);
        }
    }

    private static long modified(String path) {
        FileConnection fc = null;
        try {
            fc = (FileConnection) Connector.open("file:///" + path, Connector.READ);
            return fc.lastModified();
        } catch (Throwable t) {
            return 0;
        } finally {
            close(fc);
        }
    }

    private static String shortFolder(String directory) {
        String folder = directory;
        if (folder.endsWith("/")) {
            folder = folder.substring(0, folder.length() - 1);
        }
        if (folder.endsWith(":")) {
            return folder + "/";
        }
        int slash = folder.lastIndexOf('/');
        return slash < 0 ? folder : folder.substring(slash + 1);
    }

    private static String date(long modified) {
        if (modified <= 0) {
            return "";
        }
        java.util.Calendar cal = java.util.Calendar.getInstance();
        cal.setTime(new java.util.Date(modified));
        StringBuffer text = new StringBuffer();
        append2(text, cal.get(java.util.Calendar.DAY_OF_MONTH));
        text.append('/');
        append2(text, cal.get(java.util.Calendar.MONTH) + 1);
        text.append(' ');
        append2(text, cal.get(java.util.Calendar.HOUR_OF_DAY));
        text.append(':');
        append2(text, cal.get(java.util.Calendar.MINUTE));
        return text.toString();
    }

    private static void append2(StringBuffer text, int value) {
        if (value < 10) {
            text.append('0');
        }
        text.append(value);
    }

    private static void sortByDate(Vector found) {
        for (int i = 1; i < found.size(); i++) {
            Found item = (Found) found.elementAt(i);
            int j = i - 1;
            while (j >= 0 && ((Found) found.elementAt(j)).modified < item.modified) {
                found.setElementAt(found.elementAt(j), j + 1);
                j--;
            }
            found.setElementAt(item, j + 1);
        }
    }

    // --- drive browser ------------------------------------------------------

    private void loadRoots() {
        browsing = true;
        currentPath = "";
        deleteAll();
        paths.removeAllElements();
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
        paths.removeAllElements();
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
            paths.addElement(null);
        }
        for (int i = 0; i < files.size(); i++) {
            append((String) files.elementAt(i), null);
            paths.addElement(currentPath + (String) files.elementAt(i));
        }
        if (size() == 0) {
            append("(no .txt files here)", null);
            paths.addElement(null);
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
        } else if (c == browseCommand) {
            loadRoots();
        } else if (c == rescanCommand) {
            findReceived();
        }
    }

    private void openSelection() {
        int index = getSelectedIndex();
        if (index < 0 || index >= paths.size()) {
            return;
        }
        String name = getString(index);
        String path = (String) paths.elementAt(index);
        if (name.endsWith("/")) {
            currentPath = currentPath + name;
            listDirectory();
            return;
        }
        if (path != null) {
            importFile(path);
        } else if (name.startsWith("Browse")) {
            loadRoots();
        }
    }

    private void goUp() {
        if (!browsing) {
            midlet.showMainForm();
            return;
        }
        if (currentPath.length() == 0) {
            findReceived();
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

    // --- import -------------------------------------------------------------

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

    private static void close(FileConnection fc) {
        if (fc != null) {
            try {
                fc.close();
            } catch (Throwable ignored) {
            }
        }
    }
}
