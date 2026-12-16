package tollplaza.member1;

import java.time.LocalDate;


public class Bike extends Vehicle {

    private int engineCapacityCC;

    public Bike(String plateNumber, String ownerName, LocalDate registrationDate,
                boolean isEmergency, int engineCapacityCC) {
        super(plateNumber, ownerName, "BIKE", registrationDate, isEmergency);
        this.engineCapacityCC = engineCapacityCC;
    }

    @Override
    public double calculateStandardToll() {
        if (isEmergency) {
            return 0.0;
        }
        double baseToll = 50.0;
        if (engineCapacityCC > 350) {
            baseToll += 20.0;
        }
        return baseToll;
    }

    public int getEngineCapacityCC() {
        return engineCapacityCC;
    }

    public void setEngineCapacityCC(int engineCapacityCC) {
        this.engineCapacityCC = engineCapacityCC;
    }

    @Override
    public String toString() {
        return super.toString() + String.format(" | Engine: %d cc", engineCapacityCC);
    }
}
