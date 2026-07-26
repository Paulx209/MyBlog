package cn.timothy.blog.api;

import cn.timothy.blog.api.dto.ChatDtos.AdminConversationResponse;
import cn.timothy.blog.api.dto.ChatDtos.AdminConversationSummaryResponse;
import cn.timothy.blog.api.dto.ChatDtos.MessageRequest;
import cn.timothy.blog.service.ChatService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@RestController
@RequestMapping("/api/admin/chats")
public class AdminChatController {

    private final ChatService chatService;

    public AdminChatController(ChatService chatService) {
        this.chatService = chatService;
    }

    @GetMapping
    List<AdminConversationSummaryResponse> conversations() {
        return chatService.listAdmin();
    }

    @GetMapping(value = "/events", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    SseEmitter events() {
        return chatService.adminEvents();
    }

    @GetMapping("/{id}")
    AdminConversationResponse get(@PathVariable Long id) {
        return chatService.getAdmin(id);
    }

    @PostMapping("/{id}/messages")
    AdminConversationResponse reply(
        @PathVariable Long id,
        @Valid @RequestBody MessageRequest request
    ) {
        return chatService.replyAdmin(id, request);
    }

    @PostMapping("/{id}/read")
    AdminConversationResponse markRead(@PathVariable Long id) {
        return chatService.markAdminRead(id);
    }

    @PostMapping("/{id}/close")
    AdminConversationResponse close(@PathVariable Long id) {
        return chatService.closeAdmin(id);
    }
}
