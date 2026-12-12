import javax.swing.*;
import javax.swing.border.*;
import javax.swing.plaf.basic.BasicScrollBarUI;
import javax.swing.table.*;
import java.awt.*;
import java.awt.event.*;
import java.time.LocalDate;

/**
 * GymTrackUI - a window (Swing) version of GymTrack. This is the optional "nice design" extra.
 *
 * It does NOT contain any rules of its own. Every action calls Service.java, which does the
 * permission checks, validation, hashing, saving and audit logging. So the window and the
 * console version are exactly as secure as each other.
 *
 * Run:   javac *.java
 *        java GymTrackUI
 *
 * HOW TO READ THIS FILE
 *  1. The "page" methods (pageRegister, pageFind ...) build the screens out of buttons,
 *     text fields and tables, and call Service methods when a button is clicked.
 *  2. The small classes at the bottom (Card, Btn, ChipGroup) only draw the nice rounded look.
 *     You do not need to understand them to explain your project.
 *
 * A button click is written like this:   button.addActionListener(e -> { ...code... });
 * It means "run this code when the button is clicked".
 */
public class GymTrackUI {

    // ---------- Colours and fonts ----------
    static final Color BG = new Color(0x0E1311);        // page background
    static final Color SIDEBAR = new Color(0x151C19);
    static final Color CARD = new Color(0x1C2623);
    static final Color ROW_ALT = new Color(0x18211E);   // every second table row
    static final Color FIELD = new Color(0x121916);
    static final Color BORDER = new Color(0x2C3A35);
    static final Color SELECT = new Color(0x2B3D36);
    static final Color BTN = new Color(0x2A3733);
    static final Color BTN_HOVER = new Color(0x364641);
    static final Color TEXT = new Color(0xF4F4EE);
    static final Color MUTED = new Color(0x93A29B);
    static final Color LIME = new Color(0xC4F25B);
    static final Color LIME_HOVER = new Color(0xD7FF7E);
    static final Color GREEN = new Color(0x6EE7A0);
    static final Color RED = new Color(0xFF7A7A);

    static Font font(int style, int size) {
        return new Font("Segoe UI", style, size);
    }

    // ---------- Program state ----------
    static JFrame frame;
    static JPanel content;            // the area on the right where pages are shown
    static Btn[] navButtons;          // the menu buttons in the sidebar
    static javax.swing.Timer idleTimer;

    // =====================================================================
    //  main
    // =====================================================================
    public static void main(String[] args) {
        if (!Data.load()) {
            JOptionPane.showMessageDialog(null,
                    "The data files exist but could not be read, so the program stopped to protect them.\n"
                            + "Check the 'data' folder and try again.");
            return;
        }
        SwingUtilities.invokeLater(() -> {
            setLook();
            frame = new JFrame("GymTrack");
            frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
            frame.setSize(1120, 720);
            frame.setMinimumSize(new Dimension(980, 640));
            frame.setLocationRelativeTo(null);
            startIdleWatch();
            if (Data.userCount == 0) {
                showScreen(buildSetup());
            } else {
                showScreen(buildLogin(""));
            }
            frame.setVisible(true);
        });
    }

    static void setLook() {
        try {
            UIManager.setLookAndFeel(UIManager.getCrossPlatformLookAndFeelClassName());
        } catch (Exception e) {
            // If this fails the default look is used. Nothing else to do.
        }
    }

    static void showScreen(JPanel screen) {
        frame.setContentPane(screen);
        frame.revalidate();
        frame.repaint();
    }

    /**
     * Session timeout. Any mouse or key use counts as activity. Every 5 seconds a timer checks
     * whether the user has been idle too long, and if so signs them out.
     */
    static void startIdleWatch() {
        Toolkit.getDefaultToolkit().addAWTEventListener(event -> {
            if (Service.currentUser != -1) {
                Service.touch();
            }
        }, AWTEvent.MOUSE_EVENT_MASK | AWTEvent.KEY_EVENT_MASK);

        idleTimer = new javax.swing.Timer(5000, e -> {
            if (Service.sessionExpired()) {
                showScreen(buildLogin("You were signed out because of inactivity."));
            }
        });
        idleTimer.start();
    }

    /** True if the user is still signed in. Otherwise goes back to the sign-in screen. */
    static boolean stillSignedIn() {
        if (Service.currentUser == -1) {
            showScreen(buildLogin("Your session ended. Please sign in again."));
            return false;
        }
        return true;
    }

    static boolean isGood(String message) {
        return Service.isGood(message);
    }

    /** Messages that contain a one-time temporary password are shown in a box that can be copied. */
    static void showSecret(String message) {
        JTextArea area = new JTextArea(message, 5, 34);
        area.setLineWrap(true);
        area.setWrapStyleWord(true);
        area.setEditable(false);
        area.setFont(font(Font.PLAIN, 14));
        JOptionPane.showMessageDialog(frame, new JScrollPane(area), "Write this down - shown only once",
                JOptionPane.INFORMATION_MESSAGE);
    }

    static String plainRole() {
        String role = Service.role();
        return role.substring(0, 1).toUpperCase() + role.substring(1);
    }

    // =====================================================================
    //  Screens before the app: first-run setup, sign-in, forced password change
    // =====================================================================

    /** The big title panel on the left of the three first screens. */
    static JPanel leftPanel() {
        JPanel left = new JPanel();
        left.setLayout(new BoxLayout(left, BoxLayout.Y_AXIS));
        left.setBackground(SIDEBAR);
        left.setBorder(new EmptyBorder(60, 64, 60, 64));
        left.add(Box.createVerticalGlue());
        left.add(text("GymTrack", 60, Font.BOLD, LIME));
        left.add(Box.createVerticalStrut(12));
        left.add(text("<html>Memberships, check-ins and attendance.<br>One place, no notebook.</html>", 20, Font.PLAIN, TEXT));
        left.add(Box.createVerticalStrut(28));
        left.add(text("Secure sign-in  |  Role based access  |  Private member data", 14, Font.PLAIN, MUTED));
        left.add(Box.createVerticalGlue());
        return left;
    }

    static JPanel twoSides(JPanel right) {
        JPanel screen = new JPanel(new GridLayout(1, 2));
        screen.add(leftPanel());
        screen.add(right);
        return screen;
    }

    static Card centeredCard(JPanel right) {
        right.setLayout(new GridBagLayout());
        right.setBackground(BG);
        Card card = new Card();
        card.fixedWidth = 400;
        card.setBorder(new EmptyBorder(36, 36, 36, 36));
        card.setLayout(new BoxLayout(card, BoxLayout.Y_AXIS));
        right.add(card);
        return card;
    }

