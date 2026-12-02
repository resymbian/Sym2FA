package hotpants.qr;

import hotpants.Midlet;
import hotpants.Otp;
import hotpants.OtpUriParser;
import javax.microedition.lcdui.Alert;
import javax.microedition.lcdui.AlertType;
import javax.microedition.lcdui.Display;

public class QRCodeParser implements Runnable {
    private final Midlet midlet;
    private final String result;

    public QRCodeParser(String result, Midlet midlet) {
        this.result = result;
        this.midlet = midlet;
    }

    public void parse() {
        if (result == null) {
            Display.getDisplay(midlet).setCurrent(getWarning("No QR code detected"), midlet.getScanForm());
            return;
        }
        Otp res = getOtp();
        if (res == null) {
            Display.getDisplay(midlet).setCurrent(getWarning("QR code did not contain valid OTP info"), midlet.getMainForm());
            return;
        }
        midlet.addEntry(res);
        Display.getDisplay(midlet).setCurrent(new Alert(res.getLabel(), "Import successful", null, AlertType.INFO), midlet.getMainForm());
    }

    public Otp getOtp() {
        System.out.print("Getting otp from scan result...");
        try {
            return OtpUriParser.parse(result);
        } catch (IllegalArgumentException e) {
            Display.getDisplay(midlet).setCurrent(
                    getWarning("Invalid OTP info: " + e.getMessage()), midlet.getMainForm());
        }
        return null;
    }

    private Alert getWarning(String text) {
        return new Alert("QR Code scan", text, null, AlertType.WARNING);
    }

    public void run() {
        parse();
    }
}
