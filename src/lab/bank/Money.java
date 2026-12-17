package lab.bank;

import java.math.BigDecimal;

/** Деньги хранятся в целых копейках, чтобы избежать ошибок double. */
public final class Money {
    private Money() { }

    public static String format(long kopecks) {
        return BigDecimal.valueOf(kopecks, 2).toPlainString();
    }

    public static long parse(String rubles) {
        try {
            return new BigDecimal(rubles.trim().replace(',', '.'))
                    .movePointRight(2)
                    .longValueExact();
        } catch (NumberFormatException | ArithmeticException e) {
            throw new IllegalArgumentException("Введите сумму в рублях, например 1500.50");
        }
    }
}
