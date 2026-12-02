package javax.microedition.io.file;

import java.io.IOException;
import java.io.InputStream;
import java.util.Enumeration;
import javax.microedition.io.StreamConnection;

/** Compile-time stub for the JSR-75 FileConnection API. */
public interface FileConnection extends StreamConnection {
    boolean isDirectory() throws IOException;

    Enumeration list() throws IOException;

    Enumeration list(String filter, boolean includeHidden) throws IOException;

    InputStream openInputStream() throws IOException;

    boolean exists() throws IOException;

    boolean canRead() throws IOException;

    String getName();

    String getPath();

    String getURL();

    long fileSize() throws IOException;

    long lastModified() throws IOException;
}
