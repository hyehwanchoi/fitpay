package com.payments.member.auth;

import com.payments.common.AccessTokenBlacklistPort;
import com.payments.common.BusinessException;
import com.payments.common.ErrorCode;
import com.payments.common.MemberPrincipal;
import com.payments.member.Email;
import com.payments.member.Member;
import com.payments.member.MemberRepository;
import com.payments.member.PasswordHasherPort;
import java.security.SecureRandom;
import java.util.Base64;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class AuthService {

    private static final SecureRandom RANDOM = new SecureRandom();

    private final MemberRepository members;
    private final PasswordHasherPort hasher;
    private final JwtProvider jwt;
    private final RefreshTokenStorePort refreshTokens;
    private final AccessTokenBlacklistPort blacklist;

    public AuthService(
            MemberRepository members,
            PasswordHasherPort hasher,
            JwtProvider jwt,
            RefreshTokenStorePort refreshTokens,
            AccessTokenBlacklistPort blacklist) {
        this.members = members;
        this.hasher = hasher;
        this.jwt = jwt;
        this.refreshTokens = refreshTokens;
        this.blacklist = blacklist;
    }

    public Tokens login(String email, String password) {
        return members.findByEmail(Email.of(email))
                .filter(Member::isActive)
                .filter(m -> hasher.matches(password, m.passwordHash()))
                .map(this::issue)
                .orElseThrow(() -> new BusinessException(ErrorCode.AUTH_INVALID_CREDENTIALS));
    }

    public Tokens refresh(String refreshToken) {
        return refreshTokens
                .consume(refreshToken)
                .flatMap(members::findById)
                .filter(Member::isActive)
                .map(this::issue)
                .orElseThrow(() -> new BusinessException(ErrorCode.AUTH_UNAUTHORIZED));
    }

    public void logout(MemberPrincipal me, String refreshToken) {
        blacklist.block(me.tokenId(), me.expiresAt());
        refreshTokens.consume(refreshToken);
    }

    private Tokens issue(Member member) {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        String refreshToken = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        refreshTokens.save(refreshToken, member.id());
        return new Tokens(jwt.issue(member), refreshToken);
    }

    public record Tokens(String accessToken, String refreshToken) {
        @Override
        public String toString() {
            return "Tokens";
        }
    }
}
