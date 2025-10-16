package com.hms.ui;

import com.hms.db.Database;
import com.hms.util.DbSetup;

import javax.swing.*;
import java.awt.*;

public class LoginFrame extends JFrame {
    private final JTextField usernameField = new JTextField(15);
    private final JPasswordField passwordField = new JPasswordField(15);

    public LoginFrame() {
        super("HMS - Login");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(360, 220);
        setLocationRelativeTo(null);
        initUI();
    }

    private void initUI() {
        JPanel panel = new JPanel(new GridBagLayout());
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(8, 8, 8, 8);
        gbc.fill = GridBagConstraints.HORIZONTAL;

        JLabel title = new JLabel("Hospital Management System", SwingConstants.CENTER);
        title.setFont(title.getFont().deriveFont(Font.BOLD, 16f));

        gbc.gridx = 0; gbc.gridy = 0; gbc.gridwidth = 2; gbc.anchor = GridBagConstraints.CENTER;
        panel.add(title, gbc);

        gbc.gridwidth = 1; gbc.anchor = GridBagConstraints.WEST;
        gbc.gridx = 0; gbc.gridy = 1; panel.add(new JLabel("Username"), gbc);
        gbc.gridx = 1; gbc.gridy = 1; panel.add(usernameField, gbc);

        gbc.gridx = 0; gbc.gridy = 2; panel.add(new JLabel("Password"), gbc);
        gbc.gridx = 1; gbc.gridy = 2; panel.add(passwordField, gbc);

        JButton loginButton = new JButton("Login");
        loginButton.addActionListener(e -> onLoginAsync());

        JButton testButton = new JButton("Test Connection");
        testButton.addActionListener(e -> onTestConnection());
        JButton initButton = new JButton("Initialize DB");
        initButton.addActionListener(e -> onInitDb());
        gbc.gridx = 0; gbc.gridy = 3; gbc.gridwidth = 2; gbc.anchor = GridBagConstraints.CENTER;
        JPanel btns = new JPanel();
        btns.add(loginButton);
        btns.add(testButton);
        btns.add(initButton);
        panel.add(btns, gbc);

        setContentPane(panel);
    }

    private void onLoginAsync() {
        String username = usernameField.getText().trim();
        String password = new String(passwordField.getPassword());

        if (username.isEmpty() || password.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Enter username and password.");
            return;
        }
        setControlsEnabled(false);
        new SwingWorker<Boolean, Void>() {
            @Override protected Boolean doInBackground() {
                return Database.validateUser(username, password);
            }
            @Override protected void done() {
                setControlsEnabled(true);
                boolean ok = false;
                try { ok = get(); } catch (Exception ex) { /* handled below */ }
                if (ok) {
                    dispose();
                    new ReceptionFrame(username).setVisible(true);
                } else {
                    JOptionPane.showMessageDialog(LoginFrame.this, "Login failed. Check DB connection and credentials.", "Login Failed", JOptionPane.ERROR_MESSAGE);
                }
            }
        }.execute();
    }

    private void onTestConnection() {
        setControlsEnabled(false);
        new SwingWorker<Boolean, Void>() {
            @Override protected Boolean doInBackground() {
                try (var c = Database.getConnection()) { return true; } catch (Exception e) { return false; }
            }
            @Override protected void done() {
                setControlsEnabled(true);
                try {
                    JOptionPane.showMessageDialog(LoginFrame.this, get() ? "Connection OK" : "Connection failed. Check MySQL and application.properties.");
                } catch (Exception e) {
                    JOptionPane.showMessageDialog(LoginFrame.this, "Connection failed. Check MySQL and application.properties.");
                }
            }
        }.execute();
    }

    private void onInitDb() {
        int confirm = JOptionPane.showConfirmDialog(this, "This will create DB tables and seed admin user. Continue?", "Initialize DB", JOptionPane.YES_NO_OPTION);
        if (confirm != JOptionPane.YES_OPTION) return;
        setControlsEnabled(false);
        new SwingWorker<Boolean, Void>() {
            @Override protected Boolean doInBackground() {
                try { DbSetup.runSchemaAndSeed(); return true; } catch (Exception e) { return false; }
            }
            @Override protected void done() {
                setControlsEnabled(true);
                try {
                    JOptionPane.showMessageDialog(LoginFrame.this, get() ? "Database initialized." : "Initialization failed. Open schema.sql in MySQL client.");
                } catch (Exception e) {
                    JOptionPane.showMessageDialog(LoginFrame.this, "Initialization failed. Open schema.sql in MySQL client.");
                }
            }
        }.execute();
    }

    private void setControlsEnabled(boolean enabled) {
        usernameField.setEnabled(enabled);
        passwordField.setEnabled(enabled);
        setCursor(enabled ? Cursor.getDefaultCursor() : Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
    }
}


