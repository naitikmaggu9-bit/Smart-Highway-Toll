package tollplaza.member3;

import tollplaza.member1.ElectricCar;
import tollplaza.member1.Vehicle;


public class StandardTollCalculator_Updated implements TollCalculatable {

    public static final int TIER_OFF_PEAK = 0;
    public static final int TIER_STANDARD = 1;
    public static final int TIER_PEAK_HOUR = 2;
    public static final int TIER_EXPRESS_FASTAG = 3;

    private static final String[] CATEGORIES = {"CAR", "BIKE", "TRUCK", "EV_CAR"};
    private static final String[] TIER_NAMES = {"Off-Peak", "Standard", "Peak-Hour", "Express"};
    private static final double[][] TARIFF_GRID = {
            {85.00, 100.00, 120.00, 95.00},
            {40.00, 50.00, 60.00, 45.00},
            {175.00, 200.00, 240.00, 190.00},
            {63.75, 75.00, 90.00, 71.25}
    };

    @Override
    public double calculateToll(Vehicle vehicle) {
        if (vehicle == null) {
            return 0.0;
        }

        if (vehicle.isEmergency()) {
            return 0.0;
        }

        return vehicle.calculateStandardToll();
    }

    @Override
    public double calculateToll(Vehicle vehicle, boolean isPeakHour, double discountPercentage) {
        double baseToll = calculateToll(vehicle);
        if (baseToll <= 0.0) {
            return 0.0;
        }

        if (isPeakHour) {
            double peakRate = (vehicle instanceof ElectricCar) ? 0.15 : 0.20;
            baseToll += (baseToll * peakRate);
        }

        if (discountPercentage > 0.0) {
            double discount = baseToll * (discountPercentage / 100.0);
            baseToll -= discount;
        }

        return Math.max(0.0, baseToll);
    }

    /** Overloaded calculation using 2D TARIFF_GRID while preserving axle/weight surcharges. */
    @Override
    public double calculateToll(Vehicle vehicle, int tariffTier) {
        if (vehicle == null || vehicle.isEmergency()) {
            return 0.0;
        }
        String key = (vehicle instanceof ElectricCar) ? "EV_CAR" : vehicle.getVehicleType();
        double matrixBase = getTariffRate(key, tariffTier);
        double extra = Math.max(0.0, vehicle.calculateStandardToll() - getTariffRate(key, TIER_STANDARD));
        return Math.max(0.0, matrixBase + extra);
    }

    public double getTariffRate(String category, int tierIndex) {
        int row = 0;
        if (category != null) {
            String clean = category.trim().toUpperCase();
            for (int i = 0; i < CATEGORIES.length; i++) {
                if (CATEGORIES[i].equals(clean)) {
                    row = i;
                    break;
                }
            }
        }
        int col = (tierIndex >= 0 && tierIndex < TIER_NAMES.length) ? tierIndex : TIER_STANDARD;
        return TARIFF_GRID[row][col];
    }

    public String formatTariffGridReport() {
        String bar = "=".repeat(90) + "\n";
        StringBuilder sb = new StringBuilder(bar)
                .append("                   HIGHWAY TOLL TARIFF MATRIX (2D Array: Category x Tier)                 \n")
                .append(bar).append(String.format("  %-12s", "Category"));
        for (String tier : TIER_NAMES) sb.append(String.format(" | %-14s", tier));
        sb.append('\n').append("-".repeat(90)).append('\n');
        for (int r = 0; r < TARIFF_GRID.length; r++) {
            sb.append(String.format("  %-12s", CATEGORIES[r]));
            for (double rate : TARIFF_GRID[r]) sb.append(String.format(" | Rs. %10.2f", rate));
            sb.append('\n');
        }
        return sb.append(bar).toString().stripTrailing();
    }
}
