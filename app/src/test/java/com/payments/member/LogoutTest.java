package com.payments.member;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.payments.support.AbstractIntegrationTest;
import com.payments.support.TestData;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

@AutoConfigureMockMvc
class LogoutTest extends AbstractIntegrationTest {

    @Autowired MockMvc mvc;
    @Autowired TestData data;

    @Test
    void 로그아웃한_토큰으로는_아무것도_못_한다() throws Exception {
        var tokens = data.login();
        String bearer = "Bearer " + tokens.accessToken();
        mvc.perform(get("/api/v1/orders").header("Authorization", bearer))
                .andExpect(status().isOk());

        mvc.perform(
                        post("/api/v1/auth/logout")
                                .header("Authorization", bearer)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"refreshToken\": \"" + tokens.refreshToken() + "\"}"))
                .andExpect(status().isNoContent());

        mvc.perform(get("/api/v1/orders").header("Authorization", bearer))
                .andExpect(status().isUnauthorized());
        mvc.perform(
                        post("/api/v1/auth/refresh")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"refreshToken\": \"" + tokens.refreshToken() + "\"}"))
                .andExpect(status().isUnauthorized());
    }
}
