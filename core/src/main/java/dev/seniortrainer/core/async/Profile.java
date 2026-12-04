package dev.seniortrainer.core.async;

import java.util.List;

public record Profile(User user, List<Order> orders) {

    public Profile {
        orders = List.copyOf(orders);
    }
}
