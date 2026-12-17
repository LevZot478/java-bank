package lab.bank;

/**
 * Один банковский счёт. Монитор самого объекта используется как блокировка.
 * Все операции изменения баланса синхронизированы.
 */
public class BankAccount {
    private final int id;
    private long balanceKopecks;

    public BankAccount(int id, long initialBalanceKopecks) {
        if (initialBalanceKopecks < 0) {
            throw new IllegalArgumentException("Начальный баланс не может быть отрицательным");
        }
        this.id = id;
        this.balanceKopecks = initialBalanceKopecks;
    }

    public int getId() {
        return id;
    }

    public synchronized long getBalance() {
        return balanceKopecks;
    }

    /** Пополнение; сумму проверяет Bank. */
    public synchronized void deposit(long amount) {
        if (amount <= 0) {
            throw new IllegalArgumentException("Сумма должна быть положительной");
        }
        balanceKopecks = Math.addExact(balanceKopecks, amount);
    }

    /** Списание; возвращает false, если денег недостаточно. */
    public synchronized boolean withdraw(long amount) {
        if (amount <= 0) {
            throw new IllegalArgumentException("Сумма должна быть положительной");
        }
        if (balanceKopecks < amount) {
            return false;
        }
        balanceKopecks -= amount;
        return true;
    }
}
