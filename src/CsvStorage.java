// File: src/CsvStorage.java
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;

public class CsvStorage {
    private final Path milkFile = Paths.get("milk.csv");
    private final Path extrasFile = Paths.get("extras.csv");
    private final Path paymentsFile = Paths.get("payments.csv");

    public void saveMilk(MilkDetails m) throws IOException {
        writeLine(milkFile, MilkDetails.header(), m.toCsvRow());
    }

    public void saveExtras(ExtrasDetails e) throws IOException {
        writeLine(extrasFile, ExtrasDetails.header(), e.toCsvRow());
    }

    public void savePayment(PaymentDetails p) throws IOException {
        writeLine(paymentsFile, PaymentDetails.header(), p.toCsvRow());
    }

    private void writeLine(Path file, String header, String row) throws IOException {
        Path parent = file.getParent();
        if (parent != null) Files.createDirectories(parent);

        // If file does not exist, write the header first
        if (!Files.exists(file)) {
            Files.write(file, (header + System.lineSeparator()).getBytes(StandardCharsets.UTF_8),
                    StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        }

        // Append the row
        Files.write(file, (row + System.lineSeparator()).getBytes(StandardCharsets.UTF_8),
                StandardOpenOption.CREATE, StandardOpenOption.APPEND);
    }
}
