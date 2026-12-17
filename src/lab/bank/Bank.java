package lab.bank;

import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

/** Банк, безопасный для одновременных переводов из разных потоков. */
public class Bank {
    private final Map<Integer, BankAccount> accounts = new ConcurrentHashMap<>();
    private final AtomicInteger nextId = new AtomicInteger(1);
    private final AtomicLong nextTransactionNumber = new AtomicLong();
    private final ConcurrentLinkedQueue<Transaction> journal = new ConcurrentLinkedQueue<>();
    private final AtomicLong successfulTransfers = new AtomicLong();
    private final AtomicLong rejectedTransfers = new AtomicLong();

    public int createAccount(long initialBalance) {
        if (initialBalance < 0) {
            throw new IllegalArgumentException("Начальный баланс не может быть отрицательным");
        }
        int id = nextId.getAndIncrement();
        accounts.put(id, new BankAccount(id, initialBalance));
        log("CREATE", -1, id, initialBalance, true);
        return id;
    }

    public void deposit(int accountId, long amount) {
        checkAmount(amount);
        BankAccount account = requireAccount(accountId);
        synchronized (account) {
            account.deposit(amount);
            log("DEPOSIT", -1, accountId, amount, true);
        }
    }

    public boolean withdraw(int accountId, long amount) {
        checkAmount(amount);
        BankAccount account = requireAccount(accountId);
        synchronized (account) {
            boolean ok = account.withdraw(amount);
            log("WITHDRAW", accountId, -1, amount, ok);
            return ok;
        }
    }

    /**
     * Атомарный перевод с упорядоченным захватом блокировок.
     * Блокируем сначала счёт с меньшим id, затем с большим — это исключает deadlock.
     */
    public boolean transfer(int fromId, int toId, long amount) {
        checkAmount(amount);
        if (fromId == toId) {
            throw new IllegalArgumentException("Нельзя перевести деньги на тот же счёт");
        }
        BankAccount from = requireAccount(fromId);
        BankAccount to = requireAccount(toId);
        BankAccount first = fromId < toId ? from : to;
        BankAccount second = fromId < toId ? to : from;

        synchronized (first) {
            synchronized (second) {
                if (from.getBalance() < amount) {
                    rejectedTransfers.incrementAndGet();
                    log("TRANSFER", fromId, toId, amount, false);
                    return false;
                }
                // Проверяем переполнение ДО списания: перевод либо полностью проходит, либо нет.
                Math.addExact(to.getBalance(), amount);
                from.withdraw(amount);
                to.deposit(amount);
                successfulTransfers.incrementAndGet();
                log("TRANSFER", fromId, toId, amount, true);
                return true;
            }
        }
    }

    public long getBalance(int accountId) {
        return requireAccount(accountId).getBalance();
    }

    /** Вызывается после завершения рабочих потоков (не во время переводов). */
    public long totalBalance() {
        long result = 0;
        for (BankAccount account : accounts.values()) {
            result = Math.addExact(result, account.getBalance());
        }
        return result;
    }

    /** Снимок для меню; вызывается, когда симуляция уже завершилась. */
    public Map<Integer, Long> balancesSnapshot() {
        Map<Integer, Long> result = new TreeMap<>();
        for (BankAccount account : accounts.values()) {
            result.put(account.getId(), account.getBalance());
        }
        return result;
    }

    public List<Transaction> journalSnapshot() {
        List<Transaction> result = new ArrayList<>(journal);
        result.sort(Comparator.comparingLong(Transaction::getNumber));
        return result;
    }

    public void saveJournal(Path path) throws IOException {
        try (BufferedWriter writer = Files.newBufferedWriter(path, StandardCharsets.UTF_8)) {
            writer.write("number,timestamp,thread,type,from,to,amount_rub,status");
            writer.newLine();
            for (Transaction transaction : journalSnapshot()) {
                writer.write(transaction.toCsv());
                writer.newLine();
            }
        }
    }

    public long getSuccessfulTransfers() { return successfulTransfers.get(); }
    public long getRejectedTransfers() { return rejectedTransfers.get(); }

    /** Запускает заданное количество рабочих потоков и тысячи случайных переводов. */
    public SimulationResult simulate(int threadCount, int transferCount) throws InterruptedException {
        if (threadCount < 1 || threadCount > 128) {
            throw new IllegalArgumentException("Число потоков должно быть от 1 до 128");
        }
        if (transferCount < 1 || transferCount > 1_000_000) {
            throw new IllegalArgumentException("Число переводов должно быть от 1 до 1000000");
        }
        List<Integer> ids = new ArrayList<>(accounts.keySet());
        if (ids.size() < 2) {
            throw new IllegalStateException("Для переводов нужно хотя бы два счёта");
        }
        long totalBefore = totalBalance();
        long successesBefore = successfulTransfers.get();
        long failuresBefore = rejectedTransfers.get();
        AtomicInteger workerNumber = new AtomicInteger(1);
        ExecutorService executor = Executors.newFixedThreadPool(threadCount, runnable ->
                new Thread(runnable, "bank-worker-" + workerNumber.getAndIncrement()));
        long started = System.nanoTime();

        try {
            List<Future<?>> tasks = new ArrayList<>();
            for (int worker = 0; worker < threadCount; worker++) {
                final int countForWorker = transferCount / threadCount +
                        (worker < transferCount % threadCount ? 1 : 0);
                tasks.add(executor.submit(() -> {
                    ThreadLocalRandom random = ThreadLocalRandom.current();
                    for (int i = 0; i < countForWorker; i++) {
                        int fromIndex = random.nextInt(ids.size());
                        int toIndex = random.nextInt(ids.size() - 1);
                        if (toIndex >= fromIndex) {
                            toIndex++;
                        }
                        int fromId = ids.get(fromIndex);
                        int toId = ids.get(toIndex);
                        long amount = random.nextLong(100, 100_001); // 1.00–1000.00 руб.
                        transfer(fromId, toId, amount);
                    }
                }));
            }
            for (Future<?> task : tasks) {
                try {
                    task.get(); // Ожидаем окончания и замечаем ошибки рабочих потоков.
                } catch (ExecutionException e) {
                    throw new IllegalStateException("Ошибка в рабочем потоке", e.getCause());
                }
            }
        } finally {
            executor.shutdownNow(); // В нормальном случае все задачи уже завершились.
        }

        long elapsedMillis = (System.nanoTime() - started) / 1_000_000;
        long totalAfter = totalBalance();
        if (totalBefore != totalAfter) {
            throw new IllegalStateException("Нарушена сохранность общей суммы денег!");
        }
        long successful = successfulTransfers.get() - successesBefore;
        long rejected = rejectedTransfers.get() - failuresBefore;
        if (successful + rejected != transferCount) {
            throw new IllegalStateException("Не все переводы были учтены в статистике!");
        }
        return new SimulationResult(threadCount, transferCount, successful, rejected,
                totalBefore, totalAfter, elapsedMillis);
    }

    private BankAccount requireAccount(int id) {
        BankAccount account = accounts.get(id);
        if (account == null) {
            throw new IllegalArgumentException("Счёт №" + id + " не найден");
        }
        return account;
    }

    private static void checkAmount(long amount) {
        if (amount <= 0) {
            throw new IllegalArgumentException("Сумма должна быть положительной");
        }
    }

    private void log(String type, int from, int to, long amount, boolean successful) {
        long number = nextTransactionNumber.incrementAndGet();
        journal.add(new Transaction(number, type, from, to, amount, successful));
    }
}
