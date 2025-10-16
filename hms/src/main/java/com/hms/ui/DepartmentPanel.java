package com.hms.ui;

import com.hms.db.Database;
import com.hms.util.EventBus;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.sql.*;

public class DepartmentPanel extends JPanel {
    private final JTextField nameField = new JTextField(12);
    private final JTextField descField = new JTextField(16);

    private final DefaultTableModel tableModel = new DefaultTableModel(new String[]{"No.","ID","Name","Description"}, 0) {
        @Override public boolean isCellEditable(int row, int column) { return false; }
    };
    private final JTable table = new JTable(tableModel);

    public DepartmentPanel() {
        setLayout(new BorderLayout());
        add(buildForm(), BorderLayout.NORTH);
        table.setAutoCreateRowSorter(true);
        add(new JScrollPane(table), BorderLayout.CENTER);
        loadDepartments();
    }

    private JPanel buildForm() {
        JPanel p = new JPanel(new GridBagLayout());
        GridBagConstraints g = new GridBagConstraints();
        g.insets = new Insets(4,4,4,4);
        g.fill = GridBagConstraints.HORIZONTAL;
        int y = 0;
        g.gridy = y; g.gridx = 0; p.add(new JLabel("Name"), g); g.gridx = 1; p.add(nameField, g);
        g.gridx = 2; p.add(new JLabel("Description"), g); g.gridx = 3; p.add(descField, g);
        JButton addBtn = new JButton("Add Department"); addBtn.addActionListener(e -> addDepartment());
        JButton refreshBtn = new JButton("Refresh"); refreshBtn.addActionListener(e -> loadDepartments());
        JButton deleteBtn = new JButton("Delete Selected"); deleteBtn.addActionListener(e -> deleteSelectedDepartment());
        JButton renumberBtn = new JButton("Renumber IDs"); renumberBtn.addActionListener(e -> renumberDepartmentIds());
        g.gridx = 4; p.add(addBtn, g); g.gridx = 5; p.add(refreshBtn, g);
        y++;
        g.gridy = y; g.gridx = 4; p.add(deleteBtn, g); g.gridx = 5; p.add(renumberBtn, g);
        return p;
    }

