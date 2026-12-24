package in.ac.bmsce.bmsathi.controller;

import in.ac.bmsce.bmsathi.exception.ApiException;
import in.ac.bmsce.bmsathi.repository.ClubRepository;
import in.ac.bmsce.bmsathi.security.AuthenticatedUser;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/clubs")
public class ClubController {

    private final ClubRepository repo;

    public ClubController(ClubRepository repo) {
        this.repo = repo;
    }

    @GetMapping
    public Map<String, Object> listAll() {
        var list = repo.findAll();
        return Map.of("success", true, "count", list.size(), "data", list);
    }

    @GetMapping("/my-memberships")
    public Map<String, Object> myMemberships(@AuthenticationPrincipal AuthenticatedUser auth) {
        List<Long> ids = repo.findJoinedClubIds(auth.id());
        return Map.of("success", true, "data", ids);
    }

    @PostMapping("/{id}/join")
    public Map<String, Object> join(@PathVariable long id,
                                    @RequestBody(required = false) Map<String, Object> body,
                                    @AuthenticationPrincipal AuthenticatedUser auth) {
        String msg = body == null ? "" : String.valueOf(body.getOrDefault("message", ""));
        repo.requestJoin(id, auth.id(), msg);
        return Map.of("success", true, "message", "Join request submitted.");
    }

    @DeleteMapping("/{id}/join")
    public Map<String, Object> leave(@PathVariable long id,
                                     @AuthenticationPrincipal AuthenticatedUser auth) {
        repo.leaveClub(id, auth.id());
        return Map.of("success", true, "message", "Join request removed.");
    }

    @PostMapping("/{id}/announcements")
    public ResponseEntity<Map<String, Object>> addAnnouncement(@PathVariable long id,
                                                               @RequestBody Map<String, Object> body,
                                                               @AuthenticationPrincipal AuthenticatedUser auth) {
        String title = String.valueOf(body.getOrDefault("title", "")).trim();
        String content = String.valueOf(body.getOrDefault("content", "")).trim();
        if (title.isEmpty() || content.isEmpty()) throw ApiException.badRequest("Title and content are required.");
        String eventDate = String.valueOf(body.getOrDefault("eventDate", ""));
        repo.addAnnouncement(id, title, content, eventDate, auth != null ? auth.id() : null);
        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("success", true));
    }

    @PostMapping
    public ResponseEntity<Map<String, Object>> create(@RequestBody Map<String, Object> body) {
        String name = String.valueOf(body.getOrDefault("name", "")).trim();
        if (name.isEmpty()) throw ApiException.badRequest("Club name is required.");
        long id = repo.insert(body);
        Map<String, Object> created = new LinkedHashMap<>(body);
        created.put("id", id);
        created.put("_id", id);
        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("success", true, "data", created));
    }

    @PutMapping("/{id}")
    public Map<String, Object> update(@PathVariable long id, @RequestBody Map<String, Object> body) {
        if (repo.update(id, body) == 0) throw ApiException.notFound("Club not found.");
        return Map.of("success", true, "data", body);
    }

    @DeleteMapping("/{id}")
    public Map<String, Object> delete(@PathVariable long id) {
        if (repo.delete(id) == 0) throw ApiException.notFound("Club not found.");
        return Map.of("success", true);
    }
}
