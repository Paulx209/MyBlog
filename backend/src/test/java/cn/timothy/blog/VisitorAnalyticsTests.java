package cn.timothy.blog;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import cn.timothy.blog.service.VisitRecorder;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

@SpringBootTest
@AutoConfigureMockMvc
@Sql("classpath:db/migration/V19__visitor_analytics.sql")
@Sql(statements={"drop table analytics_pages", "drop table analytics_visitors"}, executionPhase=Sql.ExecutionPhase.AFTER_TEST_METHOD)
class VisitorAnalyticsTests {
    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate db;
    @Autowired VisitRecorder recorder;
    private final UUID browser = UUID.randomUUID();
    private final UUID view = UUID.randomUUID();
    private final LocalDate today = LocalDate.now(ZoneId.of("Asia/Shanghai"));

    private MockHttpServletRequestBuilder visit(UUID visitor, UUID page, int rev, String path) {
        return post("/api/analytics/page").contentType(MediaType.APPLICATION_JSON)
            .header("User-Agent","Mozilla/5.0 (iPhone) Mobile Safari/605")
            .content("""
                {"visitor":"%s","view":"%s","path":"%s","referrer":"github.com","visible":true,
                 "revision":%d,"progress":%d,"seconds":5,"screen":"390x844"}
                """.formatted(visitor,page,path,rev,rev*20));
    }

    private MockHttpServletRequestBuilder admin(String path) {
        return get("/api/admin/analytics/" + path).param("from", today.minusDays(6).toString())
            .param("to", today.toString()).with(user("test").roles("ADMIN"));
    }

    @Test
    void sessionsArePerBrowserAndUpdatesAreIdempotent() throws Exception {
        for (int seq : new int[]{0,2,1,0}) {
            mvc.perform(visit(browser,view,seq,"/")).andExpect(status().isNoContent());
        }
        mvc.perform(visit(browser,UUID.randomUUID(),0,"/notes")).andExpect(status().isNoContent());
        mvc.perform(visit(UUID.randomUUID(),UUID.randomUUID(),0,"/about")).andExpect(status().isNoContent());
        mvc.perform(admin("overview")).andExpect(status().isOk())
           .andExpect(jsonPath("$.totals.visitors").value(2)).andExpect(jsonPath("$.totals.views").value(3))
           .andExpect(jsonPath("$.totals.visits").value(2)).andExpect(jsonPath("$.online").value(2))
           .andExpect(jsonPath("$.sources[0].name").value("github.com"));
        mvc.perform(admin("visits").param("search","safari")).andExpect(status().isOk())
            .andExpect(jsonPath("$.total").value(2)).andExpect(jsonPath("$.items[0].client.ip").value("127.0.0.*"));
        mvc.perform(admin("visits").param("path","/notes").param("search","#1"))
            .andExpect(jsonPath("$.total").value(1)).andExpect(jsonPath("$.items[0].views").value(2));
        mvc.perform(admin("visitor").param("id","1")).andExpect(status().isOk())
            .andExpect(jsonPath("$.steps[1].progress").value(40))
            .andExpect(jsonPath("$.steps[0].client.ip").value("127.0.0.1"))
            .andExpect(jsonPath("$.steps[0].client.device").value("手机"));
        db.update("update analytics_pages set last_seen=dateadd(minute,-31,current_timestamp)");
        mvc.perform(visit(browser,UUID.randomUUID(),0,"/archive")).andExpect(status().isNoContent());
        mvc.perform(admin("overview")).andExpect(jsonPath("$.totals.visits").value(3));
        mvc.perform(admin("visits").param("live","true")).andExpect(jsonPath("$.total").value(1));
        db.update("update analytics_pages set last_seen='2000-01-01 00:00:00'");
        db.update("update analytics_visitors set last_seen='2000-01-01 00:00:00'");
        recorder.cleanup();
        assertThat(db.queryForObject("select count(*) from analytics_visitors",Integer.class)).isZero();
    }

    @Test
    void rejectsPrivatePathsAndKeepsDetailsPrivate() throws Exception {
        for (String path : new String[]{"/admin","/notes/write","/posts/test?token=bad","/api/auth/login"}) {
            mvc.perform(visit(browser,view,0,path)).andExpect(status().isBadRequest());
        }
        for (String endpoint : new String[]{"visits","visitor","overview"}) {
            mvc.perform(get("/api/admin/analytics/"+endpoint)).andExpect(status().isForbidden());
        }
        mvc.perform(visit(browser,view,0,"/").header("DNT","1")).andExpect(status().isNoContent());
        mvc.perform(visit(browser,view,0,"/").header("Sec-GPC","1")).andExpect(status().isNoContent());
        mvc.perform(visit(browser,view,0,"/").header("Sec-Fetch-Site","cross-site")).andExpect(status().isNoContent());
        mvc.perform(visit(browser,view,0,"/").with(user("test").roles("ADMIN"))).andExpect(status().isNoContent());
        mvc.perform(admin("overview")).andExpect(jsonPath("$.totals.views").value(0));
    }

    @Test
    void invalidAnalyticsQueriesAndReportsReturnBadRequestWithoutEchoingInput() throws Exception {
        mvc.perform(visit(browser,view,0,"/").content("{\"visitor\":\"bad-visitor-id\"}"))
            .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("BAD_REQUEST"));
        mvc.perform(admin("visits").param("page","0")).andExpect(status().isBadRequest());
        mvc.perform(admin("visitor").param("id","wrong")).andExpect(status().isBadRequest());
        mvc.perform(admin("visitor")).andExpect(status().isBadRequest());
        mvc.perform(get("/api/admin/analytics/overview").with(user("test").roles("ADMIN"))
            .param("from",today.minusDays(90).toString()).param("to",today.toString()))
            .andExpect(status().isBadRequest());
        mvc.perform(admin("visitor").param("id","123")).andExpect(status().isNotFound());
    }
}
