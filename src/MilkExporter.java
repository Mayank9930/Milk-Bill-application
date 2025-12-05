// java
// File: src/MilkExporter.java
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDate;
import java.util.*;

/*
 Reads `milk.csv` (new format from updated MilkDetails), `extras.csv` (must have name), `payments.csv` (payer=name).
 Produces `customer_milk_rows.csv` with three rows per customer+shift (one per milk type).
*/
public class MilkExporter {
    public static void main(String[] args) throws IOException {
        Path milkFile = Paths.get("milk.csv");
        Path extrasFile = Paths.get("extras.csv");
        Path paymentsFile = Paths.get("payments.csv");
        Path out = Paths.get("customer_milk_rows.csv");

        List<String> milkLines = Files.exists(milkFile) ? Files.readAllLines(milkFile) : Collections.emptyList();
        Map<String, double[]> dayMap = new LinkedHashMap<>(); // key -> days[1..31] stored as index 1..31
        Map<String, Double> rateMap = new HashMap<>();
        Map<String, Double> totalMap = new HashMap<>();
        Map<String, Integer> orderMap = new LinkedHashMap<>(); // to preserve ordering

        // parse milk.csv (skip header if present)
        for (String line : milkLines) {
            if (line.trim().isEmpty()) continue;
            if (line.toLowerCase().startsWith("date") && line.contains("milk_type")) continue;
            String[] parts = line.split(",", -1);
            // expected: date,number,name,shift,milk_type,quantity_liters, ...
            if (parts.length < 6) continue;
            String date = parts[0];
            int number = Integer.parseInt(parts[1]);
            String name = parts[2];
            String shift = parts[3];
            String milkType = parts[4];
            double qty = Double.parseDouble(parts[5]);
            double rate = parts.length > 7 ? Double.parseDouble(parts[7]) : 0.0;
            int day = LocalDate.parse(date).getDayOfMonth();

            String key = number + "|" + name + "|" + shift + "|" + milkType;
            dayMap.putIfAbsent(key, new double[32]); // 0 unused
            dayMap.get(key)[day] += qty;
            rateMap.put(key, rate);
            totalMap.put(key, totalMap.getOrDefault(key, 0.0) + qty);
            orderMap.putIfAbsent(number + "|" + name + "|" + shift, orderMap.size());
        }

        // read extras and payments aggregated by name
        Map<String, Double> extrasByName = new HashMap<>();
        if (Files.exists(extrasFile)) {
            for (String line : Files.readAllLines(extrasFile)) {
                if (line.trim().isEmpty()) continue;
                if (line.toLowerCase().startsWith("date") && line.contains("description")) continue;
                String[] p = line.split(",", -1);
                if (p.length < 4) continue;
                String name = p[1];
                double amt = Double.parseDouble(p[3]);
                extrasByName.put(name, extrasByName.getOrDefault(name, 0.0) + amt);
            }
        }

        Map<String, Double> paymentsByName = new HashMap<>();
        if (Files.exists(paymentsFile)) {
            for (String line : Files.readAllLines(paymentsFile)) {
                if (line.trim().isEmpty()) continue;
                if (line.toLowerCase().startsWith("date") && line.contains("payer")) continue;
                String[] p = line.split(",", -1);
                if (p.length < 3) continue;
                String name = p[1];
                double amt = Double.parseDouble(p[2]);
                paymentsByName.put(name, paymentsByName.getOrDefault(name, 0.0) + amt);
            }
        }

        // prepare header
        StringBuilder header = new StringBuilder();
        header.append("Number,Name,Shift,MilkType,Rate");
        for (int d = 1; d <= 31; d++) header.append(",Day").append(d);
        header.append(",TotalMilk,AmountForType,ExtrasTotal,PaymentsTotal,PendingBalance,RowTotal");

        List<String> outLines = new ArrayList<>();
        outLines.add(header.toString());

        // We want grouped ordering by number|name|shift, and three milk types in order Taaza,Thanda,Cow if present
        Map<String, List<String>> grouped = new LinkedHashMap<>();
        for (String key : dayMap.keySet()) {
            // key = number|name|shift|milkType
            String[] parts = key.split("\\|", -1);
            String group = parts[0] + "|" + parts[1] + "|" + parts[2];
            grouped.computeIfAbsent(group, k -> new ArrayList<>()).add(key);
        }

        for (String group : grouped.keySet()) {
            List<String> keys = grouped.get(group);
            // ensure stable order: Taaza, Thanda, Cow
            keys.sort(Comparator.comparing(k -> {
                if (k.endsWith("|Taaza")) return 0;
                if (k.endsWith("|Thanda")) return 1;
                if (k.endsWith("|Cow")) return 2;
                return 3;
            }));

            boolean firstRow = true;
            for (String key : keys) {
                String[] parts = key.split("\\|", -1);
                String number = parts[0];
                String name = parts[1];
                String shift = parts[2];
                String milkType = parts[3];

                double[] days = dayMap.get(key);
                double total = totalMap.getOrDefault(key, 0.0);
                double rate = rateMap.getOrDefault(key, 0.0);
                double amountForType = total * rate;
                double extras = extrasByName.getOrDefault(name, 0.0);
                double payments = paymentsByName.getOrDefault(name, 0.0);
                double pending = extras - payments;
                double rowTotal = amountForType + (firstRow ? extras + pending : 0.0); // extras/pending written only on first row to avoid duplication

                StringBuilder sb = new StringBuilder();
                sb.append(number).append(",").append(name).append(",").append(shift).append(",").append(milkType)
                        .append(",").append(String.format("%.2f", rate));
                for (int d = 1; d <= 31; d++) sb.append(",").append(String.format("%.3f", days[d]));
                sb.append(",").append(String.format("%.3f", total));
                sb.append(",").append(String.format("%.2f", amountForType));
                if (firstRow) {
                    sb.append(",").append(String.format("%.2f", extras));
                    sb.append(",").append(String.format("%.2f", payments));
                    sb.append(",").append(String.format("%.2f", pending));
                    sb.append(",").append(String.format("%.2f", rowTotal));
                } else {
                    sb.append(",,,,,"); // placeholders for ExtrasTotal,PaymentsTotal,PendingBalance,RowTotal
                }
                outLines.add(sb.toString());
                firstRow = false;
            }
        }

        Files.write(out, outLines);
        System.out.println("Exported to " + out.toAbsolutePath());
    }
}
