import javax.swing.*;
import javax.swing.border.*;
import javax.swing.table.*;
import java.awt.*;
import java.awt.datatransfer.*;
import java.awt.event.*;
import java.io.*;
import java.nio.file.*;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

public class PasswordManagerGUI extends JFrame {

    // ── Palette ───────────────────────────────────────────────────────────────
    private static final Color BG_DARK    = new Color(13,  17,  23);
    private static final Color BG_PANEL   = new Color(22,  27,  34);
    private static final Color BG_CARD    = new Color(30,  38,  48);
    private static final Color ACCENT     = new Color(88, 166, 255);
    private static final Color ACCENT2    = new Color(63, 185, 80);
    private static final Color DANGER     = new Color(248, 81, 73);
    private static final Color TEXT_PRI   = new Color(230, 237, 243);
    private static final Color TEXT_SEC   = new Color(139, 148, 158);
    private static final Color BORDER_COL = new Color(48,  54,  61);

    private static final Font FONT_TITLE = new Font("Monospaced", Font.BOLD, 22);
    private static final Font FONT_HEAD  = new Font("SansSerif",  Font.BOLD, 13);
    private static final Font FONT_BODY  = new Font("SansSerif",  Font.PLAIN, 13);
    private static final Font FONT_MONO  = new Font("Monospaced", Font.PLAIN, 13);
    private static final Font FONT_SMALL = new Font("SansSerif",  Font.PLAIN, 11);

    // ── Security constants ────────────────────────────────────────────────────
    private static final int AUTO_LOCK_SECONDS = 120;

    // ── State ─────────────────────────────────────────────────────────────────
    private PasswordStore store;
    private String        masterPassword;
    private Timer         autoLockTimer;
    private Timer         clipboardTimer;

    // ── UI Components ─────────────────────────────────────────────────────────
    private DefaultTableModel tableModel;
    private JTable            table;
    private JTextField        searchField;
    private JLabel            statusLabel;
    private JLabel            countLabel;
    private JLabel            lockTimerLabel;

