import java.time.LocalDate;

/**
 * Service.java - the features of GymTrack, with all the permission checks.
 *
 * Both the console menus (GymTrack.java) and the window (GymTrackUI.java) call these methods,
 * so the rules are written once. Every method checks WHO is logged in and WHAT they may do,
 * even if a menu button was hidden: hiding a button is not security.
 *
 * Methods that do something return a message. A message starting with "Done" means success.
 * Methods that return a list return null when something is wrong, and put the reason in Service.error.
 */
public class Service {

    static final String LOGIN_ERROR = "Invalid username or password, or the account is temporarily locked.";

    static int currentUser = -1;       // index of the logged-in user, -1 means nobody
    static long lastActivity = 0;      // for the inactivity timeout
    static String error = "";          // the reason for the last failure
    static long failDelayMillis = 1000;   // a pause after each failed login slows down guessing

    static boolean isGood(String message) {
        return message.startsWith("Done");
    }

    // =====================================================================
    //  Accounts: first run, login, logout, session
    // =====================================================================

    /** Only works when no account exists yet (the very first run). */
    static String setupOwner(String username, String password, String confirm) {
        if (Data.userCount != 0) {
            return "The program is already set up.";
        }
        String problem = Security.usernameError(username);
        if (problem == null && !password.equals(confirm)) {
            problem = "The two passwords do not match.";
        }
        if (problem == null) {
            problem = Security.passwordError(password, username);
        }
        if (problem != null) {
            return problem;
        }
        String salt = Security.newSalt();
        Data.addUser(username, salt, Security.hashPassword(salt, password), "owner", 0, false);
        if (!Data.saveUsers()) {
            Data.userCount = 0;
            return "The account could not be saved. Check that the program may write files here.";
        }
        Security.audit("OWNER_CREATED user=" + Security.cleanForLog(username));
        return "Done. The owner account was created. You can sign in now.";
    }

    /** Checks username and password. The error message never says which one was wrong. */
    static String login(String username, String password) {
        username = username.trim();
        int u = Data.findUser(username);

        if (u == -1) {
            Security.burnTime(password);
            Security.audit("LOGIN_FAILED unknown user=" + Security.cleanForLog(username));
            pause();
            return LOGIN_ERROR;
        }

        // The hash is always calculated, so a locked account is not slower or faster than another one.
        boolean passwordOk = Security.passwordMatches(Data.userSalt[u], Data.userHash[u], password);
        long now = System.currentTimeMillis();

        if (Data.userLockedUntil[u] > now) {
            Security.audit("LOGIN_BLOCKED account is locked user=" + Security.cleanForLog(username));
            pause();
            return LOGIN_ERROR;
        }
        if (passwordOk) {
            Data.userFailed[u] = 0;
            Data.userLockedUntil[u] = 0;
            Data.saveUsers();
            currentUser = u;
            lastActivity = now;
            Security.audit("LOGIN_OK user=" + Security.cleanForLog(username));
            return "Done";
        }

        Data.userFailed[u]++;
        Security.audit("LOGIN_FAILED wrong password user=" + Security.cleanForLog(username)
                + " attempt=" + Data.userFailed[u]);
        if (Data.userFailed[u] >= Security.MAX_ATTEMPTS) {
            Data.userLockedUntil[u] = now + Security.LOCK_MINUTES * 60 * 1000;
            Data.userFailed[u] = 0;
            Security.audit("ACCOUNT_LOCKED user=" + Security.cleanForLog(username));
        }
        Data.saveUsers();
        pause();
        return LOGIN_ERROR;
    }

