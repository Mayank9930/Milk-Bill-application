// java

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.PDPageContentStream;

import java.io.IOException;
import java.nio.file.*;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;

/**
 * Aggregates milk/extras/payments for a YearMonth and generates a simple PDF per customer.
 * Writes files under: MonthLabel/bills/CustomerName.pdf  (MonthLabel example: December-2025)
 *
 * Assumes CSV formats:
 * - milk.csv header: date,number,name,shift,milk_type,quantity_liters,rate_per_liter,amount
 * - extras.csv header: date,name,description,amount
 * - payments.csv header: date,payer,amount,mode
 */
public class MonthlyBillingGenerator {

    private static final DateTimeFormatter YEAR_MONTH_LABEL = DateTimeFormatter.ofPattern("MMMM-yyyy");

    public static void generateMonthBills(YearMonth ym) throws IOException {
        Path milkFile = Paths.get("milk.csv");
        Path extrasFile = Paths.get("extras.csv");
        Path paymentsFile = Paths.get("payments.csv");

        int daysInMonth = ym.lengthOfMonth();

        // Key: number|name|shift
        Map<String, CustomerData> customers = new LinkedHashMap<>();

        // Read milk.csv
        if (Files.exists(milkFile)) {
            List<String> lines = Files.readAllLines(milkFile);
            for (String line : lines) {
                if (line == null || line.trim().isEmpty()) continue;
                String low = line.toLowerCase();
                if (low.startsWith("date") && low.contains("milk_type")) continue;
                String[] p = line.split(",", -1);
                if (p.length < 8) continue;
                String dateStr = p[0].trim();
                LocalDate dt;
                try { dt = LocalDate.parse(dateStr); } catch (Exception ex) { continue; }
                YearMonth rowYm = YearMonth.from(dt);
                if (!rowYm.equals(ym)) continue;

                int number = tryParseIntSafe(p[1].trim(), -1);
                String name = p[2].trim();
                String shift = p[3].trim();
                String milkType = p[4].trim();
                double qty = tryParseDoubleSafe(p[5].trim(), 0.0);
                double rate = tryParseDoubleSafe(p[6].trim(), 0.0);
                double amount = tryParseDoubleSafe(p[7].trim(), qty * rate);

                String key = number + "|" + name + "|" + shift;
                CustomerData cd = customers.computeIfAbsent(key, k -> new CustomerData(number, name, shift, daysInMonth));
                cd.addEntry(dt.getDayOfMonth(), milkType, qty, rate, amount);
            }
        }

        // Read extras aggregated by customer name for month
        Map<String, Double> extrasByName = new HashMap<>();
        if (Files.exists(extrasFile)) {
            List<String> lines = Files.readAllLines(extrasFile);
            for (String line : lines) {
                if (line == null || line.trim().isEmpty()) continue;
                String low = line.toLowerCase();
                if (low.startsWith("date") && low.contains("description")) continue;
                String[] p = line.split(",", -1);
                if (p.length < 4) continue;
                LocalDate d;
                try { d = LocalDate.parse(p[0].trim()); } catch (Exception ex) { continue; }
                if (!YearMonth.from(d).equals(ym)) continue;
                String name = p[1].trim();
                double amt = tryParseDoubleSafe(p[3].trim(), 0.0);
                extrasByName.merge(name, amt, Double::sum);
            }
        }

        // Read payments aggregated by payer name for month
        Map<String, Double> paymentsByName = new HashMap<>();
        if (Files.exists(paymentsFile)) {
            List<String> lines = Files.readAllLines(paymentsFile);
            for (String line : lines) {
                if (line == null || line.trim().isEmpty()) continue;
                String low = line.toLowerCase();
                if (low.startsWith("date") && low.contains("payer")) continue;
                String[] p = line.split(",", -1);
                if (p.length < 3) continue;
                LocalDate d;
                try { d = LocalDate.parse(p[0].trim()); } catch (Exception ex) { continue; }
                if (!YearMonth.from(d).equals(ym)) continue;
                String name = p[1].trim();
                double amt = tryParseDoubleSafe(p[2].trim(), 0.0);
                paymentsByName.merge(name, amt, Double::sum);
            }
        }

        // Prepare output directories
        String monthLabel = YEAR_MONTH_LABEL.format(ym.atDay(1));
        Path outDir = Paths.get(monthLabel, "bills");
        Files.createDirectories(outDir);

        // Generate PDF per customer
        for (CustomerData cd : customers.values()) {
            double extras = extrasByName.getOrDefault(cd.name, 0.0);
            double payments = paymentsByName.getOrDefault(cd.name, 0.0);
            Path outFile = outDir.resolve(sanitizeFilename(cd.name) + ".pdf");
            writePdfForCustomer(outFile, ym, cd, extras, payments);
        }
    }

