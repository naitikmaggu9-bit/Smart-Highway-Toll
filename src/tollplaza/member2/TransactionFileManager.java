package tollplaza.member2;

import tollplaza.member1.Vehicle;

import java.io.*;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.*;
import java.util.function.Predicate;
import java.util.regex.Pattern;


public class TransactionFileManager {

    public static final String CSV_HEADER =
            "transaction_id,wallet_id,vehicle_plate,category,amount,type,status,timestamp,remarks";
    private static final DateTimeFormatter FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final Pattern WALLET_ID_PATTERN = Pattern.compile("^W-[0-9]{3,6}$");
    private static final Set<String> VALID_CATEGORIES = Set.of("CAR", "BIKE", "TRUCK", "EV_CAR", "GENERAL");
    private static final Set<String> VALID_TYPES = Set.of(Transaction.TYPE_TOLL, Transaction.TYPE_RECHARGE);
    private static final Set<String> VALID_STATUSES = Set.of(Transaction.STATUS_SUCCESS, Transaction.STATUS_FAILED);
    private final String filePath;

    public TransactionFileManager(String filePath) {
        this.filePath = filePath;
    }

    public synchronized void appendTransaction(Transaction txn) {
        if (txn == null) return;
        File file = new File(filePath);
        if (file.getParentFile() != null) {
            file.getParentFile().mkdirs();
        }

        boolean fileExists = file.exists() && file.length() > 0;
        try (PrintWriter writer = new PrintWriter(new BufferedWriter(new FileWriter(file, true)))) {
            if (!fileExists) {
                writer.println("# TRANSACTIONS AUDIT LOG");
                writer.println("# Format: TXN_ID|WALLET_ID|PLATE|CATEGORY|AMOUNT|TYPE|STATUS|TIMESTAMP|REMARKS");
            }
            writer.printf("%s|%s|%s|%s|%.2f|%s|%s|%s|%s%n",
                    txn.getTransactionId(),
                    txn.getWalletId(),
                    txn.getVehiclePlate(),
                    txn.getVehicleCategory(),
                    txn.getAmount(),
                    txn.getType(),
                    txn.getStatus(),
                    txn.getFormattedTimestamp(),
                    txn.getRemarks());
        } catch (IOException e) {
            System.err.println("Error appending transaction to file: " + e.getMessage());
        }
    }

    public synchronized List<Transaction> loadTransactions() {
        List<Transaction> list = new ArrayList<>();
        File file = new File(filePath);
        if (!file.exists()) {
            return list;
        }

        try (BufferedReader reader = new BufferedReader(new FileReader(file))) {
            String line;
            while ((line = reader.readLine()) != null) {
                line = line.trim();
                if (line.isEmpty() || line.startsWith("#")) continue;

                String[] p = line.split("\\|");
                if (p.length < 8) continue;

                try {
                    String txnId = p[0].trim();
                    String walletId = p[1].trim();
                    String plate = p[2].trim().toUpperCase();
                    String category = p[3].trim().toUpperCase();
                    double amount = Double.parseDouble(p[4].trim());
                    String type = p[5].trim();
                    String status = p[6].trim();
                    LocalDateTime timestamp = LocalDateTime.parse(p[7].trim(), FORMATTER);
                    String remarks = (p.length > 8) ? p[8].trim() : "";

                    list.add(new Transaction(txnId, walletId, plate, category, amount, type, status, timestamp, remarks));
                } catch (NumberFormatException | DateTimeParseException ex) {
                    System.err.println("Warning: Skipping malformed transaction line: " + line + " (" + ex.getMessage() + ")");
                }
            }
        } catch (IOException e) {
            System.err.println("Error reading transactions from file: " + e.getMessage());
        }
        return list;
    }

