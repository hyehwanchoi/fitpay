package com.payments.config.idempotency;

import com.payments.common.BusinessException;
import com.payments.common.ErrorCode;
import com.payments.common.MemberPrincipal;
import jakarta.servlet.http.HttpServletRequest;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.List;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.reflect.MethodSignature;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

@Aspect
@Component
class IdempotencyAspect {

    private static final Logger log = LoggerFactory.getLogger(IdempotencyAspect.class);

    private final IdempotencyStore store;
    private final ObjectMapper json;
    private final HttpServletRequest request;

    IdempotencyAspect(IdempotencyStore store, ObjectMapper json, HttpServletRequest request) {
        this.store = store;
        this.json = json;
        this.request = request;
    }

    @Around("@annotation(com.payments.common.Idempotent)")
    Object once(ProceedingJoinPoint call) throws Throwable {
        String key = request.getHeader("Idempotency-Key");
        if (key == null || key.isBlank() || key.length() > 80) {
            throw new BusinessException(ErrorCode.IDEMPOTENCY_KEY_REQUIRED);
        }
        long memberId =
                Arrays.stream(call.getArgs())
                        .filter(MemberPrincipal.class::isInstance)
                        .map(a -> ((MemberPrincipal) a).memberId())
                        .findFirst()
                        .orElseThrow();

        String hash = hash(call);
        var saved = store.begin(memberId, key, hash);
        if (saved.isPresent()) {
            return replay(saved.get(), hash, call);
        }
        try {
            Object response = call.proceed();
            store.complete(memberId, key, json.writeValueAsString(response), null);
            return response;
        } catch (BusinessException e) {
            store.complete(memberId, key, null, e.errorCode().name());
            throw e;
        } catch (Throwable e) {
            store.remove(memberId, key); // 우리 잘못이면 다시 시도할 수 있게 한다.
            throw e;
        }
    }

    private Object replay(IdempotencyStore.Saved saved, String hash, ProceedingJoinPoint call) {
        if (!saved.requestHash().equals(hash)) {
            throw new BusinessException(ErrorCode.IDEMPOTENCY_KEY_REUSED);
        }
        if (saved.status().equals("IN_PROGRESS")) {
            throw new BusinessException(ErrorCode.IDEMPOTENCY_IN_PROGRESS);
        }
        log.atInfo()
                .addKeyValue("event.action", "idempotency.replayed")
                .log("idempotency.replayed");
        if (saved.errorCode() != null) {
            throw new BusinessException(ErrorCode.valueOf(saved.errorCode()));
        }
        var method = ((MethodSignature) call.getSignature()).getMethod();
        return json.readValue(saved.response(), json.constructType(method.getGenericReturnType()));
    }

    // 주소와 본문이 같은 요청인지 비교할 값. 회원 정보는 토큰이 바뀌면 달라지므로 뺀다.
    private String hash(ProceedingJoinPoint call) throws NoSuchAlgorithmException {
        List<Object> parts = new ArrayList<>(List.of(request.getRequestURI()));
        Arrays.stream(call.getArgs())
                .filter(a -> !(a instanceof MemberPrincipal))
                .forEach(parts::add);
        return HexFormat.of()
                .formatHex(
                        MessageDigest.getInstance("SHA-256").digest(json.writeValueAsBytes(parts)));
    }
}