    static JPasswordField passwordField() {
        JPasswordField f = new JPasswordField();
        styleField(f);
        return f;
    }

    static void addField(Card card, String label, JComponent field) {
        card.add(fieldLabel(label));
        card.add(Box.createVerticalStrut(6));
        card.add(field);
        card.add(Box.createVerticalStrut(14));
    }

    static Btn wideButton(String label, int kind) {
        Btn b = new Btn(label, kind);
        b.setAlignmentX(Component.LEFT_ALIGNMENT);
        b.setMaximumSize(new Dimension(Integer.MAX_VALUE, 46));
        return b;
    }

    /** Shown only the very first time: there are no accounts yet, so the owner creates theirs. */
    static JPanel buildSetup() {
        JPanel right = new JPanel();
        Card card = centeredCard(right);

        JTextField username = new JTextField();
        styleField(username);
        JPasswordField password = passwordField();
        JPasswordField confirm = passwordField();
        JLabel message = messageLabel();
        Btn create = wideButton("Create owner account", PRIMARY);

        card.add(text("Welcome", 28, Font.BOLD, TEXT));
        card.add(Box.createVerticalStrut(4));
        card.add(text("First run: create the owner account", 14, Font.PLAIN, MUTED));
        card.add(Box.createVerticalStrut(24));
        addField(card, "Owner username (3-20 letters or digits)", username);
        addField(card, "Password (8+ characters, letter and digit)", password);
        addField(card, "Repeat the password", confirm);
        card.add(message);
        card.add(Box.createVerticalStrut(10));
        card.add(create);

        create.addActionListener(e -> {
            String result = Service.setupOwner(username.getText().trim(),
                    new String(password.getPassword()), new String(confirm.getPassword()));
            if (isGood(result)) {
                showScreen(buildLogin(result));
            } else {
                password.setText("");
                confirm.setText("");
                setMsg(message, result);
            }
        });
        return twoSides(right);
    }

    static JPanel buildLogin(String notice) {
        JPanel right = new JPanel();
        Card card = centeredCard(right);

        JTextField username = new JTextField();
        styleField(username);
        JPasswordField password = passwordField();
        JLabel message = messageLabel();
        if (!notice.isEmpty()) {
            setMsg(message, notice);
        }
        Btn signIn = wideButton("Sign in", PRIMARY);

        card.add(text("Welcome back", 28, Font.BOLD, TEXT));
        card.add(Box.createVerticalStrut(4));
        card.add(text("Sign in to your account", 14, Font.PLAIN, MUTED));
        card.add(Box.createVerticalStrut(28));
        addField(card, "Username", username);
        addField(card, "Password", password);
        card.add(message);
        card.add(Box.createVerticalStrut(10));
        card.add(signIn);

        // What happens when the button is clicked (or Enter is pressed)
        Runnable doLogin = () -> {
            String result = Service.login(username.getText(), new String(password.getPassword()));
            if (!isGood(result)) {
                password.setText("");
                setMsg(message, result);
            } else if (Service.mustChangePassword()) {
                showScreen(buildForcedChange());
            } else {
                showScreen(buildApp());
            }
        };
        signIn.addActionListener(e -> doLogin.run());
        password.addActionListener(e -> doLogin.run());
        username.addActionListener(e -> password.requestFocus());
        return twoSides(right);
    }

    /** A new account (or a reset one) has a temporary password: the user must choose their own. */
    static JPanel buildForcedChange() {
        JPanel right = new JPanel();
        Card card = centeredCard(right);

        JPasswordField current = passwordField();
        JPasswordField first = passwordField();
        JPasswordField second = passwordField();
        JLabel message = messageLabel();
        Btn change = wideButton("Save new password", PRIMARY);
        Btn cancel = wideButton("Sign out", SECONDARY);

        card.add(text("Choose your password", 26, Font.BOLD, TEXT));
        card.add(Box.createVerticalStrut(4));
        card.add(text("You signed in with a temporary password.", 14, Font.PLAIN, MUTED));
        card.add(Box.createVerticalStrut(22));
        addField(card, "Temporary password", current);
        addField(card, "New password (8+ characters, letter and digit)", first);
        addField(card, "Repeat the new password", second);
        card.add(message);
        card.add(Box.createVerticalStrut(10));
        card.add(change);
        card.add(Box.createVerticalStrut(8));
        card.add(cancel);

        change.addActionListener(e -> {
            String result = Service.changePassword(new String(current.getPassword()),
                    new String(first.getPassword()), new String(second.getPassword()));
            if (isGood(result)) {
                showScreen(buildApp());
            } else if (Service.currentUser == -1) {
                showScreen(buildLogin(result));
            } else {
                setMsg(message, result);
            }
        });
        cancel.addActionListener(e -> {
            Service.logout();
            showScreen(buildLogin(""));
        });
        return twoSides(right);
    }

    // =====================================================================
    //  Main app (sidebar + content)
    // =====================================================================
    static JPanel buildApp() {
        String role = Service.role();
        String[] items;
        if (role.equals("owner")) {
            items = new String[]{"Dashboard", "Register member", "Renew membership", "Find member", "Expiries",
                    "Attendance", "Reviews", "Accounts", "Audit log", "Change password"};
        } else if (role.equals("trainer")) {
            items = new String[]{"My members", "My attendance", "Find member", "Attendance", "Change password"};
        } else {
            items = new String[]{"My membership", "My visits", "Review my coach", "Change password"};
        }

        JPanel app = new JPanel(new BorderLayout());
        app.setBackground(BG);
        content = new JPanel(new BorderLayout());
        content.setBackground(BG);
        content.setBorder(new EmptyBorder(32, 36, 32, 36));
        app.add(buildSidebar(items), BorderLayout.WEST);
        app.add(content, BorderLayout.CENTER);

        navButtons[0].doClick();      // open the first page
        return app;
    }