    /** Exports filtered transactions to CSV using PrintWriter/BufferedWriter/FileWriter. */
    public synchronized int exportToCsv(List<Transaction> txns, Predicate<? super Transaction> filter,
                                        String outputCsvPath) throws IOException {
        if (outputCsvPath == null || outputCsvPath.trim().isEmpty()) {
            throw new IllegalArgumentException("Output CSV path cannot be empty.");
        }
        File outFile = new File(outputCsvPath);
        if (outFile.getParentFile() != null) outFile.getParentFile().mkdirs();

        int exported = 0;
        try (PrintWriter pw = new PrintWriter(new BufferedWriter(new FileWriter(outFile, false)))) {
            pw.println(CSV_HEADER);
            if (txns != null) {
                for (Transaction t : txns) {
                    if (t == null || (filter != null && !filter.test(t))) continue;
                    pw.printf("%s,%s,%s,%s,%.2f,%s,%s,%s,%s%n",
                            escapeCsv(t.getTransactionId()), escapeCsv(t.getWalletId()),
                            escapeCsv(t.getVehiclePlate()), escapeCsv(t.getVehicleCategory()),
                            t.getAmount(), escapeCsv(t.getType()), escapeCsv(t.getStatus()),
                            escapeCsv(t.getFormattedTimestamp()), escapeCsv(t.getRemarks()));
                    exported++;
                }
            }
        }
        return exported;
    }

    /**
     * Imports & validates CSV rows into Collections (List, LinkedHashSet, TreeMap)
     * demonstrating try-catch-finally, multiple catch blocks, and checked CsvImportException propagation.
     */
    public synchronized CsvBatchReport importFromCsv(String inputCsvPath) throws CsvImportException {
        File file = validateCsvFile(inputCsvPath);
        List<Transaction> valid = new ArrayList<>();
        Set<String> seenIds = new LinkedHashSet<>();
        Map<LocalDate, List<Transaction>> byDate = new TreeMap<>();
        List<CsvRowIssue> invalid = new ArrayList<>();

        BufferedReader reader = null;
        int totalRows = 0;
        try {
            reader = new BufferedReader(new FileReader(file));
            String header = reader.readLine();
            if (header == null || header.trim().isEmpty()) {
                throw new CsvImportException("CSV file is empty or missing header row.", file.getName(), 1, "");
            }
            if (!header.trim().toLowerCase().startsWith("transaction_id,")) {
                throw new CsvImportException("Invalid CSV header. Expected: " + CSV_HEADER, file.getName(), 1, header);
            }
            String line;
            for (int lineNo = 2; (line = reader.readLine()) != null; lineNo++) {
                if (line.trim().isEmpty()) continue;
                totalRows++;
                try {
                    Transaction txn = parseCsvRow(line, lineNo);
                    if (!seenIds.add(txn.getTransactionId())) {
                        invalid.add(new CsvRowIssue(lineNo, line, "Duplicate transaction_id within CSV: " + txn.getTransactionId()));
                        continue;
                    }
                    valid.add(txn);
                    byDate.computeIfAbsent(txn.getTimestamp().toLocalDate(), d -> new ArrayList<>()).add(txn);
                } catch (IllegalArgumentException ex) {
                    invalid.add(new CsvRowIssue(lineNo, line, ex.getMessage()));
                }
            }
        } catch (FileNotFoundException e) {
            throw new CsvImportException("CSV file not found: " + inputCsvPath, file.getName(), -1, "", e);
        } catch (IOException e) {
            throw new CsvImportException("I/O failure reading CSV file: " + e.getMessage(), file.getName(), -1, "", e);
        } finally {
            if (reader != null) {
                try { reader.close(); } catch (IOException ignored) {}
            }
        }
        return new CsvBatchReport(totalRows, valid, invalid, byDate);
    }

    public synchronized int mergeValidCsvTransactions(CsvBatchReport report, WalletManager walletManager) {
        return mergeValidCsvTransactionsWithSummary(report, walletManager).mergedIntoSystemCount();
    }

    public synchronized CsvMergeSummary importAndMergeFromCsv(String inputCsvPath, WalletManager walletManager)
            throws CsvImportException {
        CsvBatchReport report = importFromCsv(inputCsvPath);
        return mergeValidCsvTransactionsWithSummary(report, walletManager);
    }

