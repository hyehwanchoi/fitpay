package com.payments.member;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import com.payments.common.ErrorCode;
import com.payments.common.Money;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class MemberServiceTest {

    @Mock MemberRepository members;
    @Mock LoadWalletBalancePort walletBalance;
    @Mock PasswordHasherPort hasher;
    @Mock ActiveOrderPort activeOrders;
    @InjectMocks MemberService service;

    MemberService.JoinCommand command =
            new MemberService.JoinCommand("kim@book.com", "password1!", "김책", 2);

    @Test
    void 처음_보는_이메일이면_저장한다() {
        given(members.saveAndFlush(any())).willAnswer(call -> call.getArgument(0));

        given(hasher.hash("password1!")).willReturn("해시");

        assertThat(service.join(command).passwordHash()).isEqualTo("해시");
    }

    @Test
    void 이미_있는_이메일이면_저장하지_않는다() {
        given(members.existsByEmail(Email.of("kim@book.com"))).willReturn(true);

        assertThatThrownBy(() -> service.join(command))
                .extracting("errorCode")
                .isEqualTo(ErrorCode.MEMBER_EMAIL_DUPLICATED);
        verify(members, never()).saveAndFlush(any());
    }

    @Test
    void 빌린_책이_있으면_탈퇴할_수_없다() {
        given(members.findById(1L))
                .willReturn(Optional.of(Member.join(Email.of("kim@book.com"), "해시", "김책", 2)));
        given(activeOrders.hasActiveOrder(1L)).willReturn(true);

        assertThatThrownBy(() -> service.withdraw(1L))
                .extracting("errorCode")
                .isEqualTo(ErrorCode.MEMBER_HAS_ACTIVE_ORDER);
    }

    @Test
    void 잔액이_있으면_탈퇴할_수_없다() {
        given(members.findById(1L))
                .willReturn(Optional.of(Member.join(Email.of("kim@book.com"), "해시", "김책", 2)));
        given(walletBalance.balanceOf(1L)).willReturn(Money.of(500));

        assertThatThrownBy(() -> service.withdraw(1L))
                .extracting("errorCode")
                .isEqualTo(ErrorCode.MEMBER_HAS_BALANCE);
    }
}
