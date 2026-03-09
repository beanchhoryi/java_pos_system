/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/GUIForms/JFrame.java to edit this template
 */
package productmanagement;

import java.awt.Image;
import java.io.File;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import javax.swing.ImageIcon;
import javax.swing.JOptionPane;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableModel;
import java.sql.Statement;
import java.sql.SQLException;

public class SaleForm extends javax.swing.JFrame {
    private DefaultTableModel productModel;
    private DefaultTableModel cartModel;
    private String loginUsername;
    private  String loginRole;

    public SaleForm() {
        initComponents();
        this.setLocationRelativeTo(null);
        this.setDefaultCloseOperation(javax.swing.JFrame.DISPOSE_ON_CLOSE);
        
        setupTables();
        eventListeners();
        setDefaults();
        loadTable();
        
        LocalDateTime currentDateTime = LocalDateTime.now();
        DateTimeFormatter formatter = DateTimeFormatter.ofPattern("dd MMMM yyyy hh:mm:ss a");
        lblDate.setText("Date: " + currentDateTime.format(formatter));
    }
    
    private void setupTables() {
        productModel = new DefaultTableModel(new Object[]{"Picture", "Name", "Price", "Stock"}, 0) {
            @Override
            public Class<?> getColumnClass(int column) {
                return (column == 0) ? ImageIcon.class : Object.class;
            }
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
        jTable.setModel(productModel);
        jTable.setRowHeight(50);

        cartModel = new DefaultTableModel(new Object[]{"Product Name", "Price", "Qty", "Total", "Action"}, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return column == 2;
            }
        };
        jTable1.setModel(cartModel);
    }
    
    private void eventListeners() {
        DocumentListener calcListener = new DocumentListener() {
            public void changedUpdate(DocumentEvent e) { calculate(); }
            public void removeUpdate(DocumentEvent e) { calculate(); }
            public void insertUpdate(DocumentEvent e) { calculate(); }
        };
        
        txtDiscount.getDocument().addDocumentListener(calcListener);
        txtCashReceive.getDocument().addDocumentListener(calcListener);
        
        cbDollar.addActionListener(e -> cashChange());
        cbRiel.addActionListener(e -> cashChange());
        txtSearch.addActionListener(e -> search());
    }
    
    private void setDefaults() {
        cbDollar.setSelected(true);
        txtCashBack.setText("$0.00");
        txtDiscount.setText("0");
        txtTotalUs.setText("0.00");
        txtTotalKh.setText("0.00");
    }
    
    public void userLogin(String username, String role) {
        this.loginUsername = username;
        this.loginRole = role;
        lblCashier.setText("Cashier: " + loginUsername);
    }
    
    private void loadTable() {
        try (var conn = DBConnection.connect()) {
            String sql = "SELECT * FROM Product";
            var pst = conn.prepareStatement(sql);
            var rs = pst.executeQuery();

            productModel.setRowCount(0);

            while (rs.next()) {
                String imagePath = rs.getString("image");
                String name = rs.getString("product_name");
                double price = rs.getDouble("price");
                int stockQty = rs.getInt("stock_qty");
                
                ImageIcon icon = null;
                if (imagePath != null && !imagePath.isEmpty()) {
                    File imageFile = new File("images/" + imagePath);
                    if (imageFile.exists()) {
                        Image img = new ImageIcon(imageFile.getAbsolutePath()).getImage()
                                  .getScaledInstance(40, 40, Image.SCALE_SMOOTH);
                        icon = new ImageIcon(img);
                    }
                }
                productModel.addRow(new Object[]{icon, name, price, stockQty});
            }
        } catch (Exception e) {
            JOptionPane.showMessageDialog(this, "Error: " + e.getMessage());
        }
    }
    
