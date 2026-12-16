package tollplaza.member3;

import tollplaza.member1.BlacklistManager;
import tollplaza.member1.Vehicle;
import tollplaza.member2.*;

import java.time.LocalDateTime;
import java.util.concurrent.atomic.AtomicLong;


public class TollBoothLane_Updated implements Runnable {

    private static final AtomicLong FAILED_TXN_SEQ = new AtomicLong(1);

    private final String laneId;
    private final String laneName;
    private final LaneQueue sharedQueue;
    private final TollCalculatable tollCalculator;
    private final PaymentProcessor paymentProcessor;
    private final WalletManager walletManager;
    private final BlacklistManager blacklistManager;
    private final TransactionFileManager txnFileManager;

    private double totalTollCollected;
    private int vehiclesProcessedCount;
    private volatile boolean running;

    public TollBoothLane_Updated(String laneId, String laneName, LaneQueue sharedQueue,
                         TollCalculatable tollCalculator, PaymentProcessor paymentProcessor,
                         WalletManager walletManager, BlacklistManager blacklistManager,
                         TransactionFileManager txnFileManager) {
        this.laneId = laneId;
        this.laneName = laneName;
        this.sharedQueue = sharedQueue;
        this.tollCalculator = tollCalculator;
        this.paymentProcessor = paymentProcessor;
        this.walletManager = walletManager;
        this.blacklistManager = blacklistManager;
        this.txnFileManager = txnFileManager;
        this.totalTollCollected = 0.0;
        this.vehiclesProcessedCount = 0;
        this.running = true;
    }

    @Override
    public void run() {
        System.out.printf("[%s - %s] Lane operational on thread: %s%n",
                laneId, laneName, Thread.currentThread().getName());

        while (running && (sharedQueue.isOpen() || !sharedQueue.isEmpty())) {
            try {
                Vehicle vehicle = sharedQueue.dequeueVehicle();
                if (vehicle == null) {
                    continue; 
                }

                processVehicle(vehicle);

        
                Thread.sleep(300);

            } catch (InterruptedException e) {
           
                Thread.currentThread().interrupt();
                break;
            }
        }

        System.out.printf("[%s] Lane closed. Processed: %d vehicles | Collected: Rs. %.2f%n",
                laneId, vehiclesProcessedCount, totalTollCollected);
    }

    private void processVehicle(Vehicle vehicle) {
        String plate = vehicle.getPlateNumber();
        System.out.printf("[%s] Processing vehicle: %s (%s)...%n", laneId, plate, vehicle.getVehicleType());

        if (blacklistManager.isBlacklisted(plate)) {
            String reason = blacklistManager.getBlacklistReason(plate);
            VehicleBlacklistedException alert = new VehicleBlacklistedException(plate, reason);
            System.err.printf("  *** [%s ALARM] BARRIER LOCKED! %s ***%n", laneId, alert.getMessage());
            recordFailedAttempt(plate, "BLACKLISTED", vehicle.getVehicleType(), 0.0,
                    "Blacklisted at " + laneId + ": " + reason);
            return;
        }

        double toll = tollCalculator.calculateToll(vehicle);

        Wallet wallet = walletManager.getWallet(plate);
        if (wallet == null) {
            System.err.printf("  [%s WARNING] No FASTag wallet linked for %s! Cash manual collection required: Rs. %.2f%n",
                    laneId, plate, toll);
            return;
        }

        try {
            Transaction txn = paymentProcessor.processPayment(wallet, vehicle, toll, laneId);
            walletManager.recordTransaction(txn);
            if (txnFileManager != null) {
                txnFileManager.appendTransaction(txn);
            }

            synchronized (this) {
                totalTollCollected += toll;
                vehiclesProcessedCount++;
            }

            System.out.printf("  [%s SUCCESS] Toll Rs. %.2f deducted for %s. Wallet Balance: Rs. %.2f%n",
                    laneId, toll, plate, wallet.getBalance());

        } catch (InsufficientBalanceException | IllegalStateException ex) {
            System.err.printf("  [%s DECLINED] %s for vehicle %s! Barrier remains DOWN.%n",
                    laneId, ex.getMessage(), plate);
            recordFailedAttempt(plate, wallet.getWalletId(), vehicle.getVehicleType(), toll,
                    "Declined at " + laneId + ": " + ex.getMessage());
        }
    }

    private void recordFailedAttempt(String plate, String walletId, String category, double amount, String remarks) {
        String txnId = "TXN-FAIL-" + (System.currentTimeMillis() % 1000000) + "-" + FAILED_TXN_SEQ.incrementAndGet();
        Transaction failed = new Transaction(txnId, walletId, plate, category, amount,
                Transaction.TYPE_TOLL, Transaction.STATUS_FAILED, LocalDateTime.now(), remarks);
        walletManager.recordTransaction(failed);
        if (txnFileManager != null) {
            txnFileManager.appendTransaction(failed);
        }
    }

    public void stopLane() {
        this.running = false;
    }

    public String getLaneId() {
        return laneId;
    }

    public String getLaneName() {
        return laneName;
    }

    public synchronized double getTotalTollCollected() {
        return totalTollCollected;
    }

    public synchronized int getVehiclesProcessedCount() {
        return vehiclesProcessedCount;
    }
}
