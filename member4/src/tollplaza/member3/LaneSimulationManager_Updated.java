package tollplaza.member3;

import tollplaza.member1.BlacklistManager;
import tollplaza.member1.VehicleRegistry;
import tollplaza.member2.PaymentProcessor;
import tollplaza.member2.Transaction;
import tollplaza.member2.TransactionFileManager;
import tollplaza.member2.WalletManager;
import tollplaza.member4.TollAnalytics;

import java.io.*;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;


public class LaneSimulationManager_Updated {

    private static final DateTimeFormatter TS_FMT = DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss");

    private LaneQueue sharedQueue;
    private final List<TollBoothLane> lanes;
    private final List<Thread> laneThreads;
    private final VehicleRegistry vehicleRegistry;
    private final TollCalculatable tollCalculator;
    private final PaymentProcessor paymentProcessor;
    private final WalletManager walletManager;
    private final BlacklistManager blacklistManager;
    private final TransactionFileManager txnFileManager;
    private final List<String> lastLifecycleTrace = new ArrayList<>();
    private final StringBuffer simulationAuditLog = new StringBuffer();

    // Producer-consumer background report runner state (reused from ConcurrentAuditReportService)
    private final LinkedList<ReportJob> reportJobQueue = new LinkedList<>();
    private final Object reportQueueLock = new Object();
    private final StringBuffer reportAuditBuffer = new StringBuffer();
    private final AtomicInteger completedReportJobs = new AtomicInteger(0);
    private volatile boolean acceptingReportJobs = true;
    private volatile boolean reportShutdownRequested = false;

    public LaneSimulationManager_Updated(VehicleRegistry vehicleRegistry, TollCalculatable tollCalculator,
                                 PaymentProcessor paymentProcessor, WalletManager walletManager,
                                 BlacklistManager blacklistManager, TransactionFileManager txnFileManager) {
        this.sharedQueue = new LaneQueue(25);
        this.lanes = new ArrayList<>();
        this.laneThreads = new ArrayList<>();
        this.vehicleRegistry = vehicleRegistry;
        this.tollCalculator = tollCalculator;
        this.paymentProcessor = paymentProcessor;
        this.walletManager = walletManager;
        this.blacklistManager = blacklistManager;
        this.txnFileManager = txnFileManager;
    }

    public void runSimulation(int numberOfLanes, int vehiclesToSimulate) {
        System.out.println("==========================================================================================");
        System.out.printf("          STARTING MULTITHREADED TOLL SIMULATION (%d LANES, %d VEHICLES)           %n",
                numberOfLanes, vehiclesToSimulate);
        System.out.println("==========================================================================================");

        this.sharedQueue = new LaneQueue(25);
        lanes.clear();
        laneThreads.clear();
        lastLifecycleTrace.clear();
        simulationAuditLog.setLength(0);

        for (int i = 1; i <= numberOfLanes; i++) {
            String laneId = "LANE-0" + i;
            String laneName = (i == 1) ? "FASTag Express" : (i == 2 ? "Commercial Heavy" : "Standard Multi-Axle");
            TollBoothLane lane = new TollBoothLane(laneId, laneName, sharedQueue, tollCalculator,
                    paymentProcessor, walletManager, blacklistManager, txnFileManager);
            lanes.add(lane);

            Thread thread = new Thread(lane, "Thread-" + laneId);
            thread.setPriority(i == 1 ? Thread.MAX_PRIORITY : Thread.NORM_PRIORITY);
            lastLifecycleTrace.add(thread.getName() + " before start() -> " + thread.getState()
                    + " (Priority: " + thread.getPriority() + ")");
            laneThreads.add(thread);
            thread.start();
            lastLifecycleTrace.add(thread.getName() + " after start()  -> " + thread.getState());
            simulationAuditLog.append("Started ").append(thread.getName()).append(" [Priority ")
                    .append(thread.getPriority()).append("]\n");
        }

        VehicleArrivalSimulator simulator = new VehicleArrivalSimulator(sharedQueue, vehicleRegistry, vehiclesToSimulate);
        Thread simThread = new Thread(simulator, "Thread-ArrivalSimulator");
        simThread.setPriority(Thread.NORM_PRIORITY);
        lastLifecycleTrace.add(simThread.getName() + " before start() -> " + simThread.getState());
        simThread.start();

        try {
            simThread.join();
            lastLifecycleTrace.add(simThread.getName() + " after join()  -> " + simThread.getState());

            while (!sharedQueue.isEmpty()) {
                Thread.sleep(200);
            }

            sharedQueue.close();
            for (TollBoothLane lane : lanes) {
                lane.stopLane();
            }

            for (Thread t : laneThreads) {
                t.join(1000);
                lastLifecycleTrace.add(t.getName() + " after join()  -> " + t.getState());
            }
        } catch (InterruptedException e) {
            System.err.println("Simulation interrupted: " + e.getMessage());
            Thread.currentThread().interrupt();
        }
        simulationAuditLog.append("Completed simulation across ").append(lanes.size()).append(" lane thread(s).\n");

        System.out.println("==========================================================================================");
        System.out.println("                         SIMULATION SUMMARY REPORT                                        ");
        System.out.println("==========================================================================================");
        double grandTotal = 0.0;
        int totalVehicles = 0;
        for (TollBoothLane lane : lanes) {
            System.out.printf("  Lane: %-8s (%-20s) | Vehicles: %2d | Revenue: Rs. %8.2f%n",
                    lane.getLaneId(), lane.getLaneName(),
                    lane.getVehiclesProcessedCount(), lane.getTotalTollCollected());
            grandTotal += lane.getTotalTollCollected();
            totalVehicles += lane.getVehiclesProcessedCount();
        }
        System.out.println("------------------------------------------------------------------------------------------");
        System.out.printf("  TOTAL PROCESSED: %d vehicles | TOTAL REVENUE GENERATED: Rs. %.2f%n", totalVehicles, grandTotal);
        System.out.println("==========================================================================================");
    }

