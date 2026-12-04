package dev.seniortrainer.core.diagnostics;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ThreadDumpAnalyzerTest {

    private static final String TWO_THREAD_DEADLOCK = """
            "Thread-1" #11 prio=5 os_prio=0 tid=0x1 nid=0x1 waiting for monitor entry
               java.lang.Thread.State: BLOCKED (on object monitor)
                at com.example.A.method(A.java:10)
                - waiting to lock <0x000000076ab00000> (a java.lang.Object)
                - locked <0x000000076ac00000> (a java.lang.Object)

            "Thread-2" #12 prio=5 os_prio=0 tid=0x2 nid=0x2 waiting for monitor entry
               java.lang.Thread.State: BLOCKED (on object monitor)
                at com.example.B.method(B.java:20)
                - waiting to lock <0x000000076ac00000> (a java.lang.Object)
                - locked <0x000000076ab00000> (a java.lang.Object)
            """;

    private static final String THREE_THREAD_CYCLE = """
            "Thread-A" #21 prio=5 os_prio=0 tid=0x21 nid=0x21 waiting for monitor entry
               java.lang.Thread.State: BLOCKED (on object monitor)
                at com.example.A.step(A.java:1)
                - waiting to lock <0x00000000000000a2> (a java.lang.Object)
                - locked <0x00000000000000a1> (a java.lang.Object)

            "Thread-B" #22 prio=5 os_prio=0 tid=0x22 nid=0x22 waiting for monitor entry
               java.lang.Thread.State: BLOCKED (on object monitor)
                at com.example.B.step(B.java:2)
                - waiting to lock <0x00000000000000a3> (a java.lang.Object)
                - locked <0x00000000000000a2> (a java.lang.Object)

            "Thread-C" #23 prio=5 os_prio=0 tid=0x23 nid=0x23 waiting for monitor entry
               java.lang.Thread.State: BLOCKED (on object monitor)
                at com.example.C.step(C.java:3)
                - waiting to lock <0x00000000000000a1> (a java.lang.Object)
                - locked <0x00000000000000a3> (a java.lang.Object)
            """;

    private static final String ONE_WAY_WAIT = """
            "Thread-1" #31 prio=5 os_prio=0 tid=0x31 nid=0x31 waiting for monitor entry
               java.lang.Thread.State: BLOCKED (on object monitor)
                at com.example.A.method(A.java:10)
                - waiting to lock <0x00000000000000b1> (a java.lang.Object)
                - locked <0x00000000000000b2> (a java.lang.Object)

            "Thread-2" #32 prio=5 os_prio=0 tid=0x32 nid=0x32 runnable
               java.lang.Thread.State: RUNNABLE
                at com.example.B.method(B.java:20)
                - locked <0x00000000000000b1> (a java.lang.Object)

            "Thread-3" #33 prio=5 os_prio=0 tid=0x33 nid=0x33 waiting for monitor entry
               java.lang.Thread.State: BLOCKED (on object monitor)
                at com.example.C.method(C.java:30)
                - waiting to lock <0x00000000000000b2> (a java.lang.Object)
            """;

    private static final String NO_MONITOR_WAITS = """
            "main" #1 prio=5 os_prio=0 tid=0x01 nid=0x01 runnable
               java.lang.Thread.State: RUNNABLE
                at com.example.Main.main(Main.java:5)

            "Reference Handler" #2 daemon prio=10 os_prio=0 tid=0x02 nid=0x02 waiting on condition
               java.lang.Thread.State: WAITING (on object monitor)
                at java.lang.Object.wait0(Native Method)
                at java.lang.ref.Reference.waitForReferencePendingList(Reference.java:186)
            """;

    @Test
    void findsTwoThreadDeadlock() {
        assertThat(ThreadDumpAnalyzer.findDeadlockedThreads(TWO_THREAD_DEADLOCK))
                .containsExactlyInAnyOrder("Thread-1", "Thread-2");
    }

    @Test
    void findsThreeThreadCycle() {
        assertThat(ThreadDumpAnalyzer.findDeadlockedThreads(THREE_THREAD_CYCLE))
                .containsExactlyInAnyOrder("Thread-A", "Thread-B", "Thread-C");
    }

    @Test
    void returnsEmptyForOneWayWait() {
        assertThat(ThreadDumpAnalyzer.findDeadlockedThreads(ONE_WAY_WAIT)).isEmpty();
    }

    @Test
    void returnsEmptyWhenThereAreNoMonitorWaits() {
        assertThat(ThreadDumpAnalyzer.findDeadlockedThreads(NO_MONITOR_WAITS)).isEmpty();
    }
}
