package com.payments.member;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.payments.common.BusinessException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class EmailTest {

    @ParameterizedTest
    @ValueSource(strings = {"kim@book.com", " kim@book.com ", "KIM@Book.com"})
    void 대소문자와_공백이_달라도_같은_이메일이다(String input) {
        assertThat(Email.of(input)).isEqualTo(Email.of("kim@book.com"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "kim", "kim@", "@book.com", "kim@book"})
    void 형식이_틀리면_만들_수_없다(String input) {
        assertThatThrownBy(() -> Email.of(input)).isInstanceOf(BusinessException.class);
    }

    @Test
    void 출력하면_가려져서_나온다() {
        assertThat(Email.of("kim@book.com")).hasToString("k***@book.com");
    }
}
