package tollplaza.member4;

import tollplaza.jdbc.DBConnection;
import tollplaza.member1.*;
import tollplaza.member2.*;
import tollplaza.member3.*;

import java.io.File;
import java.io.IOException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Scanner;

public class MainApp {

    private static final String DATA_DIRECTORY = "data";
    private final TollPlazaManager plazaManager;
    private final Scanner scanner;

    public MainApp() {
        this.plazaManager = new TollPlazaManager(DATA_DIRECTORY);
        this.scanner = new Scanner(System.in);

        plazaManager.seedDemoDataIfEmpty();
    }

    public static void main(String[] args) {
        MainApp app = new MainApp();
        app.run();
    }

    public void run() {
        printBanner();
        boolean running = true;

        while (running) {
            printMainMenu();
            int choice = readIntInput("Enter your choice (0-12): ", 0, 12);
            System.out.println();

            switch (choice) {
                case 1:
                    handleVehicleMenu();
                    break;
                case 2:
                    handleWalletMenu();
                    break;
                case 3:
                    handleManualTollCrossing();
                    break;
                case 4:
                    handleBlacklistMenu();
                    break;
                case 5:
                    handleLaneSimulation();
                    break;
                case 6:
                    handleAnalyticsDashboard();
                    break;
                case 7:
                    handleTransactionAudit();
                    break;
                case 8:
                    handleFileStorageInspection();
                    break;
                case 9:
                    handleSeedDemoData();
                    break;
                case 10:
                    handleAdvancedAnalyticsAndConcurrency();
                    break;
                case 11:
                    handleCsvAndBinaryPersistence();
                    break;
                case 12:
                    handleJdbcIntegration();
                    break;
                case 0:
                    running = false;
                    System.out.println("Saving all data to permanent storage...");
                    plazaManager.saveAllData();
                    System.out.println("==========================================================================================");
                    System.out.println("   Thank you for using the Smart Highway Toll & Automated Wallet Manager System!          ");
                    System.out.println("==========================================================================================");
                    break;
                default:
                    System.out.println("Invalid option. Please try again.");
            }
        }
    }

    private void printBanner() {
        System.out.println("******************************************************************************************");
        System.out.println("*              SMART HIGHWAY TOLL & AUTOMATED WALLET MANAGER                             *");
        System.out.println("*            Core Java Integrated Edition (OOP, Generics, Streams, IO, Threads, JDBC)    *");
        System.out.println("******************************************************************************************");
    }

    private void printMainMenu() {
        System.out.println("\n================================ MAIN MENU ===============================================");
        System.out.println("  1. Vehicle Registration & Fleet Management (Member 1)");
        System.out.println("  2. Prepaid FASTag Wallet Operations (Member 2)");
        System.out.println("  3. Manual Toll Booth Crossing & Receipt Generation (Member 3 & 4)");
        System.out.println("  4. Vehicle Blacklist Management (Member 1)");
        System.out.println("  5. Multi-Lane Concurrent Simulation [Multithreading] (Member 3)");
        System.out.println("  6. Toll Collection Analytics Dashboard [Stream API] (Member 4)");
        System.out.println("  7. Transaction Audit & Bidirectional History [Iterator] (Member 2 & 4)");
        System.out.println("  8. File Storage Status & Generated Receipts Inspection (Member 4)");
        System.out.println("  9. Seed / Refresh Academic Demo Data");
        System.out.println(" 10. Advanced Stream Reports, 2D Matrices & Background Audit Batch (Member 3 & 4)");
        System.out.println(" 11. CSV Export/Import, Binary CRC32 Backup & Snapshot Restore (Member 1 & 2)");
        System.out.println(" 12. JDBC MySQL Integration, Sync & Parameterized SQL Reports (Member 4 & JDBC)");
        System.out.println("  0. Save & Exit Program");
        System.out.println("==========================================================================================");
    }

    private void handleVehicleMenu() {
        boolean back = false;
        while (!back) {
            System.out.println("\n----------------- VEHICLE & FLEET MANAGEMENT -----------------");
            System.out.println("  1. View All Registered Vehicles");
            System.out.println("  2. Register New Car");
            System.out.println("  3. Register New Bike");
            System.out.println("  4. Register New Commercial Truck");
            System.out.println("  5. View Fleet Sorted by Category & Plate (VehiclePlateComparator)");
            System.out.println("  6. Search Vehicle by Number Plate");
            System.out.println("  7. Register New Electric Car (Multi-Level Inheritance + Dynamic Tiers)");
            System.out.println("  8. Plate Format Validator, Fleet Audit & String Pool Check");
            System.out.println("  9. Generic Fleet Filter & Wildcard Toll Sum (Generics & PECS)");
            System.out.println("  0. Back to Main Menu");
            int sub = readIntInput("Select an option (0-9): ", 0, 9);

            switch (sub) {
                case 1:
                    plazaManager.getVehicleRegistry().displayAllVehicles();
                    break;
                case 2:
                    registerCarPrompt();
                    break;
                case 3:
                    registerBikePrompt();
                    break;
                case 4:
                    registerTruckPrompt();
                    break;
                case 5:
                    sortAndDisplayFleet();
                    break;
                case 6:
                    searchVehiclePrompt();
                    break;
                case 7:
                    registerElectricCarPrompt();
                    break;
                case 8:
                    handlePlateValidationAndStringPool();
                    break;
                case 9:
                    handleGenericFleetUtilities();
                    break;
                case 0:
                    back = true;
                    break;
            }
        }
    }

