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

public class Data {

    static final int MAX_USERS = 1000;
    static final int MAX_MEMBERS = 1000;
    static final int MAX_VISITS = 20000;
    static final int MAX_STAFF = 20000;
    static final int MAX_REVIEWS = 5000;

    static String[] userName = new String[MAX_USERS];
    static String[] userSalt = new String[MAX_USERS];
    static String[] userHash = new String[MAX_USERS];
    static String[] userRole = new String[MAX_USERS];
    static int[] userMember = new int[MAX_USERS];
    static int[] userFailed = new int[MAX_USERS];
    static long[] userLockedUntil = new long[MAX_USERS];
    static boolean[] userMustChange = new boolean[MAX_USERS];
    static int userCount = 0;

    static int[] memId = new int[MAX_MEMBERS];
    static String[] memName = new String[MAX_MEMBERS];
    static String[] memPhone = new String[MAX_MEMBERS];
    static int[] memTrainer = new int[MAX_MEMBERS];
    static LocalDate[] memExpiry = new LocalDate[MAX_MEMBERS];
    static double[] memPaid = new double[MAX_MEMBERS];
    static int memCount = 0;

    static int[] visitMember = new int[MAX_VISITS];
    static LocalDate[] visitDate = new LocalDate[MAX_VISITS];
    static int visitCount = 0;

    static int[] staffUser = new int[MAX_STAFF];
    static LocalDate[] staffDate = new LocalDate[MAX_STAFF];
    static String[] staffTime = new String[MAX_STAFF];
    static int staffCount = 0;

    static int[] revMember = new int[MAX_REVIEWS];
    static int[] revTrainer = new int[MAX_REVIEWS];
    static LocalDate[] revDate = new LocalDate[MAX_REVIEWS];
    static int[] revRating = new int[MAX_REVIEWS];
    static String[] revComment = new String[MAX_REVIEWS];
    static int revCount = 0;

    static int findUser(String name) {
        for (int i = 0; i < userCount; i++) {
            if (userName[i].equalsIgnoreCase(name)) {
                return i;
            }
        }
        return -1;
    }

    static int findMember(int id) {
        return binarySearch(memId, id, 0, memCount - 1);
    }

