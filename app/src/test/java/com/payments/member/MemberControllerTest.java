package com.payments.member;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.payments.common.BusinessException;
import com.payments.common.ErrorCode;
import com.payments.config.security.SecurityConfig;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

@WebMvcTest(MemberController.class)
@Import(SecurityConfig.class)
class MemberControllerTest {

    @Autowired MockMvc mvc;
    @MockitoBean MemberService service;
    @MockitoBean JwtDecoder jwtDecoder;

    @Test
    void 가입하면_201과_주소를_준다() throws Exception {
        given(service.join(any())).willReturn(Member.join(Email.of("kim@book.com"), "해시", "김책", 2));

        join("kim@book.com", "김책", 2)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("김책"))
                .andExpect(jsonPath("$.email").value("k***@book.com"));
    }

    @ParameterizedTest
    @CsvSource({"'',김책,2,email", "kim@book.com,'',2,name", "kim@book.com,김책,9,readingLevel"})
    void 잘못된_입력은_어느_칸인지_알려_준다(String email, String name, int level, String field) throws Exception {
        join(email, name, level)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT"))
                .andExpect(jsonPath("$.errors[0].field").value(field));
    }

    @Test
    void 중복이면_409와_추적_번호를_준다() throws Exception {
        given(service.join(any()))
                .willThrow(new BusinessException(ErrorCode.MEMBER_EMAIL_DUPLICATED));

        String traceId = "test-trace-0001";
        mvc.perform(request("kim@book.com", "김책", 2).header("X-Trace-Id", traceId))
                .andExpect(status().isConflict())
                .andExpect(header().string("X-Trace-Id", traceId))
                .andExpect(jsonPath("$.code").value("MEMBER_EMAIL_DUPLICATED"))
                .andExpect(jsonPath("$.traceId").value(traceId));
    }

    ResultActions join(String email, String name, int level) throws Exception {
        return mvc.perform(request(email, name, level));
    }

    MockHttpServletRequestBuilder request(String email, String name, int level) {
        return post("/api/v1/members")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                        """
                        {"email": "%s", "password": "password1!", "name": "%s", "readingLevel": %d}
                        """
                                .formatted(email, name, level));
    }
}
