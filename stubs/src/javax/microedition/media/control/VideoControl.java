package javax.microedition.media.control;

import javax.microedition.media.Control;
import javax.microedition.media.MediaException;

/**
 * Compile-time stub for the MMAPI 1.1 VideoControl interface.
 *
 * The device runtime provides the real implementation; this class only lets
 * javac type-check the QR camera code without the Nokia/WTK SDK installed.
 * It is never packaged into the MIDlet.
 */
public interface VideoControl extends Control {
    int USE_GUI_PRIMITIVE = 0;
    int USE_DIRECT_VIDEO = 1;

    Object initDisplayMode(int mode, Object arg);

    void setDisplayLocation(int x, int y);

    void setDisplayFullScreen(boolean fullScreenMode) throws MediaException;

    void setVisible(boolean visible) throws MediaException;

    byte[] getSnapshot(String imageType) throws MediaException;

    int getDisplayWidth();

    int getDisplayHeight();

    int getSourceWidth();

    int getSourceHeight();
}
