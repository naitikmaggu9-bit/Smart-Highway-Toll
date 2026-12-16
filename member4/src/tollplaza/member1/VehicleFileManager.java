package tollplaza.member1;

import java.io.*;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.zip.CRC32;


public class VehicleFileManager {

    private final String filePath;

    public VehicleFileManager(String filePath) {
        this.filePath = filePath;
    }

    public synchronized void saveVehicles(List<Vehicle> vehicles) {
        File file = new File(filePath);
        if (file.getParentFile() != null) {
            file.getParentFile().mkdirs();
        }

        try (PrintWriter writer = new PrintWriter(new BufferedWriter(new FileWriter(file, false)))) {
            writer.println("# VEHICLES DATA FILE");
            writer.println("# Format: TYPE|PLATE|OWNER|REG_DATE|IS_EMERGENCY|EXTRA1|EXTRA2[|BATTERY_KWH|GREEN_DISCOUNT]");
            for (Vehicle v : vehicles) {
                if (v instanceof ElectricCar ev) {
                    writer.printf("EV_CAR|%s|%s|%s|%b|%d|%b|%.1f|%.1f%n",
                            ev.getPlateNumber(), ev.getOwnerName(), ev.getRegistrationDate(),
                            ev.isEmergency(), ev.getSeatingCapacity(), ev.isCommercial(),
                            ev.getBatteryCapacityKwh(), ev.getGreenDiscountPercent());
                } else if (v instanceof Car c) {
                    writer.printf("CAR|%s|%s|%s|%b|%d|%b%n",
                            c.getPlateNumber(), c.getOwnerName(), c.getRegistrationDate(),
                            c.isEmergency(), c.getSeatingCapacity(), c.isCommercial());
                } else if (v instanceof Bike b) {
                    writer.printf("BIKE|%s|%s|%s|%b|%d%n",
                            b.getPlateNumber(), b.getOwnerName(), b.getRegistrationDate(),
                            b.isEmergency(), b.getEngineCapacityCC());
                } else if (v instanceof Truck t) {
                    writer.printf("TRUCK|%s|%s|%s|%b|%d|%.2f%n",
                            t.getPlateNumber(), t.getOwnerName(), t.getRegistrationDate(),
                            t.isEmergency(), t.getAxleCount(), t.getLoadWeightTons());
                }
            }
        } catch (IOException e) {
            System.err.println("Error saving vehicles to file: " + e.getMessage());
        }
    }

    public synchronized void loadVehicles(VehicleRegistry registry) {
        File file = new File(filePath);
        if (!file.exists()) {
            return;
        }

        registry.clear();
        try (BufferedReader reader = new BufferedReader(new FileReader(file))) {
            String line;
            while ((line = reader.readLine()) != null) {
                line = line.trim();
                if (line.isEmpty() || line.startsWith("#")) continue;

                String[] p = line.split("\\|");
                if (p.length < 5) continue;

                try {
                    String type = p[0].trim().toUpperCase();
                    String plate = p[1].trim().toUpperCase();
                    String owner = p[2].trim();
                    LocalDate regDate = LocalDate.parse(p[3].trim());
                    boolean isEmergency = Boolean.parseBoolean(p[4].trim());

                    switch (type) {
                        case "EV_CAR":
                            int evSeats = (p.length > 5) ? Integer.parseInt(p[5].trim()) : 5;
                            boolean evCommercial = (p.length > 6) && Boolean.parseBoolean(p[6].trim());
                            double batteryKwh = (p.length > 7) ? Double.parseDouble(p[7].trim()) : 60.0;
                            double greenDiscount = (p.length > 8) ? Double.parseDouble(p[8].trim()) : 25.0;
                            registry.registerVehicle(new ElectricCar(
                                    plate, owner, regDate, isEmergency, evSeats, evCommercial, batteryKwh, greenDiscount));
                            break;
                        case "CAR":
                            int seats = (p.length > 5) ? Integer.parseInt(p[5].trim()) : 5;
                            boolean commercial = (p.length > 6) && Boolean.parseBoolean(p[6].trim());
                            registry.registerVehicle(new Car(plate, owner, regDate, isEmergency, seats, commercial));
                            break;
                        case "BIKE":
                            int cc = (p.length > 5) ? Integer.parseInt(p[5].trim()) : 150;
                            registry.registerVehicle(new Bike(plate, owner, regDate, isEmergency, cc));
                            break;
                        case "TRUCK":
                            int axles = (p.length > 5) ? Integer.parseInt(p[5].trim()) : 2;
                            double weight = (p.length > 6) ? Double.parseDouble(p[6].trim()) : 10.0;
                            registry.registerVehicle(new Truck(plate, owner, regDate, isEmergency, axles, weight));
                            break;
                        default:
                            System.err.println("Skipping unknown vehicle type in file: " + type);
                    }
                } catch (InvalidVehicleDataException | NumberFormatException | DateTimeParseException ex) {
                    System.err.println("Warning: Could not parse vehicle line: " + line + " (" + ex.getMessage() + ")");
                }
            }
        } catch (IOException e) {
            System.err.println("Error loading vehicles from file: " + e.getMessage());
        }
    }

    /** Byte-stream backup using FileInputStream/FileOutputStream with CRC32 checksum verification. */
    public synchronized long backupFileWithCrc32(String sourcePath, String backupPath) throws IOException {
        return backupFileWithVerification(sourcePath, backupPath).actualCrc32();
    }

    public synchronized BackupVerificationResult backupFileWithVerification(String sourcePath, String backupPath)
            throws IOException {
        File src = new File(sourcePath);
        if (!src.exists() || !src.isFile()) {
            throw new FileNotFoundException("Source file does not exist: " + sourcePath);
        }
        File bak = new File(backupPath);
        if (bak.getParentFile() != null) bak.getParentFile().mkdirs();

        CrcResult copyRes;
        try (BufferedInputStream bis = new BufferedInputStream(new FileInputStream(src));
             BufferedOutputStream bos = new BufferedOutputStream(new FileOutputStream(bak))) {
            copyRes = streamAndHash(bis, bos);
            bos.flush();
        }
        long actualCrc;
        try (BufferedInputStream verifyIn = new BufferedInputStream(new FileInputStream(bak))) {
            actualCrc = streamAndHash(verifyIn, null).crc();
        }
        boolean verified = (copyRes.crc() == actualCrc) && (src.length() == bak.length());
        if (!verified) {
            throw new IOException("CRC32 verification mismatch for backup: " + backupPath);
        }
        return new BackupVerificationResult(src.getPath(), bak.getPath(), copyRes.bytes(),
                copyRes.crc(), actualCrc, true);
    }

    private CrcResult streamAndHash(InputStream in, OutputStream out) throws IOException {
        CRC32 crc = new CRC32();
        byte[] buf = new byte[4096];
        long total = 0;
        for (int read; (read = in.read(buf)) != -1; total += read) {
            if (out != null) out.write(buf, 0, read);
            crc.update(buf, 0, read);
        }
        return new CrcResult(crc.getValue(), total);
    }

    private record CrcResult(long crc, long bytes) {}

    public record BackupVerificationResult(String sourcePath, String backupPath, long bytesCopied,
                                           long expectedCrc32, long actualCrc32, boolean verified) {
        @Override
        public String toString() {
            return String.format("Backup [%s -> %s] | Bytes: %d | CRC32: %08X | Verified: %s",
                    sourcePath, backupPath, bytesCopied, actualCrc32, verified ? "PASS" : "FAIL");
        }
    }
}
