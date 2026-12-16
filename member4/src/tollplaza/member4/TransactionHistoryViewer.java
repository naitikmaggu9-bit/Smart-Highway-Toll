package tollplaza.member4;

import tollplaza.member2.Transaction;

import java.util.Iterator;
import java.util.List;
import java.util.ListIterator;
import java.util.function.Predicate;


public class TransactionHistoryViewer {

 
    public static void displayForward(List<Transaction> transactions) {
        System.out.println("==========================================================================================");
        System.out.println("            TRANSACTION AUDIT (FORWARD TRAVERSAL - ListIterator.next())                  ");
        System.out.println("==========================================================================================");
        if (transactions == null || transactions.isEmpty()) {
            System.out.println("No transactions to display.");
            return;
        }

        ListIterator<Transaction> listIterator = transactions.listIterator();
        int index = 1;
        while (listIterator.hasNext()) {
            Transaction t = listIterator.next();
            System.out.printf("%2d. %s%n", index++, t.toString());
        }
        System.out.println("------------------------------------------------------------------------------------------");
        System.out.println("Total Records: " + transactions.size());
    }

    
    public static void displayBackward(List<Transaction> transactions) {
        System.out.println("==========================================================================================");
        System.out.println("          TRANSACTION AUDIT (REVERSE TRAVERSAL - ListIterator.previous())                ");
        System.out.println("==========================================================================================");
        if (transactions == null || transactions.isEmpty()) {
            System.out.println("No transactions to display.");
            return;
        }

        
        ListIterator<Transaction> listIterator = transactions.listIterator(transactions.size());
        int index = 1;
        while (listIterator.hasPrevious()) {
            Transaction t = listIterator.previous();
            System.out.printf("%2d. %s%n", index++, t.toString());
        }
        System.out.println("------------------------------------------------------------------------------------------");
        System.out.println("Total Records: " + transactions.size());
    }

  
    public static void displayByVehicle(List<Transaction> transactions, String plateNumber) {
        if (plateNumber == null) return;
        String targetPlate = plateNumber.trim().toUpperCase();

        System.out.println("==========================================================================================");
        System.out.printf("           TRANSACTION HISTORY FOR VEHICLE [%s] (Iterator)             %n", targetPlate);
        System.out.println("==========================================================================================");

        Iterator<Transaction> it = transactions.iterator();
        int count = 0;
        while (it.hasNext()) {
            Transaction t = it.next();
            if (targetPlate.equalsIgnoreCase(t.getVehiclePlate())) {
                System.out.printf("%2d. %s%n", ++count, t.toString());
            }
        }

        if (count == 0) {
            System.out.println("No transactions found for plate: " + targetPlate);
        }
        System.out.println("------------------------------------------------------------------------------------------");
        System.out.println("Matched Records: " + count);
    }

    public static void displayFiltered(List<Transaction> transactions,
                                       Predicate<? super Transaction> filter,
                                       String title) {
        System.out.println("==========================================================================================");
        System.out.println("  " + (title != null ? title : "FILTERED TRANSACTIONS (Predicate / Lambda)"));
        System.out.println("==========================================================================================");
        if (transactions == null || transactions.isEmpty() || filter == null) {
            System.out.println("No matching transactions to display.");
            return;
        }
        List<Transaction> matched = transactions.stream().filter(filter).toList();
        if (matched.isEmpty()) {
            System.out.println("No transactions matched the filter criteria.");
        } else {
            int idx = 1;
            for (Transaction t : matched) {
                System.out.printf("%2d. %s%n", idx++, t.toString());
            }
        }
        System.out.println("------------------------------------------------------------------------------------------");
        System.out.println("Matched Records: " + matched.size());
    }

    public static void displayPaginated(List<Transaction> transactions, int pageNumber, int pageSize) {
        System.out.println("==========================================================================================");
        System.out.printf("         PAGINATED TRANSACTION AUDIT (Page %d, Size %d - Stream skip/limit)          %n",
                pageNumber, pageSize);
        System.out.println("==========================================================================================");
        if (transactions == null || transactions.isEmpty() || pageNumber < 1 || pageSize < 1) {
            System.out.println("No transactions available for the requested page.");
            return;
        }
        List<Transaction> page = transactions.stream()
                .sorted()
                .skip((long) (pageNumber - 1) * pageSize)
                .limit(pageSize)
                .toList();
        if (page.isEmpty()) {
            System.out.println("Page is empty.");
        } else {
            int startNum = (pageNumber - 1) * pageSize + 1;
            for (int i = 0; i < page.size(); i++) {
                System.out.printf("%2d. %s%n", startNum + i, page.get(i));
            }
        }
        System.out.println("------------------------------------------------------------------------------------------");
        System.out.println("Page Records: " + page.size() + " | Total Records: " + transactions.size());
    }
}