    private void registerCarPrompt() {
        System.out.println("\n--- Register New Car ---");
        String plate = readStringInput("Enter Plate Number (e.g. DL01AB9999): ").toUpperCase();
        String owner = readStringInput("Enter Owner Name: ");
        int seats = readIntInput("Enter Seating Capacity (1-10): ", 1, 10);
        boolean comm = readBooleanInput("Is this a commercial taxi? (yes/no): ");
        boolean emerg = readBooleanInput("Is this an emergency vehicle? (yes/no): ");
        double balance = readDoubleInput("Enter Initial FASTag Wallet Balance (Rs.): ", 0.0, 50000.0);

        try {
            String cleanOwner = Vehicle.validateOwnerName(owner);
            Car car = new Car(plate, cleanOwner, LocalDate.now(), emerg, seats, comm);
            plazaManager.registerVehicleWithWallet(car, balance);
            System.out.printf("[SUCCESS] Car [%s] registered with FASTag Wallet Balance: Rs. %.2f%n", plate, balance);
        } catch (InvalidVehicleDataException e) {
            System.err.println("[ERROR] Failed to register car: " + e.getMessage());
        }
    }

    private void registerBikePrompt() {
        System.out.println("\n--- Register New Motorcycle / Bike ---");
        String plate = readStringInput("Enter Plate Number (e.g. PB65XY1234): ").toUpperCase();
        String owner = readStringInput("Enter Owner Name: ");
        int cc = readIntInput("Enter Engine Capacity in CC (50-2000): ", 50, 2000);
        boolean emerg = readBooleanInput("Is this a police emergency bike? (yes/no): ");
        double balance = readDoubleInput("Enter Initial FASTag Wallet Balance (Rs.): ", 0.0, 50000.0);

        try {
            String cleanOwner = Vehicle.validateOwnerName(owner);
            Bike bike = new Bike(plate, cleanOwner, LocalDate.now(), emerg, cc);
            plazaManager.registerVehicleWithWallet(bike, balance);
            System.out.printf("[SUCCESS] Bike [%s] registered with FASTag Wallet Balance: Rs. %.2f%n", plate, balance);
        } catch (InvalidVehicleDataException e) {
            System.err.println("[ERROR] Failed to register bike: " + e.getMessage());
        }
    }

    private void registerTruckPrompt() {
        System.out.println("\n--- Register New Commercial Truck ---");
        String plate = readStringInput("Enter Plate Number (e.g. HR26TR7890): ").toUpperCase();
        String owner = readStringInput("Enter Transporter Name: ");
        int axles = readIntInput("Enter Axle Count (2-12): ", 2, 12);
        double weight = readDoubleInput("Enter Gross Load Weight in Tons (1.0-60.0): ", 1.0, 60.0);
        boolean emerg = readBooleanInput("Is this a fire brigade truck? (yes/no): ");
        double balance = readDoubleInput("Enter Initial FASTag Wallet Balance (Rs.): ", 0.0, 100000.0);

        try {
            String cleanOwner = Vehicle.validateOwnerName(owner);
            Truck truck = new Truck(plate, cleanOwner, LocalDate.now(), emerg, axles, weight);
            plazaManager.registerVehicleWithWallet(truck, balance);
            System.out.printf("[SUCCESS] Truck [%s] registered with FASTag Wallet Balance: Rs. %.2f%n", plate, balance);
        } catch (InvalidVehicleDataException e) {
            System.err.println("[ERROR] Failed to register truck: " + e.getMessage());
        }
    }