    static JPanel buildSidebar(String[] items) {
        JPanel side = new JPanel();
        side.setLayout(new BoxLayout(side, BoxLayout.Y_AXIS));
        side.setBackground(SIDEBAR);
        side.setBorder(new EmptyBorder(26, 18, 20, 18));
        side.setPreferredSize(new Dimension(250, 100));

        side.add(text("GymTrack", 26, Font.BOLD, LIME));
        side.add(Box.createVerticalStrut(2));
        side.add(text(plainRole() + " account", 13, Font.PLAIN, MUTED));
        side.add(Box.createVerticalStrut(22));

        navButtons = new Btn[items.length];
        for (int i = 0; i < items.length; i++) {
            final String pageName = items[i];
            Btn b = new Btn(pageName, NAV);
            b.setAlignmentX(Component.LEFT_ALIGNMENT);
            b.setMaximumSize(new Dimension(Integer.MAX_VALUE, 42));
            b.addActionListener(e -> {
                if (!stillSignedIn()) {
                    return;
                }
                for (int k = 0; k < navButtons.length; k++) {
                    navButtons[k].active = (navButtons[k] == b);
                    navButtons[k].repaint();
                }
                openPage(pageName);
            });
            navButtons[i] = b;
            side.add(b);
            side.add(Box.createVerticalStrut(3));
        }

        side.add(Box.createVerticalGlue());
        side.add(text("Signed in as", 12, Font.PLAIN, MUTED));
        side.add(Box.createVerticalStrut(2));
        side.add(text(Service.username(), 16, Font.BOLD, TEXT));
        side.add(Box.createVerticalStrut(12));
        Btn logout = wideButton("Log out", SECONDARY);
        logout.addActionListener(e -> {
            Service.logout();
            showScreen(buildLogin(""));
        });
        side.add(logout);
        return side;
    }

    static void openPage(String name) {
        JPanel p;
        switch (name) {
            case "Dashboard":         p = pageDashboard(); break;
            case "Register member":   p = pageRegister(); break;
            case "Renew membership":  p = pageRenew(); break;
            case "Find member":       p = pageFind(); break;
            case "Expiries":          p = pageExpiries(); break;
            case "Attendance":        p = pageAttendance(); break;
            case "Reviews":           p = pageReviews(); break;
            case "My attendance":     p = pageMyAttendance(); break;
            case "Review my coach":   p = pageReviewCoach(); break;
            case "Accounts":          p = pageAccounts(); break;
            case "Audit log":         p = pageAudit(); break;
            case "My members":       p = pageMyMembers(); break;
            case "My membership":     p = pageMyMembership(); break;
            case "My visits":         p = pageMyVisits(); break;
            default:                  p = pageChangePassword(); break;
        }
        content.removeAll();
        content.add(p, BorderLayout.CENTER);
        content.revalidate();
        content.repaint();
    }

    /** Title and subtitle on top, the given body underneath. */
    static JPanel page(String title, String subtitle, JComponent body) {
        JPanel p = new JPanel(new BorderLayout(0, 24));
        p.setOpaque(false);
        JPanel head = new JPanel();
        head.setLayout(new BoxLayout(head, BoxLayout.Y_AXIS));
        head.setOpaque(false);
        head.add(text(title, 30, Font.BOLD, TEXT));
        head.add(Box.createVerticalStrut(4));
        JLabel sub = text(subtitle, 14, Font.PLAIN, MUTED);
        sub.setBorder(new EmptyBorder(0, 0, 0, 16));
        head.add(sub);
        p.add(head, BorderLayout.NORTH);
        p.add(body, BorderLayout.CENTER);
        return p;
    }

    /** Puts rows from Service into a table. A null result means the action was refused. */
    static void fill(DefaultTableModel model, String[][] rows) {
        model.setRowCount(0);
        if (rows == null) {
            stillSignedIn();
            return;
        }
        for (int i = 0; i < rows.length; i++) {
            model.addRow(rows[i]);
        }
    }

    // ---------- Owner pages ----------

    static JPanel pageDashboard() {
        int[] numbers = Service.stats();
        if (numbers == null) {
            numbers = new int[]{0, 0, 0, 0};
        }
        JPanel stats = new JPanel(new GridLayout(1, 4, 16, 0));
        stats.setOpaque(false);
        stats.setPreferredSize(new Dimension(100, 112));
        stats.add(statCard("Members", String.valueOf(numbers[0]), TEXT));
        stats.add(statCard("Active", String.valueOf(numbers[1]), GREEN));
        stats.add(statCard("Expired", String.valueOf(numbers[2]), RED));
        stats.add(statCard("Checked in today", String.valueOf(numbers[3]), LIME));

        JTable table = makeTable(new String[]{"ID", "Name", "Valid through", "Phone"});
        fill((DefaultTableModel) table.getModel(), Service.expiries(false));

        JPanel list = new JPanel(new BorderLayout(0, 12));
        list.setOpaque(false);
        list.add(text("Expiring in the next 7 days", 18, Font.BOLD, TEXT), BorderLayout.NORTH);
        list.add(tableCard(table), BorderLayout.CENTER);

        JPanel body = new JPanel(new BorderLayout(0, 28));
        body.setOpaque(false);
        body.add(stats, BorderLayout.NORTH);
        body.add(list, BorderLayout.CENTER);
        return page("Dashboard", "Overview for " + LocalDate.now(), body);
    }

    static JPanel pageRegister() {
        Card card = formCard(760);

        JTextField name = new JTextField();
        JTextField phone = new JTextField();
        JTextField payment = new JTextField();
        JTextField loginName = new JTextField();
        styleField(name);
        styleField(phone);
        styleField(payment);
        styleField(loginName);

        ChipGroup plan = new ChipGroup(new String[]{"1", "3", "6", "12"}, new String[]{"1", "3", "6", "12"}, null);

        // One chip per trainer
        String[][] trainers = Service.trainers();
        if (trainers == null) {
            trainers = new String[0][];
        }
        if (trainers.length == 0) {
            card.add(text("There are no trainers yet. Add a trainer first (Accounts page).", 15, Font.PLAIN, RED));
            return page("Register member", "Add a new member and give them a login.", leftAligned(card));
        }
        String[] trainerLabels = new String[trainers.length];
        String[] trainerIds = new String[trainers.length];
        for (int i = 0; i < trainers.length; i++) {
            trainerIds[i] = trainers[i][0];
            trainerLabels[i] = trainers[i][1];
        }
        ChipGroup trainer = new ChipGroup(trainerLabels, trainerIds, null);

        JLabel message = messageLabel();
        Btn register = new Btn("Register member", PRIMARY);
        register.setAlignmentX(Component.LEFT_ALIGNMENT);

        card.add(row(block("Full name", name), block("Phone (11 digits, starts with 01)", phone)));
        card.add(Box.createVerticalStrut(18));
        card.add(row(block("Plan (months)", plan), block("Trainer", trainer)));
        card.add(Box.createVerticalStrut(18));
        card.add(row(block("First payment (EGP)", payment), block("Login username (empty = from the name)", loginName)));
        card.add(Box.createVerticalStrut(24));
        card.add(register);
        card.add(Box.createVerticalStrut(14));
        card.add(message);

        register.addActionListener(e -> {
            String result = Service.registerMember(name.getText(), phone.getText(),
                    Integer.parseInt(plan.getValue()), Integer.parseInt(trainer.getValue()), payment.getText(),
                    loginName.getText());
            if (isGood(result)) {
                name.setText("");
                phone.setText("");
                payment.setText("");
                loginName.setText("");
                setMsg(message, "Done. Member registered.");
                showSecret(result);
            } else {
                setMsg(message, result);
                stillSignedIn();
            }
        });
        return page("Register member", "Add a new member. They get a login with a one-time password.", leftAligned(card));
    }

