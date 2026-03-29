import java.io.*;
import java.nio.file.*;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

public class MasterAuth {
    private static final String AUTH_FILE    = "data/master.auth";
    private static final String LOCKOUT_FILE = "data/lockout.dat";
    private static final int    MAX_ATTEMPTS = 5;
    private static final long   LOCKOUT_MS   = 30_000; // 30 seconds

    public static String hash(String password) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] bytes = md.digest(password.getBytes());
            return HexFormat.of().formatHex(bytes);
        } catch (NoSuchAlgorithmException e) {
            throw new RuntimeException("SHA-256 not available", e);
        }
    }

    public static boolean isSetup() {
        return Files.exists(Paths.get(AUTH_FILE));
    }

    public static void setup(String masterPassword) throws IOException {
        Files.createDirectories(Paths.get("data"));
        Files.writeString(Paths.get(AUTH_FILE), hash(masterPassword));
    }

    public static void changeMaster(String newPassword) throws IOException {
        setup(newPassword);
    }

    public static int getFailedAttempts() {
        try {
            String[] parts = readLockoutData();
            return Integer.parseInt(parts[0]);
        } catch (Exception e) { return 0; }
    }

    public static boolean isLockedOut() {
        try {
            String[] parts = readLockoutData();
            int attempts = Integer.parseInt(parts[0]);
            long lockedAt = Long.parseLong(parts[1]);
            if (attempts >= MAX_ATTEMPTS) {
                long elapsed = System.currentTimeMillis() - lockedAt;
                if (elapsed < LOCKOUT_MS) return true;
                resetAttempts();
            }
        } catch (Exception ignored) {}
        return false;
    }

    public static long lockoutSecondsRemaining() {
        try {
            String[] parts = readLockoutData();
            int attempts = Integer.parseInt(parts[0]);
            long lockedAt = Long.parseLong(parts[1]);
            if (attempts >= MAX_ATTEMPTS) {
                long elapsed = System.currentTimeMillis() - lockedAt;
                long remaining = (LOCKOUT_MS - elapsed) / 1000;
                return Math.max(0, remaining);
            }
        } catch (Exception ignored) {}
        return 0;
    }

    public static boolean verify(String masterPassword) {
        try {
            String stored = Files.readString(Paths.get(AUTH_FILE)).trim();
            if (stored.equals(hash(masterPassword))) {
                resetAttempts();
                return true;
            } else {
                recordFailedAttempt();
                return false;
            }
        } catch (IOException e) { return false; }
    }

    public static int getMaxAttempts() { return MAX_ATTEMPTS; }

    private static String[] readLockoutData() throws IOException {
        String data = Files.readString(Paths.get(LOCKOUT_FILE)).trim();
        return data.split(",");
    }

    private static void recordFailedAttempt() {
        try {
            int attempts = getFailedAttempts() + 1;
            long now = System.currentTimeMillis();
            Files.createDirectories(Paths.get("data"));
            Files.writeString(Paths.get(LOCKOUT_FILE), attempts + "," + now);
        } catch (IOException ignored) {}
    }

    private static void resetAttempts() {
        try { Files.deleteIfExists(Paths.get(LOCKOUT_FILE)); }
        catch (IOException ignored) {}
    }
}