    private void registerElectricCarPrompt() {
        System.out.println("\n--- Register New Electric Car (Vehicle -> Car -> ElectricCar) ---");
        String rawPlate = readStringInput("Enter EV Plate Number (e.g. DL01EV2026): ");
        String rawOwner = readStringInput("Enter Owner Name: ");
        int seats = readIntInput("Enter Seating Capacity (2-8): ", 2, 8);
        boolean comm = readBooleanInput("Is this a commercial EV taxi? (yes/no): ");
        boolean emerg = readBooleanInput("Is this an emergency EV? (yes/no): ");
        double battery = readDoubleInput("Enter Battery Capacity in kWh (15.0-150.0): ", 15.0, 150.0);
        double balance = readDoubleInput("Enter Initial FASTag Wallet Balance (Rs.): ", 0.0, 50000.0);

        try {
            String plate = Vehicle.normalizePlateCanonical(rawPlate);
            String owner = Vehicle.validateOwnerName(rawOwner);
            ElectricCar ev = new ElectricCar(plate, owner, LocalDate.now(), emerg, seats, comm, battery);
            plazaManager.registerVehicleWithWallet(ev, balance);
            System.out.println("[SUCCESS] Registered: " + ev);
            System.out.printf("  Off-Peak Toll : Rs. %.2f | Standard Toll: Rs. %.2f | Peak-Hour Toll: Rs. %.2f%n",
                    plazaManager.calculateTollForTier(ev, StandardTollCalculator.TIER_OFF_PEAK),
                    plazaManager.calculateTollForTier(ev, StandardTollCalculator.TIER_STANDARD),
                    plazaManager.calculateTollForTier(ev, StandardTollCalculator.TIER_PEAK_HOUR));
        } catch (InvalidVehicleDataException e) {
            System.err.println("[VALIDATION ERROR] " + e.getMessage());
        }
    }

    private void handlePlateValidationAndStringPool() {
        System.out.println("\n--- PLATE FORMAT VALIDATOR, FLEET AUDIT & STRING POOL CHECK ---");
        List<Vehicle> vehicles = plazaManager.getVehicleRegistry().getAllVehicles();
        List<String> flagged = Vehicle.auditNonStandardPlates(vehicles);
        System.out.println("Audited " + vehicles.size() + " registered vehicles.");
        if (flagged.isEmpty()) {
            System.out.println("All registered plates conform to standard RTO regex format.");
        } else {
            System.out.println("Flagged non-standard plates (" + flagged.size() + "):");
            flagged.forEach(p -> System.out.println("  - " + p));
        }
        String sample = readStringInput("Enter any plate string to test String Pool & format (e.g. DL01AB1234): ");
        System.out.println("Matches RTO Regex: " + Vehicle.isValidPlateFormat(sample));
        System.out.println(Vehicle.explainStringPoolBehavior(sample));
    }

    private void handleGenericFleetUtilities() {
        System.out.println("\n--- GENERIC REPOSITORY, WILDCARDS (? extends / ? super) & COLLECTIONS ---");
        VehicleRegistry reg = plazaManager.getVehicleRegistry();
        System.out.println("GenericRepository<Vehicle, String> Count: " + reg.count());
        System.out.println("Unique Owners (LinkedHashSet insertion order): " + reg.getUniqueOwnersOrdered());
        List<Vehicle> heavyOrStandard = reg.findMatching(v -> v.calculateStandardToll() >= 100.0);
        System.out.printf("Vehicles with standard toll >= Rs. 100 (%d) | Wildcard Sum: Rs. %.2f%n",
                heavyOrStandard.size(), Vehicle.sumStandardTolls(heavyOrStandard));
        List<Car> carsCopied = new ArrayList<>();
        int copiedCars = VehicleRegistry.copyMatching(reg.getVehiclesByType(Car.class), carsCopied, c -> !c.isEmergency());
        System.out.println("PECS copyMatching(? extends Car, ? super Car) copied " + copiedCars + " non-emergency Car/EV record(s).");
        List<ElectricCar> evs = reg.getVehiclesByType(ElectricCar.class);
        System.out.println("Bounded Generic Query getVehiclesByType(ElectricCar.class): " + evs.size() + " EV(s) registered.");
    }

    private void sortAndDisplayFleet() {
        List<Vehicle> list = plazaManager.getVehicleRegistry().getAllVehicles();
        if (list.isEmpty()) {
            System.out.println("Fleet is empty.");
            return;
        }

        Collections.sort(list, new VehiclePlateComparator());
        System.out.println("==========================================================================================");
        System.out.println("       FLEET SORTED BY CATEGORY & PLATE (VehiclePlateComparator)                          ");
        System.out.println("==========================================================================================");
        int i = 1;
        for (Vehicle v : list) {
            System.out.printf("%2d. %s%n", i++, v.toString());
        }
    }

    private void searchVehiclePrompt() {
        String plate = readStringInput("Enter Plate Number to search: ").toUpperCase();
        Vehicle v = plazaManager.getVehicleRegistry().findVehicle(plate);
        if (v != null) {
            System.out.println("\n[FOUND] " + v.toString());
            System.out.printf("  Standard Toll Fee : Rs. %.2f%n", v.calculateStandardToll());
            Wallet w = plazaManager.getWalletManager().getWallet(plate);
            if (w != null) {
                System.out.printf("  Wallet ID         : %s%n", w.getWalletId());
                System.out.printf("  Wallet Balance    : Rs. %.2f%n", w.getBalance());
            } else {
                System.out.println("  Wallet            : No wallet linked.");
            }
            if (plazaManager.getBlacklistManager().isBlacklisted(plate)) {
                System.out.println("  Blacklist Status  : ** BLACKLISTED ** (" + plazaManager.getBlacklistManager().getBlacklistReason(plate) + ")");
            } else {
                System.out.println("  Blacklist Status  : Clean");
            }
        } else {
            System.out.println("[NOT FOUND] No vehicle registered with plate: " + plate);
        }
    }