    public void submitReportJob(ReportJob job) {
        synchronized (reportQueueLock) {
            if (!acceptingReportJobs) return;
            reportJobQueue.addLast(job);
            appendReportAuditEvent("PRODUCER", "Queued report job: " + job.jobName());
            reportQueueLock.notify();
        }
    }

    /**
     * Runs multithreaded background report generation demonstrating Thread.State lifecycle,
     * thread priorities, synchronized wait/notify/notifyAll, AtomicInteger, and StringBuffer.
     */
    public ConcurrencyRunSummary runBackgroundReportBatch(List<Transaction> transactions, String reportsDir) {
        File dir = new File(reportsDir);
        if (!dir.exists()) dir.mkdirs();

        List<Transaction> snapshot = transactions != null ? new ArrayList<>(transactions) : List.of();
        synchronized (reportQueueLock) {
            reportJobQueue.clear();
            acceptingReportJobs = true;
            reportShutdownRequested = false;
        }
        reportAuditBuffer.setLength(0);
        completedReportJobs.set(0);

        List<String> lifecycleTrace = new ArrayList<>();
        List<String> generatedFiles = Collections.synchronizedList(new ArrayList<>());

        Thread worker = new Thread(() -> runReportWorkerLoop(snapshot, reportsDir, generatedFiles),
                "Thread-BgReportWorker");
        worker.setPriority(Thread.MIN_PRIORITY + 2);

        Thread alertMonitor = new Thread(() -> {
            long failedCount = snapshot.stream().filter(t -> Transaction.STATUS_FAILED.equals(t.getStatus())).count();
            appendReportAuditEvent(Thread.currentThread().getName(),
                    "Priority monitor checked failed payments: " + failedCount + " alert(s).");
            try {
                Thread.sleep(60);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }, "Thread-HighPriorityAlertMonitor");
        alertMonitor.setPriority(Thread.MAX_PRIORITY);

        lifecycleTrace.add(worker.getName() + " before start() -> State: " + worker.getState());
        lifecycleTrace.add(alertMonitor.getName() + " before start() -> State: " + alertMonitor.getState());

        alertMonitor.start();
        worker.start();
        lifecycleTrace.add(worker.getName() + " after start()  -> State: " + worker.getState()
                + " (Priority: " + worker.getPriority() + ")");

        submitReportJob(new ReportJob("STREAM_EXECUTIVE_SUMMARY", ReportType.STREAM_SUMMARY));
        submitReportJob(new ReportJob("TARIFF_AND_COLLECTION_MATRIX", ReportType.TARIFF_MATRIX));
        submitReportJob(new ReportJob("FAILED_TXN_AUDIT", ReportType.FAILED_AUDIT));

        try {
            Thread.sleep(100);
            lifecycleTrace.add(worker.getName() + " mid-batch      -> State: " + worker.getState());
            synchronized (reportQueueLock) {
                acceptingReportJobs = false;
                reportShutdownRequested = true;
                reportQueueLock.notifyAll();
            }
            alertMonitor.join(2000);
            worker.join(5000);
            if (worker.isAlive()) {
                worker.interrupt();
                worker.join(1000);
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            worker.interrupt();
            alertMonitor.interrupt();
        }

        lifecycleTrace.add(alertMonitor.getName() + " after join() -> State: " + alertMonitor.getState());
        lifecycleTrace.add(worker.getName() + " after join() -> State: " + worker.getState());
        return new ConcurrencyRunSummary(completedReportJobs.get(), generatedFiles,
                lifecycleTrace, reportAuditBuffer.toString());
    }

    private void runReportWorkerLoop(List<Transaction> snapshot, String reportsDir, List<String> generatedFiles) {
        String name = Thread.currentThread().getName();
        appendReportAuditEvent(name, "Started with priority=" + Thread.currentThread().getPriority());
        while (true) {
            ReportJob job;
            synchronized (reportQueueLock) {
                while (reportJobQueue.isEmpty() && !reportShutdownRequested) {
                    try {
                        reportQueueLock.wait(200);
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                        appendReportAuditEvent(name, "Interrupted cleanly while waiting.");
                        return;
                    }
                }
                if (reportJobQueue.isEmpty() && reportShutdownRequested) break;
                job = reportJobQueue.pollFirst();
            }
            if (job != null) {
                String path = executeReportJob(job, snapshot, reportsDir);
                generatedFiles.add(path);
                appendReportAuditEvent(name, "Completed [" + job.jobName() + "] -> " + path
                        + " (Total done=" + completedReportJobs.incrementAndGet() + ")");
                try {
                    Thread.sleep(80);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    break;
                }
            }
        }
        appendReportAuditEvent(name, "Worker exiting cleanly.");
    }

    private String executeReportJob(ReportJob job, List<Transaction> transactions, String reportsDir) {
        File file = new File(reportsDir, job.jobName().toLowerCase() + "_" + LocalDateTime.now().format(TS_FMT) + ".txt");
        TollAnalytics analytics = new TollAnalytics(transactions);
        String content = switch (job.type()) {
            case STREAM_SUMMARY -> analytics.buildExecutiveSummaryReport();
            case TARIFF_MATRIX -> {
                String tariff = (tollCalculator instanceof StandardTollCalculator calc)
                        ? calc.formatTariffGridReport()
                        : new StandardTollCalculator().formatTariffGridReport();
                yield tariff + "\n\n" + analytics.formatCollectionMatrixReport();
            }
            case FAILED_AUDIT -> buildFailedAuditReport(analytics);
        };
        try (PrintWriter pw = new PrintWriter(new BufferedWriter(new FileWriter(file, false)))) {
            pw.println(content);
        } catch (IOException e) {
            appendReportAuditEvent(Thread.currentThread().getName(), "Error writing report: " + e.getMessage());
        }
        return file.getPath();
    }

    private String buildFailedAuditReport(TollAnalytics analytics) {
        String bar = "=".repeat(90) + "\n";
        StringBuilder sb = new StringBuilder(bar)
                .append("                     FAILED TRANSACTION AUDIT REPORT                                      \n")
                .append(bar);
        List<Transaction> failed = analytics.filterTransactions(t -> Transaction.STATUS_FAILED.equals(t.getStatus()));
        if (failed.isEmpty()) {
            sb.append("  No failed transactions recorded.\n");
        } else {
            failed.forEach(t -> sb.append("  - ").append(t).append('\n'));
        }
        return sb.append(bar).toString().stripTrailing();
    }

    private void appendReportAuditEvent(String source, String message) {
        reportAuditBuffer.append(String.format("[%s] %-32s : %s%n",
                LocalDateTime.now().toLocalTime().withNano(0), source, message));
    }

    public List<String> getLastLifecycleTrace() {
        return new ArrayList<>(lastLifecycleTrace);
    }

    public String getSimulationAuditLog() {
        return simulationAuditLog.toString();
    }

    public enum ReportType { STREAM_SUMMARY, TARIFF_MATRIX, FAILED_AUDIT }
    public record ReportJob(String jobName, ReportType type) {}
    public record ConcurrencyRunSummary(int jobsCompleted, List<String> reportFilesGenerated,
                                        List<String> threadLifecycleTrace, String auditLog) {}
}
