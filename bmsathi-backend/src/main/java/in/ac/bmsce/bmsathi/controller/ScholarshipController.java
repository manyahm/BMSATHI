package in.ac.bmsce.bmsathi.controller;

import in.ac.bmsce.bmsathi.exception.ApiException;
import in.ac.bmsce.bmsathi.repository.ScholarshipRepository;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/scholarships")
public class ScholarshipController {

    private final ScholarshipRepository repo;

    public ScholarshipController(ScholarshipRepository repo) {
        this.repo = repo;
    }

    @GetMapping
    public Map<String, Object> listAll() {
        var list = repo.findAll();
        return Map.of("success", true, "count", list.size(), "data", list);
    }

    @PostMapping
    public ResponseEntity<Map<String, Object>> create(@RequestBody Map<String, Object> body) {
        String name = String.valueOf(body.getOrDefault("name", "")).trim();
        if (name.isEmpty()) throw ApiException.badRequest("Scholarship name is required.");
        long id = repo.insert(body);
        Map<String, Object> created = new LinkedHashMap<>(body);
        created.put("id", id);
        created.put("_id", id);
        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("success", true, "data", created));
    }

    @PutMapping("/{id}")
    public Map<String, Object> update(@PathVariable long id, @RequestBody Map<String, Object> body) {
        if (repo.update(id, body) == 0) throw ApiException.notFound("Scholarship not found.");
        return Map.of("success", true, "data", body);
    }

    @DeleteMapping("/{id}")
    public Map<String, Object> delete(@PathVariable long id) {
        if (repo.delete(id) == 0) throw ApiException.notFound("Scholarship not found.");
        return Map.of("success", true);
    }
}
