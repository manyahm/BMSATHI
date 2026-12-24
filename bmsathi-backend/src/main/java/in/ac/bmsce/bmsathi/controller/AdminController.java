package in.ac.bmsce.bmsathi.controller;

import in.ac.bmsce.bmsathi.dto.ChatDtos.ImportReport;
import in.ac.bmsce.bmsathi.exception.ApiException;
import in.ac.bmsce.bmsathi.repository.AcademicRepository;
import in.ac.bmsce.bmsathi.repository.CalendarRepository;
import in.ac.bmsce.bmsathi.repository.CampusMapRepository;
import in.ac.bmsce.bmsathi.repository.ClubRepository;
import in.ac.bmsce.bmsathi.repository.FacultyRepository;
import in.ac.bmsce.bmsathi.repository.ImportLogRepository;
import in.ac.bmsce.bmsathi.repository.NoticeRepository;
import in.ac.bmsce.bmsathi.repository.ScholarshipRepository;
import in.ac.bmsce.bmsathi.repository.UserRepository;
import in.ac.bmsce.bmsathi.security.AuthenticatedUser;
import in.ac.bmsce.bmsathi.service.DataImportService;
import in.ac.bmsce.bmsathi.service.GeminiChatService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/admin")
public class AdminController {

    private final AcademicRepository academicRepo;
    private final CalendarRepository calendarRepo;
    private final FacultyRepository facultyRepo;
    private final ScholarshipRepository scholarshipRepo;
    private final ClubRepository clubRepo;
    private final CampusMapRepository mapRepo;
    private final NoticeRepository noticeRepo;
    private final UserRepository userRepo;
    private final ImportLogRepository importLogRepo;
    private final DataImportService importService;
    private final GeminiChatService geminiService;

    public AdminController(AcademicRepository academicRepo,
                           CalendarRepository calendarRepo,
                           FacultyRepository facultyRepo,
                           ScholarshipRepository scholarshipRepo,
                           ClubRepository clubRepo,
                           CampusMapRepository mapRepo,
                           NoticeRepository noticeRepo,
                           UserRepository userRepo,
                           ImportLogRepository importLogRepo,
                           DataImportService importService,
                           GeminiChatService geminiService) {
        this.academicRepo = academicRepo;
        this.calendarRepo = calendarRepo;
        this.facultyRepo = facultyRepo;
        this.scholarshipRepo = scholarshipRepo;
        this.clubRepo = clubRepo;
        this.mapRepo = mapRepo;
        this.noticeRepo = noticeRepo;
        this.userRepo = userRepo;
        this.importLogRepo = importLogRepo;
        this.importService = importService;
        this.geminiService = geminiService;
    }

    @GetMapping("/stats")
    public Map<String, Object> stats() {
        Map<String, Object> stats = new LinkedHashMap<>();
        stats.put("courses", academicRepo.countSubjects());
        stats.put("calendar", calendarRepo.countAll());
        stats.put("faculty", facultyRepo.countAll());
        stats.put("scholarships", scholarshipRepo.countAll());
        stats.put("clubs", clubRepo.countAll());
        stats.put("floors", mapRepo.countFloors());
        stats.put("rooms", mapRepo.countRooms());
        stats.put("notes", academicRepo.countStudyMaterials());
        stats.put("notices", noticeRepo.countNotices());
        stats.put("webKnowledge", noticeRepo.countKnowledge());
        stats.put("users", userRepo.countAll());

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("success", true);
        res.put("dbConnected", true);
        res.put("geminiConfigured", geminiService.isGeminiConfigured());
        res.put("stats", stats);
        return res;
    }

    @PostMapping("/import")
    public Map<String, Object> runImport(@RequestParam(value = "onlyIfEmpty", defaultValue = "false") boolean onlyIfEmpty,
                                         @AuthenticationPrincipal AuthenticatedUser auth) {
        List<ImportReport> reports = importService.importAllFromDataDir(onlyIfEmpty, auth.email());
        return Map.of("success", true, "reports", reports);
    }

    @PostMapping("/upload-excel")
    public Map<String, Object> uploadExcel(@RequestParam("file") MultipartFile file,
                                           @RequestParam(value = "targetType", defaultValue = "") String targetType,
                                           @AuthenticationPrincipal AuthenticatedUser auth) throws Exception {
        if (file.isEmpty()) throw ApiException.badRequest("Please choose an Excel (.xlsx) or PDF (.pdf) file.");
        String origName = file.getOriginalFilename() == null ? "upload.xlsx" : file.getOriginalFilename();
        ImportReport report = origName.toLowerCase().endsWith(".pdf")
                ? importService.importUploadedPdf(origName, file.getInputStream(), auth.email())
                : importService.importUploadedExcel(origName, targetType, file.getInputStream(), auth.email());
        return Map.of("success", report.errors().isEmpty(), "report", report);
    }

    @PostMapping("/upload-pdf")
    public Map<String, Object> uploadPdf(@RequestParam("file") MultipartFile file,
                                         @AuthenticationPrincipal AuthenticatedUser auth) throws Exception {
        if (file.isEmpty()) throw ApiException.badRequest("Please choose a PDF file.");
        String origName = file.getOriginalFilename() == null ? "upload.pdf" : file.getOriginalFilename();
        ImportReport report = importService.importUploadedPdf(origName, file.getInputStream(), auth.email());
        return Map.of("success", report.errors().isEmpty(), "report", report);
    }

    @GetMapping("/import-logs")
    public Map<String, Object> importLogs() {
        var logs = importLogRepo.findRecent();
        return Map.of("success", true, "count", logs.size(), "data", logs);
    }

    @PostMapping("/facilities")
    public Map<String, Object> upsertFacility(@RequestBody Map<String, Object> body) {
        String name = String.valueOf(body.getOrDefault("name", "")).trim();
        if (name.isEmpty()) throw ApiException.badRequest("Facility name is required.");
        long id = mapRepo.upsertFacility(body);
        return Map.of("success", true, "id", id);
    }

    @DeleteMapping("/facilities/{id}")
    public Map<String, Object> deleteFacility(@PathVariable long id) {
        if (mapRepo.deleteFacility(id) == 0) throw ApiException.notFound("Facility not found.");
        return Map.of("success", true);
    }
}