    static void pause() {
        try {
            Thread.sleep(failDelayMillis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    static void logout() {
        if (currentUser != -1) {
            Security.audit("LOGOUT user=" + currentName());
        }
        currentUser = -1;
    }

    /** True (and logs out) if the user has been inactive for too long. Does not count as activity. */
    static boolean sessionExpired() {
        if (currentUser == -1) {
            return false;
        }
        if (System.currentTimeMillis() - lastActivity > Security.sessionLimitMillis) {
            Security.audit("SESSION_TIMEOUT user=" + currentName());
            currentUser = -1;
            return true;
        }
        return false;
    }

    static void touch() {
        lastActivity = System.currentTimeMillis();
    }

    static String currentName() {
        if (currentUser == -1) {
            return "";
        }
        return Security.cleanForLog(Data.userName[currentUser]);
    }

    static String username() {
        return currentUser == -1 ? "" : Data.userName[currentUser];
    }

    static String role() {
        return currentUser == -1 ? "" : Data.userRole[currentUser];
    }

    static boolean mustChangePassword() {
        return currentUser != -1 && Data.userMustChange[currentUser];
    }

    /**
     * The permission check that every feature starts with.
     * Fails if nobody is logged in, the session timed out, the user still has to change a
     * temporary password, or their role is not in the list.
     */
    static boolean allowed(String action, String... roles) {
        if (currentUser == -1) {
            error = "Please sign in first.";
            return false;
        }
        if (sessionExpired()) {
            error = "Your session timed out. Please sign in again.";
            return false;
        }
        if (Data.userMustChange[currentUser]) {
            error = "You must change your temporary password first.";
            return false;
        }
        for (int i = 0; i < roles.length; i++) {
            if (Data.userRole[currentUser].equals(roles[i])) {
                touch();
                return true;
            }
        }
        Security.audit("ACCESS_DENIED user=" + currentName() + " action=" + Security.cleanForLog(action));
        error = "You do not have permission to do that.";
        return false;
    }

    // =====================================================================
    //  Passwords
    // =====================================================================

    /** Any logged-in user can change their own password. The current password must be correct. */
    static String changePassword(String current, String newPassword, String confirm) {
        if (currentUser == -1) {
            return "Please sign in first.";
        }
        if (sessionExpired()) {
            return "Your session timed out. Please sign in again.";
        }
        touch();
        int u = currentUser;

        if (!Security.passwordMatches(Data.userSalt[u], Data.userHash[u], current)) {
            Data.userFailed[u]++;
            Security.audit("PASSWORD_CHANGE_FAILED wrong current password user=" + currentName());
            String message = "The current password is not correct.";
            if (Data.userFailed[u] >= Security.MAX_ATTEMPTS) {
                Data.userLockedUntil[u] = System.currentTimeMillis() + Security.LOCK_MINUTES * 60 * 1000;
                Data.userFailed[u] = 0;
                Security.audit("ACCOUNT_LOCKED user=" + currentName());
                currentUser = -1;
                message = "Too many wrong attempts. You were signed out and the account is locked.";
            }
            Data.saveUsers();
            pause();
            return message;
        }
        if (!newPassword.equals(confirm)) {
            return "The two new passwords do not match.";
        }
        String problem = Security.passwordError(newPassword, Data.userName[u]);
        if (problem != null) {
            return problem;
        }
        if (newPassword.equals(current)) {
            return "The new password must be different from the current one.";
        }
        Data.userSalt[u] = Security.newSalt();
        Data.userHash[u] = Security.hashPassword(Data.userSalt[u], newPassword);
        Data.userMustChange[u] = false;
        Data.userFailed[u] = 0;
        Data.saveUsers();
        Security.audit("PASSWORD_CHANGED user=" + currentName());
        return "Done. Your password was changed.";
    }

    // =====================================================================
    //  Owner: accounts
    // =====================================================================

    static String addTrainer(String username) {
        if (!allowed("add trainer", "owner")) {
            return error;
        }
        username = username.trim();
        String problem = Security.usernameError(username);
        if (problem == null && Data.findUser(username) != -1) {
            problem = "That username is already taken.";
        }
        if (problem == null && Data.userCount >= Data.MAX_USERS) {
            problem = "The system is full.";
        }
        if (problem != null) {
            return problem;
        }
        String temp = Security.generateTempPassword();
        String salt = Security.newSalt();
        int u = Data.addUser(username, salt, Security.hashPassword(salt, temp), "trainer", 0, true);
        if (!Data.saveUsers()) {
            Data.userCount--;
            return "The account could not be saved to disk.";
        }
        Security.audit("TRAINER_ADDED by=" + currentName() + " trainer=" + Security.cleanForLog(username));
        return "Done. Trainer " + username + " created (ID " + (u + 1) + "). Temporary password: " + temp
                + "   It is shown only once. The trainer must change it at first sign-in.";
    }

    static String resetPassword(String username) {
        if (!allowed("reset password", "owner")) {
            return error;
        }
        int u = Data.findUser(username.trim());
        if (u == -1) {
            return "No account with that username.";
        }
        if (u == currentUser) {
            return "Use 'Change password' for your own account.";
        }
        String temp = Security.generateTempPassword();
        Data.userSalt[u] = Security.newSalt();
        Data.userHash[u] = Security.hashPassword(Data.userSalt[u], temp);
        Data.userMustChange[u] = true;
        Data.userFailed[u] = 0;
        Data.userLockedUntil[u] = 0;
        Data.saveUsers();
        Security.audit("PASSWORD_RESET by=" + currentName() + " user=" + Security.cleanForLog(Data.userName[u]));
        return "Done. Temporary password for " + Data.userName[u] + ": " + temp
                + "   It is shown only once. They must change it at next sign-in.";
    }

    static String unlockAccount(String username) {
        if (!allowed("unlock account", "owner")) {
            return error;
        }
        int u = Data.findUser(username.trim());
        if (u == -1) {
            return "No account with that username.";
        }
        Data.userFailed[u] = 0;
        Data.userLockedUntil[u] = 0;
        Data.saveUsers();
        Security.audit("ACCOUNT_UNLOCKED by=" + currentName() + " user=" + Security.cleanForLog(Data.userName[u]));
        return "Done. " + Data.userName[u] + " can sign in again.";
    }

    /** Rows of: username, role, status. */
    static String[][] accounts() {
        if (!allowed("list accounts", "owner")) {
            return null;
        }
        String[][] rows = new String[Data.userCount][3];
        long now = System.currentTimeMillis();
        for (int i = 0; i < Data.userCount; i++) {
            rows[i][0] = Data.userName[i];
            rows[i][1] = Data.userRole[i];
            if (Data.userLockedUntil[i] > now) {
                rows[i][2] = "LOCKED";
            } else if (Data.userMustChange[i]) {
                rows[i][2] = "Must change password";
            } else {
                rows[i][2] = "OK";
            }
        }
        return rows;
    }

    static String[] auditLines() {
        if (!allowed("view audit log", "owner")) {
            return null;
        }
        return Security.recentAudit(40);
    }

    // =====================================================================
    //  Owner: members
    // =====================================================================

    /** Rows of: user ID, username. */
    static String[][] trainers() {
        if (!allowed("list trainers", "owner")) {
            return null;
        }
        int count = 0;
        for (int i = 0; i < Data.userCount; i++) {
            if (Data.userRole[i].equals("trainer")) {
                count++;
            }
        }
        String[][] rows = new String[count][2];
        int k = 0;
        for (int i = 0; i < Data.userCount; i++) {
            if (Data.userRole[i].equals("trainer")) {
                rows[k][0] = String.valueOf(i + 1);
                rows[k][1] = Data.userName[i];
                k++;
            }
        }
        return rows;
    }

    static String registerMember(String name, String phone, int months, int trainerId, String payText) {
        if (!allowed("register member", "owner")) {
            return error;
        }
        name = name.trim();
        phone = phone.trim();
        String problem = Security.nameError(name);
        if (problem == null) {
            problem = Security.phoneError(phone);
        }
        if (problem == null && months != 1 && months != 3 && months != 6 && months != 12) {
            problem = "The plan must be 1, 3, 6 or 12 months.";
        }
        if (problem == null && (trainerId < 1 || trainerId > Data.userCount
                || !Data.userRole[trainerId - 1].equals("trainer"))) {
            problem = "Choose a trainer from the list.";
        }
        double payment = Security.parseMoney(payText);
        if (problem == null && payment == -1) {
            problem = "The payment must be a number above 0 and at most 100000.";
        }
        if (problem == null && (Data.memCount >= Data.MAX_MEMBERS || Data.userCount >= Data.MAX_USERS)) {
            problem = "The system is full.";
        }
        for (int i = 0; problem == null && i < Data.memCount; i++) {
            if (Data.memPhone[i].equals(phone)) {
                problem = "A member with this phone number already exists.";
            }
        }
        if (problem != null) {
            return problem;
        }

        int index = Data.memCount;
        int id = (index == 0) ? 1 : Data.memId[index - 1] + 1;
        String username = "member" + id;
        while (Data.findUser(username) != -1) {
            username = username + "x";
        }
        String temp = Security.generateTempPassword();
        String salt = Security.newSalt();

        Data.memId[index] = id;
        Data.memName[index] = name;
        Data.memPhone[index] = phone;
        Data.memTrainer[index] = trainerId;
        Data.memExpiry[index] = LocalDate.now().plusMonths(months);
        Data.memPaid[index] = payment;
        Data.memCount++;
        Data.addUser(username, salt, Security.hashPassword(salt, temp), "member", id, true);

        boolean saved = Data.saveMembers() && Data.saveUsers();
        Security.audit("MEMBER_REGISTERED by=" + currentName() + " memberId=" + id);
        if (!saved) {
            return "The member was added but could not be saved to disk.";
        }
        return "Done. " + name + " is member " + id + ". Login: " + username + "   Temporary password: " + temp
                + "   (shown only once). Valid through " + Data.memExpiry[index] + ".";
    }

    static String renewMembership(String idText, int months, String payText) {
        if (!allowed("renew membership", "owner")) {
            return error;
        }
        int index = lookup(idText);
        if (index == -1) {
            return error;
        }
        if (months != 1 && months != 3 && months != 6 && months != 12) {
            return "The plan must be 1, 3, 6 or 12 months.";
        }
        double payment = Security.parseMoney(payText);
        if (payment == -1) {
            return "The payment must be a number above 0 and at most 100000.";
        }
        // Still active: add the months after the current expiry. Expired: start from today.
        LocalDate start = Data.memExpiry[index];
        if (start.isBefore(LocalDate.now())) {
            start = LocalDate.now();
        }
        Data.memExpiry[index] = start.plusMonths(months);
        Data.memPaid[index] = payment;
        Data.saveMembers();
        Security.audit("MEMBERSHIP_RENEWED by=" + currentName() + " memberId=" + Data.memId[index]);
        return "Done. " + Data.memName[index] + " renewed. New expiry: " + Data.memExpiry[index] + ".";
    }

    /** Rows of: ID, name, valid through, phone. Expired members, or those expiring within 7 days. */
    static String[][] expiries(boolean expired) {
        if (!allowed("review expiries", "owner")) {
            return null;
        }
        LocalDate today = LocalDate.now();
        LocalDate limit = today.plusDays(7);
        int count = 0;
        String[][] rows = new String[Data.memCount][];
        for (int i = 0; i < Data.memCount; i++) {
            boolean show;
            if (expired) {
                show = Data.memExpiry[i].isBefore(today);
            } else {
                show = !Data.memExpiry[i].isBefore(today) && !Data.memExpiry[i].isAfter(limit);
            }
            if (show) {
                rows[count] = new String[]{String.valueOf(Data.memId[i]), Data.memName[i],
                        Data.memExpiry[i].toString(), Data.memPhone[i]};
                count++;
            }
        }
        return trim(rows, count);
    }

    /** Numbers for the dashboard: members, active, expired, visits today. */
    static int[] stats() {
        if (!allowed("view dashboard", "owner")) {
            return null;
        }
        int active = 0;
        int expired = 0;
        int today = 0;
        for (int i = 0; i < Data.memCount; i++) {
            if (Data.memExpiry[i].isBefore(LocalDate.now())) {
                expired++;
            } else {
                active++;
            }
        }
        for (int i = 0; i < Data.visitCount; i++) {
            if (Data.visitDate[i].equals(LocalDate.now())) {
                today++;
            }
        }
        return new int[]{Data.memCount, active, expired, today};
    }

    // =====================================================================
    //  Owner and trainer
    // =====================================================================

    /**
     * Finds a member by the ID text. A trainer can only find their OWN members, and gets the same
     * message as for an ID that does not exist. Returns the index, or -1 and sets Service.error.
     */
    private static int lookup(String idText) {
        int id;
        try {
            id = Integer.parseInt(idText.trim());
        } catch (NumberFormatException e) {
            error = "Enter the member ID as a number.";
            return -1;
        }
        if (id < 1 || id > 1000000) {
            error = "The member ID must be between 1 and 1000000.";
            return -1;
        }
        int index = Data.findMember(id);     // recursive binary search
        if (index == -1) {
            error = "No member found with that ID.";
            return -1;
        }
        if (Data.userRole[currentUser].equals("trainer") && Data.memTrainer[index] != currentUser + 1) {
            Security.audit("ACCESS_DENIED user=" + currentName() + " action=open another trainer's member");
            error = "No member found with that ID.";
            return -1;
        }
        return index;
    }

    /** Rows of: label, value. Phone, trainer and payment are private: only the owner gets them. */
    static String[][] memberDetails(String idText) {
        if (!allowed("find member", "owner", "trainer")) {
            return null;
        }
        int index = lookup(idText);
        if (index == -1) {
            return null;
        }
        if (Data.userRole[currentUser].equals("owner")) {
            String payment = Data.memPaid[index] > 0 ? "Paid (" + Data.memPaid[index] + " EGP)" : "Unpaid";
            return new String[][]{
                    {"Member ID", String.valueOf(Data.memId[index])},
                    {"Name", Data.memName[index]},
                    {"Valid through", Data.memExpiry[index].toString()},
                    {"Status", Data.status(index)},
                    {"Phone", Data.memPhone[index]},
                    {"Trainer", Data.userName[Data.memTrainer[index] - 1]},
                    {"Payment", payment}};
        }
        return new String[][]{
                {"Member ID", String.valueOf(Data.memId[index])},
                {"Name", Data.memName[index]},
                {"Valid through", Data.memExpiry[index].toString()},
                {"Status", Data.status(index)}};
    }

    /** Rows of: ID, name. Who came on a date. The owner sees everyone, a trainer only their own members. */
    static String[][] attendance(LocalDate date) {
        if (!allowed("view attendance", "owner", "trainer")) {
            return null;
        }
        boolean isOwner = Data.userRole[currentUser].equals("owner");
        int count = 0;
        String[][] rows = new String[Data.visitCount][];
        for (int i = 0; i < Data.visitCount; i++) {
            if (!Data.visitDate[i].equals(date)) {
                continue;
            }
            int m = Data.findMember(Data.visitMember[i]);
            if (isOwner || Data.memTrainer[m] == currentUser + 1) {
                rows[count] = new String[]{String.valueOf(Data.memId[m]), Data.memName[m]};
                count++;
            }
        }
        return trim(rows, count);
    }

    // =====================================================================
    //  Trainer
    // =====================================================================

    /** Rows of: ID, name, valid through, status. Only the trainer's own members. */
    static String[][] myMembers() {
        if (!allowed("list my members", "trainer")) {
            return null;
        }
        int count = 0;
        String[][] rows = new String[Data.memCount][];
        for (int i = 0; i < Data.memCount; i++) {
            if (Data.memTrainer[i] == currentUser + 1) {
                rows[count] = new String[]{String.valueOf(Data.memId[i]), Data.memName[i],
                        Data.memExpiry[i].toString(), Data.status(i)};
                count++;
            }
        }
        return trim(rows, count);
    }

    static String checkIn(String idText) {
        if (!allowed("check in", "trainer")) {
            return error;
        }
        int index = lookup(idText);
        if (index == -1) {
            return error;
        }
        LocalDate today = LocalDate.now();
        if (Data.memExpiry[index].isBefore(today)) {
            return Data.memName[index] + "'s membership expired on " + Data.memExpiry[index]
                    + ". Renewal required.";
        }
        for (int i = 0; i < Data.visitCount; i++) {
            if (Data.visitMember[i] == Data.memId[index] && Data.visitDate[i].equals(today)) {
                return Data.memName[index] + " is already checked in today.";
            }
        }
        if (Data.visitCount >= Data.MAX_VISITS) {
            return "The attendance log is full.";
        }
        Data.visitMember[Data.visitCount] = Data.memId[index];
        Data.visitDate[Data.visitCount] = today;
        Data.visitCount++;
        Data.saveVisits();
        Security.audit("CHECK_IN by=" + currentName() + " memberId=" + Data.memId[index]);
        return "Done. " + Data.memName[index] + " checked in on " + today + ".";
    }

    // =====================================================================
    //  Member (can only ever see their OWN record)
    // =====================================================================

    /** Rows of: label, value. */
    static String[][] myMembership() {
        if (!allowed("view my membership", "member")) {
            return null;
        }
        int index = Data.findMember(Data.userMember[currentUser]);
        if (index == -1) {
            error = "No membership record was found for this account.";
            return null;
        }
        int visits = 0;
        for (int i = 0; i < Data.visitCount; i++) {
            if (Data.visitMember[i] == Data.memId[index]) {
                visits++;
            }
        }
        return new String[][]{
                {"Name", Data.memName[index]},
                {"Member ID", String.valueOf(Data.memId[index])},
                {"Valid through", Data.memExpiry[index].toString()},
                {"Status", Data.status(index)},
                {"Total visits", String.valueOf(visits)}};
    }

    /** Rows of: number, date. */
    static String[][] myVisits() {
        if (!allowed("view my visits", "member")) {
            return null;
        }
        int count = 0;
        String[][] rows = new String[Data.visitCount][];
        for (int i = 0; i < Data.visitCount; i++) {
            if (Data.visitMember[i] == Data.userMember[currentUser]) {
                count++;
                rows[count - 1] = new String[]{String.valueOf(count), Data.visitDate[i].toString()};
            }
        }
        return trim(rows, count);
    }

    // ---------- helper ----------
    static String[][] trim(String[][] rows, int count) {
        String[][] result = new String[count][];
        for (int i = 0; i < count; i++) {
            result[i] = rows[i];
        }
        return result;
    }
}