    private void addDepartment() {
        String name = nameField.getText().trim();
        String desc = descField.getText().trim();
        if (name.isEmpty()) { JOptionPane.showMessageDialog(this, "Name required"); return; }
        String sql = "INSERT INTO departments (name, description) VALUES (?,?)";
        try (Connection conn = Database.getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, name);
            ps.setString(2, desc);
            ps.executeUpdate();
            nameField.setText(""); descField.setText("");
            loadDepartments();
            EventBus.publish(EventBus.DEPARTMENTS_CHANGED);
        } catch (SQLException e) {
            JOptionPane.showMessageDialog(this, "Error adding department: " + e.getMessage());
        }
    }

    private void loadDepartments() {
        tableModel.setRowCount(0);
        String sql = "SELECT id, name, description FROM departments ORDER BY id ASC";
        try (Connection conn = Database.getConnection(); PreparedStatement ps = conn.prepareStatement(sql); ResultSet rs = ps.executeQuery()) {
            int displayId = 1; // Sequential display ID
            while (rs.next()) {
                tableModel.addRow(new Object[]{displayId++, rs.getInt(1), rs.getString(2), rs.getString(3)});
            }
        } catch (SQLException e) {
            JOptionPane.showMessageDialog(this, "Error loading departments: " + e.getMessage());
        }
    }

    private Integer getSelectedDepartmentId() {
        int row = table.getSelectedRow();
        if (row == -1) {
            JOptionPane.showMessageDialog(this, "Select a department in the table.");
            return null;
        }
        Object idVal = tableModel.getValueAt(row, 1); // Column 1 is the actual database ID
        return (idVal instanceof Integer) ? (Integer) idVal : Integer.parseInt(String.valueOf(idVal));
    }

    private void deleteSelectedDepartment() {
        Integer id = getSelectedDepartmentId();
        if (id == null) return;
        
        // Check if department has employees or patients
        String checkSql = "SELECT COUNT(*) FROM employees WHERE department_id = ? UNION ALL SELECT COUNT(*) FROM patients WHERE department_id = ?";
        try (Connection conn = Database.getConnection(); PreparedStatement ps = conn.prepareStatement(checkSql)) {
            ps.setInt(1, id);
            ps.setInt(2, id);
            try (ResultSet rs = ps.executeQuery()) {
                int employeeCount = 0;
                int patientCount = 0;
                if (rs.next()) employeeCount = rs.getInt(1);
                if (rs.next()) patientCount = rs.getInt(1);
                
                if (employeeCount > 0 || patientCount > 0) {
                    JOptionPane.showMessageDialog(this, "Cannot delete department with employees or patients. Reassign them first.");
                    return;
                }
            }
        } catch (SQLException e) {
            JOptionPane.showMessageDialog(this, "Error checking department usage: " + e.getMessage());
            return;
        }
        
        int confirm = JOptionPane.showConfirmDialog(this, 
            "Delete selected department? This will also renumber remaining department IDs sequentially.", 
            "Confirm Delete", JOptionPane.YES_NO_OPTION);
        if (confirm != JOptionPane.YES_OPTION) return;

        try (Connection conn = Database.getConnection()) {
            conn.setAutoCommit(false);
            
            try {
                // Delete the department
                String deleteSql = "DELETE FROM departments WHERE id = ?";
                try (PreparedStatement ps = conn.prepareStatement(deleteSql)) {
                    ps.setInt(1, id);
                    ps.executeUpdate();
                }
                
                // Renumber remaining departments
                renumberDepartmentsAfterDelete(conn);
                
                conn.commit();
                loadDepartments();
                EventBus.publish(EventBus.DEPARTMENTS_CHANGED);
                
                JOptionPane.showMessageDialog(this, "Department deleted and IDs renumbered successfully.");
                
            } catch (SQLException e) {
                conn.rollback();
                throw e;
            }
            
        } catch (SQLException e) {
            JOptionPane.showMessageDialog(this, "Error deleting department: " + e.getMessage());
        }
    }

    private void renumberDepartmentIds() {
        int confirm = JOptionPane.showConfirmDialog(this, 
            "This will renumber all department IDs to be sequential (1, 2, 3, 4...). Continue?", 
            "Renumber Department IDs", JOptionPane.YES_NO_OPTION);
        
        if (confirm != JOptionPane.YES_OPTION) return;
        
        try (Connection conn = Database.getConnection()) {
            conn.setAutoCommit(false);
            
            try {
                // Create temporary table with new sequential IDs
                String createTempTable = "CREATE TEMPORARY TABLE temp_departments AS " +
                    "SELECT ROW_NUMBER() OVER (ORDER BY id) as new_id, id as old_id, name, description " +
                    "FROM departments ORDER BY id";
                
                try (PreparedStatement ps = conn.prepareStatement(createTempTable)) {
                    ps.execute();
                }
                
                // Update foreign key references in employees table
                String updateEmployees = "UPDATE employees e " +
                    "JOIN temp_departments t ON e.department_id = t.old_id " +
                    "SET e.department_id = t.new_id";
                try (PreparedStatement ps = conn.prepareStatement(updateEmployees)) {
                    ps.execute();
                }
                
                // Update foreign key references in patients table
                String updatePatients = "UPDATE patients p " +
                    "JOIN temp_departments t ON p.department_id = t.old_id " +
                    "SET p.department_id = t.new_id";
                try (PreparedStatement ps = conn.prepareStatement(updatePatients)) {
                    ps.execute();
                }
                
                // Clear and reset departments table
                try (PreparedStatement ps = conn.prepareStatement("DELETE FROM departments")) {
                    ps.execute();
                }
                
                try (PreparedStatement ps = conn.prepareStatement("ALTER TABLE departments AUTO_INCREMENT = 1")) {
                    ps.execute();
                }
                
                // Insert departments with new sequential IDs
                String insertDepartments = "INSERT INTO departments (id, name, description) " +
                    "SELECT new_id, name, description FROM temp_departments ORDER BY new_id";
                
                try (PreparedStatement ps = conn.prepareStatement(insertDepartments)) {
                    ps.execute();
                }
                
                // Clean up
                try (PreparedStatement ps = conn.prepareStatement("DROP TEMPORARY TABLE temp_departments")) {
                    ps.execute();
                }
                
                conn.commit();
                loadDepartments();
                EventBus.publish(EventBus.DEPARTMENTS_CHANGED);
                
                JOptionPane.showMessageDialog(this, "Department IDs have been successfully renumbered sequentially!");
                
            } catch (SQLException e) {
                conn.rollback();
                throw e;
            }
            
        } catch (SQLException e) {
            JOptionPane.showMessageDialog(this, "Error renumbering department IDs: " + e.getMessage());
        }
    }

    private void renumberDepartmentsAfterDelete(Connection conn) throws SQLException {
        // Create temporary table with new sequential IDs
        String createTempTable = "CREATE TEMPORARY TABLE temp_departments AS " +
            "SELECT ROW_NUMBER() OVER (ORDER BY id) as new_id, id as old_id, name, description " +
            "FROM departments ORDER BY id";
        
        try (PreparedStatement ps = conn.prepareStatement(createTempTable)) {
            ps.execute();
        }
        
        // Update foreign key references
        String updateEmployees = "UPDATE employees e " +
            "JOIN temp_departments t ON e.department_id = t.old_id " +
            "SET e.department_id = t.new_id";
        try (PreparedStatement ps = conn.prepareStatement(updateEmployees)) {
            ps.execute();
        }
        
        String updatePatients = "UPDATE patients p " +
            "JOIN temp_departments t ON p.department_id = t.old_id " +
            "SET p.department_id = t.new_id";
        try (PreparedStatement ps = conn.prepareStatement(updatePatients)) {
            ps.execute();
        }
        
        // Clear and reset departments table
        try (PreparedStatement ps = conn.prepareStatement("DELETE FROM departments")) {
            ps.execute();
        }
        
        try (PreparedStatement ps = conn.prepareStatement("ALTER TABLE departments AUTO_INCREMENT = 1")) {
            ps.execute();
        }
        
        // Insert departments with new sequential IDs
        String insertDepartments = "INSERT INTO departments (id, name, description) " +
            "SELECT new_id, name, description FROM temp_departments ORDER BY new_id";
        
        try (PreparedStatement ps = conn.prepareStatement(insertDepartments)) {
            ps.execute();
        }
        
        // Clean up
        try (PreparedStatement ps = conn.prepareStatement("DROP TEMPORARY TABLE temp_departments")) {
            ps.execute();
        }
    }
}


