package hotpants;

import java.io.UnsupportedEncodingException;
import java.util.Hashtable;

/**
 * Parses an otpauth:// URI into a Hotpants entry.
 *
 * The URI format is the one used by Google Authenticator and the sym2fa web
 * exporter:
 *
 *   otpauth://totp/Issuer:account?secret=BASE32&issuer=Issuer
 *       &algorithm=SHA1&digits=6&period=30
 *   otpauth://hotp/Issuer:account?secret=BASE32&issuer=Issuer
 *       &algorithm=SHA1&digits=6&counter=0
 *
 * Only SHA1 is supported by the bundled generator, so entries that ask for
 * another algorithm are rejected instead of silently producing wrong codes.
 */
public final class OtpUriParser {
    private OtpUriParser() {
    }

    public static Otp parse(String uri) throws IllegalArgumentException {
        if (uri == null) {
            throw new IllegalArgumentException("empty line");
        }
        String value = uri.trim();
        if (!startsWithIgnoreCase(value, "otpauth://")) {
            throw new IllegalArgumentException("not an otpauth:// URI");
        }

        int typeEnd = value.indexOf('/', 10);
        if (typeEnd < 0) {
            throw new IllegalArgumentException("missing label");
        }
        String type = value.substring(10, typeEnd);
        int queryStart = value.indexOf('?', typeEnd);
        if (queryStart < 0) {
            queryStart = value.length();
        }
        String rawLabel = value.substring(typeEnd + 1, queryStart);
        String query = queryStart < value.length() ? value.substring(queryStart + 1) : "";

        Hashtable params = parseQuery(query);
        String secret = normalizeSecret((String) params.get("secret"));
        if (secret.length() == 0) {
            throw new IllegalArgumentException("missing secret");
        }

        String algorithm = (String) params.get("algorithm");
        if (algorithm != null && algorithm.length() > 0
                && !algorithm.equalsIgnoreCase("SHA1")) {
            throw new IllegalArgumentException("unsupported algorithm " + algorithm);
        }

        int digits = parseInt((String) params.get("digits"), 6);
        if (digits != 6 && digits != 8) {
            throw new IllegalArgumentException("only 6 or 8 digits are supported");
        }

        String issuer = decode((String) params.get("issuer"));
        String label = buildLabel(decode(rawLabel), issuer);
        if (label.length() == 0) {
            label = "Unnamed";
        }

        if (type.equalsIgnoreCase("hotp")) {
            int counter = parseInt((String) params.get("counter"), 0);
            if (counter < 0) {
                throw new IllegalArgumentException("negative counter");
            }
            HotpEntry hotp = new HotpEntry(label);
            hotp.setSecret(secret);
            hotp.setCounter(counter);
            return hotp;
        }
        if (!type.equalsIgnoreCase("totp")) {
            throw new IllegalArgumentException("unknown OTP type " + type);
        }

        int period = parseInt((String) params.get("period"), 30);
        if (period < 1 || period > 255) {
            throw new IllegalArgumentException("period out of range");
        }
        TotpEntry totp = new TotpEntry(label);
        totp.setSecret(secret);
        totp.setRefreshSeconds((byte) period);
        totp.setDigitCount((byte) digits);
        return totp;
    }

    private static Hashtable parseQuery(String query) {
        Hashtable params = new Hashtable();
        int start = 0;
        while (start <= query.length()) {
            int amp = query.indexOf('&', start);
            if (amp < 0) {
                amp = query.length();
            }
            String pair = query.substring(start, amp);
            int eq = pair.indexOf('=');
            if (eq > 0) {
                String key = decode(pair.substring(0, eq));
                String val = decode(pair.substring(eq + 1));
                params.put(key, val);
            }
            if (amp >= query.length()) {
                break;
            }
            start = amp + 1;
        }
        return params;
    }

    private static String buildLabel(String label, String issuer) {
        if (issuer == null || issuer.length() == 0) {
            return label;
        }
        if (label.length() == 0) {
            return issuer;
        }
        if (label.indexOf(':') < 0) {
            return issuer + ": " + label;
        }
        return label;
    }

    private static String normalizeSecret(String secret) {
        if (secret == null) {
            return "";
        }
        StringBuffer out = new StringBuffer(secret.length());
        for (int i = 0; i < secret.length(); i++) {
            char c = secret.charAt(i);
            if (c == ' ' || c == '=' || c == '-') {
                continue;
            }
            c = Character.toUpperCase(c);
            if (c >= 'A' && c <= 'Z' || c >= '2' && c <= '7') {
                out.append(c);
            } else {
                throw new IllegalArgumentException("secret is not base32");
            }
        }
        return out.toString();
    }

    private static int parseInt(String value, int fallback) {
        if (value == null || value.length() == 0) {
            return fallback;
        }
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("invalid number " + value);
        }
    }

    private static String decode(String value) {
        if (value == null) {
            return "";
        }
        // otpauth URIs use percent encoding; '+' is a literal plus, not a space.
        if (value.indexOf('%') < 0) {
            return value;
        }
        byte[] bytes = new byte[value.length()];
        int length = 0;
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (c == '%' && i + 2 < value.length()) {
                int hi = Character.digit(value.charAt(i + 1), 16);
                int lo = Character.digit(value.charAt(i + 2), 16);
                if (hi >= 0 && lo >= 0) {
                    bytes[length++] = (byte) ((hi << 4) + lo);
                    i += 2;
                    continue;
                }
            }
            if (c < 0x80) {
                bytes[length++] = (byte) c;
            } else {
                // Keep non-ASCII characters readable even if they were not
                // percent encoded by a hand-written URI.
                byte[] encoded = utf8(c);
                System.arraycopy(encoded, 0, bytes, length, encoded.length);
                length += encoded.length;
            }
        }
        try {
            return new String(bytes, 0, length, "UTF-8");
        } catch (UnsupportedEncodingException e) {
            return new String(bytes, 0, length);
        }
    }

    private static byte[] utf8(char c) {
        if (c < 0x800) {
            return new byte[]{(byte) (0xC0 | (c >> 6)), (byte) (0x80 | (c & 0x3F))};
        }
        return new byte[]{(byte) (0xE0 | (c >> 12)),
                (byte) (0x80 | ((c >> 6) & 0x3F)),
                (byte) (0x80 | (c & 0x3F))};
    }

    private static boolean startsWithIgnoreCase(String value, String prefix) {
        return value.length() >= prefix.length()
                && value.substring(0, prefix.length()).equalsIgnoreCase(prefix);
    }
}