    // ─────────────────────────────────────────────────────────────────────────

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            setLookAndFeel();
            new PasswordManagerGUI().startApp();
        });
    }

    private static void setLookAndFeel() {
        try { UIManager.setLookAndFeel(UIManager.getCrossPlatformLookAndFeelClassName()); }
        catch (Exception ignored) {}
        UIManager.put("OptionPane.background",       BG_PANEL);
        UIManager.put("Panel.background",            BG_PANEL);
        UIManager.put("OptionPane.messageForeground", TEXT_PRI);
    }

    // ── Bootstrap ─────────────────────────────────────────────────────────────

    private void startApp() {
        if (!MasterAuth.isSetup()) showSetupDialog();
        else                       showLoginDialog();
    }

    // ── Login ─────────────────────────────────────────────────────────────────

    private void showLoginDialog() {
        if (MasterAuth.isLockedOut()) {
            long secs = MasterAuth.lockoutSecondsRemaining();
            JOptionPane.showMessageDialog(null,
                "Too many failed attempts.\nTry again in " + secs + " seconds.",
                "Locked Out", JOptionPane.ERROR_MESSAGE);
            Timer wait = new Timer(1000, null);
            wait.addActionListener(e -> {
                if (!MasterAuth.isLockedOut()) { wait.stop(); showLoginDialog(); }
            });
            wait.start();
            return;
        }

        int failed    = MasterAuth.getFailedAttempts();
        int remaining = MasterAuth.getMaxAttempts() - failed;

        JPanel panel = buildFormPanel("🔒 Unlock Your Vault",
            failed > 0
                ? "⚠  " + remaining + " attempt(s) remaining before lockout."
                : "Enter your master password to continue.");

        JPasswordField pw = styledPasswordField();
        JButton loginToggle = eyeButton();
        final boolean[] loginShowing = {false};
        loginToggle.addActionListener(e -> {
            loginShowing[0] = !loginShowing[0];
            pw.setEchoChar(loginShowing[0] ? (char) 0 : '•');
            loginToggle.setText(loginShowing[0] ? "🙈" : "👁");
        });
        JPanel pwRow = new JPanel(new BorderLayout(4, 0));
        pwRow.setBackground(BG_PANEL);
        pwRow.add(pw, BorderLayout.CENTER);
        pwRow.add(loginToggle, BorderLayout.EAST);
        panel.add(label("Master Password:"));
        panel.add(pwRow);

        int result = JOptionPane.showConfirmDialog(null, panel,
            "SecureVault — Login", JOptionPane.OK_CANCEL_OPTION,
            JOptionPane.PLAIN_MESSAGE);

        if (result != JOptionPane.OK_OPTION) System.exit(0);

        String entered = new String(pw.getPassword());

        if (!MasterAuth.verify(entered)) {
            if (MasterAuth.isLockedOut()) {
                JOptionPane.showMessageDialog(null,
                    "Too many failed attempts. Locked for 30 seconds.",
                    "Locked Out", JOptionPane.ERROR_MESSAGE);
            } else {
                int left = MasterAuth.getMaxAttempts() - MasterAuth.getFailedAttempts();
                JOptionPane.showMessageDialog(null,
                    "Wrong password. " + left + " attempt(s) remaining.",
                    "Access Denied", JOptionPane.ERROR_MESSAGE);
            }
            showLoginDialog();
            return;
        }

        try {
            masterPassword = entered;
            store = new PasswordStore(masterPassword);
            buildMainWindow();
        } catch (Exception e) {
            error("Failed to decrypt vault: " + e.getMessage());
        }
    }

    private void showSetupDialog() {
        JPanel panel = buildFormPanel("🔐 Create Master Password",
            "This password encrypts your vault. Don't forget it!");

        JPasswordField pw1 = styledPasswordField();
        JButton toggle1 = eyeButton();
        final boolean[] show1 = {false};
        toggle1.addActionListener(e -> {
            show1[0] = !show1[0];
            pw1.setEchoChar(show1[0] ? (char) 0 : '•');
            toggle1.setText(show1[0] ? "🙈" : "👁");
        });
        JPanel pw1Row = new JPanel(new BorderLayout(4, 0));
        pw1Row.setBackground(BG_PANEL);
        pw1Row.add(pw1, BorderLayout.CENTER);
        pw1Row.add(toggle1, BorderLayout.EAST);

        JPasswordField pw2 = styledPasswordField();
        JButton toggle2 = eyeButton();
        final boolean[] show2 = {false};
        toggle2.addActionListener(e -> {
            show2[0] = !show2[0];
            pw2.setEchoChar(show2[0] ? (char) 0 : '•');
            toggle2.setText(show2[0] ? "🙈" : "👁");
        });
        JPanel pw2Row = new JPanel(new BorderLayout(4, 0));
        pw2Row.setBackground(BG_PANEL);
        pw2Row.add(pw2, BorderLayout.CENTER);
        pw2Row.add(toggle2, BorderLayout.EAST);

        panel.add(label("New Master Password:"));
        panel.add(pw1Row);
        panel.add(label("Confirm Password:"));
        panel.add(pw2Row);

        int result = JOptionPane.showConfirmDialog(null, panel,
            "SecureVault — Setup", JOptionPane.OK_CANCEL_OPTION,
            JOptionPane.PLAIN_MESSAGE);

        if (result != JOptionPane.OK_OPTION) System.exit(0);

        String p1 = new String(pw1.getPassword());
        String p2 = new String(pw2.getPassword());

        if (p1.length() < 6) {
            JOptionPane.showMessageDialog(null, "Password must be at least 6 characters.", "Error", JOptionPane.ERROR_MESSAGE);
            showSetupDialog(); return;
        }
        if (!p1.equals(p2)) {
            JOptionPane.showMessageDialog(null, "Passwords don't match.", "Error", JOptionPane.ERROR_MESSAGE);
            showSetupDialog(); return;
        }

        try {
            MasterAuth.setup(p1);
            masterPassword = p1;
            store = new PasswordStore(masterPassword);
            buildMainWindow();
        } catch (Exception e) {
            error("Setup failed: " + e.getMessage());
        }
    }

    // ── Main Window ───────────────────────────────────────────────────────────

    private void buildMainWindow() {
        setTitle("SecureVault — Password Manager");
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setSize(1050, 680);
        setLocationRelativeTo(null);
        setBackground(BG_DARK);

        JPanel root = new JPanel(new BorderLayout(0, 0));
        root.setBackground(BG_DARK);

        root.add(buildHeader(),  BorderLayout.NORTH);
        root.add(buildSidebar(), BorderLayout.WEST);
        root.add(buildCenter(),  BorderLayout.CENTER);
        root.add(buildStatus(),  BorderLayout.SOUTH);

        setContentPane(root);

        AWTEventListener activityListener = event -> resetAutoLockTimer();
        Toolkit.getDefaultToolkit().addAWTEventListener(activityListener,
            AWTEvent.MOUSE_EVENT_MASK | AWTEvent.KEY_EVENT_MASK);

        startAutoLockTimer();
        setVisible(true);
        refreshTable(store.getAll());
    }

    // ── Auto-lock ─────────────────────────────────────────────────────────────

    private void startAutoLockTimer() {
        if (autoLockTimer != null) autoLockTimer.stop();
        final int[] secondsLeft = {AUTO_LOCK_SECONDS};
        autoLockTimer = new Timer(1000, null);
        autoLockTimer.addActionListener(e -> {
            secondsLeft[0]--;
            if (lockTimerLabel != null) {
                lockTimerLabel.setText("🔒 " + secondsLeft[0] + "s  ");
                lockTimerLabel.setForeground(secondsLeft[0] <= 20 ? DANGER : TEXT_SEC);
            }
            if (secondsLeft[0] <= 0) { autoLockTimer.stop(); lockScreen(); }
        });
        autoLockTimer.start();
    }

    private void resetAutoLockTimer() { startAutoLockTimer(); }

    private void lockScreen() {
        masterPassword = null;
        store = null;
        tableModel.setRowCount(0);
        clearClipboard();
        setVisible(false);
        dispose();
        JOptionPane.showMessageDialog(null,
            "Vault locked due to inactivity.", "Auto-Locked",
            JOptionPane.INFORMATION_MESSAGE);
        new PasswordManagerGUI().showLoginDialog();
    }

    // ── Clipboard ─────────────────────────────────────────────────────────────

    private void copyPasswordToClipboard(String password) {
        Toolkit.getDefaultToolkit().getSystemClipboard()
            .setContents(new StringSelection(password), null);
        setStatus("Password copied! Clipboard clears in 30s.");
        if (clipboardTimer != null) clipboardTimer.stop();
        final int[] secs = {30};
        clipboardTimer = new Timer(1000, null);
        clipboardTimer.addActionListener(e -> {
            secs[0]--;
            if (secs[0] <= 0) {
                clipboardTimer.stop();
                clearClipboard();
                setStatus("Clipboard cleared.");
            } else {
                setStatus("Clipboard clears in " + secs[0] + "s");
            }
        });
        clipboardTimer.start();
    }

    private void clearClipboard() {
        try {
            Toolkit.getDefaultToolkit().getSystemClipboard()
                .setContents(new StringSelection(""), null);
        } catch (Exception ignored) {}
    }

    // ── Backup ────────────────────────────────────────────────────────────────

    private void backupVault() {
        String timestamp = LocalDateTime.now()
            .format(DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss"));
        Path src    = Paths.get("data/vault.enc");
        Path backup = Paths.get("data/vault_backup_" + timestamp + ".enc");
        try {
            if (!Files.exists(src)) { error("No vault file found to backup."); return; }
            Files.copy(src, backup);
            setStatus("Backup saved: " + backup.getFileName());
            JOptionPane.showMessageDialog(this,
                "Backup created:\n" + backup.toAbsolutePath(),
                "Backup Successful", JOptionPane.INFORMATION_MESSAGE);
        } catch (IOException e) {
            error("Backup failed: " + e.getMessage());
        }
    }

    // ── Header ────────────────────────────────────────────────────────────────

    private JPanel buildHeader() {
        JPanel p = new JPanel(new BorderLayout());
        p.setBackground(BG_PANEL);
        p.setBorder(new MatteBorder(0, 0, 1, 0, BORDER_COL));
        p.setPreferredSize(new Dimension(0, 56));

        JLabel title = new JLabel("  🔐 SecureVault");
        title.setFont(FONT_TITLE);
        title.setForeground(ACCENT);

        searchField = new JTextField();
        searchField.setFont(FONT_BODY);
        searchField.setBackground(BG_CARD);
        searchField.setForeground(TEXT_PRI);
        searchField.setCaretColor(ACCENT);
        searchField.setBorder(BorderFactory.createCompoundBorder(
            new LineBorder(BORDER_COL, 1, true),
            new EmptyBorder(4, 10, 4, 10)));
        searchField.setPreferredSize(new Dimension(300, 32));
        searchField.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
            public void insertUpdate(javax.swing.event.DocumentEvent e)  { doSearch(); }
            public void removeUpdate(javax.swing.event.DocumentEvent e)  { doSearch(); }
            public void changedUpdate(javax.swing.event.DocumentEvent e) { doSearch(); }
        });

        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 12, 12));
        right.setBackground(BG_PANEL);
        JLabel searchIcon = new JLabel("🔍 ");
        searchIcon.setForeground(TEXT_SEC);
        right.add(searchIcon);
        right.add(searchField);

        p.add(title, BorderLayout.WEST);
        p.add(right,  BorderLayout.EAST);
        return p;
    }

    // ── Sidebar ───────────────────────────────────────────────────────────────

    private JPanel buildSidebar() {
        JPanel p = new JPanel();
        p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
        p.setBackground(BG_PANEL);
        p.setBorder(new MatteBorder(0, 0, 0, 1, BORDER_COL));
        p.setPreferredSize(new Dimension(200, 0));

        p.add(Box.createVerticalStrut(20));
        p.add(sidebarBtn("➕  Add Entry",     ACCENT2,  this::showAddDialog));
        p.add(Box.createVerticalStrut(8));
        p.add(sidebarBtn("✏  Edit Entry",     ACCENT,   this::editSelected));
        p.add(Box.createVerticalStrut(8));
        p.add(sidebarBtn("🗑  Delete Entry",   DANGER,   this::deleteSelected));
        p.add(Box.createVerticalStrut(8));
        p.add(sidebarBtn("📋  Copy Password",  TEXT_SEC, this::copyPassword));
        p.add(Box.createVerticalStrut(8));
        p.add(sidebarBtn("🎲  Generator",      ACCENT,   this::showGeneratorDialog));
        p.add(Box.createVerticalStrut(8));
        p.add(sidebarBtn("💾  Backup Vault",   ACCENT2,  this::backupVault));
        p.add(Box.createVerticalGlue());
        p.add(sidebarBtn("🔒  Lock Now",       DANGER,   this::lockScreen));
        p.add(Box.createVerticalStrut(8));
        p.add(sidebarBtn("🔑  Change Master",  TEXT_SEC, this::changeMaster));
        p.add(Box.createVerticalStrut(16));
        return p;
    }

    private JButton sidebarBtn(String text, Color color, Runnable action) {
        JButton b = new JButton(text);
        b.setFont(FONT_BODY);
        b.setForeground(color);
        b.setBackground(BG_PANEL);
        b.setBorder(new EmptyBorder(8, 20, 8, 20));
        b.setFocusPainted(false);
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        b.setAlignmentX(Component.LEFT_ALIGNMENT);
        b.setMaximumSize(new Dimension(Integer.MAX_VALUE, 40));
        b.addMouseListener(new MouseAdapter() {
            public void mouseEntered(MouseEvent e) { b.setBackground(BG_CARD); }
            public void mouseExited(MouseEvent e)  { b.setBackground(BG_PANEL); }
        });
        b.addActionListener(e -> action.run());
        return b;
    }

    // ── Center Table ──────────────────────────────────────────────────────────

    private JScrollPane buildCenter() {
        String[] cols = {"Site / Service", "Username", "Password", "Notes", "Added"};
        tableModel = new DefaultTableModel(cols, 0) {
            public boolean isCellEditable(int r, int c) { return false; }
        };

        table = new JTable(tableModel);
        table.setBackground(BG_DARK);
        table.setForeground(TEXT_PRI);
        table.setFont(FONT_BODY);
        table.setRowHeight(34);
        table.setShowGrid(false);
        table.setIntercellSpacing(new Dimension(0, 0));
        table.setSelectionBackground(BG_CARD);
        table.setSelectionForeground(ACCENT);
        table.getTableHeader().setBackground(BG_PANEL);
        table.getTableHeader().setForeground(TEXT_SEC);
        table.getTableHeader().setFont(FONT_HEAD);
        table.getTableHeader().setBorder(new MatteBorder(0, 0, 1, 0, BORDER_COL));

        table.getColumnModel().getColumn(2).setCellRenderer(new DefaultTableCellRenderer() {
            public Component getTableCellRendererComponent(
                    JTable t, Object v, boolean sel, boolean foc, int r, int c) {
                super.getTableCellRendererComponent(t, v, sel, foc, r, c);
                setText("••••••••");
                setFont(FONT_MONO);
                setForeground(sel ? ACCENT : TEXT_SEC);
                setBackground(sel ? BG_CARD : BG_DARK);
                setBorder(new EmptyBorder(0, 8, 0, 8));
                return this;
            }
        });

        DefaultTableCellRenderer cellRenderer = new DefaultTableCellRenderer() {
            public Component getTableCellRendererComponent(
                    JTable t, Object v, boolean sel, boolean foc, int r, int c) {
                super.getTableCellRendererComponent(t, v, sel, foc, r, c);
                setForeground(sel ? ACCENT : TEXT_PRI);
                setBackground(sel ? BG_CARD : (r % 2 == 0 ? BG_DARK : new Color(18, 22, 29)));
                setBorder(new EmptyBorder(0, 8, 0, 8));
                return this;
            }
        };
        for (int i : new int[]{0, 1, 3, 4})
            table.getColumnModel().getColumn(i).setCellRenderer(cellRenderer);

        int[] widths = {200, 180, 120, 220, 120};
        for (int i = 0; i < widths.length; i++)
            table.getColumnModel().getColumn(i).setPreferredWidth(widths[i]);

        table.addMouseListener(new MouseAdapter() {
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2) showDetails();
            }
        });

        JScrollPane sp = new JScrollPane(table);
        sp.setBackground(BG_DARK);
        sp.getViewport().setBackground(BG_DARK);
        sp.setBorder(BorderFactory.createEmptyBorder());
        return sp;
    }

    // ── Status Bar ────────────────────────────────────────────────────────────

    private JPanel buildStatus() {
        JPanel p = new JPanel(new BorderLayout());
        p.setBackground(BG_PANEL);
        p.setBorder(new MatteBorder(1, 0, 0, 0, BORDER_COL));
        p.setPreferredSize(new Dimension(0, 28));

        statusLabel = new JLabel("  Ready");
        statusLabel.setFont(FONT_SMALL);
        statusLabel.setForeground(TEXT_SEC);

        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 4));
        right.setBackground(BG_PANEL);

        countLabel = new JLabel("0 entries  |  ");
        countLabel.setFont(FONT_SMALL);
        countLabel.setForeground(TEXT_SEC);

        lockTimerLabel = new JLabel("🔒 " + AUTO_LOCK_SECONDS + "s  ");
        lockTimerLabel.setFont(FONT_SMALL);
        lockTimerLabel.setForeground(TEXT_SEC);

        right.add(countLabel);
        right.add(lockTimerLabel);

        p.add(statusLabel, BorderLayout.WEST);
        p.add(right,       BorderLayout.EAST);
        return p;
    }

    // ── Table Operations ──────────────────────────────────────────────────────

    private void refreshTable(List<PasswordEntry> entries) {
        tableModel.setRowCount(0);
        for (PasswordEntry e : entries) {
            tableModel.addRow(new Object[]{
                e.getSite(), e.getUsername(), e.getPassword(),
                e.getNotes(), e.getCreatedAt()
            });
        }
        countLabel.setText(entries.size() + " entries  |  ");
    }

    private void doSearch() {
        if (store == null) return;
        String q = searchField.getText().trim();
        if (q.isEmpty()) refreshTable(store.getAll());
        else             refreshTable(store.search(q));
    }

    private int selectedIndex() {
        int row = table.getSelectedRow();
        if (row < 0) { error("Please select an entry first."); return -1; }
        String site     = (String) tableModel.getValueAt(row, 0);
        String username = (String) tableModel.getValueAt(row, 1);
        List<PasswordEntry> all = store.getAll();
        for (int i = 0; i < all.size(); i++) {
            if (all.get(i).getSite().equals(site) && all.get(i).getUsername().equals(username))
                return i;
        }
        return -1;
    }

    // ── Actions ───────────────────────────────────────────────────────────────

    private void showAddDialog() {
        EntryDialog dlg = new EntryDialog(this, "Add New Entry", null);
        dlg.setVisible(true);
        PasswordEntry entry = dlg.getResult();
        if (entry == null) return;
        try {
            store.addEntry(entry);
            refreshTable(store.getAll());
            setStatus("Entry added: " + entry.getSite());
        } catch (Exception e) { error("Failed to save: " + e.getMessage()); }
    }

    private void editSelected() {
        int idx = selectedIndex();
        if (idx < 0) return;
        PasswordEntry existing = store.getAll().get(idx);
        EntryDialog dlg = new EntryDialog(this, "Edit Entry", existing);
        dlg.setVisible(true);
        PasswordEntry updated = dlg.getResult();
        if (updated == null) return;
        try {
            store.updateEntry(idx, updated);
            refreshTable(store.getAll());
            setStatus("Entry updated: " + updated.getSite());
        } catch (Exception e) { error("Failed to update: " + e.getMessage()); }
    }

    private void deleteSelected() {
        int idx = selectedIndex();
        if (idx < 0) return;
        String site = store.getAll().get(idx).getSite();
        int confirm = JOptionPane.showConfirmDialog(this,
            "Delete entry for '" + site + "'?", "Confirm Delete",
            JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
        if (confirm != JOptionPane.YES_OPTION) return;
        try {
            store.deleteEntry(idx);
            refreshTable(store.getAll());
            setStatus("Deleted: " + site);
        } catch (Exception e) { error("Failed to delete: " + e.getMessage()); }
    }

    private void copyPassword() {
        int idx = selectedIndex();
        if (idx < 0) return;
        copyPasswordToClipboard(store.getAll().get(idx).getPassword());
    }

    private void showDetails() {
        int row = table.getSelectedRow();
        if (row < 0) return;
        int idx = selectedIndex();
        if (idx < 0) return;
        PasswordEntry e = store.getAll().get(idx);

        JPanel p = new JPanel(new GridLayout(0, 2, 10, 6));
        p.setBackground(BG_PANEL);
        p.add(boldLabel("Site:"));     p.add(label(e.getSite()));
        p.add(boldLabel("Username:")); p.add(label(e.getUsername()));
        p.add(boldLabel("Password:")); p.add(monoLabel(e.getPassword()));
        p.add(boldLabel("Notes:"));    p.add(label(e.getNotes()));
        p.add(boldLabel("Added:"));    p.add(label(e.getCreatedAt()));

        JOptionPane.showMessageDialog(this, p, "Entry Details", JOptionPane.PLAIN_MESSAGE);
    }

    private void showGeneratorDialog() {
        new GeneratorDialog(this).setVisible(true);
    }

    private void changeMaster() {
        JPanel panel = buildFormPanel("🔑 Change Master Password", "");
        JPasswordField cur = styledPasswordField();
        JPasswordField nw1 = styledPasswordField();
        JPasswordField nw2 = styledPasswordField();
        panel.add(label("Current Password:")); panel.add(cur);
        panel.add(label("New Password:"));     panel.add(nw1);
        panel.add(label("Confirm New:"));      panel.add(nw2);

        int res = JOptionPane.showConfirmDialog(this, panel, "Change Master Password",
            JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        if (res != JOptionPane.OK_OPTION) return;

        if (!MasterAuth.verify(new String(cur.getPassword()))) {
            error("Current password is incorrect."); return;
        }
        String n1 = new String(nw1.getPassword()), n2 = new String(nw2.getPassword());
        if (n1.length() < 6) { error("Password must be at least 6 characters."); return; }
        if (!n1.equals(n2))  { error("Passwords don't match."); return; }

        try {
            MasterAuth.changeMaster(n1);
            masterPassword = n1;
            store = new PasswordStore(n1);
            store.save();
            setStatus("Master password changed successfully.");
        } catch (Exception e) { error("Failed: " + e.getMessage()); }
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    private void setStatus(String msg) {
        if (statusLabel != null) statusLabel.setText("  " + msg);
    }

    private void error(String msg) {
        JOptionPane.showMessageDialog(this, msg, "Error", JOptionPane.ERROR_MESSAGE);
    }

    private JPanel buildFormPanel(String title, String subtitle) {
        JPanel p = new JPanel();
        p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
        p.setBackground(BG_PANEL);
        p.setBorder(new EmptyBorder(10, 10, 10, 10));
        if (!title.isEmpty()) {
            JLabel t = new JLabel(title);
            t.setFont(FONT_HEAD); t.setForeground(ACCENT);
            p.add(t); p.add(Box.createVerticalStrut(4));
        }
        if (!subtitle.isEmpty()) {
            JLabel s = new JLabel(subtitle);
            s.setFont(FONT_SMALL); s.setForeground(TEXT_SEC);
            p.add(s); p.add(Box.createVerticalStrut(10));
        }
        return p;
    }

    private JLabel label(String text) {
        JLabel l = new JLabel(text);
        l.setFont(FONT_BODY); l.setForeground(TEXT_PRI); return l;
    }
    private JLabel boldLabel(String text) {
        JLabel l = new JLabel(text);
        l.setFont(FONT_HEAD); l.setForeground(TEXT_SEC); return l;
    }
    private JLabel monoLabel(String text) {
        JLabel l = new JLabel(text);
        l.setFont(FONT_MONO); l.setForeground(ACCENT); return l;
    }
    private JPasswordField styledPasswordField() {
        JPasswordField f = new JPasswordField(20);
        f.setFont(FONT_BODY); f.setBackground(BG_CARD);
        f.setForeground(TEXT_PRI); f.setCaretColor(ACCENT);
        f.setBorder(BorderFactory.createCompoundBorder(
            new LineBorder(BORDER_COL, 1, true), new EmptyBorder(4, 8, 4, 8)));
        return f;
    }

    private JButton eyeButton() {
        JButton b = new JButton("👁");
        b.setFont(FONT_SMALL);
        b.setForeground(TEXT_SEC);
        b.setBackground(BG_CARD);
        b.setFocusPainted(false);
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        b.setBorder(BorderFactory.createCompoundBorder(
            new LineBorder(BORDER_COL, 1, true), new EmptyBorder(4, 8, 4, 8)));
        b.setToolTipText("Show / Hide password");
        return b;
    }

    // =========================================================================
    // Inner Dialog: Add / Edit Entry
    // =========================================================================

    static class EntryDialog extends JDialog {
        private PasswordEntry    result;
        private final JTextField     siteField, userField, notesField;
        private final JPasswordField pwField;
        private final JLabel         strengthLabel;

        EntryDialog(Frame owner, String title, PasswordEntry existing) {
            super(owner, title, true);
            setSize(480, 440);
            setLocationRelativeTo(owner);
            setResizable(false);

            JPanel p = new JPanel(new GridBagLayout());
            p.setBackground(BG_PANEL);
            p.setBorder(new EmptyBorder(20, 20, 20, 20));

            GridBagConstraints lc = new GridBagConstraints();
            lc.gridx = 0; lc.gridy = 0; lc.anchor = GridBagConstraints.WEST;
            lc.insets = new Insets(6, 0, 2, 12);

            GridBagConstraints fc = new GridBagConstraints();
            fc.gridx = 1; fc.gridy = 0; fc.fill = GridBagConstraints.HORIZONTAL;
            fc.weightx = 1.0; fc.insets = new Insets(6, 0, 2, 0);

            siteField     = styledField();
            userField     = styledField();
            pwField       = styledPwField();
            notesField    = styledField();
            strengthLabel = new JLabel(" ");
            strengthLabel.setFont(FONT_SMALL);

            // ── Show/Hide toggle button ───────────────────────────────────────
            JButton toggleBtn = new JButton("👁");
            toggleBtn.setFont(FONT_SMALL);
            toggleBtn.setForeground(TEXT_SEC);
            toggleBtn.setBackground(BG_CARD);
            toggleBtn.setFocusPainted(false);
            toggleBtn.setBorder(new EmptyBorder(6, 10, 6, 10));
            toggleBtn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            toggleBtn.setToolTipText("Show/Hide password");

            final boolean[] showing = {false};
            toggleBtn.addActionListener(e -> {
                showing[0] = !showing[0];
                if (showing[0]) {
                    pwField.setEchoChar((char) 0);  // show real password
                    toggleBtn.setText("🙈");
                } else {
                    pwField.setEchoChar('•');        // hide password
                    toggleBtn.setText("👁");
                }
            });
            // ─────────────────────────────────────────────────────────────────

            JComponent[] fields = {siteField, userField, pwField, notesField};
            String[]     labels = {"Site / URL:", "Username:", "Password:", "Notes:"};

            for (int i = 0; i < labels.length; i++) {
                lc.gridy = fc.gridy = i * 2;
                JLabel l = new JLabel(labels[i]);
                l.setFont(FONT_HEAD); l.setForeground(TEXT_SEC);
                p.add(l, lc);
                p.add(fields[i], fc);

                // Add toggle button next to password field
                if (i == 2) {
                    GridBagConstraints tc = new GridBagConstraints();
                    tc.gridx = 2; tc.gridy = i * 2;
                    tc.insets = new Insets(6, 4, 2, 0);
                    p.add(toggleBtn, tc);

                    // Strength label below password
                    GridBagConstraints sc = new GridBagConstraints();
                    sc.gridx = 1; sc.gridy = 5;
                    sc.anchor = GridBagConstraints.WEST;
                    sc.insets = new Insets(0, 0, 4, 0);
                    p.add(strengthLabel, sc);
                }
            }

            pwField.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
                public void insertUpdate(javax.swing.event.DocumentEvent e)  { updateStrength(); }
                public void removeUpdate(javax.swing.event.DocumentEvent e)  { updateStrength(); }
                public void changedUpdate(javax.swing.event.DocumentEvent e) { updateStrength(); }
            });

            // Generate button
            JButton genBtn = new JButton("🎲 Generate");
            genBtn.setFont(FONT_SMALL); genBtn.setForeground(ACCENT);
            genBtn.setBackground(BG_CARD); genBtn.setFocusPainted(false);
            genBtn.setBorder(new EmptyBorder(4, 10, 4, 10));
            genBtn.addActionListener(e -> {
                String pw = PasswordGenerator.generate(16, true, true, true, true);
                pwField.setText(pw);
                updateStrength();
            });

            GridBagConstraints gc = new GridBagConstraints();
            gc.gridx = 1; gc.gridy = 7; gc.anchor = GridBagConstraints.WEST;
            gc.insets = new Insets(4, 0, 10, 0);
            p.add(genBtn, gc);

            // Save / Cancel buttons
            JButton save   = accentButton("💾 Save", ACCENT2);
            JButton cancel = accentButton("Cancel",  TEXT_SEC);
            save.addActionListener(e -> onSave());
            cancel.addActionListener(e -> dispose());

            JPanel btns = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
            btns.setBackground(BG_PANEL);
            btns.add(cancel); btns.add(save);

            GridBagConstraints bc = new GridBagConstraints();
            bc.gridx = 0; bc.gridy = 8; bc.gridwidth = 3;
            bc.anchor = GridBagConstraints.EAST;
            bc.insets = new Insets(10, 0, 0, 0);
            p.add(btns, bc);

            if (existing != null) {
                siteField.setText(existing.getSite());
                userField.setText(existing.getUsername());
                pwField.setText(existing.getPassword());
                notesField.setText(existing.getNotes());
                updateStrength();
            }

            setContentPane(p);
        }

        private void updateStrength() {
            String pw = new String(pwField.getPassword());
            if (pw.isEmpty()) { strengthLabel.setText(" "); return; }
            String lbl = PasswordGenerator.strengthLabel(pw);
            Color c = switch (lbl) {
                case "Weak"   -> DANGER;
                case "Fair"   -> new Color(210, 153, 34);
                case "Strong" -> ACCENT2;
                default       -> ACCENT;
            };
            strengthLabel.setText("Strength: " + lbl);
            strengthLabel.setForeground(c);
        }

        private void onSave() {
            String site = siteField.getText().trim();
            String user = userField.getText().trim();
            String pw   = new String(pwField.getPassword());
            if (site.isEmpty() || user.isEmpty() || pw.isEmpty()) {
                JOptionPane.showMessageDialog(this,
                    "Site, username and password are required.",
                    "Validation", JOptionPane.WARNING_MESSAGE);
                return;
            }
            result = new PasswordEntry(site, user, pw, notesField.getText().trim());
            dispose();
        }

        PasswordEntry getResult() { return result; }

        private JTextField styledField() {
            JTextField f = new JTextField(22);
            f.setFont(FONT_BODY); f.setBackground(BG_CARD);
            f.setForeground(TEXT_PRI); f.setCaretColor(ACCENT);
            f.setBorder(BorderFactory.createCompoundBorder(
                new LineBorder(BORDER_COL, 1, true), new EmptyBorder(6, 8, 6, 8)));
            return f;
        }
        private JPasswordField styledPwField() {
            JPasswordField f = new JPasswordField(22);
            f.setFont(FONT_MONO); f.setBackground(BG_CARD);
            f.setForeground(TEXT_PRI); f.setCaretColor(ACCENT);
            f.setBorder(BorderFactory.createCompoundBorder(
                new LineBorder(BORDER_COL, 1, true), new EmptyBorder(6, 8, 6, 8)));
            return f;
        }
        private JButton accentButton(String text, Color fg) {
            JButton b = new JButton(text);
            b.setFont(FONT_BODY); b.setForeground(fg); b.setBackground(BG_CARD);
            b.setFocusPainted(false);
            b.setBorder(BorderFactory.createCompoundBorder(
                new LineBorder(BORDER_COL, 1, true), new EmptyBorder(6, 16, 6, 16)));
            return b;
        }
    }

    // =========================================================================
    // Inner Dialog: Password Generator
    // =========================================================================

    static class GeneratorDialog extends JDialog {
        GeneratorDialog(Frame owner) {
            super(owner, "🎲 Password Generator", true);
            setSize(420, 340);
            setLocationRelativeTo(owner);
            setResizable(false);

            JPanel p = new JPanel();
            p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
            p.setBackground(BG_PANEL);
            p.setBorder(new EmptyBorder(20, 24, 20, 24));

            JLabel title = new JLabel("Password Generator");
            title.setFont(FONT_HEAD); title.setForeground(ACCENT);

            JLabel resultLabel = new JLabel("Press Generate to create a password");
            resultLabel.setFont(FONT_MONO); resultLabel.setForeground(ACCENT2);

            JSlider lenSlider = new JSlider(6, 64, 16);
            lenSlider.setBackground(BG_PANEL);
            JLabel lenLabel = new JLabel("Length: 16");
            lenLabel.setFont(FONT_SMALL); lenLabel.setForeground(TEXT_SEC);
            lenSlider.addChangeListener(e -> lenLabel.setText("Length: " + lenSlider.getValue()));

            JCheckBox cbUpper  = check("Uppercase (A-Z)", true);
            JCheckBox cbLower  = check("Lowercase (a-z)", true);
            JCheckBox cbDigit  = check("Digits (0-9)",    true);
            JCheckBox cbSymbol = check("Symbols (!@#...)", true);

            JButton gen = new JButton("Generate");
            gen.setFont(FONT_BODY); gen.setForeground(BG_DARK);
            gen.setBackground(ACCENT); gen.setFocusPainted(false);
            gen.setBorder(new EmptyBorder(8, 20, 8, 20));

            JButton copy = new JButton("Copy");
            copy.setFont(FONT_BODY); copy.setForeground(ACCENT); copy.setBackground(BG_CARD);
            copy.setFocusPainted(false);
            copy.setBorder(BorderFactory.createCompoundBorder(
                new LineBorder(BORDER_COL, 1), new EmptyBorder(8, 20, 8, 20)));

            gen.addActionListener(e -> {
                String pw = PasswordGenerator.generate(lenSlider.getValue(),
                    cbUpper.isSelected(), cbLower.isSelected(),
                    cbDigit.isSelected(), cbSymbol.isSelected());
                resultLabel.setText(pw);
            });

            copy.addActionListener(e -> {
                String pw = resultLabel.getText();
                if (!pw.startsWith("Press"))
                    Toolkit.getDefaultToolkit().getSystemClipboard()
                        .setContents(new StringSelection(pw), null);
            });

            JPanel btns = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
            btns.setBackground(BG_PANEL);
            btns.add(gen); btns.add(copy);

            for (Component c : new Component[]{title, Box.createVerticalStrut(12),
                    lenLabel, lenSlider, Box.createVerticalStrut(8),
                    cbUpper, cbLower, cbDigit, cbSymbol,
                    Box.createVerticalStrut(12), btns,
                    Box.createVerticalStrut(12), resultLabel}) {
                if (c instanceof JComponent jc) jc.setAlignmentX(Component.LEFT_ALIGNMENT);
                p.add(c);
            }
            setContentPane(p);
        }

        private JCheckBox check(String text, boolean selected) {
            JCheckBox cb = new JCheckBox(text, selected);
            cb.setFont(FONT_BODY); cb.setForeground(TEXT_PRI); cb.setBackground(BG_PANEL);
            return cb;
        }
    }
}