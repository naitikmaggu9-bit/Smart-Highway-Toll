package tollplaza.member2;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Predicate;
import java.util.stream.Collectors;

public class WalletManager {

    private static final int RECENT_WINDOW_SIZE = 5;
    private static final AtomicLong RECHARGE_SEQUENCE = new AtomicLong(100);

    /**
     * Bounded generic container combining sorted TreeSet storage and an ArrayDeque recent-activity window.
     */
    public static class BoundedRecordContainer<T extends Comparable<? super T>> {
        private final NavigableSet<T> sortedRecords = new TreeSet<>();
        private final Deque<T> recentWindow = new ArrayDeque<>();
        private final int recentWindowCapacity;

        public BoundedRecordContainer(int recentWindowCapacity) {
            if (recentWindowCapacity <= 0) {
                throw new IllegalArgumentException("Window capacity must be positive.");
            }
            this.recentWindowCapacity = recentWindowCapacity;
        }

        public synchronized boolean add(T record) {
            if (record == null) return false;
            boolean added = sortedRecords.add(record);
            if (recentWindow.size() >= recentWindowCapacity) {
                recentWindow.removeFirst();
            }
            recentWindow.addLast(record);
            return added;
        }

        public synchronized int addAll(Iterable<? extends T> records) {
            int count = 0;
            if (records != null) {
                for (T r : records) {
                    if (add(r)) count++;
                }
            }
            return count;
        }

        public synchronized List<T> getSortedSnapshot() {
            return new ArrayList<>(sortedRecords);
        }

        public synchronized List<T> getRecentWindowNewestFirst() {
            List<T> list = new ArrayList<>(recentWindow.size());
            recentWindow.descendingIterator().forEachRemaining(list::add);
            return list;
        }

        public synchronized T getFirstSorted() {
            return sortedRecords.isEmpty() ? null : sortedRecords.first();
        }

        public synchronized T getLastSorted() {
            return sortedRecords.isEmpty() ? null : sortedRecords.last();
        }

        public synchronized int size() {
            return sortedRecords.size();
        }

        public synchronized int getRecentWindowSize() {
            return recentWindow.size();
        }

        public synchronized void clear() {
            sortedRecords.clear();
            recentWindow.clear();
        }
    }

    private final Map<String, Wallet> walletByPlate;
    private final List<Transaction> transactionList;
    private final BoundedRecordContainer<Transaction> transactionContainer;

    public WalletManager() {
        this.walletByPlate = new LinkedHashMap<>();
        this.transactionList = new LinkedList<>();
        this.transactionContainer = new BoundedRecordContainer<>(RECENT_WINDOW_SIZE);
    }

    public synchronized Wallet createWallet(String plateNumber, double initialBalance) {
        if (plateNumber == null || plateNumber.trim().isEmpty()) {
            throw new IllegalArgumentException("Plate number cannot be empty.");
        }
        String cleanPlate = plateNumber.trim().toUpperCase();
        if (walletByPlate.containsKey(cleanPlate)) {
            return walletByPlate.get(cleanPlate);
        }

        String walletId = generateNextWalletId();
        Wallet wallet = new Wallet(walletId, cleanPlate, initialBalance);
        walletByPlate.put(cleanPlate, wallet);

        if (initialBalance > 0) {
            Transaction initialTxn = new Transaction(
                    "TXN-INIT-" + walletId,
                    walletId, cleanPlate, "GENERAL", initialBalance,
                    Transaction.TYPE_RECHARGE, Transaction.STATUS_SUCCESS,
                    LocalDateTime.now(), "Initial Wallet Opening Balance"
            );
            transactionList.add(initialTxn);
            transactionContainer.add(initialTxn);
        }

        return wallet;
    }

    private String generateNextWalletId() {
        Set<String> usedIds = new HashSet<>();
        for (Wallet w : walletByPlate.values()) {
            usedIds.add(w.getWalletId());
        }
        int seq = 1001 + walletByPlate.size();
        while (usedIds.contains("W-" + seq)) {
            seq++;
        }
        return "W-" + seq;
    }

