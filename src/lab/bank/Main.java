package lab.bank;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Scanner;

/** Консольный интерфейс банковской системы. */
public class Main {
    private static final Bank bank = new Bank();
    private static final Scanner scanner = new Scanner(System.in);

    public static void main(String[] args) {
        // Демонстрационные счета: по 10 000 руб. каждый.
        for (int i = 0; i < 5; i++) {
            bank.createAccount(1_000_000);
        }
        System.out.println("=== Банк: лабораторная по многопоточности ===");
        System.out.println("Создано 5 демонстрационных счетов по 10000.00 руб.");
        System.out.println("Для демонстрации попробуйте пункт 6: 8 потоков, 10000 переводов.");

        while (true) {
            System.out.println("\n1 — Показать счета");
            System.out.println("2 — Создать счёт");
            System.out.println("3 — Пополнить счёт");
            System.out.println("4 — Снять деньги");
            System.out.println("5 — Перевести между счетами");
            System.out.println("6 — Запустить многопоточную симуляцию");
            System.out.println("7 — Показать статистику");
            System.out.println("8 — Показать последние операции");
            System.out.println("9 — Сохранить журнал в CSV");
            System.out.println("0 — Выход (с сохранением журнала)");
            System.out.print("Ваш выбор: ");
            if (!scanner.hasNextLine()) { saveJournal(); return; }
            String command = scanner.nextLine().trim();
            try {
                switch (command) {
                    case "1": showAccounts(); break;
                    case "2": createAccount(); break;
                    case "3": deposit(); break;
                    case "4": withdraw(); break;
                    case "5": transfer(); break;
                    case "6": simulate(); break;
                    case "7": report(); break;
                    case "8": showLastTransactions(); break;
                    case "9": saveJournal(); break;
                    case "0":
                        saveJournal();
                        System.out.println("Работа завершена.");
                        return;
                    default: System.out.println("Неизвестный пункт меню.");
                }
            } catch (IllegalArgumentException | IllegalStateException | ArithmeticException e) {
                System.out.println("Ошибка: " + e.getMessage());
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                System.out.println("Симуляция прервана.");
                return;
            }
        }
    }

    private static void showAccounts() {
        System.out.println("Счета:");
        for (Map.Entry<Integer, Long> entry : bank.balancesSnapshot().entrySet()) {
            System.out.println("№" + entry.getKey() + " — " +
                    Money.format(entry.getValue()) + " руб.");
        }
        System.out.println("ВСЕГО: " + Money.format(bank.totalBalance()) + " руб.");
    }

    private static void createAccount() {
        long amount = readAmount("Начальный баланс (руб.): ");
        System.out.println("Создан счёт №" + bank.createAccount(amount));
    }

    private static void deposit() {
        int id = readInt("Номер счёта: ");
        long amount = readAmount("Сумма пополнения (руб.): ");
        bank.deposit(id, amount);
        System.out.println("Успешно. Новый баланс: " + Money.format(bank.getBalance(id)));
    }

    private static void withdraw() {
        int id = readInt("Номер счёта: ");
        long amount = readAmount("Сумма снятия (руб.): ");
        System.out.println(bank.withdraw(id, amount)
                ? "Снятие выполнено. Остаток: " + Money.format(bank.getBalance(id))
                : "Отказ: недостаточно средств.");
    }

    private static void transfer() {
        int from = readInt("Со счёта: ");
        int to = readInt("На счёт: ");
        long amount = readAmount("Сумма (руб.): ");
        System.out.println(bank.transfer(from, to, amount)
                ? "Перевод выполнен."
                : "Отказ: недостаточно средств.");
    }

    private static void simulate() throws InterruptedException {
        int threads = readInt("Количество потоков (например 8): ");
        int attempts = readInt("Количество переводов (например 10000): ");
        System.out.println("\nСимуляция завершена:\n" + bank.simulate(threads, attempts));
    }

    private static void report() {
        System.out.println("\n--- ОТЧЁТ ---");
        System.out.println("Количество счетов: " + bank.balancesSnapshot().size());
        System.out.println("Общая сумма на счетах: " + Money.format(bank.totalBalance()) + " руб.");
        System.out.println("Успешные переводы: " + bank.getSuccessfulTransfers());
        System.out.println("Отклонённые переводы: " + bank.getRejectedTransfers());
        System.out.println("Записей журнала: " + bank.journalSnapshot().size());
    }

    private static void showLastTransactions() {
        List<Transaction> operations = bank.journalSnapshot();
        int from = Math.max(0, operations.size() - 15);
        for (int i = from; i < operations.size(); i++) {
            System.out.println(operations.get(i));
        }
    }

    private static void saveJournal() {
        Path path = java.nio.file.Paths.get("transactions.csv");
        try {
            bank.saveJournal(path);
            System.out.println("Журнал сохранён: " + path.toAbsolutePath());
        } catch (IOException e) {
            System.out.println("Не удалось записать журнал: " + e.getMessage());
        }
    }

    private static int readInt(String prompt) {
        System.out.print(prompt);
        try {
            return Integer.parseInt(scanner.nextLine().trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Нужно ввести целое число");
        }
    }

    private static long readAmount(String prompt) {
        System.out.print(prompt);
        return Money.parse(scanner.nextLine());
    }
}
