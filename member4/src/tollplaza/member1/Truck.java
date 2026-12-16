package tollplaza.member1;

import java.time.LocalDate;


public class Truck extends Vehicle {

    private int axleCount;
    private double loadWeightTons;

    public Truck(String plateNumber, String ownerName, LocalDate registrationDate,
                 boolean isEmergency, int axleCount, double loadWeightTons) {
        super(plateNumber, ownerName, "TRUCK", registrationDate, isEmergency);
        this.axleCount = axleCount;
        this.loadWeightTons = loadWeightTons;
    }

    @Override
    public double calculateStandardToll() {
        if (isEmergency) {
            return 0.0;
        }
    
        double toll = 200.0;
       
        if (axleCount > 2) {
            toll += (axleCount - 2) * 50.0;
        }
      
        if (loadWeightTons > 12.0) {
            toll += (loadWeightTons - 12.0) * 25.0;
        }
        return toll;
    }

    public int getAxleCount() {
        return axleCount;
    }

    public void setAxleCount(int axleCount) {
        this.axleCount = axleCount;
    }

    public double getLoadWeightTons() {
        return loadWeightTons;
    }

    public void setLoadWeightTons(double loadWeightTons) {
        this.loadWeightTons = loadWeightTons;
    }

    @Override
    public String toString() {
        return super.toString() + String.format(" | Axles: %d | Weight: %.1f tons", axleCount, loadWeightTons);
    }
}
