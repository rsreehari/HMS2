package com.hms.ui;

import com.hms.db.Database;
import com.hms.util.EventBus;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.sql.*;

public class RoomsPanel extends JPanel {
    private final JTextField roomNumberField = new JTextField(8);
    private final JTextField typeField = new JTextField(8);
    private final JComboBox<String> statusBox = new JComboBox<>(new String[]{"available","occupied","maintenance"});

    private final DefaultTableModel tableModel = new DefaultTableModel(new String[]{"No.","ID","Room","Type","Status","Patient","Admission Date"}, 0) {
        @Override public boolean isCellEditable(int row, int column) { return false; }
    };
    private final JTable table = new JTable(tableModel);

    public RoomsPanel() {
        setLayout(new BorderLayout());
        add(buildForm(), BorderLayout.NORTH);
        table.setAutoCreateRowSorter(true);
        add(new JScrollPane(table), BorderLayout.CENTER);
        loadRooms();
        // Auto-refresh when patients change
        EventBus.subscribe(EventBus.PATIENTS_CHANGED, t -> SwingUtilities.invokeLater(this::loadRooms));
    }

    private JPanel buildForm() {
        JPanel p = new JPanel(new GridBagLayout());
        GridBagConstraints g = new GridBagConstraints();
        g.insets = new Insets(4,4,4,4);
        g.fill = GridBagConstraints.HORIZONTAL;
        int y = 0;
        g.gridy = y; g.gridx = 0; p.add(new JLabel("Room #"), g); g.gridx = 1; p.add(roomNumberField, g);
        g.gridx = 2; p.add(new JLabel("Type"), g); g.gridx = 3; p.add(typeField, g);
        y++;
        g.gridy = y; g.gridx = 0; p.add(new JLabel("Status"), g); g.gridx = 1; p.add(statusBox, g);
        JButton addBtn = new JButton("Add Room"); addBtn.addActionListener(e -> addRoom());
        JButton refreshBtn = new JButton("Refresh"); refreshBtn.addActionListener(e -> loadRooms());
        JButton setAvailBtn = new JButton("Set Available"); setAvailBtn.addActionListener(e -> updateSelectedStatus("available"));
        JButton setOccBtn = new JButton("Set Occupied"); setOccBtn.addActionListener(e -> updateSelectedStatus("occupied"));
        JButton dischargeBtn = new JButton("Discharge Patient"); dischargeBtn.addActionListener(e -> dischargePatientFromRoom());
        JButton deleteBtn = new JButton("Delete Room"); deleteBtn.addActionListener(e -> deleteSelectedRoom());
        JButton renumberBtn = new JButton("Renumber IDs"); renumberBtn.addActionListener(e -> renumberRoomIds());
        g.gridy = y; g.gridx = 2; p.add(addBtn, g); g.gridx = 3; p.add(refreshBtn, g);
        y++;
        g.gridy = y; g.gridx = 2; p.add(setAvailBtn, g); g.gridx = 3; p.add(setOccBtn, g);
        y++;
        g.gridy = y; g.gridx = 2; p.add(dischargeBtn, g); g.gridx = 3; p.add(deleteBtn, g);
        y++;
        g.gridy = y; g.gridx = 2; p.add(renumberBtn, g);
        return p;
    }

