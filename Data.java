import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Data.java - where all the information lives, and how it is saved to and loaded from files.
 *
 * Simple arrays are used: index i in every user array is the same user, and index i in every
 * member array is the same member. Files are saved in the "data" folder:
 *    users.txt   members.txt   visits.txt   (and audit.log from Security.java)
 * No password is ever saved, only the salted hash.
 */
public class Data {

    static final int MAX_USERS = 1000;
    static final int MAX_MEMBERS = 1000;
    static final int MAX_VISITS = 20000;

    // ---------- User accounts ----------
    static String[] userName = new String[MAX_USERS];
    static String[] userSalt = new String[MAX_USERS];
    static String[] userHash = new String[MAX_USERS];
    static String[] userRole = new String[MAX_USERS];      // "owner", "trainer" or "member"
    static int[] userMember = new int[MAX_USERS];          // member ID if the role is "member", else 0
    static int[] userFailed = new int[MAX_USERS];          // wrong passwords in a row
    static long[] userLockedUntil = new long[MAX_USERS];   // time (milliseconds) when the lock ends
    static boolean[] userMustChange = new boolean[MAX_USERS];   // has to choose a new password
    static int userCount = 0;

    // ---------- Members ----------
    static int[] memId = new int[MAX_MEMBERS];             // always increasing, so binary search works
    static String[] memName = new String[MAX_MEMBERS];
    static String[] memPhone = new String[MAX_MEMBERS];
    static int[] memTrainer = new int[MAX_MEMBERS];        // user ID of the trainer (user index + 1)
    static LocalDate[] memExpiry = new LocalDate[MAX_MEMBERS];   // valid THROUGH this day
    static double[] memPaid = new double[MAX_MEMBERS];     // last payment
    static int memCount = 0;

    // ---------- Visits (attendance) ----------
    static int[] visitMember = new int[MAX_VISITS];
    static LocalDate[] visitDate = new LocalDate[MAX_VISITS];
    static int visitCount = 0;

    // =====================================================================
    //  Searching
    // =====================================================================

    /** Loop through the users to find a username (not case sensitive). Returns the index or -1. */
    static int findUser(String name) {
        for (int i = 0; i < userCount; i++) {
            if (userName[i].equalsIgnoreCase(name)) {
                return i;
            }
        }
        return -1;
    }

    /** Index of the member with this ID, or -1. Uses the recursive binary search below. */
    static int findMember(int id) {
        return binarySearch(memId, id, 0, memCount - 1);
    }

    /** Recursion: look in the middle, then search only the left or the right half. */
    static int binarySearch(int[] ids, int target, int low, int high) {
        if (low > high) {
            return -1;                       // base case: not found
        }
        int mid = (low + high) / 2;
        if (ids[mid] == target) {
            return mid;                      // base case: found
        } else if (target < ids[mid]) {
            return binarySearch(ids, target, low, mid - 1);
        } else {
            return binarySearch(ids, target, mid + 1, high);
        }
    }

    static String status(int memberIndex) {
        if (memExpiry[memberIndex].isBefore(LocalDate.now())) {
            return "EXPIRED";
        }
        return "ACTIVE";
    }

    /** Adds a user in memory. Returns the new user's index. */
    static int addUser(String name, String salt, String hash, String role, int memberId, boolean mustChange) {
        int u = userCount;
        userName[u] = name;
        userSalt[u] = salt;
        userHash[u] = hash;
        userRole[u] = role;
        userMember[u] = memberId;
        userFailed[u] = 0;
        userLockedUntil[u] = 0;
        userMustChange[u] = mustChange;
        userCount++;
        return u;
    }

    // =====================================================================
    //  Loading. Every line is checked, so a damaged or edited file cannot crash the program.
    // =====================================================================

    /** Returns false only if a data file exists but cannot be read. */
    static boolean load() {
        userCount = 0;
        memCount = 0;
        visitCount = 0;
        List<String> u = readLines("users.txt");
        List<String> m = readLines("members.txt");
        List<String> v = readLines("visits.txt");
        if (u == null || m == null || v == null) {
            return false;
        }
        loadUsers(u);
        loadMembers(m);
        loadVisits(v);
        return true;
    }

    static void skipped(String file) {
        Security.audit("DATA_WARNING a damaged line was skipped in " + file);
    }

    static void loadUsers(List<String> lines) {
        for (String line : lines) {
            if (line.trim().isEmpty()) {
                continue;
            }
            String[] p = line.split("\\|", -1);
            try {
                boolean ok = p.length == 8 && userCount < MAX_USERS
                        && Security.usernameError(p[0]) == null && findUser(p[0]) == -1
                        && p[1].matches("[0-9a-f]{32}") && p[2].matches("[0-9a-f]{64}")
                        && (p[3].equals("owner") || p[3].equals("trainer") || p[3].equals("member"))
                        && (p[7].equals("true") || p[7].equals("false"));
                int memberId = Integer.parseInt(p[4]);
                int failed = Integer.parseInt(p[5]);
                long lockedUntil = Long.parseLong(p[6]);
                if (!ok || memberId < 0 || failed < 0) {
                    skipped("users.txt");
                    continue;
                }
                int u = addUser(p[0], p[1], p[2], p[3], memberId, p[7].equals("true"));
                userFailed[u] = failed;
                userLockedUntil[u] = lockedUntil;
            } catch (NumberFormatException e) {
                skipped("users.txt");
            } catch (ArrayIndexOutOfBoundsException e) {
                skipped("users.txt");
            }
        }
    }

