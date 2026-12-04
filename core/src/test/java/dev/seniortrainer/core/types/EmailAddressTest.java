package dev.seniortrainer.core.types;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class EmailAddressTest {

    @Test
    void normalizesValue() {
        assertThat(new EmailAddress("  User@Example.COM ").value())
                .isEqualTo("user@example.com");
    }

    @Test
    void equalsAndHashCodeFollowTheContract() {
        EmailAddress first = new EmailAddress("User@Example.com");
        EmailAddress second = new EmailAddress(" user@example.COM ");

        assertThat(first).isEqualTo(first);
        assertThat(first).isEqualTo(second);
        assertThat(second).isEqualTo(first);
        assertThat(first).hasSameHashCodeAs(second);
        assertThat(first).isNotEqualTo(null);
        assertThat(first).isNotEqualTo("user@example.com");
    }

    @Test
    void deduplicatesInsideHashSet() {
        Set<EmailAddress> addresses = new HashSet<>();
        addresses.add(new EmailAddress("User@Example.com"));
        addresses.add(new EmailAddress("user@example.COM"));
        addresses.add(new EmailAddress("other@example.com"));

        assertThat(addresses).hasSize(2);
    }

    @Test
    void rejectsInvalidInput() {
        assertThatThrownBy(() -> new EmailAddress(null))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new EmailAddress("   "))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new EmailAddress("not-an-email"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void toStringReturnsNormalizedValue() {
        assertThat(new EmailAddress(" User@Example.com ").toString())
                .isEqualTo("user@example.com");
    }
}
