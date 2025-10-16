package com.hms.ui;

import com.hms.db.Database;
import com.hms.util.EventBus;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.sql.*;
import java.util.Calendar;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.Map;

public class AppointmentsPanel extends JPanel {
    private final JComboBox<String> patientBox = new JComboBox<>();
    private final JComboBox<String> doctorBox = new JComboBox<>();
    private final JComboBox<String> deptBox = new JComboBox<>();
    private final JSpinner startSpinner = new JSpinner(new SpinnerDateModel(new Date(), null, null, Calendar.MINUTE));
    private final JSpinner endSpinner = new JSpinner(new SpinnerDateModel(new Date(), null, null, Calendar.MINUTE));
    private final JTextField notesField = new JTextField(20);

    private final Map<String, Integer> patientMap = new LinkedHashMap<>();
    private final Map<String, Integer> doctorMap = new LinkedHashMap<>();
    private final Map<String, Integer> deptMap = new LinkedHashMap<>();

    private final DefaultTableModel tableModel = new DefaultTableModel(new String[]{"No.","ID","Patient","Doctor","Start","End","Status"}, 0) {
        @Override public boolean isCellEditable(int row, int column) { return false; }
    };
    private final JTable table = new JTable(tableModel);

    {
        // Configure spinners (friendly format)
        JSpinner.DateEditor startEditor = new JSpinner.DateEditor(startSpinner, "yyyy-MM-dd HH:mm");
        startSpinner.setEditor(startEditor);
        startEditor.getFormat().setLenient(false);

        JSpinner.DateEditor endEditor = new JSpinner.DateEditor(endSpinner, "yyyy-MM-dd HH:mm");
        endSpinner.setEditor(endEditor);
        endEditor.getFormat().setLenient(false);

        // Default end = start + 30 minutes
        Calendar cal = Calendar.getInstance();
        cal.setTime((Date) startSpinner.getValue());
        cal.add(Calendar.MINUTE, 30);
        endSpinner.setValue(cal.getTime());
    }

    public AppointmentsPanel() {
        setLayout(new BorderLayout());
        add(buildForm(), BorderLayout.NORTH);
        table.setAutoCreateRowSorter(true);
        add(new JScrollPane(table), BorderLayout.CENTER);
        loadCombos();
        loadAppointments();
        // auto-refresh dropdowns when related data changes
        EventBus.subscribe(EventBus.PATIENTS_CHANGED, t -> SwingUtilities.invokeLater(this::loadCombos));
        EventBus.subscribe(EventBus.EMPLOYEES_CHANGED, t -> SwingUtilities.invokeLater(this::loadCombos));
        EventBus.subscribe(EventBus.DEPARTMENTS_CHANGED, t -> SwingUtilities.invokeLater(this::loadCombos));
    }

    private JPanel buildForm() {
        JPanel p = new JPanel(new GridBagLayout());
        GridBagConstraints g = new GridBagConstraints();
        g.insets = new Insets(4,4,4,4);
        g.fill = GridBagConstraints.HORIZONTAL;
        int y = 0;
        g.gridy = y; g.gridx = 0; p.add(new JLabel("Patient"), g); g.gridx = 1; p.add(patientBox, g);
        g.gridx = 2; p.add(new JLabel("Doctor"), g); g.gridx = 3; p.add(doctorBox, g);
        y++;
        g.gridy = y; g.gridx = 0; p.add(new JLabel("Department"), g); g.gridx = 1; p.add(deptBox, g);
        g.gridx = 2; p.add(new JLabel("Start"), g); g.gridx = 3; p.add(startSpinner, g);
        y++;
        g.gridy = y; g.gridx = 0; p.add(new JLabel("End"), g); g.gridx = 1; p.add(endSpinner, g);
        JButton plus30 = new JButton("+30m"); plus30.addActionListener(e -> addMinutesToEnd(30));
        JButton plus60 = new JButton("+60m"); plus60.addActionListener(e -> addMinutesToEnd(60));
        g.gridx = 2; p.add(plus30, g); g.gridx = 3; p.add(plus60, g);
        y++;
        g.gridy = y; g.gridx = 0; p.add(new JLabel("Notes"), g); g.gridx = 1; g.gridwidth = 3; p.add(notesField, g); g.gridwidth = 1;
        y++;
        JButton createBtn = new JButton("Create"); createBtn.addActionListener(e -> createAppointment());
        JButton refreshBtn = new JButton("Refresh"); refreshBtn.addActionListener(e -> loadAppointments());
        JButton completeBtn = new JButton("Complete Selected"); completeBtn.addActionListener(e -> updateStatusSelected("completed"));
        JButton cancelBtn = new JButton("Cancel Selected"); cancelBtn.addActionListener(e -> updateStatusSelected("cancelled"));
        JButton deleteBtn = new JButton("Delete Selected"); deleteBtn.addActionListener(e -> deleteSelectedAppointment());
        JButton renumberBtn = new JButton("Renumber IDs"); renumberBtn.addActionListener(e -> renumberAppointmentIds());
        g.gridy = y; g.gridx = 0; p.add(createBtn, g); g.gridx = 1; p.add(refreshBtn, g); g.gridx = 2; p.add(completeBtn, g); g.gridx = 3; p.add(cancelBtn, g);
        y++;
        g.gridy = y; g.gridx = 0; p.add(deleteBtn, g); g.gridx = 1; p.add(renumberBtn, g);
        return p;
    }

