package lab.bank;

import java.time.Instant;

/** Одна запись в журнале операций. */
public class Transaction {
    private final long number;
    private final Instant timestamp;
    private final String threadName;
    private final String type;
    private final int fromId;
    private final int toId;
    private final long amountKopecks;
    private final boolean successful;

    public Transaction(long number, String type, int fromId, int toId,
                       long amountKopecks, boolean successful) {
        this.number = number;
        this.timestamp = Instant.now();
        this.threadName = Thread.currentThread().getName();
        this.type = type;
        this.fromId = fromId;
        this.toId = toId;
        this.amountKopecks = amountKopecks;
        this.successful = successful;
    }

    public long getNumber() { return number; }
    public String getType() { return type; }
    public boolean isSuccessful() { return successful; }

    public String toCsv() {
        return number + "," + timestamp + "," + threadName + "," + type + "," +
                accountLabel(fromId) + "," + accountLabel(toId) + "," +
                Money.format(amountKopecks) + "," + (successful ? "OK" : "REJECTED");
    }

    private static String accountLabel(int id) {
        return id < 0 ? "-" : Integer.toString(id);
    }

    @Override
    public String toString() {
        return "#" + number + " [" + threadName + "] " + type +
                " (" + accountLabel(fromId) + " -> " + accountLabel(toId) +
                "), сумма " + Money.format(amountKopecks) + " руб., " +
                (successful ? "успешно" : "отклонено");
    }
}
