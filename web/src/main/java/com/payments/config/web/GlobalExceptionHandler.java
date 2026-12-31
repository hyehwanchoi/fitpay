package com.payments.config.web;

import com.payments.common.BusinessException;
import com.payments.common.ErrorCode;
import java.net.URI;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler
    ProblemDetail business(BusinessException e) {
        return problem(e.errorCode(), e.getMessage());
    }

    @ExceptionHandler
    ProblemDetail invalid(MethodArgumentNotValidException e) {
        ProblemDetail body = problem(ErrorCode.INVALID_INPUT, ErrorCode.INVALID_INPUT.message());
        body.setProperty(
                "errors",
                e.getFieldErrors().stream()
                        .map(
                                f ->
                                        Map.of(
                                                "field",
                                                f.getField(),
                                                "message",
                                                String.valueOf(f.getDefaultMessage())))
                        .toList());
        return body;
    }

    @ExceptionHandler
    ProblemDetail concurrent(OptimisticLockingFailureException e) {
        return problem(ErrorCode.CONCURRENT_UPDATE, ErrorCode.CONCURRENT_UPDATE.message());
    }

    @ExceptionHandler
    ProblemDetail unknown(Exception e) {
        if (e instanceof ErrorResponse known) {
            return problem(
                    ErrorCode.INVALID_INPUT, known.getBody().getDetail(), known.getStatusCode());
        }
        log.error("처리하지 못한 오류", e);
        return problem(ErrorCode.INTERNAL_ERROR, ErrorCode.INTERNAL_ERROR.message());
    }

    static ProblemDetail problem(ErrorCode code, String detail) {
        return problem(code, detail, HttpStatusCode.valueOf(code.status()));
    }

    private static ProblemDetail problem(ErrorCode code, String detail, HttpStatusCode status) {
        ProblemDetail body = ProblemDetail.forStatusAndDetail(status, detail);
        body.setType(URI.create("https://payments.local/errors/" + code));
        body.setTitle(code.message());
        body.setProperty("code", code.name());
        body.setProperty("traceId", MDC.get(TraceIdFilter.KEY));
        return body;
    }
}
