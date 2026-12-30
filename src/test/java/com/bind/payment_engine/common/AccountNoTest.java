package com.bind.payment_engine.common;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AccountNoTest {

    @Test
    void normalisesRawInputAtBoundary() {
        AccountNo acc = AccountNo.normalise("  in-hdfc-00012345  ");
        assertThat(acc.value()).isEqualTo("IN-HDFC-00012345");
    }

    @Test
    void strictOfRejectsUnnormalisedOrInvalidInput() {
        assertThatThrownBy(() -> AccountNo.of("in-hdfc-001")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> AccountNo.of(" ACC-1 ")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> AccountNo.of("   ")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> AccountNo.of("A".repeat(35))).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void masksValueInToString() {
        assertThat(AccountNo.of("IN-HDFC-00012345").toString()).isEqualTo("****2345");
        assertThat(AccountNo.of("1234").toString()).isEqualTo("****");
        assertThat(AccountNo.of("SYS-INR-FUNDING").toString()).isEqualTo("****DING");
    }
}
