package com.payments.connect;

import com.payments.member.MemberService;
import com.payments.order.application.MemberPort;
import org.springframework.stereotype.Component;

@Component
class MemberModuleAdapter implements MemberPort {

    private final MemberService members;

    MemberModuleAdapter(MemberService members) {
        this.members = members;
    }

    @Override
    public void requireActive(long memberId) {
        members.get(memberId).requireActive();
    }
}
