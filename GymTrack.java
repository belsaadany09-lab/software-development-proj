import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.Scanner;

/**
 * GymTrack - gym membership and attendance manager (CN4001 project, Milestone 2).
 *
 * Roles:  owner   - registers members, records renewals, sees everything
 *         trainer - checks in and looks up ONLY their own assigned members
 *         member  - sees only their own expiry date and visits
 *
 * Everything is kept in simple arrays (no classes), and data is stored in memory only.
 */
public class GymTrack {

    // ---------- Settings ----------
    static final int MAX = 100;               // maximum users / members / attendance records
    static final int MAX_ATTEMPTS = 3;        // failed logins before the account is locked
    static final long LOCK_MINUTES = 15;      // how long the account stays locked
    static final int MIN_PASSWORD_LENGTH = 8;

    static Scanner input = new Scanner(System.in);
    static SecureRandom random = new SecureRandom();

    // ---------- User accounts (parallel arrays: index i is one user) ----------
    static String[] userName = new String[MAX];
    static String[] userSalt = new String[MAX];
    static String[] userHash = new String[MAX];     // we never store the real password
    static String[] userRole = new String[MAX];     // "owner", "trainer" or "member"
    static int[] userMember = new int[MAX];         // member ID if role is "member", else 0
    static int[] userFailed = new int[MAX];         // failed login attempts in a row
    static long[] userLockedUntil = new long[MAX];  // time (milliseconds) when the lock ends
    static int userCount = 0;

    // ---------- Members (parallel arrays: index i is one member) ----------
    static int[] memId = new int[MAX];              // always sorted: 1, 2, 3, ...
    static String[] memName = new String[MAX];
    static String[] memPhone = new String[MAX];
    static int[] memTrainer = new int[MAX];         // user ID of the assigned trainer
    static LocalDate[] memExpiry = new LocalDate[MAX];   // membership is valid THROUGH this day
    static double[] memPaid = new double[MAX];      // last payment, 0 means unpaid
    static int memCount = 0;

    // ---------- Attendance log ----------
    static int[] attMember = new int[MAX * 10];     // member ID
    static LocalDate[] attDate = new LocalDate[MAX * 10];
    static int attCount = 0;

    // =====================================================================
    //  main
    // =====================================================================
    public static void main(String[] args) {
        loadSampleData();
        System.out.println("=== GymTrack ===");

        boolean running = true;
        while (running) {
            System.out.println();
            System.out.println("1. Log in");
            System.out.println("0. Exit");
            int choice = readInt("Choose: ", 0, 1);

            switch (choice) {
                case 1:
                    int user = login();
                    if (user != -1) {
                        System.out.println("Welcome, " + userName[user] + " (" + userRole[user] + ").");
                        if (userRole[user].equals("owner")) {
                            ownerMenu(user);
                        } else if (userRole[user].equals("trainer")) {
                            trainerMenu(user);
                        } else {
                            memberMenu(user);
                        }
                    }
                    break;
                case 0:
                    running = false;
                    break;
            }
        }
        System.out.println("Goodbye.");
    }

    // =====================================================================
    //  Login (hashed passwords + lockout)
    // =====================================================================

    /** Returns the user's index if login works, or -1 if it fails. */
    static int login() {
        String name = readLine("Username: ");
        String password = readPassword("Password: ");

        int u = findUser(name);

        // Locked account? Even the correct password is refused until the lock ends.
        if (u != -1 && userLockedUntil[u] > System.currentTimeMillis()) {
            long minutesLeft = (userLockedUntil[u] - System.currentTimeMillis()) / 60000 + 1;
            System.out.println("This account is locked. Try again in about " + minutesLeft + " minute(s).");
            return -1;
        }

        // Correct username and password?
        if (u != -1 && hashPassword(userSalt[u], password).equals(userHash[u])) {
            userFailed[u] = 0;
            return u;
        }

        // Wrong login. The message is the same whether the username or password was wrong.
        if (u != -1) {
            userFailed[u]++;
            if (userFailed[u] >= MAX_ATTEMPTS) {
                userLockedUntil[u] = System.currentTimeMillis() + LOCK_MINUTES * 60 * 1000;
                userFailed[u] = 0;
            }
        }
        System.out.println("Invalid username or password.");
        return -1;
    }

