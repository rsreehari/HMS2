package com.hms.ui;

import com.hms.db.Database;
import com.hms.util.EventBus;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.sql.*;
import java.util.LinkedHashMap;
import java.util.Map;

public class BillingPanel extends JPanel {
    private final JComboBox<String> patientBox = new JComboBox<>();
    private final Map<String, Integer> patientMap = new LinkedHashMap<>();

    private final DefaultTableModel billsModel = new DefaultTableModel(new String[]{"No.","Bill ID","Patient","Total","Status","Created","Paid At"}, 0) {
        @Override public boolean isCellEditable(int r, int c) { return false; }
    };
    private final JTable billsTable = new JTable(billsModel);

    private final DefaultTableModel itemsModel = new DefaultTableModel(new String[]{"No.","ID","Type","Description","Qty","Unit Price","Amount"}, 0) {
        @Override public boolean isCellEditable(int r, int c) { return false; }
    };
    private final JTable itemsTable = new JTable(itemsModel);

    private final JTextField typeField = new JTextField(10);
    private final JTextField descField = new JTextField(14);
    private final JTextField qtyField = new JTextField(6);
    private final JTextField priceField = new JTextField(8);

    public BillingPanel() {
        setLayout(new BorderLayout());
        add(buildTopBar(), BorderLayout.NORTH);
        billsTable.setAutoCreateRowSorter(true);
        itemsTable.setAutoCreateRowSorter(true);
        JSplitPane split = new JSplitPane(JSplitPane.VERTICAL_SPLIT, new JScrollPane(billsTable), buildItemsPanel());
        split.setResizeWeight(0.5);
        add(split, BorderLayout.CENTER);
        loadPatients();
        loadBills();
        // auto-refresh patient list when patients change
        EventBus.subscribe(EventBus.PATIENTS_CHANGED, t -> SwingUtilities.invokeLater(this::loadPatients));
    }

    private JPanel buildTopBar() {
        JPanel p = new JPanel(new GridBagLayout());
        GridBagConstraints g = new GridBagConstraints();
        g.insets = new Insets(4,4,4,4);
        g.fill = GridBagConstraints.HORIZONTAL;
        int y = 0;
        g.gridy = y; g.gridx = 0; p.add(new JLabel("Patient"), g); g.gridx = 1; p.add(patientBox, g);
        JButton newBillBtn = new JButton("New Bill"); newBillBtn.addActionListener(e -> createBill());
        JButton refreshBtn = new JButton("Refresh"); refreshBtn.addActionListener(e -> loadBills());
        JButton issueBtn = new JButton("Issue"); issueBtn.addActionListener(e -> updateBillStatus("issued"));
        JButton paidBtn = new JButton("Mark Paid"); paidBtn.addActionListener(e -> markPaid());
        JButton voidBtn = new JButton("Void"); voidBtn.addActionListener(e -> updateBillStatus("void"));
        JButton deleteBtn = new JButton("Delete Bill"); deleteBtn.addActionListener(e -> deleteSelectedBill());
        JButton renumberBtn = new JButton("Renumber IDs"); renumberBtn.addActionListener(e -> renumberBillIds());
        g.gridx = 2; p.add(newBillBtn, g); g.gridx = 3; p.add(refreshBtn, g); g.gridx = 4; p.add(issueBtn, g); g.gridx = 5; p.add(paidBtn, g); g.gridx = 6; p.add(voidBtn, g);
        y++;
        g.gridy = y; g.gridx = 2; p.add(deleteBtn, g); g.gridx = 3; p.add(renumberBtn, g);
        billsTable.getSelectionModel().addListSelectionListener(e -> { if (!e.getValueIsAdjusting()) loadItemsForSelectedBill(); });
        return p;
    }

