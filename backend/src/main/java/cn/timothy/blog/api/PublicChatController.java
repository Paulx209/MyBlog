package cn.timothy.blog.api;

import cn.timothy.blog.api.dto.ChatDtos.ConversationCreateRequest;
import cn.timothy.blog.api.dto.ChatDtos.MessageRequest;
import cn.timothy.blog.api.dto.ChatDtos.PublicConversationResponse;
import cn.timothy.blog.service.ChatService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@RestController
@RequestMapping("/api/chat/conversations")
public class PublicChatController {

    private final ChatService chatService;
    private final ClientRequestInfo clientRequestInfo;

    public PublicChatController(ChatService chatService, ClientRequestInfo clientRequestInfo) {
        this.chatService = chatService;
        this.clientRequestInfo = clientRequestInfo;
    }

    @PostMapping
    PublicConversationResponse create(
        @Valid @RequestBody ConversationCreateRequest request,
        HttpServletRequest httpRequest
    ) {
        return chatService.create(request, clientRequestInfo.clientIp(httpRequest));
    }

    @GetMapping("/{code}")
    PublicConversationResponse get(@PathVariable String code) {
        return chatService.getPublic(code);
    }

    @PostMapping("/{code}/messages")
    PublicConversationResponse send(
        @PathVariable String code,
        @Valid @RequestBody MessageRequest request,
        HttpServletRequest httpRequest
    ) {
        return chatService.sendPublic(code, request, clientRequestInfo.clientIp(httpRequest));
    }

    @PostMapping("/{code}/read")
    PublicConversationResponse markRead(@PathVariable String code) {
        return chatService.markPublicRead(code);
    }

    @GetMapping(value = "/{code}/events", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    SseEmitter events(@PathVariable String code, HttpServletRequest httpRequest) {
        return chatService.publicEvents(code, clientRequestInfo.clientIp(httpRequest));
    }
}