    /** Loop through all users to find a username. Returns the index or -1. */
    static int findUser(String name) {
        for (int i = 0; i < userCount; i++) {
            if (userName[i].equalsIgnoreCase(name)) {
                return i;
            }
        }
        return -1;
    }

    /** Turns salt + password into a SHA-256 hash (hex text). */
    static String hashPassword(String salt, String password) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] bytes = md.digest((salt + password).getBytes(StandardCharsets.UTF_8));
            String hex = "";
            for (int i = 0; i < bytes.length; i++) {
                hex = hex + String.format("%02x", bytes[i]);
            }
            return hex;
        } catch (Exception e) {
            // Should never happen. Stop safely instead of continuing with a broken hash.
            System.out.println("Internal error. The program will close.");
            System.exit(1);
            return "";
        }
    }

    /** Makes a random salt so two people with the same password get different hashes. */
    static String newSalt() {
        return Long.toHexString(random.nextLong()) + Long.toHexString(random.nextLong());
    }

    /** Adds a user account. Returns the new user's ID (index + 1). */
    static int addUser(String name, String password, String role, int memberId) {
        int u = userCount;
        userName[u] = name;
        userSalt[u] = newSalt();
        userHash[u] = hashPassword(userSalt[u], password);
        userRole[u] = role;
        userMember[u] = memberId;
        userFailed[u] = 0;
        userLockedUntil[u] = 0;
        userCount++;
        return u + 1;
    }

    // =====================================================================
    //  Menus (loop + switch)
    // =====================================================================

    static void ownerMenu(int user) {
        boolean loggedIn = true;
        while (loggedIn) {
            System.out.println();
            System.out.println("--- Owner menu ---");
            System.out.println("1. Register member");
            System.out.println("2. Renew membership");
            System.out.println("3. Find member");
            System.out.println("4. Review expiries");
            System.out.println("5. View attendance by date");
            System.out.println("0. Log out");
            int choice = readInt("Choose: ", 0, 5);

            switch (choice) {
                case 1: registerMember(); break;
                case 2: renewMembership(); break;
                case 3: findMember(user); break;
                case 4: reviewExpiries(); break;
                case 5: viewAttendanceByDate(user); break;
                case 0: loggedIn = false; break;
            }
        }
    }

    static void trainerMenu(int user) {
        boolean loggedIn = true;
        while (loggedIn) {
            System.out.println();
            System.out.println("--- Trainer menu ---");
            System.out.println("1. Check in a member");
            System.out.println("2. Find member");
            System.out.println("3. View attendance by date");
            System.out.println("0. Log out");
            int choice = readInt("Choose: ", 0, 3);

            switch (choice) {
                case 1: checkIn(user); break;
                case 2: findMember(user); break;
                case 3: viewAttendanceByDate(user); break;
                case 0: loggedIn = false; break;
            }
        }
    }

    static void memberMenu(int user) {
        boolean loggedIn = true;
        while (loggedIn) {
            System.out.println();
            System.out.println("--- Member menu ---");
            System.out.println("1. My membership");
            System.out.println("2. My attendance history");
            System.out.println("0. Log out");
            int choice = readInt("Choose: ", 0, 2);

            switch (choice) {
                case 1: showMyMembership(user); break;
                case 2: showMyAttendance(user); break;
                case 0: loggedIn = false; break;
            }
        }
    }

    // =====================================================================
    //  Features
    // =====================================================================

    /** Owner: add a new member and give them a login. */
    static void registerMember() {
        if (memCount >= MAX || userCount >= MAX) {
            System.out.println("The system is full. Cannot add more members.");
            return;
        }

        String name = readName("Member name: ");
        String phone = readPhone("Phone (11 digits, starts with 01): ");
        int months = readPlan("Plan in months (1, 3, 6 or 12): ");

        // Show the trainers so the owner can pick one
        System.out.println("Trainers:");
        for (int i = 0; i < userCount; i++) {
            if (userRole[i].equals("trainer")) {
                System.out.println("  " + (i + 1) + " - " + userName[i]);
            }
        }
        int trainerId = readTrainerId("Trainer ID: ");
        String password = readNewPassword("Starting password for the member's login: ");

        int index = memCount;
        memId[index] = index + 1;                  // IDs stay sorted, which binary search needs
        memName[index] = name;
        memPhone[index] = phone;
        memTrainer[index] = trainerId;
        memExpiry[index] = LocalDate.now().plusMonths(months);
        memPaid[index] = 0;
        memCount++;

        String username = "m" + memId[index];
        addUser(username, password, "member", memId[index]);

        System.out.println("Member registered. ID: " + memId[index] + ", login username: " + username);
        System.out.println("Valid through " + memExpiry[index] + ". Payment status: Unpaid.");
    }

    /** Owner: record a payment and extend the membership. */
    static void renewMembership() {
        int index = askForMember("Member ID: ", -1);
        if (index == -1) {
            return;
        }
        int months = readPlan("Plan in months (1, 3, 6 or 12): ");
        double payment = readMoney("Payment amount (EGP): ");

        // If still active, add the months after the current expiry. If expired, start from today.
        LocalDate start = memExpiry[index];
        if (start.isBefore(LocalDate.now())) {
            start = LocalDate.now();
        }
        memExpiry[index] = start.plusMonths(months);
        memPaid[index] = payment;

        System.out.println("Renewed " + memName[index] + ". New expiry: " + memExpiry[index]);
    }

    /** Owner and trainer: look up one member (trainers only see their own members). */
    static void findMember(int user) {
        int index = askForMember("Member ID: ", user);
        if (index == -1) {
            return;
        }
        System.out.println("ID:            " + memId[index]);
        System.out.println("Name:          " + memName[index]);
        System.out.println("Valid through: " + memExpiry[index] + statusText(index));

        // Phone and payment are private: only the owner sees them.
        if (userRole[user].equals("owner")) {
            System.out.println("Phone:         " + memPhone[index]);
            System.out.println("Trainer:       " + userName[memTrainer[index] - 1]);
            if (memPaid[index] > 0) {
                System.out.println("Payment:       Paid (" + memPaid[index] + " EGP)");
            } else {
                System.out.println("Payment:       Unpaid");
            }
        }
    }

    /** Owner: list expired members or members expiring within 7 days. */
    static void reviewExpiries() {
        System.out.println("1. Already expired");
        System.out.println("2. Expiring in the next 7 days");
        int choice = readInt("Choose: ", 1, 2);

        LocalDate today = LocalDate.now();
        LocalDate limit = today.plusDays(7);
        int found = 0;

        for (int i = 0; i < memCount; i++) {
            boolean show = false;
            if (choice == 1 && memExpiry[i].isBefore(today)) {
                show = true;
            } else if (choice == 2 && !memExpiry[i].isBefore(today) && !memExpiry[i].isAfter(limit)) {
                show = true;
            }
            if (show) {
                System.out.println(memId[i] + " - " + memName[i] + " - valid through " + memExpiry[i]
                        + " - phone " + memPhone[i]);
                found++;
            }
        }
        if (found == 0) {
            System.out.println("No members match.");
        }
    }

    /** Trainer: record a visit for one of their own members. */
    static void checkIn(int user) {
        int index = askForMember("Member ID: ", user);
        if (index == -1) {
            return;
        }
        LocalDate today = LocalDate.now();

        if (memExpiry[index].isBefore(today)) {
            System.out.println("Not allowed: membership expired on " + memExpiry[index] + ". Renewal required.");
            return;
        }
        // Only one check-in per member per day
        for (int i = 0; i < attCount; i++) {
            if (attMember[i] == memId[index] && attDate[i].equals(today)) {
                System.out.println("This member is already checked in today.");
                return;
            }
        }
        if (attCount >= attMember.length) {
            System.out.println("The attendance log is full.");
            return;
        }
        attMember[attCount] = memId[index];
        attDate[attCount] = today;
        attCount++;
        System.out.println("Attendance recorded for " + memName[index] + " on " + today + ".");
    }

    /** Owner (all members) or trainer (own members): who came on a date. */
    static void viewAttendanceByDate(int user) {
        LocalDate date = readDate("Date (yyyy-MM-dd): ");
        int found = 0;

        for (int i = 0; i < attCount; i++) {
            if (!attDate[i].equals(date)) {
                continue;     // not this date, skip it
            }
            int m = binarySearch(memId, attMember[i], 0, memCount - 1);
            boolean allowed = userRole[user].equals("owner") || memTrainer[m] == user + 1;
            if (allowed) {
                System.out.println(memId[m] + " - " + memName[m]);
                found++;
            }
        }
        System.out.println("Total on " + date + ": " + found);
    }

    /** Member: see own expiry. */
    static void showMyMembership(int user) {
        int index = binarySearch(memId, userMember[user], 0, memCount - 1);
        System.out.println("Name:          " + memName[index]);
        System.out.println("Valid through: " + memExpiry[index] + statusText(index));
    }

    /** Member: see own visits. */
    static void showMyAttendance(int user) {
        int found = 0;
        for (int i = 0; i < attCount; i++) {
            if (attMember[i] == userMember[user]) {
                System.out.println(attDate[i]);
                found++;
            }
        }
        System.out.println("Total visits: " + found);
    }

    // =====================================================================
    //  Recursion: binary search on the sorted member IDs
    // =====================================================================

    /** Returns the index of target in ids[low..high], or -1 if it is not there. */
    static int binarySearch(int[] ids, int target, int low, int high) {
        if (low > high) {
            return -1;                       // base case: not found
        }
        int mid = (low + high) / 2;
        if (ids[mid] == target) {
            return mid;                      // base case: found
        } else if (target < ids[mid]) {
            return binarySearch(ids, target, low, mid - 1);    // search the left half
        } else {
            return binarySearch(ids, target, mid + 1, high);   // search the right half
        }
    }

    /**
     * Asks for a member ID and returns the member's index, or -1 if not allowed.
     * If user is -1 the caller is the owner. If user is a trainer, only their own members are allowed.
     * A trainer asking for someone else's member gets the same message as "not found".
     */
    static int askForMember(String prompt, int user) {
        int id = readInt(prompt, 1, 100000);
        int index = binarySearch(memId, id, 0, memCount - 1);

        if (index == -1) {
            System.out.println("No member found with that ID.");
            return -1;
        }
        if (user != -1 && userRole[user].equals("trainer") && memTrainer[index] != user + 1) {
            System.out.println("No member found with that ID.");
            return -1;
        }
        return index;
    }

    /** Text like " (ACTIVE)" or " (EXPIRED)". */
    static String statusText(int index) {
        if (memExpiry[index].isBefore(LocalDate.now())) {
            return "  (EXPIRED)";
        }
        return "  (ACTIVE)";
    }

    // =====================================================================
    //  Input methods: each one repeats until the user types something valid
    // =====================================================================

    /** Reads one line. If the input has ended (no more lines), close the program safely. */
    static String readLine(String prompt) {
        System.out.print(prompt);
        if (!input.hasNextLine()) {
            System.out.println();
            System.out.println("No more input. Goodbye.");
            System.exit(0);
        }
        return input.nextLine().trim();
    }

    /** Password prompt. Hides what you type when run in a real terminal. */
    static String readPassword(String prompt) {
        if (System.console() != null) {
            char[] chars = System.console().readPassword(prompt);
            if (chars == null) {
                return "";
            }
            return new String(chars);
        }
        return readLine(prompt);
    }

    /** Whole number between min and max. */
    static int readInt(String prompt, int min, int max) {
        while (true) {
            String text = readLine(prompt);
            try {
                int number = Integer.parseInt(text);
                if (number >= min && number <= max) {
                    return number;
                }
                System.out.println("Please enter a number from " + min + " to " + max + ".");
            } catch (NumberFormatException e) {
                System.out.println("That is not a valid number. Try again.");
            }
        }
    }

    /** Money amount greater than 0. */
    static double readMoney(String prompt) {
        while (true) {
            String text = readLine(prompt);
            try {
                double amount = Double.parseDouble(text);
                if (amount > 0 && amount <= 100000) {
                    return amount;
                }
                System.out.println("The amount must be more than 0 and at most 100000.");
            } catch (NumberFormatException e) {
                System.out.println("That is not a valid amount. Try again.");
            }
        }
    }

    /** Only 1, 3, 6 or 12. */
    static int readPlan(String prompt) {
        while (true) {
            int months = readInt(prompt, 1, 12);
            if (months == 1 || months == 3 || months == 6 || months == 12) {
                return months;
            }
            System.out.println("The plan must be 1, 3, 6 or 12 months.");
        }
    }

    /** A date that is not in the future. */
    static LocalDate readDate(String prompt) {
        while (true) {
            String text = readLine(prompt);
            try {
                LocalDate date = LocalDate.parse(text);
                if (date.isAfter(LocalDate.now())) {
                    System.out.println("The date cannot be in the future.");
                } else {
                    return date;
                }
            } catch (DateTimeParseException e) {
                System.out.println("Please use the format yyyy-MM-dd, for example 2026-11-30.");
            }
        }
    }

    /** 1 to 40 characters, letters and spaces only. */
    static String readName(String prompt) {
        while (true) {
            String name = readLine(prompt);
            boolean ok = name.length() >= 1 && name.length() <= 40;
            for (int i = 0; i < name.length(); i++) {
                char c = name.charAt(i);
                if (!Character.isLetter(c) && c != ' ') {
                    ok = false;
                }
            }
            if (ok) {
                return name;
            }
            System.out.println("The name must be 1 to 40 letters (spaces allowed).");
        }
    }

    /** Local phone number: 11 digits starting with 01. */
    static String readPhone(String prompt) {
        while (true) {
            String phone = readLine(prompt);
            boolean ok = phone.length() == 11 && phone.startsWith("01");
            for (int i = 0; i < phone.length(); i++) {
                if (!Character.isDigit(phone.charAt(i))) {
                    ok = false;
                }
            }
            if (ok) {
                return phone;
            }
            System.out.println("The phone must be 11 digits and start with 01.");
        }
    }

    /** The ID must belong to an existing trainer. */
    static int readTrainerId(String prompt) {
        while (true) {
            int id = readInt(prompt, 1, MAX);
            if (id <= userCount && userRole[id - 1].equals("trainer")) {
                return id;
            }
            System.out.println("That is not a trainer ID. Choose one from the list.");
        }
    }

    /** At least 8 characters with a letter and a digit. */
    static String readNewPassword(String prompt) {
        while (true) {
            String password = readPassword(prompt);
            boolean hasLetter = false;
            boolean hasDigit = false;
            for (int i = 0; i < password.length(); i++) {
                if (Character.isLetter(password.charAt(i))) {
                    hasLetter = true;
                }
                if (Character.isDigit(password.charAt(i))) {
                    hasDigit = true;
                }
            }
            if (password.length() >= MIN_PASSWORD_LENGTH && hasLetter && hasDigit) {
                return password;
            }
            System.out.println("The password needs at least " + MIN_PASSWORD_LENGTH + " characters, with a letter and a digit.");
        }
    }

    // =====================================================================
    //  Demo data so the program has something to show
    // =====================================================================
    static void loadSampleData() {
        LocalDate today = LocalDate.now();

        // Users 1-3 (user ID = index + 1)
        addUser("owner", "Owner#123", "owner", 0);       // user ID 1
        addUser("coach1", "Coach#123", "trainer", 0);    // user ID 2
        addUser("coach2", "Coach#456", "trainer", 0);    // user ID 3

        addSampleMember("Omar Hassan", "01012345678", 2, today.plusDays(40), 600, "Member#1");
        addSampleMember("Salma Adel", "01123456789", 2, today.minusDays(5), 300, "Member#2");
        addSampleMember("Youssef Tarek", "01234567890", 3, today.plusDays(3), 300, "Member#3");
        addSampleMember("Mona Samir", "01556789012", 3, today.plusDays(100), 1200, "Member#4");
    }

    static void addSampleMember(String name, String phone, int trainerId, LocalDate expiry, double paid, String password) {
        int index = memCount;
        memId[index] = index + 1;
        memName[index] = name;
        memPhone[index] = phone;
        memTrainer[index] = trainerId;
        memExpiry[index] = expiry;
        memPaid[index] = paid;
        memCount++;
        addUser("m" + memId[index], password, "member", memId[index]);
    }
}