    private void handleWalletMenu() {
        boolean back = false;
        while (!back) {
            System.out.println("\n----------------- PREPAID WALLET OPERATIONS ------------------");
            System.out.println("  1. View All Registered Wallets");
            System.out.println("  2. Check Specific Wallet Balance");
            System.out.println("  3. Recharge Wallet (with Optional Promo Code)");
            System.out.println("  4. Create Wallet for Registered Vehicle");
            System.out.println("  5. View Recent Sliding Window (ArrayDeque) & Chronological Dates (TreeMap)");
            System.out.println("  0. Back to Main Menu");
            int sub = readIntInput("Select an option (0-5): ", 0, 5);

            switch (sub) {
                case 1:
                    plazaManager.getWalletManager().displayAllWallets();
                    break;
                case 2: {
                    String plate = readStringInput("Enter Vehicle Plate: ").toUpperCase();
                    Wallet w = plazaManager.getWalletManager().getWallet(plate);
                    if (w != null) {
                        System.out.printf("[WALLET FOUND] ID: %s | Plate: %s | Balance: Rs. %.2f | Active: %s%n",
                                w.getWalletId(), w.getVehiclePlate(), w.getBalance(), w.isActive());
                    } else {
                        System.out.println("[NOT FOUND] No wallet found for vehicle: " + plate);
                    }
                    break;
                }
                case 3: {
                    String plate = readStringInput("Enter Vehicle Plate: ").toUpperCase();
                    if (!plazaManager.getWalletManager().hasWallet(plate)) {
                        System.out.println("[ERROR] No wallet exists for plate: " + plate);
                        break;
                    }
                    double amount = readDoubleInput("Enter Recharge Amount (Rs.): ", 1.0, 50000.0);
                    System.out.println("Available Promos: FASTAG10 (10% bonus), HIGHWAY50 (Rs. 50 bonus on >= Rs. 500)");
                    System.out.print("Enter Promo Code (or press Enter to skip): ");
                    String promo = scanner.nextLine().trim();

                    try {
                        Transaction txn = plazaManager.rechargeWallet(plate, amount, promo);
                        Wallet w = plazaManager.getWalletManager().getWallet(plate);
                        System.out.printf("[SUCCESS] %s! New Wallet Balance: Rs. %.2f%n", txn.getRemarks(), w.getBalance());
                    } catch (Exception e) {
                        System.err.println("[ERROR] Recharge failed: " + e.getMessage());
                    }
                    break;
                }
                case 4: {
                    String plate = readStringInput("Enter Vehicle Plate: ").toUpperCase();
                    if (!plazaManager.getVehicleRegistry().containsVehicle(plate)) {
                        System.out.println("[ERROR] Vehicle must be registered first before creating wallet.");
                        break;
                    }
                    if (plazaManager.getWalletManager().hasWallet(plate)) {
                        System.out.println("[INFO] Wallet already exists for plate: " + plate);
                        break;
                    }
                    double init = readDoubleInput("Enter Initial Balance (Rs.): ", 0.0, 50000.0);
                    Wallet w = plazaManager.getWalletManager().createWallet(plate, init);
                    plazaManager.saveAllData();
                    System.out.println("[SUCCESS] Created: " + w.toString());
                    break;
                }
                case 5: {
                    WalletManager wm = plazaManager.getWalletManager();
                    System.out.println("\nBoundedRecordContainer<Transaction> (TreeSet unique sorted: "
                            + wm.getTransactionContainer().size() + ")");
                    System.out.println("Recent 5-Transaction Sliding Window (ArrayDeque newest-first):");
                    List<Transaction> recent = wm.getRecentTransactionsNewestFirst();
                    if (recent.isEmpty()) System.out.println("  (No recent transactions)");
                    else recent.forEach(t -> System.out.println("  * " + t));

                    System.out.println("\nTransactions Grouped by Date (TreeMap chronological):");
                    Map<LocalDate, List<Transaction>> byDate = wm.getTransactionsByDateTreeMap();
                    if (byDate.isEmpty()) System.out.println("  (No transactions recorded)");
                    else byDate.forEach((d, list) -> System.out.printf("  %s -> %d transaction(s)%n", d, list.size()));
                    break;
                }
                case 0:
                    back = true;
                    break;
            }
        }
    }

