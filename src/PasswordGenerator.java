import java.security.SecureRandom;

public class PasswordGenerator {
    private static final String UPPER   = "ABCDEFGHIJKLMNOPQRSTUVWXYZ";
    private static final String LOWER   = "abcdefghijklmnopqrstuvwxyz";
    private static final String DIGITS  = "0123456789";
    private static final String SYMBOLS = "!@#$%^&*()-_=+[]{}|;:,.<>?";

    private static final SecureRandom RANDOM = new SecureRandom();

    /**
     * Generate a random password with the given settings.
     */
    public static String generate(int length, boolean useUpper, boolean useLower,
                                  boolean useDigits, boolean useSymbols) {
        StringBuilder pool = new StringBuilder();
        StringBuilder required = new StringBuilder();

        if (useUpper)   { pool.append(UPPER);   required.append(UPPER.charAt(RANDOM.nextInt(UPPER.length()))); }
        if (useLower)   { pool.append(LOWER);   required.append(LOWER.charAt(RANDOM.nextInt(LOWER.length()))); }
        if (useDigits)  { pool.append(DIGITS);  required.append(DIGITS.charAt(RANDOM.nextInt(DIGITS.length()))); }
        if (useSymbols) { pool.append(SYMBOLS); required.append(SYMBOLS.charAt(RANDOM.nextInt(SYMBOLS.length()))); }

        if (pool.isEmpty()) pool.append(LOWER);

        String poolStr = pool.toString();
        StringBuilder password = new StringBuilder(required);

        for (int i = required.length(); i < length; i++) {
            password.append(poolStr.charAt(RANDOM.nextInt(poolStr.length())));
        }

        // Shuffle
        char[] chars = password.toString().toCharArray();
        for (int i = chars.length - 1; i > 0; i--) {
            int j = RANDOM.nextInt(i + 1);
            char tmp = chars[i]; chars[i] = chars[j]; chars[j] = tmp;
        }

        return new String(chars);
    }

    /** Estimate password strength: 0=Weak, 1=Fair, 2=Strong, 3=Very Strong */
    public static int strengthScore(String password) {
        int score = 0;
        if (password.length() >= 12) score++;
        if (password.length() >= 16) score++;
        if (password.matches(".*[A-Z].*") && password.matches(".*[a-z].*")) score++;
        if (password.matches(".*\\d.*")) score++;
        if (password.matches(".*[!@#$%^&*()\\-_=+\\[\\]{}|;:,.<>?].*")) score++;
        return Math.min(score / 2, 3);
    }

    public static String strengthLabel(String password) {
        return switch (strengthScore(password)) {
            case 0 -> "Weak";
            case 1 -> "Fair";
            case 2 -> "Strong";
            default -> "Very Strong";
        };
    }
}
