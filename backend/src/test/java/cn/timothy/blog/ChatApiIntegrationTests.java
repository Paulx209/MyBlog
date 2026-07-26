package cn.timothy.blog;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import cn.timothy.blog.config.BlogChatProperties;
import cn.timothy.blog.service.ChatService;
import java.io.IOException;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@SpringBootTest
@AutoConfigureMockMvc
class ChatApiIntegrationTests {

    private static final String PRESENCE_REPORT_TOKEN = "test-presence-token";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private BlogChatProperties chatProperties;

    @Autowired
    private ChatService chatService;

    @BeforeEach
    @AfterEach
    void cleanChatData() {
        jdbcTemplate.update("delete from chat_messages");
        jdbcTemplate.update("delete from chat_conversations");
        jdbcTemplate.update("delete from presence_activities");
        jdbcTemplate.update("delete from presence_status_snapshot");
        chatProperties.setRateLimitMinutes(1);
        chatProperties.setMaxMessagesPerWindow(8);
    }

    @Test
    void offlineMessageCanBeRecoveredAndAdminCanReply() throws Exception {
        MvcResult created = createConversation("作者不在线时的留言");
        String responseBody = created.getResponse().getContentAsString();
        String code = com.jayway.jsonpath.JsonPath.read(responseBody, "$.code");

        org.assertj.core.api.Assertions.assertThat(code).hasSize(16);
        mockMvc.perform(get("/api/chat/conversations/" + code))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.messages[0].sender").value("VISITOR"))
            .andExpect(jsonPath("$.messages[0].deliveryMode").value("LEAVE_MESSAGE"))
            .andExpect(jsonPath("$.messages[0].content").value("作者不在线时的留言"));

        mockMvc.perform(get("/api/admin/chats"))
            .andExpect(status().isForbidden());

        MockHttpSession session = loginAdmin();
        MvcResult list = mockMvc.perform(get("/api/admin/chats").session(session))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].unreadVisitorMessages").value(1))
            .andReturn();
        Integer conversationId = com.jayway.jsonpath.JsonPath.read(
            list.getResponse().getContentAsString(),
            "$[0].id"
        );

        mockMvc.perform(post("/api/admin/chats/" + conversationId + "/read")
                .session(session)
                .with(csrf()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.unreadVisitorMessages").value(0));

        mockMvc.perform(post("/api/admin/chats/" + conversationId + "/messages")
                .session(session)
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"content":"已经看到你的留言，这是作者回复。"}
                    """))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.messages[1].sender").value("AUTHOR"))
            .andExpect(jsonPath("$.messages[1].deliveryMode").value("AUTHOR_REPLY"));

        mockMvc.perform(get("/api/chat/conversations/" + code))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.messages[1].content").value("已经看到你的留言，这是作者回复。"))
            .andExpect(jsonPath("$.unreadAuthorMessages").value(1));

        mockMvc.perform(post("/api/chat/conversations/" + code + "/read"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.unreadAuthorMessages").value(0));

        mockMvc.perform(post("/api/admin/chats/" + conversationId + "/close")
                .session(session)
                .with(csrf()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("CLOSED"));
    }

    @Test
    void onlinePresenceMakesVisitorMessageLive() throws Exception {
        mockMvc.perform(post("/api/presence")
                .header("X-Presence-Token", PRESENCE_REPORT_TOKEN)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "activities": [
                        {"type": "IDEA", "detail": null}
                      ]
                    }
                    """))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.online").value(true));

        createConversation("在线聊天消息")
            .getResponse();

        mockMvc.perform(get("/api/admin/chats").session(loginAdmin()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].lastDeliveryMode").value("LIVE"));
    }

    @Test
    void publicMessageRateLimitAndCodeValidationAreEnforced() throws Exception {
        chatProperties.setMaxMessagesPerWindow(1);
        MvcResult created = createConversation("第一条消息");
        String code = com.jayway.jsonpath.JsonPath.read(
            created.getResponse().getContentAsString(),
            "$.code"
        );

        mockMvc.perform(post("/api/chat/conversations/" + code + "/messages")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"content":"第二条过快消息"}
                    """))
            .andExpect(status().isTooManyRequests())
            .andExpect(jsonPath("$.code").value("RATE_LIMITED"))
            .andExpect(jsonPath("$.message").value("消息发送过于频繁，请稍后再试"));

        mockMvc.perform(get("/api/chat/conversations/AAAA-BBBB-CCCC-DDDD"))
            .andExpect(status().isNotFound())
            .andExpect(jsonPath("$.message").value("会话码不存在或已失效"));
    }

    @Test
    void blankMessageIsRejectedWithoutCreatingConversation() throws Exception {
        mockMvc.perform(post("/api/chat/conversations")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"content":"   ","relatedPostSlug":""}
                    """))
            .andExpect(status().isBadRequest());

        Integer count = jdbcTemplate.queryForObject("select count(*) from chat_conversations", Integer.class);
        org.assertj.core.api.Assertions.assertThat(count).isZero();
    }

    @Test
    void staleSseClientCannotTurnCommittedCloseIntoServerError() throws Exception {
        createConversation("等待关闭的会话");
        MockHttpSession session = loginAdmin();
        MvcResult list = mockMvc.perform(get("/api/admin/chats").session(session))
            .andExpect(status().isOk())
            .andReturn();
        Integer conversationId = com.jayway.jsonpath.JsonPath.read(
            list.getResponse().getContentAsString(),
            "$[0].id"
        );

        SseEmitter staleEmitter = new SseEmitter() {
            @Override
            public void send(SseEventBuilder builder) throws IOException {
                throw new IllegalStateException("stale connection");
            }

            @Override
            public void complete() {
                throw new IllegalStateException("already completed");
            }
        };
        Set<SseEmitter> emitters = adminEmitters();
        emitters.add(staleEmitter);

        try {
            mockMvc.perform(post("/api/admin/chats/" + conversationId + "/close")
                    .session(session)
                    .with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CLOSED"));
        } finally {
            emitters.remove(staleEmitter);
        }
    }

    private MvcResult createConversation(String content) throws Exception {
        return mockMvc.perform(post("/api/chat/conversations")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"content":"%s","relatedPostSlug":""}
                    """.formatted(content)))
            .andExpect(status().isOk())
            .andReturn();
    }

    private MockHttpSession loginAdmin() throws Exception {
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
        return (MockHttpSession) login.getRequest().getSession(false);
    }

    @SuppressWarnings("unchecked")
    private Set<SseEmitter> adminEmitters() {
        return (Set<SseEmitter>) ReflectionTestUtils.getField(chatService, "adminEmitters");
    }
}
