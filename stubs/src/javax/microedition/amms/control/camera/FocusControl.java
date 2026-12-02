package javax.microedition.amms.control.camera;

import javax.microedition.media.Control;
import javax.microedition.media.MediaException;

/** Compile-time stub for the JSR-234 camera focus control. */
public interface FocusControl extends Control {
    int AUTO = 1;
    int AUTO_LOCK = 2;
    int INFINITY = 3;
    int MACRO = 4;
    int NEXT = 5;
    int PREVIOUS = 6;

    int getFocus() throws MediaException;

    void setFocus(int focus) throws MediaException;

    boolean isAutoFocusSupported();

    boolean isMacroSupported();

    boolean getMacro() throws MediaException;

    void setMacro(boolean enable) throws MediaException;
}
