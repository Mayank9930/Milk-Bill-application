// File: src/MilkDetails.java

import java.time.LocalDate;

public class MilkDetails {
    private final String date; // YYYY-MM-DD
    private final int number;
    private final String name;
    private final String shift;     // "Morning" or "Evening"
    private final String milkType;  // "Taaza", "Thanda", "Cow"
    private final double quantity;
    private final double rate;
    private final double amount;

    public MilkDetails(String date, int number, String name, String shift, String milkType,
                       double quantity, double rate, double amount) {
        this.date = date;
        this.number = number;
        this.name = name.replace(",", " ");
        this.shift = shift;
        this.milkType = milkType;
        this.quantity = quantity;
        this.rate = rate;
        this.amount = amount;
    }

    public static String header() {
        return "date,number,name,shift,milk_type,quantity_liters,rate_per_liter,amount";
    }

    public String toCsvRow() {
        return String.format("%s,%d,%s,%s,%s,%.3f,%.2f,%.2f",
                date, number, name, shift, milkType, quantity, rate, amount);
    }

    public int getDayOfMonth() {
        return LocalDate.parse(date).getDayOfMonth();
    }

    public int getNumber() { return number; }
    public String getName() { return name; }
    public String getShift() { return shift; }
    public String getMilkType() { return milkType; }
    public double getQuantity() { return quantity; }
    public double getRate() { return rate; }
    public double getAmount() { return amount; }
}
