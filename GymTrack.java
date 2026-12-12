import java.time.LocalDate;
import java.util.Scanner;

/**
 * GymTrack - gym membership manager (console version). Run this file to use the program.
 *
 * Roles: owner, trainer, member.
 * This file only shows menus and reads what the user types.
 * All the rules and permission checks are in Service.java, all the saving is in Data.java,
 * and the security helpers (hashing, validation, audit log) are in Security.java.
 */
public class GymTrack {

    static Scanner in = new Scanner(System.in);
    static final int MAX_INPUT = 100;       // anything longer than this is cut off

    public static void main(String[] args) {
        System.out.println("=== GymTrack - Gym Membership Manager ===");

        if (!Data.load()) {
            System.out.println("The data files exist but could not be read, so the program stopped");
            System.out.println("to protect them. Check the 'data' folder and try again.");
            return;
        }
        if (Data.userCount == 0) {
            firstRunSetup();
            if (Data.userCount == 0) {
                return;
            }
        }

        boolean running = true;
        while (running) {
            System.out.println();
            System.out.println("1. Sign in");
            System.out.println("2. Exit");
            String choice = readLine("Choose: ");
            if (choice.equals("1")) {
                signIn();
            } else if (choice.equals("2")) {
                running = false;
            } else {
                System.out.println("Please type 1 or 2.");
            }
        }
        System.out.println("Goodbye.");
    }

    // ---------------------------------------------------------------- first run & login

    static void firstRunSetup() {
        System.out.println();
        System.out.println("First run: create the owner account.");
        System.out.println("(Username: 3-20 letters/digits. Password: at least 8 characters with a letter and a digit.)");
        boolean done = false;
        while (!done) {
            String username = readLine("Owner username: ");
            String password = readPassword("Choose a password: ");
            String confirm = readPassword("Type it again: ");
            String result = Service.setupOwner(username, password, confirm);
            System.out.println(result);
            done = Service.isGood(result);
        }
    }

    static void signIn() {
        String username = readLine("Username: ");
        String password = readPassword("Password: ");
        String result = Service.login(username, password);
        if (!Service.isGood(result)) {
            System.out.println(result);
            return;
        }
        System.out.println("Welcome, " + Service.username() + "!");

        if (Service.mustChangePassword()) {
            System.out.println("You are using a temporary password. Please choose your own password now.");
            if (!forcePasswordChange()) {
                Service.logout();
                return;
            }
        }

        String role = Service.role();
        if (role.equals("owner")) {
            ownerMenu();
        } else if (role.equals("trainer")) {
            trainerMenu();
        } else {
            memberMenu();
        }
        Service.logout();
    }

    /** Returns true when the password was changed. Gives up after 3 failed tries. */
    static boolean forcePasswordChange() {
        for (int tries = 0; tries < 3; tries++) {
            String current = readPassword("Current (temporary) password: ");
            String first = readPassword("New password: ");
            String second = readPassword("New password again: ");
            String result = Service.changePassword(current, first, second);
            System.out.println(result);
            if (Service.isGood(result)) {
                return true;
            }
            if (Service.currentUser == -1) {
                return false;
            }
        }
        return false;
    }

    static void changePasswordMenu() {
        String current = readPassword("Current password: ");
        String first = readPassword("New password: ");
        String second = readPassword("New password again: ");
        System.out.println(Service.changePassword(current, first, second));
    }

    /** Called after every menu choice. Returns true if the session has timed out. */
    static boolean timedOut() {
        if (Service.sessionExpired()) {
            System.out.println();
            System.out.println("You were signed out because of inactivity.");
            return true;
        }
        return false;
    }

    // ---------------------------------------------------------------- owner

    static void ownerMenu() {
        boolean loggedIn = true;
        while (loggedIn) {
            System.out.println();
            System.out.println("--- Owner menu ---");
            System.out.println("1. Register new member");
            System.out.println("2. Renew membership");
            System.out.println("3. Find member");
            System.out.println("4. Expired and soon-to-expire memberships");
            System.out.println("5. Attendance for a date");
            System.out.println("6. Manage accounts");
            System.out.println("7. View audit log");
            System.out.println("8. Change my password");
            System.out.println("9. Sign out");
            String choice = readLine("Choose: ");
            if (timedOut()) {
                return;
            }
            if (choice.equals("1")) {
                registerMember();
            } else if (choice.equals("2")) {
                renew();
            } else if (choice.equals("3")) {
                findMember();
            } else if (choice.equals("4")) {
                showExpiries();
            } else if (choice.equals("5")) {
                showAttendance();
            } else if (choice.equals("6")) {
                manageAccounts();
            } else if (choice.equals("7")) {
                showAudit();
            } else if (choice.equals("8")) {
                changePasswordMenu();
            } else if (choice.equals("9")) {
                loggedIn = false;
            } else {
                System.out.println("Please choose a number from 1 to 9.");
            }
            if (Service.currentUser == -1) {
                loggedIn = false;
            }
        }
    }

