package com.payments.connect;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.payments.common.ErrorCode;
import com.payments.member.MemberService;
import com.payments.support.AbstractServiceTest;
import com.payments.support.OtherServices;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class WithdrawTest extends AbstractServiceTest {

    @Autowired MemberService members;

    long member() {
        return members.join(
                        new MemberService.JoinCommand(
                                UUID.randomUUID() + "@book.com", "password1!", "김책", 2))
                .id();
    }

    @Test
    void 남은_돈이_없으면_탈퇴한다() {
        long id = member();
        OtherServices.reply("/internal/members/" + id + "/has-active-order", 200, "false");
        OtherServices.reply("/internal/wallets/" + id + "/balance", 200, "{\"amount\": 0}");

        members.withdraw(id);

        assertThat(members.get(id).isActive()).isFalse();
    }

    @Test
    void 지갑에_물어볼_수_없으면_탈퇴하지_않는다() {
        long id = member();
        OtherServices.reply("/internal/members/" + id + "/has-active-order", 200, "false");

        assertThatThrownBy(() -> members.withdraw(id))
                .extracting("errorCode")
                .isEqualTo(ErrorCode.SERVICE_UNAVAILABLE);
        assertThat(members.get(id).isActive()).isTrue();
    }
}
