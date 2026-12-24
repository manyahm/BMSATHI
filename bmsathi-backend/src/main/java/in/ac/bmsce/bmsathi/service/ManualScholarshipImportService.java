package in.ac.bmsce.bmsathi.service;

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
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.sql.Types;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeFormatterBuilder;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Dedicated, independent, transaction-safe scholarship importer using Apache POI
 * and Spring JdbcTemplate. Completely decoupled from DataImportService and
 * StartupDataInitializer so it can be executed explicitly as a one-time import.
 */
@Service
public class ManualScholarshipImportService {

    private static final Logger log = LoggerFactory.getLogger(ManualScholarshipImportService.class);

    public static final String TARGET_SHEET = "Filled Scholarship Data";

    private static final Pattern DEADLINE_PATTERN = Pattern.compile("(\\d{1,2})[-/\\s]([A-Za-z]{3,9})[-/\\s](\\d{4})");
    private static final Pattern DOT_DATE_PATTERN = Pattern.compile("(\\d{1,2})\\.(\\d{1,2})\\.(\\d{4})");
    private static final DateTimeFormatter DATE_FLEX = new DateTimeFormatterBuilder()
            .parseCaseInsensitive()
            .appendPattern("d MMM yyyy")
            .toFormatter(Locale.ENGLISH);

    private static final List<String> EXPECTED_HEADERS = List.of(
            "S. No.",
            "Scholarship Name",
            "Category (Government/Private)",
            "Provider / Department",
            "Scholarship Type",
            "Admission Type (KCET/DCET/Both)",
            "Eligible Student Category",
            "Gender Criteria",
            "Family Income Limit",
            "Other Eligibility Criteria",
            "Scholarship Amount / Benefits",
            "Application Start Date",
            "Last Date to Apply",
            "Required Documents",
            "Official Application Link",
            "Official Notification Link",
            "Renewal Available?",
            "Priority Tier",
            "Scope",
            "Verification Status",
            "Verified By",
            "Date Last Verified"
    );

    private final JdbcTemplate jdbc;
    private final TransactionTemplate txTemplate;
    private final DataFormatter formatter = new DataFormatter();

    public ManualScholarshipImportService(JdbcTemplate jdbc, PlatformTransactionManager transactionManager) {
        this.jdbc = jdbc;
        this.txTemplate = new TransactionTemplate(transactionManager);
    }

    public record RowError(int excelRow, String scholarshipName, String error) {}

    public record ManualImportResult(
            String workbookPath,
            String sheetName,
            int totalRowsFound,
            int successfullyInserted,
            int duplicatesSkipped,
            int invalidRecords,
            int failedRecords,
            int blankRowsSkipped,
            int eligibilityInserted,
            int documentsInserted,
            int finalScholarshipsCount,
            int finalEligibilityCount,
            int finalDocumentsCount,
            List<RowError> errors
    ) {}

    private record DeadlineInfo(LocalDate parsed, String status) {}

    private record ScholarshipRow(
            Integer sno,
            String name,
            String category,
            String kind,
            String provider,
            String scholarshipType,
            String admissionType,
            String eligibleCategory,
            String genderCriteria,
            String incomeLimit,
            String otherCriteria,
            String amount,
            String startDateText,
            String lastDateText,
            LocalDate parsedDeadline,
            String status,
            List<String> documents,
            String applicationLink,
            String notificationLink,
            String renewalAvailable,
            String priorityTier,
            String scope,
            String verificationStatus,
            String verifiedBy,
            String dateLastVerified
    ) {}

    public ManualImportResult importFromFile(File excelFile, String importedBy) {
        if (excelFile == null || !excelFile.exists() || !excelFile.isFile()) {
            String path = excelFile == null ? "null" : excelFile.getAbsolutePath();
            String msg = "Scholarship workbook not found: " + path;
            log.error(msg);
            throw new IllegalArgumentException(msg);
        }
        try (InputStream is = new FileInputStream(excelFile)) {
            return importFromStream(excelFile.getAbsolutePath(), is, importedBy);
        } catch (IllegalArgumentException e) {
            throw e;
        } catch (Exception e) {
            String msg = "Failed to open workbook '" + excelFile.getAbsolutePath() + "': " + rootCause(e);
            log.error(msg, e);
            throw new IllegalStateException(msg, e);
        }
    }

