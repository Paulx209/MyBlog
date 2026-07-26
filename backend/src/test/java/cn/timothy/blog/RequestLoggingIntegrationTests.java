package cn.timothy.blog;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import cn.timothy.blog.api.ClientRequestInfo;
import cn.timothy.blog.config.BlogLoggingProperties;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
@ExtendWith(OutputCaptureExtension.class)
class RequestLoggingIntegrationTests {

    private static final String REQUEST_ID_HEADER = "X-Request-Id";

    @Autowired
    private MockMvc mockMvc;

    @Test
    void responseCarriesAReusableOrGeneratedRequestId() throws Exception {
        mockMvc.perform(get("/api/site-profile").header(REQUEST_ID_HEADER, "trace-safe-1234"))
            .andExpect(status().isOk())
            .andExpect(header().string(REQUEST_ID_HEADER, "trace-safe-1234"));

        MvcResult unsafeIdResponse = mockMvc.perform(get("/api/site-profile")
                .header(REQUEST_ID_HEADER, "unsafe id"))
            .andExpect(status().isOk())
            .andReturn();

        String generatedId = unsafeIdResponse.getResponse().getHeader(REQUEST_ID_HEADER);
        assertThat(generatedId)
            .isNotBlank()
            .isNotEqualTo("unsafe id")
            .matches("[0-9a-f-]{36}");
    }

    @Test
    void failedLoginLogsOneSanitizedSecurityEventWithoutCredentials(CapturedOutput output) throws Exception {
        String secretPassword = "do-not-log-this-password";

        mockMvc.perform(post("/api/auth/login").queryParam("probe", "query-secret")
                .header(REQUEST_ID_HEADER, "login-trace-1234")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "username": "admin\\nFORGED",
                      "password": "%s"
                    }
                    """.formatted(secretPassword)))
            .andExpect(status().isUnauthorized())
            .andExpect(header().string(REQUEST_ID_HEADER, "login-trace-1234"));

        String logs = output.getAll();
        assertThat(logs)
            .contains("requestId=login-trace-1234")
            .contains("event=SECURITY_EVENT type=AUTH_LOGIN result=FAILURE")
            .contains("path=/api/auth/login")
            .contains("hasQuery=true")
            .doesNotContain(secretPassword)
            .doesNotContain("query-secret")
            .doesNotContain("admin\nFORGED");
    }

    @Test
    void authenticatedMutationLogsTheActualActor(CapturedOutput output) throws Exception {
        mockMvc.perform(post("/api/admin/posts")
                .with(user("audit-admin").roles("ADMIN"))
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{}"))
            .andExpect(status().isBadRequest());

        assertThat(output.getAll())
            .contains("event=HTTP_ACCESS method=POST path=/api/admin/posts")
            .contains("actor=audit-admin");
    }

    @Test
    void forwardedHeadersRequireExplicitTrust() {
        BlogLoggingProperties properties = new BlogLoggingProperties();
        properties.setTrustForwardedHeaders(false);
        ClientRequestInfo requestInfo = new ClientRequestInfo(properties);
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRemoteAddr("10.0.0.8");
        request.addHeader("X-Forwarded-For", "203.0.113.9, 10.0.0.1");

        assertThat(requestInfo.clientIp(request)).isEqualTo("10.0.0.8");

        properties.setTrustForwardedHeaders(true);
        assertThat(requestInfo.clientIp(request)).isEqualTo("203.0.113.9");
    }
}