    static void registerMember() {
        String[][] trainers = Service.trainers();
        if (trainers == null) {
            System.out.println(Service.error);
            return;
        }
        if (trainers.length == 0) {
            System.out.println("There are no trainers yet. Add a trainer first (Manage accounts).");
            return;
        }
        String name = readLine("Member name: ");
        String phone = readLine("Phone (11 digits, e.g. 01012345678): ");
        int months = readInt("Plan in months (1, 3, 6 or 12): ");
        System.out.println("Trainers:");
        for (int i = 0; i < trainers.length; i++) {
            System.out.println("  " + trainers[i][0] + " - " + trainers[i][1]);
        }
        int trainerId = readInt("Trainer ID: ");
        String payment = readLine("First payment in EGP: ");
        System.out.println(Service.registerMember(name, phone, months, trainerId, payment));
    }

    static void renew() {
        String id = readLine("Member ID: ");
        int months = readInt("Plan in months (1, 3, 6 or 12): ");
        String payment = readLine("Payment in EGP: ");
        System.out.println(Service.renewMembership(id, months, payment));
    }

    static void findMember() {
        String id = readLine("Member ID: ");
        String[][] rows = Service.memberDetails(id);
        if (rows == null) {
            System.out.println(Service.error);
            return;
        }
        for (int i = 0; i < rows.length; i++) {
            System.out.println(rows[i][0] + ": " + rows[i][1]);
        }
    }

    static void showExpiries() {
        printTable("Expired memberships", Service.expiries(true), "No expired memberships.");
        printTable("Expiring in the next 7 days", Service.expiries(false), "None expiring soon.");
    }

    static void showAttendance() {
        LocalDate date = readDate("Date (yyyy-MM-dd, press Enter for today): ");
        if (date == null) {
            return;
        }
        printTable("Attendance on " + date, Service.attendance(date), "Nobody checked in on that date.");
    }

    static void manageAccounts() {
        boolean back = false;
        while (!back) {
            System.out.println();
            System.out.println("--- Manage accounts ---");
            System.out.println("1. Add a trainer");
            System.out.println("2. Reset someone's password");
            System.out.println("3. Unlock an account");
            System.out.println("4. List accounts");
            System.out.println("5. Back");
            String choice = readLine("Choose: ");
            if (timedOut()) {
                return;
            }
            if (choice.equals("1")) {
                System.out.println(Service.addTrainer(readLine("New trainer username: ")));
            } else if (choice.equals("2")) {
                System.out.println(Service.resetPassword(readLine("Username: ")));
            } else if (choice.equals("3")) {
                System.out.println(Service.unlockAccount(readLine("Username: ")));
            } else if (choice.equals("4")) {
                printTable("Accounts (username, role, status)", Service.accounts(), "No accounts.");
            } else if (choice.equals("5")) {
                back = true;
            } else {
                System.out.println("Please choose a number from 1 to 5.");
            }
        }
    }

    static void showAudit() {
        String[] lines = Service.auditLines();
        if (lines == null) {
            System.out.println(Service.error);
            return;
        }
        System.out.println("--- Recent audit log ---");
        if (lines.length == 0) {
            System.out.println("(empty)");
        }
        for (int i = 0; i < lines.length; i++) {
            System.out.println(lines[i]);
        }
    }

    // ---------------------------------------------------------------- trainer

