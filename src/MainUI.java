
// File: `src/MainUI.java`
import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.awt.event.ActionEvent;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.*;
import java.util.List;

public class MainUI {
    private final CsvStorage storage = new CsvStorage();
    private final DefaultTableModel tableModel = new DefaultTableModel();
    private final JTable table = new JTable(tableModel);

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new MainUI().createAndShowGui());
    }

    private void createAndShowGui() {
        JFrame frame = new JFrame("Milk Billing");
        frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        frame.setSize(1000, 650);
        frame.setLocationRelativeTo(null);

        // Top controls
        JPanel top = new JPanel(new FlowLayout(FlowLayout.LEFT));
        JComboBox<String> shiftBox = new JComboBox<>(new String[]{"Morning", "Evening"});
        JButton loadBtn = new JButton("Load Customers");
        JButton addCustomerBtn = new JButton("Add Customer");
        JButton genMonthBtn = new JButton("Generate Month Bills");
        top.add(genMonthBtn);
        JLabel dateLbl = new JLabel("Date (YYYY-MM-DD):");
        JTextField dateField = new JTextField(LocalDate.now().toString(), 10);

        top.add(new JLabel("Shift:"));
        top.add(shiftBox);
        top.add(loadBtn);
        top.add(addCustomerBtn);
        top.add(dateLbl);
        top.add(dateField);

        // Tabs: Milk, Extras, Payments
        JTabbedPane tabs = new JTabbedPane();

        // Milk tab: table layout
        JPanel milkPanel = new JPanel(new BorderLayout());
        setupTableColumns();
        table.setFillsViewportHeight(true);
        JScrollPane scroll = new JScrollPane(table);
        milkPanel.add(scroll, BorderLayout.CENTER);

        JButton saveBtn = new JButton("Save All Quantities");
        milkPanel.add(saveBtn, BorderLayout.SOUTH);

        tabs.addTab("Milk", milkPanel);
        tabs.addTab("Extras", createExtrasPanel(frame));
        tabs.addTab("Payments", createPaymentsPanel(frame));

        // Actions
        loadBtn.addActionListener((ActionEvent e) -> {
            String shift = (String) shiftBox.getSelectedItem();
            loadCustomersForShift(shift);
            frame.revalidate();
        });

        addCustomerBtn.addActionListener((ActionEvent e) -> {
            String shift = (String) shiftBox.getSelectedItem();
            showAddCustomerDialog(frame, shift);
        });

        saveBtn.addActionListener((ActionEvent e) -> {
            String date = dateField.getText().trim();
            if (date.isEmpty()) {
                JOptionPane.showMessageDialog(frame, "Enter date first.", "Error", JOptionPane.ERROR_MESSAGE);
                return;
            }
            int saved = 0;
            try {
                for (int r = 0; r < tableModel.getRowCount(); r++) {
                    int number = tryParseIntSafe(String.valueOf(tableModel.getValueAt(r, 0)), -1);
                    String name = String.valueOf(tableModel.getValueAt(r, 1));
                    String shift = String.valueOf(tableModel.getValueAt(r, 2));
                    // Taaza: rate col 3, qty col 4
                    saved += saveIfQtyPresent(date, number, name, shift,
                            "Taaza", tableModel.getValueAt(r, 3), tableModel.getValueAt(r, 4));
                    // Thanda: rate col 5, qty col 6
                    saved += saveIfQtyPresent(date, number, name, shift,
                            "Thanda", tableModel.getValueAt(r, 5), tableModel.getValueAt(r, 6));
                    // Cow: rate col 7, qty col 8
                    saved += saveIfQtyPresent(date, number, name, shift,
                            "Cow", tableModel.getValueAt(r, 7), tableModel.getValueAt(r, 8));
                }
                JOptionPane.showMessageDialog(frame, "Saved " + saved + " entries.");
            } catch (IOException ioe) {
                JOptionPane.showMessageDialog(frame, "Failed to save: " + ioe.getMessage(), "IO Error", JOptionPane.ERROR_MESSAGE);
            }
        });
        // listener (use existing dateField)
        genMonthBtn.addActionListener((ActionEvent e) -> {
            String dateText = dateField.getText().trim();
            YearMonth ym = null;
            try {
                // Try parse full date first
                if (dateText.matches("\\d{4}-\\d{2}-\\d{2}")) {
                    ym = YearMonth.from(LocalDate.parse(dateText));
                } else if (dateText.matches("\\d{4}-\\d{2}")) {
                    ym = YearMonth.parse(dateText);
                } else {
                    // ask user for YYYY-MM
                    String in = JOptionPane.showInputDialog(null, "Enter month (YYYY-MM):", "");
                    if (in == null || in.trim().isEmpty()) return;
                    ym = YearMonth.parse(in.trim());
                }
                MonthlyBillingGenerator.generateMonthBills(ym);
                JOptionPane.showMessageDialog(null, "Generated bills for " + ym.getMonth() + " " + ym.getYear());
            } catch (Exception ex) {
                JOptionPane.showMessageDialog(null, "Failed to generate bills: " + ex.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
            }
        });

        frame.getContentPane().add(top, BorderLayout.NORTH);
        frame.getContentPane().add(tabs, BorderLayout.CENTER);
        frame.setVisible(true);
    }

    private void setupTableColumns() {
        tableModel.setRowCount(0);
        tableModel.setColumnIdentifiers(new Object[]{
                "Number", "Name", "Shift",
                "Taaza Rate", "Taaza Qty",
                "Thanda Rate", "Thanda Qty",
                "Cow Rate", "Cow Qty"
        });
        // Make quantity columns editable; rate and identification read-only by default table model behavior:
        table.setDefaultEditor(Object.class, new DefaultCellEditor(new JTextField())); // allow editing where desired
    }

    private int saveIfQtyPresent(String date, int number, String name, String shift,
                                 String milkType, Object rateObj, Object qtyObj) throws IOException {
        double rate = tryParseDoubleSafe(String.valueOf(rateObj), 0.0);
        String qtyStr = qtyObj == null ? "" : String.valueOf(qtyObj).trim();
        if (qtyStr.isEmpty()) return 0; // not mandatory
        double qty = tryParseDoubleSafe(qtyStr, 0.0);
        if (qty <= 0.0) return 0;
        double amount = qty * rate;
        MilkDetails m = new MilkDetails(date, number, name, shift, milkType, qty, rate, amount);
        storage.saveMilk(m);
        return 1;
    }

    private JPanel createExtrasPanel(Component parent) {
        JPanel p = new JPanel(new GridBagLayout());
        GridBagConstraints c = new GridBagConstraints();
        c.insets = new Insets(6,6,6,6);
        c.gridx = 0; c.gridy = 0; c.anchor = GridBagConstraints.EAST;
        p.add(new JLabel("Date (YYYY-MM-DD):"), c);
        c.gridx = 1; c.anchor = GridBagConstraints.WEST;
        JTextField dateField = new JTextField(LocalDate.now().toString(), 12);
        p.add(dateField, c);

        c.gridx = 0; c.gridy++;
        c.anchor = GridBagConstraints.EAST;
        p.add(new JLabel("Customer name:"), c);
        c.gridx = 1; c.anchor = GridBagConstraints.WEST;
        JTextField nameField = new JTextField(20);
        p.add(nameField, c);

        c.gridx = 0; c.gridy++;
        c.anchor = GridBagConstraints.EAST;
        p.add(new JLabel("Description:"), c);
        c.gridx = 1; c.anchor = GridBagConstraints.WEST;
        JTextField descField = new JTextField(20);
        p.add(descField, c);

        c.gridx = 0; c.gridy++;
        c.anchor = GridBagConstraints.EAST;
        p.add(new JLabel("Amount:"), c);
        c.gridx = 1; c.anchor = GridBagConstraints.WEST;
        JTextField amtField = new JTextField(10);
        p.add(amtField, c);

        c.gridx = 0; c.gridy++;
        c.gridwidth = 2;
        c.anchor = GridBagConstraints.CENTER;
        JButton saveBtn = new JButton("Save Extras");
        p.add(saveBtn, c);

        saveBtn.addActionListener((ActionEvent e) -> {
            try {
                String date = dateField.getText().trim();
                String name = nameField.getText().trim();
                String desc = descField.getText().trim();
                double amt = tryParseDoubleSafe(amtField.getText().trim(), Double.NaN);
                if (date.isEmpty() || name.isEmpty() || Double.isNaN(amt)) {
                    JOptionPane.showMessageDialog(parent, "Fill date, name and numeric amount.", "Error", JOptionPane.ERROR_MESSAGE);
                    return;
                }
                ExtrasDetails ex = new ExtrasDetails(date, name, desc, amt);
                storage.saveExtras(ex);
                JOptionPane.showMessageDialog(parent, "Saved extras.");
            } catch (IOException ioe) {
                JOptionPane.showMessageDialog(parent, "Failed to save extras: " + ioe.getMessage(), "IO Error", JOptionPane.ERROR_MESSAGE);
            }
        });

        return p;
    }

    private JPanel createPaymentsPanel(Component parent) {
        JPanel p = new JPanel(new GridBagLayout());
        GridBagConstraints c = new GridBagConstraints();
        c.insets = new Insets(6,6,6,6);
        c.gridx = 0; c.gridy = 0; c.anchor = GridBagConstraints.EAST;
        p.add(new JLabel("Date (YYYY-MM-DD):"), c);
        c.gridx = 1; c.anchor = GridBagConstraints.WEST;
        JTextField dateField = new JTextField(LocalDate.now().toString(), 12);
        p.add(dateField, c);

        c.gridx = 0; c.gridy++;
        c.anchor = GridBagConstraints.EAST;
        p.add(new JLabel("Payer name:"), c);
        c.gridx = 1; c.anchor = GridBagConstraints.WEST;
        JTextField nameField = new JTextField(20);
        p.add(nameField, c);

        c.gridx = 0; c.gridy++;
        c.anchor = GridBagConstraints.EAST;
        p.add(new JLabel("Amount:"), c);
        c.gridx = 1; c.anchor = GridBagConstraints.WEST;
        JTextField amtField = new JTextField(10);
        p.add(amtField, c);

        c.gridx = 0; c.gridy++;
        c.anchor = GridBagConstraints.EAST;
        p.add(new JLabel("Mode (cash/upi/card):"), c);
        c.gridx = 1; c.anchor = GridBagConstraints.WEST;
        JTextField modeField = new JTextField(10);
        p.add(modeField, c);

        c.gridx = 0; c.gridy++;
        c.gridwidth = 2;
        c.anchor = GridBagConstraints.CENTER;
        JButton saveBtn = new JButton("Save Payment");
        p.add(saveBtn, c);

        saveBtn.addActionListener((ActionEvent e) -> {
            try {
                String date = dateField.getText().trim();
                String name = nameField.getText().trim();
                double amt = tryParseDoubleSafe(amtField.getText().trim(), Double.NaN);
                String mode = modeField.getText().trim();
                if (date.isEmpty() || name.isEmpty() || Double.isNaN(amt) || mode.isEmpty()) {
                    JOptionPane.showMessageDialog(parent, "Fill all payment fields.", "Error", JOptionPane.ERROR_MESSAGE);
                    return;
                }
                PaymentDetails pdet = new PaymentDetails(date, name, amt, mode);
                storage.savePayment(pdet);
                JOptionPane.showMessageDialog(parent, "Saved payment.");
            } catch (IOException ioe) {
                JOptionPane.showMessageDialog(parent, "Failed to save payment: " + ioe.getMessage(), "IO Error", JOptionPane.ERROR_MESSAGE);
            }
        });

        return p;
    }

    private void showAddCustomerDialog(Component parent, String shift) {
        JPanel panel = new JPanel(new GridBagLayout());
        GridBagConstraints c = new GridBagConstraints();
        c.insets = new Insets(6,6,6,6);
        c.gridx = 0; c.gridy = 0; c.anchor = GridBagConstraints.EAST;
        panel.add(new JLabel("Name:"), c);
        c.gridx = 1; c.anchor = GridBagConstraints.WEST;
        JTextField nameField = new JTextField(20);
        panel.add(nameField, c);

        c.gridx = 0; c.gridy++;
        c.anchor = GridBagConstraints.EAST; panel.add(new JLabel("Shift:"), c);
        c.gridx = 1; c.anchor = GridBagConstraints.WEST;
        JComboBox<String> shiftBox = new JComboBox<>(new String[]{"Morning", "Evening"});
        shiftBox.setSelectedItem(shift);
        panel.add(shiftBox, c);

        c.gridx = 0; c.gridy++; c.anchor = GridBagConstraints.EAST;
        panel.add(new JLabel("Rate Taaza:"), c);
        c.gridx = 1; c.anchor = GridBagConstraints.WEST;
        JTextField rateTaaza = new JTextField(8);
        panel.add(rateTaaza, c);

        c.gridx = 0; c.gridy++; c.anchor = GridBagConstraints.EAST;
        panel.add(new JLabel("Rate Thanda:"), c);
        c.gridx = 1; c.anchor = GridBagConstraints.WEST;
        JTextField rateThanda = new JTextField(8);
        panel.add(rateThanda, c);

        c.gridx = 0; c.gridy++; c.anchor = GridBagConstraints.EAST;
        panel.add(new JLabel("Rate Cow:"), c);
        c.gridx = 1; c.anchor = GridBagConstraints.WEST;
        JTextField rateCow = new JTextField(8);
        panel.add(rateCow, c);

        int result = JOptionPane.showConfirmDialog(parent, panel, "Add Customer", JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        if (result != JOptionPane.OK_OPTION) return;

        String name = nameField.getText().trim();
        if (name.isEmpty()) {
            JOptionPane.showMessageDialog(parent, "Name is required.", "Error", JOptionPane.ERROR_MESSAGE);
            return;
        }
        String selShift = (String) shiftBox.getSelectedItem();
        double rTa = parseDoubleOrShow(parent, rateTaaza.getText().trim(), "Rate Taaza");
        if (Double.isNaN(rTa)) return;
        double rTh = parseDoubleOrShow(parent, rateThanda.getText().trim(), "Rate Thanda");
        if (Double.isNaN(rTh)) return;
        double rCow = parseDoubleOrShow(parent, rateCow.getText().trim(), "Rate Cow");
        if (Double.isNaN(rCow)) return;

        int nextNumber = getNextCustomerNumber();
        if (nextNumber <= 0) nextNumber = 1;
        String date = LocalDate.now().toString();

        try {
            MilkDetails t = new MilkDetails(date, nextNumber, name, selShift, "Taaza", 0.0, rTa, 0.0);
            MilkDetails th = new MilkDetails(date, nextNumber, name, selShift, "Thanda", 0.0, rTh, 0.0);
            MilkDetails c1 = new MilkDetails(date, nextNumber, name, selShift, "Cow", 0.0, rCow, 0.0);
            storage.saveMilk(t);
            storage.saveMilk(th);
            storage.saveMilk(c1);
            JOptionPane.showMessageDialog(parent, "Customer added with number: " + nextNumber);
            loadCustomersForShift(selShift);
        } catch (IOException ioe) {
            JOptionPane.showMessageDialog(parent, "Failed to save customer: " + ioe.getMessage(), "IO Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private double parseDoubleOrShow(Component parent, String text, String fieldName) {
        if (text.isEmpty()) {
            JOptionPane.showMessageDialog(parent, fieldName + " is required.", "Error", JOptionPane.ERROR_MESSAGE);
            return Double.NaN;
        }
        try { return Double.parseDouble(text); }
        catch (NumberFormatException e) {
            JOptionPane.showMessageDialog(parent, fieldName + " must be a number.", "Error", JOptionPane.ERROR_MESSAGE);
            return Double.NaN;
        }
    }

    private int getNextCustomerNumber() {
        Path milkFile = Paths.get("milk.csv");
        if (!Files.exists(milkFile)) return 1;
        int max = 0;
        try {
            List<String> lines = Files.readAllLines(milkFile);
            for (String line : lines) {
                if (line.trim().isEmpty()) continue;
                String low = line.toLowerCase();
                if (low.startsWith("date") && low.contains("milk_type")) continue;
                String[] p = line.split(",", -1);
                if (p.length < 2) continue;
                String numStr = safe(p, 1);
                try {
                    int n = Integer.parseInt(numStr);
                    if (n > max) max = n;
                } catch (NumberFormatException ignore) {}
            }
        } catch (Exception e) {
            return max + 1;
        }
        return max + 1;
    }

    private void loadCustomersForShift(String shift) {
        // map key = number|name -> row data with rates
        Map<String, RowData> map = new LinkedHashMap<>();
        Path milkFile = Paths.get("milk.csv");
        if (!Files.exists(milkFile)) {
            tableModel.setRowCount(0);
            return;
        }
        try {
            List<String> lines = Files.readAllLines(milkFile);
            for (String line : lines) {
                if (line.trim().isEmpty()) continue;
                String low = line.toLowerCase();
                if (low.startsWith("date") && low.contains("milk_type")) continue;
                String[] p = line.split(",", -1);
                if (p.length < 6) continue;
                String fileShift = safe(p, 3);
                String milkType = safe(p, 4);
                String numStr = safe(p, 1);
                String name = safe(p, 2);
                double rate = tryParseDoubleSafe(safe(p, 6), tryParseDoubleSafe(safe(p, 7), 0.0));
                int number = tryParseIntSafe(numStr, -1);
                if (number < 0) continue;
                if (!fileShift.equalsIgnoreCase(shift)) continue;
                String key = number + "|" + name;
                RowData rd = map.get(key);
                if (rd == null) {
                    rd = new RowData(number, name, fileShift);
                    map.put(key, rd);
                }
                // prefer first non-zero rate encountered for that type
                if ("Taaza".equalsIgnoreCase(milkType) && rd.taazaRate == 0.0) rd.taazaRate = rate;
                if ("Thanda".equalsIgnoreCase(milkType) && rd.thandaRate == 0.0) rd.thandaRate = rate;
                if ("Cow".equalsIgnoreCase(milkType) && rd.cowRate == 0.0) rd.cowRate = rate;
            }
        } catch (Exception ex) {
            tableModel.setRowCount(0);
            return;
        }

        tableModel.setRowCount(0);
        for (RowData rd : map.values()) {
            tableModel.addRow(new Object[]{
                    rd.number, rd.name, rd.shift,
                    String.format("%.2f", rd.taazaRate), "", // qty empty
                    String.format("%.2f", rd.thandaRate), "",
                    String.format("%.2f", rd.cowRate), ""
            });
        }
    }

    private static String safe(String[] arr, int idx) {
        if (idx < 0 || idx >= arr.length) return "";
        return arr[idx].trim();
    }

    private static double tryParseDoubleSafe(String s, double fallback) {
        try { return Double.parseDouble(s); } catch (Exception e) { return fallback; }
    }

    private static int tryParseIntSafe(String s, int fallback) {
        try { return Integer.parseInt(s); } catch (Exception e) { return fallback; }
    }

    private static class RowData {
        final int number;
        final String name;
        final String shift;
        double taazaRate = 0.0;
        double thandaRate = 0.0;
        double cowRate = 0.0;
        RowData(int n, String name, String shift) { this.number = n; this.name = name; this.shift = shift; }
    }
}
