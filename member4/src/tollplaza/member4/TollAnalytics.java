package tollplaza.member4;

import tollplaza.member2.Transaction;

import java.time.LocalDate;
import java.util.*;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.util.stream.Stream;


public class TollAnalytics {

    private static final String[] LANE_BUCKETS = {"LANE-01", "LANE-02", "LANE-03", "BOOTH-MANUAL"};
    private static final String[] CORE_CATEGORIES = {"CAR", "BIKE", "TRUCK", "EV_CAR"};

    /** Composable @FunctionalInterface for transaction predicates (reused from TransactionFilter). */
    @FunctionalInterface
    public interface TransactionFilter extends Predicate<Transaction> {
        @Override
        boolean test(Transaction transaction);

        default TransactionFilter and(TransactionFilter other) {
            return t -> test(t) && other.test(t);
        }

        default TransactionFilter or(TransactionFilter other) {
            return t -> test(t) || other.test(t);
        }

        @Override
        default TransactionFilter negate() {
            return t -> !test(t);
        }
    }

    private final List<Transaction> transactions;

    public TollAnalytics(List<Transaction> transactions) {
        this.transactions = (transactions != null) ? transactions : new ArrayList<>();
    }

    private Stream<Transaction> successfulTolls() {
        return transactions.stream()
                .filter(t -> Transaction.TYPE_TOLL.equals(t.getType()) && Transaction.STATUS_SUCCESS.equals(t.getStatus()));
    }

  
    public double getTotalTollRevenue() {
        return transactions.stream()
                .filter(t -> Transaction.TYPE_TOLL.equals(t.getType()))
                .filter(t -> Transaction.STATUS_SUCCESS.equals(t.getStatus()))
                .mapToDouble(Transaction::getAmount)
                .sum();
    }

    public double getTotalRechargeVolume() {
        return transactions.stream()
                .filter(t -> Transaction.TYPE_RECHARGE.equals(t.getType()))
                .filter(t -> Transaction.STATUS_SUCCESS.equals(t.getStatus()))
                .mapToDouble(Transaction::getAmount)
                .sum();
    }

   
    public long getSuccessfulTollCount() {
        return transactions.stream()
                .filter(t -> Transaction.TYPE_TOLL.equals(t.getType()))
                .filter(t -> Transaction.STATUS_SUCCESS.equals(t.getStatus()))
                .count();
    }

  
    public long getFailedTransactionCount() {
        return transactions.stream()
                .filter(t -> Transaction.STATUS_FAILED.equals(t.getStatus()))
                .count();
    }

   
    public Map<String, Double> getRevenueByCategory() {
        return transactions.stream()
                .filter(t -> Transaction.TYPE_TOLL.equals(t.getType()))
                .filter(t -> Transaction.STATUS_SUCCESS.equals(t.getStatus()))
                .collect(Collectors.groupingBy(
                        Transaction::getVehicleCategory,
                        Collectors.summingDouble(Transaction::getAmount)
                ));
    }

  
    public Map<String, Long> getVehicleCountByCategory() {
        return transactions.stream()
                .filter(t -> Transaction.TYPE_TOLL.equals(t.getType()))
                .filter(t -> Transaction.STATUS_SUCCESS.equals(t.getStatus()))
                .collect(Collectors.groupingBy(
                        Transaction::getVehicleCategory,
                        Collectors.counting()
                ));
    }

   
    public double getAverageTollFee() {
        return transactions.stream()
                .filter(t -> Transaction.TYPE_TOLL.equals(t.getType()))
                .filter(t -> Transaction.STATUS_SUCCESS.equals(t.getStatus()))
                .mapToDouble(Transaction::getAmount)
                .average()
                .orElse(0.0);
    }

  
    public double getMaxTollFee() {
        return transactions.stream()
                .filter(t -> Transaction.TYPE_TOLL.equals(t.getType()))
                .filter(t -> Transaction.STATUS_SUCCESS.equals(t.getStatus()))
                .mapToDouble(Transaction::getAmount)
                .max()
                .orElse(0.0);
    }

   
    public void printAnalyticsDashboard() {
        System.out.println("==========================================================================================");
        System.out.println("                     HIGHWAY TOLL ANALYTICS DASHBOARD (STREAM API)                        ");
        System.out.println("==========================================================================================");
        System.out.printf("  Total Toll Revenue Collected : Rs. %10.2f%n", getTotalTollRevenue());
        System.out.printf("  Total Wallet Recharges       : Rs. %10.2f%n", getTotalRechargeVolume());
        System.out.printf("  Successful Toll Crossings    : %10d%n", getSuccessfulTollCount());
        System.out.printf("  Failed Transaction Attempts  : %10d%n", getFailedTransactionCount());
        System.out.printf("  Average Toll per Vehicle     : Rs. %10.2f%n", getAverageTollFee());
        System.out.printf("  Highest Single Toll Charged  : Rs. %10.2f%n", getMaxTollFee());

        System.out.println("------------------------------------------------------------------------------------------");
        System.out.println("  REVENUE BREAKDOWN BY VEHICLE CATEGORY (Collectors.groupingBy):");
        Map<String, Double> revMap = getRevenueByCategory();
        Map<String, Long> countMap = getVehicleCountByCategory();

        if (revMap.isEmpty()) {
            System.out.println("  No toll payment data recorded yet.");
        } else {
            revMap.forEach((category, revenue) -> {
                long count = countMap.getOrDefault(category, 0L);
                System.out.printf("   - %-8s : %3d vehicles | Revenue: Rs. %8.2f%n", category, count, revenue);
            });
        }
        System.out.println("==========================================================================================");
    }