    static JPanel pageRenew() {
        Card card = formCard(760);

        JTextField id = new JTextField();
        JTextField pay = new JTextField();
        styleField(id);
        styleField(pay);
        ChipGroup plan = new ChipGroup(new String[]{"1", "3", "6", "12"}, new String[]{"1", "3", "6", "12"}, null);
        JLabel message = messageLabel();
        Btn renew = new Btn("Renew membership", PRIMARY);
        renew.setAlignmentX(Component.LEFT_ALIGNMENT);

        card.add(row(block("Member ID", id), block("Plan (months)", plan)));
        card.add(Box.createVerticalStrut(18));
        card.add(row(block("Payment (EGP)", pay), empty()));
        card.add(Box.createVerticalStrut(24));
        card.add(renew);
        card.add(Box.createVerticalStrut(14));
        card.add(message);

        renew.addActionListener(e -> {
            String result = Service.renewMembership(id.getText(), Integer.parseInt(plan.getValue()), pay.getText());
            setMsg(message, result);
            if (isGood(result)) {
                id.setText("");
                pay.setText("");
            } else {
                stillSignedIn();
            }
        });
        return page("Renew membership", "Record a payment and extend a membership.", leftAligned(card));
    }

    static JPanel pageExpiries() {
        JTable table = makeTable(new String[]{"ID", "Name", "Valid through", "Phone"});
        DefaultTableModel model = (DefaultTableModel) table.getModel();
        fill(model, Service.expiries(true));

        ChipGroup filter = new ChipGroup(new String[]{"Already expired", "Next 7 days"}, new String[]{"1", "2"},
                null);
        // When a chip is clicked, reload the table
        for (int i = 0; i < filter.chips.length; i++) {
            filter.chips[i].addActionListener(e -> SwingUtilities.invokeLater(
                    () -> fill(model, Service.expiries(filter.getValue().equals("1")))));
        }

        JPanel body = new JPanel(new BorderLayout(0, 16));
        body.setOpaque(false);
        body.add(filter, BorderLayout.NORTH);
        body.add(tableCard(table), BorderLayout.CENTER);
        return page("Expiries", "Members who need to renew.", body);
    }

    static JPanel pageAccounts() {
        JTable table = makeTable(new String[]{"Username", "Role", "Status"});
        table.getColumnModel().getColumn(0).setMaxWidth(260);
        table.getColumnModel().getColumn(0).setPreferredWidth(220);
        DefaultTableModel model = (DefaultTableModel) table.getModel();
        fill(model, Service.accounts());

        JTextField username = new JTextField();
        styleField(username);
        username.setPreferredSize(new Dimension(220, 44));
        Btn add = new Btn("Add trainer", PRIMARY);
        Btn reset = new Btn("Reset password", SECONDARY);
        Btn unlock = new Btn("Unlock", SECONDARY);
        Btn remove = new Btn("Remove...", SECONDARY);
        JLabel message = messageLabel();

        add.addActionListener(e -> {
            String result = Service.addTrainer(username.getText());
            accountResult(result, message, model);
            if (isGood(result)) {
                username.setText("");
            }
        });
        reset.addActionListener(e -> accountResult(Service.resetPassword(username.getText()), message, model));
        unlock.addActionListener(e -> accountResult(Service.unlockAccount(username.getText()), message, model));
        table.getSelectionModel().addListSelectionListener(e -> {
            int row = table.getSelectedRow();
            if (!e.getValueIsAdjusting() && row >= 0) {
                username.setText(String.valueOf(model.getValueAt(row, 0)));
            }
        });
        remove.addActionListener(e -> removeAccountDialog(username.getText(), message, model, username));

        JPanel row = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        row.setOpaque(false);
        row.add(username);
        row.add(Box.createHorizontalStrut(12));
        row.add(add);
        row.add(Box.createHorizontalStrut(12));
        row.add(reset);
        row.add(Box.createHorizontalStrut(12));
        row.add(unlock);
        row.add(Box.createHorizontalStrut(12));
        row.add(remove);

        JPanel form = new JPanel();
        form.setLayout(new BoxLayout(form, BoxLayout.Y_AXIS));
        form.setOpaque(false);
        form.add(fieldLabel("Username (a new trainer's name, or an existing account)"));
        form.add(Box.createVerticalStrut(6));
        row.setAlignmentX(Component.LEFT_ALIGNMENT);
        form.add(row);

        JPanel top = new JPanel(new BorderLayout(0, 10));
        top.setOpaque(false);
        top.add(form, BorderLayout.NORTH);
        top.add(message, BorderLayout.CENTER);

        JPanel body = new JPanel(new BorderLayout(0, 16));
        body.setOpaque(false);
        body.add(top, BorderLayout.NORTH);
        body.add(tableCard(table), BorderLayout.CENTER);
        return page("Accounts", "Add trainers, reset passwords, unlock accounts, remove a member or coach.", body);
    }