    private void handleManualTollCrossing() {
        System.out.println("----------------- MANUAL TOLL BOOTH CROSSING -----------------");
        String plate = readStringInput("Enter Vehicle Plate Number: ").toUpperCase();
        Vehicle v = plazaManager.getVehicleRegistry().findVehicle(plate);
        if (v == null) {
            System.out.println("[ERROR] Vehicle is not registered in the system.");
            return;
        }

        double fee = plazaManager.getTollCalculator().calculateToll(v);
        System.out.printf("Vehicle Details : %s%n", v.toString());
        System.out.printf("Toll Fee Due    : Rs. %.2f (Off-Peak: Rs. %.2f | Peak-Hour: Rs. %.2f | Express: Rs. %.2f)%n",
                fee,
                plazaManager.calculateTollForTier(v, StandardTollCalculator.TIER_OFF_PEAK),
                plazaManager.calculateTollForTier(v, StandardTollCalculator.TIER_PEAK_HOUR),
                plazaManager.calculateTollForTier(v, StandardTollCalculator.TIER_EXPRESS_FASTAG));

        boolean confirm = readBooleanInput("Proceed with automatic FASTag deduction and receipt generation? (yes/no): ");
        if (!confirm) {
            System.out.println("Crossing cancelled.");
            return;
        }

        try {
            Receipt receipt = plazaManager.processManualCrossing(plate, "BOOTH-MANUAL");
            System.out.println("\n[BARRIER OPEN] Transaction Successful! Official Receipt Generated:");
            System.out.println(receipt.toString());
            System.out.printf("Receipt file saved permanently to: data/receipts/%s.txt%n", receipt.getReceiptNumber());
        } catch (VehicleBlacklistedException e) {
            System.err.println("\n**************************************************************");
            System.err.println("SECURITY ALERT: " + e.getMessage());
            System.err.println("The vehicle has been detained at the toll barrier!");
            System.err.println("**************************************************************");
        } catch (InsufficientBalanceException e) {
            System.err.println("\n[TRANSACTION DECLINED] " + e.getMessage());
            System.err.println("Please recharge the wallet before the toll barrier opens.");
        } catch (Exception e) {
            System.err.println("[ERROR] " + e.getMessage());
        }
    }

    private void handleBlacklistMenu() {
        boolean back = false;
        while (!back) {
            System.out.println("\n----------------- VEHICLE BLACKLIST MANAGEMENT ---------------");
            System.out.println("  1. View All Blacklisted Vehicles (Iterator)");
            System.out.println("  2. Add Vehicle to Blacklist");
            System.out.println("  3. Remove Vehicle from Blacklist");
            System.out.println("  4. View Sorted Blacklist Audit (TreeMap)");
            System.out.println("  0. Back to Main Menu");
            int sub = readIntInput("Select an option (0-4): ", 0, 4);

            switch (sub) {
                case 1:
                    plazaManager.getBlacklistManager().displayAllBlacklisted();
                    break;
                case 2: {
                    String plate = readStringInput("Enter Plate Number to Blacklist: ").toUpperCase();
                    String reason = readStringInput("Enter Reason for Blacklisting: ");
                    plazaManager.getBlacklistManager().addBlacklist(plate, reason);
                    plazaManager.saveAllData();
                    System.out.printf("[SUCCESS] Vehicle [%s] added to security blacklist.%n", plate);
                    break;
                }
                case 3: {
                    String plate = readStringInput("Enter Plate Number to Un-blacklist: ").toUpperCase();
                    boolean removed = plazaManager.getBlacklistManager().removeBlacklist(plate);
                    if (removed) {
                        plazaManager.saveAllData();
                        System.out.printf("[SUCCESS] Vehicle [%s] removed from blacklist.%n", plate);
                    } else {
                        System.out.printf("[NOT FOUND] Vehicle [%s] was not on the blacklist.%n", plate);
                    }
                    break;
                }
                case 4:
                    plazaManager.getBlacklistManager().displaySortedBlacklist();
                    break;
                case 0:
                    back = true;
                    break;
            }
        }
    }

    private void handleLaneSimulation() {
        System.out.println("----------- MULTITHREADED MULTI-LANE TOLL SIMULATION ----------");
        System.out.println("Demonstrates: Thread, Runnable, wait(), notifyAll(), Priorities,");
        System.out.println("              PriorityQueue for emergency vehicles, and StringBuffer log.");
        int lanes = readIntInput("Enter number of parallel toll lanes to operate (1-4): ", 1, 4);
        int vehicles = readIntInput("Enter number of incoming vehicles to simulate (3-20): ", 3, 20);

        plazaManager.getSimulationManager().runSimulation(lanes, vehicles);
        System.out.println("Thread Lifecycle Trace:");
        plazaManager.getSimulationManager().getLastLifecycleTrace().forEach(t -> System.out.println("  " + t));
        System.out.println("Thread-Safe StringBuffer Simulation Audit Log:");
        System.out.print(plazaManager.getSimulationManager().getSimulationAuditLog());
        plazaManager.saveAllData();
    }

    private void handleAnalyticsDashboard() {
        TollAnalytics analytics = plazaManager.getAnalytics();
        analytics.printAnalyticsDashboard();
    }