    public ManualImportResult importFromStream(String sourceLabel, InputStream is, String importedBy) {
        int totalFound = 0;
        int inserted = 0;
        int duplicates = 0;
        int invalid = 0;
        int failed = 0;
        int blankSkipped = 0;
        int eligInserted = 0;
        int docsInserted = 0;
        String sheetName = TARGET_SHEET;
        List<RowError> errors = new ArrayList<>();

        Set<String> seenNormalizedNames = loadExistingNormalizedNames();
        log.info("Manual scholarship import started: source='{}', existingScholarships={}",
                sourceLabel, seenNormalizedNames.size());

        try (Workbook wb = new XSSFWorkbook(is)) {
            Sheet sheet = wb.getSheet(TARGET_SHEET);
            if (sheet == null) {
                String available = getSheetNames(wb);
                String msg = "Required sheet '" + TARGET_SHEET + "' not found. Available sheets: " + available;
                log.error(msg);
                errors.add(new RowError(0, "", msg));
                writeImportLog(sourceLabel, 0, 0, 0, 0, 1, msg, importedBy);
                return buildResult(sourceLabel, sheetName, 0, 0, 0, 0, 1, 0, 0, 0, errors);
            }
            sheetName = sheet.getSheetName();

            int headerRowIdx = findHeaderRow(sheet, 10, "scholarship name", "provider");
            if (headerRowIdx < 0) {
                String msg = "Could not locate header row containing 'Scholarship Name' and 'Provider' in sheet '" + sheetName + "'";
                log.error(msg);
                errors.add(new RowError(0, "", msg));
                writeImportLog(sourceLabel, 0, 0, 0, 0, 1, msg, importedBy);
                return buildResult(sourceLabel, sheetName, 0, 0, 0, 0, 1, 0, 0, 0, errors);
            }

            Map<String, Integer> cols = buildHeaderMap(sheet.getRow(headerRowIdx));
            List<String> missingHeaders = new ArrayList<>();
            for (String expected : EXPECTED_HEADERS) {
                if (!cols.containsKey(normalizeKey(expected))) {
                    missingHeaders.add(expected);
                }
            }
            if (!cols.containsKey(normalizeKey("Scholarship Name"))) {
                String msg = "Missing mandatory header 'Scholarship Name' at row " + (headerRowIdx + 1);
                log.error(msg);
                errors.add(new RowError(headerRowIdx + 1, "", msg));
                writeImportLog(sourceLabel, 0, 0, 0, 0, 1, msg, importedBy);
                return buildResult(sourceLabel, sheetName, 0, 0, 0, 0, 1, 0, 0, 0, errors);
            }
            if (!missingHeaders.isEmpty()) {
                log.warn("Manual scholarship import: optional headers not found: {}", missingHeaders);
            }

            log.info("Reading sheet='{}', headerRow={}, columnsMapped={}, lastRow={}",
                    sheetName, headerRowIdx + 1, cols.size(), sheet.getLastRowNum() + 1);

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
                    String msg = "Blank 'Scholarship Name' on non-empty row";
                    errors.add(new RowError(excelRow, "", msg));
                    log.warn("Invalid row {}: {}", excelRow, msg);
                    continue;
                }

                totalFound++;
                String normName = normalizeName(name);
                if (seenNormalizedNames.contains(normName)) {
                    duplicates++;
                    log.info("Duplicate skipped at row {}: '{}'", excelRow, name);
                    continue;
                }

                try {
                    ScholarshipRow sr = extractRow(row, cols, name);
                    Integer docsAdded = txTemplate.execute(status -> insertSingleScholarshipTx(sr));
                    if (docsAdded == null || docsAdded < 0) {
                        // Row existed in DB (race/external insert) — skip safely
                        duplicates++;
                        seenNormalizedNames.add(normName);
                        log.info("Duplicate skipped (DB check) at row {}: '{}'", excelRow, name);
                    } else {
                        inserted++;
                        eligInserted++;
                        docsInserted += docsAdded;
                        seenNormalizedNames.add(normName);
                    }
                } catch (Exception ex) {
                    failed++;
                    String cause = rootCause(ex);
                    errors.add(new RowError(excelRow, name, cause));
                    log.error("Failed row {} ('{}'): {}", excelRow, name, cause);
                }
            }
        } catch (Exception e) {
            failed++;
            String cause = "Workbook read error: " + rootCause(e);
            errors.add(new RowError(0, "", cause));
            log.error("Manual scholarship import failed: {}", cause, e);
        }

        String errorSummary = errors.stream()
                .map(err -> "Row " + err.excelRow() + (err.scholarshipName().isBlank() ? "" : " ('" + err.scholarshipName() + "')") + ": " + err.error())
                .reduce((a, b) -> a + " | " + b)
                .orElse("");
        if (errorSummary.length() > 60000) {
            errorSummary = errorSummary.substring(0, 60000);
        }
        writeImportLog(sourceLabel, totalFound, inserted, duplicates, invalid, failed, errorSummary, importedBy);

        ManualImportResult result = buildResult(
                sourceLabel, sheetName, totalFound, inserted, duplicates, invalid, failed,
                blankSkipped, eligInserted, docsInserted, errors
        );

        log.info("Manual scholarship import finished: found={}, inserted={}, duplicates={}, invalid={}, failed={}, blankSkipped={}, eligibilityInserted={}, documentsInserted={}, finalTables=[scholarships={}, scholarship_eligibility={}, scholarship_documents={}]",
                result.totalRowsFound(),
                result.successfullyInserted(),
                result.duplicatesSkipped(),
                result.invalidRecords(),
                result.failedRecords(),
                result.blankRowsSkipped(),
                result.eligibilityInserted(),
                result.documentsInserted(),
                result.finalScholarshipsCount(),
                result.finalEligibilityCount(),
                result.finalDocumentsCount());

        return result;
    }

    /**
     * Inserts one scholarship + eligibility + documents atomically inside the active transaction.
     * Returns number of documents inserted, or -1 if a normalized-name duplicate already exists in MySQL.
     */
    private int insertSingleScholarshipTx(ScholarshipRow sr) {
        if (existsByNormalizedName(sr.name())) {
            return -1;
        }

        KeyHolder kh = new GeneratedKeyHolder();
        jdbc.update(con -> {
            PreparedStatement ps = con.prepareStatement(
                    """
                    INSERT INTO scholarships (
                        sno, name, category, scholarship_kind, provider, scholarship_type,
                        amount, start_date_text, last_date_text, parsed_deadline, status,
                        application_link, notification_link, renewal_available, priority_tier,
                        scope, verification_status, verified_by, date_last_verified
                    ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                    """,
                    Statement.RETURN_GENERATED_KEYS
            );
            if (sr.sno() != null) ps.setInt(1, sr.sno()); else ps.setNull(1, Types.INTEGER);
            ps.setString(2, sr.name());
            ps.setString(3, sr.category());
            ps.setString(4, sr.kind());
            ps.setString(5, blankNull(sr.provider()));
            ps.setString(6, blankNull(sr.scholarshipType()));
            ps.setString(7, blankNull(sr.amount()));
            ps.setString(8, blankNull(sr.startDateText()));
            ps.setString(9, blankNull(sr.lastDateText()));
            if (sr.parsedDeadline() != null) ps.setDate(10, Date.valueOf(sr.parsedDeadline())); else ps.setNull(10, Types.DATE);
            ps.setString(11, sr.status());
            ps.setString(12, blankNull(sr.applicationLink()));
            ps.setString(13, blankNull(sr.notificationLink()));
            ps.setString(14, blankNull(sr.renewalAvailable()));
            ps.setString(15, blankNull(sr.priorityTier()));
            ps.setString(16, blankNull(sr.scope()));
            ps.setString(17, blankNull(sr.verificationStatus()));
            ps.setString(18, blankNull(sr.verifiedBy()));
            ps.setString(19, blankNull(sr.dateLastVerified()));
            return ps;
        }, kh);

        if (kh.getKey() == null) {
            throw new IllegalStateException("MySQL did not return generated id for scholarship: " + sr.name());
        }
        long scholarshipId = kh.getKey().longValue();

        jdbc.update(
                """
                INSERT INTO scholarship_eligibility (
                    scholarship_id, admission_type, eligible_student_category,
                    gender_criteria, income_limit, other_criteria
                ) VALUES (?, ?, ?, ?, ?, ?)
                """,
                scholarshipId,
                blankNull(sr.admissionType()),
                blankNull(sr.eligibleCategory()),
                blankNull(sr.genderCriteria()),
                blankNull(sr.incomeLimit()),
                blankNull(sr.otherCriteria())
        );

        int docCount = 0;
        for (String doc : sr.documents()) {
            String trimmed = doc.trim();
            if (trimmed.isEmpty()) continue;
            if (trimmed.length() > 255) {
                throw new IllegalArgumentException("Document name exceeds VARCHAR(255) (" + trimmed.length() + " chars): " + trimmed);
            }
            jdbc.update(
                    "INSERT INTO scholarship_documents (scholarship_id, document_name) VALUES (?, ?)",
                    scholarshipId, trimmed
            );
            docCount++;
        }
        return docCount;
    }

    private ScholarshipRow extractRow(Row row, Map<String, Integer> cols, String name) {
        String rawCat = getStr(row, cols, "Category (Government/Private)");
        String category = rawCat.isBlank() ? "Government" : rawCat;
        String kind = category.toLowerCase(Locale.ROOT).contains("private") ? "private" : "government";
        String lastDateText = getStr(row, cols, "Last Date to Apply");
        DeadlineInfo dl = parseDeadline(lastDateText);

        return new ScholarshipRow(
                getInt(row, cols, "S. No."),
                name,
                category,
                kind,
                getStr(row, cols, "Provider / Department"),
                getStr(row, cols, "Scholarship Type"),
                getStr(row, cols, "Admission Type (KCET/DCET/Both)"),
                getStr(row, cols, "Eligible Student Category"),
                getStr(row, cols, "Gender Criteria"),
                getStr(row, cols, "Family Income Limit"),
                getStr(row, cols, "Other Eligibility Criteria"),
                getStr(row, cols, "Scholarship Amount / Benefits"),
                getStr(row, cols, "Application Start Date"),
                lastDateText,
                dl.parsed(),
                dl.status(),
                splitDocuments(getStr(row, cols, "Required Documents")),
                getUrlStr(row, cols, "Official Application Link"),
                getUrlStr(row, cols, "Official Notification Link"),
                getStr(row, cols, "Renewal Available?"),
                getStr(row, cols, "Priority Tier"),
                getStr(row, cols, "Scope"),
                getStr(row, cols, "Verification Status"),
                getStr(row, cols, "Verified By"),
                getStr(row, cols, "Date Last Verified")
        );
    }

    private Set<String> loadExistingNormalizedNames() {
        Set<String> names = new HashSet<>();
        List<String> existing = jdbc.queryForList("SELECT name FROM scholarships", String.class);
        for (String n : existing) {
            if (n != null && !n.isBlank()) {
                names.add(normalizeName(n));
            }
        }
        return names;
    }

    private boolean existsByNormalizedName(String name) {
        String normalized = normalizeName(name);
        List<String> candidates = jdbc.queryForList(
                "SELECT name FROM scholarships WHERE LOWER(TRIM(name)) = LOWER(TRIM(?))",
                String.class,
                name.trim()
        );
        for (String c : candidates) {
            if (c != null && normalizeName(c).equals(normalized)) {
                return true;
            }
        }
        return false;
    }

    public Map<String, String> inspectScholarshipColumnTypes() {
        Map<String, String> out = new LinkedHashMap<>();
        jdbc.query(
                """
                SELECT COLUMN_NAME, COLUMN_TYPE
                FROM INFORMATION_SCHEMA.COLUMNS
                WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'scholarships'
                ORDER BY ORDINAL_POSITION
                """,
                rs -> {
                    out.put(rs.getString("COLUMN_NAME"), rs.getString("COLUMN_TYPE"));
                }
        );
        return out;
    }

    private int countTable(String table) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM " + table, Integer.class);
        return n == null ? 0 : n;
    }

    private ManualImportResult buildResult(String sourceLabel, String sheetName, int totalFound,
                                           int inserted, int duplicates, int invalid, int failed,
                                           int blankSkipped, int eligInserted, int docsInserted,
                                           List<RowError> errors) {
        return new ManualImportResult(
                sourceLabel,
                sheetName,
                totalFound,
                inserted,
                duplicates,
                invalid,
                failed,
                blankSkipped,
                eligInserted,
                docsInserted,
                countTable("scholarships"),
                countTable("scholarship_eligibility"),
                countTable("scholarship_documents"),
                List.copyOf(errors)
        );
    }

    private void writeImportLog(String sourceLabel, int found, int inserted, int duplicates,
                                int invalid, int failed, String errorsText, String importedBy) {
        try {
            jdbc.update(
                    """
                    INSERT INTO import_logs (
                        file_name, file_type, records_found, records_imported,
                        duplicates_skipped, invalid_records, needs_review, errors_text, imported_by
                    ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
                    """,
                    new File(sourceLabel).getName(),
                    "manual-xlsx-scholarships",
                    found,
                    inserted,
                    duplicates,
                    invalid,
                    failed,
                    blankNull(errorsText),
                    blankNull(importedBy) == null ? "manual-cli" : importedBy
            );
        } catch (Exception e) {
            log.warn("Could not write audit row to import_logs: {}", rootCause(e));
        }
    }

    private int findHeaderRow(Sheet sheet, int maxScanRows, String token1, String token2) {
        int limit = Math.min(sheet.getLastRowNum(), maxScanRows);
        String t1 = token1.toLowerCase(Locale.ROOT);
        String t2 = token2.toLowerCase(Locale.ROOT);
        for (int r = 0; r <= limit; r++) {
            Row row = sheet.getRow(r);
            if (row == null) continue;
            StringBuilder sb = new StringBuilder();
            short last = row.getLastCellNum();
            for (int c = 0; c < last; c++) {
                sb.append(cleanText(formatter.formatCellValue(row.getCell(c))).toLowerCase(Locale.ROOT)).append(" | ");
            }
            String line = sb.toString();
            if (line.contains(t1) && line.contains(t2)) return r;
        }
        return -1;
    }

    private Map<String, Integer> buildHeaderMap(Row header) {
        Map<String, Integer> map = new HashMap<>();
        if (header == null) return map;
        short last = header.getLastCellNum();
        for (int i = 0; i < last; i++) {
            String h = normalizeKey(formatter.formatCellValue(header.getCell(i)));
            if (!h.isEmpty()) map.put(h, i);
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
            if (!cleanText(formatter.formatCellValue(c)).isEmpty()) return false;
        }
        return true;
    }

    private String getStr(Row row, Map<String, Integer> cols, String colName) {
        Integer idx = cols.get(normalizeKey(colName));
        if (idx == null || row == null) return "";
        Cell c = row.getCell(idx);
        if (c == null) return "";
        if (c.getCellType() == CellType.NUMERIC && DateUtil.isCellDateFormatted(c)) {
            return c.getLocalDateTimeCellValue().toLocalDate().format(DateTimeFormatter.ofPattern("dd-MMM-yyyy", Locale.ENGLISH));
        }
        return cleanText(formatter.formatCellValue(c));
    }

    private String getUrlStr(Row row, Map<String, Integer> cols, String colName) {
        Integer idx = cols.get(normalizeKey(colName));
        if (idx == null || row == null) return "";
        Cell c = row.getCell(idx);
        if (c == null) return "";
        String text = cleanText(formatter.formatCellValue(c));
        if ((text.isEmpty() || !text.toLowerCase(Locale.ROOT).startsWith("http")) && c.getHyperlink() != null) {
            String addr = c.getHyperlink().getAddress();
            if (addr != null && !addr.isBlank()) return addr.trim();
        }
        return text;
    }

    private Integer getInt(Row row, Map<String, Integer> cols, String colName) {
        String s = getStr(row, cols, colName);
        if (s.isBlank()) return null;
        try {
            return (int) Math.round(Double.parseDouble(s.replaceAll("[^0-9.-]", "")));
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private List<String> splitDocuments(String raw) {
        if (raw == null || raw.isBlank()) return List.of();
        Set<String> unique = new LinkedHashSet<>();
        Arrays.stream(raw.split(",|;|\\band\\b"))
                .map(s -> cleanText(s).replaceAll("\\.$", ""))
                .filter(s -> s.length() > 1)
                .forEach(unique::add);
        return new ArrayList<>(unique);
    }

    private DeadlineInfo parseDeadline(String raw) {
        if (raw == null || raw.isBlank()) return new DeadlineInfo(null, "check-portal");
        String low = raw.toLowerCase(Locale.ROOT);
        LocalDate parsed = parseSingleDate(raw);

        if (low.contains(";") && low.contains("closed")) {
            LocalDate latestOpen = null;
            for (String segment : raw.split(";")) {
                String segLow = segment.toLowerCase(Locale.ROOT);
                if (segLow.contains("closed") && !segLow.contains("extended")) continue;
                LocalDate segDate = parseSingleDate(segment);
                if (segDate != null && (latestOpen == null || segDate.isAfter(latestOpen))) {
                    latestOpen = segDate;
                }
            }
            if (latestOpen != null) {
                long days = ChronoUnit.DAYS.between(LocalDate.now(ZoneOffset.UTC), latestOpen);
                if (days >= 0) {
                    return new DeadlineInfo(latestOpen, days <= 30 ? "closing-soon" : "open");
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

    private LocalDate parseSingleDate(String text) {
        if (text == null || text.isBlank()) return null;
        if (text.trim().matches("^\\d{4}-\\d{2}-\\d{2}.*")) {
            try { return LocalDate.parse(text.trim().substring(0, 10)); } catch (Exception ignored) {}
        }
        Matcher m = DEADLINE_PATTERN.matcher(text);
        if (m.find()) {
            try {
                String mon = m.group(2);
                if (mon.length() > 3) mon = mon.substring(0, 3);
                return LocalDate.parse(m.group(1) + " " + mon + " " + m.group(3), DATE_FLEX);
            } catch (Exception ignored) {}
        }
        Matcher dm = DOT_DATE_PATTERN.matcher(text);
        if (dm.find()) {
            try {
                return LocalDate.of(
                        Integer.parseInt(dm.group(3)),
                        Integer.parseInt(dm.group(2)),
                        Integer.parseInt(dm.group(1))
                );
            } catch (Exception ignored) {}
        }
        return null;
    }

    private String getSheetNames(Workbook wb) {
        List<String> names = new ArrayList<>();
        for (int i = 0; i < wb.getNumberOfSheets(); i++) {
            names.add(wb.getSheetName(i));
        }
        return String.join(", ", names);
    }

    static String normalizeName(String s) {
        if (s == null) return "";
        return s.replace('\u00A0', ' ')
                .replaceAll("\\s+", " ")
                .trim()
                .toLowerCase(Locale.ROOT);
    }

    private String normalizeKey(String s) {
        return cleanText(s).toLowerCase(Locale.ROOT);
    }

    private String cleanText(String s) {
        if (s == null) return "";
        return s.replace('\u00A0', ' ').replaceAll("\\s+", " ").trim();
    }

    private String blankNull(String s) {
        if (s == null) return null;
        String t = s.trim();
        return t.isEmpty() ? null : t;
    }

    private String rootCause(Throwable t) {
        Throwable cur = t;
        while (cur.getCause() != null && cur.getCause() != cur) {
            cur = cur.getCause();
        }
        return cur.getMessage() != null && !cur.getMessage().isBlank()
                ? cur.getMessage()
                : t.getClass().getSimpleName();
    }
}
