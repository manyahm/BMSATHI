package in.ac.bmsce.bmsathi.controller;

import in.ac.bmsce.bmsathi.exception.ApiException;
import in.ac.bmsce.bmsathi.repository.AcademicRepository;
import in.ac.bmsce.bmsathi.repository.CalendarRepository;
import in.ac.bmsce.bmsathi.repository.DepartmentRepository;
import in.ac.bmsce.bmsathi.security.AuthenticatedUser;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class AcademicController {

    private final AcademicRepository academicRepo;
    private final DepartmentRepository deptRepo;
    private final CalendarRepository calendarRepo;

    public AcademicController(AcademicRepository academicRepo,
                              DepartmentRepository deptRepo,
                              CalendarRepository calendarRepo) {
        this.academicRepo = academicRepo;
        this.deptRepo = deptRepo;
        this.calendarRepo = calendarRepo;
    }

    // ── Departments ──
    @GetMapping("/departments")
    public Map<String, Object> departments() {
        var list = deptRepo.findAll();
        return Map.of("success", true, "count", list.size(), "data", list);
    }

    @PostMapping("/departments")
    public ResponseEntity<Map<String, Object>> addDepartment(@RequestBody Map<String, Object> body) {
        String code = String.valueOf(body.getOrDefault("code", "")).trim();
        String name = String.valueOf(body.getOrDefault("name", "")).trim();
        if (code.isEmpty() || name.isEmpty()) throw ApiException.badRequest("Code and name are required.");
        long id = deptRepo.insert(code, name, String.valueOf(body.getOrDefault("description", "")));
        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("success", true, "id", id));
    }

    @PutMapping("/departments/{id}")
    public Map<String, Object> updateDepartment(@PathVariable long id, @RequestBody Map<String, Object> body) {
        int n = deptRepo.update(id,
                String.valueOf(body.getOrDefault("code", "")),
                String.valueOf(body.getOrDefault("name", "")),
                String.valueOf(body.getOrDefault("description", "")));
        if (n == 0) throw ApiException.notFound("Department not found.");
        return Map.of("success", true);
    }

    @DeleteMapping("/departments/{id}")
    public Map<String, Object> deleteDepartment(@PathVariable long id) {
        if (deptRepo.delete(id) == 0) throw ApiException.notFound("Department not found.");
        return Map.of("success", true);
    }

    // ── Semesters ──
    @GetMapping("/semesters")
    public Map<String, Object> semesters() {
        var list = academicRepo.findAllSemesters();
        return Map.of("success", true, "count", list.size(), "data", list);
    }

    // ── Courses / Subjects ──
    @GetMapping({"/courses", "/subjects"})
    public Map<String, Object> courses() {
        var courses = academicRepo.findAllSubjects();
        var options = academicRepo.findAllElectiveOptions();
        var specs = academicRepo.findAllSpecializations();
        Map<String, Object> res = new LinkedHashMap<>();
        res.put("success", true);
        res.put("count", courses.size());
        res.put("data", courses);
        res.put("electiveOptions", options);
        res.put("specializations", specs);
        return res;
    }

    @PostMapping({"/courses", "/subjects"})
    public ResponseEntity<Map<String, Object>> addCourse(@RequestBody Map<String, Object> body) {
        String name = String.valueOf(body.getOrDefault("courseName", "")).trim();
        if (name.isEmpty()) throw ApiException.badRequest("Course name is required.");
        long id = academicRepo.insertSubject(body);
        Map<String, Object> created = new LinkedHashMap<>(body);
        created.put("id", id);
        created.put("_id", id);
        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("success", true, "data", created));
    }

    @PutMapping({"/courses/{id}", "/subjects/{id}"})
    public Map<String, Object> updateCourse(@PathVariable long id, @RequestBody Map<String, Object> body) {
        if (academicRepo.updateSubject(id, body) == 0) throw ApiException.notFound("Course not found.");
        return Map.of("success", true, "data", body);
    }

    @DeleteMapping({"/courses/{id}", "/subjects/{id}"})
    public Map<String, Object> deleteCourse(@PathVariable long id) {
        if (academicRepo.deleteSubject(id) == 0) throw ApiException.notFound("Course not found.");
        return Map.of("success", true);
    }

    // ── Notes / Study Materials ──
    @GetMapping({"/notes", "/study-materials"})
    public Map<String, Object> notes() {
        var list = academicRepo.findAllStudyMaterials();
        return Map.of("success", true, "count", list.size(), "data", list);
    }

    @PostMapping({"/notes", "/study-materials"})
    public ResponseEntity<Map<String, Object>> addNote(@RequestBody Map<String, Object> body,
                                                       @AuthenticationPrincipal AuthenticatedUser auth) {
        long id = academicRepo.insertStudyMaterial(body, auth != null ? auth.id() : null);
        Map<String, Object> created = new LinkedHashMap<>(body);
        created.put("id", id);
        created.put("_id", id);
        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("success", true, "data", created));
    }

    @PutMapping({"/notes/{id}", "/study-materials/{id}"})
    public Map<String, Object> updateNote(@PathVariable long id, @RequestBody Map<String, Object> body) {
        if (academicRepo.updateStudyMaterial(id, body) == 0) throw ApiException.notFound("Study material not found.");
        return Map.of("success", true);
    }

    @DeleteMapping({"/notes/{id}", "/study-materials/{id}"})
    public Map<String, Object> deleteNote(@PathVariable long id) {
        if (academicRepo.deleteStudyMaterial(id) == 0) throw ApiException.notFound("Study material not found.");
        return Map.of("success", true);
    }

    // ── Calendar, Academic Events & Holidays ──
    @GetMapping("/calendar")
    public Map<String, Object> calendar() {
        var list = calendarRepo.findCombinedCalendar();
        return Map.of("success", true, "count", list.size(), "data", list);
    }

    @GetMapping("/events")
    public Map<String, Object> events() {
        var list = calendarRepo.findAcademicEvents();
        return Map.of("success", true, "count", list.size(), "data", list);
    }

    @GetMapping("/holidays")
    public Map<String, Object> holidays() {
        var list = calendarRepo.findPublicHolidays();
        return Map.of("success", true, "count", list.size(), "data", list);
    }

    @PostMapping({"/calendar", "/events"})
    public ResponseEntity<Map<String, Object>> addCalendarEntry(@RequestBody Map<String, Object> body) {
        String title = String.valueOf(body.getOrDefault("title", "")).trim();
        if (title.isEmpty()) throw ApiException.badRequest("Title is required.");
        String type = String.valueOf(body.getOrDefault("type", "event"));
        long id = "holiday".equalsIgnoreCase(type)
                ? calendarRepo.insertHoliday(body)
                : calendarRepo.insertEvent(body);
        Map<String, Object> created = new LinkedHashMap<>(body);
        created.put("_id", "holiday".equalsIgnoreCase(type) ? "h-" + id : id);
        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("success", true, "data", created));
    }

    @PutMapping({"/calendar/{id}", "/events/{id}"})
    public Map<String, Object> updateCalendarEntry(@PathVariable String id, @RequestBody Map<String, Object> body) {
        if (calendarRepo.updateEntry(id, body) == 0) throw ApiException.notFound("Calendar entry not found.");
        return Map.of("success", true);
    }

    @DeleteMapping({"/calendar/{id}", "/events/{id}"})
    public Map<String, Object> deleteCalendarEntry(@PathVariable String id) {
        if (calendarRepo.deleteEntry(id) == 0) throw ApiException.notFound("Calendar entry not found.");
        return Map.of("success", true);
    }

    @GetMapping("/events/my-registrations")
    public Map<String, Object> myRegistrations(@AuthenticationPrincipal AuthenticatedUser auth) {
        List<Long> ids = calendarRepo.findRegisteredEventIds(auth.id());
        return Map.of("success", true, "data", ids);
    }

    @PostMapping("/events/{id}/register")
    public Map<String, Object> registerEvent(@PathVariable long id,
                                             @AuthenticationPrincipal AuthenticatedUser auth) {
        calendarRepo.registerForEvent(id, auth.id());
        return Map.of("success", true, "message", "Registered for event.");
    }

    @DeleteMapping("/events/{id}/register")
    public Map<String, Object> unregisterEvent(@PathVariable long id,
                                               @AuthenticationPrincipal AuthenticatedUser auth) {
        calendarRepo.unregisterFromEvent(id, auth.id());
        return Map.of("success", true, "message", "Registration cancelled.");
    }
}