    private void addToCart(String productName, double price) {
        for (int i = 0; i < cartModel.getRowCount(); i++) {
            if (cartModel.getValueAt(i, 0).equals(productName)) {
                int currentQty = (int) cartModel.getValueAt(i, 2);
                cartModel.setValueAt(currentQty + 1, i, 2);
                cartModel.setValueAt(price * (currentQty + 1), i, 3);
                calculate();
                return;
            }
        }
        cartModel.addRow(new Object[]{productName, price, 1, price, "Remove"});
        calculate();
    }
    
    private void calculate() {
        double subtotal = 0;
        for (int i = 0; i < cartModel.getRowCount(); i++) {
            double price = (double) cartModel.getValueAt(i, 1);
            int qty = (int) cartModel.getValueAt(i, 2);
            subtotal += price * qty;
        }
        txtSubtotal.setText(String.format("$%.2f", subtotal));

        try {
            double discount = Double.parseDouble(txtDiscount.getText().replace("%", ""));
            double totalUsd = subtotal - (subtotal * (discount / 100));
            double totalKh = totalUsd * 4000;

            txtTotalUs.setText(String.format("$%.2f", totalUsd));
            txtTotalKh.setText(String.format("R%.2f", totalKh));
            cashChange();
        } catch (Exception e) {
            txtTotalUs.setText("$0.00");
            txtTotalKh.setText("R0.00");
            cashChange();
        }
    }
    
    private boolean checkStock() {
        try (var conn = DBConnection.connect()) {
            for (int i = 0; i < cartModel.getRowCount(); i++) {
                String productName = cartModel.getValueAt(i, 0).toString();
                int qtyInCart = (int) cartModel.getValueAt(i, 2);

                String sql = "SELECT stock_qty FROM product WHERE product_name = ?";
                var pst = conn.prepareStatement(sql);
                pst.setString(1, productName);
                var rs = pst.executeQuery();

                if (rs.next()) {
                    int currentStock = rs.getInt("stock_qty");
                    if (currentStock < qtyInCart) {
                        JOptionPane.showMessageDialog(this, 
                            "Not enough stock for " + productName + 
                            "\nAvailable: " + currentStock + ", In cart: " + qtyInCart);
                        return false;
                    }
                }
            }
            return true;
        } catch (Exception e) {
            JOptionPane.showMessageDialog(this, "Error checking stock: " + e.getMessage());
            return false;
        }
    }
    
    private void returnStock(String productName, int qty) {
        for (int i = 0; i < productModel.getRowCount(); i++) {
            if (productModel.getValueAt(i, 1).equals(productName)) {
                int currentStock = (int) productModel.getValueAt(i, 3);
                productModel.setValueAt(currentStock + qty, i, 3);
                break;
            }
        }
    }
    
    private void updateStock() {
        try (var conn = DBConnection.connect()) {
            String updateSQL = "UPDATE Product SET stock_qty = stock_qty - ? WHERE id = ?";
            var updatePst = conn.prepareStatement(updateSQL);

            for (int i = 0; i < cartModel.getRowCount(); i++) {
                String productName = cartModel.getValueAt(i, 0).toString();
                int qtySold = (int) cartModel.getValueAt(i, 2);
                int product_id = getProductID(productName);

                updatePst.setInt(1, qtySold);
                updatePst.setInt(2, product_id);
                updatePst.executeUpdate();
            }
        } catch (Exception e) {
            JOptionPane.showMessageDialog(this, "Error: " + e.getMessage());
        }
    }
    
    private void cashChange() {
        try {
            double totalUsd = Double.parseDouble(txtTotalUs.getText().replace("$", ""));
            double cashReceived = Double.parseDouble(txtCashReceive.getText());

            double change;
            if (cbRiel.isSelected()) {
                double cashUsd = cashReceived / 4000;
                change = cashUsd - totalUsd;
            } else {
                change = cashReceived - totalUsd;
            }
            txtCashBack.setText(String.format("$%.2f", change));
        } catch (Exception e) {
            txtCashBack.setText("$0.00");
        }
    }
    