    static int binarySearch(int[] ids, int target, int low, int high) {
        if (low > high) {
            return -1;
        }
        int mid = (low + high) / 2;
        if (ids[mid] == target) {
            return mid;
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

    static void removeUserAt(int u) {
        int removedId = u + 1;
        for (int i = u; i < userCount - 1; i++) {
            userName[i] = userName[i + 1];
            userSalt[i] = userSalt[i + 1];
            userHash[i] = userHash[i + 1];
            userRole[i] = userRole[i + 1];
            userMember[i] = userMember[i + 1];
            userFailed[i] = userFailed[i + 1];
            userLockedUntil[i] = userLockedUntil[i + 1];
            userMustChange[i] = userMustChange[i + 1];
        }
        userCount--;
        userName[userCount] = null;
        userSalt[userCount] = null;
        userHash[userCount] = null;
        userRole[userCount] = null;
        userMember[userCount] = 0;
        userFailed[userCount] = 0;
        userLockedUntil[userCount] = 0;
        userMustChange[userCount] = false;
        for (int i = 0; i < memCount; i++) {
            if (memTrainer[i] > removedId) {
                memTrainer[i]--;
            }
        }
        for (int i = 0; i < staffCount; i++) {
            if (staffUser[i] > removedId) {
                staffUser[i]--;
            }
        }
        for (int i = 0; i < revCount; i++) {
            if (revTrainer[i] > removedId) {
                revTrainer[i]--;
            }
        }
    }

    static void removeMemberAt(int m) {
        for (int i = m; i < memCount - 1; i++) {
            memId[i] = memId[i + 1];
            memName[i] = memName[i + 1];
            memPhone[i] = memPhone[i + 1];
            memTrainer[i] = memTrainer[i + 1];
            memExpiry[i] = memExpiry[i + 1];
            memPaid[i] = memPaid[i + 1];
        }
        memCount--;
        memName[memCount] = null;
        memPhone[memCount] = null;
        memExpiry[memCount] = null;
        memId[memCount] = 0;
        memTrainer[memCount] = 0;
        memPaid[memCount] = 0;
    }

    static void removeVisitsOfMember(int memberId) {
        int k = 0;
        for (int i = 0; i < visitCount; i++) {
            if (visitMember[i] != memberId) {
                visitMember[k] = visitMember[i];
                visitDate[k] = visitDate[i];
                k++;
            }
        }
        for (int i = k; i < visitCount; i++) {
            visitDate[i] = null;
            visitMember[i] = 0;
        }
        visitCount = k;
    }

    static void removeStaffOfUser(int trainerUserId) {
        int k = 0;
        for (int i = 0; i < staffCount; i++) {
            if (staffUser[i] != trainerUserId) {
                staffUser[k] = staffUser[i];
                staffDate[k] = staffDate[i];
                staffTime[k] = staffTime[i];
                k++;
            }
        }
        for (int i = k; i < staffCount; i++) {
            staffDate[i] = null;
            staffTime[i] = null;
            staffUser[i] = 0;
        }
        staffCount = k;
    }

    static void removeReviews(int memberId, int trainerUserId) {
        int k = 0;
        for (int i = 0; i < revCount; i++) {
            boolean drop = (memberId != 0 && revMember[i] == memberId)
                    || (trainerUserId != 0 && revTrainer[i] == trainerUserId);
            if (!drop) {
                revMember[k] = revMember[i];
                revTrainer[k] = revTrainer[i];
                revDate[k] = revDate[i];
                revRating[k] = revRating[i];
                revComment[k] = revComment[i];
                k++;
            }
        }
        for (int i = k; i < revCount; i++) {
            revDate[i] = null;
            revComment[i] = null;
            revMember[i] = 0;
            revTrainer[i] = 0;
            revRating[i] = 0;
        }
        revCount = k;
    }

    static boolean load() {
        userCount = 0;
        memCount = 0;
        visitCount = 0;
        staffCount = 0;
        revCount = 0;
        List<String> u = readLines("users.txt");
        List<String> m = readLines("members.txt");
        List<String> v = readLines("visits.txt");
        List<String> st = readLines("staff.txt");
        List<String> rv = readLines("reviews.txt");
        if (u == null || m == null || v == null || st == null || rv == null) {
            return false;
        }
        loadUsers(u);
        loadMembers(m);
        loadVisits(v);
        loadStaff(st);
        loadReviews(rv);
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

    static boolean isTrainerId(int userId) {
        return userId >= 1 && userId <= userCount && userRole[userId - 1].equals("trainer");
    }

    static void loadStaff(List<String> lines) {
        for (String line : lines) {
            if (line.trim().isEmpty()) {
                continue;
            }
            String[] p = line.split("\\|", -1);
            try {
                if (p.length != 3 || staffCount >= MAX_STAFF) {
                    skipped("staff.txt");
                    continue;
                }
                int id = Integer.parseInt(p[0]);
                LocalDate date = LocalDate.parse(p[1]);
                if (!isTrainerId(id) || !p[2].matches("([01][0-9]|2[0-3]):[0-5][0-9]")) {
                    skipped("staff.txt");
                    continue;
                }
                staffUser[staffCount] = id;
                staffDate[staffCount] = date;
                staffTime[staffCount] = p[2];
                staffCount++;
            } catch (NumberFormatException e) {
                skipped("staff.txt");
            } catch (DateTimeParseException e) {
                skipped("staff.txt");
            }
        }
    }

    static void loadReviews(List<String> lines) {
        for (String line : lines) {
            if (line.trim().isEmpty()) {
                continue;
            }
            String[] p = line.split("\\|", -1);
            try {
                if (p.length != 5 || revCount >= MAX_REVIEWS) {
                    skipped("reviews.txt");
                    continue;
                }
                int member = Integer.parseInt(p[0]);
                int trainer = Integer.parseInt(p[1]);
                LocalDate date = LocalDate.parse(p[2]);
                int rating = Integer.parseInt(p[3]);
                if (findMember(member) == -1 || !isTrainerId(trainer) || rating < 1 || rating > 5
                        || Security.commentError(p[4]) != null) {
                    skipped("reviews.txt");
                    continue;
                }
                revMember[revCount] = member;
                revTrainer[revCount] = trainer;
                revDate[revCount] = date;
                revRating[revCount] = rating;
                revComment[revCount] = p[4];
                revCount++;
            } catch (NumberFormatException e) {
                skipped("reviews.txt");
            } catch (DateTimeParseException e) {
                skipped("reviews.txt");
            }
        }
    }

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

    static boolean saveStaff() {
        List<String> lines = new ArrayList<>();
        for (int i = 0; i < staffCount; i++) {
            lines.add(staffUser[i] + "|" + staffDate[i] + "|" + staffTime[i]);
        }
        return writeLines("staff.txt", lines);
    }

    static boolean saveReviews() {
        List<String> lines = new ArrayList<>();
        for (int i = 0; i < revCount; i++) {
            lines.add(revMember[i] + "|" + revTrainer[i] + "|" + revDate[i] + "|" + revRating[i] + "|" + revComment[i]);
        }
        return writeLines("reviews.txt", lines);
    }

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

    static void ownerOnly(File f) {
        f.setReadable(false, false);
        f.setReadable(true, true);
        f.setWritable(false, false);
        f.setWritable(true, true);
    }
}
