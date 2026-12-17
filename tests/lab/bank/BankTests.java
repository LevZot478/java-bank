package lab.bank;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Set;

/** Простые автоматические тесты без JUnit и внешних зависимостей. */
public class BankTests {
    public static void main(String[] args) throws Exception {
        testBasicOperations();
        testRefusalAndValidation();
        testConcurrentTransfers();
        testJournalExport();
        testOppositeTransfers();
        testOverflow();
        System.out.println("ВСЕ ТЕСТЫ ПРОЙДЕНЫ");
    }

    private static void testBasicOperations() {
        Bank bank = new Bank();
        int a = bank.createAccount(10_000); // 100 руб.
        int b = bank.createAccount(5_000);  // 50 руб.
        bank.deposit(a, 2_500);
        check(bank.getBalance(a) == 12_500, "Пополнение");
        check(bank.withdraw(a, 1_500), "Снятие");
        check(bank.getBalance(a) == 11_000, "Баланс после снятия");
        check(bank.transfer(a, b, 3_000), "Перевод");
        check(bank.getBalance(a) == 8_000, "Отправитель");
        check(bank.getBalance(b) == 8_000, "Получатель");
        check(bank.totalBalance() == 16_000, "Общая сумма после перевода");
        System.out.println("OK: обычные операции");
    }

    private static void testRefusalAndValidation() {
        Bank bank = new Bank();
        int a = bank.createAccount(100);
        int b = bank.createAccount(0);
        check(!bank.withdraw(a, 101), "Нельзя снять больше баланса");
        check(!bank.transfer(a, b, 101), "Нельзя перевести больше баланса");
        check(bank.getBalance(a) == 100 && bank.getBalance(b) == 0,
                "При отказе балансы не меняются");
        expectException(() -> bank.deposit(a, 0), "Нулевое пополнение");
        expectException(() -> bank.transfer(a, a, 1), "Перевод самому себе");
        expectException(() -> bank.transfer(a, 999, 1), "Неизвестный счёт");
        expectException(() -> bank.createAccount(-1), "Отрицательный начальный баланс");
        check(Money.parse("123,45") == 12_345, "Парсинг рублей");
        expectException(() -> Money.parse("1.001"), "Точность копеек");
        System.out.println("OK: отказы и проверка данных");
    }

    private static void testConcurrentTransfers() throws Exception {
        Bank bank = new Bank();
        for (int i = 0; i < 12; i++) {
            bank.createAccount(100_000);
        }
        long before = bank.totalBalance();
        SimulationResult result = bank.simulate(12, 50_000);
        check(result.getTotalBefore() == before, "Сумма до теста");
        check(result.getTotalAfter() == before, "Деньги не пропали при переводах");
        check(result.getSuccessful() + result.getRejected() == 50_000,
                "Каждая попытка учтена");
        check(bank.getSuccessfulTransfers() == result.getSuccessful(), "Счётчик успехов");
        check(bank.getRejectedTransfers() == result.getRejected(), "Счётчик отказов");
        for (long balance : bank.balancesSnapshot().values()) {
            check(balance >= 0, "Ни один счёт не ушёл в минус");
        }
        check(bank.journalSnapshot().size() == 50_012,
                "Журнал содержит 12 созданий и 50000 переводов");
        Set<Long> numbers = new HashSet<>();
        for (Transaction t : bank.journalSnapshot()) {
            check(numbers.add(t.getNumber()), "Уникальные номера транзакций");
        }
        System.out.println("OK: 12 потоков, 50000 переводов, инварианты сохранены");
    }

    private static void testJournalExport() throws Exception {
        Bank bank = new Bank();
        bank.createAccount(1_000);
        Path csv = Files.createTempFile("bank-test-", ".csv");
        try {
            bank.saveJournal(csv);
            check(Files.readAllLines(csv).size() == 2, "Экспорт содержит заголовок и запись");
        } finally {
            Files.deleteIfExists(csv);
        }
        System.out.println("OK: журнал CSV");
    }

    private static void testOppositeTransfers() throws Exception {
        Bank bank = new Bank();
        int a = bank.createAccount(100_000), b = bank.createAccount(100_000);
        java.util.concurrent.ExecutorService pool = java.util.concurrent.Executors.newFixedThreadPool(2);
        java.util.concurrent.CountDownLatch gate = new java.util.concurrent.CountDownLatch(1);
        try {
            java.util.concurrent.Future<?> first = pool.submit(() -> {
                gate.await();
                for (int i = 0; i < 10_000; i++) check(bank.transfer(a, b, 1), "A -> B");
                return null;
            });
            java.util.concurrent.Future<?> second = pool.submit(() -> {
                gate.await();
                for (int i = 0; i < 10_000; i++) check(bank.transfer(b, a, 1), "B -> A");
                return null;
            });
            gate.countDown();
            first.get(10, java.util.concurrent.TimeUnit.SECONDS);
            second.get(10, java.util.concurrent.TimeUnit.SECONDS);
        } finally { pool.shutdownNow(); }
        check(bank.getBalance(a) == 100_000 && bank.getBalance(b) == 100_000, "Встречные переводы");
        System.out.println("OK: 20000 встречных переводов");
    }

    private static void testOverflow() {
        Bank bank = new Bank();
        int a = bank.createAccount(100), b = bank.createAccount(Long.MAX_VALUE);
        try {
            bank.transfer(a, b, 1);
            throw new AssertionError("Ожидалось переполнение");
        } catch (ArithmeticException expected) { }
        check(bank.getBalance(a) == 100 && bank.getBalance(b) == Long.MAX_VALUE,
                "Переполнение не меняет балансы");
        System.out.println("OK: защита от переполнения");
    }

    private static void expectException(Runnable task, String name) {
        try {
            task.run();
            throw new AssertionError("Ожидалось исключение: " + name);
        } catch (IllegalArgumentException expected) {
            // Некорректные данные были правильно отклонены.
        }
    }

    private static void check(boolean condition, String name) {
        if (!condition) {
            throw new AssertionError("Тест не пройден: " + name);
        }
    }
}
