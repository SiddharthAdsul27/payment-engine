package com.bind.payment_engine.common;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class MoneyTest {

    @Test
    void normalisesScaleForEquality() {
        assertThat(Money.of("100")).isEqualTo(Money.of("100.00"));
        assertThat(Money.of("100.500")).isEqualTo(Money.ofPaise(10_050));
        assertThat(Money.of("0.000")).isEqualTo(Money.ZERO);
    }

    @Test
    void rejectsMoreThanTwoDecimalPlaces() {
        assertThatThrownBy(() -> Money.of("10.125"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rejectsOverflowBeyondNumeric19Scale2() {
        assertThatThrownBy(() -> Money.of(new BigDecimal("100000000000000000.00")))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void arithmeticAndSignHelpersWork() {
        Money a = Money.of("250.75");
        Money b = Money.of("100.25");

        assertThat(a.add(b)).isEqualTo(Money.of("351.00"));
        assertThat(b.subtract(a)).isEqualTo(Money.of("-150.50"));
        assertThat(b.subtract(a).isNegative()).isTrue();
        assertThat(a.isPositive()).isTrue();
        assertThat(Money.ZERO.isZero()).isTrue();
    }
}