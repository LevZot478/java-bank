package lab.bank;

/** Результаты моделирования множества одновременных переводов. */
public class SimulationResult {
    private final int threads;
    private final int attempts;
    private final long successful;
    private final long rejected;
    private final long totalBefore;
    private final long totalAfter;
    private final long elapsedMillis;

    public SimulationResult(int threads, int attempts, long successful, long rejected,
                            long totalBefore, long totalAfter, long elapsedMillis) {
        this.threads = threads;
        this.attempts = attempts;
        this.successful = successful;
        this.rejected = rejected;
        this.totalBefore = totalBefore;
        this.totalAfter = totalAfter;
        this.elapsedMillis = elapsedMillis;
    }

    public long getSuccessful() { return successful; }
    public long getRejected() { return rejected; }
    public long getTotalBefore() { return totalBefore; }
    public long getTotalAfter() { return totalAfter; }
    public int getAttempts() { return attempts; }

    @Override
    public String toString() {
        return "Потоков: " + threads + "\n" +
                "Попыток переводов: " + attempts + "\n" +
                "Успешных: " + successful + "\n" +
                "Отклонённых (недостаточно средств): " + rejected + "\n" +
                "Денег до переводов: " + Money.format(totalBefore) + " руб.\n" +
                "Денег после переводов: " + Money.format(totalAfter) + " руб.\n" +
                "Сохранение суммы: " + (totalBefore == totalAfter ? "ДА" : "НЕТ") + "\n" +
                "Время выполнения: " + elapsedMillis + " мс";
    }
}
