package tollplaza.member4;

import tollplaza.jdbc.*;
import tollplaza.member1.*;
import tollplaza.member2.*;
import tollplaza.member3.*;

import java.io.IOException;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.atomic.AtomicLong;


public class TollPlazaManager {

    private static final AtomicLong FAILED_TXN_SEQ = new AtomicLong(1);

    private final VehicleRegistry vehicleRegistry;
    private final BlacklistManager blacklistManager;
    private final VehicleFileManager vehicleFileManager;

    private final WalletManager walletManager;
    private final WalletFileManager walletFileManager;
    private final TransactionFileManager transactionFileManager;
    private final PaymentProcessor paymentProcessor;

    private final TollCalculatable tollCalculator;
    private final LaneSimulationManager simulationManager;

    private final ReceiptGenerator receiptGenerator;
    private final FileStorageManager fileStorageManager;

    private final VehicleDAO vehicleDAO = new VehicleDAO();
    private final WalletDAO walletDAO = new WalletDAO();
    private final TransactionDAO transactionDAO = new TransactionDAO();
    private final BlacklistDAO blacklistDAO = new BlacklistDAO();

    public TollPlazaManager(String dataDirectory) {
        this.fileStorageManager = new FileStorageManager(dataDirectory);
        this.fileStorageManager.initializeStorage();

        this.vehicleRegistry = new VehicleRegistry();
        this.blacklistManager = new BlacklistManager(fileStorageManager.getBlacklistFilePath());
        this.vehicleFileManager = new VehicleFileManager(fileStorageManager.getVehiclesFilePath());

        this.walletManager = new WalletManager();
        this.walletFileManager = new WalletFileManager(fileStorageManager.getWalletsFilePath());
        this.transactionFileManager = new TransactionFileManager(fileStorageManager.getTransactionsFilePath());
        this.paymentProcessor = new AutomatedTollDeductor();

        this.receiptGenerator = new ReceiptGenerator(fileStorageManager.getReceiptsDirPath());

        this.tollCalculator = new StandardTollCalculator();
        this.simulationManager = new LaneSimulationManager(
                vehicleRegistry, tollCalculator, paymentProcessor,
                walletManager, blacklistManager, transactionFileManager
        );

        DBConnection.loadConfig(DBConnection.DEFAULT_CONFIG_PATH);
        loadAllData();
    }

    public synchronized void loadAllData() {
        vehicleFileManager.loadVehicles(vehicleRegistry);
        walletFileManager.loadWallets(walletManager);
        List<Transaction> loadedTxns = transactionFileManager.loadTransactions();
        for (Transaction t : loadedTxns) {
            walletManager.recordTransaction(t);
        }
    }

    public synchronized void saveAllData() {
        vehicleFileManager.saveVehicles(vehicleRegistry.getAllVehicles());
        walletFileManager.saveWallets(walletManager.getAllWallets());
        blacklistManager.saveBlacklistToFile();
    }

    public boolean registerVehicleWithWallet(Vehicle vehicle, double initialWalletBalance)
            throws InvalidVehicleDataException {
        vehicleRegistry.registerVehicle(vehicle);
        walletManager.createWallet(vehicle.getPlateNumber(), initialWalletBalance);
        saveAllData();
        return true;
    }

    public Receipt processManualCrossing(String plateNumber, String laneId)
            throws VehicleBlacklistedException, InsufficientBalanceException {
        return processManualCrossing(plateNumber, laneId, StandardTollCalculator.TIER_STANDARD);
    }

    public Receipt processManualCrossing(String plateNumber, String laneId, int tariffTier)
            throws VehicleBlacklistedException, InsufficientBalanceException {
        String cleanPlate = (plateNumber != null) ? plateNumber.trim().toUpperCase() : "";

        Vehicle vehicle = vehicleRegistry.findVehicle(cleanPlate);
        if (vehicle == null) {
            throw new IllegalArgumentException("Vehicle [" + cleanPlate + "] is not registered in the system.");
        }

        if (blacklistManager.isBlacklisted(cleanPlate)) {
            String reason = blacklistManager.getBlacklistReason(cleanPlate);
            recordFailedTransaction(cleanPlate, "BLACKLISTED", vehicle.getVehicleType(), 0.0,
                    "Blacklisted at " + laneId + ": " + reason);
            throw new VehicleBlacklistedException(cleanPlate, reason);
        }

        Wallet wallet = walletManager.getWallet(cleanPlate);
        if (wallet == null) {
            throw new IllegalArgumentException("No wallet associated with vehicle [" + cleanPlate + "].");
        }

        double toll = tollCalculator.calculateToll(vehicle, tariffTier);

        try {
            Transaction txn = paymentProcessor.processPayment(wallet, vehicle, toll, laneId);
            walletManager.recordTransaction(txn);
            transactionFileManager.appendTransaction(txn);

            Receipt receipt = receiptGenerator.generateReceipt(
                    laneId, cleanPlate, vehicle.getVehicleType(), toll, wallet.getBalance()
            );

            saveAllData();
            return receipt;
        } catch (InsufficientBalanceException e) {
            recordFailedTransaction(cleanPlate, wallet.getWalletId(), vehicle.getVehicleType(), toll,
                    "Insufficient Funds at Lane " + laneId);
            throw e;
        }
    }

