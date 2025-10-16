package com.hms.ui;

import com.hms.db.Database;
import com.hms.util.EventBus;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.sql.*;
import java.util.LinkedHashMap;
import java.util.Map;

public class EmployeePanel extends JPanel {
    private final JTextField nameField = new JTextField(12);
    private final JComboBox<String> roleBox = new JComboBox<>(new String[]{"Doctor","Nurse","Staff"});
    private final JTextField phoneField = new JTextField(10);
    private final JComboBox<String> deptBox = new JComboBox<>();
    private final Map<String, Integer> deptNameToId = new LinkedHashMap<>();

    private final DefaultTableModel tableModel = new DefaultTableModel(new String[]{"No.","ID","Name","Role","Phone","Department"}, 0) {
        @Override public boolean isCellEditable(int row, int column) { return false; }
    };
    private final JTable table = new JTable(tableModel);

    public EmployeePanel() {
        setLayout(new BorderLayout());
        add(buildForm(), BorderLayout.NORTH);
        table.setAutoCreateRowSorter(true);
        add(new JScrollPane(table), BorderLayout.CENTER);
        loadDepartmentsIntoCombo();
        loadEmployees();
    }

    private JPanel buildForm() {
        JPanel p = new JPanel(new GridBagLayout());
        GridBagConstraints g = new GridBagConstraints();
        g.insets = new Insets(4,4,4,4);
        g.fill = GridBagConstraints.HORIZONTAL;
        int y = 0;
        g.gridy = y; g.gridx = 0; p.add(new JLabel("Name"), g); g.gridx = 1; p.add(nameField, g);
        g.gridx = 2; p.add(new JLabel("Role"), g); g.gridx = 3; p.add(roleBox, g);
        y++;
        g.gridy = y; g.gridx = 0; p.add(new JLabel("Phone"), g); g.gridx = 1; p.add(phoneField, g);
        g.gridx = 2; p.add(new JLabel("Department"), g); g.gridx = 3; p.add(deptBox, g);
        JButton addBtn = new JButton("Add Employee"); addBtn.addActionListener(e -> addEmployee());
        JButton refreshBtn = new JButton("Refresh"); refreshBtn.addActionListener(e -> loadEmployees());
        JButton deleteBtn = new JButton("Delete Selected"); deleteBtn.addActionListener(e -> deleteSelectedEmployee());
        JButton renumberBtn = new JButton("Renumber IDs"); renumberBtn.addActionListener(e -> renumberEmployeeIds());
        g.gridx = 4; p.add(addBtn, g); g.gridx = 5; p.add(refreshBtn, g);
        y++;
        g.gridy = y; g.gridx = 4; p.add(deleteBtn, g); g.gridx = 5; p.add(renumberBtn, g);
        return p;
    }

