package com.payments.member;

import static org.assertj.core.api.Assertions.assertThat;

import com.payments.support.AbstractIntegrationTest;
import com.payments.support.Concurrent;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class MemberChangeTest extends AbstractIntegrationTest {

    @Autowired MemberService service;

    @Test
    void 두_곳에서_동시에_저장하면_한_곳만_성공한다() throws Exception {
        Member m =
                service.join(
                        new MemberService.JoinCommand(
                                UUID.randomUUID() + "@book.com", "password1!", "김책", 2));

        List<Throwable> failures =
                Concurrent.run(
                        2,
                        i ->
                                service.change(
                                        new MemberService.ChangeCommand(
                                                m.id(), "이름" + i, 3, m.version())));

        assertThat(failures).hasSize(1);
    }

    @Test
    void 탈퇴하면_같은_이메일로_다시_가입할_수_있다() {
        var command =
                new MemberService.JoinCommand(
                        UUID.randomUUID() + "@book.com", "password1!", "김책", 2);
        Member first = service.join(command);
        service.withdraw(first.id());

        assertThat(service.join(command).id()).isNotEqualTo(first.id());
    }
}