    /** Asks the owner to confirm, and to choose a replacement when a coach still has members. */
    static void removeAccountDialog(String username, JLabel message, DefaultTableModel model, JTextField box) {
        String[] info = Service.removalInfo(username);
        if (info == null) {
            setMsg(message, Service.error);
            return;
        }
        String takeover = "";
        if (info[0].equals("trainer") && !info[1].equals("0")) {
            String[][] coaches = Service.trainers();
            java.util.ArrayList<String> options = new java.util.ArrayList<>();
            for (int i = 0; coaches != null && i < coaches.length; i++) {
                if (!coaches[i][1].equalsIgnoreCase(username.trim())) {
                    options.add(coaches[i][1]);
                }
            }
            if (options.isEmpty()) {
                setMsg(message, "Add another coach first, so the " + info[1] + " member(s) have someone to train them.");
                return;
            }
            Object pick = JOptionPane.showInputDialog(null,
                    "This coach has " + info[1] + " member(s). Who takes them over?",
                    "Remove coach", JOptionPane.QUESTION_MESSAGE, null, options.toArray(), options.get(0));
            if (pick == null) {
                return;
            }
            takeover = pick.toString();
        }
        int ok = JOptionPane.showConfirmDialog(null, info[2] + "\n\nThis cannot be undone. Remove it?",
                "Confirm removal", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
        if (ok != JOptionPane.YES_OPTION) {
            return;
        }
        String result = Service.removeAccount(username, takeover);
        setMsg(message, result);
        if (isGood(result)) {
            box.setText("");
        }
        fill(model, Service.accounts());
    }

    static void accountResult(String result, JLabel message, DefaultTableModel model) {
        if (isGood(result) && result.contains("Temporary password")) {
            setMsg(message, "Done. The temporary password is shown in a box.");
            showSecret(result);
        } else {
            setMsg(message, result);
        }
        fill(model, Service.accounts());
    }

    static JPanel pageAudit() {
        JTable table = makeTable(new String[]{"Recent activity (newest first)"});
        table.getColumnModel().getColumn(0).setMaxWidth(100000);
        DefaultTableModel model = (DefaultTableModel) table.getModel();
        String[] lines = Service.auditLines();
        if (lines == null) {
            stillSignedIn();
            lines = new String[0];
        }
        for (int i = lines.length - 1; i >= 0; i--) {
            model.addRow(new String[]{lines[i]});
        }
        return page("Audit log", "Sign-ins, failed attempts, changes. Passwords are never written here.", tableCard(table));
    }

    // ---------- Owner and trainer pages ----------

    static JPanel pageFind() {
        JTextField id = new JTextField();
        styleField(id);
        Btn search = new Btn("Search", PRIMARY);

        JPanel searchRow = new JPanel(new BorderLayout(12, 0));
        searchRow.setOpaque(false);
        searchRow.setPreferredSize(new Dimension(560, 46));
        searchRow.add(id, BorderLayout.CENTER);
        searchRow.add(search, BorderLayout.EAST);

        JPanel result = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        result.setOpaque(false);

        Runnable doSearch = () -> {
            result.removeAll();
            String[][] rows = Service.memberDetails(id.getText());
            if (rows == null) {
                result.add(text(Service.error, 15, Font.PLAIN, RED));
            } else {
                result.add(infoCard(rows));
            }
            result.revalidate();
            result.repaint();
        };
        search.addActionListener(e -> doSearch.run());
        id.addActionListener(e -> doSearch.run());

        JPanel body = new JPanel(new BorderLayout(0, 20));
        body.setOpaque(false);
        body.add(leftAligned(searchRow), BorderLayout.NORTH);
        body.add(result, BorderLayout.CENTER);
        return page("Find member", "Search by member ID.", body);
    }

    /** Shows label/value rows. Which rows exist was already decided by Service (owner sees more). */
    static Card infoCard(String[][] rows) {
        Card card = new Card();
        card.fixedWidth = 560;
        card.setLayout(new GridLayout(0, 2, 16, 16));
        for (int i = 0; i < rows.length; i++) {
            Color color = TEXT;
            if (rows[i][0].equals("Status")) {
                color = rows[i][1].equals("ACTIVE") ? GREEN : RED;
            } else if (rows[i][0].equals("Payment")) {
                color = rows[i][1].startsWith("Paid") ? GREEN : RED;
            }
            card.add(text(rows[i][0], 14, Font.PLAIN, MUTED));
            card.add(text(rows[i][1], 16, Font.BOLD, color));
        }
        return card;
    }

    static JPanel pageAttendance() {
        boolean isOwner = Service.role().equals("owner");
        JTextField date = new JTextField(LocalDate.now().toString());
        styleField(date);
        date.setPreferredSize(new Dimension(200, 44));
        Btn show = new Btn("Show", PRIMARY);
        JLabel info = text(" ", 14, Font.PLAIN, MUTED);

        // The owner can switch between member attendance and coach attendance
        ChipGroup who = new ChipGroup(new String[]{"Members", "Coaches"}, new String[]{"m", "c"}, null);

        JTable table = makeTable(new String[]{"Member ID", "Name"});
        DefaultTableModel model = (DefaultTableModel) table.getModel();

        Runnable doShow = () -> {
            boolean coaches = isOwner && who.getValue().equals("c");
            model.setColumnIdentifiers(coaches ? new String[]{"Coach", "Clocked in at"} : new String[]{"Member ID", "Name"});
            LocalDate d = Security.parseDate(date.getText());
            if (d == null) {
                model.setRowCount(0);
                info.setForeground(RED);
                info.setText("Use the format yyyy-MM-dd (not in the future), for example 2026-11-30.");
                return;
            }
            String[][] rows = coaches ? Service.coachAttendance(d) : Service.attendance(d);
            fill(model, rows);
            info.setForeground(MUTED);
            info.setText("Total on " + d + ": " + (rows == null ? 0 : rows.length));
        };
        show.addActionListener(e -> doShow.run());
        date.addActionListener(e -> doShow.run());
        for (int i = 0; i < who.chips.length; i++) {
            // invokeLater: let the chip finish selecting itself first, then reload
            who.chips[i].addActionListener(e -> SwingUtilities.invokeLater(doShow));
        }

        JPanel row = new JPanel(new FlowLayout(FlowLayout.LEFT, 12, 0));
        row.setOpaque(false);
        if (isOwner) {
            row.add(who);
        }
        row.add(date);
        row.add(show);
        row.add(info);

        JPanel body = new JPanel(new BorderLayout(0, 16));
        body.setOpaque(false);
        body.add(row, BorderLayout.NORTH);
        body.add(tableCard(table), BorderLayout.CENTER);
        doShow.run();     // show today straight away
        return page("Attendance", isOwner ? "Who came in on a given day: members or coaches." : "Who came in on a given day (yyyy-MM-dd).", body);
    }

    /** Owner only: what members said about their coaches. */
    static JPanel pageReviews() {
        String[][] summary = Service.reviewSummary();
        String line = " ";
        if (summary != null) {
            line = "";
            for (int i = 0; i < summary.length; i++) {
                line = line + (i == 0 ? "" : "     ") + summary[i][0] + ": " + summary[i][2] + " (" + summary[i][1] + ")";
            }
            if (summary.length == 0) {
                line = "No coaches yet.";
            }
        }
        JTable table = makeTable(new String[]{"Date", "Coach", "Rating", "Comment", "Member"});
        table.getColumnModel().getColumn(1).setPreferredWidth(100);
        table.getColumnModel().getColumn(2).setPreferredWidth(90);
        table.getColumnModel().getColumn(3).setPreferredWidth(340);
        table.getColumnModel().getColumn(4).setPreferredWidth(160);
        fill((DefaultTableModel) table.getModel(), Service.reviews());

        // Long comments are cut in the table, so the selected review is shown in full underneath
        JLabel full = text("Select a review to read the whole comment.", 14, Font.PLAIN, MUTED);
        full.setPreferredSize(new Dimension(100, 70));
        full.setVerticalAlignment(SwingConstants.TOP);
        DefaultTableModel reviewModel = (DefaultTableModel) table.getModel();
        table.getSelectionModel().addListSelectionListener(e -> {
            int row = table.getSelectedRow();
            if (row != -1 && !e.getValueIsAdjusting()) {
                String comment = String.valueOf(reviewModel.getValueAt(row, 3));
                comment = comment.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
                full.setForeground(TEXT);
                full.setText("<html><div width='700'>" + comment + "</div></html>");
            }
        });

        JPanel body = new JPanel(new BorderLayout(0, 16));
        body.setOpaque(false);
        body.add(text(line, 15, Font.BOLD, LIME), BorderLayout.NORTH);
        body.add(tableCard(table), BorderLayout.CENTER);
        body.add(full, BorderLayout.SOUTH);
        return page("Coach reviews", "Private: only the owner can read these. Average rating (number of reviews) per coach.", body);
    }

    // ---------- Trainer page ----------

    static JPanel pageMyMembers() {
        JTable table = makeTable(new String[]{"ID", "Name", "Valid through", "Status"});
        DefaultTableModel model = (DefaultTableModel) table.getModel();
        fill(model, Service.myMembers());

        Btn checkIn = new Btn("Check in selected member", PRIMARY);
        JLabel message = messageLabel();
        checkIn.addActionListener(e -> {
            int row = table.getSelectedRow();
            if (row == -1) {
                setMsg(message, "Select a member in the table first.");
                return;
            }
            String idText = (String) model.getValueAt(row, 0);
            String result = Service.checkIn(idText);
            setMsg(message, result);
            if (!isGood(result)) {
                stillSignedIn();
            }
        });

        JPanel bottom = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        bottom.setOpaque(false);
        bottom.add(checkIn);
        bottom.add(Box.createHorizontalStrut(16));
        bottom.add(message);

        JPanel body = new JPanel(new BorderLayout(0, 16));
        body.setOpaque(false);
        body.add(tableCard(table), BorderLayout.CENTER);
        body.add(bottom, BorderLayout.SOUTH);
        return page("My members", "Select a member, then check them in.", body);
    }

    /** A trainer records their own attendance with one button. */
    static JPanel pageMyAttendance() {
        JTable table = makeTable(new String[]{"Date", "Clocked in at"});
        DefaultTableModel model = (DefaultTableModel) table.getModel();
        fill(model, Service.myCoachAttendance());

        Btn clock = new Btn("Clock in now", PRIMARY);
        JLabel message = messageLabel();
        clock.addActionListener(e -> {
            String result = Service.coachClockIn();
            setMsg(message, result);
            if (stillSignedIn()) {
                fill(model, Service.myCoachAttendance());
            }
        });

        JPanel bottom = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        bottom.setOpaque(false);
        bottom.add(clock);
        bottom.add(Box.createHorizontalStrut(16));
        bottom.add(message);

        JPanel body = new JPanel(new BorderLayout(0, 16));
        body.setOpaque(false);
        body.add(bottom, BorderLayout.NORTH);
        body.add(tableCard(table), BorderLayout.CENTER);
        return page("My attendance", "Press the button when you arrive. Once per day.", body);
    }

    // ---------- Member pages ----------

    static JPanel pageMyMembership() {
        String[][] rows = Service.myMembership();
        if (rows == null) {
            return page("My membership", Service.error, new JPanel());
        }
        JPanel stats = new JPanel(new GridLayout(1, 3, 16, 0));
        stats.setOpaque(false);
        stats.setPreferredSize(new Dimension(100, 112));
        stats.add(statCard("Valid through", rows[2][1], TEXT));
        stats.add(statCard("Status", rows[3][1], rows[3][1].equals("ACTIVE") ? GREEN : RED));
        stats.add(statCard("Total visits", rows[4][1], LIME));

        Btn checkIn = new Btn("Check in now", PRIMARY);
        JLabel message = messageLabel();
        checkIn.addActionListener(e -> {
            String result = Service.selfCheckIn();
            setMsg(message, result);
            stillSignedIn();
        });
        JPanel action = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        action.setOpaque(false);
        action.add(checkIn);
        action.add(Box.createHorizontalStrut(16));
        action.add(message);

        JPanel body = new JPanel(new BorderLayout(0, 28));
        body.setOpaque(false);
        body.add(stats, BorderLayout.NORTH);
        body.add(action, BorderLayout.CENTER);
        return page("Hello, " + rows[0][1], "Member ID " + rows[1][1] + ". Press the button when you arrive at the gym.", body);
    }

    static JPanel pageMyVisits() {
        JTable table = makeTable(new String[]{"#", "Date"});
        DefaultTableModel model = (DefaultTableModel) table.getModel();
        String[][] rows = Service.myVisits();
        fill(model, rows);
        return page("My visits", "Total visits: " + (rows == null ? 0 : rows.length), tableCard(table));
    }

    /** A member rates their coach. The review goes to the owner only. */
    static JPanel pageReviewCoach() {
        String coach = Service.myCoach();
        Card card = formCard(760);
        if (coach.isEmpty()) {
            card.add(text(Service.error, 15, Font.PLAIN, RED));
            return page("Review my coach", "Tell the owner how your coach is doing.", leftAligned(card));
        }
        ChipGroup rating = new ChipGroup(new String[]{"1", "2", "3", "4", "5"}, new String[]{"1", "2", "3", "4", "5"}, null);
        rating.selected = 4;
        rating.refreshChips();

        JTextArea comment = new JTextArea(5, 30);
        comment.setLineWrap(true);
        comment.setWrapStyleWord(true);
        comment.setFont(font(Font.PLAIN, 15));
        comment.setBackground(FIELD);
        comment.setForeground(TEXT);
        comment.setCaretColor(LIME);
        comment.setBorder(new CompoundBorder(new LineBorder(BORDER, 1, true), new EmptyBorder(10, 12, 10, 12)));
        JPanel commentBox = new JPanel(new BorderLayout());
        commentBox.setOpaque(false);
        commentBox.add(comment, BorderLayout.CENTER);

        JLabel message = messageLabel();
        Btn send = new Btn("Send review", PRIMARY);
        send.setAlignmentX(Component.LEFT_ALIGNMENT);

        card.add(text("Your coach: " + coach, 18, Font.BOLD, TEXT));
        card.add(Box.createVerticalStrut(18));
        card.add(block("Rating (1 = poor, 5 = excellent)", rating));
        card.add(Box.createVerticalStrut(18));
        card.add(block("Your comment (3 to 500 characters)", commentBox));
        card.add(Box.createVerticalStrut(24));
        card.add(send);
        card.add(Box.createVerticalStrut(14));
        card.add(message);

        send.addActionListener(e -> {
            String result = Service.submitReview(Integer.parseInt(rating.getValue()), comment.getText());
            setMsg(message, result);
            if (isGood(result)) {
                comment.setText("");
            } else {
                stillSignedIn();
            }
        });
        return page("Review my coach", "Only the owner can read your review.", leftAligned(card));
    }

    // ---------- Everyone ----------

    static JPanel pageChangePassword() {
        Card card = formCard(760);
        JPasswordField current = passwordField();
        JPasswordField first = passwordField();
        JPasswordField second = passwordField();
        JLabel message = messageLabel();
        Btn change = new Btn("Change password", PRIMARY);
        change.setAlignmentX(Component.LEFT_ALIGNMENT);

        card.add(row(block("Current password", current), empty()));
        card.add(Box.createVerticalStrut(18));
        card.add(row(block("New password (8+ characters, letter and digit)", first),
                block("Repeat the new password", second)));
        card.add(Box.createVerticalStrut(24));
        card.add(change);
        card.add(Box.createVerticalStrut(14));
        card.add(message);

        change.addActionListener(e -> {
            String result = Service.changePassword(new String(current.getPassword()),
                    new String(first.getPassword()), new String(second.getPassword()));
            current.setText("");
            if (isGood(result)) {
                first.setText("");
                second.setText("");
            }
            if (Service.currentUser == -1) {
                showScreen(buildLogin(result));
            } else {
                setMsg(message, result);
            }
        });
        return page("Change password", "Choose a password only you know.", leftAligned(card));
    }

    // =====================================================================
    //  SMALL HELPERS for building the look
    // =====================================================================

    static JLabel text(String s, int size, int style, Color color) {
        JLabel l = new JLabel(s);
        l.setFont(font(style, size));
        l.setForeground(color);
        l.setAlignmentX(Component.LEFT_ALIGNMENT);
        return l;
    }

    static JLabel fieldLabel(String s) {
        return text(s, 13, Font.BOLD, MUTED);
    }

    static JLabel messageLabel() {
        JLabel l = text(" ", 14, Font.PLAIN, MUTED);
        l.setVerticalAlignment(SwingConstants.TOP);
        return l;
    }

    /** Shows a message under a form: green if it starts with "Done", otherwise red. */
    static void setMsg(JLabel label, String message) {
        label.setForeground(isGood(message) ? GREEN : RED);
        String safe = message.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
        label.setText("<html><div width='290'>" + safe + "</div></html>");
    }

    static void styleField(JTextField f) {
        f.setFont(font(Font.PLAIN, 15));
        f.setBackground(FIELD);
        f.setForeground(TEXT);
        f.setCaretColor(LIME);
        f.setSelectionColor(SELECT);
        f.setSelectedTextColor(TEXT);
        f.setBorder(fieldBorder(BORDER));
        f.setPreferredSize(new Dimension(200, 44));
        f.setMaximumSize(new Dimension(Integer.MAX_VALUE, 44));
        f.setAlignmentX(Component.LEFT_ALIGNMENT);
        f.addFocusListener(new FocusAdapter() {
            public void focusGained(FocusEvent e) {
                f.setBorder(fieldBorder(LIME));
            }

            public void focusLost(FocusEvent e) {
                f.setBorder(fieldBorder(BORDER));
            }
        });
    }

    static Border fieldBorder(Color c) {
        return new CompoundBorder(new LineBorder(c, 1), new EmptyBorder(0, 12, 0, 12));
    }

    static Card formCard(int width) {
        Card card = new Card();
        card.fixedWidth = width;
        card.setBorder(new EmptyBorder(32, 32, 32, 32));
        card.setLayout(new BoxLayout(card, BoxLayout.Y_AXIS));
        return card;
    }

    /** A label above a field. */
    static JPanel block(String label, JComponent field) {
        JPanel b = new JPanel();
        b.setLayout(new BoxLayout(b, BoxLayout.Y_AXIS));
        b.setOpaque(false);
        b.add(fieldLabel(label));
        b.add(Box.createVerticalStrut(6));
        field.setAlignmentX(Component.LEFT_ALIGNMENT);
        b.add(field);
        return b;
    }

    /** An invisible placeholder, used to fill an empty cell in a row. */
    static JPanel empty() {
        JPanel p = new JPanel();
        p.setOpaque(false);
        return p;
    }

    /** Two blocks side by side. */
    static JPanel row(JComponent a, JComponent b) {
        JPanel r = new JPanel(new GridLayout(1, 2, 24, 0));
        r.setOpaque(false);
        r.add(a);
        r.add(b);
        r.setAlignmentX(Component.LEFT_ALIGNMENT);
        r.setMaximumSize(new Dimension(Integer.MAX_VALUE, 76));
        return r;
    }

    /** Keeps a component at its own size in the top-left instead of stretching it. */
    static JPanel leftAligned(JComponent c) {
        JPanel p = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        p.setOpaque(false);
        p.add(c);
        return p;
    }

    static Card statCard(String label, String value, Color valueColor) {
        Card c = new Card();
        c.setBorder(new EmptyBorder(20, 24, 20, 24));
        c.setLayout(new BoxLayout(c, BoxLayout.Y_AXIS));
        c.add(text(label, 14, Font.PLAIN, MUTED));
        c.add(Box.createVerticalStrut(8));
        c.add(text(value, 32, Font.BOLD, valueColor));
        return c;
    }

    // ---------- Tables ----------

    static JTable makeTable(String[] columns) {
        DefaultTableModel model = new DefaultTableModel(columns, 0) {
            public boolean isCellEditable(int row, int col) {
                return false;      // the user cannot type into the table
            }
        };
        JTable t = new JTable(model);
        t.setBackground(CARD);
        t.setForeground(TEXT);
        t.setFont(font(Font.PLAIN, 14));
        t.setRowHeight(42);
        t.setShowGrid(false);
        t.setIntercellSpacing(new Dimension(0, 0));
        t.setFillsViewportHeight(true);
        t.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        t.setDefaultRenderer(Object.class, new CellRenderer());
        t.getTableHeader().setDefaultRenderer(new HeaderRenderer());
        t.getTableHeader().setReorderingAllowed(false);
        t.getTableHeader().setPreferredSize(new Dimension(100, 42));
        t.getColumnModel().getColumn(0).setPreferredWidth(130);   // the first column (ID) can be narrow
        t.getColumnModel().getColumn(0).setMaxWidth(130);
        return t;
    }

    static Card tableCard(JTable table) {
        Card c = new Card();
        c.setBorder(new EmptyBorder(8, 8, 8, 8));
        c.setLayout(new BorderLayout());
        JScrollPane sp = new JScrollPane(table);
        // An empty border (not null), otherwise Swing puts its default white outline back
        sp.setBorder(new EmptyBorder(0, 0, 0, 0));
        sp.getViewport().setBackground(CARD);
        sp.setBackground(CARD);
        sp.getVerticalScrollBar().setPreferredSize(new Dimension(10, 0));
        sp.getVerticalScrollBar().setUI(new BasicScrollBarUI() {
            protected void configureScrollBarColors() {
                thumbColor = new Color(0x41524B);
                trackColor = CARD;
            }

            protected JButton createDecreaseButton(int orientation) {
                return emptyButton();
            }

            protected JButton createIncreaseButton(int orientation) {
                return emptyButton();
            }
        });
        c.add(sp, BorderLayout.CENTER);
        return c;
    }

    static JButton emptyButton() {
        JButton b = new JButton();
        b.setPreferredSize(new Dimension(0, 0));
        return b;
    }

    /** Draws table cells. ACTIVE is green, EXPIRED is red. */
    static class CellRenderer extends DefaultTableCellRenderer {
        public Component getTableCellRendererComponent(JTable t, Object value, boolean selected,
                                                       boolean focus, int row, int col) {
            JLabel l = (JLabel) super.getTableCellRendererComponent(t, value, selected, false, row, col);
            l.setBorder(new EmptyBorder(0, 14, 0, 14));
            l.setBackground(selected ? SELECT : (row % 2 == 0 ? CARD : ROW_ALT));
            l.setForeground(TEXT);
            l.setFont(font(Font.PLAIN, 14));
            String s = String.valueOf(value);
            if (s.equals("ACTIVE")) {
                l.setForeground(GREEN);
                l.setFont(font(Font.BOLD, 14));
            } else if (s.equals("EXPIRED")) {
                l.setForeground(RED);
                l.setFont(font(Font.BOLD, 14));
            }
            return l;
        }
    }

    static class HeaderRenderer extends DefaultTableCellRenderer {
        public Component getTableCellRendererComponent(JTable t, Object value, boolean selected,
                                                       boolean focus, int row, int col) {
            JLabel l = (JLabel) super.getTableCellRendererComponent(t, value, false, false, row, col);
            l.setText(String.valueOf(value).toUpperCase());
            l.setBorder(new EmptyBorder(0, 14, 0, 14));
            l.setBackground(SIDEBAR);
            l.setForeground(MUTED);
            l.setFont(font(Font.BOLD, 12));
            l.setOpaque(true);
            return l;
        }
    }

    // =====================================================================
    //  LOOK CLASSES: rounded card, rounded button, row of choice chips.
    //  These only draw things. You do not need to explain them.
    // =====================================================================

    static final int PRIMARY = 0;
    static final int SECONDARY = 1;
    static final int NAV = 2;
    static final int CHIP = 3;

    /** A rounded dark box. */
    static class Card extends JPanel {
        int fixedWidth = 0;     // 0 means "use the natural size"

        Card() {
            setOpaque(false);
            setBorder(new EmptyBorder(24, 24, 24, 24));
        }

        @Override
        public Dimension getPreferredSize() {
            Dimension d = super.getPreferredSize();
            if (fixedWidth > 0) {
                d.width = fixedWidth;
            }
            return d;
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setColor(CARD);
            g2.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 18, 18);
            g2.setColor(BORDER);
            g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 18, 18);
            g2.dispose();
            super.paintComponent(g);
        }
    }

    /** A flat rounded button. */
    static class Btn extends JButton {
        int style;
        boolean active = false;     // selected menu item or selected chip
        boolean hover = false;

        Btn(String label, int style) {
            super(label);
            this.style = style;
            setFont(font(Font.BOLD, 14));
            setFocusPainted(false);
            setBorderPainted(false);
            setContentAreaFilled(false);
            setOpaque(false);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            if (style == NAV) {
                setBorder(new EmptyBorder(13, 16, 13, 16));
            } else if (style == CHIP) {
                setBorder(new EmptyBorder(11, 20, 11, 20));
            } else {
                setBorder(new EmptyBorder(12, 24, 12, 24));
            }
            addMouseListener(new MouseAdapter() {
                public void mouseEntered(MouseEvent e) {
                    hover = true;
                    repaint();
                }

                public void mouseExited(MouseEvent e) {
                    hover = false;
                    repaint();
                }
            });
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

            Color bg = null;
            Color fg = TEXT;
            if (style == PRIMARY) {
                bg = hover ? LIME_HOVER : LIME;
                fg = BG;
            } else if (style == SECONDARY) {
                bg = hover ? BTN_HOVER : BTN;
            } else if (style == NAV) {
                if (active) {
                    bg = CARD;
                    fg = LIME;
                } else {
                    fg = hover ? TEXT : MUTED;
                    if (hover) {
                        bg = new Color(0x1A2320);
                    }
                }
            } else {     // CHIP
                if (active) {
                    bg = LIME;
                    fg = BG;
                } else {
                    bg = hover ? BTN_HOVER : BTN;
                }
            }
            if (bg != null) {
                g2.setColor(bg);
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), 12, 12);
            }

            // Draw the text ourselves: left aligned for menu buttons, centred for the rest
            g2.setFont(getFont());
            FontMetrics fm = g2.getFontMetrics();
            int x = (style == NAV) ? getInsets().left : (getWidth() - fm.stringWidth(getText())) / 2;
            int y = (getHeight() - fm.getHeight()) / 2 + fm.getAscent();
            g2.setColor(fg);
            g2.drawString(getText(), x, y);
            g2.dispose();
        }
    }

    /** A row of buttons where exactly one is selected, like 1 / 3 / 6 / 12 months. */
    static class ChipGroup extends JPanel {
        Btn[] chips;
        String[] values;
        int selected = 0;

        ChipGroup(String[] labels, String[] values, Runnable onChange) {
            super(new FlowLayout(FlowLayout.LEFT, 0, 0));
            this.values = values;
            setOpaque(false);
            chips = new Btn[labels.length];
            for (int i = 0; i < labels.length; i++) {
                final int index = i;
                chips[i] = new Btn(labels[i], CHIP);
                chips[i].addActionListener(e -> {
                    selected = index;
                    refreshChips();
                    if (onChange != null) {
                        onChange.run();
                    }
                });
                add(chips[i]);
                add(Box.createHorizontalStrut(8));
            }
            refreshChips();
            setMaximumSize(new Dimension(Integer.MAX_VALUE, 46));
        }

        void refreshChips() {
            for (int i = 0; i < chips.length; i++) {
                chips[i].active = (i == selected);
                chips[i].repaint();
            }
        }

        String getValue() {
            return values[selected];
        }
    }
}
