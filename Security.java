import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.List;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

public class Security {

    static final int MAX_ATTEMPTS = 3;
    static final long LOCK_MINUTES = 15;
    static final int MIN_PASSWORD_LENGTH = 8;
    static final int MAX_PASSWORD_LENGTH = 64;
    static final int HASH_ITERATIONS = 120000;
    static long sessionLimitMillis = 5 * 60 * 1000;
    static final String DATA_DIR = "data";

    static final SecureRandom random = new SecureRandom();
    static final DateTimeFormatter STAMP = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    static final String[] COMMON_PASSWORDS = {
            "password1", "password123", "12345678", "123456789", "qwerty123", "iloveyou1",
            "admin123", "letmein123", "welcome1", "abc12345", "gymtrack1", "gym12345"
    };

    static String newSalt() {
        byte[] bytes = new byte[16];
        random.nextBytes(bytes);
        return toHex(bytes);
    }

    static String hashPassword(String salt, String password) {
        try {
            PBEKeySpec spec = new PBEKeySpec(password.toCharArray(), salt.getBytes(StandardCharsets.UTF_8),
                    HASH_ITERATIONS, 256);
            SecretKeyFactory factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256");
            byte[] bytes = factory.generateSecret(spec).getEncoded();
            spec.clearPassword();
            return toHex(bytes);
        } catch (Exception e) {

            System.out.println("Internal security error. The program will close.");
            System.exit(1);
            return "";
        }
    }

    static boolean passwordMatches(String salt, String storedHash, String password) {
        byte[] a = hashPassword(salt, password).getBytes(StandardCharsets.UTF_8);
        byte[] b = storedHash.getBytes(StandardCharsets.UTF_8);
        return MessageDigest.isEqual(a, b);
    }

    static void burnTime(String password) {
        hashPassword("00000000000000000000000000000000", password);
    }

    static String toHex(byte[] bytes) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < bytes.length; i++) {
            sb.append(String.format("%02x", bytes[i]));
        }
        return sb.toString();
    }

    static String generateTempPassword() {
        String letters = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnpqrstuvwxyz";
        String digits = "23456789";
        String all = letters + digits;
        char[] chars = new char[12];
        for (int i = 0; i < chars.length; i++) {
            chars[i] = all.charAt(random.nextInt(all.length()));
        }
        chars[0] = letters.charAt(random.nextInt(letters.length()));
        chars[1] = digits.charAt(random.nextInt(digits.length()));
        return new String(chars);
    }

    static String usernameError(String u) {
        if (u == null || u.length() < 3 || u.length() > 20) {
            return "The username must be 3 to 20 characters.";
        }
        for (int i = 0; i < u.length(); i++) {
            char c = u.charAt(i);
            boolean ok = (c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z') || (c >= '0' && c <= '9');
            if (!ok) {
                return "The username can only contain English letters and digits.";
            }
        }
        return null;
    }

    static String nameError(String name) {
        if (name == null || name.length() < 2 || name.length() > 40) {
            return "The name must be 2 to 40 characters.";
        }
        boolean hasLetter = false;
        for (int i = 0; i < name.length(); i++) {
            char c = name.charAt(i);
            if (Character.isLetter(c)) {
                hasLetter = true;
            } else if (c != ' ' && c != '-' && c != '\'') {
                return "The name can only contain letters, spaces, hyphens and apostrophes.";
            }
        }
        if (!hasLetter) {
            return "The name must contain letters.";
        }
        return null;
    }

    static String commentError(String text) {
        if (text == null || text.length() < 3 || text.length() > 500) {
            return "The comment must be 3 to 500 characters.";
        }
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            boolean ok = Character.isLetterOrDigit(c) || c == ' ' || ".,!?'-:;()".indexOf(c) != -1;
            if (!ok) {
                return "The comment can only contain letters, digits, spaces and . , ! ? ' - : ; ( )";
            }
        }
        return null;
    }

    static String phoneError(String phone) {
        String message = "The phone must be 11 digits and start with 010, 011, 012 or 015.";
        if (phone == null || phone.length() != 11) {
            return message;
        }
        for (int i = 0; i < phone.length(); i++) {
            char c = phone.charAt(i);
            if (c < '0' || c > '9') {
                return message;
            }
        }
        if (!(phone.startsWith("010") || phone.startsWith("011") || phone.startsWith("012")
                || phone.startsWith("015"))) {
            return message;
        }
        return null;
    }

    static String passwordError(String password, String username) {
        if (password == null || password.length() < MIN_PASSWORD_LENGTH || password.length() > MAX_PASSWORD_LENGTH) {
            return "The password must be " + MIN_PASSWORD_LENGTH + " to " + MAX_PASSWORD_LENGTH + " characters.";
        }
        boolean hasLetter = false;
        boolean hasDigit = false;
        for (int i = 0; i < password.length(); i++) {
            char c = password.charAt(i);
            if (Character.isLetter(c)) {
                hasLetter = true;
            }
            if (Character.isDigit(c)) {
                hasDigit = true;
            }
        }
        if (!hasLetter || !hasDigit) {
            return "The password needs at least one letter and one digit.";
        }
        if (username != null && username.length() >= 3 && password.toLowerCase().contains(username.toLowerCase())) {
            return "The password cannot contain the username.";
        }
        for (int i = 0; i < COMMON_PASSWORDS.length; i++) {
            if (password.equalsIgnoreCase(COMMON_PASSWORDS[i])) {
                return "That password is too common. Choose another one.";
            }
        }
        return null;
    }

    static double parseMoney(String text) {
        try {
            double amount = Double.parseDouble(text.trim());
            if (Double.isNaN(amount) || Double.isInfinite(amount) || amount <= 0 || amount > 100000) {
                return -1;
            }
            return Math.round(amount * 100) / 100.0;
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    static LocalDate parseDate(String text) {
        try {
            LocalDate date = LocalDate.parse(text.trim());
            if (date.isAfter(LocalDate.now())) {
                return null;
            }
            return date;
        } catch (DateTimeParseException e) {
            return null;
        }
    }

    static String cleanForLog(String s) {
        if (s == null) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < s.length() && i < 30; i++) {
            char c = s.charAt(i);
            boolean ok = (c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z') || (c >= '0' && c <= '9')
                    || c == '_' || c == '-' || c == '.';
            sb.append(ok ? c : '?');
        }
        return sb.toString();
    }

    static void audit(String event) {
        try {
            Files.createDirectories(Paths.get(DATA_DIR));
            String line = LocalDateTime.now().format(STAMP) + " | " + event + System.lineSeparator();
            java.io.File file = new java.io.File(DATA_DIR, "audit.log");
            boolean isNew = !file.exists();
            Files.write(file.toPath(), line.getBytes(StandardCharsets.UTF_8),
                    StandardOpenOption.CREATE, StandardOpenOption.APPEND);
            if (isNew) {
                Data.ownerOnly(file);
            }
        } catch (IOException e) {

        }
    }

    static String[] recentAudit(int n) {
        try {
            Path p = Paths.get(DATA_DIR, "audit.log");
            if (!Files.exists(p)) {
                return new String[0];
            }
            List<String> all = Files.readAllLines(p, StandardCharsets.UTF_8);
            int from = Math.max(0, all.size() - n);
            return all.subList(from, all.size()).toArray(new String[0]);
        } catch (IOException e) {
            return new String[0];
        }
    }
}
