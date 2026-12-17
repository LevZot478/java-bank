package lab.bank;

import java.util.Arrays;

/** Сравнение времени одной и той же нагрузки по объёму при разном числе потоков. */
public class Benchmark {
    private static long run(int threads, int count) throws Exception {
        Bank bank = new Bank();
        for (int i = 0; i < 32; i++) bank.createAccount(1_000_000);
        long start = System.nanoTime();
        bank.simulate(threads, count);
        return System.nanoTime() - start;
    }
    public static void main(String[] args) throws Exception {
        int[] counts = {1, 2, 4, 8, 12};
        System.out.println("threads,attempts,median_ms");
        for (int threads : counts) {
            run(threads, 10000);
            long[] times = new long[5];
            for (int i = 0; i < times.length; i++) times[i] = run(threads, 100000);
            Arrays.sort(times);
            System.out.printf(java.util.Locale.ROOT, "%d,100000,%.3f%n", threads, times[2] / 1e6);
        }
    }
}
