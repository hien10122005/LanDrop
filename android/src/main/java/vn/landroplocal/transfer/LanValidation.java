package vn.landroplocal.transfer;

public final class LanValidation {
    private LanValidation() {}

    public static boolean validPrivateHost(String ip) {
        if (ip == null) return false;
        if (!ip.matches("[0-9]{1,3}(\\.[0-9]{1,3}){3}")) return false;
        String[] parts = ip.split("\\.");
        for (String p : parts) {
            int val = Integer.parseInt(p);
            if (val > 255 || (p.length() > 1 && p.startsWith("0"))) return false;
        }
        int first = Integer.parseInt(parts[0]);
        int second = Integer.parseInt(parts[1]);
        return first == 10
            || (first == 192 && second == 168)
            || (first == 172 && second >= 16 && second <= 31);
    }

    // Validated by android/check-qr.py and test_android_client.py
    public static boolean valid(String s, boolean qr) {
        if (s == null || !s.matches("http://[0-9]{1,3}(\\.[0-9]{1,3}){3}:8875" + (qr ? "/?#[A-Za-z0-9_-]{32}\\.[a-f0-9]{64}" : ""))) {
            return false;
        }
        String ip = s.substring(7, s.indexOf(':', 7));
        return validPrivateHost(ip);
    }

    // Direct phone-to-phone peer QR over trusted Wi-Fi or Hotspot
    public static boolean validPeerQr(String s) {
        if (s == null || !s.matches("http://[0-9]{1,3}(\\.[0-9]{1,3}){3}:8875/?#[A-Za-z0-9_-]{32}\\.lan")) {
            return false;
        }
        String ip = s.substring(7, s.indexOf(':', 7));
        return validPrivateHost(ip);
    }

    public static boolean validScanLink(String s) {
        return valid(s, true) || validPeerQr(s);
    }
}