    private void loadDepartmentsIntoCombo() {
        deptBox.removeAllItems();
        deptNameToId.clear();
        String sql = "SELECT id, name FROM departments ORDER BY name";
        try (Connection conn = Database.getConnection(); PreparedStatement ps = conn.prepareStatement(sql); ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                int id = rs.getInt(1);
                String name = rs.getString(2);
                deptNameToId.put(name, id);
                deptBox.addItem(name);
            }
        } catch (SQLException e) {
            JOptionPane.showMessageDialog(this, "Error loading departments: " + e.getMessage());
        }
    }

    private void addEmployee() {
        String name = nameField.getText().trim();
        String role = (String) roleBox.getSelectedItem();
        String phone = phoneField.getText().trim();
        String deptName = (String) deptBox.getSelectedItem();
        Integer deptId = deptName == null ? null : deptNameToId.get(deptName);
        if (name.isEmpty() || role.isEmpty()) { JOptionPane.showMessageDialog(this, "Name and role required"); return; }
        String sql = "INSERT INTO employees (name, role, phone, department_id) VALUES (?,?,?,?)";
        try (Connection conn = Database.getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, name);
            ps.setString(2, role);
            ps.setString(3, phone);
            if (deptId == null) ps.setNull(4, Types.INTEGER); else ps.setInt(4, deptId);
            ps.executeUpdate();
            nameField.setText(""); roleBox.setSelectedIndex(0); phoneField.setText("");
            loadEmployees();
            EventBus.publish(EventBus.EMPLOYEES_CHANGED);
        } catch (SQLException e) {
            if (e.getMessage() != null && e.getMessage().toLowerCase().contains("duplicate")) {
                JOptionPane.showMessageDialog(this, "An employee with this phone already exists.");
            } else {
                JOptionPane.showMessageDialog(this, "Error adding employee: " + e.getMessage());
            }
        }
    }

    private void loadEmployees() {
        tableModel.setRowCount(0);
        String sql = "SELECT e.id, e.name, e.role, e.phone, d.name as dept FROM employees e LEFT JOIN departments d ON e.department_id=d.id ORDER BY e.id ASC";
        try (Connection conn = Database.getConnection(); PreparedStatement ps = conn.prepareStatement(sql); ResultSet rs = ps.executeQuery()) {
            int displayId = 1; // Sequential display ID
            while (rs.next()) {
                tableModel.addRow(new Object[]{displayId++, rs.getInt("id"), rs.getString("name"), rs.getString("role"), rs.getString("phone"), rs.getString("dept")});
            }
        } catch (SQLException e) {
            JOptionPane.showMessageDialog(this, "Error loading employees: " + e.getMessage());
        }
    }

    private Integer getSelectedEmployeeId() {
        int row = table.getSelectedRow();
        if (row == -1) {
            JOptionPane.showMessageDialog(this, "Select an employee in the table.");
            return null;
        }
        Object idVal = tableModel.getValueAt(row, 1); // Column 1 is the actual database ID
        return (idVal instanceof Integer) ? (Integer) idVal : Integer.parseInt(String.valueOf(idVal));
    }

    private void deleteSelectedEmployee() {
        Integer id = getSelectedEmployeeId();
        if (id == null) return;
        
        // Check if employee has patients assigned
        String checkSql = "SELECT COUNT(*) FROM patients WHERE attending_employee_id = ?";
        try (Connection conn = Database.getConnection(); PreparedStatement ps = conn.prepareStatement(checkSql)) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next() && rs.getInt(1) > 0) {
                    JOptionPane.showMessageDialog(this, "Cannot delete employee with assigned patients. Reassign patients first.");
                    return;
                }
            }
        } catch (SQLException e) {
            JOptionPane.showMessageDialog(this, "Error checking employee assignments: " + e.getMessage());
            return;
        }
        
        int confirm = JOptionPane.showConfirmDialog(this, 
            "Delete selected employee? This will also renumber remaining employee IDs sequentially.", 
            "Confirm Delete", JOptionPane.YES_NO_OPTION);
        if (confirm != JOptionPane.YES_OPTION) return;

        try (Connection conn = Database.getConnection()) {
            conn.setAutoCommit(false);
            
            try {
                // Delete the employee
                String deleteSql = "DELETE FROM employees WHERE id = ?";
                try (PreparedStatement ps = conn.prepareStatement(deleteSql)) {
                    ps.setInt(1, id);
                    ps.executeUpdate();
                }
                
                // Renumber remaining employees
                renumberEmployeesAfterDelete(conn);
                
                conn.commit();
                loadEmployees();
                EventBus.publish(EventBus.EMPLOYEES_CHANGED);
                
                JOptionPane.showMessageDialog(this, "Employee deleted and IDs renumbered successfully.");
                
            } catch (SQLException e) {
                conn.rollback();
                throw e;
            }
            
        } catch (SQLException e) {
            JOptionPane.showMessageDialog(this, "Error deleting employee: " + e.getMessage());
        }
    }

    private void renumberEmployeeIds() {
        int confirm = JOptionPane.showConfirmDialog(this, 
            "This will renumber all employee IDs to be sequential (1, 2, 3, 4...). Continue?", 
            "Renumber Employee IDs", JOptionPane.YES_NO_OPTION);
        
        if (confirm != JOptionPane.YES_OPTION) return;
        
        try (Connection conn = Database.getConnection()) {
            conn.setAutoCommit(false);
            
            try {
                // Create temporary table with new sequential IDs
                String createTempTable = "CREATE TEMPORARY TABLE temp_employees AS " +
                    "SELECT ROW_NUMBER() OVER (ORDER BY id) as new_id, id as old_id, name, role, phone, department_id " +
                    "FROM employees ORDER BY id";
                
                try (PreparedStatement ps = conn.prepareStatement(createTempTable)) {
                    ps.execute();
                }
                
                // Update foreign key references in patients table
                String updatePatients = "UPDATE patients p " +
                    "JOIN temp_employees t ON p.attending_employee_id = t.old_id " +
                    "SET p.attending_employee_id = t.new_id";
                try (PreparedStatement ps = conn.prepareStatement(updatePatients)) {
                    ps.execute();
                }
                
                // Clear and reset employees table
                try (PreparedStatement ps = conn.prepareStatement("DELETE FROM employees")) {
                    ps.execute();
                }
                
                try (PreparedStatement ps = conn.prepareStatement("ALTER TABLE employees AUTO_INCREMENT = 1")) {
                    ps.execute();
                }
                
                // Insert employees with new sequential IDs
                String insertEmployees = "INSERT INTO employees (id, name, role, phone, department_id) " +
                    "SELECT new_id, name, role, phone, department_id FROM temp_employees ORDER BY new_id";
                
                try (PreparedStatement ps = conn.prepareStatement(insertEmployees)) {
                    ps.execute();
                }
                
                // Clean up
                try (PreparedStatement ps = conn.prepareStatement("DROP TEMPORARY TABLE temp_employees")) {
                    ps.execute();
                }
                
                conn.commit();
                loadEmployees();
                EventBus.publish(EventBus.EMPLOYEES_CHANGED);
                
                JOptionPane.showMessageDialog(this, "Employee IDs have been successfully renumbered sequentially!");
                
            } catch (SQLException e) {
                conn.rollback();
                throw e;
            }
            
        } catch (SQLException e) {
            JOptionPane.showMessageDialog(this, "Error renumbering employee IDs: " + e.getMessage());
        }
    }

    private void renumberEmployeesAfterDelete(Connection conn) throws SQLException {
        // Create temporary table with new sequential IDs
        String createTempTable = "CREATE TEMPORARY TABLE temp_employees AS " +
            "SELECT ROW_NUMBER() OVER (ORDER BY id) as new_id, id as old_id, name, role, phone, department_id " +
            "FROM employees ORDER BY id";
        
        try (PreparedStatement ps = conn.prepareStatement(createTempTable)) {
            ps.execute();
        }
        
        // Update foreign key references
        String updatePatients = "UPDATE patients p " +
            "JOIN temp_employees t ON p.attending_employee_id = t.old_id " +
            "SET p.attending_employee_id = t.new_id";
        try (PreparedStatement ps = conn.prepareStatement(updatePatients)) {
            ps.execute();
        }
        
        // Clear and reset employees table
        try (PreparedStatement ps = conn.prepareStatement("DELETE FROM employees")) {
            ps.execute();
        }
        
        try (PreparedStatement ps = conn.prepareStatement("ALTER TABLE employees AUTO_INCREMENT = 1")) {
            ps.execute();
        }
        
        // Insert employees with new sequential IDs
        String insertEmployees = "INSERT INTO employees (id, name, role, phone, department_id) " +
            "SELECT new_id, name, role, phone, department_id FROM temp_employees ORDER BY new_id";
        
        try (PreparedStatement ps = conn.prepareStatement(insertEmployees)) {
            ps.execute();
        }
        
        // Clean up
        try (PreparedStatement ps = conn.prepareStatement("DROP TEMPORARY TABLE temp_employees")) {
            ps.execute();
        }
    }
}


