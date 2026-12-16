package tollplaza.member1;

import java.util.*;
import java.util.function.Function;
import java.util.function.Predicate;


public class VehicleRegistry {

    /** Generic repository contract supporting type-safe CRUD and predicate queries. */
    public interface GenericRepository<T, ID> {
        T save(T entity);
        Optional<T> findById(ID id);
        List<T> findAll();
        List<T> findMatching(Predicate<? super T> criteria);
        boolean deleteById(ID id);
        boolean existsById(ID id);
        int count();
        void clear();
    }

    /** Thread-safe generic repository backed by LinkedHashMap to preserve insertion order. */
    public static class InMemoryRepository<T, ID> implements GenericRepository<T, ID> {
        private final Map<ID, T> store = new LinkedHashMap<>();
        private final Function<T, ID> idExtractor;

        public InMemoryRepository(Function<T, ID> idExtractor) {
            this.idExtractor = Objects.requireNonNull(idExtractor, "ID extractor must not be null");
        }

        @Override
        public synchronized T save(T entity) {
            if (entity == null) {
                throw new IllegalArgumentException("Cannot save null entity.");
            }
            ID id = Objects.requireNonNull(idExtractor.apply(entity), "Extracted entity ID cannot be null.");
            store.put(id, entity);
            return entity;
        }

        public synchronized int saveAll(Iterable<? extends T> entities) {
            int saved = 0;
            if (entities != null) {
                for (T item : entities) {
                    if (item != null) {
                        save(item);
                        saved++;
                    }
                }
            }
            return saved;
        }

        @Override
        public synchronized Optional<T> findById(ID id) {
            return id == null ? Optional.empty() : Optional.ofNullable(store.get(id));
        }

        @Override
        public synchronized List<T> findAll() {
            return new ArrayList<>(store.values());
        }

        @Override
        public synchronized List<T> findMatching(Predicate<? super T> criteria) {
            Objects.requireNonNull(criteria, "Filter criteria cannot be null");
            return store.values().stream().filter(criteria).toList();
        }

        @Override
        public synchronized boolean deleteById(ID id) {
            return id != null && store.remove(id) != null;
        }

        @Override
        public synchronized boolean existsById(ID id) {
            return id != null && store.containsKey(id);
        }

        @Override
        public synchronized int count() {
            return store.size();
        }

        @Override
        public synchronized void clear() {
            store.clear();
        }
    }

    private final InMemoryRepository<Vehicle, String> repository;

    public VehicleRegistry() {
        this.repository = new InMemoryRepository<>(v -> v.getPlateNumber().trim().toUpperCase());
    }

    public synchronized void registerVehicle(Vehicle vehicle) throws InvalidVehicleDataException {
        if (vehicle == null) {
            throw new InvalidVehicleDataException("Vehicle object cannot be null.");
        }
        String plate = vehicle.getPlateNumber();
        if (plate == null || plate.trim().isEmpty()) {
            throw new InvalidVehicleDataException("plateNumber", "Plate number cannot be empty.");
        }
        String cleanPlate = plate.trim().toUpperCase();
        if (repository.existsById(cleanPlate)) {
            throw new InvalidVehicleDataException("plateNumber", "Vehicle with plate " + cleanPlate + " is already registered.");
        }
        repository.save(vehicle);
    }

    public synchronized Vehicle save(Vehicle entity) {
        return repository.save(entity);
    }

    public synchronized Optional<Vehicle> findById(String id) {
        return id == null ? Optional.empty() : repository.findById(id.trim().toUpperCase());
    }

    public synchronized List<Vehicle> findAll() {
        return repository.findAll();
    }

    public synchronized boolean deleteById(String id) {
        return id != null && repository.deleteById(id.trim().toUpperCase());
    }

    public synchronized boolean existsById(String id) {
        return id != null && repository.existsById(id.trim().toUpperCase());
    }

    public synchronized int count() {
        return repository.count();
    }

    public GenericRepository<Vehicle, String> asGenericRepository() {
        return repository;
    }

    public synchronized Vehicle findVehicle(String plateNumber) {
        return findById(plateNumber).orElse(null);
    }

    public synchronized boolean containsVehicle(String plateNumber) {
        return existsById(plateNumber);
    }

    public synchronized boolean removeVehicle(String plateNumber) {
        return deleteById(plateNumber);
    }

    public synchronized List<Vehicle> getAllVehicles() {
        return repository.findAll();
    }

    public synchronized int getVehicleCount() {
        return repository.count();
    }

    /** Generic predicate query using lower-bounded wildcard (? super Vehicle) and Stream API. */
    public synchronized List<Vehicle> findMatching(Predicate<? super Vehicle> criteria) {
        return repository.findMatching(criteria);
    }

    /** Bounded generic query returning vehicles of a specific subclass (Car, Bike, Truck, ElectricCar, etc.). */
    public synchronized <T extends Vehicle> List<T> getVehiclesByType(Class<T> type) {
        if (type == null) return List.of();
        return repository.findAll().stream().filter(type::isInstance).map(type::cast).toList();
    }

    /** Preserves insertion-ordered unique owner names via LinkedHashSet. */
    public synchronized Set<String> getUniqueOwnersOrdered() {
        Set<String> owners = new LinkedHashSet<>();
        for (Vehicle v : repository.findAll()) {
            owners.add(v.getOwnerName());
        }
        return owners;
    }

    /** PECS generic copy utility: producer (? extends T) to consumer (? super T). */
    public static <T> int copyMatching(Collection<? extends T> source,
                                         Collection<? super T> destination,
                                         Predicate<? super T> predicate) {
        if (source == null || destination == null || predicate == null) return 0;
        int copied = 0;
        for (T item : source) {
            if (item != null && predicate.test(item)) {
                destination.add(item);
                copied++;
            }
        }
        return copied;
    }

    /** Upper-bounded wildcard helper for summing numeric values (reused from TollCollectionUtils). */
    public static double sumNumbers(Collection<? extends Number> numbers) {
        return numbers == null ? 0.0
                : numbers.stream().filter(Objects::nonNull).mapToDouble(Number::doubleValue).sum();
    }

    public static <T extends Comparable<? super T>> List<T> topNSorted(Collection<? extends T> items, int limit) {
        return topNByComparator(items, Comparator.naturalOrder(), limit);
    }

    public static <T> List<T> topNByComparator(Collection<? extends T> items,
                                               Comparator<? super T> comparator, int limit) {
        if (items == null || comparator == null || limit <= 0) return Collections.emptyList();
        return items.stream().<T>map(x -> x).sorted(comparator).limit(limit).toList();
    }

    public static <T> Set<T> deduplicateOrdered(Collection<? extends T> items) {
        return items == null ? new LinkedHashSet<>() : new LinkedHashSet<>(items);
    }

    public synchronized void clear() {
        repository.clear();
    }

    public synchronized void displayAllVehicles() {
        System.out.println("==========================================================================================");
        System.out.println("                                REGISTERED HIGHWAY FLEET                                  ");
        System.out.println("==========================================================================================");
        List<Vehicle> list = repository.findAll();
        if (list.isEmpty()) {
            System.out.println("No vehicles currently registered in the system.");
            return;
        }

        Iterator<Vehicle> it = list.iterator();
        int index = 1;
        while (it.hasNext()) {
            Vehicle v = it.next();
            System.out.printf("%2d. %s | Standard Toll: Rs. %.2f%n", index++, v.toString(), v.calculateStandardToll());
        }
        System.out.println("------------------------------------------------------------------------------------------");
        System.out.println("Total Vehicles Registered: " + list.size());
    }
}
