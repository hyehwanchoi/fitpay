package com.payments.member;

import com.payments.common.BusinessException;
import com.payments.common.ErrorCode;
import com.payments.common.Money;
import com.payments.member.auth.RefreshTokenStorePort;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class MemberService {

    private final MemberRepository members;
    private final LoadWalletBalancePort walletBalance;
    private final PasswordHasherPort hasher;
    private final ActiveOrderPort activeOrders;
    private final RefreshTokenStorePort refreshTokens;

    public MemberService(
            MemberRepository members,
            LoadWalletBalancePort walletBalance,
            PasswordHasherPort hasher,
            ActiveOrderPort activeOrders,
            RefreshTokenStorePort refreshTokens) {
        this.members = members;
        this.walletBalance = walletBalance;
        this.hasher = hasher;
        this.activeOrders = activeOrders;
        this.refreshTokens = refreshTokens;
    }

    public Member join(JoinCommand command) {
        Email email = Email.of(command.email());
        if (members.existsByEmail(email)) {
            throw new BusinessException(ErrorCode.MEMBER_EMAIL_DUPLICATED);
        }
        try {
            return members.saveAndFlush(
                    Member.join(
                            email,
                            hasher.hash(command.password()),
                            command.name(),
                            command.readingLevel()));
        } catch (DataIntegrityViolationException e) {
            // 확인과 저장 사이에 다른 요청이 먼저 가입했다.
            throw new BusinessException(ErrorCode.MEMBER_EMAIL_DUPLICATED);
        }
    }

    @Transactional(readOnly = true)
    public Member get(long id) {
        return members.findById(id)
                .orElseThrow(() -> new BusinessException(ErrorCode.MEMBER_NOT_FOUND));
    }

    public Member change(ChangeCommand command) {
        Member member = get(command.id());
        if (member.version() != command.version()) {
            throw new BusinessException(ErrorCode.CONCURRENT_UPDATE);
        }
        member.change(command.name(), command.readingLevel());
        return members.saveAndFlush(member);
    }

    public void withdraw(long id) {
        Member member = get(id);
        if (activeOrders.hasActiveOrder(id)) {
            throw new BusinessException(ErrorCode.MEMBER_HAS_ACTIVE_ORDER);
        }
        if (!walletBalance.balanceOf(id).equals(Money.zero())) {
            throw new BusinessException(ErrorCode.MEMBER_HAS_BALANCE);
        }
        member.withdraw();
        refreshTokens.revokeAll(id);
    }

    public record ChangeCommand(long id, String name, int readingLevel, long version) {}

    public record JoinCommand(String email, String password, String name, int readingLevel) {}
}