    static void trainerMenu() {
        boolean loggedIn = true;
        while (loggedIn) {
            System.out.println();
            System.out.println("--- Trainer menu ---");
            System.out.println("1. Check a member in");
            System.out.println("2. My members");
            System.out.println("3. Find one of my members");
            System.out.println("4. Attendance for a date");
            System.out.println("5. Change my password");
            System.out.println("6. Sign out");
            String choice = readLine("Choose: ");
            if (timedOut()) {
                return;
            }
            if (choice.equals("1")) {
                System.out.println(Service.checkIn(readLine("Member ID: ")));
            } else if (choice.equals("2")) {
                printTable("My members (ID, name, valid through, status)", Service.myMembers(), "You have no members yet.");
            } else if (choice.equals("3")) {
                findMember();
            } else if (choice.equals("4")) {
                showAttendance();
            } else if (choice.equals("5")) {
                changePasswordMenu();
            } else if (choice.equals("6")) {
                loggedIn = false;
            } else {
                System.out.println("Please choose a number from 1 to 6.");
            }
            if (Service.currentUser == -1) {
                loggedIn = false;
            }
        }
    }

    // ---------------------------------------------------------------- member

    static void memberMenu() {
        boolean loggedIn = true;
        while (loggedIn) {
            System.out.println();
            System.out.println("--- Member menu ---");
            System.out.println("1. My membership");
            System.out.println("2. My visits");
            System.out.println("3. Change my password");
            System.out.println("4. Sign out");
            String choice = readLine("Choose: ");
            if (timedOut()) {
                return;
            }
            if (choice.equals("1")) {
                String[][] rows = Service.myMembership();
                if (rows == null) {
                    System.out.println(Service.error);
                } else {
                    for (int i = 0; i < rows.length; i++) {
                        System.out.println(rows[i][0] + ": " + rows[i][1]);
                    }
                }
            } else if (choice.equals("2")) {
                printTable("My visits (number, date)", Service.myVisits(), "No visits yet.");
            } else if (choice.equals("3")) {
                changePasswordMenu();
            } else if (choice.equals("4")) {
                loggedIn = false;
            } else {
                System.out.println("Please choose a number from 1 to 4.");
            }
            if (Service.currentUser == -1) {
                loggedIn = false;
            }
        }
    }

    // ---------------------------------------------------------------- printing

    static void printTable(String title, String[][] rows, String emptyMessage) {
        System.out.println("--- " + title + " ---");
        if (rows == null) {
            System.out.println(Service.error);
            return;
        }
        if (rows.length == 0) {
            System.out.println(emptyMessage);
            return;
        }
        for (int i = 0; i < rows.length; i++) {
            String line = "";
            for (int j = 0; j < rows[i].length; j++) {
                line = line + (j == 0 ? "" : " | ") + rows[i][j];
            }
            System.out.println(line);
        }
    }

    // ---------------------------------------------------------------- safe input

    /** Reads one line. Very long input is cut off. If the input ends, the program exits safely. */
    static String readLine(String prompt) {
        System.out.print(prompt);
        if (!in.hasNextLine()) {
            System.out.println();
            System.out.println("No more input. Goodbye.");
            System.exit(0);
        }
        String line = in.nextLine();
        if (line.length() > MAX_INPUT) {
            line = line.substring(0, MAX_INPUT);
        }
        return line;
    }

    /** Passwords are hidden while typing when the program runs in a real terminal. */
    static String readPassword(String prompt) {
        java.io.Console console = System.console();
        if (console == null) {
            return readLine(prompt);
        }
        char[] chars = console.readPassword(prompt);
        if (chars == null) {
            System.out.println("No more input. Goodbye.");
            System.exit(0);
        }
        String text = new String(chars);
        java.util.Arrays.fill(chars, ' ');
        if (text.length() > MAX_INPUT) {
            text = text.substring(0, MAX_INPUT);
        }
        return text;
    }

    /** Asks until the user types a whole number (the range is checked by Service). */
    static int readInt(String prompt) {
        while (true) {
            String text = readLine(prompt).trim();
            try {
                return Integer.parseInt(text);
            } catch (NumberFormatException e) {
                System.out.println("Please type a whole number.");
            }
        }
    }

    /** Asks for a date. Enter alone means today. Returns null (after a message) if it is invalid. */
    static LocalDate readDate(String prompt) {
        String text = readLine(prompt).trim();
        if (text.isEmpty()) {
            return LocalDate.now();
        }
        try {
            return LocalDate.parse(text);
        } catch (java.time.format.DateTimeParseException e) {
            System.out.println("That is not a valid date. Use yyyy-MM-dd, for example 2026-12-12.");
            return null;
        }
    }
}