    private JPanel buildItemsPanel() {
        JPanel p = new JPanel(new BorderLayout());
        JPanel form = new JPanel(new GridBagLayout());
        GridBagConstraints g = new GridBagConstraints();
        g.insets = new Insets(4,4,4,4);
        g.fill = GridBagConstraints.HORIZONTAL;
        int y = 0;
        g.gridy = y; g.gridx = 0; form.add(new JLabel("Type"), g); g.gridx = 1; form.add(typeField, g);
        g.gridx = 2; form.add(new JLabel("Description"), g); g.gridx = 3; form.add(descField, g);
        y++;
        g.gridy = y; g.gridx = 0; form.add(new JLabel("Qty"), g); g.gridx = 1; form.add(qtyField, g);
        g.gridx = 2; form.add(new JLabel("Unit Price"), g); g.gridx = 3; form.add(priceField, g);
        JButton addItemBtn = new JButton("Add Item"); addItemBtn.addActionListener(e -> addItemToSelectedBill());
        JButton removeItemBtn = new JButton("Remove Item"); removeItemBtn.addActionListener(e -> removeSelectedItem());
        g.gridx = 4; form.add(addItemBtn, g); g.gridx = 5; form.add(removeItemBtn, g);
        p.add(form, BorderLayout.NORTH);
        p.add(new JScrollPane(itemsTable), BorderLayout.CENTER);
        return p;
    }

    private void loadPatients() {
        patientMap.clear(); patientBox.removeAllItems();
        try (Connection c = Database.getConnection(); PreparedStatement ps = c.prepareStatement("SELECT id, name FROM patients ORDER BY name LIMIT 500"); ResultSet rs = ps.executeQuery()) {
            while (rs.next()) { String s = rs.getString(2) + " (#" + rs.getInt(1) + ")"; patientMap.put(s, rs.getInt(1)); patientBox.addItem(s); }
        } catch (SQLException e) { JOptionPane.showMessageDialog(this, "Error loading patients: " + e.getMessage()); }
    }

    private void loadBills() {
        billsModel.setRowCount(0);
        String sql = "SELECT b.id, p.name, b.total, b.status, b.created_at, b.paid_at FROM bills b JOIN patients p ON b.patient_id=p.id ORDER BY b.id ASC LIMIT 200";
        try (Connection c = Database.getConnection(); PreparedStatement ps = c.prepareStatement(sql); ResultSet rs = ps.executeQuery()) {
            int displayId = 1; // Sequential display ID
            while (rs.next()) { billsModel.addRow(new Object[]{displayId++, rs.getInt(1), rs.getString(2), rs.getBigDecimal(3), rs.getString(4), rs.getTimestamp(5), rs.getTimestamp(6)}); }
        } catch (SQLException e) { JOptionPane.showMessageDialog(this, "Error loading bills: " + e.getMessage()); }
    }

    private Integer selectedBillId() {
        int r = billsTable.getSelectedRow();
        if (r == -1) { return null; }
        Object v = billsModel.getValueAt(r, 1); // Column 1 is the actual database ID
        return (v instanceof Integer) ? (Integer) v : Integer.parseInt(String.valueOf(v));
    }

