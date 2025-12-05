// java
// File: src/ExtrasDetails.java
public class ExtrasDetails {
    private final String date;
    private final String name;
    private final String description;
    private final double amount;

    public ExtrasDetails(String date, String name, String description, double amount) {
        this.date = date;
        this.name = name.replace(",", " ");
        this.description = description.replace(",", " ");
        this.amount = amount;
    }

    public static String header() {
        return "date,name,description,amount";
    }

    public String toCsvRow() {
        return String.format("%s,%s,%s,%.2f", date, name, description, amount);
    }

    public String getName() { return name; }
    public double getAmount() { return amount; }
}