    public List<Transaction> filterBy(TransactionFilter filter) {
        return filter == null ? List.of() : transactions.stream().filter(filter).toList();
    }

    public List<Transaction> filterTransactions(Predicate<? super Transaction> filter) {
        return filter == null ? List.of() : transactions.stream().filter(filter).toList();
    }

    public Optional<Transaction> getHighestSingleTollTransaction() {
        return successfulTolls().max(Comparator.comparingDouble(Transaction::getAmount));
    }

    public List<Transaction> getTopNHighestTollTransactions(int n) {
        if (n <= 0) return List.of();
        return successfulTolls()
                .sorted(Comparator.comparingDouble(Transaction::getAmount).reversed()
                        .thenComparing(Transaction::getTimestamp, Comparator.reverseOrder()))
                .limit(n).toList();
    }

    public List<Transaction> getPaginatedTransactions(int pageNumber, int pageSize) {
        if (pageNumber < 1 || pageSize < 1) return List.of();
        return transactions.stream().sorted().skip((long) (pageNumber - 1) * pageSize).limit(pageSize).toList();
    }

    public Set<String> getDistinctProcessedPlates() {
        return transactions.stream().map(Transaction::getVehiclePlate)
                .filter(p -> p != null && !p.isEmpty()).distinct()
                .collect(Collectors.toCollection(LinkedHashSet::new));
    }

