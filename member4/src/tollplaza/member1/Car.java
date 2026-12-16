package tollplaza.member1;

import java.time.LocalDate;


public class Car extends Vehicle {

    private int seatingCapacity;
    private boolean isCommercial;

    public Car(String plateNumber, String ownerName, LocalDate registrationDate,
               boolean isEmergency, int seatingCapacity, boolean isCommercial) {
        super(plateNumber, ownerName, "CAR", registrationDate, isEmergency);
        this.seatingCapacity = seatingCapacity;
        this.isCommercial = isCommercial;
    }

    @Override
    public double calculateStandardToll() {
        if (isEmergency) {
            return 0.0; 
        }
        double baseToll = 100.0;
        if (isCommercial) {
            baseToll += 30.0; 
        }
        return baseToll;
    }

    public int getSeatingCapacity() {
        return seatingCapacity;
    }

    public void setSeatingCapacity(int seatingCapacity) {
        this.seatingCapacity = seatingCapacity;
    }

    public boolean isCommercial() {
        return isCommercial;
    }

    public void setCommercial(boolean commercial) {
        isCommercial = commercial;
    }

    @Override
    public String toString() {
        return super.toString() + String.format(" | Seats: %d | Commercial: %s", seatingCapacity, (isCommercial ? "YES" : "NO"));
    }
}
