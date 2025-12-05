// java
// File: src/Main.java

import java.util.Scanner;

public class Main {
    public static void main(String[] args) {
        Scanner sc = new Scanner(System.in);
        CsvStorage storage = new CsvStorage();

        while (true) {
            System.out.println("\nSelect option:");
            System.out.println("1 -> add milk details");
            System.out.println("2 -> add extras details");
            System.out.println("3 -> add payment details");
            System.out.println("0 -> exit");
            System.out.print("> ");
            String choice = sc.nextLine().trim();

            try {
                switch (choice) {
                    case "1": {
                        System.out.print("Customer number: ");
                        int number = Integer.parseInt(sc.nextLine().trim());
                        System.out.print("Customer name: ");
                        String name = sc.nextLine().trim();
                        System.out.print("Shift (Morning/Evening): ");
                        String shift = sc.nextLine().trim();
                        System.out.print("Milk type (Taaza/Thanda/Cow): ");
                        String type = sc.nextLine().trim();
                        System.out.print("Date (YYYY-MM-DD): ");
                        String date = sc.nextLine().trim();
                        System.out.print("Quantity (liters): ");
                        double qty = Double.parseDouble(sc.nextLine().trim());
                        System.out.print("Rate per liter: ");
                        double rate = Double.parseDouble(sc.nextLine().trim());
                        double amount = qty * rate;
                        MilkDetails m = new MilkDetails(date, number, name, shift, type, qty, rate, amount);
                        storage.saveMilk(m);
                        System.out.println("Saved milk details. Amount = " + String.format("%.2f", amount));
                        break;
                    }
                    case "2": {
                        System.out.print("Date (YYYY-MM-DD): ");
                        String date = sc.nextLine().trim();
                        System.out.print("Customer name: ");
                        String name = sc.nextLine().trim();
                        System.out.print("Description: ");
                        String desc = sc.nextLine().trim();
                        System.out.print("Amount: ");
                        double amt = Double.parseDouble(sc.nextLine().trim());
                        ExtrasDetails e = new ExtrasDetails(date, name, desc, amt);
                        storage.saveExtras(e);
                        System.out.println("Saved extras.");
                        break;
                    }
                    case "3": {
                        System.out.print("Date (YYYY-MM-DD): ");
                        String date = sc.nextLine().trim();
                        System.out.print("Payer name: ");
                        String name = sc.nextLine().trim();
                        System.out.print("Amount: ");
                        double amt = Double.parseDouble(sc.nextLine().trim());
                        System.out.print("Mode (cash/upi/card): ");
                        String mode = sc.nextLine().trim();
                        PaymentDetails p = new PaymentDetails(date, name, amt, mode);
                        storage.savePayment(p);
                        System.out.println("Saved payment.");
                        break;
                    }
                    case "0": {
                        System.out.println("Exiting.");
                        sc.close();
                        return;
                    }
                    default: {
                        System.out.println("Invalid option.");
                        break;
                    }
                }
            } catch (NumberFormatException ex) {
                System.out.println("Invalid number. Try again.");
            } catch (Exception ex) {
                System.out.println("Error: " + ex.getMessage());
            }
        }
    }
}
