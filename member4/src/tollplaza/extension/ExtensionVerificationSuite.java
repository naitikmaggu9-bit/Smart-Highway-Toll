package tollplaza.extension;

import tollplaza.jdbc.DBConnection;
import tollplaza.member1.Car;
import tollplaza.member1.ElectricCar;
import tollplaza.member1.InvalidVehicleDataException;
import tollplaza.member1.Truck;
import tollplaza.member1.Vehicle;
import tollplaza.member1.VehicleFileManager;
import tollplaza.member1.VehicleRegistry;
import tollplaza.member2.InsufficientBalanceException;
import tollplaza.member2.Transaction;
import tollplaza.member2.TransactionFileManager;
import tollplaza.member2.WalletManager;
import tollplaza.member3.LaneSimulationManager;
import tollplaza.member3.StandardTollCalculator;
import tollplaza.member3.VehicleBlacklistedException;
import tollplaza.member4.TollAnalytics;
import tollplaza.member4.TollPlazaManager;
import tollplaza.member4.TransactionHistoryViewer;

import java.io.BufferedWriter;
import java.io.File;
import java.io.FileWriter;
import java.io.PrintWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Automated verification suite exercising the integrated Member 1-4 and JDBC modules
 * in an isolated temporary workspace so existing data/ files remain untouched.
 */
public class ExtensionVerificationSuite {
    private static int passed = 0;
    private static int failed = 0;

    public static void main(String[] args) throws Exception {
        System.out.println("=================================================================");
        System.out.println("  SMART HIGHWAY TOLL PLAZA - INTEGRATED VERIFICATION SUITE       ");
        System.out.println("=================================================================");
        Path tempDir = Files.createTempDirectory("tollplaza_verify_");
        String dataDir = tempDir.toAbsolutePath().toString();
        try {
            testOopAndDynamicCalculator();
            testValidationAndStringPool();
            testTollTariffMatrix();
            testGenericsAndCollections();
            testIntegrationStreamsAndEvPersistence(dataDir);
            testCsvExportAndValidatedImport(dataDir);
            testBinaryBackupAndSnapshot(dataDir);
            testMultithreadedLanesAndAuditReports(dataDir);
            testJdbcGracefulOfflineHandling(dataDir);
        } finally {
            deleteRecursively(tempDir.toFile());
        }
        System.out.println("=================================================================");
        System.out.printf("  VERIFICATION COMPLETE: %d PASSED, %d FAILED%n", passed, failed);
        System.out.println("=================================================================");
        if (failed > 0) System.exit(1);
    }

    private static void testOopAndDynamicCalculator() {
        ElectricCar ev = new ElectricCar("DL01EV1234", "Asha Rao", LocalDate.of(2025, 6, 1), false, 5, false, 60.0);
        check("EV standard toll 25% off (100 -> 75)", Math.abs(ev.calculateStandardToll() - 75.0) < 0.01);
        ElectricCar emerg = new ElectricCar("DL01EV9999", "Rescue EV", LocalDate.now(), true, 4, false, 75.0);
        check("Emergency EV toll is 0", Math.abs(emerg.calculateStandardToll()) < 0.001);

        StandardTollCalculator calc = new StandardTollCalculator();
        check("EV peak surcharge 15% (75 -> 86.25)", Math.abs(calc.calculateToll(ev, true, 0.0) - 86.25) < 0.01);
        check("EV off-peak matrix tier (63.75)", Math.abs(calc.calculateToll(ev, StandardTollCalculator.TIER_OFF_PEAK) - 63.75) < 0.01);
        Truck heavy = new Truck("HR26IJ5566", "Cargo", LocalDate.now(), false, 4, 18.5);
        check("Heavy truck preserves axle/weight surcharges on peak tier",
                calc.calculateToll(heavy, StandardTollCalculator.TIER_PEAK_HOUR) > 462.5);
    }