    private void loadItemsForSelectedBill() {
        itemsModel.setRowCount(0);
        Integer billId = selectedBillId();
        if (billId == null) return;
        String sql = "SELECT id, item_type, description, qty, unit_price, amount FROM bill_items WHERE bill_id=? ORDER BY id";
        try (Connection c = Database.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, billId);
            try (ResultSet rs = ps.executeQuery()) {
                int rowNo = 1;
                while (rs.next()) { itemsModel.addRow(new Object[]{rowNo++, rs.getInt(1), rs.getString(2), rs.getString(3), rs.getBigDecimal(4), rs.getBigDecimal(5), rs.getBigDecimal(6)}); }
            }
        } catch (SQLException e) { JOptionPane.showMessageDialog(this, "Error loading items: " + e.getMessage()); }
    }

    private void createBill() {
        String pSel = (String) patientBox.getSelectedItem();
        Integer patientId = pSel == null ? null : patientMap.get(pSel);
        if (patientId == null) { JOptionPane.showMessageDialog(this, "Select a patient"); return; }
        String sql = "INSERT INTO bills (patient_id, total, status) VALUES (?,0,'draft')";
        try (Connection c = Database.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, patientId);
            ps.executeUpdate();
            loadBills();
            EventBus.publish(EventBus.BILLS_CHANGED);
        } catch (SQLException e) { JOptionPane.showMessageDialog(this, "Error creating bill: " + e.getMessage()); }
    }

    private void recalcTotal(Connection c, int billId) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("UPDATE bills SET total=(SELECT COALESCE(SUM(amount),0) FROM bill_items WHERE bill_id=?) WHERE id=?")) {
            ps.setInt(1, billId); ps.setInt(2, billId); ps.executeUpdate();
        }
    }

    private void addItemToSelectedBill() {
        Integer billId = selectedBillId();
        if (billId == null) { JOptionPane.showMessageDialog(this, "Select a bill"); return; }
        String type = typeField.getText().trim();
        String desc = descField.getText().trim();
        if (type.isEmpty()) { JOptionPane.showMessageDialog(this, "Type required"); return; }
        try {
            double qty = Double.parseDouble(qtyField.getText().trim());
            double price = Double.parseDouble(priceField.getText().trim());
            try (Connection c = Database.getConnection()) {
                c.setAutoCommit(false);
                try (PreparedStatement ps = c.prepareStatement("INSERT INTO bill_items (bill_id, item_type, description, qty, unit_price) VALUES (?,?,?,?,?)")) {
                    ps.setInt(1, billId);
                    ps.setString(2, type);
                    ps.setString(3, desc);
                    ps.setBigDecimal(4, new java.math.BigDecimal(qty).setScale(2, java.math.RoundingMode.HALF_UP));
                    ps.setBigDecimal(5, new java.math.BigDecimal(price).setScale(2, java.math.RoundingMode.HALF_UP));
                    ps.executeUpdate();
                }
                recalcTotal(c, billId);
                c.commit();
            }
            loadItemsForSelectedBill();
            loadBills();
            EventBus.publish(EventBus.BILLS_CHANGED);
        } catch (NumberFormatException nfe) { JOptionPane.showMessageDialog(this, "Invalid qty/price"); }
        catch (SQLException e) { JOptionPane.showMessageDialog(this, "Error adding item: " + e.getMessage()); }
    }

    private void removeSelectedItem() {
        int r = itemsTable.getSelectedRow();
        if (r == -1) { JOptionPane.showMessageDialog(this, "Select an item"); return; }
        Integer billId = selectedBillId();
        if (billId == null) return;
        Object idVal = itemsModel.getValueAt(r, 0);
        int itemId = (idVal instanceof Integer) ? (Integer) idVal : Integer.parseInt(String.valueOf(idVal));
        try (Connection c = Database.getConnection()) {
            c.setAutoCommit(false);
            try (PreparedStatement ps = c.prepareStatement("DELETE FROM bill_items WHERE id=?")) { ps.setInt(1, itemId); ps.executeUpdate(); }
            recalcTotal(c, billId);
            c.commit();
            loadItemsForSelectedBill();
            loadBills();
            EventBus.publish(EventBus.BILLS_CHANGED);
        } catch (SQLException e) { JOptionPane.showMessageDialog(this, "Error removing item: " + e.getMessage()); }
    }

    private void updateBillStatus(String status) {
        Integer billId = selectedBillId();
        if (billId == null) { JOptionPane.showMessageDialog(this, "Select a bill"); return; }
        String sql = "UPDATE bills SET status=? WHERE id=?";
        try (Connection c = Database.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, status); ps.setInt(2, billId); ps.executeUpdate(); loadBills(); EventBus.publish(EventBus.BILLS_CHANGED);
        } catch (SQLException e) { JOptionPane.showMessageDialog(this, "Error updating bill: " + e.getMessage()); }
    }

    private void markPaid() {
        Integer billId = selectedBillId();
        if (billId == null) { JOptionPane.showMessageDialog(this, "Select a bill"); return; }
        String sql = "UPDATE bills SET status='paid', paid_at=CURRENT_TIMESTAMP WHERE id=?";
        try (Connection c = Database.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) { ps.setInt(1, billId); ps.executeUpdate(); loadBills(); EventBus.publish(EventBus.BILLS_CHANGED); }
        catch (SQLException e) { JOptionPane.showMessageDialog(this, "Error marking paid: " + e.getMessage()); }
    }

    private void deleteSelectedBill() {
        Integer billId = selectedBillId();
        if (billId == null) { JOptionPane.showMessageDialog(this, "Select a bill"); return; }
        
        int confirm = JOptionPane.showConfirmDialog(this, 
            "Delete selected bill? This will also renumber remaining bill IDs sequentially.", 
            "Confirm Delete", JOptionPane.YES_NO_OPTION);
        if (confirm != JOptionPane.YES_OPTION) return;

        try (Connection conn = Database.getConnection()) {
            conn.setAutoCommit(false);
            
            try {
                // Delete bill items first
                String deleteItemsSql = "DELETE FROM bill_items WHERE bill_id = ?";
                try (PreparedStatement ps = conn.prepareStatement(deleteItemsSql)) {
                    ps.setInt(1, billId);
                    ps.executeUpdate();
                }
                
                // Delete the bill
                String deleteBillSql = "DELETE FROM bills WHERE id = ?";
                try (PreparedStatement ps = conn.prepareStatement(deleteBillSql)) {
                    ps.setInt(1, billId);
                    ps.executeUpdate();
                }
                
                // Renumber remaining bills
                renumberBillsAfterDelete(conn);
                
                conn.commit();
                loadBills();
                EventBus.publish(EventBus.BILLS_CHANGED);
                
                JOptionPane.showMessageDialog(this, "Bill deleted and IDs renumbered successfully.");
                
            } catch (SQLException e) {
                conn.rollback();
                throw e;
            }
            
        } catch (SQLException e) {
            JOptionPane.showMessageDialog(this, "Error deleting bill: " + e.getMessage());
        }
    }

    private void renumberBillIds() {
        int confirm = JOptionPane.showConfirmDialog(this, 
            "This will renumber all bill IDs to be sequential (1, 2, 3, 4...). Continue?", 
            "Renumber Bill IDs", JOptionPane.YES_NO_OPTION);
        
        if (confirm != JOptionPane.YES_OPTION) return;
        
        try (Connection conn = Database.getConnection()) {
            conn.setAutoCommit(false);
            
            try {
                // Create temporary table with new sequential IDs
                String createTempTable = "CREATE TEMPORARY TABLE temp_bills AS " +
                    "SELECT ROW_NUMBER() OVER (ORDER BY id) as new_id, id as old_id, patient_id, total, status, created_at, paid_at " +
                    "FROM bills ORDER BY id";
                
                try (PreparedStatement ps = conn.prepareStatement(createTempTable)) {
                    ps.execute();
                }
                
                // Create temporary table for bill items with new bill IDs
                String createTempItems = "CREATE TEMPORARY TABLE temp_bill_items AS " +
                    "SELECT bi.id, t.new_id as bill_id, bi.item_type, bi.description, bi.qty, bi.unit_price, bi.amount " +
                    "FROM bill_items bi " +
                    "JOIN temp_bills t ON bi.bill_id = t.old_id " +
                    "ORDER BY bi.id";
                
                try (PreparedStatement ps = conn.prepareStatement(createTempItems)) {
                    ps.execute();
                }
                
                // Clear and reset tables
                try (PreparedStatement ps = conn.prepareStatement("DELETE FROM bill_items")) {
                    ps.execute();
                }
                
                try (PreparedStatement ps = conn.prepareStatement("DELETE FROM bills")) {
                    ps.execute();
                }
                
                try (PreparedStatement ps = conn.prepareStatement("ALTER TABLE bills AUTO_INCREMENT = 1")) {
                    ps.execute();
                }
                
                try (PreparedStatement ps = conn.prepareStatement("ALTER TABLE bill_items AUTO_INCREMENT = 1")) {
                    ps.execute();
                }
                
                // Insert bills with new sequential IDs
                String insertBills = "INSERT INTO bills (id, patient_id, total, status, created_at, paid_at) " +
                    "SELECT new_id, patient_id, total, status, created_at, paid_at FROM temp_bills ORDER BY new_id";
                
                try (PreparedStatement ps = conn.prepareStatement(insertBills)) {
                    ps.execute();
                }
                
                // Insert bill items with new bill IDs
                String insertItems = "INSERT INTO bill_items (id, bill_id, item_type, description, qty, unit_price, amount) " +
                    "SELECT id, bill_id, item_type, description, qty, unit_price, amount FROM temp_bill_items ORDER BY id";
                
                try (PreparedStatement ps = conn.prepareStatement(insertItems)) {
                    ps.execute();
                }
                
                // Clean up
                try (PreparedStatement ps = conn.prepareStatement("DROP TEMPORARY TABLE temp_bills")) {
                    ps.execute();
                }
                
                try (PreparedStatement ps = conn.prepareStatement("DROP TEMPORARY TABLE temp_bill_items")) {
                    ps.execute();
                }
                
                conn.commit();
                loadBills();
                EventBus.publish(EventBus.BILLS_CHANGED);
                
                JOptionPane.showMessageDialog(this, "Bill IDs have been successfully renumbered sequentially!");
                
            } catch (SQLException e) {
                conn.rollback();
                throw e;
            }
            
        } catch (SQLException e) {
            JOptionPane.showMessageDialog(this, "Error renumbering bill IDs: " + e.getMessage());
        }
    }

    private void renumberBillsAfterDelete(Connection conn) throws SQLException {
        // Create temporary table with new sequential IDs
        String createTempTable = "CREATE TEMPORARY TABLE temp_bills AS " +
            "SELECT ROW_NUMBER() OVER (ORDER BY id) as new_id, id as old_id, patient_id, total, status, created_at, paid_at " +
            "FROM bills ORDER BY id";
        
        try (PreparedStatement ps = conn.prepareStatement(createTempTable)) {
            ps.execute();
        }
        
        // Create temporary table for bill items with new bill IDs
        String createTempItems = "CREATE TEMPORARY TABLE temp_bill_items AS " +
            "SELECT bi.id, t.new_id as bill_id, bi.item_type, bi.description, bi.qty, bi.unit_price, bi.amount " +
            "FROM bill_items bi " +
            "JOIN temp_bills t ON bi.bill_id = t.old_id " +
            "ORDER BY bi.id";
        
        try (PreparedStatement ps = conn.prepareStatement(createTempItems)) {
            ps.execute();
        }
        
        // Clear and reset tables
        try (PreparedStatement ps = conn.prepareStatement("DELETE FROM bill_items")) {
            ps.execute();
        }
        
        try (PreparedStatement ps = conn.prepareStatement("DELETE FROM bills")) {
            ps.execute();
        }
        
        try (PreparedStatement ps = conn.prepareStatement("ALTER TABLE bills AUTO_INCREMENT = 1")) {
            ps.execute();
        }
        
        try (PreparedStatement ps = conn.prepareStatement("ALTER TABLE bill_items AUTO_INCREMENT = 1")) {
            ps.execute();
        }
        
        // Insert bills with new sequential IDs
        String insertBills = "INSERT INTO bills (id, patient_id, total, status, created_at, paid_at) " +
            "SELECT new_id, patient_id, total, status, created_at, paid_at FROM temp_bills ORDER BY new_id";
        
        try (PreparedStatement ps = conn.prepareStatement(insertBills)) {
            ps.execute();
        }
        
        // Insert bill items with new bill IDs
        String insertItems = "INSERT INTO bill_items (id, bill_id, item_type, description, qty, unit_price, amount) " +
            "SELECT id, bill_id, item_type, description, qty, unit_price, amount FROM temp_bill_items ORDER BY id";
        
        try (PreparedStatement ps = conn.prepareStatement(insertItems)) {
            ps.execute();
        }
        
        // Clean up
        try (PreparedStatement ps = conn.prepareStatement("DROP TEMPORARY TABLE temp_bills")) {
            ps.execute();
        }
        
        try (PreparedStatement ps = conn.prepareStatement("DROP TEMPORARY TABLE temp_bill_items")) {
            ps.execute();
        }
    }
}


