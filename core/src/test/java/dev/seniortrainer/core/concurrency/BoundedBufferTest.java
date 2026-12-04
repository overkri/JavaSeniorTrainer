package dev.seniortrainer.core.concurrency;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.assertj.core.api.Assertions.assertThat;

@Timeout(20)
class BoundedBufferTest {

    @Test
    void putThenTakePreservesFifo() throws Exception {
        BoundedBuffer<Integer> buffer = new BoundedBuffer<>(2);
        buffer.put(1);
        buffer.put(2);

        assertThat(buffer.take()).isEqualTo(1);
        assertThat(buffer.take()).isEqualTo(2);
    }

    @Test
    void putBlocksWhenFullAndWakesAfterTake() throws Exception {
        BoundedBuffer<Integer> buffer = new BoundedBuffer<>(1);
        buffer.put(1);

        ExecutorService pool = Executors.newSingleThreadExecutor();
        try {
            Future<?> blockedPut = pool.submit(() -> {
                buffer.put(2);
                return null;
            });

            Thread.sleep(150);
            assertThat(blockedPut.isDone()).isFalse();

            assertThat(buffer.take()).isEqualTo(1);
            blockedPut.get(2, TimeUnit.SECONDS);
            assertThat(buffer.take()).isEqualTo(2);
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    void takeBlocksWhenEmptyAndWakesAfterPut() throws Exception {
        BoundedBuffer<Integer> buffer = new BoundedBuffer<>(1);

        ExecutorService pool = Executors.newSingleThreadExecutor();
        try {
            Future<Integer> blockedTake = pool.submit(buffer::take);

            Thread.sleep(150);
            assertThat(blockedTake.isDone()).isFalse();

            buffer.put(42);
            assertThat(blockedTake.get(2, TimeUnit.SECONDS)).isEqualTo(42);
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    void supportsManyProducersAndConsumersWithoutLosingItems() throws Exception {
        int producerCount = 4;
        int consumerCount = 4;
        int itemsPerProducer = 200;
        BoundedBuffer<Integer> buffer = new BoundedBuffer<>(32);
        Set<Integer> consumed = ConcurrentHashMap.newKeySet();
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(producerCount + consumerCount);

        try {
            List<Future<?>> futures = new ArrayList<>();
            for (int producer = 0; producer < producerCount; producer++) {
                int base = producer * itemsPerProducer;
                futures.add(pool.submit(() -> {
                    start.await();
                    for (int i = 0; i < itemsPerProducer; i++) {
                        buffer.put(base + i);
                    }
                    return null;
                }));
            }
            for (int consumer = 0; consumer < consumerCount; consumer++) {
                futures.add(pool.submit(() -> {
                    start.await();
                    for (int i = 0; i < itemsPerProducer; i++) {
                        consumed.add(buffer.take());
                    }
                    return null;
                }));
            }

            start.countDown();
            for (Future<?> future : futures) {
                future.get(15, TimeUnit.SECONDS);
            }

            assertThat(consumed).hasSize(producerCount * itemsPerProducer);
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    void blockedTakeIsInterruptible() throws Exception {
        BoundedBuffer<Integer> buffer = new BoundedBuffer<>(1);
        AtomicBoolean interrupted = new AtomicBoolean();

        Thread consumer = new Thread(() -> {
            try {
                buffer.take();
            } catch (InterruptedException expected) {
                interrupted.set(true);
            }
        });
        consumer.start();

        awaitWaiting(consumer);
        consumer.interrupt();
        consumer.join(2_000);

        assertThat(interrupted).isTrue();
    }

    private static void awaitWaiting(Thread thread) throws InterruptedException {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(2);
        while (thread.getState() != Thread.State.WAITING && System.nanoTime() < deadline) {
            Thread.sleep(10);
        }
    }
}
