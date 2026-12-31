package com.payments.member;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.payments.common.BusinessException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class MemberTest {

    Member member = Member.join(Email.of("kim@book.com"), "해시", "김책", 2);

    @Test
    void 가입하면_활동_중이다() {
        assertThat(member.isActive()).isTrue();
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 7})
    void 레벨은_1부터_6까지다(int level) {
        assertThatThrownBy(() -> member.change("김책", level)).isInstanceOf(BusinessException.class);
    }

    @Test
    void 탈퇴하면_개인정보가_지워진다() {
        member.withdraw();

        assertThat(member.isActive()).isFalse();
        assertThat(member.name()).isEqualTo("탈퇴회원");
        assertThat(member.email().value()).endsWith("@deleted.invalid");
    }

    @Test
    void 두_번_탈퇴할_수_없다() {
        member.withdraw();

        assertThatThrownBy(member::withdraw).isInstanceOf(BusinessException.class);
    }
}
