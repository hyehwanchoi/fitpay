package com.payments.member.auth;

import com.payments.member.Member;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Component;

/** 15분짜리 출입증(access 토큰)을 만든다. */
@Component
public class JwtProvider {

    static final Duration TTL = Duration.ofMinutes(15);

    private final JwtEncoder encoder;
    private final Clock clock;

    public JwtProvider(JwtEncoder encoder, Clock clock) {
        this.encoder = encoder;
        this.clock = clock;
    }

    public String issue(Member member) {
        Instant now = clock.instant();
        JwtClaimsSet claims =
                JwtClaimsSet.builder()
                        .subject(String.valueOf(member.id()))
                        .claim("role", member.role().name())
                        .id(UUID.randomUUID().toString())
                        .issuedAt(now)
                        .expiresAt(now.plus(TTL))
                        .build();
        return encoder.encode(
                        JwtEncoderParameters.from(
                                JwsHeader.with(MacAlgorithm.HS256).build(), claims))
                .getTokenValue();
    }
}
