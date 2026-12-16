package tollplaza.member1;

import java.time.LocalDate;

/**
 * Multi-level inheritance (Vehicle -> Car -> ElectricCar) applying a green-highway discount.
 */
public class ElectricCar extends Car {

    private double batteryCapacityKwh;
    private double greenDiscountPercent;

    public ElectricCar(String plateNumber, String ownerName, LocalDate registrationDate,
                       boolean isEmergency, int seatingCapacity, boolean isCommercial,
                       double batteryCapacityKwh) {
        this(plateNumber, ownerName, registrationDate, isEmergency, seatingCapacity, isCommercial,
                batteryCapacityKwh, 25.0);
    }

    public ElectricCar(String plateNumber, String ownerName, LocalDate registrationDate,
                       boolean isEmergency, int seatingCapacity, boolean isCommercial,
                       double batteryCapacityKwh, double greenDiscountPercent) {
        super(plateNumber, ownerName, registrationDate, isEmergency, seatingCapacity, isCommercial);
        this.vehicleType = "EV_CAR";
        this.batteryCapacityKwh = Math.max(10.0, batteryCapacityKwh);
        this.greenDiscountPercent = Math.max(0.0, Math.min(100.0, greenDiscountPercent));
    }

    @Override
    public double calculateStandardToll() {
        double base = super.calculateStandardToll();
        return base <= 0.0 ? 0.0 : base * (1.0 - greenDiscountPercent / 100.0);
    }

    public double getBatteryCapacityKwh() {
        return batteryCapacityKwh;
    }

    public void setBatteryCapacityKwh(double batteryCapacityKwh) {
        if (Double.isFinite(batteryCapacityKwh) && batteryCapacityKwh > 0) {
            this.batteryCapacityKwh = batteryCapacityKwh;
        }
    }

    public double getGreenDiscountPercent() {
        return greenDiscountPercent;
    }

    public void setGreenDiscountPercent(double greenDiscountPercent) {
        if (Double.isFinite(greenDiscountPercent) && greenDiscountPercent >= 0.0 && greenDiscountPercent <= 100.0) {
            this.greenDiscountPercent = greenDiscountPercent;
        }
    }

    @Override
    public String toString() {
        return super.toString() + String.format(" | EV Battery: %.1f kWh | Green Discount: %.0f%%",
                batteryCapacityKwh, greenDiscountPercent);
    }
}