    private void addRoom() {
        String number = roomNumberField.getText().trim();
        String type = typeField.getText().trim();
        String status = (String) statusBox.getSelectedItem();
        if (number.isEmpty() || type.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Room number and type are required");
            return;
        }
        String sql = "INSERT INTO rooms (room_number, type, status) VALUES (?,?,?)";
        try (Connection conn = Database.getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, number);
            ps.setString(2, type);
            ps.setString(3, status);
            ps.executeUpdate();
            roomNumberField.setText(""); typeField.setText(""); statusBox.setSelectedIndex(0);
            loadRooms();
            EventBus.publish(EventBus.ROOMS_CHANGED);
        } catch (SQLException e) {
            JOptionPane.showMessageDialog(this, "Error adding room: " + e.getMessage());
        }
    }

    private void updateSelectedStatus(String status) {
        Integer id = getSelectedRoomId();
        if (id == null) return;
        String sql = "UPDATE rooms SET status=? WHERE id=?";
        try (Connection conn = Database.getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, status);
            ps.setInt(2, id);
            ps.executeUpdate();
            loadRooms();
            EventBus.publish(EventBus.ROOMS_CHANGED);
        } catch (SQLException e) {
            JOptionPane.showMessageDialog(this, "Error updating status: " + e.getMessage());
        }
    }

    private Integer getSelectedRoomId() {
        int row = table.getSelectedRow();
        if (row == -1) { JOptionPane.showMessageDialog(this, "Select a room in the table."); return null; }
        Object idVal = tableModel.getValueAt(row, 1); // Column 1 is the actual database ID
        return (idVal instanceof Integer) ? (Integer) idVal : Integer.parseInt(String.valueOf(idVal));
    }

    private void loadRooms() {
        tableModel.setRowCount(0);
        String sql = "SELECT r.id, r.room_number, r.type, r.status, p.name, p.admission_date " +
                    "FROM rooms r LEFT JOIN patients p ON r.id = p.room_id AND p.status = 'admitted' " +
                    "ORDER BY r.room_number";
        try (Connection conn = Database.getConnection(); PreparedStatement ps = conn.prepareStatement(sql); ResultSet rs = ps.executeQuery()) {
            int displayId = 1; // Sequential display ID
            while (rs.next()) {
                String patientName = rs.getString("name");
                String admissionDate = rs.getTimestamp("admission_date") != null ? 
                    rs.getTimestamp("admission_date").toString().substring(0, 10) : "";
                
                tableModel.addRow(new Object[]{
                    displayId++, // Sequential display ID
                    rs.getInt("id"), // Actual database ID
                    rs.getString("room_number"), 
                    rs.getString("type"), 
                    rs.getString("status"),
                    patientName != null ? patientName : "",
                    admissionDate
                });
            }
        } catch (SQLException e) {
            JOptionPane.showMessageDialog(this, "Error loading rooms: " + e.getMessage());
        }
    }

    private void dischargePatientFromRoom() {
        Integer roomId = getSelectedRoomId();
        if (roomId == null) return;

        // Check if there's a patient in this room
        String checkSql = "SELECT p.id, p.name FROM patients p WHERE p.room_id = ? AND p.status = 'admitted'";
        try (Connection conn = Database.getConnection(); PreparedStatement ps = conn.prepareStatement(checkSql)) {
            ps.setInt(1, roomId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    JOptionPane.showMessageDialog(this, "No admitted patient found in this room.");
                    return;
                }
                
                String patientName = rs.getString("name");
                int patientId = rs.getInt("id");
                
                int confirm = JOptionPane.showConfirmDialog(this, 
                    "Discharge patient '" + patientName + "' from this room?", 
                    "Confirm Discharge", JOptionPane.YES_NO_OPTION);
                
                if (confirm == JOptionPane.YES_OPTION) {
                    // Discharge the patient
                    String dischargeSql = "UPDATE patients SET status='discharged', discharge_date=CURRENT_TIMESTAMP WHERE id=?";
                    try (PreparedStatement dischargePs = conn.prepareStatement(dischargeSql)) {
                        dischargePs.setInt(1, patientId);
                        dischargePs.executeUpdate();
                        
                        // Update room status to available
                        updateSelectedStatus("available");
                        
                        JOptionPane.showMessageDialog(this, "Patient discharged and room made available.");
                        EventBus.publish(EventBus.PATIENTS_CHANGED);
                    }
                }
            }
        } catch (SQLException e) {
            JOptionPane.showMessageDialog(this, "Error discharging patient: " + e.getMessage());
        }
    }

    private void deleteSelectedRoom() {
        Integer roomId = getSelectedRoomId();
        if (roomId == null) return;
        
        // Check if room has patients
        String checkSql = "SELECT COUNT(*) FROM patients WHERE room_id = ? AND status = 'admitted'";
        try (Connection conn = Database.getConnection(); PreparedStatement ps = conn.prepareStatement(checkSql)) {
            ps.setInt(1, roomId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next() && rs.getInt(1) > 0) {
                    JOptionPane.showMessageDialog(this, "Cannot delete room with admitted patients. Discharge patients first.");
                    return;
                }
            }
        } catch (SQLException e) {
            JOptionPane.showMessageDialog(this, "Error checking room occupancy: " + e.getMessage());
            return;
        }
        
        int confirm = JOptionPane.showConfirmDialog(this, 
            "Delete selected room? This will also renumber remaining room IDs sequentially.", 
            "Confirm Delete", JOptionPane.YES_NO_OPTION);
        if (confirm != JOptionPane.YES_OPTION) return;

        try (Connection conn = Database.getConnection()) {
            conn.setAutoCommit(false);
            
            try {
                // Delete the room
                String deleteSql = "DELETE FROM rooms WHERE id = ?";
                try (PreparedStatement ps = conn.prepareStatement(deleteSql)) {
                    ps.setInt(1, roomId);
                    ps.executeUpdate();
                }
                
                // Renumber remaining rooms
                renumberRoomsAfterDelete(conn);
                
                conn.commit();
                loadRooms();
                EventBus.publish(EventBus.ROOMS_CHANGED);
                
                JOptionPane.showMessageDialog(this, "Room deleted and IDs renumbered successfully.");
                
            } catch (SQLException e) {
                conn.rollback();
                throw e;
            }
            
        } catch (SQLException e) {
            JOptionPane.showMessageDialog(this, "Error deleting room: " + e.getMessage());
        }
    }

    private void renumberRoomIds() {
        int confirm = JOptionPane.showConfirmDialog(this, 
            "This will renumber all room IDs to be sequential (1, 2, 3, 4...). Continue?", 
            "Renumber Room IDs", JOptionPane.YES_NO_OPTION);
        
        if (confirm != JOptionPane.YES_OPTION) return;
        
        try (Connection conn = Database.getConnection()) {
            conn.setAutoCommit(false);
            
            try {
                // Create temporary table with new sequential IDs
                String createTempTable = "CREATE TEMPORARY TABLE temp_rooms AS " +
                    "SELECT ROW_NUMBER() OVER (ORDER BY id) as new_id, id as old_id, room_number, type, status " +
                    "FROM rooms ORDER BY id";
                
                try (PreparedStatement ps = conn.prepareStatement(createTempTable)) {
                    ps.execute();
                }
                
                // Update foreign key references in patients table
                String updatePatients = "UPDATE patients p " +
                    "JOIN temp_rooms t ON p.room_id = t.old_id " +
                    "SET p.room_id = t.new_id";
                try (PreparedStatement ps = conn.prepareStatement(updatePatients)) {
                    ps.execute();
                }
                
                // Clear and reset rooms table
                try (PreparedStatement ps = conn.prepareStatement("DELETE FROM rooms")) {
                    ps.execute();
                }
                
                try (PreparedStatement ps = conn.prepareStatement("ALTER TABLE rooms AUTO_INCREMENT = 1")) {
                    ps.execute();
                }
                
                // Insert rooms with new sequential IDs
                String insertRooms = "INSERT INTO rooms (id, room_number, type, status) " +
                    "SELECT new_id, room_number, type, status FROM temp_rooms ORDER BY new_id";
                
                try (PreparedStatement ps = conn.prepareStatement(insertRooms)) {
                    ps.execute();
                }
                
                // Clean up
                try (PreparedStatement ps = conn.prepareStatement("DROP TEMPORARY TABLE temp_rooms")) {
                    ps.execute();
                }
                
                conn.commit();
                loadRooms();
                EventBus.publish(EventBus.ROOMS_CHANGED);
                
                JOptionPane.showMessageDialog(this, "Room IDs have been successfully renumbered sequentially!");
                
            } catch (SQLException e) {
                conn.rollback();
                throw e;
            }
            
        } catch (SQLException e) {
            JOptionPane.showMessageDialog(this, "Error renumbering room IDs: " + e.getMessage());
        }
    }

    private void renumberRoomsAfterDelete(Connection conn) throws SQLException {
        // Create temporary table with new sequential IDs
        String createTempTable = "CREATE TEMPORARY TABLE temp_rooms AS " +
            "SELECT ROW_NUMBER() OVER (ORDER BY id) as new_id, id as old_id, room_number, type, status " +
            "FROM rooms ORDER BY id";
        
        try (PreparedStatement ps = conn.prepareStatement(createTempTable)) {
            ps.execute();
        }
        
        // Update foreign key references
        String updatePatients = "UPDATE patients p " +
            "JOIN temp_rooms t ON p.room_id = t.old_id " +
            "SET p.room_id = t.new_id";
        try (PreparedStatement ps = conn.prepareStatement(updatePatients)) {
            ps.execute();
        }
        
        // Clear and reset rooms table
        try (PreparedStatement ps = conn.prepareStatement("DELETE FROM rooms")) {
            ps.execute();
        }
        
        try (PreparedStatement ps = conn.prepareStatement("ALTER TABLE rooms AUTO_INCREMENT = 1")) {
            ps.execute();
        }
        
        // Insert rooms with new sequential IDs
        String insertRooms = "INSERT INTO rooms (id, room_number, type, status) " +
            "SELECT new_id, room_number, type, status FROM temp_rooms ORDER BY new_id";
        
        try (PreparedStatement ps = conn.prepareStatement(insertRooms)) {
            ps.execute();
        }
        
        // Clean up
        try (PreparedStatement ps = conn.prepareStatement("DROP TEMPORARY TABLE temp_rooms")) {
            ps.execute();
        }
    }
}