    private CsvMergeSummary mergeValidCsvTransactionsWithSummary(CsvBatchReport report, WalletManager walletManager) {
        if (report == null || walletManager == null) {
            return new CsvMergeSummary(report, 0, 0);
        }
        Set<String> existingIds = new HashSet<>();
        walletManager.getAllTransactions().forEach(t -> existingIds.add(t.getTransactionId()));
        int merged = 0;
        int skipped = 0;
        for (Transaction txn : report.validTransactions()) {
            if (existingIds.add(txn.getTransactionId())) {
                walletManager.recordTransaction(txn);
                appendTransaction(txn);
                merged++;
            } else {
                skipped++;
            }
        }
        return new CsvMergeSummary(report, merged, skipped);
    }

    /** Writes transactions using byte-oriented DataOutputStream/FileOutputStream. */
    public synchronized int writeBinarySnapshot(List<Transaction> txns, String binaryPath) throws IOException {
        File out = new File(binaryPath);
        if (out.getParentFile() != null) out.getParentFile().mkdirs();
        List<Transaction> safe = txns != null ? txns : List.of();
        try (DataOutputStream dos = new DataOutputStream(new BufferedOutputStream(new FileOutputStream(out)))) {
            dos.writeInt(safe.size());
            for (Transaction t : safe) {
                dos.writeUTF(t.getTransactionId() != null ? t.getTransactionId() : "");
                dos.writeUTF(t.getWalletId() != null ? t.getWalletId() : "");
                dos.writeUTF(t.getVehiclePlate() != null ? t.getVehiclePlate() : "");
                dos.writeUTF(t.getVehicleCategory() != null ? t.getVehicleCategory() : "");
                dos.writeDouble(t.getAmount());
                dos.writeUTF(t.getType() != null ? t.getType() : "");
                dos.writeUTF(t.getStatus() != null ? t.getStatus() : "");
                dos.writeUTF(t.getTimestamp().toString());
                dos.writeUTF(t.getRemarks() != null ? t.getRemarks() : "");
            }
            return safe.size();
        }
    }

    /** Reads transactions back using byte-oriented DataInputStream/FileInputStream. */
    public synchronized List<Transaction> readBinarySnapshot(String binaryPath) throws IOException {
        File in = new File(binaryPath);
        if (!in.exists() || !in.isFile()) {
            throw new FileNotFoundException("Binary snapshot not found: " + binaryPath);
        }
        List<Transaction> list = new ArrayList<>();
        try (DataInputStream dis = new DataInputStream(new BufferedInputStream(new FileInputStream(in)))) {
            int count = dis.readInt();
            if (count < 0) {
                throw new IOException("Corrupted binary snapshot record count: " + count);
            }
            for (int i = 0; i < count; i++) {
                list.add(new Transaction(dis.readUTF(), dis.readUTF(), dis.readUTF(), dis.readUTF(),
                        dis.readDouble(), dis.readUTF(), dis.readUTF(), LocalDateTime.parse(dis.readUTF()), dis.readUTF()));
            }
        }
        return list;
    }

    private File validateCsvFile(String path) throws CsvImportException {
        if (path == null || path.trim().isEmpty()) {
            throw new CsvImportException("CSV path must not be blank.", "<none>");
        }
        File file = new File(path.trim());
        if (!file.exists() || !file.isFile()) {
            throw new CsvImportException("CSV file not found: " + path, file.getName());
        }
        if (!file.canRead()) {
            throw new CsvImportException("CSV file is not readable: " + path, file.getName());
        }
        if (!file.getName().toLowerCase().endsWith(".csv")) {
            throw new CsvImportException("File must have a .csv extension: " + file.getName(), file.getName());
        }
        return file;
    }

