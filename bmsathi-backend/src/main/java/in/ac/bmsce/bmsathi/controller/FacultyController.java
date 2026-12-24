package in.ac.bmsce.bmsathi.controller;

import in.ac.bmsce.bmsathi.exception.ApiException;
import in.ac.bmsce.bmsathi.repository.FacultyRepository;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/faculty")
public class FacultyController {

    private final FacultyRepository facultyRepo;

    public FacultyController(FacultyRepository facultyRepo) {
        this.facultyRepo = facultyRepo;
    }

    @GetMapping
    public Map<String, Object> listAll() {
        List<Map<String, Object>> data = facultyRepo.findAllWithSchedule();
        return Map.of("success", true, "count", data.size(), "data", data);
    }

    @GetMapping("/search")
    public Map<String, Object> search(@RequestParam(value = "name", required = false) String name,
                                      @RequestParam(value = "q", required = false) String q) {
        String term = (name != null && !name.isBlank()) ? name : q;
        if (term == null || term.isBlank()) {
            throw ApiException.badRequest("Please provide a faculty search query.");
        }
        List<Map<String, Object>> results = facultyRepo.search(term);
        return Map.of("success", true, "count", results.size(), "data", results);
    }

    @GetMapping("/{id}/timetable")
    public Map<String, Object> timetable(@PathVariable long id) {
        Map<String, Object> f = facultyRepo.findByIdOrExternal(id)
                .orElseThrow(() -> ApiException.notFound("Faculty not found."));
        return Map.of("success", true, "name", f.get("name"), "schedule", f.get("schedule"));
    }

    @PostMapping
    public ResponseEntity<Map<String, Object>> create(@RequestBody Map<String, Object> body) {
        String name = String.valueOf(body.getOrDefault("name", "")).trim();
        if (name.isEmpty()) throw ApiException.badRequest("Faculty name is required.");
        long id = facultyRepo.insertFaculty(body);
        Map<String, Object> created = new LinkedHashMap<>(body);
        created.put("id", id);
        created.put("_id", id);
        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("success", true, "data", created));
    }

    @PutMapping("/{id}")
    public Map<String, Object> update(@PathVariable long id, @RequestBody Map<String, Object> body) {
        if (facultyRepo.updateFaculty(id, body) == 0) throw ApiException.notFound("Faculty not found.");
        return Map.of("success", true, "data", body);
    }

    @DeleteMapping("/{id}")
    public Map<String, Object> delete(@PathVariable long id) {
        if (facultyRepo.deleteFaculty(id) == 0) throw ApiException.notFound("Faculty not found.");
        return Map.of("success", true);
    }
}