    private void handleTransactionAudit() {
        boolean back = false;
        while (!back) {
            List<Transaction> txns = plazaManager.getWalletManager().getAllTransactions();
            System.out.println("\n----------------- TRANSACTION AUDIT & TRAVERSAL --------------");
            System.out.println("  1. Forward Traversal [Chronological] (ListIterator.next)");
            System.out.println("  2. Reverse Traversal [Newest First] (ListIterator.previous)");
            System.out.println("  3. Sort by Transaction Amount (TollAmountComparator - Descending)");
            System.out.println("  4. Filter History by Vehicle Plate (Iterator)");
            System.out.println("  5. Paginated Transaction View (Stream skip/limit)");
            System.out.println("  6. Filter High-Value / Failed Transactions (TransactionFilter Lambda)");
            System.out.println("  0. Back to Main Menu");
            int sub = readIntInput("Select an option (0-6): ", 0, 6);

            switch (sub) {
                case 1:
                    TransactionHistoryViewer.displayForward(txns);
                    break;
                case 2:
                    TransactionHistoryViewer.displayBackward(txns);
                    break;
                case 3:
                    Collections.sort(txns, new TollAmountComparator(true));
                    System.out.println("==========================================================================================");
                    System.out.println("         TRANSACTIONS SORTED BY AMOUNT DESCENDING (TollAmountComparator)                  ");
                    System.out.println("==========================================================================================");
                    int i = 1;
                    for (Transaction t : txns) {
                        System.out.printf("%2d. %s%n", i++, t.toString());
                    }
                    break;
                case 4: {
                    String plate = readStringInput("Enter Vehicle Plate: ");
                    TransactionHistoryViewer.displayByVehicle(txns, plate);
                    break;
                }
                case 5: {
                    int page = readIntInput("Enter Page Number (>= 1): ", 1, 100);
                    int size = readIntInput("Enter Page Size (1-20): ", 1, 20);
                    TransactionHistoryViewer.displayPaginated(txns, page, size);
                    break;
                }
                case 6: {
                    double minAmt = readDoubleInput("Minimum Amount Filter (Rs., 0 for all): ", 0.0, 100000.0);
                    TollAnalytics.TransactionFilter minFilter = t -> t.getAmount() >= minAmt;
                    TollAnalytics.TransactionFilter tollSuccess = t ->
                            Transaction.TYPE_TOLL.equals(t.getType()) && Transaction.STATUS_SUCCESS.equals(t.getStatus());
                    TransactionHistoryViewer.displayFiltered(txns, tollSuccess.and(minFilter),
                            "SUCCESSFUL TOLLS >= Rs. " + String.format("%.2f", minAmt));
                    break;
                }
                case 0:
                    back = true;
                    break;
            }
        }
    }

    private void handleFileStorageInspection() {
        plazaManager.getFileStorageManager().printStorageStatus();
        plazaManager.getReceiptGenerator().displayAllReceipts();

        File dir = new File(plazaManager.getFileStorageManager().getReceiptsDirPath());
        File[] files = dir.listFiles((d, name) -> name.endsWith(".txt"));
        System.out.println("\nPhysical Receipt Files on Disk (" + (files != null ? files.length : 0) + " files):");
        if (files != null && files.length > 0) {
            for (File f : files) {
                System.out.printf("  - %-20s (%d bytes)%n", f.getName(), f.length());
            }
        } else {
            System.out.println("  (No receipt files currently generated on disk)");
        }
    }

    private void handleSeedDemoData() {
        boolean confirm = readBooleanInput("Reset and seed fresh academic demo data? (yes/no): ");
        if (confirm) {
            plazaManager.getVehicleRegistry().clear();
            plazaManager.getWalletManager().clear();
            plazaManager.seedDemoDataIfEmpty();
            System.out.println("[SUCCESS] Demo data re-initialized successfully!");
        }
    }

    private void handleAdvancedAnalyticsAndConcurrency() {
        System.out.println("--- ADVANCED STREAM REPORTS, 2D MATRICES & MULTITHREADED AUDIT BATCH ---");
        System.out.println("  1. Executive Stream Summary (Top-5, Frequent Vehicles, Daily TreeMap)");
        System.out.println("  2. 2D Tariff Schedule Grid & Lane x Category Collection Matrix");
        System.out.println("  3. Run Multithreaded Background Audit Report Batch (wait/notify + StringBuffer)");
        System.out.println("  0. Back");
        int sub = readIntInput("Select (0-3): ", 0, 3);
        switch (sub) {
            case 1 -> {
                TollAnalytics analytics = plazaManager.getAnalytics();
                System.out.println(analytics.buildExecutiveSummaryReport());
                List<String> flagged = Vehicle.auditNonStandardPlates(plazaManager.getVehicleRegistry().getAllVehicles());
                System.out.println("\nNon-Standard RTO Plate Audit: " + (flagged.isEmpty() ? "All clean" : flagged));
            }
            case 2 -> {
                if (plazaManager.getTollCalculator() instanceof StandardTollCalculator calc) {
                    System.out.println(calc.formatTariffGridReport());
                }
                System.out.println("\n" + plazaManager.getAnalytics().formatCollectionMatrixReport());
            }
            case 3 -> {
                LaneSimulationManager.ConcurrencyRunSummary summary = plazaManager.runBackgroundAuditReports();
                System.out.println("Completed Background Report Jobs: " + summary.jobsCompleted());
                System.out.println("Thread Lifecycle Trace:");
                summary.threadLifecycleTrace().forEach(l -> System.out.println("  " + l));
                System.out.println("Generated Report Files:");
                summary.reportFilesGenerated().forEach(p -> System.out.println("  - " + p));
                System.out.println("Thread-Safe StringBuffer Audit Log:\n" + summary.auditLog());
            }
        }
    }