    private void recordFailedTransaction(String plate, String walletId, String category, double amount, String remarks) {
        String txnId = "TXN-FAIL-" + (System.currentTimeMillis() % 1000000) + "-" + FAILED_TXN_SEQ.incrementAndGet();
        Transaction failed = new Transaction(txnId, walletId, plate, category, amount,
                Transaction.TYPE_TOLL, Transaction.STATUS_FAILED, LocalDateTime.now(), remarks);
        walletManager.recordTransaction(failed);
        transactionFileManager.appendTransaction(failed);
    }

    public Transaction rechargeWallet(String plateNumber, double amount, String promoCode) {
        Transaction txn = walletManager.rechargeWallet(plateNumber, amount, promoCode);
        transactionFileManager.appendTransaction(txn);
        saveAllData();
        return txn;
    }

    public void seedDemoDataIfEmpty() {
        if (vehicleRegistry.getVehicleCount() > 0) {
            return;
        }

        try {
            registerVehicleWithWallet(new Car("DL01AB1234", "Rahul Sharma", LocalDate.of(2025, 1, 10), false, 5, false), 500.0);
            registerVehicleWithWallet(new Car("MH02CD5678", "Priya Verma", LocalDate.of(2025, 3, 15), false, 4, true), 300.0);
            registerVehicleWithWallet(new Car("KA03EF9012", "Emergency Ambulance", LocalDate.of(2025, 2, 20), true, 6, false), 0.0);

            registerVehicleWithWallet(new Bike("PB65CD1122", "Simran Kaur", LocalDate.of(2025, 4, 5), false, 150), 200.0);
            registerVehicleWithWallet(new Bike("CH01GH3344", "Arjun Singh", LocalDate.of(2025, 5, 12), false, 650), 100.0);

            registerVehicleWithWallet(new Truck("HR26IJ5566", "National Logistics", LocalDate.of(2024, 11, 1), false, 4, 18.5), 1500.0);
            registerVehicleWithWallet(new Truck("RJ14KL7788", "Express Cargo", LocalDate.of(2024, 12, 18), false, 2, 8.0), 50.0);

            blacklistManager.addBlacklist("DL09ZZ9999", "Reported Stolen by Delhi Traffic Police");

            saveAllData();
            System.out.println(">>> Seeded academic demo data: 7 Vehicles, 7 Wallets, 1 Blacklist record.");
        } catch (InvalidVehicleDataException e) {
            System.err.println("Error seeding demo data: " + e.getMessage());
        }
    }

    public VehicleRegistry getVehicleRegistry() {
        return vehicleRegistry;
    }

    public BlacklistManager getBlacklistManager() {
        return blacklistManager;
    }

    public WalletManager getWalletManager() {
        return walletManager;
    }

    public TollCalculatable getTollCalculator() {
        return tollCalculator;
    }

    public double calculateTollForTier(Vehicle vehicle, int tariffTier) {
        return tollCalculator.calculateToll(vehicle, tariffTier);
    }

    public LaneSimulationManager getSimulationManager() {
        return simulationManager;
    }

    public ReceiptGenerator getReceiptGenerator() {
        return receiptGenerator;
    }

    public FileStorageManager getFileStorageManager() {
        return fileStorageManager;
    }

    public TollAnalytics getAnalytics() {
        return new TollAnalytics(walletManager.getAllTransactions());
    }

    public VehicleFileManager getVehicleFileManager() {
        return vehicleFileManager;
    }

    public TransactionFileManager getTransactionFileManager() {
        return transactionFileManager;
    }

