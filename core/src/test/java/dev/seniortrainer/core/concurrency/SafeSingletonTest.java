package dev.seniortrainer.core.concurrency;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;

class SafeSingletonTest {

    @Test
    void returnsTheSameInstanceUnderContention() throws Exception {
        int threadCount = 64;
        CyclicBarrier start = new CyclicBarrier(threadCount);
        ExecutorService pool = Executors.newFixedThreadPool(threadCount);
        try {
            List<Callable<SafeSingleton>> tasks = IntStream.range(0, threadCount)
                    .mapToObj(index -> (Callable<SafeSingleton>) () -> {
                        start.await(2, TimeUnit.SECONDS);
                        return SafeSingleton.getInstance();
                    })
                    .toList();

            List<Future<SafeSingleton>> futures = pool.invokeAll(tasks, 5, TimeUnit.SECONDS);
            List<SafeSingleton> instances = new ArrayList<>();
            for (Future<SafeSingleton> future : futures) {
                instances.add(future.get());
            }

            Set<SafeSingleton> unique = Collections.newSetFromMap(new IdentityHashMap<>());
            unique.addAll(instances);

            assertThat(unique).hasSize(1);
            assertThat(unique.iterator().next()).isNotNull();
        } finally {
            pool.shutdownNow();
        }
    }
}
