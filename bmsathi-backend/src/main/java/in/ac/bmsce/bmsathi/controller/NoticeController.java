package in.ac.bmsce.bmsathi.controller;

import in.ac.bmsce.bmsathi.exception.ApiException;
import in.ac.bmsce.bmsathi.repository.NoticeRepository;
import in.ac.bmsce.bmsathi.security.AuthenticatedUser;
import in.ac.bmsce.bmsathi.service.WebKnowledgeService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api")
public class NoticeController {

    private final NoticeRepository repo;
    private final WebKnowledgeService webService;

    public NoticeController(NoticeRepository repo, WebKnowledgeService webService) {
        this.repo = repo;
        this.webService = webService;
    }

    @GetMapping("/notices")
    public Map<String, Object> listNotices() {
        var list = repo.findAllNotices();
        return Map.of("success", true, "count", list.size(), "data", list);
    }

    @PostMapping("/notices")
    public ResponseEntity<Map<String, Object>> createNotice(@RequestBody Map<String, Object> body,
                                                            @AuthenticationPrincipal AuthenticatedUser auth) {
        String title = String.valueOf(body.getOrDefault("title", "")).trim();
        String content = String.valueOf(body.getOrDefault("content", "")).trim();
        if (title.isEmpty() || content.isEmpty()) throw ApiException.badRequest("Title and content are required.");
        String url = String.valueOf(body.getOrDefault("url", "https://bmsce.ac.in/"));
        String category = String.valueOf(body.getOrDefault("category", "general"));
        long id = repo.insertNotice(title, content, url, category, auth.email(), auth.id());
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(Map.of("success", true, "id", id, "data", Map.of("_id", id, "id", id, "title", title, "content", content, "url", url)));
    }

    @DeleteMapping("/notices/{id}")
    public Map<String, Object> deleteNotice(@PathVariable long id) {
        if (repo.deleteNotice(id) == 0) throw ApiException.notFound("Notice not found.");
        return Map.of("success", true);
    }

    // Compatible with existing Admin Console (/api/knowledge)
    @GetMapping("/knowledge")
    public Map<String, Object> knowledge() {
        var pages = repo.findAllWebKnowledge(false);
        var notices = repo.findAllNotices();
        return Map.of("success", true, "pages", pages, "customNotes", notices);
    }

    @PostMapping("/knowledge/sync")
    public Map<String, Object> syncOfficialSite() {
        Map<String, Object> summary = webService.syncOfficialWebsite();
        summary.put("success", true);
        return summary;
    }

    @PostMapping("/knowledge/note")
    public ResponseEntity<Map<String, Object>> addNote(@RequestBody Map<String, Object> body,
                                                       @AuthenticationPrincipal AuthenticatedUser auth) {
        return createNotice(body, auth);
    }

    @DeleteMapping("/knowledge/{rawId}")
    public Map<String, Object> deleteKnowledge(@PathVariable String rawId) {
        if (rawId.startsWith("wk-")) {
            repo.deleteWebKnowledge(Long.parseLong(rawId.substring(3)));
        } else {
            repo.deleteNotice(Long.parseLong(rawId));
        }
        return Map.of("success", true);
    }
}
