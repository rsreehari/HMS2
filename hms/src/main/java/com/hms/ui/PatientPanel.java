package com.hms.ui;

import com.hms.db.Database;
import com.hms.util.EventBus;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.sql.*;
import java.util.LinkedHashMap;
import java.util.Map;

public class PatientPanel extends JPanel {
    private final JTextField nameField = new JTextField(12);
    private final JTextField ageField = new JTextField(4);
    private final JComboBox<String> genderBox = new JComboBox<>(new String[]{"Male","Female","Other"});
    private final JTextField phoneField = new JTextField(10);
    private final JTextField addressField = new JTextField(16);
    private final JComboBox<String> roomBox = new JComboBox<>();
    private final JComboBox<String> departmentBox = new JComboBox<>();
    private final JComboBox<String> doctorBox = new JComboBox<>();
    private final Map<String, Integer> roomMap = new LinkedHashMap<>();
    private final Map<String, Integer> departmentMap = new LinkedHashMap<>();
    private final Map<String, Integer> doctorMap = new LinkedHashMap<>();
    
    // Search components
    private final JTextField searchField = new JTextField(15);
    private final JComboBox<String> searchTypeBox = new JComboBox<>(new String[]{"All", "Name", "Phone", "Room", "Status"});
    private final JButton searchBtn = new JButton("Search");
    private final JButton clearSearchBtn = new JButton("Clear");
    private final JButton renumberBtn = new JButton("Renumber IDs");

    private final DefaultTableModel tableModel = new DefaultTableModel(new String[]{"No.","ID","Name","Age","Gender","Phone","Address","Room","Status"}, 0) {
        @Override public boolean isCellEditable(int row, int column) { return false; }
    };
    private final JTable table = new JTable(tableModel);

    public PatientPanel() {
        setLayout(new BorderLayout());
        add(buildForm(), BorderLayout.NORTH);
        table.setAutoCreateRowSorter(true);
        add(new JScrollPane(table), BorderLayout.CENTER);
        loadRooms();
        loadDepartments();
        loadDoctors();
        loadPatients();
        setupSearchListeners();
        // Auto-refresh when rooms change
        EventBus.subscribe(EventBus.ROOMS_CHANGED, t -> SwingUtilities.invokeLater(this::loadRooms));
        // Auto-refresh when employees (doctors) change
        EventBus.subscribe(EventBus.EMPLOYEES_CHANGED, t -> SwingUtilities.invokeLater(this::loadDoctors));
        // Auto-refresh when departments change
        EventBus.subscribe(EventBus.DEPARTMENTS_CHANGED, t -> SwingUtilities.invokeLater(this::loadDepartments));
        // Also refresh rooms when patient admissions/discharges affect availability
        EventBus.subscribe(EventBus.PATIENTS_CHANGED, t -> SwingUtilities.invokeLater(this::loadRooms));
    }

    private JPanel buildForm() {
        JPanel p = new JPanel(new GridBagLayout());
        GridBagConstraints g = new GridBagConstraints();
        g.insets = new Insets(4,4,4,4);
        g.fill = GridBagConstraints.HORIZONTAL;

        int y = 0;
        g.gridy = y; g.gridx = 0; p.add(new JLabel("Name"), g); g.gridx = 1; p.add(nameField, g);
        g.gridx = 2; p.add(new JLabel("Age"), g); g.gridx = 3; p.add(ageField, g);
        y++;
        g.gridy = y; g.gridx = 0; p.add(new JLabel("Gender"), g); g.gridx = 1; p.add(genderBox, g);
        g.gridx = 2; p.add(new JLabel("Phone"), g); g.gridx = 3; p.add(phoneField, g);
        y++;
        g.gridy = y; g.gridx = 0; p.add(new JLabel("Address"), g); g.gridx = 1; g.gridwidth = 3; p.add(addressField, g); g.gridwidth = 1;
        y++;
        g.gridy = y; g.gridx = 0; p.add(new JLabel("Room"), g); g.gridx = 1; p.add(roomBox, g);
        g.gridx = 2; p.add(new JLabel("Department"), g); g.gridx = 3; p.add(departmentBox, g);
        y++;
        g.gridy = y; g.gridx = 0; p.add(new JLabel("Doctor"), g); g.gridx = 1; p.add(doctorBox, g);
        y++;
        
        // Search section
        g.gridy = y; g.gridx = 0; p.add(new JLabel("Search"), g); g.gridx = 1; p.add(searchField, g);
        g.gridx = 2; p.add(searchTypeBox, g); g.gridx = 3; p.add(searchBtn, g);
        y++;
        g.gridy = y; g.gridx = 0; p.add(clearSearchBtn, g); g.gridx = 1; p.add(renumberBtn, g);
        y++;

        JButton addBtn = new JButton("Add Patient");
        addBtn.addActionListener(e -> addPatient());
        JButton refreshBtn = new JButton("Refresh");
        refreshBtn.addActionListener(e -> { loadRooms(); loadDepartments(); loadDoctors(); loadPatients(); });
        JButton updateBtn = new JButton("Update Selected");
        updateBtn.addActionListener(e -> updateSelectedPatient());
        JButton dischargeBtn = new JButton("Discharge Selected");
        dischargeBtn.addActionListener(e -> dischargeSelectedPatient());
        JButton deleteBtn = new JButton("Delete Selected");
        deleteBtn.addActionListener(e -> deleteSelectedPatient());
        g.gridy = y; g.gridx = 0; p.add(addBtn, g); g.gridx = 1; p.add(refreshBtn, g); g.gridx = 2; p.add(updateBtn, g); g.gridx = 3; p.add(dischargeBtn, g); g.gridx = 4; p.add(deleteBtn, g);

        return p;
    }

