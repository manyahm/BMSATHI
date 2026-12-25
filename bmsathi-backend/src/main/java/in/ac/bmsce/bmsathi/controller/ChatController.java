package in.ac.bmsce.bmsathi.controller;

import in.ac.bmsce.bmsathi.dto.ChatDtos;
import in.ac.bmsce.bmsathi.exception.ApiException;
import in.ac.bmsce.bmsathi.repository.ChatRepository;
import in.ac.bmsce.bmsathi.security.AuthenticatedUser;
import in.ac.bmsce.bmsathi.service.GeminiChatService;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/chat")
public class ChatController {

    private final GeminiChatService chatService;
    private final ChatRepository chatRepo;

    public ChatController(GeminiChatService chatService, ChatRepository chatRepo) {
        this.chatService = chatService;
        this.chatRepo = chatRepo;
    }

    @GetMapping("/status")
    public Map<String, Object> status() {
        boolean configured = chatService.isGeminiConfigured();
        return Map.of(
                "success", true,
                "geminiConfigured", configured,
                "mode", configured ? "live-gemini" : "mysql-demo-mode"
        );
    }

    @GetMapping("/sessions")
    public Map<String, Object> listSessions(@AuthenticationPrincipal AuthenticatedUser auth) {
        var list = chatRepo.findConversationsByUser(auth.id());
        return Map.of("success", true, "data", list);
    }

    @GetMapping("/sessions/{id}")
    public Map<String, Object> getSession(@PathVariable long id,
                                          @AuthenticationPrincipal AuthenticatedUser auth) {
        var session = chatRepo.findConversationOwned(id, auth.id())
                .orElseThrow(() -> ApiException.notFound("Chat session not found."));
        return Map.of("success", true, "session", session);
    }

    @DeleteMapping("/sessions/{id}")
    public Map<String, Object> deleteSession(@PathVariable long id,
                                             @AuthenticationPrincipal AuthenticatedUser auth) {
        chatRepo.deleteConversationOwned(id, auth.id());
        return Map.of("success", true);
    }

    @PostMapping
    public Map<String, Object> chat(@Valid @RequestBody ChatDtos.ChatRequest req,
                                    @AuthenticationPrincipal AuthenticatedUser auth) {
        String question = req.question().trim();
        Long sessionId = req.sessionId();
        List<Map<String, Object>> history = List.of();
        String title = question.length() > 60 ? question.substring(0, 60) : question;

        if (sessionId != null) {
            var existing = chatRepo.findConversationOwned(sessionId, auth.id());
            if (existing.isPresent()) {
                @SuppressWarnings("unchecked")
                List<Map<String, Object>> msgs = (List<Map<String, Object>>) existing.get().getOrDefault("messages", List.of());
                history = msgs;
                title = String.valueOf(existing.get().get("title"));
            } else {
                sessionId = null;
            }
        }

        ChatDtos.ChatReply reply = chatService.answer(question, history);

        if (sessionId == null) {
            sessionId = chatRepo.createConversation(auth.id(), req.clientKey(), title);
        }
        chatRepo.appendMessage(sessionId, "user", question, List.of(), List.of(), List.of(), "user");
        chatRepo.appendMessage(sessionId, "assistant", reply.answer(),
                reply.links(), reply.mapHighlights(), reply.sources(), reply.source());

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("success", true);
        res.put("sessionId", sessionId);
        res.put("title", title);
        res.put("question", question);
        res.put("answer", reply.answer());
        res.put("source", reply.source());
        res.put("geminiUsed", "mysql+gemini".equals(reply.source()));
        res.put("sources", reply.sources());
        res.put("links", reply.links());
        res.put("mapHighlights", reply.mapHighlights());
        res.put("demoMode", reply.demoMode());
        return res;
    }
}