    private void loadCombos() {
        patientBox.removeAllItems(); patientMap.clear();
        doctorBox.removeAllItems(); doctorMap.clear();
        deptBox.removeAllItems(); deptMap.clear();
        try (Connection c = Database.getConnection()) {
            try (PreparedStatement ps = c.prepareStatement("SELECT id, name FROM patients ORDER BY name LIMIT 500"); ResultSet rs = ps.executeQuery()) {
                while (rs.next()) { String s = rs.getString(2) + " (#" + rs.getInt(1) + ")"; patientMap.put(s, rs.getInt(1)); patientBox.addItem(s); }
            }
            try (PreparedStatement ps = c.prepareStatement("SELECT id, name FROM employees WHERE role='Doctor' ORDER BY name"); ResultSet rs = ps.executeQuery()) {
                while (rs.next()) { String s = rs.getString(2) + " (#" + rs.getInt(1) + ")"; doctorMap.put(s, rs.getInt(1)); doctorBox.addItem(s); }
            }
            try (PreparedStatement ps = c.prepareStatement("SELECT id, name FROM departments ORDER BY name"); ResultSet rs = ps.executeQuery()) {
                while (rs.next()) { String s = rs.getString(2); deptMap.put(s, rs.getInt(1)); deptBox.addItem(s); }
            }
        } catch (SQLException e) {
            JOptionPane.showMessageDialog(this, "Error loading lists: " + e.getMessage());
        }
    }

    private void createAppointment() {
        String pSel = (String) patientBox.getSelectedItem();
        String dSel = (String) doctorBox.getSelectedItem();
        String depSel = (String) deptBox.getSelectedItem();
        Integer patientId = pSel == null ? null : patientMap.get(pSel);
        Integer doctorId = dSel == null ? null : doctorMap.get(dSel);
        Integer deptId = depSel == null ? null : deptMap.get(depSel);
        Date startDate = (Date) startSpinner.getValue();
        Date endDate = (Date) endSpinner.getValue();
        if (startDate == null || endDate == null || !endDate.after(startDate)) {
            JOptionPane.showMessageDialog(this, "End time must be after start time"); return;
        }
        if (patientId == null || doctorId == null) { JOptionPane.showMessageDialog(this, "Select patient and doctor"); return; }

        String overlapSql = "SELECT 1 FROM appointments WHERE employee_id=? AND status='scheduled' AND NOT (end_time <= ? OR start_time >= ?) LIMIT 1";
        String insertSql = "INSERT INTO appointments (patient_id, employee_id, department_id, start_time, end_time, status, notes) VALUES (?,?,?,?,?,'scheduled',?)";
        try (Connection c = Database.getConnection()) {
            try (PreparedStatement chk = c.prepareStatement(overlapSql)) {
                chk.setInt(1, doctorId);
                chk.setTimestamp(2, new Timestamp(startDate.getTime()));
                chk.setTimestamp(3, new Timestamp(endDate.getTime()));
                try (ResultSet rs = chk.executeQuery()) {
                    if (rs.next()) { JOptionPane.showMessageDialog(this, "Doctor has another appointment in this time range"); return; }
                }
            }
            try (PreparedStatement ps = c.prepareStatement(insertSql)) {
                ps.setInt(1, patientId);
                ps.setInt(2, doctorId);
                if (deptId == null) ps.setNull(3, Types.INTEGER); else ps.setInt(3, deptId);
                ps.setTimestamp(4, new Timestamp(startDate.getTime()));
                ps.setTimestamp(5, new Timestamp(endDate.getTime()));
                ps.setString(6, notesField.getText().trim());
                ps.executeUpdate();
                loadAppointments();
                EventBus.publish(EventBus.APPOINTMENTS_CHANGED);
            }
        } catch (SQLException e) {
            JOptionPane.showMessageDialog(this, "Error creating appointment: " + e.getMessage());
        }
    }

