package javax.microedition.amms.control.camera;

import javax.microedition.media.Control;
import javax.microedition.media.MediaException;

/** Compile-time stub for the JSR-234 camera exposure control. */
public interface ExposureControl extends Control {
    String[] getSupportedLightMeterings();

    String getLightMetering();

    void setLightMetering(String metering);

    int[] getSupportedISOs();

    int getISO();

    void setISO(int iso) throws MediaException;
}