    private void search() {
        String keyword = txtSearch.getText().trim();
        try (var conn = DBConnection.connect()) {
            String sql = "SELECT * FROM Product WHERE product_name LIKE ?";
            var pst = conn.prepareStatement(sql);
            pst.setString(1, "%" + keyword + "%");
            var rs = pst.executeQuery();

            productModel.setRowCount(0);

            while (rs.next()) {
                String imagePath = rs.getString("image");
                String name = rs.getString("product_name");
                double price = rs.getDouble("price");
                int stockQty = rs.getInt("stock_qty");

                ImageIcon icon = null;
                if (imagePath != null && !imagePath.isEmpty()) {
                    File imageFile = new File("images/" + imagePath);
                    if (imageFile.exists()) {
                        Image img = new ImageIcon(imageFile.getAbsolutePath()).getImage()
                                  .getScaledInstance(40, 40, Image.SCALE_SMOOTH);
                        icon = new ImageIcon(img);
                    }
                }
                productModel.addRow(new Object[]{icon, name, price, stockQty});
            }

            if (keyword.isEmpty()) {
                loadTable();
            }
        } catch (Exception e) {
            JOptionPane.showMessageDialog(this, "Search error: " + e.getMessage());
        }
    }
    
    private int getStaffID(String username) {
        try (var conn = DBConnection.connect()) {
            String sql = "SELECT id FROM Staff WHERE username = ?";
            var pst = conn.prepareStatement(sql);
            pst.setString(1, username);
            var rs = pst.executeQuery();

            if (rs.next()) {
                return rs.getInt("id");
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
        return -1;
    }
    
    private int getProductID(String productName) {
        try (var conn = DBConnection.connect()) {
            String sql = "SELECT id FROM Product WHERE product_name = ?";
            var pst = conn.prepareStatement(sql);
            pst.setString(1, productName);
            var rs = pst.executeQuery();

            if (rs.next()) {
                return rs.getInt("id");
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
        return -1;
    }
    
    private void saveToDB(int staff_id) {
        try (var conn = DBConnection.connect()) {
            String invoiceSQL = "INSERT INTO invoice (date, total, staff_id) VALUES (NOW(), ?, ?)";
            var invoicePst = conn.prepareStatement(invoiceSQL, Statement.RETURN_GENERATED_KEYS);

            double totalUsd = Double.parseDouble(txtTotalUs.getText().replace("$", ""));
            invoicePst.setDouble(1, totalUsd);
            invoicePst.setInt(2, staff_id);
            invoicePst.executeUpdate();

            int invoice_id;
            var rs = invoicePst.getGeneratedKeys();
            if (rs.next()) {
                invoice_id = rs.getInt(1);
            } else {
                throw new SQLException("Failed to get invoice ID");
            }

            String detailSQL = "INSERT INTO invoice_detail (qty, product_id, invoice_id) VALUES (?, ?, ?)";
            var detailPst = conn.prepareStatement(detailSQL);
            
            for (int i = 0; i < cartModel.getRowCount(); i++) {
                String productName = cartModel.getValueAt(i, 0).toString();
                int qty = (int) cartModel.getValueAt(i, 2);
                int product_id = getProductID(productName);

                detailPst.setInt(1, qty);
                detailPst.setInt(2, product_id);
                detailPst.setInt(3, invoice_id);
                detailPst.executeUpdate();
            }
            
            updateStock();
            
            JOptionPane.showMessageDialog(this, "Sale saved! Invoice #" + invoice_id);
        } catch (Exception e) {
            JOptionPane.showMessageDialog(this, "Error: " + e.getMessage());
        }
    }
    
    private void clearCart() {
        cartModel.setRowCount(0);
        txtSubtotal.setText("$0.00");
        txtDiscount.setText("0");
        txtTotalUs.setText("$0.00");
        txtTotalKh.setText("$0.00");
        txtCashReceive.setText("0");
        txtCashBack.setText("$0.00");
    }
    
    @SuppressWarnings("unchecked")
    // <editor-fold defaultstate="collapsed" desc="Generated Code">//GEN-BEGIN:initComponents
    private void initComponents() {

        jLabel13 = new javax.swing.JLabel();
        jLabel14 = new javax.swing.JLabel();
        jPanel5 = new javax.swing.JPanel();
        jLabel17 = new javax.swing.JLabel();
        jPanel1 = new javax.swing.JPanel();
        jLabel1 = new javax.swing.JLabel();
        jSeparator2 = new javax.swing.JSeparator();
        jScrollPane1 = new javax.swing.JScrollPane();
        jTable = new javax.swing.JTable();
        txtSearch = new javax.swing.JTextField();
        jPanel2 = new javax.swing.JPanel();
        jLabel4 = new javax.swing.JLabel();
        jLabel7 = new javax.swing.JLabel();
        jLabel9 = new javax.swing.JLabel();
        jLabel10 = new javax.swing.JLabel();
        btnCompute = new javax.swing.JButton();
        txtDiscount = new javax.swing.JTextField();
        txtTotalUs = new javax.swing.JTextField();
        jLabel11 = new javax.swing.JLabel();
        txtTotalKh = new javax.swing.JTextField();
        jLabel12 = new javax.swing.JLabel();
        txtCashReceive = new javax.swing.JTextField();
        jPanel6 = new javax.swing.JPanel();
        jLabel8 = new javax.swing.JLabel();
        lblDate = new javax.swing.JLabel();
        lblCashier = new javax.swing.JLabel();
        jScrollPane2 = new javax.swing.JScrollPane();
        jTable1 = new javax.swing.JTable();
        cbRiel = new javax.swing.JCheckBox();
        jLabel15 = new javax.swing.JLabel();
        txtCashBack = new javax.swing.JTextField();
        txtSubtotal = new javax.swing.JTextField();
        cbDollar = new javax.swing.JCheckBox();

        jLabel13.setText("jLabel2");
        jLabel13.setBorder(javax.swing.BorderFactory.createLineBorder(new java.awt.Color(0, 0, 0)));

        jLabel14.setHorizontalAlignment(javax.swing.SwingConstants.CENTER);
        jLabel14.setText("jLabel3");

        jPanel5.setBackground(new java.awt.Color(0, 153, 51));

        jLabel17.setBackground(new java.awt.Color(0, 0, 0));
        jLabel17.setFont(new java.awt.Font("Calibri", 1, 14)); // NOI18N
        jLabel17.setForeground(new java.awt.Color(0, 0, 0));
        jLabel17.setHorizontalAlignment(javax.swing.SwingConstants.CENTER);
        jLabel17.setText("Item");

        javax.swing.GroupLayout jPanel5Layout = new javax.swing.GroupLayout(jPanel5);
        jPanel5.setLayout(jPanel5Layout);
        jPanel5Layout.setHorizontalGroup(
            jPanel5Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jPanel5Layout.createSequentialGroup()
                .addContainerGap()
                .addComponent(jLabel17, javax.swing.GroupLayout.PREFERRED_SIZE, 283, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addContainerGap(11, Short.MAX_VALUE))
        );
        jPanel5Layout.setVerticalGroup(
            jPanel5Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, jPanel5Layout.createSequentialGroup()
                .addGap(0, 0, Short.MAX_VALUE)
                .addComponent(jLabel17, javax.swing.GroupLayout.PREFERRED_SIZE, 26, javax.swing.GroupLayout.PREFERRED_SIZE))
        );

        setDefaultCloseOperation(javax.swing.WindowConstants.EXIT_ON_CLOSE);

        jPanel1.setBorder(javax.swing.BorderFactory.createLineBorder(new java.awt.Color(0, 153, 0)));

        jLabel1.setText("Search Product :");

        jTable.setModel(new javax.swing.table.DefaultTableModel(
            new Object [][] {
                {null, null, null, null},
                {null, null, null, null},
                {null, null, null, null},
                {null, null, null, null}
            },
            new String [] {
                "Title 1", "Title 2", "Title 3", "Title 4"
            }
        ));
        jTable.addMouseListener(new java.awt.event.MouseAdapter() {
            public void mouseClicked(java.awt.event.MouseEvent evt) {
                jTableMouseClicked(evt);
            }
        });
        jScrollPane1.setViewportView(jTable);

        javax.swing.GroupLayout jPanel1Layout = new javax.swing.GroupLayout(jPanel1);
        jPanel1.setLayout(jPanel1Layout);
        jPanel1Layout.setHorizontalGroup(
            jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jPanel1Layout.createSequentialGroup()
                .addGroup(jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(jPanel1Layout.createSequentialGroup()
                        .addGap(14, 14, 14)
                        .addComponent(jLabel1, javax.swing.GroupLayout.PREFERRED_SIZE, 94, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(txtSearch, javax.swing.GroupLayout.DEFAULT_SIZE, 284, Short.MAX_VALUE))
                    .addGroup(jPanel1Layout.createSequentialGroup()
                        .addContainerGap()
                        .addComponent(jScrollPane1, javax.swing.GroupLayout.PREFERRED_SIZE, 0, Short.MAX_VALUE))
                    .addComponent(jSeparator2))
                .addContainerGap())
        );
        jPanel1Layout.setVerticalGroup(
            jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jPanel1Layout.createSequentialGroup()
                .addContainerGap()
                .addGroup(jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(jLabel1)
                    .addComponent(txtSearch, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(jSeparator2, javax.swing.GroupLayout.PREFERRED_SIZE, 10, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(jScrollPane1)
                .addContainerGap())
        );

        jPanel2.setBackground(new java.awt.Color(0, 153, 51));

        jLabel4.setBackground(new java.awt.Color(0, 0, 0));
        jLabel4.setFont(new java.awt.Font("Calibri", 1, 14)); // NOI18N
        jLabel4.setForeground(new java.awt.Color(0, 0, 0));
        jLabel4.setHorizontalAlignment(javax.swing.SwingConstants.CENTER);
        jLabel4.setText("PRODUCT CART");

        javax.swing.GroupLayout jPanel2Layout = new javax.swing.GroupLayout(jPanel2);
        jPanel2.setLayout(jPanel2Layout);
        jPanel2Layout.setHorizontalGroup(
            jPanel2Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jPanel2Layout.createSequentialGroup()
                .addGap(25, 25, 25)
                .addComponent(jLabel4, javax.swing.GroupLayout.PREFERRED_SIZE, 367, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addContainerGap(javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
        );
        jPanel2Layout.setVerticalGroup(
            jPanel2Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, jPanel2Layout.createSequentialGroup()
                .addGap(0, 0, Short.MAX_VALUE)
                .addComponent(jLabel4, javax.swing.GroupLayout.PREFERRED_SIZE, 26, javax.swing.GroupLayout.PREFERRED_SIZE))
        );

        jLabel7.setText("Sub Total        :");

        jLabel9.setText("Discount (%)   :");

        jLabel10.setText("Total (US)       :");

        btnCompute.setBackground(new java.awt.Color(204, 0, 102));
        btnCompute.setText("SAVE");
        btnCompute.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                btnComputeActionPerformed(evt);
            }
        });

        jLabel11.setText("Total (KHR)    :");

        jLabel12.setText("Cash Receive :");

        jPanel6.setBackground(new java.awt.Color(0, 153, 51));

        jLabel8.setFont(new java.awt.Font("Calibri", 1, 18)); // NOI18N
        jLabel8.setForeground(new java.awt.Color(255, 255, 255));
        jLabel8.setText("SALE MANAGEMENT");

        lblDate.setForeground(new java.awt.Color(255, 255, 255));
        lblDate.setText("date/time");

        javax.swing.GroupLayout jPanel6Layout = new javax.swing.GroupLayout(jPanel6);
        jPanel6.setLayout(jPanel6Layout);
        jPanel6Layout.setHorizontalGroup(
            jPanel6Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jPanel6Layout.createSequentialGroup()
                .addGap(17, 17, 17)
                .addComponent(jLabel8)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                .addComponent(lblDate, javax.swing.GroupLayout.PREFERRED_SIZE, 212, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addGap(31, 31, 31))
        );
        jPanel6Layout.setVerticalGroup(
            jPanel6Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, jPanel6Layout.createSequentialGroup()
                .addContainerGap(7, Short.MAX_VALUE)
                .addGroup(jPanel6Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(lblDate, javax.swing.GroupLayout.PREFERRED_SIZE, 22, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(jLabel8))
                .addContainerGap())
        );

        lblCashier.setFont(new java.awt.Font("Calibri", 1, 14)); // NOI18N
        lblCashier.setText("chasier");

        jTable1.setModel(new javax.swing.table.DefaultTableModel(
            new Object [][] {
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null}
            },
            new String [] {
                "Title 1", "Title 2", "Title 3", "Title 4", "Titla 5"
            }
        ));
        jTable1.addMouseListener(new java.awt.event.MouseAdapter() {
            public void mouseClicked(java.awt.event.MouseEvent evt) {
                jTable1MouseClicked(evt);
            }
        });
        jScrollPane2.setViewportView(jTable1);

        cbRiel.setText("Riel");

        jLabel15.setText("Cash Back      :");

        cbDollar.setText("Dollar");

        javax.swing.GroupLayout layout = new javax.swing.GroupLayout(getContentPane());
        getContentPane().setLayout(layout);
        layout.setHorizontalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(layout.createSequentialGroup()
                .addGap(23, 23, 23)
                .addComponent(jPanel1, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(layout.createSequentialGroup()
                        .addGap(18, 18, 18)
                        .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.TRAILING, false)
                            .addComponent(jLabel12, javax.swing.GroupLayout.DEFAULT_SIZE, 79, Short.MAX_VALUE)
                            .addComponent(jLabel15, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
                        .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addGroup(layout.createSequentialGroup()
                                .addGap(12, 12, 12)
                                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                                    .addGroup(layout.createSequentialGroup()
                                        .addGap(81, 81, 81)
                                        .addComponent(cbRiel, javax.swing.GroupLayout.PREFERRED_SIZE, 52, javax.swing.GroupLayout.PREFERRED_SIZE))
                                    .addComponent(txtCashReceive, javax.swing.GroupLayout.PREFERRED_SIZE, 343, javax.swing.GroupLayout.PREFERRED_SIZE)))
                            .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, layout.createSequentialGroup()
                                .addGap(6, 6, 6)
                                .addComponent(txtCashBack, javax.swing.GroupLayout.PREFERRED_SIZE, 343, javax.swing.GroupLayout.PREFERRED_SIZE))))
                    .addGroup(layout.createSequentialGroup()
                        .addGap(20, 20, 20)
                        .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addComponent(lblCashier, javax.swing.GroupLayout.PREFERRED_SIZE, 214, javax.swing.GroupLayout.PREFERRED_SIZE)
                            .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING, false)
                                .addGroup(layout.createSequentialGroup()
                                    .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                                        .addComponent(jLabel10, javax.swing.GroupLayout.PREFERRED_SIZE, 79, javax.swing.GroupLayout.PREFERRED_SIZE)
                                        .addComponent(jLabel7))
                                    .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                                    .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                                        .addComponent(txtTotalUs, javax.swing.GroupLayout.PREFERRED_SIZE, 110, javax.swing.GroupLayout.PREFERRED_SIZE)
                                        .addComponent(txtSubtotal, javax.swing.GroupLayout.PREFERRED_SIZE, 110, javax.swing.GroupLayout.PREFERRED_SIZE)
                                        .addComponent(cbDollar, javax.swing.GroupLayout.PREFERRED_SIZE, 68, javax.swing.GroupLayout.PREFERRED_SIZE))
                                    .addGap(24, 24, 24)
                                    .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                                        .addGroup(layout.createSequentialGroup()
                                            .addComponent(jLabel9)
                                            .addGap(18, 18, 18)
                                            .addComponent(txtDiscount, javax.swing.GroupLayout.PREFERRED_SIZE, 110, javax.swing.GroupLayout.PREFERRED_SIZE))
                                        .addGroup(layout.createSequentialGroup()
                                            .addComponent(jLabel11, javax.swing.GroupLayout.PREFERRED_SIZE, 91, javax.swing.GroupLayout.PREFERRED_SIZE)
                                            .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                                            .addComponent(txtTotalKh, javax.swing.GroupLayout.PREFERRED_SIZE, 110, javax.swing.GroupLayout.PREFERRED_SIZE))))
                                .addComponent(jPanel2, javax.swing.GroupLayout.Alignment.TRAILING, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                                .addComponent(jScrollPane2, javax.swing.GroupLayout.PREFERRED_SIZE, 0, Short.MAX_VALUE))))
                    .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, layout.createSequentialGroup()
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(btnCompute)))
                .addContainerGap(30, Short.MAX_VALUE))
            .addGroup(layout.createSequentialGroup()
                .addContainerGap()
                .addComponent(jPanel6, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
        );
        layout.setVerticalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(layout.createSequentialGroup()
                .addContainerGap()
                .addComponent(jPanel6, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addGap(21, 21, 21)
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(layout.createSequentialGroup()
                        .addComponent(lblCashier, javax.swing.GroupLayout.PREFERRED_SIZE, 22, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                        .addComponent(jPanel2, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addGap(18, 18, 18)
                        .addComponent(jScrollPane2, javax.swing.GroupLayout.PREFERRED_SIZE, 200, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addGap(24, 24, 24)
                        .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                            .addComponent(jLabel7)
                            .addComponent(jLabel9)
                            .addComponent(txtDiscount, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                            .addComponent(txtSubtotal, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                        .addGap(18, 18, 18)
                        .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                            .addComponent(txtTotalUs, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                            .addComponent(jLabel10)
                            .addComponent(jLabel11)
                            .addComponent(txtTotalKh, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                        .addGap(18, 18, 18)
                        .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                            .addComponent(cbRiel)
                            .addComponent(cbDollar))
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                            .addComponent(jLabel12)
                            .addComponent(txtCashReceive))
                        .addGap(18, 18, 18)
                        .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                            .addComponent(jLabel15)
                            .addComponent(txtCashBack))
                        .addGap(18, 18, 18)
                        .addComponent(btnCompute)
                        .addGap(4, 4, 4))
                    .addComponent(jPanel1, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
                .addGap(22, 22, 22))
        );

        pack();
    }// </editor-fold>//GEN-END:initComponents

    private void btnComputeActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btnComputeActionPerformed
         try {
            double totalUsd = Double.parseDouble(txtTotalUs.getText().replace("$", ""));
            double cashReceived = Double.parseDouble(txtCashReceive.getText());
            if (cashReceived < totalUsd) {
                JOptionPane.showMessageDialog(this, "Payment not enough!");
                return;
            }

            if (checkStock()) {
                int staffID = getStaffID(loginUsername);
                saveToDB(staffID);
                JOptionPane.showMessageDialog(this, "Sale completed!");
                clearCart();
            }

        } catch (Exception e) {
            JOptionPane.showMessageDialog(this, "Payment not enough!");
        }
    }//GEN-LAST:event_btnComputeActionPerformed

    private void jTableMouseClicked(java.awt.event.MouseEvent evt) {//GEN-FIRST:event_jTableMouseClicked
         int row = jTable.getSelectedRow();
        if (row != -1) {
            String productName = productModel.getValueAt(row, 1).toString();
            double price = (double) productModel.getValueAt(row, 2);
            int currentStock = (int) productModel.getValueAt(row, 3);

            if (currentStock > 0) {
                productModel.setValueAt(currentStock - 1, row, 3);
                addToCart(productName, price);
            }
        }
    }//GEN-LAST:event_jTableMouseClicked
    
    private void jTable1MouseClicked(java.awt.event.MouseEvent evt) {//GEN-FIRST:event_jTable1MouseClicked
        int row = jTable1.getSelectedRow();
        int col = jTable1.getSelectedColumn();

        if (row != -1 && col == 4) {
            String productName = cartModel.getValueAt(row, 0).toString();
            double price = (double) cartModel.getValueAt(row, 1);
            int currentQty = (int) cartModel.getValueAt(row, 2);
            
            returnStock(productName, 1);

            if (currentQty > 1) {
                cartModel.setValueAt(currentQty - 1, row, 2);
                cartModel.setValueAt(price * (currentQty - 1), row, 3);
            } else {
                cartModel.removeRow(row);
            }
            calculate();
        }
    }//GEN-LAST:event_jTable1MouseClicked

    public static void main(String args[]) {
        /* Set the Nimbus look and feel */
        //<editor-fold defaultstate="collapsed" desc=" Look and feel setting code (optional) ">
        /* If Nimbus (introduced in Java SE 6) is not available, stay with the default look and feel.
         * For details see http://download.oracle.com/javase/tutorial/uiswing/lookandfeel/plaf.html 
         */
        try {
            for (javax.swing.UIManager.LookAndFeelInfo info : javax.swing.UIManager.getInstalledLookAndFeels()) {
                if ("Nimbus".equals(info.getName())) {
                    javax.swing.UIManager.setLookAndFeel(info.getClassName());
                    break;
                }
            }
        } catch (ClassNotFoundException ex) {
            java.util.logging.Logger.getLogger(SaleForm.class.getName()).log(java.util.logging.Level.SEVERE, null, ex);
        } catch (InstantiationException ex) {
            java.util.logging.Logger.getLogger(SaleForm.class.getName()).log(java.util.logging.Level.SEVERE, null, ex);
        } catch (IllegalAccessException ex) {
            java.util.logging.Logger.getLogger(SaleForm.class.getName()).log(java.util.logging.Level.SEVERE, null, ex);
        } catch (javax.swing.UnsupportedLookAndFeelException ex) {
            java.util.logging.Logger.getLogger(SaleForm.class.getName()).log(java.util.logging.Level.SEVERE, null, ex);
        }
        //</editor-fold>

        /* Create and display the form */
        java.awt.EventQueue.invokeLater(new Runnable() {
            public void run() {
                new SaleForm().setVisible(true);
            }
        });
    }

    // Variables declaration - do not modify//GEN-BEGIN:variables
    private javax.swing.JButton btnCompute;
    private javax.swing.JCheckBox cbDollar;
    private javax.swing.JCheckBox cbRiel;
    private javax.swing.JLabel jLabel1;
    private javax.swing.JLabel jLabel10;
    private javax.swing.JLabel jLabel11;
    private javax.swing.JLabel jLabel12;
    private javax.swing.JLabel jLabel13;
    private javax.swing.JLabel jLabel14;
    private javax.swing.JLabel jLabel15;
    private javax.swing.JLabel jLabel17;
    private javax.swing.JLabel jLabel4;
    private javax.swing.JLabel jLabel7;
    private javax.swing.JLabel jLabel8;
    private javax.swing.JLabel jLabel9;
    private javax.swing.JPanel jPanel1;
    private javax.swing.JPanel jPanel2;
    private javax.swing.JPanel jPanel5;
    private javax.swing.JPanel jPanel6;
    private javax.swing.JScrollPane jScrollPane1;
    private javax.swing.JScrollPane jScrollPane2;
    private javax.swing.JSeparator jSeparator2;
    private javax.swing.JTable jTable;
    private javax.swing.JTable jTable1;
    private javax.swing.JLabel lblCashier;
    private javax.swing.JLabel lblDate;
    private javax.swing.JTextField txtCashBack;
    private javax.swing.JTextField txtCashReceive;
    private javax.swing.JTextField txtDiscount;
    private javax.swing.JTextField txtSearch;
    private javax.swing.JTextField txtSubtotal;
    private javax.swing.JTextField txtTotalKh;
    private javax.swing.JTextField txtTotalUs;
    // End of variables declaration//GEN-END:variables
}