    private void addMinutesToEnd(int minutes) {
        Calendar cal = Calendar.getInstance();
        cal.setTime((Date) endSpinner.getValue());
        cal.add(Calendar.MINUTE, minutes);
        endSpinner.setValue(cal.getTime());
    }

    private Integer selectedAppointmentId() {
        int row = table.getSelectedRow();
        if (row == -1) { JOptionPane.showMessageDialog(this, "Select an appointment in the table."); return null; }
        Object v = tableModel.getValueAt(row, 1); // Column 1 is the actual database ID
        return (v instanceof Integer) ? (Integer) v : Integer.parseInt(String.valueOf(v));
    }

    private void updateStatusSelected(String status) {
        Integer id = selectedAppointmentId();
        if (id == null) return;
        String sql = "UPDATE appointments SET status=? WHERE id=?";
        try (Connection c = Database.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, status);
            ps.setInt(2, id);
            ps.executeUpdate();
            loadAppointments();
            EventBus.publish(EventBus.APPOINTMENTS_CHANGED);
        } catch (SQLException e) {
            JOptionPane.showMessageDialog(this, "Error updating status: " + e.getMessage());
        }
    }

    private void loadAppointments() {
        tableModel.setRowCount(0);
        String sql = "SELECT a.id, p.name as patient, e.name as doctor, a.start_time, a.end_time, a.status FROM appointments a JOIN patients p ON a.patient_id=p.id JOIN employees e ON a.employee_id=e.id ORDER BY a.id ASC LIMIT 200";
        try (Connection c = Database.getConnection(); PreparedStatement ps = c.prepareStatement(sql); ResultSet rs = ps.executeQuery()) {
            int displayId = 1; // Sequential display ID
            while (rs.next()) {
                tableModel.addRow(new Object[]{displayId++, rs.getInt(1), rs.getString(2), rs.getString(3), rs.getTimestamp(4), rs.getTimestamp(5), rs.getString(6)});
            }
        } catch (SQLException e) {
            JOptionPane.showMessageDialog(this, "Error loading appointments: " + e.getMessage());
        }
    }

    private void deleteSelectedAppointment() {
        Integer id = selectedAppointmentId();
        if (id == null) return;
        
        int confirm = JOptionPane.showConfirmDialog(this, 
            "Delete selected appointment? This will also renumber remaining appointment IDs sequentially.", 
            "Confirm Delete", JOptionPane.YES_NO_OPTION);
        if (confirm != JOptionPane.YES_OPTION) return;

        try (Connection conn = Database.getConnection()) {
            conn.setAutoCommit(false);
            
            try {
                // Delete the appointment
                String deleteSql = "DELETE FROM appointments WHERE id = ?";
                try (PreparedStatement ps = conn.prepareStatement(deleteSql)) {
                    ps.setInt(1, id);
                    ps.executeUpdate();
                }
                
                // Renumber remaining appointments
                renumberAppointmentsAfterDelete(conn);
                
                conn.commit();
                loadAppointments();
                EventBus.publish(EventBus.APPOINTMENTS_CHANGED);
                
                JOptionPane.showMessageDialog(this, "Appointment deleted and IDs renumbered successfully.");
                
            } catch (SQLException e) {
                conn.rollback();
                throw e;
            }
            
        } catch (SQLException e) {
            JOptionPane.showMessageDialog(this, "Error deleting appointment: " + e.getMessage());
        }
    }

    private void renumberAppointmentIds() {
        int confirm = JOptionPane.showConfirmDialog(this, 
            "This will renumber all appointment IDs to be sequential (1, 2, 3, 4...). Continue?", 
            "Renumber Appointment IDs", JOptionPane.YES_NO_OPTION);
        
        if (confirm != JOptionPane.YES_OPTION) return;
        
        try (Connection conn = Database.getConnection()) {
            conn.setAutoCommit(false);
            
            try {
                // Create temporary table with new sequential IDs
                String createTempTable = "CREATE TEMPORARY TABLE temp_appointments AS " +
                    "SELECT ROW_NUMBER() OVER (ORDER BY id) as new_id, id as old_id, patient_id, employee_id, department_id, " +
                    "start_time, end_time, status, notes FROM appointments ORDER BY id";
                
                try (PreparedStatement ps = conn.prepareStatement(createTempTable)) {
                    ps.execute();
                }
                
                // Clear and reset appointments table
                try (PreparedStatement ps = conn.prepareStatement("DELETE FROM appointments")) {
                    ps.execute();
                }
                
                try (PreparedStatement ps = conn.prepareStatement("ALTER TABLE appointments AUTO_INCREMENT = 1")) {
                    ps.execute();
                }
                
                // Insert appointments with new sequential IDs
                String insertAppointments = "INSERT INTO appointments (id, patient_id, employee_id, department_id, start_time, end_time, status, notes) " +
                    "SELECT new_id, patient_id, employee_id, department_id, start_time, end_time, status, notes FROM temp_appointments ORDER BY new_id";
                
                try (PreparedStatement ps = conn.prepareStatement(insertAppointments)) {
                    ps.execute();
                }
                
                // Clean up
                try (PreparedStatement ps = conn.prepareStatement("DROP TEMPORARY TABLE temp_appointments")) {
                    ps.execute();
                }
                
                conn.commit();
                loadAppointments();
                EventBus.publish(EventBus.APPOINTMENTS_CHANGED);
                
                JOptionPane.showMessageDialog(this, "Appointment IDs have been successfully renumbered sequentially!");
                
            } catch (SQLException e) {
                conn.rollback();
                throw e;
            }
            
        } catch (SQLException e) {
            JOptionPane.showMessageDialog(this, "Error renumbering appointment IDs: " + e.getMessage());
        }
    }

    private void renumberAppointmentsAfterDelete(Connection conn) throws SQLException {
        // Create temporary table with new sequential IDs
        String createTempTable = "CREATE TEMPORARY TABLE temp_appointments AS " +
            "SELECT ROW_NUMBER() OVER (ORDER BY id) as new_id, id as old_id, patient_id, employee_id, department_id, " +
            "start_time, end_time, status, notes FROM appointments ORDER BY id";
        
        try (PreparedStatement ps = conn.prepareStatement(createTempTable)) {
            ps.execute();
        }
        
        // Clear and reset appointments table
        try (PreparedStatement ps = conn.prepareStatement("DELETE FROM appointments")) {
            ps.execute();
        }
        
        try (PreparedStatement ps = conn.prepareStatement("ALTER TABLE appointments AUTO_INCREMENT = 1")) {
            ps.execute();
        }
        
        // Insert appointments with new sequential IDs
        String insertAppointments = "INSERT INTO appointments (id, patient_id, employee_id, department_id, start_time, end_time, status, notes) " +
            "SELECT new_id, patient_id, employee_id, department_id, start_time, end_time, status, notes FROM temp_appointments ORDER BY new_id";
        
        try (PreparedStatement ps = conn.prepareStatement(insertAppointments)) {
            ps.execute();
        }
        
        // Clean up
        try (PreparedStatement ps = conn.prepareStatement("DROP TEMPORARY TABLE temp_appointments")) {
            ps.execute();
        }
    }
}