    public VehicleFileManager.BackupVerificationResult backupDataFileWithVerification(String sourcePath, String backupPath)
            throws IOException {
        return vehicleFileManager.backupFileWithVerification(sourcePath, backupPath);
    }

    public LaneSimulationManager.ConcurrencyRunSummary runBackgroundAuditReports() {
        return simulationManager.runBackgroundReportBatch(
                walletManager.getAllTransactions(),
                fileStorageManager.getReportsDirPath()
        );
    }

    public void loadDatabaseConfig(String propertiesPath) {
        DBConnection.loadConfig(propertiesPath);
    }

    public void applyDatabaseCredentials(String url, String username, String password) {
        DBConnection.setCredentials(url, username, password);
    }

    public boolean isMySqlDriverAvailable() {
        return DBConnection.isDriverAvailable();
    }

    public DBConnection.DbHealthStatus checkDatabaseHealth() {
        return DBConnection.checkHealth();
    }

    public SyncReport syncLocalToDatabase() {
        return runSql("JDBC_SYNC_TO_DB", () -> {
            int vCnt = 0, wCnt = 0, tCnt = 0, bCnt = 0;
            for (Vehicle v : vehicleRegistry.getAllVehicles()) {
                vehicleDAO.saveVehicle(v);
                vCnt++;
            }
            for (Wallet w : walletManager.getAllWallets()) {
                walletDAO.saveWallet(w);
                wCnt++;
            }
            Set<String> dbIds = new HashSet<>();
            transactionDAO.getAllTransactions().forEach(t -> dbIds.add(t.getTransactionId()));
            for (Transaction t : walletManager.getAllTransactions()) {
                if (dbIds.add(t.getTransactionId())) {
                    transactionDAO.recordTransaction(t);
                    tCnt++;
                }
            }
            for (String plate : blacklistManager.getAllBlacklistedPlates()) {
                blacklistDAO.addBlacklist(plate, blacklistManager.getBlacklistReason(plate));
                bCnt++;
            }
            return new SyncReport(vCnt, wCnt, tCnt, bCnt);
        });
    }

    public SyncReport syncDatabaseToLocal() {
        return runSql("JDBC_SYNC_FROM_DB", () -> {
            int vCnt = 0, wCnt = 0, tCnt = 0, bCnt = 0;
            for (Vehicle v : vehicleDAO.getAllVehicles()) {
                if (!vehicleRegistry.containsVehicle(v.getPlateNumber())) {
                    try {
                        vehicleRegistry.registerVehicle(v);
                        vCnt++;
                    } catch (InvalidVehicleDataException ignored) {
                    }
                }
            }
            for (Wallet w : walletDAO.getAllWallets()) {
                if (!walletManager.hasWallet(w.getVehiclePlate())) {
                    walletManager.registerExistingWallet(w);
                    wCnt++;
                }
            }
            Set<String> localIds = new HashSet<>();
            walletManager.getAllTransactions().forEach(t -> localIds.add(t.getTransactionId()));
            for (Transaction t : transactionDAO.getAllTransactions()) {
                if (localIds.add(t.getTransactionId())) {
                    walletManager.recordTransaction(t);
                    tCnt++;
                }
            }
            for (var entry : blacklistDAO.getAllBlacklisted().entrySet()) {
                if (!blacklistManager.isBlacklisted(entry.getKey())) {
                    blacklistManager.addBlacklist(entry.getKey(), entry.getValue());
                    bCnt++;
                }
            }
            saveAllData();
            return new SyncReport(vCnt, wCnt, tCnt, bCnt);
        });
    }

    public Vehicle lookupVehicleInDb(String plate) {
        return runSql("JDBC_VEHICLE_LOOKUP", () -> vehicleDAO.findByPlate(plate));
    }

    public Wallet lookupWalletInDb(String plate) {
        return runSql("JDBC_WALLET_LOOKUP", () -> walletDAO.findByPlate(plate));
    }

    public boolean isBlacklistedInDb(String plate) {
        return runSql("JDBC_BLACKLIST_CHECK", () -> blacklistDAO.isBlacklisted(plate));
    }

    public String getBlacklistReasonFromDb(String plate) {
        return runSql("JDBC_BLACKLIST_REASON", () -> blacklistDAO.getBlacklistReason(plate));
    }

    public List<Transaction> fetchTransactionsByWalletFromDb(String walletId) {
        return runSql("JDBC_TXN_BY_WALLET", () -> transactionDAO.findByWalletId(walletId));
    }