    private Transaction parseCsvRow(String line, int lineNo) {
        List<String> f = parseCsvLine(line);
        if (f.size() < 8) throw new IllegalArgumentException("Expected >= 8 CSV columns, found " + f.size() + " at line " + lineNo);
        String txnId = f.get(0).trim(), walletId = f.get(1).trim().toUpperCase();
        String plate = f.get(2).trim().toUpperCase(), cat = f.get(3).trim().toUpperCase();
        String amtStr = f.get(4).trim(), type = f.get(5).trim().toUpperCase();
        String status = f.get(6).trim().toUpperCase(), tsStr = f.get(7).trim();
        String remarks = f.size() > 8 ? f.get(8).trim() : "";

        if (txnId.isEmpty() || txnId.contains("|")) throw new IllegalArgumentException("Invalid transaction_id: '" + txnId + "'");
        if (!WALLET_ID_PATTERN.matcher(walletId).matches()) throw new IllegalArgumentException("Invalid wallet_id (expected W-1001): '" + walletId + "'");
        if (!Vehicle.isValidPlateFormat(plate)) throw new IllegalArgumentException("Invalid vehicle_plate format: '" + plate + "'");
        if (!VALID_CATEGORIES.contains(cat)) throw new IllegalArgumentException("Unsupported category: '" + cat + "'");
        double amount = Vehicle.parsePositiveDouble(amtStr)
                .orElseThrow(() -> new IllegalArgumentException("Amount must be non-negative finite: '" + amtStr + "'"));
        if (!VALID_TYPES.contains(type)) throw new IllegalArgumentException("Invalid transaction type: '" + type + "'");
        if (!VALID_STATUSES.contains(status)) throw new IllegalArgumentException("Invalid transaction status: '" + status + "'");
        try {
            return new Transaction(txnId, walletId, plate, cat, amount, type, status, LocalDateTime.parse(tsStr, FORMATTER), remarks);
        } catch (DateTimeParseException ex) {
            throw new IllegalArgumentException("Invalid timestamp (yyyy-MM-dd HH:mm:ss): '" + tsStr + "'");
        }
    }

    private static List<String> parseCsvLine(String line) {
        List<String> out = new ArrayList<>();
        StringBuilder cur = new StringBuilder();
        boolean inQuotes = false;
        for (int i = 0; i < line.length(); i++) {
            char ch = line.charAt(i);
            if (ch == '"') {
                if (inQuotes && i + 1 < line.length() && line.charAt(i + 1) == '"') { cur.append('"'); i++; }
                else inQuotes = !inQuotes;
            } else if (ch == ',' && !inQuotes) { out.add(cur.toString()); cur.setLength(0); }
            else cur.append(ch);
        }
        out.add(cur.toString());
        return out;
    }

    private static String escapeCsv(String val) {
        if (val == null) return "";
        return (val.contains(",") || val.contains("\"") || val.contains("\n")) ? "\"" + val.replace("\"", "\"\"") + "\"" : val;
    }

    /** Checked exception for CSV structure/validation errors with file & line metadata. */
    public static class CsvImportException extends Exception {
        private final String fileName;
        private final int lineNumber;
        private final String rawRecord;

        public CsvImportException(String message, String fileName) {
            this(message, fileName, -1, "", null);
        }

        public CsvImportException(String message, String fileName, int lineNumber, String rawRecord) {
            this(message, fileName, lineNumber, rawRecord, null);
        }

        public CsvImportException(String message, String fileName, int lineNumber, String rawRecord, Throwable cause) {
            super(lineNumber > 0
                    ? String.format("CSV Import Error [%s at line %d]: %s", fileName, lineNumber, message)
                    : String.format("CSV Import Error [%s]: %s", fileName, message), cause);
            this.fileName = fileName;
            this.lineNumber = lineNumber;
            this.rawRecord = rawRecord != null ? rawRecord : "";
        }

        public String getFileName() { return fileName; }
        public int getLineNumber() { return lineNumber; }
        public String getRawRecord() { return rawRecord; }
    }

    public record CsvRowIssue(int lineNumber, String rawRow, String reason) {
        @Override public String toString() { return String.format("Line %d: %s | Raw: [%s]", lineNumber, reason, rawRow); }
    }

    public record CsvBatchReport(int totalRowsRead, List<Transaction> validTransactions,
                                 List<CsvRowIssue> invalidRecords, Map<LocalDate, List<Transaction>> validGroupedByDate) {}

    public record CsvMergeSummary(CsvBatchReport report, int mergedIntoSystemCount, int skippedDuplicatesCount) {}
}