    private void handleCsvAndBinaryPersistence() {
        System.out.println("--- CSV & BINARY BYTE-STREAM PERSISTENCE (Member 1, 2 & 4) ---");
        System.out.println("Recent Transactions Window (ArrayDeque): "
                + plazaManager.getWalletManager().getRecentTransactionsNewestFirst().size());
        System.out.println("  1. Export All Transactions to CSV");
        System.out.println("  2. Export Only SUCCESS Toll Transactions to CSV (Lambda Filter)");
        System.out.println("  3. Import & Validate CSV Transactions (try-catch-finally + CsvImportException)");
        System.out.println("  4. Byte-Stream Backup with CRC32 Verification (vehicles.txt & transactions.txt)");
        System.out.println("  5. Binary Snapshot Write & Read Back (DataOutputStream / DataInputStream)");
        System.out.println("  0. Back");
        int sub = readIntInput("Select (0-5): ", 0, 5);
        String exportsDir = plazaManager.getFileStorageManager().getExportsDirPath();
        String backupsDir = plazaManager.getFileStorageManager().getBackupsDirPath();
        try {
            switch (sub) {
                case 1 -> {
                    String path = exportsDir + File.separator + "transactions_all.csv";
                    int cnt = plazaManager.getTransactionFileManager().exportToCsv(
                            plazaManager.getWalletManager().getAllTransactions(), null, path);
                    System.out.printf("[SUCCESS] Exported %d transactions to %s%n", cnt, path);
                }
                case 2 -> {
                    String path = exportsDir + File.separator + "transactions_toll_success.csv";
                    int cnt = plazaManager.getTransactionFileManager().exportToCsv(
                            plazaManager.getWalletManager().getAllTransactions(),
                            t -> Transaction.TYPE_TOLL.equals(t.getType()) && Transaction.STATUS_SUCCESS.equals(t.getStatus()),
                            path);
                    System.out.printf("[SUCCESS] Exported %d successful toll transactions to %s%n", cnt, path);
                }
                case 3 -> {
                    String def = exportsDir + File.separator + "transactions_all.csv";
                    System.out.print("Enter CSV file path (Enter for " + def + "): ");
                    String inputPath = scanner.nextLine().trim();
                    String target = inputPath.isEmpty() ? def : inputPath;
                    var summary = plazaManager.getTransactionFileManager()
                            .importAndMergeFromCsv(target, plazaManager.getWalletManager());
                    var report = summary.report();
                    System.out.printf("Rows: %d | Valid: %d | Invalid: %d | Merged: %d | Duplicates Skipped: %d%n",
                            report.totalRowsRead(), report.validTransactions().size(),
                            report.invalidRecords().size(), summary.mergedIntoSystemCount(),
                            summary.skippedDuplicatesCount());
                    if (!report.invalidRecords().isEmpty()) {
                        System.out.println("Invalid CSV Rows:");
                        report.invalidRecords().forEach(issue -> System.out.println("  ! " + issue));
                    }
                }
                case 4 -> {
                    var vRes = plazaManager.backupDataFileWithVerification(
                            plazaManager.getFileStorageManager().getVehiclesFilePath(),
                            backupsDir + File.separator + "vehicles.txt.bak");
                    var tRes = plazaManager.backupDataFileWithVerification(
                            plazaManager.getFileStorageManager().getTransactionsFilePath(),
                            backupsDir + File.separator + "transactions.txt.bak");
                    System.out.println("  " + vRes);
                    System.out.println("  " + tRes);
                }
                case 5 -> {
                    String bin = backupsDir + File.separator + "transactions_snapshot.bin";
                    int wrote = plazaManager.getTransactionFileManager().writeBinarySnapshot(
                            plazaManager.getWalletManager().getAllTransactions(), bin);
                    List<Transaction> readBack = plazaManager.getTransactionFileManager().readBinarySnapshot(bin);
                    System.out.printf("[SUCCESS] Binary Snapshot: Wrote %d, Read Back %d records (%s)%n",
                            wrote, readBack.size(), bin);
                }
            }
        } catch (TransactionFileManager.CsvImportException e) {
            System.err.println("[CSV IMPORT ERROR] " + e.getMessage());
        } catch (IOException e) {
            System.err.println("[I/O ERROR] " + e.getMessage());
        }
    }

