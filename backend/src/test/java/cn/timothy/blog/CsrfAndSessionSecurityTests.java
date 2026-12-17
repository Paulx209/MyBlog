package cn.timothy.blog;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

/**
 * SecurityMockMvcRequestPostProcessors.csrf() 会把 CsrfFilter 上的仓库替换成基于 session 的测试实现，
 * 且该改动残留在共享上下文中。本类断言真实的 Cookie 仓库行为，因此必须独占上下文且全程不使用 csrf()。
 */
@SpringBootTest
@AutoConfigureMockMvc
@DirtiesContext(classMode = DirtiesContext.ClassMode.BEFORE_CLASS)
class CsrfAndSessionSecurityTests {

    private static final String CSRF_COOKIE = "XSRF-TOKEN";

    @Autowired
    private MockMvc mockMvc;

    @Test
    void loginRotatesSessionIdAndIssuesCsrfCookie() throws Exception {
        MockHttpSession preAuthSession = new MockHttpSession();
        String fixatedId = preAuthSession.getId();

        MvcResult login = mockMvc.perform(post("/api/auth/login")
                .session(preAuthSession)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "username": "admin",
                      "password": "admin123"
                    }
                    """))
            .andExpect(status().isOk())
            .andReturn();

        MockHttpSession authenticated = (MockHttpSession) login.getRequest().getSession(false);
        assertThat(authenticated).as("session after login").isNotNull();
        assertThat(authenticated.getId()).as("session id rotated").isNotEqualTo(fixatedId);

        Cookie csrfCookie = login.getResponse().getCookie(CSRF_COOKIE);
        assertThat(csrfCookie).as("csrf cookie issued").isNotNull();
        assertThat(csrfCookie.getValue()).as("csrf token value").isNotBlank();
        assertThat(csrfCookie.getMaxAge()).as("csrf cookie is not a deletion").isNotZero();
    }

    @Test
    void adminMutationWithoutCsrfTokenIsRejected() throws Exception {
        MvcResult login = mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "username": "admin",
                      "password": "admin123"
                    }
                    """))
            .andExpect(status().isOk())
            .andReturn();
        MockHttpSession session = (MockHttpSession) login.getRequest().getSession(false);

        mockMvc.perform(post("/api/admin/categories")
                .session(session)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "name": "伪造分类",
                      "slug": "forged-category"
                    }
                    """))
            .andExpect(status().isForbidden());
    }

    @Test
    void adminMutationSucceedsWithIssuedCsrfToken() throws Exception {
        MvcResult login = mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "username": "admin",
                      "password": "admin123"
                    }
                    """))
            .andExpect(status().isOk())
            .andReturn();
        MockHttpSession session = (MockHttpSession) login.getRequest().getSession(false);
        String token = login.getResponse().getCookie(CSRF_COOKIE).getValue();

        mockMvc.perform(post("/api/admin/categories")
                .session(session)
                .cookie(new Cookie(CSRF_COOKIE, token))
                .header("X-XSRF-TOKEN", token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "name": "integration-category-csrf",
                      "slug": "integration-category-csrf"
                    }
                    """))
            .andExpect(status().isOk());
    }

    @Test
    void anonymousCommentEndpointStaysCsrfExempt() throws Exception {
        mockMvc.perform(post("/api/posts/no-such-post/comments")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "authorName": "访客",
                      "authorEmail": "guest@example.com",
                      "content": "匿名评论不应因缺少 CSRF token 被拒"
                    }
                    """))
            .andExpect(status().isNotFound());
    }
}