    private static void writePdfForCustomer(Path outFile, YearMonth ym, CustomerData cd, double extras, double payments) throws IOException {
        try (PDDocument doc = new PDDocument()) {
            PDPage page = new PDPage(PDRectangle.LETTER);
            doc.addPage(page);
            PDPageContentStream cs = new PDPageContentStream(doc, page);
            cs.setFont(PDType1Font.HELVETICA_BOLD, 14);
            float margin = 50;
            float y = page.getMediaBox().getHeight() - margin;
            float leading = 14f;

            cs.beginText();
            cs.newLineAtOffset(margin, y);
            cs.showText("Monthly Bill: " + ym.getMonth() + " " + ym.getYear());
            cs.newLineAtOffset(0, -leading);
            cs.showText("Customer: " + cd.number + " - " + cd.name + "    Shift: " + cd.shift);
            cs.newLineAtOffset(0, -leading);
            cs.showText(" ");
            cs.newLineAtOffset(0, -leading);

            cs.setFont(PDType1Font.COURIER, 10);

            // Header row
            String header = String.format("%-8s %-10s %-8s %-8s", "Day", "MilkType", "Qty", "Amount");
            cs.showText(header);
            cs.newLineAtOffset(0, -leading);

            // For each day, list entries
            for (int day = 1; day <= cd.days; day++) {
                boolean any = false;
                for (String type : cd.getMilkTypes()) {
                    double qty = cd.getQty(type, day);
                    double rate = cd.getRate(type);
                    double amt = qty * rate;
                    if (qty > 0.0) {
                        any = true;
                        String line = String.format("%-8d %-10s %8.3f %8.2f", day, type, qty, amt);
                        cs.showText(line);
                        cs.newLineAtOffset(0, -leading);
                        y -= leading;
                        if (y < margin + 80) { // new page
                            cs.endText();
                            cs.close();
                            PDPage newPage = new PDPage(PDRectangle.LETTER);
                            doc.addPage(newPage);
                            cs = new PDPageContentStream(doc, newPage);
                            cs.setFont(PDType1Font.COURIER, 10);
                            y = newPage.getMediaBox().getHeight() - margin;
                            cs.beginText();
                            cs.newLineAtOffset(margin, y);
                        }
                    }
                }
                // optionally add empty days not present (skipped to keep compact)
            }

            // Totals per milk type
            cs.newLineAtOffset(0, -leading);
            cs.showText(" ");
            cs.newLineAtOffset(0, -leading);
            cs.showText("Totals per milk type:");
            cs.newLineAtOffset(0, -leading);
            for (String type : cd.getMilkTypes()) {
                double totalQty = cd.totalQtyForType(type);
                double rate = cd.getRate(type);
                double totalAmt = totalQty * rate;
                String line = String.format("%-10s Qty: %8.3f   Rate: %6.2f   Amt: %8.2f", type, totalQty, rate, totalAmt);
                cs.showText(line);
                cs.newLineAtOffset(0, -leading);
            }

            double totalMilkAmount = cd.totalAmount();
            double pending = totalMilkAmount + extras - payments;

            cs.newLineAtOffset(0, -leading);
            cs.showText(String.format("Extras: %.2f   Payments: %.2f   PendingBalance: %.2f", extras, payments, pending));
            cs.endText();
            cs.close();

            Files.createDirectories(outFile.getParent());
            doc.save(outFile.toFile());
        }
    }

    // helpers and simple data holder
    private static class CustomerData {
        final int number;
        final String name;
        final String shift;
        final int days;
        final Map<String, double[]> qtyByType = new LinkedHashMap<>();
        final Map<String, Double> rateByType = new HashMap<>();

        CustomerData(int number, String name, String shift, int days) {
            this.number = number;
            this.name = name;
            this.shift = shift;
            this.days = days;
        }

        void addEntry(int day, String type, double qty, double rate, double amount) {
            if (!qtyByType.containsKey(type)) {
                qtyByType.put(type, new double[days + 1]); // index 1..days
            }
            qtyByType.get(type)[day] += qty;
            if (rateByType.getOrDefault(type, 0.0) == 0.0 && rate > 0.0) rateByType.put(type, rate);
        }

        Set<String> getMilkTypes() {
            return qtyByType.keySet();
        }

        double getQty(String type, int day) {
            double[] arr = qtyByType.get(type);
            if (arr == null || day < 1 || day >= arr.length) return 0.0;
            return arr[day];
        }

        double getRate(String type) {
            return rateByType.getOrDefault(type, 0.0);
        }

        double totalQtyForType(String type) {
            double[] arr = qtyByType.get(type);
            if (arr == null) return 0.0;
            double s = 0.0;
            for (int i = 1; i < arr.length; i++) s += arr[i];
            return s;
        }

        double totalAmount() {
            double s = 0.0;
            for (String t : getMilkTypes()) {
                s += totalQtyForType(t) * getRate(t);
            }
            return s;
        }
    }

    private static String sanitizeFilename(String s) {
        return s.replaceAll("[^a-zA-Z0-9._-]", "_");
    }

    private static int tryParseIntSafe(String s, int fallback) {
        try { return Integer.parseInt(s); } catch (Exception e) { return fallback; }
    }

    private static double tryParseDoubleSafe(String s, double fallback) {
        try { return Double.parseDouble(s); } catch (Exception e) { return fallback; }
    }
}
