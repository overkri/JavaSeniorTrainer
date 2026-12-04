package dev.seniortrainer.core.concurrency;

public final class SafeSingleton {

    private SafeSingleton() {
    }

    private static final class Holder {
        private static final SafeSingleton INSTANCE = new SafeSingleton();
    }

    public static SafeSingleton getInstance() {
        return Holder.INSTANCE;
    }
}
