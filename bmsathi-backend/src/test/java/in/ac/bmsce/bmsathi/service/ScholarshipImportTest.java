package in.ac.bmsce.bmsathi.service;

import in.ac.bmsce.bmsathi.config.AppProperties;
import in.ac.bmsce.bmsathi.dto.ChatDtos.ImportReport;
import in.ac.bmsce.bmsathi.repository.ImportLogRepository;
import in.ac.bmsce.bmsathi.repository.ScholarshipRepository;
import org.junit.jupiter.api.Test;

import java.io.File;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class ScholarshipImportTest {

    /**
     * In-memory ScholarshipRepository double that enforces the EXACT MySQL VARCHAR
     * column limits declared in database/01_schema.sql.
     */
    static class SchemaCheckingScholarshipRepo extends ScholarshipRepository {
        final List<Map<String, Object>> rows = new ArrayList<>();
        boolean failOnOldSchema = false;

        SchemaCheckingScholarshipRepo() {
            super(null);
        }

        @Override
        public int countAll() {
            return rows.size();
        }

        @Override
        public boolean existsByName(String name) {
            if (name == null || name.isBlank()) return false;
            String needle = name.trim().toLowerCase(Locale.ROOT);
            return rows.stream().anyMatch(r ->
                    String.valueOf(r.getOrDefault("name", "")).trim().toLowerCase(Locale.ROOT).equals(needle));
        }

        @Override
        public long insert(Map<String, Object> p) {
            checkLen(p, "name", 255);
            checkLen(p, "category", 80);
            checkLen(p, "provider", 255);
            checkLen(p, "scholarshipType", 150);
            checkLen(p, "admissionType", 150);
            checkLen(p, "eligibleCategory", 500);
            checkLen(p, "genderCriteria", 255);
            checkLen(p, "incomeLimit", 255);
            checkLen(p, "amount", 500);
            checkLen(p, "startDate", failOnOldSchema ? 100 : 255);
            checkLen(p, "lastDate", failOnOldSchema ? 150 : 500);
            checkLen(p, "status", 30);
            checkLen(p, "applicationLink", 600);
            checkLen(p, "notificationLink", 600);
            checkLen(p, "renewalAvailable", 150);
            checkLen(p, "priorityTier", 120);
            checkLen(p, "scope", 120);
            checkLen(p, "verificationStatus", failOnOldSchema ? 120 : 500);
            checkLen(p, "verifiedBy", 150);
            checkLen(p, "dateLastVerified", 80);

            Object docsObj = p.get("documents");
            if (docsObj instanceof List<?> docs) {
                for (Object d : docs) {
                    String s = d == null ? "" : String.valueOf(d).trim();
                    if (s.length() > 255) {
                        throw new RuntimeException("Data truncation: Data too long for column 'document_name' (" + s.length() + " > 255)");
                    }
                }
            }

            rows.add(new LinkedHashMap<>(p));
            return rows.size();
        }

        private void checkLen(Map<String, Object> p, String key, int maxLen) {
            Object v = p.get(key);
            if (v == null) return;
            String s = String.valueOf(v).trim();
            if (s.length() > maxLen) {
                throw new RuntimeException("Data truncation: Data too long for column '" + key + "' (" + s.length() + " > " + maxLen + ")");
            }
        }
    }

    static class RecordingImportLogRepo extends ImportLogRepository {
        final List<String> logs = new ArrayList<>();

        RecordingImportLogRepo() {
            super(null);
        }

        @Override
        public void log(String fileName, String fileType, int found, int imported,
                        int duplicates, int invalid, int needsReview, String errorsText, String importedBy) {
            logs.add(fileName + "|" + found + "|" + imported + "|" + duplicates + "|" + invalid + "|" + errorsText);
        }
    }

    @Test
    void importsAll50ScholarshipsAgainstWidenedSchemaAndSkipsDuplicatesOnPass2() {
        File xlsx = new File("../server/data/Scholarships.xlsx");
        assertTrue(xlsx.exists(), "Expected workbook at " + xlsx.getAbsolutePath());

        SchemaCheckingScholarshipRepo repo = new SchemaCheckingScholarshipRepo();
        RecordingImportLogRepo logRepo = new RecordingImportLogRepo();
        DataImportService service = new DataImportService(
                new AppProperties(), null, null, null, repo, null, null, logRepo);

        // Pass 1: full import against widened schema (matches 01_schema.sql / 04_migration_scholarships_columns.sql)
        ImportReport pass1 = service.importScholarshipsFile(xlsx, "unit-test");
        assertEquals(50, pass1.recordsFound(), "Should find all 50 scholarships");
        assertEquals(50, pass1.recordsImported(), "Should import all 50 scholarships");
        assertEquals(0, pass1.duplicatesSkipped());
        assertEquals(0, pass1.invalidRecords());
        assertTrue(pass1.errors().isEmpty(), "Expected no errors, got: " + pass1.errors());
        assertEquals(50, repo.rows.size());
        assertEquals(49, pass1.extra().get("blankRowsSkipped"));

        // Verify key fields preserved on row 1 (AICTE Pragati) and row 5 (Karnataka SSP)
        Map<String, Object> first = repo.rows.get(0);
        assertEquals("AICTE Pragati Scholarship – Technical Degree", first.get("name"));
        assertEquals("AICTE / Ministry of Education", first.get("provider"));
        assertEquals("₹50,000/year under published AICTE degree guidelines; verify current cycle rules.", first.get("amount"));
        assertTrue(String.valueOf(first.get("verificationStatus")).length() == 146);
        assertFalse(((List<?>) first.get("documents")).isEmpty());
        assertEquals("https://scholarships.gov.in/All-Scholarships", first.get("applicationLink"));

        Map<String, Object> ssp = repo.rows.get(4);
        assertEquals("Karnataka SSP Post-Matric Scholarship", ssp.get("name"));
        assertEquals(237, String.valueOf(ssp.get("lastDate")).length());
        assertEquals("2027-01-31", ssp.get("parsedDeadline"));
        assertNotEquals("closed", ssp.get("status"), "Multi-department SSP has open departments through 31-Jan-2027");

        // Pass 2: duplicate detection must skip all 50 cleanly without re-inserting
        ImportReport pass2 = service.importScholarshipsFile(xlsx, "unit-test-pass2");
        assertEquals(50, pass2.recordsFound());
        assertEquals(0, pass2.recordsImported());
        assertEquals(50, pass2.duplicatesSkipped());
        assertEquals(0, pass2.invalidRecords());
        assertTrue(pass2.errors().isEmpty());
        assertEquals(50, repo.rows.size());
    }

    @Test
    void continuesImportingOtherRowsAndReportsPerRowErrorsOnUnmigratedSchema() {
        File xlsx = new File("../server/data/Scholarships.xlsx");
        assertTrue(xlsx.exists());

        SchemaCheckingScholarshipRepo repo = new SchemaCheckingScholarshipRepo();
        repo.failOnOldSchema = true;
        RecordingImportLogRepo logRepo = new RecordingImportLogRepo();
        DataImportService service = new DataImportService(
                new AppProperties(), null, null, null, repo, null, null, logRepo);

        ImportReport report = service.importScholarshipsFile(xlsx, "unit-test-old-schema");
        assertEquals(50, report.recordsFound(), "Should scan all 50 rows instead of stopping at row 1");
        assertEquals(33, report.recordsImported(), "33 rows fit old column widths");
        assertEquals(17, report.errors().size(), "16 verification_status + 1 last_date_text errors must be reported");
        assertTrue(report.errors().get(0).contains("Row 2"), "First error should identify Excel row 2");
        assertTrue(report.errors().get(0).contains("verificationStatus"));
    }
}