    private static void testValidationAndStringPool() throws InvalidVehicleDataException {
        String norm = Vehicle.normalizePlateCanonical("  dl 01 ab 1234 ");
        check("Canonical plate normalized", "DL01AB1234".equals(norm));
        check("String pool intern check", norm == "DL01AB1234");
        check("Valid plate accepted", Vehicle.isValidPlateFormat("PB65CD1122"));
        check("Legacy malformed plate rejected", !Vehicle.isValidPlateFormat("DL01AC90909"));
        check("Wrapper double parse valid", Vehicle.parsePositiveDouble("125.50").isPresent());
        check("Wrapper double parse NaN rejected", Vehicle.parsePositiveDouble("NaN").isEmpty());
        checkThrows("Invalid plate throws InvalidVehicleDataException", InvalidVehicleDataException.class,
                () -> Vehicle.normalizePlateCanonical("BAD-PLATE"));
    }

    private static void testTollTariffMatrix() {
        StandardTollCalculator m = new StandardTollCalculator();
        check("2D matrix CAR standard = 100", Math.abs(m.getTariffRate("CAR", StandardTollCalculator.TIER_STANDARD) - 100.0) < 0.01);
        check("2D matrix BIKE peak = 60", Math.abs(m.getTariffRate("BIKE", StandardTollCalculator.TIER_PEAK_HOUR) - 60.0) < 0.01);
        check("Matrix report contains EV_CAR row", m.formatTariffGridReport().contains("EV_CAR"));
    }

    private static void testGenericsAndCollections() {
        VehicleRegistry.InMemoryRepository<Vehicle, String> repo =
                new VehicleRegistry.InMemoryRepository<>(Vehicle::getPlateNumber);
        Car car = new Car("MH02CD5678", "Priya", LocalDate.now(), false, 4, true);
        ElectricCar ev = new ElectricCar("DL01EV1234", "Asha", LocalDate.now(), false, 5, false, 50.0);
        repo.saveAll(List.of(car, ev));
        check("Generic repo count == 2", repo.count() == 2);
        check("Generic repo findById present", repo.findById("MH02CD5678").isPresent());
        check("Upper-bounded wildcard sum = 130 + 75 = 205", Math.abs(Vehicle.sumStandardTolls(List.of(car, ev)) - 205.0) < 0.01);

        List<Vehicle> copied = new ArrayList<>();
        int cnt = VehicleRegistry.copyMatching(repo.findAll(), copied, v -> v.calculateStandardToll() < 100.0);
        check("PECS copyMatching copied 1 EV", cnt == 1 && copied.size() == 1);
        check("LinkedHashSet deduplicated preserving order",
                VehicleRegistry.deduplicateOrdered(List.of("DL01", "MH02", "DL01")).size() == 2);

        WalletManager.BoundedRecordContainer<Transaction> bounded = new WalletManager.BoundedRecordContainer<>(2);
        LocalDateTime now = LocalDateTime.now();
        bounded.add(new Transaction("TXN-1", "W-1001", "DL01AB1234", "CAR", 100.0,
                Transaction.TYPE_TOLL, Transaction.STATUS_SUCCESS, now, "First"));
        bounded.add(new Transaction("TXN-2", "W-1001", "DL01AB1234", "CAR", 100.0,
                Transaction.TYPE_TOLL, Transaction.STATUS_SUCCESS, now, "Second same timestamp"));
        check("BoundedRecordContainer TreeSet preserves distinct IDs on same timestamp", bounded.size() == 2);
    }

