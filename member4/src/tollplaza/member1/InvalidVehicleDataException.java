package tollplaza.member1;


public class InvalidVehicleDataException extends Exception {
    
    private final String invalidField;

    public InvalidVehicleDataException(String message) {
        super(message);
        this.invalidField = "Unknown";
    }

    public InvalidVehicleDataException(String field, String message) {
        super("Invalid value for [" + field + "]: " + message);
        this.invalidField = field;
    }

    public InvalidVehicleDataException(String field, String message, Throwable cause) {
        super("Invalid value for [" + field + "]: " + message, cause);
        this.invalidField = field;
    }

    public String getInvalidField() {
        return invalidField;
    }
}
