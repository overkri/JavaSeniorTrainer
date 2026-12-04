package dev.seniortrainer.core.diagnostics;

import java.util.Set;

/**
 * Упражнение m06.ex1: разбор thread dump.
 *
 * <p>На вход подаётся текстовый дамп {@code jstack}. Найдите потоки, которые
 * образуют цикл ожидания мониторов: A ждёт lock, удерживаемый B; B ждёт lock,
 * удерживаемый C; ...; последний ждёт lock, удерживаемый A.</p>
 *
 * <p>Формат строк, на которые можно опираться:</p>
 * <pre>
 * "Thread-1" #11 ... waiting for monitor entry
 *    java.lang.Thread.State: BLOCKED (on object monitor)
 *         at com.example.A.method(A.java:10)
 *         - waiting to lock &lt;0x000000076ab00000&gt; (a java.lang.Object)
 *         - locked &lt;0x000000076ac00000&gt; (a java.lang.Object)
 * </pre>
 *
 * <p>Верните имена всех потоков, входящих хотя бы в один цикл. Если циклов нет —
 * пустое множество. Секцию {@code Found one Java-level deadlock} можно не
 * парсить: она не всегда присутствует, а стеков достаточно.</p>
 */
public final class ThreadDumpAnalyzer {

    private ThreadDumpAnalyzer() {
    }

    public static Set<String> findDeadlockedThreads(String threadDump) {
        throw new UnsupportedOperationException("TODO m06.ex1: реализуйте поиск циклов ожидания");
    }
}
