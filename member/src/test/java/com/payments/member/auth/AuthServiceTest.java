package com.payments.member.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;

import com.payments.common.AccessTokenBlacklistPort;
import com.payments.common.BusinessException;
import com.payments.common.ErrorCode;
import com.payments.member.Email;
import com.payments.member.Member;
import com.payments.member.MemberRepository;
import com.payments.member.PasswordHasherPort;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock MemberRepository members;
    @Mock PasswordHasherPort hasher;
    @Mock JwtProvider jwt;
    @Mock RefreshTokenStorePort refreshTokens;
    @Mock AccessTokenBlacklistPort blacklist;
    @InjectMocks AuthService service;

    @Test
    void 맞으면_토큰을_준다() {
        Member member = mock(Member.class);
        given(member.isActive()).willReturn(true);
        given(member.passwordHash()).willReturn("해시");
        given(member.id()).willReturn(1L);
        given(members.findByEmail(Email.of("kim@book.com"))).willReturn(Optional.of(member));
        given(hasher.matches("password1!", "해시")).willReturn(true);
        given(jwt.issue(any())).willReturn("토큰");

        assertThat(service.login("kim@book.com", "password1!").accessToken()).isEqualTo("토큰");
    }

    @Test
    void 없는_이메일과_틀린_비밀번호는_같은_오류다() {
        Member member = Member.join(Email.of("kim@book.com"), "해시", "김책", 2);
        given(members.findByEmail(member.email())).willReturn(Optional.of(member));

        assertThat(errorOf("kim@book.com"))
                .isEqualTo(errorOf("nobody@book.com"))
                .isEqualTo(ErrorCode.AUTH_INVALID_CREDENTIALS);
    }

    ErrorCode errorOf(String email) {
        try {
            service.login(email, "wrong");
            return null;
        } catch (BusinessException e) {
            return e.errorCode();
        }
    }
}