    public Map<String, Long> getMostFrequentVehicles(int topN) {
        if (topN <= 0) return Map.of();
        return transactions.stream().filter(t -> Transaction.TYPE_TOLL.equals(t.getType()))
                .collect(Collectors.groupingBy(Transaction::getVehiclePlate, Collectors.counting()))
                .entrySet().stream()
                .sorted(Map.Entry.<String, Long>comparingByValue().reversed().thenComparing(Map.Entry.comparingByKey()))
                .limit(topN)
                .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue, (a, b) -> a, LinkedHashMap::new));
    }

    public Map<LocalDate, DailySummary> getDailyTransactionSummary() {
        Map<LocalDate, DailySummary> summaryMap = new TreeMap<>();
        transactions.stream()
                .collect(Collectors.groupingBy(t -> t.getTimestamp().toLocalDate(), TreeMap::new, Collectors.toList()))
                .forEach((date, list) -> {
                    long tollCount = list.stream()
                            .filter(t -> Transaction.TYPE_TOLL.equals(t.getType()) && Transaction.STATUS_SUCCESS.equals(t.getStatus())).count();
                    double tollRev = sumByType(list, Transaction.TYPE_TOLL);
                    double recRev = sumByType(list, Transaction.TYPE_RECHARGE);
                    summaryMap.put(date, new DailySummary(date, list.size(), tollCount, tollRev, recRev));
                });
        return summaryMap;
    }

    private double sumByType(List<Transaction> list, String type) {
        return list.stream()
                .filter(t -> type.equals(t.getType()) && Transaction.STATUS_SUCCESS.equals(t.getStatus()))
                .mapToDouble(Transaction::getAmount).sum();
    }

    public Map<Boolean, List<Transaction>> partitionByPaymentStatus() {
        return transactions.stream().collect(Collectors.partitioningBy(t -> Transaction.STATUS_SUCCESS.equals(t.getStatus())));
    }

    public double[][] computeLaneCategoryRevenueMatrix() {
        double[][] rev = new double[LANE_BUCKETS.length][CORE_CATEGORIES.length];
        populateMatrices(rev, null);
        return rev;
    }

    public int[][] computeLaneCategoryCountMatrix() {
        int[][] cnt = new int[LANE_BUCKETS.length][CORE_CATEGORIES.length];
        populateMatrices(null, cnt);
        return cnt;
    }

    private void populateMatrices(double[][] rev, int[][] cnt) {
        successfulTolls().forEach(t -> {
            int laneIdx = resolveLaneBucketIndex(t.getRemarks());
            int catIdx = resolveCoreCategoryIndex(t.getVehicleCategory());
            if (catIdx >= 0) {
                if (rev != null) rev[laneIdx][catIdx] += t.getAmount();
                if (cnt != null) cnt[laneIdx][catIdx]++;
            }
        });
    }

    private int resolveLaneBucketIndex(String remarks) {
        if (remarks == null) return 3;
        String upper = remarks.toUpperCase();
        for (int i = 0; i < LANE_BUCKETS.length; i++) if (upper.contains(LANE_BUCKETS[i])) return i;
        return 3;
    }

    private int resolveCoreCategoryIndex(String category) {
        if (category == null) return -1;
        for (int i = 0; i < CORE_CATEGORIES.length; i++) if (CORE_CATEGORIES[i].equalsIgnoreCase(category)) return i;
        return -1;
    }

    public String formatCollectionMatrixReport() {
        double[][] rev = new double[LANE_BUCKETS.length][CORE_CATEGORIES.length];
        int[][] cnt = new int[LANE_BUCKETS.length][CORE_CATEGORIES.length];
        populateMatrices(rev, cnt);

        String bar = "=".repeat(110) + "\n";
        StringBuilder sb = new StringBuilder(bar)
                .append("                LANE x CATEGORY COLLECTION MATRIX (2D Arrays: Revenue & Count)                  \n")
                .append(bar)
                .append(String.format("  %-14s | %-18s | %-18s | %-18s | %-18s | %-10s\n",
                        "Lane", "CAR (Cnt / Rs.)", "BIKE (Cnt / Rs.)", "TRUCK (Cnt / Rs.)", "EV_CAR (Cnt / Rs.)", "Row Total"))
                .append("-".repeat(110)).append('\n');

        double grandTotal = 0.0;
        for (int r = 0; r < LANE_BUCKETS.length; r++) {
            double rowTotal = rev[r][0] + rev[r][1] + rev[r][2] + rev[r][3];
            grandTotal += rowTotal;
            sb.append(String.format("  %-14s | %2d / Rs.%9.2f | %2d / Rs.%9.2f | %2d / Rs.%9.2f | %2d / Rs.%9.2f | Rs.%8.2f\n",
                    LANE_BUCKETS[r], cnt[r][0], rev[r][0], cnt[r][1], rev[r][1],
                    cnt[r][2], rev[r][2], cnt[r][3], rev[r][3], rowTotal));
        }
        return sb.append("-".repeat(110)).append('\n')
                .append(String.format("  Grand Total Across Matrix Lanes: Rs. %.2f\n", grandTotal))
                .append(bar).toString().stripTrailing();
    }

    public String buildExecutiveSummaryReport() {
        String bar = "=".repeat(90) + "\n";
        String sep = "-".repeat(90) + "\n";
        StringBuilder sb = new StringBuilder(bar)
                .append("               ADVANCED STREAM ANALYTICS & DAILY SUMMARY REPORT                         \n").append(bar);

        getHighestSingleTollTransaction().ifPresentOrElse(
                h -> sb.append(String.format("  Highest Single Toll : Rs. %.2f | Plate: %s | Cat: %s | ID: %s%n",
                        h.getAmount(), h.getVehiclePlate(), h.getVehicleCategory(), h.getTransactionId())),
                () -> sb.append("  Highest Single Toll : None recorded yet.\n"));

        Set<String> plates = getDistinctProcessedPlates();
        Map<Boolean, List<Transaction>> parts = partitionByPaymentStatus();
        sb.append(String.format("  Distinct Plates Seen: %d %s%n", plates.size(), plates))
          .append(String.format("  Payment Split       : %d SUCCESS | %d FAILED%n",
                  parts.getOrDefault(true, List.of()).size(), parts.getOrDefault(false, List.of()).size()))
          .append(sep).append("  TOP 5 HIGHEST TOLL TRANSACTIONS:\n");

        List<Transaction> top5 = getTopNHighestTollTransactions(5);
        if (top5.isEmpty()) sb.append("   (No toll transactions found)\n");
        else for (int i = 0; i < top5.size(); i++) sb.append(String.format("   %d. %s%n", i + 1, top5.get(i)));

        sb.append(sep).append("  MOST FREQUENT VEHICLES (TOLL CROSSINGS):\n");
        Map<String, Long> freq = getMostFrequentVehicles(5);
        if (freq.isEmpty()) sb.append("   (No crossings recorded)\n");
        else freq.forEach((p, c) -> sb.append(String.format("   - %-12s : %d crossing(s)%n", p, c)));

        sb.append(sep).append("  DAILY TRANSACTION SUMMARY (Chronological TreeMap):\n");
        Map<LocalDate, DailySummary> daily = getDailyTransactionSummary();
        if (daily.isEmpty()) sb.append("   (No daily data available)\n");
        else daily.values().forEach(d -> sb.append("   ").append(d).append('\n'));
        return sb.append(bar).toString().stripTrailing();
    }

    public record DailySummary(LocalDate date, long totalTransactions, long successfulTollCrossings,
                               double totalTollRevenue, double totalRechargeAmount) {
        @Override
        public String toString() {
            return String.format("%s | Txns: %3d | Toll Crossings: %3d | Toll Rev: Rs. %8.2f | Recharges: Rs. %8.2f",
                    date, totalTransactions, successfulTollCrossings, totalTollRevenue, totalRechargeAmount);
        }
    }
}