    private static void testIntegrationStreamsAndEvPersistence(String dataDir) throws Exception {
        TollPlazaManager mgr = new TollPlazaManager(dataDir);
        mgr.seedDemoDataIfEmpty();

        ElectricCar ev = new ElectricCar("DL01EV5555", "Green Driver", LocalDate.now(), false, 5, false, 65.0);
        mgr.registerVehicleWithWallet(ev, 500.0);

        // Reload in fresh manager to verify ElectricCar round-trip file persistence
        TollPlazaManager reloaded = new TollPlazaManager(dataDir);
        Vehicle reloadedEv = reloaded.getVehicleRegistry().findVehicle("DL01EV5555");
        check("ElectricCar persisted and reloaded as ElectricCar", reloadedEv instanceof ElectricCar);

        check("Receipts generated", reloaded.processManualCrossing("DL01AB1234", "LANE-01") != null
                && reloaded.processManualCrossing("HR26IJ5566", "LANE-02") != null
                && reloaded.processManualCrossing("DL01EV5555", "LANE-01") != null);

        reloaded.registerVehicleWithWallet(new Car("DL09ZZ9999", "Suspect", LocalDate.now(), false, 4, false), 500.0);
        checkThrows("Blacklisted vehicle blocked in crossing", VehicleBlacklistedException.class,
                () -> reloaded.processManualCrossing("DL09ZZ9999", "LANE-01"));
        checkThrows("Low-balance truck threw InsufficientBalanceException", InsufficientBalanceException.class,
                () -> reloaded.processManualCrossing("RJ14KL7788", "LANE-01"));

        TollAnalytics adv = reloaded.getAnalytics();
        check("Highest single toll >= 462.50",
                adv.getHighestSingleTollTransaction().map(Transaction::getAmount).orElse(0.0) >= 462.50);
        check("Top 2 tolls returned", adv.getTopNHighestTollTransactions(2).size() == 2);
        check("Daily TreeMap populated", !adv.getDailyTransactionSummary().isEmpty());
        check("Pagination page 1 size <= 3", adv.getPaginatedTransactions(1, 3).size() <= 3);
        check("Failed attempts recorded in analytics", adv.getFailedTransactionCount() >= 2);

        double[][] matrix = adv.computeLaneCategoryRevenueMatrix();
        check("Matrix LANE-01 CAR revenue >= 100", matrix[0][0] >= 100.0);
        check("Matrix LANE-01 EV_CAR revenue >= 75", matrix[0][3] >= 75.0);

        TollAnalytics.TransactionFilter successToll = t ->
                Transaction.TYPE_TOLL.equals(t.getType()) && Transaction.STATUS_SUCCESS.equals(t.getStatus());
        TollAnalytics.TransactionFilter over200 = t -> t.getAmount() >= 200.0;
        check("Composable TransactionFilter works", !adv.filterBy(successToll.and(over200)).isEmpty());

        TransactionHistoryViewer.displayForward(reloaded.getWalletManager().getAllTransactions());
    }

    private static void testCsvExportAndValidatedImport(String dataDir) throws Exception {
        TollPlazaManager mgr = new TollPlazaManager(dataDir);
        TransactionFileManager fm = mgr.getTransactionFileManager();
        String exportPath = dataDir + File.separator + "exports" + File.separator + "txns.csv";
        check("CSV export wrote >= 2 rows",
                fm.exportToCsv(mgr.getWalletManager().getAllTransactions(), null, exportPath) >= 2);

        String testCsv = dataDir + File.separator + "exports" + File.separator + "mixed_import.csv";
        try (PrintWriter pw = new PrintWriter(new BufferedWriter(new FileWriter(testCsv)))) {
            pw.println(TransactionFileManager.CSV_HEADER);
            pw.println("TXN-CSV-9001,W-1001,DL01AB1234,CAR,100.00,TOLL_PAYMENT,SUCCESS,2026-12-10 10:15:00,Imported valid row");
            pw.println("TXN-CSV-BAD1,BADW,INVALIDPLATE,CAR,-50.00,TOLL_PAYMENT,SUCCESS,2026-12-10 10:15:00,Bad row");
            pw.println("TXN-CSV-9001,W-1001,DL01AB1234,CAR,100.00,TOLL_PAYMENT,SUCCESS,2026-12-10 10:15:00,Duplicate ID row");
        }
        TransactionFileManager.CsvMergeSummary sum = fm.importAndMergeFromCsv(testCsv, mgr.getWalletManager());
        check("CSV valid count == 1", sum.report().validTransactions().size() == 1);
        check("CSV invalid count == 2 (malformed + duplicate)", sum.report().invalidRecords().size() == 2);
        check("CSV merged count == 1", sum.mergedIntoSystemCount() == 1);
        checkThrows("Missing CSV throws CsvImportException", TransactionFileManager.CsvImportException.class,
                () -> fm.importFromCsv(dataDir + File.separator + "exports" + File.separator + "does_not_exist.csv"));
    }