    static void loadMembers(List<String> lines) {
        for (String line : lines) {
            if (line.trim().isEmpty()) {
                continue;
            }
            String[] p = line.split("\\|", -1);
            try {
                if (p.length != 6 || memCount >= MAX_MEMBERS) {
                    skipped("members.txt");
                    continue;
                }
                int id = Integer.parseInt(p[0]);
                int trainer = Integer.parseInt(p[3]);
                LocalDate expiry = LocalDate.parse(p[4]);
                double paid = Double.parseDouble(p[5]);
                boolean trainerOk = trainer >= 1 && trainer <= userCount && userRole[trainer - 1].equals("trainer");
                boolean orderOk = memCount == 0 || id > memId[memCount - 1];
                if (id < 1 || !orderOk || !trainerOk || Security.nameError(p[1]) != null
                        || Security.phoneError(p[2]) != null || Double.isNaN(paid) || paid < 0) {
                    skipped("members.txt");
                    continue;
                }
                memId[memCount] = id;
                memName[memCount] = p[1];
                memPhone[memCount] = p[2];
                memTrainer[memCount] = trainer;
                memExpiry[memCount] = expiry;
                memPaid[memCount] = paid;
                memCount++;
            } catch (NumberFormatException e) {
                skipped("members.txt");
            } catch (DateTimeParseException e) {
                skipped("members.txt");
            }
        }
    }

    static void loadVisits(List<String> lines) {
        for (String line : lines) {
            if (line.trim().isEmpty()) {
                continue;
            }
            String[] p = line.split("\\|", -1);
            try {
                if (p.length != 2 || visitCount >= MAX_VISITS) {
                    skipped("visits.txt");
                    continue;
                }
                int id = Integer.parseInt(p[0]);
                LocalDate date = LocalDate.parse(p[1]);
                if (findMember(id) == -1) {
                    skipped("visits.txt");
                    continue;
                }
                visitMember[visitCount] = id;
                visitDate[visitCount] = date;
                visitCount++;
            } catch (NumberFormatException e) {
                skipped("visits.txt");
            } catch (DateTimeParseException e) {
                skipped("visits.txt");
            }
        }
    }

    // =====================================================================
    //  Saving
    // =====================================================================

    static boolean saveUsers() {
        List<String> lines = new ArrayList<>();
        for (int i = 0; i < userCount; i++) {
            lines.add(userName[i] + "|" + userSalt[i] + "|" + userHash[i] + "|" + userRole[i] + "|"
                    + userMember[i] + "|" + userFailed[i] + "|" + userLockedUntil[i] + "|" + userMustChange[i]);
        }
        return writeLines("users.txt", lines);
    }

    static boolean saveMembers() {
        List<String> lines = new ArrayList<>();
        for (int i = 0; i < memCount; i++) {
            lines.add(memId[i] + "|" + memName[i] + "|" + memPhone[i] + "|" + memTrainer[i] + "|"
                    + memExpiry[i] + "|" + String.format(Locale.ROOT, "%.2f", memPaid[i]));
        }
        return writeLines("members.txt", lines);
    }

    static boolean saveVisits() {
        List<String> lines = new ArrayList<>();
        for (int i = 0; i < visitCount; i++) {
            lines.add(visitMember[i] + "|" + visitDate[i]);
        }
        return writeLines("visits.txt", lines);
    }

    // ---------- File helpers ----------

    /** All lines of a data file. Empty list if the file does not exist yet, null if it cannot be read. */
    static List<String> readLines(String fileName) {
        Path p = Paths.get(Security.DATA_DIR, fileName);
        if (!Files.exists(p)) {
            return new ArrayList<>();
        }
        try {
            return Files.readAllLines(p, StandardCharsets.UTF_8);
        } catch (IOException e) {
            return null;
        }
    }

    /** Writes to a temporary file first and then swaps it in, so a crash cannot leave half a file. */
    static boolean writeLines(String fileName, List<String> lines) {
        try {
            Files.createDirectories(Paths.get(Security.DATA_DIR));
            Path target = Paths.get(Security.DATA_DIR, fileName);
            Path temp = Paths.get(Security.DATA_DIR, fileName + ".tmp");
            Files.write(temp, lines, StandardCharsets.UTF_8);
            ownerOnly(temp.toFile());
            try {
                Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING);
            }
            return true;
        } catch (IOException e) {
            Security.audit("DATA_ERROR could not write " + fileName);
            return false;
        }
    }

    /** Only the person running the program may read or change the file (works on Linux and Mac). */
    static void ownerOnly(File f) {
        f.setReadable(false, false);
        f.setReadable(true, true);
        f.setWritable(false, false);
        f.setWritable(true, true);
    }
}