    public synchronized void registerExistingWallet(Wallet wallet) {
        if (wallet != null) {
            walletByPlate.put(wallet.getVehiclePlate().trim().toUpperCase(), wallet);
        }
    }

    public synchronized Wallet getWallet(String plateNumber) {
        if (plateNumber == null) return null;
        return walletByPlate.get(plateNumber.trim().toUpperCase());
    }

    public synchronized boolean hasWallet(String plateNumber) {
        if (plateNumber == null) return false;
        return walletByPlate.containsKey(plateNumber.trim().toUpperCase());
    }

    public synchronized Transaction rechargeWallet(String plateNumber, double amount, String promoCode) {
        Wallet wallet = getWallet(plateNumber);
        if (wallet == null) {
            throw new IllegalArgumentException("No wallet found for plate: " + plateNumber);
        }

        double bonus = wallet.recharge(amount, promoCode);
        double totalCredited = amount + bonus;

        String txnId = "TXN-REC-" + (System.currentTimeMillis() % 1000000) + "-" + RECHARGE_SEQUENCE.incrementAndGet();
        String remarks = (bonus > 0) ? ("Recharged Rs. " + amount + " + Bonus Rs. " + bonus + " [" + promoCode + "]")
                                     : ("Recharged Rs. " + amount);

        Transaction txn = new Transaction(
                txnId, wallet.getWalletId(), wallet.getVehiclePlate(), "GENERAL",
                totalCredited, Transaction.TYPE_RECHARGE, Transaction.STATUS_SUCCESS,
                LocalDateTime.now(), remarks
        );
        transactionList.add(txn);
        transactionContainer.add(txn);
        return txn;
    }

    public synchronized void recordTransaction(Transaction txn) {
        if (txn != null) {
            transactionList.add(txn);
            transactionContainer.add(txn);
        }
    }

    public synchronized List<Transaction> getRecentTransactionsNewestFirst() {
        return transactionContainer.getRecentWindowNewestFirst();
    }

    public synchronized List<Transaction> getSortedUniqueTransactions() {
        return transactionContainer.getSortedSnapshot();
    }

    public synchronized BoundedRecordContainer<Transaction> getTransactionContainer() {
        return transactionContainer;
    }

    /** Generic predicate filter using lower-bounded wildcard (? super Transaction). */
    public synchronized List<Transaction> findTransactions(Predicate<? super Transaction> filter) {
        Objects.requireNonNull(filter, "Transaction filter cannot be null");
        return transactionList.stream().filter(filter).toList();
    }

    /** Groups transactions chronologically by date via TreeMap. */
    public synchronized Map<LocalDate, List<Transaction>> getTransactionsByDateTreeMap() {
        return transactionList.stream().collect(Collectors.groupingBy(
                t -> t.getTimestamp().toLocalDate(), TreeMap::new, Collectors.toList()));
    }

    public synchronized List<Transaction> getAllTransactions() {
        return new ArrayList<>(transactionList);
    }

    public synchronized List<Wallet> getAllWallets() {
        return new ArrayList<>(walletByPlate.values());
    }

    public synchronized void clear() {
        walletByPlate.clear();
        transactionList.clear();
        transactionContainer.clear();
    }

    public synchronized void displayAllWallets() {
        System.out.println("==========================================================================================");
        System.out.println("                                REGISTERED PREPAID WALLETS                                ");
        System.out.println("==========================================================================================");
        if (walletByPlate.isEmpty()) {
            System.out.println("No wallets currently registered.");
            return;
        }

        int index = 1;
        for (Wallet w : walletByPlate.values()) {
            System.out.printf("%2d. %s%n", index++, w.toString());
        }
        System.out.println("------------------------------------------------------------------------------------------");
        System.out.println("Total Active Wallets: " + walletByPlate.size());
    }
}
