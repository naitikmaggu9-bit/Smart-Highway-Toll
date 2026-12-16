package tollplaza.member1;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.regex.Pattern;

public abstract class Vehicle implements Comparable<Vehicle> {

    private static final Pattern RTO_PLATE_PATTERN = Pattern.compile("^[A-Z]{2}[0-9]{1,2}[A-Z]{1,3}[0-9]{4}$");

    protected String plateNumber;
    protected String ownerName;
    protected String vehicleType; 
    protected LocalDate registrationDate;
    protected boolean isEmergency; 

    public Vehicle(String plateNumber, String ownerName, String vehicleType, LocalDate registrationDate, boolean isEmergency) {
        this.plateNumber = (plateNumber != null) ? plateNumber.trim().toUpperCase() : "";
        this.ownerName = (ownerName != null) ? ownerName.trim() : "Unknown";
        this.vehicleType = (vehicleType != null) ? vehicleType.trim().toUpperCase() : "UNKNOWN";
        this.registrationDate = (registrationDate != null) ? registrationDate : LocalDate.now();
        this.isEmergency = isEmergency;
    }

    public abstract double calculateStandardToll();

    /** Normalizes plate immutably and returns canonical String Pool reference via intern(). */
    public static String normalizePlateCanonical(String rawPlate) throws InvalidVehicleDataException {
        if (rawPlate == null || rawPlate.trim().isEmpty()) {
            throw new InvalidVehicleDataException("plateNumber", "Plate number cannot be null or blank.");
        }
        String cleaned = rawPlate.trim().replaceAll("\\s+", "").toUpperCase();
        if (!RTO_PLATE_PATTERN.matcher(cleaned).matches()) {
            throw new InvalidVehicleDataException("plateNumber",
                    "Plate '" + cleaned + "' does not match standard format (e.g., DL01AB1234).");
        }
        return cleaned.intern();
    }

    public static boolean isValidPlateFormat(String plate) {
        return plate != null && RTO_PLATE_PATTERN.matcher(plate.trim().replaceAll("\\s+", "").toUpperCase()).matches();
    }

    public static String validateOwnerName(String ownerName) throws InvalidVehicleDataException {
        if (ownerName == null || ownerName.trim().length() < 2) {
            throw new InvalidVehicleDataException("ownerName", "Owner name must be at least 2 characters.");
        }
        String trimmed = ownerName.trim();
        if (trimmed.contains("|") || trimmed.contains(",")) {
            throw new InvalidVehicleDataException("ownerName", "Owner name cannot contain '|' or ','.");
        }
        return trimmed;
    }

    public static Optional<Double> parsePositiveDouble(String raw) {
        return parseWrapped(raw, Double::valueOf, d -> Double.isFinite(d) && d >= 0.0);
    }

    public static Optional<Integer> parseBoundedInt(String raw, int min, int max) {
        return parseWrapped(raw, Integer::valueOf, i -> i >= min && i <= max);
    }

    private static <N extends Number> Optional<N> parseWrapped(String raw, Function<String, N> parser, Predicate<N> valid) {
        if (raw == null || raw.trim().isEmpty()) return Optional.empty();
        try {
            N boxed = parser.apply(raw.trim());
            return valid.test(boxed) ? Optional.of(boxed) : Optional.empty();
        } catch (NumberFormatException ex) {
            return Optional.empty();
        }
    }

    /** Demonstrates String immutability and String Pool intern() identity. */
    public static String explainStringPoolBehavior(String plateLiteral) {
        String canonical = (plateLiteral == null ? "" : plateLiteral.trim().replaceAll("\\s+", "").toUpperCase()).intern();
        String heapCopy = new String(canonical);
        return String.format("""
                String Immutability & String Pool Check for [%s]:
                  - canonical == heapCopy (new String) : %b
                  - canonical.equals(heapCopy)         : %b
                  - canonical == heapCopy.intern()     : %b""",
                canonical, canonical == heapCopy, canonical.equals(heapCopy), canonical == heapCopy.intern());
    }

    /** Upper-bounded wildcard (? extends Vehicle) sum across any Vehicle subtype collection. */
    public static double sumStandardTolls(Collection<? extends Vehicle> vehicles) {
        return vehicles == null ? 0.0
                : vehicles.stream().filter(Objects::nonNull).mapToDouble(Vehicle::calculateStandardToll).sum();
    }

    public static List<String> auditNonStandardPlates(Collection<? extends Vehicle> vehicles) {
        if (vehicles == null) return List.of();
        return vehicles.stream()
                .filter(v -> v != null && !isValidPlateFormat(v.getPlateNumber()))
                .map(v -> v.getPlateNumber() + " (" + v.getOwnerName() + ")")
                .toList();
    }


    public String getPlateNumber() {
        return plateNumber;
    }

    public void setPlateNumber(String plateNumber) {
        this.plateNumber = plateNumber;
    }

    public String getOwnerName() {
        return ownerName;
    }

    public void setOwnerName(String ownerName) {
        this.ownerName = ownerName;
    }

    public String getVehicleType() {
        return vehicleType;
    }

    public void setVehicleType(String vehicleType) {
        this.vehicleType = vehicleType;
    }

    public LocalDate getRegistrationDate() {
        return registrationDate;
    }

    public void setRegistrationDate(LocalDate registrationDate) {
        this.registrationDate = registrationDate;
    }

    public boolean isEmergency() {
        return isEmergency;
    }

    public void setEmergency(boolean emergency) {
        isEmergency = emergency;
    }

  
    @Override
    public int compareTo(Vehicle other) {
        if (other == null) return 1;
        return this.plateNumber.compareTo(other.plateNumber);
    }

    @Override
    public String toString() {
        return String.format("[%s] Plate: %-10s | Owner: %-15s | Type: %-6s | Reg: %s | Emergency: %s",
                vehicleType, plateNumber, ownerName, vehicleType, registrationDate, (isEmergency ? "YES" : "NO"));
    }
}