    private void handleJdbcIntegration() {
        plazaManager.loadDatabaseConfig(DBConnection.DEFAULT_CONFIG_PATH);
        var status = plazaManager.checkDatabaseHealth();
        System.out.println("--- JDBC / MYSQL INTEGRATION ---");
        System.out.println("  Config Source : " + plazaManager.getDbConfigSource());
        System.out.println("  Driver Loaded : " + status.driverPresent());
        System.out.println("  Connected     : " + status.connected());
        System.out.println("  Status        : " + status.message());
        System.out.println("  1. Enter Runtime Credentials");
        System.out.println("  2. Sync Local -> DB");
        System.out.println("  3. Sync DB -> Local");
        System.out.println("  4. Lookup Vehicle, Wallet, Blacklist & Txns in MySQL");
        System.out.println("  5. Run Parameterized SQL Category & Joined Overview Reports");
        System.out.println("  0. Back");
        int sub = readIntInput("Select (0-5): ", 0, 5);
        try {
            switch (sub) {
                case 1 -> {
                    System.out.print("JDBC URL (Enter for current): ");
                    String url = scanner.nextLine().trim();
                    String user = readStringInput("DB Username: ");
                    System.out.print("DB Password: ");
                    plazaManager.applyDatabaseCredentials(
                            url.isEmpty() ? plazaManager.getDbUrl() : url, user, scanner.nextLine());
                    System.out.println("Updated runtime credentials.");
                }
                case 2 -> System.out.println("[SYNC LOCAL -> DB] " + plazaManager.syncLocalToDatabase());
                case 3 -> System.out.println("[SYNC DB -> LOCAL] " + plazaManager.syncDatabaseToLocal());
                case 4 -> {
                    String plate = readStringInput("Enter Vehicle Plate: ").toUpperCase();
                    Vehicle v = plazaManager.lookupVehicleInDb(plate);
                    Wallet w = plazaManager.lookupWalletInDb(plate);
                    boolean bl = plazaManager.isBlacklistedInDb(plate);
                    System.out.println("  Vehicle   : " + (v != null ? v : "Not found"));
                    System.out.println("  Wallet    : " + (w != null ? w : "Not found"));
                    System.out.println("  Blacklist : " + (bl ? "YES (" + plazaManager.getBlacklistReasonFromDb(plate) + ")" : "CLEAN"));
                    if (w != null) {
                        System.out.println("  DB Txns   : " + plazaManager.fetchTransactionsByWalletFromDb(w.getWalletId()).size());
                    }
                }
                case 5 -> {
                    System.out.println("SQL Category Aggregation (PreparedStatement):");
                    plazaManager.fetchDatabaseCategoryReport("SUCCESS", 0.0).values()
                            .forEach(r -> System.out.println("  " + r));
                    System.out.println("SQL Joined Vehicle-Wallet-Blacklist Overview:");
                    plazaManager.fetchJoinedVehicleWalletOverview("ALL")
                            .forEach(r -> System.out.println("  " + r));
                }
            }
        } catch (DBConnection.TollDataAccessException e) {
            System.err.println("[JDBC GRACEFUL FALLBACK] " + e.getMessage());
        }
    }

    private String readStringInput(String prompt) {
        System.out.print(prompt);
        String line = scanner.nextLine();
        while (line == null || line.trim().isEmpty()) {
            System.out.print("Input cannot be empty. " + prompt);
            line = scanner.nextLine();
        }
        return line.trim();
    }

    private int readIntInput(String prompt, int min, int max) {
        while (true) {
            System.out.print(prompt);
            String line = scanner.nextLine();
            try {
                int val = Integer.parseInt(line.trim());
                if (val >= min && val <= max) {
                    return val;
                }
                System.out.printf("Please enter a valid integer between %d and %d.%n", min, max);
            } catch (NumberFormatException e) {
                System.out.println("Invalid numeric input. Please enter an integer.");
            }
        }
    }

    private double readDoubleInput(String prompt, double min, double max) {
        while (true) {
            System.out.print(prompt);
            String line = scanner.nextLine();
            try {
                double val = Double.parseDouble(line.trim());
                if (Double.isFinite(val) && val >= min && val <= max) {
                    return val;
                }
                System.out.printf("Please enter a valid number between %.2f and %.2f.%n", min, max);
            } catch (NumberFormatException e) {
                System.out.println("Invalid numeric input. Please enter a valid decimal number.");
            }
        }
    }

    private boolean readBooleanInput(String prompt) {
        while (true) {
            System.out.print(prompt);
            String line = scanner.nextLine().trim().toLowerCase();
            if (line.equals("yes") || line.equals("y") || line.equals("true")) {
                return true;
            }
            if (line.equals("no") || line.equals("n") || line.equals("false")) {
                return false;
            }
            System.out.println("Please enter 'yes' or 'no'.");
        }
    }
}
