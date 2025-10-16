package com.hms.ui;

import javax.swing.*;
import java.awt.*;

public class ReceptionFrame extends JFrame {
    private final String username;

    public ReceptionFrame(String username) {
        super("HMS - Reception");
        this.username = username;
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(800, 600);
        setLocationRelativeTo(null);
        initUI();
    }

    private void initUI() {
        JPanel root = new JPanel(new BorderLayout());

        JLabel header = new JLabel("Welcome, " + username, SwingConstants.CENTER);
        header.setFont(header.getFont().deriveFont(Font.BOLD, 16f));
        root.add(header, BorderLayout.NORTH);

        JTabbedPane tabs = new JTabbedPane();
        tabs.addTab("Patients", new PatientPanel());
        tabs.addTab("Rooms", new RoomsPanel());
        tabs.addTab("Departments", new DepartmentPanel());
        tabs.addTab("Employees", new EmployeePanel());
        tabs.addTab("Appointments", new AppointmentsPanel());
        tabs.addTab("Billing", new BillingPanel());
        root.add(tabs, BorderLayout.CENTER);

        setContentPane(root);
    }
}


