// java
public class PaymentDetails {
    private final String date;
    private final String payer;
    private final double amount;
    private final String mode;

    public PaymentDetails(String date, String payer, double amount, String mode) {
        this.date = date;
        this.payer = payer.replace(",", " ");
        this.amount = amount;
        this.mode = mode;
    }

    public static String header() {
        return "date,payer,amount,mode";
    }

    public String toCsvRow() {
        return String.format("%s,%s,%.2f,%s", date, payer, amount, mode);
    }
}
