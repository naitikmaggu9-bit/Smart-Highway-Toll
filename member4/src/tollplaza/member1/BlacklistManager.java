package tollplaza.member1;

import java.io.*;
import java.util.*;

public class BlacklistManager {

    private final Set<String> blacklistedPlates;
    private final Map<String, String> blacklistReasons;
    private final String filePath;

    public BlacklistManager(String filePath) {
        this.blacklistedPlates = new HashSet<>();
        this.blacklistReasons = new HashMap<>();
        this.filePath = filePath;
        loadBlacklistFromFile();
    }

    public synchronized boolean addBlacklist(String plateNumber, String reason) {
        if (plateNumber == null || plateNumber.trim().isEmpty()) {
            return false;
        }
        String cleanPlate = plateNumber.trim().toUpperCase();
        blacklistedPlates.add(cleanPlate);
        blacklistReasons.put(cleanPlate, (reason != null && !reason.trim().isEmpty()) ? reason.trim() : "Unspecified violation");
        saveBlacklistToFile();
        return true;
    }

    public synchronized boolean removeBlacklist(String plateNumber) {
        if (plateNumber == null) return false;
        String cleanPlate = plateNumber.trim().toUpperCase();
        if (blacklistedPlates.remove(cleanPlate)) {
            blacklistReasons.remove(cleanPlate);
            saveBlacklistToFile();
            return true;
        }
        return false;
    }

    public boolean isBlacklisted(String plateNumber) {
        if (plateNumber == null) return false;
        return blacklistedPlates.contains(plateNumber.trim().toUpperCase());
    }

    public String getBlacklistReason(String plateNumber) {
        if (plateNumber == null) return "Not blacklisted";
        return blacklistReasons.getOrDefault(plateNumber.trim().toUpperCase(), "No reason recorded");
    }

    public Set<String> getAllBlacklistedPlates() {
        return Collections.unmodifiableSet(blacklistedPlates);
    }

    /** Returns sorted plate -> reason view via TreeMap for deterministic security audits. */
    public synchronized Map<String, String> getSortedBlacklistReasons() {
        return new TreeMap<>(blacklistReasons);
    }

    public synchronized void displaySortedBlacklist() {
        System.out.println("==================================================");
        System.out.println("       SORTED BLACKLIST AUDIT (TreeMap)           ");
        System.out.println("==================================================");
        Map<String, String> sorted = getSortedBlacklistReasons();
        if (sorted.isEmpty()) {
            System.out.println("No vehicles are currently blacklisted.");
            return;
        }
        sorted.forEach((plate, reason) ->
                System.out.printf("  Plate: %-12s | Reason: %s%n", plate, reason));
        System.out.println("--------------------------------------------------");
        System.out.println("Total Blacklisted: " + sorted.size());
    }

  
    public void displayAllBlacklisted() {
        System.out.println("==================================================");
        System.out.println("            BLACKLISTED VEHICLES LIST             ");
        System.out.println("==================================================");
        if (blacklistedPlates.isEmpty()) {
            System.out.println("No vehicles are currently blacklisted.");
            return;
        }

        Iterator<String> iterator = blacklistedPlates.iterator();
        int count = 1;
        while (iterator.hasNext()) {
            String plate = iterator.next();
            String reason = blacklistReasons.getOrDefault(plate, "No reason");
            System.out.printf("%2d. Plate: %-12s | Reason: %s%n", count++, plate, reason);
        }
        System.out.println("--------------------------------------------------");
        System.out.println("Total Blacklisted: " + blacklistedPlates.size());
    }

    public synchronized void loadBlacklistFromFile() {
        File file = new File(filePath);
        if (!file.exists()) {
            return;
        }
        blacklistedPlates.clear();
        blacklistReasons.clear();
        try (BufferedReader reader = new BufferedReader(new FileReader(file))) {
            String line;
            while ((line = reader.readLine()) != null) {
                line = line.trim();
                if (line.isEmpty() || line.startsWith("#")) continue;
                String[] parts = line.split("\\|", 2);
                String plate = parts[0].trim().toUpperCase();
                String reason = (parts.length > 1) ? parts[1].trim() : "General violation";
                blacklistedPlates.add(plate);
                blacklistReasons.put(plate, reason);
            }
        } catch (IOException e) {
            System.err.println("Warning: Error reading blacklist file: " + e.getMessage());
        }
    }

    public synchronized void saveBlacklistToFile() {
        File file = new File(filePath);
        if (file.getParentFile() != null) {
            file.getParentFile().mkdirs();
        }
        try (PrintWriter writer = new PrintWriter(new BufferedWriter(new FileWriter(file, false)))) {
            writer.println("# BLACKLISTED VEHICLES (Format: PLATE|REASON)");
            for (String plate : blacklistedPlates) {
                String reason = blacklistReasons.getOrDefault(plate, "General violation");
                writer.println(plate + "|" + reason);
            }
        } catch (IOException e) {
            System.err.println("Error saving blacklist file: " + e.getMessage());
        }
    }
}