    private static void testBinaryBackupAndSnapshot(String dataDir) throws Exception {
        TollPlazaManager mgr = new TollPlazaManager(dataDir);
        VehicleFileManager.BackupVerificationResult verify = mgr.backupDataFileWithVerification(
                mgr.getFileStorageManager().getVehiclesFilePath(),
                dataDir + File.separator + "backups" + File.separator + "vehicles.bak");
        check("Byte-stream backup CRC32 verified", verify.verified() && verify.bytesCopied() > 0);

        String snapPath = dataDir + File.separator + "backups" + File.separator + "txns.bin";
        List<Transaction> orig = mgr.getWalletManager().getAllTransactions();
        int wrote = mgr.getTransactionFileManager().writeBinarySnapshot(orig, snapPath);
        check("Binary snapshot round-trip count match",
                wrote == orig.size() && mgr.getTransactionFileManager().readBinarySnapshot(snapPath).size() == orig.size());
    }

    private static void testMultithreadedLanesAndAuditReports(String dataDir) {
        TollPlazaManager mgr = new TollPlazaManager(dataDir);
        mgr.getSimulationManager().runSimulation(2, 4);
        check("Lane simulation lifecycle trace captured",
                !mgr.getSimulationManager().getLastLifecycleTrace().isEmpty());
        mgr.getSimulationManager().runSimulation(2, 3);
        check("Lane simulation can be re-run cleanly",
                mgr.getSimulationManager().getSimulationAuditLog().contains("Completed simulation"));

        LaneSimulationManager.ConcurrencyRunSummary sum = mgr.runBackgroundAuditReports();
        check("All 3 background report jobs completed", sum.jobsCompleted() == 3);
        check("3 report files generated on disk", sum.reportFilesGenerated().size() == 3);
        check("StringBuffer audit log populated", sum.auditLog().contains("Completed"));
        sum.reportFilesGenerated().forEach(p -> check("Generated report file exists: " + p, new File(p).exists()));
    }

    private static void testJdbcGracefulOfflineHandling(String dataDir) {
        TollPlazaManager mgr = new TollPlazaManager(dataDir);
        mgr.loadDatabaseConfig("nonexistent_config.properties");
        DBConnection.DbHealthStatus status = mgr.checkDatabaseHealth();
        check("Offline JDBC health check returns non-null message without crashing",
                status != null && status.message() != null && !status.message().isEmpty());
        checkThrows("Offline JDBC query throws TollDataAccessException gracefully",
                DBConnection.TollDataAccessException.class,
                () -> mgr.fetchDatabaseCategoryReport("SUCCESS", 0.0));
    }

    @FunctionalInterface
    private interface ThrowingAction {
        void run() throws Exception;
    }

    private static void checkThrows(String label, Class<? extends Throwable> expected, ThrowingAction action) {
        try {
            action.run();
            check(label, false);
        } catch (Throwable t) {
            check(label, expected.isInstance(t));
        }
    }

    private static void check(String label, boolean cond) {
        if (cond) {
            passed++;
            System.out.println("  [PASS] " + label);
        } else {
            failed++;
            System.err.println("  [FAIL] " + label);
        }
    }

    private static void deleteRecursively(File file) {
        if (file == null || !file.exists()) return;
        File[] children = file.listFiles();
        if (children != null) {
            for (File c : children) deleteRecursively(c);
        }
        file.delete();
    }
}