    public Map<String, CategoryDbSummary> fetchDatabaseCategoryReport(String statusFilter, double minAmount) {
        String sql = "SELECT category, COUNT(*) AS txn_count, COALESCE(SUM(amount), 0) AS total_amt, "
                + "COALESCE(AVG(amount), 0) AS avg_amt, COALESCE(MAX(amount), 0) AS max_amt "
                + "FROM transactions WHERE status = ? AND amount >= ? GROUP BY category ORDER BY total_amt DESC";
        return runSql("JDBC_CATEGORY_REPORT", () -> {
            Map<String, CategoryDbSummary> report = new LinkedHashMap<>();
            try (Connection conn = DBConnection.getConnection(); PreparedStatement stmt = conn.prepareStatement(sql)) {
                stmt.setString(1, statusFilter != null ? statusFilter.trim().toUpperCase() : "SUCCESS");
                stmt.setDouble(2, Math.max(0.0, minAmount));
                try (ResultSet rs = stmt.executeQuery()) {
                    while (rs.next()) {
                        String cat = rs.getString("category");
                        report.put(cat, new CategoryDbSummary(cat, rs.getLong("txn_count"),
                                rs.getDouble("total_amt"), rs.getDouble("avg_amt"), rs.getDouble("max_amt")));
                    }
                }
            }
            return report;
        });
    }

    public List<String> fetchJoinedVehicleWalletOverview(String typeFilter) {
        String sql = "SELECT v.plate_number, v.owner_name, v.vehicle_type, w.wallet_id, w.balance, "
                + "CASE WHEN b.plate_number IS NOT NULL THEN 'BLACKLISTED' ELSE 'CLEAN' END AS security_status "
                + "FROM vehicles v LEFT JOIN wallets w ON v.plate_number = w.vehicle_plate "
                + "LEFT JOIN blacklist b ON v.plate_number = b.plate_number "
                + "WHERE (? = 'ALL' OR v.vehicle_type = ?) ORDER BY v.plate_number ASC";
        String type = (typeFilter == null || typeFilter.trim().isEmpty()) ? "ALL" : typeFilter.trim().toUpperCase();
        return runSql("JDBC_JOIN_REPORT", () -> {
            List<String> rows = new ArrayList<>();
            try (Connection conn = DBConnection.getConnection(); PreparedStatement stmt = conn.prepareStatement(sql)) {
                stmt.setString(1, type);
                stmt.setString(2, type);
                try (ResultSet rs = stmt.executeQuery()) {
                    while (rs.next()) {
                        rows.add(String.format("Plate: %-11s | Owner: %-18s | Type: %-6s | Wallet: %-6s | Bal: Rs.%8.2f | %s",
                                rs.getString("plate_number"), rs.getString("owner_name"), rs.getString("vehicle_type"),
                                rs.getString("wallet_id"), rs.getDouble("balance"), rs.getString("security_status")));
                    }
                }
            }
            return rows;
        });
    }

    @FunctionalInterface
    private interface SqlSupplier<T> {
        T get() throws SQLException;
    }

    private <T> T runSql(String op, SqlSupplier<T> supplier) {
        DBConnection.DbHealthStatus status = checkDatabaseHealth();
        if (!status.connected()) {
            throw new DBConnection.TollDataAccessException("JDBC_CONNECTION", status.message());
        }
        try {
            return supplier.get();
        } catch (SQLException e) {
            throw new DBConnection.TollDataAccessException(op, e.getMessage(), e);
        }
    }

    public String getDbUrl() {
        return DBConnection.getUrl();
    }

    public String getDbUser() {
        return DBConnection.getUsername();
    }

    public String getDbConfigSource() {
        return DBConnection.getConfigSource();
    }

    public record SyncReport(int vehicles, int wallets, int transactions, int blacklistEntries) {
        @Override
        public String toString() {
            return String.format("Vehicles: %d | Wallets: %d | Transactions: %d | Blacklist: %d",
                    vehicles, wallets, transactions, blacklistEntries);
        }
    }

    public record CategoryDbSummary(String category, long count, double totalAmount, double averageAmount, double maxAmount) {
        @Override
        public String toString() {
            return String.format("%-8s | Count: %3d | Total: Rs.%9.2f | Avg: Rs.%7.2f | Max: Rs.%7.2f",
                    category, count, totalAmount, averageAmount, maxAmount);
        }
    }
}
