package in.ac.bmsce.bmsathi.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import in.ac.bmsce.bmsathi.config.AppProperties;
import in.ac.bmsce.bmsathi.dto.ChatDtos.ImportReport;
import in.ac.bmsce.bmsathi.repository.AcademicRepository;
import in.ac.bmsce.bmsathi.repository.CalendarRepository;
import in.ac.bmsce.bmsathi.repository.CampusMapRepository;
import in.ac.bmsce.bmsathi.repository.ClubRepository;
import in.ac.bmsce.bmsathi.repository.FacultyRepository;
import in.ac.bmsce.bmsathi.repository.ImportLogRepository;
import in.ac.bmsce.bmsathi.repository.ScholarshipRepository;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.DateUtil;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeFormatterBuilder;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class DataImportService {

    private static final Logger log = LoggerFactory.getLogger(DataImportService.class);
    private static final Pattern DEADLINE_PATTERN = Pattern.compile("(\\d{1,2})[-/\\s]([A-Za-z]{3,9})[-/\\s](\\d{4})");
    private static final Pattern DOT_DATE_PATTERN = Pattern.compile("(\\d{1,2})\\.(\\d{1,2})\\.(\\d{4})");
    private static final Pattern PDF_NAME_PATTERN = Pattern.compile("Name\\s+of\\s+the\\s+Faculty\\s*[:\\-]?\\s*(.+)", Pattern.CASE_INSENSITIVE);
    private static final Pattern PDF_DESIG_PATTERN = Pattern.compile("Designation\\s*[:\\-]?\\s*(.+)", Pattern.CASE_INSENSITIVE);
    private static final Pattern PDF_DEPT_PATTERN = Pattern.compile("Department\\s*[:\\-]?\\s*(.+)", Pattern.CASE_INSENSITIVE);
    private static final Pattern PDF_SHORT_CODE_PATTERN = Pattern.compile("[\\(\\[]\\s*([A-Za-z]{2,5})\\s*[\\)\\]](?:\\s+(?:MCA|CSE|ISE|ECE|EEE|CV|CSDS|AIML|AIDS))?\\s*$", Pattern.CASE_INSENSITIVE);
    private static final Pattern FLOOR_NUM_PATTERN = Pattern.compile("(\\d+)");
    private static final Set<String> NON_PERSONAL_CODES = Set.of("CSDS", "AIML", "CV", "EEE", "MCA", "AIDS", "CSE", "ISE", "ECE", "IOT");

    private static final DateTimeFormatter DATE_FLEX = new DateTimeFormatterBuilder()
            .parseCaseInsensitive()
            .appendPattern("d MMM yyyy")
            .toFormatter(Locale.ENGLISH);

    private final AppProperties props;
    private final AcademicRepository academicRepo;
    private final CalendarRepository calendarRepo;
    private final ClubRepository clubRepo;
    private final ScholarshipRepository scholarshipRepo;
    private final FacultyRepository facultyRepo;
    private final CampusMapRepository mapRepo;
    private final ImportLogRepository importLogRepo;
    private final ObjectMapper mapper = new ObjectMapper();
    private final DataFormatter formatter = new DataFormatter();

    public DataImportService(AppProperties props,
                             AcademicRepository academicRepo,
                             CalendarRepository calendarRepo,
                             ClubRepository clubRepo,
                             ScholarshipRepository scholarshipRepo,
                             FacultyRepository facultyRepo,
                             CampusMapRepository mapRepo,
                             ImportLogRepository importLogRepo) {
        this.props = props;
        this.academicRepo = academicRepo;
        this.calendarRepo = calendarRepo;
        this.clubRepo = clubRepo;
        this.scholarshipRepo = scholarshipRepo;
        this.facultyRepo = facultyRepo;
        this.mapRepo = mapRepo;
        this.importLogRepo = importLogRepo;
    }

    /**
     * Imports baseline files from `server/data/` and then scans `server/data/additional_uploads/`
     * so all current and future Excel/PDF uploads are merged safely without overwriting valid records.
     */
    public List<ImportReport> importAllFromDataDir(boolean onlyIfEmpty, String importedBy) {
        File dir = Path.of(props.getDataDir()).toFile();
        List<ImportReport> reports = new ArrayList<>();
        if (!dir.exists() || !dir.isDirectory()) {
            log.warn("Data directory not found: {}", dir.getAbsolutePath());
            reports.add(new ImportReport(dir.getAbsolutePath(), "directory", 0, 0, 0, 0, 0,
                    List.of(), List.of("Configured data directory does not exist."), Map.of()));
            return reports;
        }

        // 1. PJ Block & PG Block Campus Map (from baseline fire-escape-plan.html)
        if (!onlyIfEmpty || mapRepo.countRooms() == 0) {
            reports.add(importPjBlockPlan(importedBy));
        }

        // 2. Calendar.xlsx
        File calFile = new File(dir, "Calendar.xlsx");
        if (calFile.exists() && (!onlyIfEmpty || calendarRepo.countAll() == 0)) {
            reports.add(importCalendarFile(calFile, importedBy));
        }

        // 3. Clubs.xlsx
        File clubsFile = new File(dir, "Clubs.xlsx");
        if (clubsFile.exists() && (!onlyIfEmpty || clubRepo.countAll() == 0)) {
            reports.add(importClubsFile(clubsFile, importedBy));
        }

        // 4. Courses.xlsx
        File coursesFile = new File(dir, "Courses.xlsx");
        if (coursesFile.exists() && (!onlyIfEmpty || academicRepo.countSubjects() == 0)) {
            reports.add(importCoursesFile(coursesFile, importedBy));
        }

        // 5. Scholarships.xlsx
        File schFile = new File(dir, "Scholarships.xlsx");
        if (schFile.exists() && (!onlyIfEmpty || scholarshipRepo.countAll() == 0)) {
            reports.add(importScholarshipsFile(schFile, importedBy));
        }

        // 6. faculty_with_schedule.json + faculty_emails.json
        File facFile = new File(dir, "faculty_with_schedule.json");
        File emailFile = new File(dir, "faculty_emails.json");
        if (facFile.exists() && (!onlyIfEmpty || facultyRepo.countAll() == 0)) {
            reports.add(importFacultyJson(facFile, emailFile, importedBy));
        }

        // 7. Inspect any PDFs directly in server/data/
        File[] rootPdfs = dir.listFiles((d, name) -> name.toLowerCase().endsWith(".pdf"));
        if (rootPdfs != null) {
            Arrays.sort(rootPdfs, Comparator.comparing(File::getName));
            for (File pdf : rootPdfs) {
                reports.add(importOrInspectPdfFile(pdf, importedBy));
            }
        }

        // 8. Scan server/data/additional_uploads/ (ALWAYS safe & idempotent — never overwrites valid data)
        File additionalDir = new File(dir, "additional_uploads");
        if (additionalDir.exists() && additionalDir.isDirectory()) {
            reports.addAll(importAdditionalUploadsDir(additionalDir, dir, importedBy));
        }

        return reports;
    }

    /**
     * Scans `additional_uploads/` (recursively) and auto-detects how to safely import each
     * Excel (.xlsx), PDF (.pdf), or HTML file placed there — now and in the future.
     */
    public List<ImportReport> importAdditionalUploadsDir(File additionalDir, File baseDataDir, String importedBy) {
        List<ImportReport> reports = new ArrayList<>();
        List<File> files = new ArrayList<>();
        collectFilesRecursively(additionalDir, files);
        files.sort(Comparator.comparing(File::getName, String.CASE_INSENSITIVE_ORDER));

        for (File f : files) {
            String name = f.getName();
            String lower = name.toLowerCase(Locale.ROOT);
            String label = "additional_uploads/" + name;

            if (lower.endsWith(".xlsx")) {
                // Fast SHA-256 check against identically named baseline file
                File baselineCounterpart = new File(baseDataDir, name);
                if (baselineCounterpart.exists() && filesHaveSameSha256(baselineCounterpart, f)) {
                    reports.add(finishReport(label, "xlsx-duplicate-file", 0, 0, 1, 0, 0,
                            List.of("File is byte-for-byte identical (SHA-256) to baseline server/data/" + name + "; skipped safely."),
                            List.of(), Map.of("sha256Match", true), importedBy));
                    continue;
                }
                reports.add(autoImportExcelFile(f, label, importedBy));
            } else if (lower.endsWith(".pdf")) {
                reports.add(importOrInspectPdfFile(f, label, importedBy));
            } else if (lower.endsWith(".html") && lower.contains("fire-escape")) {
                File baselineHtml = new File(baseDataDir, name);
                if (baselineHtml.exists() && filesHaveSameSha256(baselineHtml, f)) {
                    reports.add(finishReport(label, "html-duplicate-plan", 0, 0, 1, 0, 0,
                            List.of("Identical to baseline server/data/" + name + "; skipped."),
                            List.of(), Map.of(), importedBy));
                } else {
                    reports.add(finishReport(label, "html-superseded-plan", 0, 0, 1, 0, 1,
                            List.of("Older/different schematic floor plan (" + f.length() + " bytes vs baseline "
                                    + (baselineHtml.exists() ? baselineHtml.length() : 0)
                                    + " bytes). Existing PJ Block rooms were NOT overwritten."),
                            List.of(), Map.of(), importedBy));
                }
            }
        }
        return reports;
    }

    public ImportReport importUploadedExcel(String fileName, String targetType, InputStream is, String importedBy) {
        String lower = (targetType == null ? "" : targetType).trim().toLowerCase(Locale.ROOT);
        try {
            byte[] bytes = is.readAllBytes();
            if (lower.isBlank() || lower.equals("auto")) {
                return autoImportExcelBytes(fileName, bytes, importedBy);
            }
            if (lower.contains("staff") || lower.contains("directory")) {
                return importStaffDirectoryStream(fileName, new ByteArrayInputStream(bytes), importedBy);
            }
            if (lower.contains("holiday")) {
                return importPublicHolidaysStream(fileName, new ByteArrayInputStream(bytes), importedBy);
            }
            if (lower.contains("calendar")) {
                // Support both standard Calendar.xlsx and multi-sheet academic calendar workbooks
                return autoImportCalendarBytes(fileName, bytes, importedBy);
            }
            if (lower.contains("club")) {
                return autoImportClubsBytes(fileName, bytes, importedBy);
            }
            if (lower.contains("course")) {
                return importCoursesStream(fileName, new ByteArrayInputStream(bytes), importedBy);
            }
            if (lower.contains("scholarship")) {
                return importScholarshipsStream(fileName, new ByteArrayInputStream(bytes), importedBy);
            }
            return autoImportExcelBytes(fileName, bytes, importedBy);
        } catch (Exception e) {
            return finishReport(fileName, "excel-error", 0, 0, 0, 0, 0,
                    List.of(), List.of("Excel upload failed: " + e.getMessage()), Map.of(), importedBy);
        }
    }

    public ImportReport importUploadedPdf(String fileName, InputStream is, String importedBy) {
        try {
            Path temp = Files.createTempFile("bmsathi-upload-", ".pdf");
            try {
                Files.write(temp, is.readAllBytes());
                return importOrInspectPdfFile(temp.toFile(), fileName, importedBy);
            } finally {
                Files.deleteIfExists(temp);
            }
        } catch (Exception e) {
            return finishReport(fileName, "pdf-error", 0, 0, 0, 0, 0,
                    List.of(), List.of("PDF upload failed: " + e.getMessage()), Map.of(), importedBy);
        }
    }

    public ImportReport autoImportExcelFile(File file, String displayName, String importedBy) {
        try {
            byte[] bytes = Files.readAllBytes(file.toPath());
            return autoImportExcelBytes(displayName, bytes, importedBy);
        } catch (Exception e) {
            return finishReport(displayName, "xlsx-error", 0, 0, 0, 0, 0,
                    List.of(), List.of(e.getMessage()), Map.of(), importedBy);
        }
    }

    private ImportReport autoImportExcelBytes(String displayName, byte[] bytes, String importedBy) {
        try (Workbook wb = new XSSFWorkbook(new ByteArrayInputStream(bytes))) {
            List<String> sheetNames = new ArrayList<>();
            for (int i = 0; i < wb.getNumberOfSheets(); i++) {
                sheetNames.add(wb.getSheetName(i));
            }
            String joinedSheets = String.join(" | ", sheetNames).toLowerCase(Locale.ROOT);
            String lowerName = displayName.toLowerCase(Locale.ROOT);

            // 1. Staff directory
            if (joinedSheets.contains("staff directory") || hasHeaderMatching(wb, "staff name", "cabin number")) {
                return importStaffDirectoryStream(displayName, new ByteArrayInputStream(bytes), importedBy);
            }
            // 2. Public holidays workbook
            if (joinedSheets.contains("public holidays") || hasHeaderMatching(wb, "public holidays", "date")) {
                return importPublicHolidaysStream(displayName, new ByteArrayInputStream(bytes), importedBy);
            }
            // 3. Multi-sheet academic calendar workbook (e.g. VII Semester, III & V Semesters, I Semester)
            if (joinedSheets.contains("vii semester") || joinedSheets.contains("iii & v") || joinedSheets.contains("i semester")
                    || (wb.getSheet("Calendar + Holidays") == null && hasHeaderMatching(wb, "event", "semester"))) {
                return importMultiSheetAcademicCalendarStream(displayName, new ByteArrayInputStream(bytes), importedBy);
            }
            // 4. Standard Calendar + Holidays workbook
            if (wb.getSheet("Calendar + Holidays") != null || hasHeaderMatching(wb, "event / holiday", "type")) {
                return importCalendarStream(displayName, new ByteArrayInputStream(bytes), importedBy);
            }
            // 5. Cleaned Clubs workbook (with Priority / Review Notes)
            if (wb.getSheet("All Clubs") != null || hasHeaderMatching(wb, "club name", "review notes")) {
                return importClubsCleanedStream(displayName, new ByteArrayInputStream(bytes), importedBy);
            }
            // 6. Standard Clubs workbook
            if (wb.getSheet("BMSCE Clubs") != null || hasHeaderMatching(wb, "club name", "category")) {
                return importClubsStream(displayName, new ByteArrayInputStream(bytes), importedBy);
            }
            // 7. Courses workbook
            if (wb.getSheet("Semester Courses") != null || hasHeaderMatching(wb, "course name", "credits")) {
                return importCoursesStream(displayName, new ByteArrayInputStream(bytes), importedBy);
            }
            // 8. Scholarships workbook
            if (wb.getSheet("Filled Scholarship Data") != null || hasHeaderMatching(wb, "scholarship name", "provider")) {
                return importScholarshipsStream(displayName, new ByteArrayInputStream(bytes), importedBy);
            }

            // Fallback by filename hint
            if (lowerName.contains("staff") || lowerName.contains("faculty")) {
                return importStaffDirectoryStream(displayName, new ByteArrayInputStream(bytes), importedBy);
            }
            if (lowerName.contains("holiday")) {
                return importPublicHolidaysStream(displayName, new ByteArrayInputStream(bytes), importedBy);
            }
            if (lowerName.contains("calendar")) {
                return autoImportCalendarBytes(displayName, bytes, importedBy);
            }
            if (lowerName.contains("club")) {
                return autoImportClubsBytes(displayName, bytes, importedBy);
            }
            if (lowerName.contains("course")) {
                return importCoursesStream(displayName, new ByteArrayInputStream(bytes), importedBy);
            }
            if (lowerName.contains("scholarship")) {
                return importScholarshipsStream(displayName, new ByteArrayInputStream(bytes), importedBy);
            }

            return finishReport(displayName, "xlsx-unrecognized", 0, 0, 0, 0, wb.getNumberOfSheets(),
                    List.of("Unrecognized Excel schema. Sheets found: " + String.join(", ", sheetNames) + ". Marked for manual review."),
                    List.of(), Map.of("sheets", sheetNames), importedBy);
        } catch (Exception e) {
            return finishReport(displayName, "xlsx-error", 0, 0, 0, 0, 0,
                    List.of(), List.of(e.getMessage()), Map.of(), importedBy);
        }
    }

    private ImportReport autoImportCalendarBytes(String fileName, byte[] bytes, String importedBy) throws Exception {
        try (Workbook wb = new XSSFWorkbook(new ByteArrayInputStream(bytes))) {
            if (wb.getSheet("Calendar + Holidays") != null || hasHeaderMatching(wb, "event / holiday", "type")) {
                return importCalendarStream(fileName, new ByteArrayInputStream(bytes), importedBy);
            }
            if (hasHeaderMatching(wb, "public holidays", "date")) {
                return importPublicHolidaysStream(fileName, new ByteArrayInputStream(bytes), importedBy);
            }
            return importMultiSheetAcademicCalendarStream(fileName, new ByteArrayInputStream(bytes), importedBy);
        }
    }

    private ImportReport autoImportClubsBytes(String fileName, byte[] bytes, String importedBy) throws Exception {
        try (Workbook wb = new XSSFWorkbook(new ByteArrayInputStream(bytes))) {
            if (wb.getSheet("All Clubs") != null || hasHeaderMatching(wb, "club name", "review notes")) {
                return importClubsCleanedStream(fileName, new ByteArrayInputStream(bytes), importedBy);
            }
            return importClubsStream(fileName, new ByteArrayInputStream(bytes), importedBy);
        }
    }

    public ImportReport importPjBlockPlan(String importedBy) {
        List<String> notes = new ArrayList<>();
        List<String> errors = new ArrayList<>();
        int found = 0;
        int imported = 0;
        int duplicates = 0;

        try {
            int pjBlockId = mapRepo.upsertBlock(
                    "pj-block",
                    "PJ Block (Platinum Jubilee Block)",
                    7,
                    true,
                    "Redrawn schematic from supplied fire-escape-plan.html wall plans",
                    "Ground Floor plus Floors 1 to 7 (8 levels total). Positions are approximate schematic representations."
            );

            mapRepo.upsertBlock(
                    "pg-block",
                    "PG Block",
                    5,
                    true,
                    "Official PG Block floor plans were not provided in source documents",
                    "5 floors listed (Ground to 4th Floor). Schematic placeholder only; no classroom positions fabricated."
            );

            for (PjBlockPlanBuilder.FloorDef f : PjBlockPlanBuilder.buildAllFloors()) {
                int floorId = mapRepo.upsertFloor(
                        pjBlockId, f.floorKey(), f.floorNumber(), f.floorName(), f.department(),
                        f.mode(), f.viewBox(), f.clipOutline(), f.outlinePath(),
                        f.corridors(), f.stairs(), f.extraLabels(), PjBlockPlanBuilder.LAYOUT_VERSION,
                        true,
                        "Schematic redrawn from supplied fire-escape-plan.html wall plans. Positions are approximate."
                );
                for (PjBlockPlanBuilder.RoomDef r : f.rooms()) {
                    found++;
                    if (mapRepo.roomExistsOnFloor(floorId, r.roomCode())) {
                        duplicates++;
                        continue;
                    }
                    Map<String, Object> rm = new LinkedHashMap<>();
                    rm.put("roomNo", r.roomNo());
                    rm.put("label", r.label());
                    rm.put("type", r.type());
                    rm.put("kind", r.kind());
                    rm.put("x", r.x());
                    rm.put("y", r.y());
                    rm.put("width", r.width());
                    rm.put("height", r.height());
                    rm.put("interactive", r.interactive());
                    rm.put("verificationStatus", "Schematic (wall plan)");
                    mapRepo.insertRoomByFloorId(floorId, r.roomCode(), rm);
                    imported++;
                }
            }
            notes.add("PJ Block (Ground + 7 floors) schematic imported; PG Block kept as 5-floor schematic placeholder with no fabricated rooms.");
        } catch (Exception e) {
            errors.add(e.getMessage());
        }
        return finishReport("fire-escape-plan.html (PJ Block)", "html-plan", found, imported, duplicates, 0, 0, notes, errors, Map.of(), importedBy);
    }

    public ImportReport importCalendarFile(File file, String importedBy) {
        try (InputStream is = new FileInputStream(file)) {
            return importCalendarStream(file.getName(), is, importedBy);
        } catch (Exception e) {
            return finishReport(file.getName(), "xlsx-calendar", 0, 0, 0, 0, 0, List.of(), List.of(e.getMessage()), Map.of(), importedBy);
        }
    }

    public ImportReport importCalendarStream(String fileName, InputStream is, String importedBy) {
        int found = 0, imported = 0, duplicates = 0, invalid = 0, review = 0;
        List<String> notes = new ArrayList<>();
        List<String> errors = new ArrayList<>();
        List<Map<String, Object>> sheetStats = new ArrayList<>();

        try (Workbook wb = new XSSFWorkbook(is)) {
            Sheet sheet = wb.getSheet("Calendar + Holidays");
            if (sheet == null) sheet = wb.getSheetAt(0);
            Map<String, Integer> cols = headerMap(sheet.getRow(0));
            for (int r = 1; r <= sheet.getLastRowNum(); r++) {
                Row row = sheet.getRow(r);
                if (isRowEmpty(row)) continue;
                String title = getStr(row, cols, "Event / Holiday");
                String rawType = getStr(row, cols, "Type");
                if (title.isBlank() || rawType.isBlank()) {
                    // Skip section divider rows like "Events without an exact date..."
                    if (!rawType.isBlank() || (title.isBlank() && getStr(row, cols, "Applies To").isBlank())) {
                        continue;
                    }
                    invalid++;
                    continue;
                }
                found++;
                LocalDate startDate = getDate(row, cols, "Start Date");
                LocalDate endDate = getDate(row, cols, "End Date");
                if (endDate == null) endDate = startDate;
                if (startDate == null) review++;

                String appliesTo = defaultIfBlank(getStr(row, cols, "Applies To"), "All");
                String origText = getStr(row, cols, "Original Date Text (calendar)");

                Map<String, Object> p = new LinkedHashMap<>();
                p.put("title", title);
                p.put("rawType", rawType);
                p.put("type", mapCalendarType(rawType, title));
                p.put("appliesTo", appliesTo);
                p.put("month", getStr(row, cols, "Month"));
                p.put("day", getStr(row, cols, "Day"));
                p.put("days", getStr(row, cols, "Days"));
                p.put("startDate", startDate != null ? startDate.toString() : null);
                p.put("endDate", endDate != null ? endDate.toString() : null);
                p.put("originalDateText", origText);
                p.put("note", getStr(row, cols, "Note"));

                if ("Public Holiday".equalsIgnoreCase(rawType)) {
                    if (calendarRepo.holidayExists(title, startDate)) { duplicates++; continue; }
                    calendarRepo.insertHoliday(p);
                } else {
                    if (calendarRepo.eventExistsForGroup(title, startDate, appliesTo, origText)) { duplicates++; continue; }
                    calendarRepo.insertEvent(p);
                }
                imported++;
            }
            sheetStats.add(sheetStat(sheet.getSheetName(), found, imported, duplicates, invalid, review));
            notes.add("Public holidays stored in public_holidays; academic events/CIE/SEE stored in academic_events.");
        } catch (Exception e) {
            errors.add(e.getMessage());
        }
        return finishReport(fileName, "xlsx-calendar", found, imported, duplicates, invalid, review,
                notes, errors, Map.of("sheets", sheetStats), importedBy);
    }

    /**
     * Imports multi-sheet semester calendar workbooks like Academic_Calendars_2026-27_New_Workbook.xlsx
     * (sheets: 'VII Semester', 'III & V Semesters', 'I Semester') where each sheet has a title block
     * and an EVENT | <Semester> header row inside the first 10 rows.
     */
    public ImportReport importMultiSheetAcademicCalendarStream(String fileName, InputStream is, String importedBy) {
        int totalFound = 0, totalImported = 0, totalDup = 0, totalInvalid = 0, totalReview = 0;
        List<String> notes = new ArrayList<>();
        List<String> errors = new ArrayList<>();
        List<Map<String, Object>> sheetStats = new ArrayList<>();

        try (Workbook wb = new XSSFWorkbook(is)) {
            for (int si = 0; si < wb.getNumberOfSheets(); si++) {
                Sheet sheet = wb.getSheetAt(si);
                String sheetName = sheet.getSheetName().trim();
                int headerRowIdx = findHeaderRow(sheet, "event", 10);
                if (headerRowIdx < 0) continue;

                Row headerRow = sheet.getRow(headerRowIdx);
                String appliesTo = sheetName;
                Cell col1 = headerRow.getCell(1);
                if (col1 != null && !formatter.formatCellValue(col1).trim().isBlank()) {
                    appliesTo = sheetName; // clean tab label (e.g. "VII Semester")
                }

                int sFound = 0, sImported = 0, sDup = 0, sInvalid = 0, sReview = 0;
                for (int r = headerRowIdx + 1; r <= sheet.getLastRowNum(); r++) {
                    Row row = sheet.getRow(r);
                    if (isRowEmpty(row)) continue;
                    String title = getCellStr(row, 0);
                    String dateText = getCellStr(row, 1);
                    if (title.isBlank()) { sInvalid++; continue; }
                    String lowTitle = title.toLowerCase(Locale.ROOT);
                    if (lowTitle.equals("notes") || title.startsWith("•") || title.startsWith("- ")) continue;

                    sFound++;
                    LocalDate[] range = parseDotDateRange(dateText);
                    LocalDate startDate = range[0];
                    LocalDate endDate = range[1] != null ? range[1] : startDate;
                    if (startDate == null) sReview++;

                    if (calendarRepo.eventExistsForGroup(title, startDate, appliesTo, dateText)) {
                        sDup++;
                        continue;
                    }

                    String note = dateText.toLowerCase(Locale.ROOT).contains("tentative") ? "Tentative" : "";
                    if (startDate == null && !dateText.isBlank()) {
                        note = dateText.equalsIgnoreCase("NA") ? "Not applicable" : "No exact date in calendar";
                    }

                    Map<String, Object> p = new LinkedHashMap<>();
                    p.put("title", title);
                    p.put("rawType", "Academic Event");
                    p.put("type", mapCalendarType("Academic Event", title));
                    p.put("appliesTo", appliesTo);
                    p.put("month", startDate != null ? startDate.format(DateTimeFormatter.ofPattern("MMM yyyy", Locale.ENGLISH)) : "");
                    p.put("day", startDate != null ? startDate.format(DateTimeFormatter.ofPattern("EEEE", Locale.ENGLISH)) : "");
                    p.put("days", (startDate != null && endDate != null) ? String.valueOf(ChronoUnit.DAYS.between(startDate, endDate) + 1) : "");
                    p.put("startDate", startDate != null ? startDate.toString() : null);
                    p.put("endDate", endDate != null ? endDate.toString() : null);
                    p.put("originalDateText", dateText);
                    p.put("note", note);
                    calendarRepo.insertEvent(p);
                    sImported++;
                }

                totalFound += sFound;
                totalImported += sImported;
                totalDup += sDup;
                totalInvalid += sInvalid;
                totalReview += sReview;
                sheetStats.add(sheetStat(sheetName, sFound, sImported, sDup, sInvalid, sReview));
            }
            notes.add("Multi-sheet academic calendar parsed via Apache POI; undated/relative entries preserved honestly without fabricating dates.");
        } catch (Exception e) {
            errors.add(e.getMessage());
        }
        return finishReport(fileName, "xlsx-calendar-multisheet", totalFound, totalImported, totalDup, totalInvalid, totalReview,
                notes, errors, Map.of("sheets", sheetStats), importedBy);
    }

    /**
     * Imports standalone public holiday workbooks like Public_Holidays_2027.xlsx.
     */
    public ImportReport importPublicHolidaysStream(String fileName, InputStream is, String importedBy) {
        int found = 0, imported = 0, duplicates = 0, invalid = 0, review = 0;
        List<String> notes = new ArrayList<>();
        List<String> errors = new ArrayList<>();
        List<Map<String, Object>> sheetStats = new ArrayList<>();

        try (Workbook wb = new XSSFWorkbook(is)) {
            Sheet sheet = wb.getSheetAt(0);
            int headerIdx = findHeaderRowWithTokens(sheet, 10, "public holidays", "date");
            if (headerIdx < 0) headerIdx = findHeaderRowWithTokens(sheet, 10, "holiday", "date");
            if (headerIdx < 0) headerIdx = 0;
            Map<String, Integer> cols = headerMap(sheet.getRow(headerIdx));

            for (int r = headerIdx + 1; r <= sheet.getLastRowNum(); r++) {
                Row row = sheet.getRow(r);
                if (isRowEmpty(row)) continue;
                String sl = getCellStr(row, 0);
                if (sl.equalsIgnoreCase("Total") || sl.equalsIgnoreCase("Note:") || sl.startsWith("Note")) continue;
                String title = firstNonBlank(getStr(row, cols, "PUBLIC HOLIDAYS"), getStr(row, cols, "Holiday"));
                if (title.isBlank()) {
                    if (sl.matches("\\d+")) invalid++;
                    continue;
                }
                found++;
                LocalDate date = firstNonNull(getDate(row, cols, "DATE"), getDate(row, cols, "Holiday Date"));
                if (date == null) review++;
                String displayTitle = toTitleCaseIfAllCaps(title);
                if (calendarRepo.holidayExists(title, date) || calendarRepo.holidayExists(displayTitle, date)) {
                    duplicates++;
                    continue;
                }
                Map<String, Object> p = new LinkedHashMap<>();
                p.put("title", displayTitle);
                p.put("rawType", "Public Holiday");
                p.put("type", "holiday");
                p.put("appliesTo", "All semesters");
                p.put("month", date != null ? date.format(DateTimeFormatter.ofPattern("MMM yyyy", Locale.ENGLISH)) : "");
                p.put("day", firstNonBlank(getStr(row, cols, "DAYS"),
                        date != null ? date.format(DateTimeFormatter.ofPattern("EEEE", Locale.ENGLISH)) : ""));
                p.put("days", "1");
                p.put("startDate", date != null ? date.toString() : null);
                p.put("endDate", date != null ? date.toString() : null);
                p.put("originalDateText", date != null ? date.toString() : "");
                p.put("note", "Public holiday");
                calendarRepo.insertHoliday(p);
                imported++;
            }
            sheetStats.add(sheetStat(sheet.getSheetName(), found, imported, duplicates, invalid, review));
            notes.add("Weekly-off rule noted in source sheet: all Sundays, 2nd Saturdays, and 4th Saturdays are holidays.");
        } catch (Exception e) {
            errors.add(e.getMessage());
        }
        return finishReport(fileName, "xlsx-holidays", found, imported, duplicates, invalid, review,
                notes, errors, Map.of("sheets", sheetStats), importedBy);
    }

    public ImportReport importClubsFile(File file, String importedBy) {
        try (InputStream is = new FileInputStream(file)) {
            return importClubsStream(file.getName(), is, importedBy);
        } catch (Exception e) {
            return finishReport(file.getName(), "xlsx-clubs", 0, 0, 0, 0, 0, List.of(), List.of(e.getMessage()), Map.of(), importedBy);
        }
    }

    public ImportReport importClubsStream(String fileName, InputStream is, String importedBy) {
        int found = 0, imported = 0, duplicates = 0, invalid = 0, review = 0;
        List<String> notes = new ArrayList<>();
        List<String> errors = new ArrayList<>();
        List<Map<String, Object>> sheetStats = new ArrayList<>();

        try (Workbook wb = new XSSFWorkbook(is)) {
            Sheet sheet = wb.getSheet("BMSCE Clubs");
            if (sheet == null) sheet = wb.getSheetAt(0);
            Map<String, Integer> cols = headerMap(sheet.getRow(0));
            for (int r = 1; r <= sheet.getLastRowNum(); r++) {
                Row row = sheet.getRow(r);
                if (isRowEmpty(row)) continue;
                String name = getStr(row, cols, "Club Name");
                if (name.isBlank()) { invalid++; continue; }
                found++;
                if (clubRepo.existsByName(name)) { duplicates++; continue; }
                String category = defaultIfBlank(getStr(row, cols, "Category"), "Student Club");
                String desc = getStr(row, cols, "Description");
                String ig = getStr(row, cols, "Instagram Link");
                if (desc.isBlank()) review++;

                Map<String, Object> p = new LinkedHashMap<>();
                p.put("sno", found);
                p.put("name", name);
                p.put("category", category);
                p.put("description", desc);
                p.put("instagramLink", ig);
                p.put("icon", mapClubIcon(category, name));
                clubRepo.insert(p);
                imported++;
            }
            sheetStats.add(sheetStat(sheet.getSheetName(), found, imported, duplicates, invalid, review));
            notes.add("Coordinators left empty where not provided in source Excel (never fabricated).");
        } catch (Exception e) {
            errors.add(e.getMessage());
        }
        return finishReport(fileName, "xlsx-clubs", found, imported, duplicates, invalid, review,
                notes, errors, Map.of("sheets", sheetStats), importedBy);
    }

    /**
     * Imports cleaned clubs workbooks like BMSCE_Clubs_Cleaned.xlsx (with Priority & Review Notes).
     * Never overwrites existing valid Instagram links (e.g. search-page URLs or shared links flagged in Review Notes).
     */
    public ImportReport importClubsCleanedStream(String fileName, InputStream is, String importedBy) {
        int found = 0, imported = 0, duplicates = 0, invalid = 0, review = 0, enriched = 0;
        List<String> notes = new ArrayList<>();
        List<String> errors = new ArrayList<>();
        List<Map<String, Object>> sheetStats = new ArrayList<>();

        try (Workbook wb = new XSSFWorkbook(is)) {
            Sheet sheet = wb.getSheet("All Clubs");
            if (sheet == null) sheet = wb.getSheetAt(0);
            Map<String, Integer> cols = headerMap(sheet.getRow(0));
            for (int r = 1; r <= sheet.getLastRowNum(); r++) {
                Row row = sheet.getRow(r);
                if (isRowEmpty(row)) continue;
                String name = getStr(row, cols, "Club Name");
                if (name.isBlank()) { invalid++; continue; }
                found++;
                String priority = getStr(row, cols, "Priority");
                String category = defaultIfBlank(getStr(row, cols, "Category"), "Student Club");
                String desc = getStr(row, cols, "Description");
                String ig = getStr(row, cols, "Instagram Link");
                String reviewNote = getStr(row, cols, "Review Notes");
                if (!reviewNote.isBlank()) review++;

                // Avoid importing search-page placeholder URLs over empty or valid links
                boolean isSearchUrl = ig.toLowerCase(Locale.ROOT).contains("/explore/search/");
                String safeIgForEnrich = isSearchUrl ? "" : ig;

                if (clubRepo.existsByName(name)) {
                    duplicates++;
                    int e = clubRepo.enrichMetadataIfBlank(name, priority, reviewNote, desc, safeIgForEnrich);
                    if (e > 0) enriched++;
                    continue;
                }

                Map<String, Object> p = new LinkedHashMap<>();
                p.put("sno", found);
                p.put("name", name);
                p.put("category", category);
                p.put("description", desc);
                p.put("instagramLink", ig);
                p.put("priority", priority);
                p.put("reviewNotes", reviewNote);
                p.put("icon", mapClubIcon(category, name));
                clubRepo.insert(p);
                imported++;
            }
            sheetStats.add(sheetStat(sheet.getSheetName(), found, imported, duplicates, invalid, review));
            if (wb.getSheet("Important Clubs") != null) {
                notes.add("'Important Clubs' sheet is a priority subset of 'All Clubs' (applied via clubs.priority).");
            }
            notes.add("Enriched blank priority/review_notes on " + enriched + " existing club(s) without overwriting existing valid Instagram links.");
        } catch (Exception e) {
            errors.add(e.getMessage());
        }
        return finishReport(fileName, "xlsx-clubs-cleaned", found, imported, duplicates, invalid, review,
                notes, errors, Map.of("sheets", sheetStats, "enrichedExisting", enriched), importedBy);
    }

    /**
     * Imports cleaned staff directory workbooks (e.g. staff_directory_cleaned.xlsx).
     * Matches existing faculty records and strictly fills ONLY blank/NULL fields (cabin, floor, mobile,
     * designation, short_code). Never overwrites existing valid data.
     */
    public ImportReport importStaffDirectoryStream(String fileName, InputStream is, String importedBy) {
        int found = 0, imported = 0, duplicates = 0, invalid = 0, review = 0, enriched = 0;
        List<String> notes = new ArrayList<>();
        List<String> errors = new ArrayList<>();
        List<Map<String, Object>> sheetStats = new ArrayList<>();

        try (Workbook wb = new XSSFWorkbook(is)) {
            Sheet sheet = wb.getSheet("Staff Directory");
            if (sheet == null) sheet = wb.getSheetAt(0);
            Map<String, Integer> cols = headerMap(sheet.getRow(0));

            for (int r = 1; r <= sheet.getLastRowNum(); r++) {
                Row row = sheet.getRow(r);
                if (isRowEmpty(row)) continue;
                String name = getStr(row, cols, "Staff Name");
                if (name.isBlank()) { invalid++; continue; }
                found++;
                String cabin = getStr(row, cols, "Cabin Number");
                String floorStr = getStr(row, cols, "Floor");
                Integer floorNum = parseFloorNumber(floorStr);
                String building = floorStr.toLowerCase(Locale.ROOT).contains("aps") ? "APS Block" : null;
                String shortCode = getStr(row, cols, "Short Form");
                String desig = getStr(row, cols, "Designation");
                String mobile = getStr(row, cols, "Staff Mobile Number");
                if (cabin.isBlank()) review++;

                Long existingId = facultyRepo.findFacultyIdForMerge(shortCode, name);
                if (existingId != null) {
                    duplicates++;
                    boolean changed = facultyRepo.enrichMissingFields(
                            existingId, shortCode, desig, null, mobile, building, floorNum, cabin, null);
                    if (changed) enriched++;
                    continue;
                }

                Map<String, Object> p = new LinkedHashMap<>();
                p.put("name", name);
                p.put("name_in_directory", name);
                p.put("short_code", shortCode);
                p.put("designation", desig);
                p.put("mobile", mobile);
                p.put("building", building);
                p.put("floor", floorNum);
                p.put("cabin", cabin);
                p.put("in_directory", true);
                p.put("match_type", "Staff directory Excel (" + fileName + ")");
                facultyRepo.insertFaculty(p);
                imported++;
            }
            sheetStats.add(sheetStat(sheet.getSheetName(), found, imported, duplicates, invalid, review));
            notes.add("Matched existing faculty by short code / normalized name; enriched " + enriched + " record(s) with missing fields only (no overwrites).");
        } catch (Exception e) {
            errors.add(e.getMessage());
        }
        return finishReport(fileName, "xlsx-staff-directory", found, imported, duplicates, invalid, review,
                notes, errors, Map.of("sheets", sheetStats, "enrichedExisting", enriched), importedBy);
    }

    public ImportReport importCoursesFile(File file, String importedBy) {
        try (InputStream is = new FileInputStream(file)) {
            return importCoursesStream(file.getName(), is, importedBy);
        } catch (Exception e) {
            return finishReport(file.getName(), "xlsx-courses", 0, 0, 0, 0, 0, List.of(), List.of(e.getMessage()), Map.of(), importedBy);
        }
    }

    public ImportReport importCoursesStream(String fileName, InputStream is, String importedBy) {
        int found = 0, imported = 0, duplicates = 0, invalid = 0, review = 0;
        List<String> notes = new ArrayList<>();
        List<String> errors = new ArrayList<>();
        List<Map<String, Object>> sheetStats = new ArrayList<>();

        try (Workbook wb = new XSSFWorkbook(is)) {
            // Specializations
            Sheet specSheet = wb.getSheet("Specializations");
            if (specSheet != null) {
                int spFound = 0;
                Map<String, Integer> sCols = headerMap(specSheet.getRow(0));
                for (int r = 1; r <= specSheet.getLastRowNum(); r++) {
                    Row row = specSheet.getRow(r);
                    if (isRowEmpty(row)) continue;
                    String k = getStr(row, sCols, "KEY");
                    String v = getStr(row, sCols, "SPECIALIZATION");
                    if (!k.isBlank() && !v.isBlank()) {
                        spFound++;
                        academicRepo.upsertSpecialization(k, v);
                    }
                }
                sheetStats.add(sheetStat("Specializations", spFound, spFound, 0, 0, 0));
            }

            // Semester Courses
            Sheet semSheet = wb.getSheet("Semester Courses");
            if (semSheet == null) semSheet = wb.getSheetAt(0);
            Map<String, Integer> cCols = headerMap(semSheet.getRow(0));
            for (int r = 1; r <= semSheet.getLastRowNum(); r++) {
                Row row = semSheet.getRow(r);
                if (isRowEmpty(row)) continue;
                String courseName = getStr(row, cCols, "COURSE NAME");
                if (courseName.isBlank()) { invalid++; continue; }
                found++;
                String groupKey = defaultIfBlank(getStr(row, cCols, "GROUP KEY"), "sem-3");
                String courseCode = getStr(row, cCols, "COURSE CODE");
                String slotKey = getStr(row, cCols, "SLOT KEY");
                if (courseCode.isBlank()) review++;

                if (academicRepo.subjectExists(groupKey, courseCode, courseName, slotKey)) {
                    duplicates++;
                    continue;
                }

                Map<String, Object> p = new LinkedHashMap<>();
                p.put("groupKey", groupKey);
                p.put("group", defaultIfBlank(getStr(row, cCols, "GROUP"), groupKey));
                p.put("year", getInt(row, cCols, "YEAR"));
                p.put("semester", getInt(row, cCols, "SEMESTER"));
                p.put("cycle", getStr(row, cCols, "CYCLE"));
                p.put("frontendTab", getStr(row, cCols, "FRONTEND TAB"));
                p.put("sno", getInt(row, cCols, "S.NO"));
                p.put("slotKey", slotKey);
                p.put("courseCode", courseCode);
                p.put("courseName", courseName);
                p.put("note", getStr(row, cCols, "NOTE"));
                p.put("credits", getDouble(row, cCols, "CREDITS"));
                p.put("category", getStr(row, cCols, "CATEGORY"));
                p.put("type", defaultIfBlank(getStr(row, cCols, "TYPE"), "core"));
                p.put("nonCredit", "Y".equalsIgnoreCase(getStr(row, cCols, "NON-CREDIT")));
                p.put("lateralEntryOnly", "Y".equalsIgnoreCase(getStr(row, cCols, "LATERAL ENTRY ONLY")));
                academicRepo.insertSubject(p);
                imported++;
            }
            sheetStats.add(sheetStat(semSheet.getSheetName(), found, imported, duplicates, invalid, review));

            // Elective Options
            Sheet optSheet = wb.getSheet("Elective Options");
            if (optSheet != null) {
                Map<String, Integer> oCols = headerMap(optSheet.getRow(0));
                int optFound = 0, optImported = 0, optDup = 0;
                for (int r = 1; r <= optSheet.getLastRowNum(); r++) {
                    Row row = optSheet.getRow(r);
                    if (isRowEmpty(row)) continue;
                    String slotKey = getStr(row, oCols, "SLOT KEY");
                    if (slotKey.isBlank()) continue;
                    optFound++;
                    String optCode = getStr(row, oCols, "OPTION CODE");
                    String optName = getStr(row, oCols, "OPTION NAME");
                    if (academicRepo.electiveOptionExists(slotKey, optCode, optName)) { optDup++; continue; }

                    Map<String, Object> o = new LinkedHashMap<>();
                    o.put("slotKey", slotKey);
                    o.put("groupKey", getStr(row, oCols, "GROUP KEY"));
                    o.put("electiveSlot", getStr(row, oCols, "ELECTIVE SLOT"));
                    o.put("selectionRule", getStr(row, oCols, "SELECTION RULE"));
                    o.put("optionNo", getInt(row, oCols, "OPTION NO"));
                    o.put("spec", getStr(row, oCols, "SPEC"));
                    o.put("specialization", getStr(row, oCols, "SPECIALIZATION"));
                    o.put("optionCode", optCode);
                    o.put("optionName", optName);
                    o.put("remarks", getStr(row, oCols, "REMARKS"));
                    academicRepo.insertElectiveOption(o);
                    optImported++;
                }
                sheetStats.add(sheetStat("Elective Options", optFound, optImported, optDup, 0, 0));
                notes.add("Elective Options: found=" + optFound + ", imported=" + optImported + ", duplicates=" + optDup + ".");
            }
        } catch (Exception e) {
            errors.add(e.getMessage());
        }
        return finishReport(fileName, "xlsx-courses", found, imported, duplicates, invalid, review,
                notes, errors, Map.of("sheets", sheetStats), importedBy);
    }

    public ImportReport importScholarshipsFile(File file, String importedBy) {
        try (InputStream is = new FileInputStream(file)) {
            return importScholarshipsStream(file.getName(), is, importedBy);
        } catch (Exception e) {
            return finishReport(file.getName(), "xlsx-scholarships", 0, 0, 0, 0, 0, List.of(), List.of(e.getMessage()), Map.of(), importedBy);
        }
    }

    public ImportReport importScholarshipsStream(String fileName, InputStream is, String importedBy) {
        int found = 0, imported = 0, duplicates = 0, invalid = 0, review = 0, blankSkipped = 0;
        List<String> notes = new ArrayList<>();
        List<String> errors = new ArrayList<>();
        List<Map<String, Object>> sheetStats = new ArrayList<>();

        try (Workbook wb = new XSSFWorkbook(is)) {
            Sheet sheet = wb.getSheet("Filled Scholarship Data");
            if (sheet == null) {
                sheet = findSheetWithHeaderTokens(wb, "scholarship name", "provider");
            }
            if (sheet == null) {
                sheet = wb.getSheetAt(0);
            }
            String sheetName = sheet.getSheetName();
            int headerRowIdx = findHeaderRowWithTokens(sheet, 10, "scholarship name", "provider");
            if (headerRowIdx < 0) headerRowIdx = findHeaderRow(sheet, "scholarship name", 10);
            if (headerRowIdx < 0) headerRowIdx = 0;

            Map<String, Integer> cols = headerMap(sheet.getRow(headerRowIdx));
            if (!cols.containsKey("scholarship name")) {
                String msg = "Required column 'Scholarship Name' not found in sheet '" + sheetName
                        + "' at header row " + (headerRowIdx + 1) + ". Headers detected: " + cols.keySet();
                log.error("Scholarship import [{}]: {}", fileName, msg);
                errors.add(msg);
                return finishReport(fileName, "xlsx-scholarships", 0, 0, 0, 0, 0,
                        notes, errors, Map.of("sheets", sheetStats, "headerRow", headerRowIdx + 1), importedBy);
            }

            log.info("Scholarship import [{}]: reading sheet='{}', headerRow={}, lastRowNum={}",
                    fileName, sheetName, headerRowIdx + 1, sheet.getLastRowNum() + 1);

            for (int r = headerRowIdx + 1; r <= sheet.getLastRowNum(); r++) {
                Row row = sheet.getRow(r);
                if (isRowEmpty(row)) {
                    blankSkipped++;
                    continue;
                }
                int excelRow = r + 1;
                String name = getStr(row, cols, "Scholarship Name");
                if (name.isBlank()) {
                    invalid++;
                    log.warn("Scholarship import [{}]: skipping invalid row {} (blank 'Scholarship Name')", fileName, excelRow);
                    continue;
                }
                found++;

                try {
                    if (scholarshipRepo.existsByName(name)) {
                        duplicates++;
                        log.debug("Scholarship import [{}]: row {} duplicate skipped: '{}'", fileName, excelRow, name);
                        continue;
                    }

                    String catRaw = defaultIfBlank(getStr(row, cols, "Category (Government/Private)"), "Government");
                    String lastDateText = getStr(row, cols, "Last Date to Apply");
                    DeadlineInfo dl = parseScholarshipDeadline(lastDateText);
                    if (dl.parsed == null) review++;

                    Map<String, Object> p = new LinkedHashMap<>();
                    p.put("sno", getInt(row, cols, "S. No."));
                    p.put("name", name);
                    p.put("category", catRaw);
                    p.put("type", catRaw.toLowerCase(Locale.ROOT).contains("private") ? "private" : "government");
                    p.put("provider", getStr(row, cols, "Provider / Department"));
                    p.put("scholarshipType", getStr(row, cols, "Scholarship Type"));
                    p.put("admissionType", getStr(row, cols, "Admission Type (KCET/DCET/Both)"));
                    p.put("eligibleCategory", getStr(row, cols, "Eligible Student Category"));
                    p.put("genderCriteria", getStr(row, cols, "Gender Criteria"));
                    p.put("incomeLimit", getStr(row, cols, "Family Income Limit"));
                    p.put("eligibility", getStr(row, cols, "Other Eligibility Criteria"));
                    p.put("amount", getStr(row, cols, "Scholarship Amount / Benefits"));
                    p.put("startDate", getStr(row, cols, "Application Start Date"));
                    p.put("lastDate", lastDateText);
                    p.put("parsedDeadline", dl.parsed != null ? dl.parsed.toString() : null);
                    p.put("status", dl.status);
                    p.put("documents", splitDocs(getStr(row, cols, "Required Documents")));
                    p.put("applicationLink", getUrlStr(row, cols, "Official Application Link"));
                    p.put("notificationLink", getUrlStr(row, cols, "Official Notification Link"));
                    p.put("renewalAvailable", getStr(row, cols, "Renewal Available?"));
                    p.put("priorityTier", getStr(row, cols, "Priority Tier"));
                    p.put("scope", getStr(row, cols, "Scope"));
                    p.put("verificationStatus", getStr(row, cols, "Verification Status"));
                    p.put("verifiedBy", getStr(row, cols, "Verified By"));
                    p.put("dateLastVerified", getStr(row, cols, "Date Last Verified"));

                    scholarshipRepo.insert(p);
                    imported++;
                } catch (Exception rowEx) {
                    String cause = rootCauseMessage(rowEx);
                    String err = "Row " + excelRow + " ('" + name + "'): " + cause;
                    errors.add(err);
                    log.error("Scholarship import [{}] failed on {}", fileName, err);
                }
            }
            sheetStats.add(sheetStat(sheetName, found, imported, duplicates, invalid, review));
            notes.add("Sheet '" + sheetName + "' (header row " + (headerRowIdx + 1) + "): blankRowsSkipped="
                    + blankSkipped + ". Eligibility normalized into scholarship_eligibility; documents split into scholarship_documents.");
            log.info("Scholarship import [{}] sheet='{}' complete: found={}, imported={}, duplicates={}, invalid={}, review={}, blankSkipped={}, errors={}",
                    fileName, sheetName, found, imported, duplicates, invalid, review, blankSkipped, errors.size());
        } catch (Exception e) {
            String cause = rootCauseMessage(e);
            errors.add("Workbook read error: " + cause);
            log.error("Scholarship import [{}] aborted: {}", fileName, cause, e);
        }
        return finishReport(fileName, "xlsx-scholarships", found, imported, duplicates, invalid, review,
                notes, errors, Map.of("sheets", sheetStats, "blankRowsSkipped", blankSkipped), importedBy);
    }

    @SuppressWarnings("unchecked")
    public ImportReport importFacultyJson(File facultyFile, File emailsFile, String importedBy) {
        int found = 0, imported = 0, duplicates = 0, invalid = 0, review = 0;
        List<String> notes = new ArrayList<>();
        List<String> errors = new ArrayList<>();

        try {
            Map<String, String> emailMap = new HashMap<>();
            if (emailsFile != null && emailsFile.exists()) {
                emailMap = mapper.readValue(emailsFile, new TypeReference<>() {});
            }
            List<Map<String, Object>> list = mapper.readValue(facultyFile, new TypeReference<>() {});
            for (Map<String, Object> raw : list) {
                found++;
                Integer extId = raw.get("_id") instanceof Number n ? n.intValue() : null;
                String name = firstNonBlank(
                        String.valueOf(raw.getOrDefault("name", "")),
                        String.valueOf(raw.getOrDefault("name_in_timetable", "")),
                        String.valueOf(raw.getOrDefault("name_in_directory", ""))
                );
                if (name.isBlank() || "null".equalsIgnoreCase(name)) {
                    invalid++;
                    continue;
                }
                if (facultyRepo.existsByExternalIdOrName(extId, name)) {
                    duplicates++;
                    continue;
                }

                String email = firstNonBlank(
                        strOrEmpty(raw.get("email")),
                        extId != null ? emailMap.getOrDefault(String.valueOf(extId), "") : ""
                );
                String cabin = strOrEmpty(raw.get("cabin"));
                if (email.isBlank() || cabin.isBlank()) review++;

                Map<String, Object> p = new LinkedHashMap<>(raw);
                p.put("externalId", extId);
                p.put("name", name);
                p.put("email", email);
                p.put("department", firstNonBlank(strOrEmpty(raw.get("department")), null));
                long facultyId = facultyRepo.insertFaculty(p);

                Object sched = raw.get("schedule");
                if (facultyId > 0 && sched instanceof List<?> slots) {
                    for (Object sObj : slots) {
                        if (sObj instanceof Map<?, ?> sMap) {
                            facultyRepo.insertTimetableSlot(facultyId, (Map<String, Object>) sMap);
                        }
                    }
                }
                imported++;
            }
            notes.add("Faculty cabins normalized into faculty_cabins; schedules stored in timetables.");
        } catch (Exception e) {
            errors.add(e.getMessage());
        }
        return finishReport(facultyFile.getName(), "json-faculty", found, imported, duplicates, invalid, review,
                notes, errors, Map.of(), importedBy);
    }

    public ImportReport importOrInspectPdfFile(File pdfFile, String importedBy) {
        return importOrInspectPdfFile(pdfFile, pdfFile.getName(), importedBy);
    }

    /**
     * Uses Apache PDFBox 3.0.3 to inspect a PDF. If it contains structured faculty timetable pages
     * (like 'cse department all the faculty timetable.pdf'), extracts faculty metadata, fills ONLY
     * missing fields on existing records, inserts genuinely new faculty, and flags blank-header
     * template pages for manual review. Scanned/image-only PDFs are flagged for OCR review.
     */
    public ImportReport importOrInspectPdfFile(File pdfFile, String displayName, String importedBy) {
        List<String> notes = new ArrayList<>();
        List<String> errors = new ArrayList<>();
        int pages = 0, found = 0, imported = 0, duplicates = 0, review = 0, enriched = 0;

        try (PDDocument doc = Loader.loadPDF(pdfFile)) {
            pages = doc.getNumberOfPages();
            PDFTextStripper stripper = new PDFTextStripper();
            stripper.setSortByPosition(true);
            String fullText = stripper.getText(doc);

            if (fullText.trim().length() < 40) {
                review = pages;
                notes.add("PDF appears scanned/image-based (" + pages + " pages). OCR is required for reliable extraction; marked for review.");
                return finishReport(displayName, "pdf-scanned", pages, 0, 0, 0, review, notes, errors, Map.of(), importedBy);
            }

            boolean isFacultyTimetablePdf = fullText.toLowerCase(Locale.ROOT).contains("faculty")
                    && fullText.contains("8.00-8.55");
            if (!isFacultyTimetablePdf) {
                notes.add("PDF text extracted (" + fullText.trim().length() + " chars across " + pages + " pages). No structured faculty timetable layout detected; marked for review.");
                return finishReport(displayName, "pdf-inspect", pages, 0, 0, 0, pages, notes, errors, Map.of(), importedBy);
            }

            List<Integer> blankHeaderPages = new ArrayList<>();
            for (int p = 1; p <= pages; p++) {
                stripper.setStartPage(p);
                stripper.setEndPage(p);
                // Collapse wrapped labels like "Name of the\nFaculty Prof. S Anusha [ANU]"
                String pageText = stripper.getText(doc)
                        .replaceAll("Name\\s+of\\s+the\\s*\\r?\\n\\s*Faculty", "Name of the Faculty");

                String rawName = "";
                String desig = "";
                String dept = "";
                String shortCode = "";

                for (String line : pageText.split("\\r?\\n")) {
                    String t = line.trim();
                    if (rawName.isEmpty()) {
                        Matcher mn = PDF_NAME_PATTERN.matcher(t);
                        if (mn.find()) {
                            rawName = mn.group(1).trim();
                            Matcher ms = PDF_SHORT_CODE_PATTERN.matcher(rawName);
                            if (ms.find()) {
                                String cand = ms.group(1).trim().toUpperCase(Locale.ROOT);
                                if (!NON_PERSONAL_CODES.contains(cand)) shortCode = cand;
                            }
                            continue;
                        }
                    }
                    if (desig.isEmpty()) {
                        Matcher md = PDF_DESIG_PATTERN.matcher(t);
                        if (md.find()) { desig = md.group(1).trim(); continue; }
                    }
                    if (dept.isEmpty()) {
                        Matcher mdp = PDF_DEPT_PATTERN.matcher(t);
                        if (mdp.find()) { dept = mdp.group(1).trim(); continue; }
                    }
                }

                if (rawName.isBlank()) {
                    blankHeaderPages.add(p);
                    review++;
                    continue;
                }

                // Skip placeholder/unassigned rows like "Prof. NF [NF] CLUSTER B"
                String cleanName = cleanFacultyNameFromPdf(rawName);
                if (cleanName.toLowerCase(Locale.ROOT).startsWith("nf ") || cleanName.equalsIgnoreCase("nf")) {
                    review++;
                    notes.add("Skipped placeholder/unassigned faculty row on PDF page " + p + ": " + rawName);
                    continue;
                }

                found++;
                Long existingId = facultyRepo.findFacultyIdForMerge(shortCode, cleanName);
                if (existingId != null) {
                    duplicates++;
                    boolean changed = facultyRepo.enrichMissingFields(
                            existingId, shortCode, desig, dept, null, null, null, null, null);
                    if (changed) enriched++;
                    continue;
                }

                Map<String, Object> np = new LinkedHashMap<>();
                np.put("name", cleanName);
                np.put("name_in_timetable", rawName);
                np.put("short_code", shortCode);
                np.put("designation", desig);
                np.put("department", dept);
                np.put("in_timetable", true);
                np.put("in_directory", false);
                np.put("match_type", "Faculty timetable PDF (page " + p + ")");
                np.put("directory_remarks", "Imported from " + displayName + " (page " + p + "). Cabin/email/mobile not provided in source PDF.");
                facultyRepo.insertFaculty(np);
                imported++;
            }

            notes.add("Parsed " + pages + " pages with Apache PDFBox 3.0.3: matched " + duplicates
                    + " existing faculty, enriched " + enriched + " missing field(s), imported " + imported + " new faculty.");
            if (!blankHeaderPages.isEmpty()) {
                notes.add("Blank/missing faculty-name template pages flagged for manual review: " + blankHeaderPages);
            }
            return finishReport(displayName, "pdf-faculty-timetable", found, imported, duplicates, 0, review,
                    notes, errors, Map.of("pages", pages, "enrichedExisting", enriched, "blankHeaderPages", blankHeaderPages), importedBy);
        } catch (Exception e) {
            errors.add("PDF read failed: " + e.getMessage());
            return finishReport(displayName, "pdf-error", pages, 0, 0, 0, review, notes, errors, Map.of(), importedBy);
        }
    }

    public ImportReport inspectPdfFile(File pdfFile, String importedBy) {
        return importOrInspectPdfFile(pdfFile, importedBy);
    }

    private ImportReport finishReport(String fileName, String fileType, int found, int imported,
                                      int duplicates, int invalid, int review,
                                      List<String> notes, List<String> errors,
                                      Map<String, Object> extra, String importedBy) {
        if (errors != null && !errors.isEmpty()) {
            log.warn("Import report [{}] ({}) finished with {} error(s): found={}, imported={}, duplicates={}, invalid={}, review={}",
                    fileName, fileType, errors.size(), found, imported, duplicates, invalid, review);
        }
        try {
            importLogRepo.log(fileName, fileType, found, imported, duplicates, invalid, review,
                    String.join(" | ", errors), importedBy);
        } catch (Exception e) {
            log.warn("Could not write import_logs row for {}: {}", fileName, e.getMessage());
        }
        return new ImportReport(fileName, fileType, found, imported, duplicates, invalid, review,
                notes, errors, extra == null ? Map.of() : extra);
    }

    private void collectFilesRecursively(File dir, List<File> out) {
        File[] children = dir.listFiles();
        if (children == null) return;
        for (File c : children) {
            if (c.isDirectory()) collectFilesRecursively(c, out);
            else if (c.isFile()) out.add(c);
        }
    }

    private boolean filesHaveSameSha256(File a, File b) {
        try {
            return sha256(a).equals(sha256(b));
        } catch (Exception e) {
            return false;
        }
    }

    private String sha256(File f) throws Exception {
        MessageDigest md = MessageDigest.getInstance("SHA-256");
        try (InputStream is = Files.newInputStream(f.toPath())) {
            byte[] buf = new byte[8192];
            int n;
            while ((n = is.read(buf)) > 0) md.update(buf, 0, n);
        }
        return HexFormat.of().formatHex(md.digest());
    }

    private boolean hasHeaderMatching(Workbook wb, String token1, String token2) {
        for (int si = 0; si < wb.getNumberOfSheets(); si++) {
            Sheet s = wb.getSheetAt(si);
            int max = Math.min(s.getLastRowNum(), 10);
            for (int r = 0; r <= max; r++) {
                Row row = s.getRow(r);
                if (row == null) continue;
                StringBuilder sb = new StringBuilder();
                for (int c = 0; c < row.getLastCellNum(); c++) {
                    sb.append(formatter.formatCellValue(row.getCell(c))).append(" | ");
                }
                String line = sb.toString().toLowerCase(Locale.ROOT);
                if (line.contains(token1) && line.contains(token2)) return true;
            }
        }
        return false;
    }

    private int findHeaderRow(Sheet sheet, String mustContain, int maxScanRow) {
        int limit = Math.min(sheet.getLastRowNum(), maxScanRow);
        String needle = mustContain.toLowerCase(Locale.ROOT);
        for (int r = 0; r <= limit; r++) {
            Row row = sheet.getRow(r);
            if (row == null) continue;
            for (int c = 0; c < row.getLastCellNum(); c++) {
                String v = formatter.formatCellValue(row.getCell(c)).trim().toLowerCase(Locale.ROOT);
                if (v.contains(needle)) return r;
            }
        }
        return -1;
    }

    private int findHeaderRowWithTokens(Sheet sheet, int maxScanRow, String token1, String token2) {
        int limit = Math.min(sheet.getLastRowNum(), maxScanRow);
        String t1 = token1.toLowerCase(Locale.ROOT);
        String t2 = token2.toLowerCase(Locale.ROOT);
        for (int r = 0; r <= limit; r++) {
            Row row = sheet.getRow(r);
            if (row == null) continue;
            StringBuilder sb = new StringBuilder();
            for (int c = 0; c < row.getLastCellNum(); c++) {
                sb.append(formatter.formatCellValue(row.getCell(c)).trim().toLowerCase(Locale.ROOT)).append(" | ");
            }
            String line = sb.toString();
            if (line.contains(t1) && line.contains(t2)) return r;
        }
        return -1;
    }

    private Map<String, Object> sheetStat(String sheetName, int found, int imported, int dup, int invalid, int review) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("sheetName", sheetName);
        m.put("found", found);
        m.put("imported", imported);
        m.put("duplicates", dup);
        m.put("invalid", invalid);
        m.put("review", review);
        return m;
    }

    private Sheet findSheetWithHeaderTokens(Workbook wb, String token1, String token2) {
        String t1 = token1.toLowerCase(Locale.ROOT);
        String t2 = token2.toLowerCase(Locale.ROOT);
        for (int si = 0; si < wb.getNumberOfSheets(); si++) {
            Sheet s = wb.getSheetAt(si);
            if (findHeaderRowWithTokens(s, 10, t1, t2) >= 0) return s;
        }
        return null;
    }

    private Map<String, Integer> headerMap(Row header) {
        Map<String, Integer> map = new HashMap<>();
        if (header == null) return map;
        for (int i = 0; i < header.getLastCellNum(); i++) {
            String h = normalizeWhitespace(formatter.formatCellValue(header.getCell(i)));
            if (!h.isEmpty()) map.put(h.toLowerCase(Locale.ROOT), i);
        }
        return map;
    }

    private boolean isRowEmpty(Row row) {
        if (row == null) return true;
        short last = row.getLastCellNum();
        if (last <= 0) return true;
        for (int i = 0; i < last; i++) {
            Cell c = row.getCell(i);
            if (c == null) continue;
            if (!normalizeWhitespace(formatter.formatCellValue(c)).isEmpty()) return false;
        }
        return true;
    }

    private String getCellStr(Row row, int col) {
        if (row == null) return "";
        Cell c = row.getCell(col);
        return c == null ? "" : normalizeWhitespace(formatter.formatCellValue(c));
    }

    private String getStr(Row row, Map<String, Integer> cols, String colName) {
        Integer idx = cols.get(normalizeWhitespace(colName).toLowerCase(Locale.ROOT));
        if (idx == null || row == null) return "";
        Cell c = row.getCell(idx);
        return c == null ? "" : formatter.formatCellValue(c).replace('\u00A0', ' ').trim();
    }

    private String getUrlStr(Row row, Map<String, Integer> cols, String colName) {
        Integer idx = cols.get(normalizeWhitespace(colName).toLowerCase(Locale.ROOT));
        if (idx == null || row == null) return "";
        Cell c = row.getCell(idx);
        if (c == null) return "";
        String val = formatter.formatCellValue(c).replace('\u00A0', ' ').trim();
        if ((val.isEmpty() || !val.toLowerCase(Locale.ROOT).startsWith("http")) && c.getHyperlink() != null) {
            String addr = c.getHyperlink().getAddress();
            if (addr != null && !addr.isBlank()) return addr.trim();
        }
        return val;
    }

    private String normalizeWhitespace(String s) {
        if (s == null) return "";
        return s.replace('\u00A0', ' ').replaceAll("\\s+", " ").trim();
    }

    private String rootCauseMessage(Throwable t) {
        Throwable cur = t;
        while (cur.getCause() != null && cur.getCause() != cur) {
            cur = cur.getCause();
        }
        return cur.getMessage() != null && !cur.getMessage().isBlank()
                ? cur.getMessage()
                : t.getClass().getSimpleName();
    }

    private Integer getInt(Row row, Map<String, Integer> cols, String colName) {
        String s = getStr(row, cols, colName);
        if (s.isBlank()) return null;
        try { return (int) Math.round(Double.parseDouble(s.replaceAll("[^0-9.-]", ""))); }
        catch (Exception e) { return null; }
    }

    private double getDouble(Row row, Map<String, Integer> cols, String colName) {
        String s = getStr(row, cols, colName);
        if (s.isBlank()) return 0;
        try { return Double.parseDouble(s.replaceAll("[^0-9.-]", "")); }
        catch (Exception e) { return 0; }
    }

    private LocalDate getDate(Row row, Map<String, Integer> cols, String colName) {
        Integer idx = cols.get(colName.toLowerCase(Locale.ROOT));
        if (idx == null || row == null) return null;
        Cell c = row.getCell(idx);
        if (c == null) return null;
        try {
            if (c.getCellType() == CellType.NUMERIC) {
                double val = c.getNumericCellValue();
                if (DateUtil.isCellDateFormatted(c)) {
                    return c.getLocalDateTimeCellValue().toLocalDate();
                }
                if (val > 20000 && val < 80000) {
                    return LocalDate.of(1899, 12, 30).plusDays(Math.round(val));
                }
            }
            String s = formatter.formatCellValue(c).trim();
            if (s.isBlank()) return null;
            if (s.matches("^\\d{4}-\\d{2}-\\d{2}.*")) return LocalDate.parse(s.substring(0, 10));
            LocalDate[] dot = parseDotDateRange(s);
            if (dot[0] != null) return dot[0];
            return parseFlexibleDate(s);
        } catch (Exception e) {
            return null;
        }
    }

    private LocalDate[] parseDotDateRange(String text) {
        if (text == null || text.isBlank()) return new LocalDate[]{null, null};
        List<LocalDate> dates = new ArrayList<>();
        Matcher m = DOT_DATE_PATTERN.matcher(text);
        while (m.find() && dates.size() < 2) {
            try {
                int d = Integer.parseInt(m.group(1));
                int mo = Integer.parseInt(m.group(2));
                int y = Integer.parseInt(m.group(3));
                dates.add(LocalDate.of(y, mo, d));
            } catch (Exception ignored) {}
        }
        return new LocalDate[]{
                dates.size() >= 1 ? dates.get(0) : null,
                dates.size() >= 2 ? dates.get(1) : null
        };
    }

    private Integer parseFloorNumber(String floorStr) {
        if (floorStr == null || floorStr.isBlank()) return null;
        String low = floorStr.toLowerCase(Locale.ROOT);
        if (low.contains("ground")) return 0;
        Matcher m = FLOOR_NUM_PATTERN.matcher(floorStr);
        if (m.find()) {
            try { return Integer.parseInt(m.group(1)); } catch (Exception ignored) {}
        }
        return null;
    }

    private String cleanFacultyNameFromPdf(String raw) {
        return raw.replaceAll("\\[.*?\\]", " ")
                .replaceAll("\\(.*?\\)", " ")
                .replaceFirst("^(Dr\\.|Prof\\.|Mr\\.|Ms\\.|Mrs\\.)\\s+", "")
                .replaceFirst("\\s+(MCA|CSE|ISE|ECE|EEE|CV|CSDS|AIML|AIDS)$", "")
                .replaceAll("\\s+", " ")
                .trim();
    }

    private String toTitleCaseIfAllCaps(String s) {
        if (s == null || s.isBlank()) return s;
        if (!s.equals(s.toUpperCase(Locale.ROOT))) return s.trim();
        String[] parts = s.trim().toLowerCase(Locale.ROOT).split("\\s+");
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < parts.length; i++) {
            String w = parts[i];
            if (w.isEmpty()) continue;
            if (i > 0) sb.append(' ');
            if (w.equals("dr.")) sb.append("Dr.");
            else if (w.equals("b.r.")) sb.append("B.R.");
            else if (w.equals("of")) sb.append("of");
            else sb.append(Character.toUpperCase(w.charAt(0))).append(w.substring(1));
        }
        return sb.toString();
    }

    private record DeadlineInfo(LocalDate parsed, String status) {}

    private DeadlineInfo parseScholarshipDeadline(String raw) {
        if (raw == null || raw.isBlank()) return new DeadlineInfo(null, "check-portal");
        String low = raw.toLowerCase(Locale.ROOT);
        LocalDate parsed = parseFlexibleDate(raw);
        if (low.contains(";") && low.contains("closed")) {
            LocalDate bestOpen = null;
            for (String segment : raw.split(";")) {
                String segLow = segment.toLowerCase(Locale.ROOT);
                if (segLow.contains("closed") && !segLow.contains("extended")) continue;
                LocalDate segDate = parseFlexibleDate(segment);
                if (segDate != null && (bestOpen == null || segDate.isAfter(bestOpen))) {
                    bestOpen = segDate;
                }
            }
            if (bestOpen != null) {
                long days = ChronoUnit.DAYS.between(LocalDate.now(ZoneOffset.UTC), bestOpen);
                if (days >= 0) {
                    return new DeadlineInfo(bestOpen, days <= 30 ? "closing-soon" : "open");
                }
            }
        }
        if (low.contains("closed") && !low.contains("extended")) {
            return new DeadlineInfo(parsed, "closed");
        }
        if (parsed != null) {
            long days = ChronoUnit.DAYS.between(LocalDate.now(ZoneOffset.UTC), parsed);
            if (days < 0) return new DeadlineInfo(parsed, "closed");
            if (days <= 30) return new DeadlineInfo(parsed, "closing-soon");
            return new DeadlineInfo(parsed, "open");
        }
        return new DeadlineInfo(null, "open");
    }

    private LocalDate parseFlexibleDate(String text) {
        Matcher m = DEADLINE_PATTERN.matcher(text);
        if (!m.find()) return null;
        try {
            String mon = m.group(2);
            if (mon.length() > 3) mon = mon.substring(0, 3);
            return LocalDate.parse(m.group(1) + " " + mon + " " + m.group(3), DATE_FLEX);
        } catch (Exception e) {
            return null;
        }
    }

    private List<String> splitDocs(String raw) {
        if (raw == null || raw.isBlank()) return List.of();
        return Arrays.stream(raw.split(",|;|\\band\\b"))
                .map(s -> s.trim().replaceAll("\\.$", ""))
                .filter(s -> s.length() > 1)
                .limit(12)
                .toList();
    }

    private String mapCalendarType(String rawType, String title) {
        if ("Public Holiday".equalsIgnoreCase(rawType)) return "holiday";
        String t = title.toLowerCase(Locale.ROOT);
        if (t.matches(".*(\\bcie\\b|test\\s*[i123]).*")) return "cie";
        if (t.matches(".*(\\bsee\\b|semester end).*")) return "see";
        return "event";
    }

    private String mapClubIcon(String category, String name) {
        String s = (category + " " + name).toLowerCase(Locale.ROOT);
        if (s.matches(".*(code|coding|software|computer|ieee|ai|intelligence|cyber|data).*")) return "code";
        if (s.matches(".*(robot|auto|aero|space|astronomy|mech|electro|sensor|circuit|civil).*")) return "cog";
        if (s.matches(".*(music|dance|cultural|theatre|fashion|kannada).*")) return "music";
        if (s.matches(".*(photo|camera|multimedia|film).*")) return "camera";
        if (s.matches(".*(literary|debate|quiz|mun|model united|writing).*")) return "feather";
        if (s.matches(".*(entrepreneur|business|management|startup|ecell|e-cell|alumni).*")) return "rocket";
        if (s.matches(".*(sport|adventure|outdoor|gaming).*")) return "award";
        return "users";
    }

    private String defaultIfBlank(String s, String def) {
        return (s == null || s.isBlank()) ? def : s.trim();
    }
    private String strOrEmpty(Object o) {
        return o == null ? "" : String.valueOf(o).trim();
    }
    private String firstNonBlank(String... vals) {
        for (String v : vals) {
            if (v != null && !v.isBlank() && !"null".equalsIgnoreCase(v)) return v.trim();
        }
        return "";
    }
    private LocalDate firstNonNull(LocalDate a, LocalDate b) {
        return a != null ? a : b;
    }
}
