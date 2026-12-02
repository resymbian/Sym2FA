package javax.microedition.amms.control.camera;

import javax.microedition.media.Control;

/** Compile-time stub for the JSR-234 camera zoom control. */
public interface ZoomControl extends Control {
    int NEXT = 1;
    int PREVIOUS = 2;

    int getMaxOpticalZoom();

    int getOpticalZoom();

    void setOpticalZoom(int zoom);

    int getMaxDigitalZoom();

    int getDigitalZoom();

    void setDigitalZoom(int zoom);
}