    private void addPatient() {
        String name = nameField.getText().trim();
        String ageText = ageField.getText().trim();
        String gender = (String) genderBox.getSelectedItem();
        String phone = phoneField.getText().trim();
        String address = addressField.getText().trim();
        String selectedRoom = (String) roomBox.getSelectedItem();
        String selectedDept = (String) departmentBox.getSelectedItem();
        String selectedDoctor = (String) doctorBox.getSelectedItem();

        if (name.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Name is required");
            return;
        }

        if (selectedRoom == null || selectedRoom.equals("Select Room")) {
            JOptionPane.showMessageDialog(this, "Please select a room for the patient");
            return;
        }

        Integer age = null;
        if (!ageText.isEmpty()) {
            try { age = Integer.parseInt(ageText); } catch (NumberFormatException ex) { JOptionPane.showMessageDialog(this, "Invalid age"); return; }
        }

        Integer roomId = roomMap.get(selectedRoom);
        Integer deptId = departmentMap.get(selectedDept);
        Integer doctorId = doctorMap.get(selectedDoctor);

        // Check if room is available
        if (!isRoomAvailable(roomId)) {
            JOptionPane.showMessageDialog(this, "Selected room is not available. Please choose another room.");
            return;
        }

        String sql = "INSERT INTO patients (name, age, gender, phone, address, room_id, department_id, attending_employee_id, status) VALUES (?,?,?,?,?,?,?,?, 'admitted')";
        try (Connection conn = Database.getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, name);
            if (age == null) ps.setNull(2, Types.INTEGER); else ps.setInt(2, age);
            ps.setString(3, gender);
            ps.setString(4, phone);
            ps.setString(5, address);
            ps.setInt(6, roomId);
            if (deptId == null) ps.setNull(7, Types.INTEGER); else ps.setInt(7, deptId);
            if (doctorId == null) ps.setNull(8, Types.INTEGER); else ps.setInt(8, doctorId);
            ps.executeUpdate();
            
            // Update room status to occupied
            updateRoomStatus(roomId, "occupied");
            
            clearForm();
            loadPatients();
            EventBus.publish(EventBus.PATIENTS_CHANGED);
            JOptionPane.showMessageDialog(this, "Patient admitted successfully and assigned to room " + selectedRoom);
        } catch (SQLException e) {
            if (e.getMessage() != null && e.getMessage().toLowerCase().contains("duplicate")) {
                JOptionPane.showMessageDialog(this, "A patient with this phone already exists.");
            } else {
                JOptionPane.showMessageDialog(this, "Error adding patient: " + e.getMessage());
            }
        }
    }

    private void clearForm() {
        nameField.setText("");
        ageField.setText("");
        genderBox.setSelectedIndex(0);
        phoneField.setText("");
        addressField.setText("");
        roomBox.setSelectedIndex(0);
        departmentBox.setSelectedIndex(0);
        doctorBox.setSelectedIndex(0);
    }

    private void loadPatients() {
        tableModel.setRowCount(0);
        String sql = "SELECT p.id, p.name, p.age, p.gender, p.phone, p.address, p.status, r.room_number " +
                    "FROM patients p LEFT JOIN rooms r ON p.room_id = r.id ORDER BY p.id ASC LIMIT 100";
        try (Connection conn = Database.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            int displayId = 1; // Sequential display ID starting from 1
            while (rs.next()) {
                String roomNumber = rs.getString("room_number");
                Object[] row = new Object[]{
                        displayId++, // Sequential display ID
                        rs.getInt("id"), rs.getString("name"), rs.getObject("age"),
                        rs.getString("gender"), rs.getString("phone"), rs.getString("address"),
                        roomNumber != null ? roomNumber : "Not Assigned",
                        rs.getString("status")
                };
                tableModel.addRow(row);
            }
        } catch (SQLException e) {
            JOptionPane.showMessageDialog(this, "Error loading patients: " + e.getMessage());
        }
    }

    private Integer getSelectedPatientId() {
        int row = table.getSelectedRow();
        if (row == -1) {
            JOptionPane.showMessageDialog(this, "Select a patient in the table.");
            return null;
        }
        Object idVal = tableModel.getValueAt(row, 1);
        return (idVal instanceof Integer) ? (Integer) idVal : Integer.parseInt(String.valueOf(idVal));
    }

    private void updateSelectedPatient() {
        Integer id = getSelectedPatientId();
        if (id == null) return;

        String name = nameField.getText().trim();
        String ageText = ageField.getText().trim();
        String gender = (String) genderBox.getSelectedItem();
        String phone = phoneField.getText().trim();
        String address = addressField.getText().trim();

        Integer age = null;
        if (!ageText.isEmpty()) {
            try { age = Integer.parseInt(ageText); } catch (NumberFormatException ex) { JOptionPane.showMessageDialog(this, "Invalid age"); return; }
        }

        String sql = "UPDATE patients SET name=?, age=?, gender=?, phone=?, address=? WHERE id=?";
        try (Connection conn = Database.getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, name);
            if (age == null) ps.setNull(2, Types.INTEGER); else ps.setInt(2, age);
            ps.setString(3, gender);
            ps.setString(4, phone);
            ps.setString(5, address);
            ps.setInt(6, id);
            int updated = ps.executeUpdate();
            if (updated > 0) {
                loadPatients();
                EventBus.publish(EventBus.PATIENTS_CHANGED);
                JOptionPane.showMessageDialog(this, "Patient updated.");
            }
        } catch (SQLException e) {
            JOptionPane.showMessageDialog(this, "Error updating patient: " + e.getMessage());
        }
    }

    private void dischargeSelectedPatient() {
        Integer id = getSelectedPatientId();
        if (id == null) return;
        int confirm = JOptionPane.showConfirmDialog(this, "Discharge selected patient?", "Confirm", JOptionPane.YES_NO_OPTION);
        if (confirm != JOptionPane.YES_OPTION) return;

        // First get the room_id before discharging
        Integer roomId = getPatientRoomId(id);
        
        String sql = "UPDATE patients SET status='discharged', discharge_date=CURRENT_TIMESTAMP WHERE id=?";
        try (Connection conn = Database.getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, id);
            int updated = ps.executeUpdate();
            if (updated > 0) {
                // Free up the room if patient was assigned to one
                if (roomId != null) {
                    updateRoomStatus(roomId, "available");
                }
                loadPatients();
                EventBus.publish(EventBus.PATIENTS_CHANGED);
                JOptionPane.showMessageDialog(this, "Patient discharged and room made available.");
            }
        } catch (SQLException e) {
            JOptionPane.showMessageDialog(this, "Error discharging patient: " + e.getMessage());
        }
    }

    private void deleteSelectedPatient() {
        Integer id = getSelectedPatientId();
        if (id == null) return;
        int confirm = JOptionPane.showConfirmDialog(this, 
            "Delete selected patient record? This will also renumber remaining patient IDs sequentially.", 
            "Confirm Delete", JOptionPane.YES_NO_OPTION);
        if (confirm != JOptionPane.YES_OPTION) return;

        try (Connection conn = Database.getConnection()) {
            conn.setAutoCommit(false); // Start transaction
            
            try {
                // Step 1: Delete the patient
                String deleteSql = "DELETE FROM patients WHERE id=?";
                try (PreparedStatement ps = conn.prepareStatement(deleteSql)) {
                    ps.setInt(1, id);
                    int deleted = ps.executeUpdate();
                    if (deleted == 0) {
                        JOptionPane.showMessageDialog(this, "Patient not found.");
                        return;
                    }
                }
                
                // Step 2: Renumber remaining patients
                renumberPatientsAfterDelete(conn);
                
                conn.commit(); // Commit transaction
                loadPatients(); // Refresh the display
                EventBus.publish(EventBus.PATIENTS_CHANGED);
                
                JOptionPane.showMessageDialog(this, "Patient deleted and IDs renumbered successfully.");
                
            } catch (SQLException e) {
                conn.rollback(); // Rollback on error
                throw e;
            }
            
        } catch (SQLException e) {
            JOptionPane.showMessageDialog(this, "Unable to delete patient: " + e.getMessage() + 
                "\nIf the patient has related bills, delete or detach them first.", 
                "Delete Failed", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void renumberPatientsAfterDelete(Connection conn) throws SQLException {
        // Create temporary table with new sequential IDs
        String createTempTable = "CREATE TEMPORARY TABLE temp_patients AS " +
            "SELECT ROW_NUMBER() OVER (ORDER BY id) as new_id, id as old_id, name, age, gender, phone, address, " +
            "admission_date, discharge_date, room_id, department_id, attending_employee_id, status " +
            "FROM patients ORDER BY id";
        
        try (PreparedStatement ps = conn.prepareStatement(createTempTable)) {
            ps.execute();
        }
        
        // Update foreign key references
        String updateAppointments = "UPDATE appointments a " +
            "JOIN temp_patients t ON a.patient_id = t.old_id " +
            "SET a.patient_id = t.new_id";
        try (PreparedStatement ps = conn.prepareStatement(updateAppointments)) {
            ps.execute();
        }
        
        // Update billing table (if exists)
        try {
            String updateBilling = "UPDATE bills b " +
                "JOIN temp_patients t ON b.patient_id = t.old_id " +
                "SET b.patient_id = t.new_id";
            try (PreparedStatement ps = conn.prepareStatement(updateBilling)) {
                ps.execute();
            }
        } catch (SQLException e) {
            // Billing table might not exist, continue
        }
        
        // Clear and reset patients table
        try (PreparedStatement ps = conn.prepareStatement("DELETE FROM patients")) {
            ps.execute();
        }
        
        try (PreparedStatement ps = conn.prepareStatement("ALTER TABLE patients AUTO_INCREMENT = 1")) {
            ps.execute();
        }
        
        // Insert patients with new sequential IDs
        String insertPatients = "INSERT INTO patients (id, name, age, gender, phone, address, " +
            "admission_date, discharge_date, room_id, department_id, attending_employee_id, status) " +
            "SELECT new_id, name, age, gender, phone, address, admission_date, discharge_date, " +
            "room_id, department_id, attending_employee_id, status FROM temp_patients ORDER BY new_id";
        
        try (PreparedStatement ps = conn.prepareStatement(insertPatients)) {
            ps.execute();
        }
        
        // Clean up
        try (PreparedStatement ps = conn.prepareStatement("DROP TEMPORARY TABLE temp_patients")) {
            ps.execute();
        }
    }

    private void loadRooms() {
        roomBox.removeAllItems();
        roomMap.clear();
        roomBox.addItem("Select Room");
        
        String sql = "SELECT id, room_number, type, status FROM rooms WHERE status='available' ORDER BY room_number";
        try (Connection conn = Database.getConnection(); PreparedStatement ps = conn.prepareStatement(sql); ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                String roomDisplay = rs.getString("room_number") + " (" + rs.getString("type") + ")";
                roomBox.addItem(roomDisplay);
                roomMap.put(roomDisplay, rs.getInt("id"));
            }
        } catch (SQLException e) {
            JOptionPane.showMessageDialog(this, "Error loading rooms: " + e.getMessage());
        }
    }

    private void loadDepartments() {
        departmentBox.removeAllItems();
        departmentMap.clear();
        departmentBox.addItem("Select Department");
        
        String sql = "SELECT id, name FROM departments ORDER BY name";
        try (Connection conn = Database.getConnection(); PreparedStatement ps = conn.prepareStatement(sql); ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                String deptName = rs.getString("name");
                departmentBox.addItem(deptName);
                departmentMap.put(deptName, rs.getInt("id"));
            }
        } catch (SQLException e) {
            JOptionPane.showMessageDialog(this, "Error loading departments: " + e.getMessage());
        }
    }

    private void loadDoctors() {
        doctorBox.removeAllItems();
        doctorMap.clear();
        doctorBox.addItem("Select Doctor");
        
        String sql = "SELECT id, name FROM employees WHERE role='Doctor' ORDER BY name";
        try (Connection conn = Database.getConnection(); PreparedStatement ps = conn.prepareStatement(sql); ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                String doctorName = rs.getString("name");
                doctorBox.addItem(doctorName);
                doctorMap.put(doctorName, rs.getInt("id"));
            }
        } catch (SQLException e) {
            JOptionPane.showMessageDialog(this, "Error loading doctors: " + e.getMessage());
        }
    }

    private boolean isRoomAvailable(Integer roomId) {
        if (roomId == null) return false;
        
        String sql = "SELECT status FROM rooms WHERE id=?";
        try (Connection conn = Database.getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, roomId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return "available".equals(rs.getString("status"));
                }
            }
        } catch (SQLException e) {
            JOptionPane.showMessageDialog(this, "Error checking room availability: " + e.getMessage());
        }
        return false;
    }

    private void updateRoomStatus(Integer roomId, String status) {
        if (roomId == null) return;
        
        String sql = "UPDATE rooms SET status=? WHERE id=?";
        try (Connection conn = Database.getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, status);
            ps.setInt(2, roomId);
            ps.executeUpdate();
            EventBus.publish(EventBus.ROOMS_CHANGED);
        } catch (SQLException e) {
            JOptionPane.showMessageDialog(this, "Error updating room status: " + e.getMessage());
        }
    }

    private Integer getPatientRoomId(Integer patientId) {
        String sql = "SELECT room_id FROM patients WHERE id=?";
        try (Connection conn = Database.getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, patientId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return rs.getInt("room_id");
                }
            }
        } catch (SQLException e) {
            JOptionPane.showMessageDialog(this, "Error getting patient room: " + e.getMessage());
        }
        return null;
    }

    private void setupSearchListeners() {
        searchBtn.addActionListener(e -> performSearch());
        clearSearchBtn.addActionListener(e -> clearSearch());
        renumberBtn.addActionListener(e -> renumberPatientIds());
        
        // Add Enter key listener to search field
        searchField.addActionListener(e -> performSearch());
    }

    private void performSearch() {
        String searchTerm = searchField.getText().trim();
        String searchType = (String) searchTypeBox.getSelectedItem();
        
        if (searchTerm.isEmpty()) {
            loadPatients(); // Load all patients if search is empty
            return;
        }
        
        tableModel.setRowCount(0);
        String sql = buildSearchQuery(searchType, searchTerm);
        
        try (Connection conn = Database.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            
            // Set parameters based on search type
            String likePattern = "%" + searchTerm + "%";
            switch (searchType) {
                case "Name":
                    ps.setString(1, likePattern);
                    break;
                case "Phone":
                    ps.setString(1, likePattern);
                    break;
                case "Room":
                    ps.setString(1, likePattern);
                    break;
                case "Status":
                    ps.setString(1, likePattern);
                    break;
                case "All":
                default:
                    ps.setString(1, likePattern);
                    ps.setString(2, likePattern);
                    ps.setString(3, likePattern);
                    ps.setString(4, likePattern);
                    break;
            }
            
            try (ResultSet rs = ps.executeQuery()) {
                int displayId = 1; // Sequential display ID for search results
                while (rs.next()) {
                    String roomNumber = rs.getString("room_number");
                    Object[] row = new Object[]{
                            displayId++, // Sequential display ID
                            rs.getInt("id"), rs.getString("name"), rs.getObject("age"),
                            rs.getString("gender"), rs.getString("phone"), rs.getString("address"),
                            roomNumber != null ? roomNumber : "Not Assigned",
                            rs.getString("status")
                    };
                    tableModel.addRow(row);
                }
                
                JOptionPane.showMessageDialog(this, "Found " + tableModel.getRowCount() + " patient(s) matching your search.");
            }
        } catch (SQLException e) {
            JOptionPane.showMessageDialog(this, "Error searching patients: " + e.getMessage());
        }
    }

    private String buildSearchQuery(String searchType, String searchTerm) {
        String baseQuery = "SELECT p.id, p.name, p.age, p.gender, p.phone, p.address, p.status, r.room_number " +
                          "FROM patients p LEFT JOIN rooms r ON p.room_id = r.id WHERE ";
        
        switch (searchType) {
            case "Name":
                return baseQuery + "p.name LIKE ? ORDER BY p.name";
            case "Phone":
                return baseQuery + "p.phone LIKE ? ORDER BY p.phone";
            case "Room":
                return baseQuery + "r.room_number LIKE ? ORDER BY r.room_number";
            case "Status":
                return baseQuery + "p.status LIKE ? ORDER BY p.status";
            case "All":
            default:
                return baseQuery + "(p.name LIKE ? OR p.phone LIKE ? OR r.room_number LIKE ? OR p.status LIKE ?) ORDER BY p.name";
        }
    }

    private void clearSearch() {
        searchField.setText("");
        searchTypeBox.setSelectedIndex(0);
        loadPatients();
    }


    private void renumberPatientIds() {
        int confirm = JOptionPane.showConfirmDialog(this, 
            "This will renumber all patient IDs to be sequential (1, 2, 3, 4...). " +
            "This action cannot be undone. Continue?", 
            "Renumber Patient IDs", JOptionPane.YES_NO_OPTION);
        
        if (confirm != JOptionPane.YES_OPTION) return;
        
        try (Connection conn = Database.getConnection()) {
            conn.setAutoCommit(false); // Start transaction
            
            try {
                // Step 1: Create a temporary table with new sequential IDs
                String createTempTable = "CREATE TEMPORARY TABLE temp_patients AS " +
                    "SELECT ROW_NUMBER() OVER (ORDER BY id) as new_id, id as old_id, name, age, gender, phone, address, " +
                    "admission_date, discharge_date, room_id, department_id, attending_employee_id, status " +
                    "FROM patients ORDER BY id";
                
                try (PreparedStatement ps = conn.prepareStatement(createTempTable)) {
                    ps.execute();
                }
                
                // Step 2: Update foreign key references in other tables
                // Update appointments table
                String updateAppointments = "UPDATE appointments a " +
                    "JOIN temp_patients t ON a.patient_id = t.old_id " +
                    "SET a.patient_id = t.new_id";
                try (PreparedStatement ps = conn.prepareStatement(updateAppointments)) {
                    ps.execute();
                }
                
                // Update billing table (if exists)
                try {
                    String updateBilling = "UPDATE bills b " +
                        "JOIN temp_patients t ON b.patient_id = t.old_id " +
                        "SET b.patient_id = t.new_id";
                    try (PreparedStatement ps = conn.prepareStatement(updateBilling)) {
                        ps.execute();
                    }
                } catch (SQLException e) {
                    // Billing table might not exist, continue
                }
                
                // Step 3: Clear the patients table
                try (PreparedStatement ps = conn.prepareStatement("DELETE FROM patients")) {
                    ps.execute();
                }
                
                // Step 4: Reset auto increment
                try (PreparedStatement ps = conn.prepareStatement("ALTER TABLE patients AUTO_INCREMENT = 1")) {
                    ps.execute();
                }
                
                // Step 5: Insert patients with new sequential IDs
                String insertPatients = "INSERT INTO patients (id, name, age, gender, phone, address, " +
                    "admission_date, discharge_date, room_id, department_id, attending_employee_id, status) " +
                    "SELECT new_id, name, age, gender, phone, address, admission_date, discharge_date, " +
                    "room_id, department_id, attending_employee_id, status FROM temp_patients ORDER BY new_id";
                
                try (PreparedStatement ps = conn.prepareStatement(insertPatients)) {
                    ps.execute();
                }
                
                // Step 6: Clean up temporary table
                try (PreparedStatement ps = conn.prepareStatement("DROP TEMPORARY TABLE temp_patients")) {
                    ps.execute();
                }
                
                conn.commit(); // Commit transaction
                loadPatients(); // Refresh the display
                EventBus.publish(EventBus.PATIENTS_CHANGED);
                
                JOptionPane.showMessageDialog(this, "Patient IDs have been successfully renumbered sequentially!");
                
            } catch (SQLException e) {
                conn.rollback(); // Rollback on error
                throw e;
            }
            
        } catch (SQLException e) {
            JOptionPane.showMessageDialog(this, "Error renumbering patient IDs: " + e.getMessage(), 
                "Renumber Failed", JOptionPane.ERROR_MESSAGE);
        }
    }
}


