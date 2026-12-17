package com.carlos.helpdesk.shared.web;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.carlos.helpdesk.TestcontainersConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

@SpringBootTest(properties = "app.rate-limit.auth.capacity=3")
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@ActiveProfiles("test")
class AuthRateLimitIT {

    @Autowired
    MockMvc mvc;

    private MockHttpServletRequestBuilder loginFrom(String ip) {
        return post("/api/v1/auth/login")
                .with(request -> {
                    request.setRemoteAddr(ip);
                    return request;
                })
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"email": "ninguem@teste.com", "password": "qualquer"}
                        """);
    }

    @Test
    void deveResponder429DepoisDoLimitePorIp() throws Exception {
        for (int i = 0; i < 3; i++) {
            mvc.perform(loginFrom("10.0.0.1")).andExpect(status().isUnauthorized());
        }

        mvc.perform(loginFrom("10.0.0.1"))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().exists("Retry-After"))
                .andExpect(header().exists("X-Request-Id"))
                .andExpect(jsonPath("$.title").value("Muitas requisições"));
    }

    @Test
    void deveContarCadaIpSeparadamente() throws Exception {
        for (int i = 0; i < 3; i++) {
            mvc.perform(loginFrom("10.0.0.2")).andExpect(status().isUnauthorized());
        }

        // outro IP tem o próprio balde, ainda cheio
        mvc.perform(loginFrom("10.0.0.3")).andExpect(status().isUnauthorized());
    }
}
