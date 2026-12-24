package in.ac.bmsce.bmsathi.cli;

import in.ac.bmsce.bmsathi.service.ManualScholarshipImportService;
import in.ac.bmsce.bmsathi.service.ManualScholarshipImportService.ManualImportResult;
import in.ac.bmsce.bmsathi.service.ManualScholarshipImportService.RowError;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;

/**
 * Standalone one-time CLI runner for ManualScholarshipImportService.
 * Never executed during normal Spring Boot startup.
 *
 * Usage:
 *   java -Dloader.main=in.ac.bmsce.bmsathi.cli.ManualScholarshipImportCli ^
 *        -cp target\bmsathi-backend-1.0.0.jar ^
 *        org.springframework.boot.loader.launch.PropertiesLauncher
 *
 * Optional flags:
 *   --file=<path-to-Scholarships.xlsx>
 *   --env=<path-to-.env>
 */
public final class ManualScholarshipImportCli {

    private ManualScholarshipImportCli() {}

    public static void main(String[] args) {
        Map<String, String> cliArgs = parseArgs(args);
        Map<String, String> dotEnv = loadDotEnv(cliArgs.get("env"));

        String dbHost = cfg("DB_HOST", dotEnv, "localhost");
        String dbPort = cfg("DB_PORT", dotEnv, "3306");
        String dbName = cfg("DB_NAME", dotEnv, "bmsathi");
        String dbUser = cfg("DB_USER", dotEnv, "root");
        String dbPass = cfg("DB_PASSWORD", dotEnv, "");
        String dataDir = cfg("BMSATHI_DATA_DIR", dotEnv, "../server/data");

        String explicitFile = cliArgs.get("file");
        File workbookFile = resolveWorkbook(explicitFile, dataDir);

        String jdbcUrl = "jdbc:mysql://" + dbHost + ":" + dbPort + "/" + dbName
                + "?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=Asia/Kolkata&characterEncoding=UTF-8";

        System.out.println("============================================================");
        System.out.println("BMSathi One-Time Manual Scholarship Import (Direct JDBC)");
        System.out.println("============================================================");
        System.out.println("Database : " + dbHost + ":" + dbPort + "/" + dbName + " (user=" + dbUser + ")");
        System.out.println("Workbook : " + workbookFile.getAbsolutePath());

        DriverManagerDataSource ds = new DriverManagerDataSource(jdbcUrl, dbUser, dbPass);
        ds.setDriverClassName("com.mysql.cj.jdbc.Driver");
        JdbcTemplate jdbc = new JdbcTemplate(ds);
        DataSourceTransactionManager txManager = new DataSourceTransactionManager(ds);

        ManualScholarshipImportService service = new ManualScholarshipImportService(jdbc, txManager);

        Map<String, String> colTypes = service.inspectScholarshipColumnTypes();
        System.out.println("Verified MySQL column sizes:");
        System.out.println("  start_date_text     = " + colTypes.getOrDefault("start_date_text", "MISSING"));
        System.out.println("  last_date_text      = " + colTypes.getOrDefault("last_date_text", "MISSING"));
        System.out.println("  verification_status = " + colTypes.getOrDefault("verification_status", "MISSING"));

        ManualImportResult res = service.importFromFile(workbookFile, "manual-scholarship-cli");

        System.out.println("------------------------------------------------------------");
        System.out.println("IMPORT SUMMARY");
        System.out.println("  Sheet                  : " + res.sheetName());
        System.out.println("  Total rows found       : " + res.totalRowsFound());
        System.out.println("  Successfully inserted  : " + res.successfullyInserted());
        System.out.println("  Duplicates skipped     : " + res.duplicatesSkipped());
        System.out.println("  Invalid records        : " + res.invalidRecords());
        System.out.println("  Failed records         : " + res.failedRecords());
        System.out.println("  Blank rows skipped     : " + res.blankRowsSkipped());
        System.out.println("  Eligibility inserted   : " + res.eligibilityInserted());
        System.out.println("  Documents inserted     : " + res.documentsInserted());
        System.out.println("------------------------------------------------------------");
        System.out.println("FINAL MYSQL TABLE COUNTS");
        System.out.println("  scholarships            : " + res.finalScholarshipsCount());
        System.out.println("  scholarship_eligibility : " + res.finalEligibilityCount());
        System.out.println("  scholarship_documents   : " + res.finalDocumentsCount());

        if (!res.errors().isEmpty()) {
            System.out.println("------------------------------------------------------------");
            System.out.println("ERRORS (" + res.errors().size() + "):");
            for (RowError err : res.errors()) {
                System.out.println("  Row " + err.excelRow()
                        + (err.scholarshipName().isBlank() ? "" : " ['" + err.scholarshipName() + "']")
                        + ": " + err.error());
            }
        }
        System.out.println("============================================================");

        if (res.failedRecords() > 0 || res.invalidRecords() > 0) {
            System.exit(1);
        }
    }

    private static File resolveWorkbook(String explicitFile, String dataDir) {
        if (explicitFile != null && !explicitFile.isBlank()) {
            return new File(explicitFile);
        }
        File primary = Path.of(dataDir, "Scholarships.xlsx").toFile();
        if (primary.exists()) return primary;
        File fromRepoRoot = Path.of("BMSathi-main", "server", "data", "Scholarships.xlsx").toFile();
        if (fromRepoRoot.exists()) return fromRepoRoot;
        File fromServerData = Path.of("server", "data", "Scholarships.xlsx").toFile();
        if (fromServerData.exists()) return fromServerData;
        return primary;
    }

    private static Map<String, String> parseArgs(String[] args) {
        Map<String, String> out = new HashMap<>();
        for (String a : args) {
            if (a.startsWith("--") && a.contains("=")) {
                int eq = a.indexOf('=');
                out.put(a.substring(2, eq).trim().toLowerCase(), a.substring(eq + 1).trim());
            }
        }
        return out;
    }

    private static Map<String, String> loadDotEnv(String explicitEnvPath) {
        Map<String, String> map = new HashMap<>();
        Path[] candidates = explicitEnvPath != null && !explicitEnvPath.isBlank()
                ? new Path[]{Path.of(explicitEnvPath)}
                : new Path[]{
                        Path.of(".env"),
                        Path.of("BMSathi-main", "bmsathi-backend", ".env")
                };
        for (Path p : candidates) {
            if (!Files.exists(p) || !Files.isRegularFile(p)) continue;
            try {
                for (String raw : Files.readAllLines(p, StandardCharsets.UTF_8)) {
                    String line = raw.trim();
                    if (line.isEmpty() || line.startsWith("#")) continue;
                    int eq = line.indexOf('=');
                    if (eq <= 0) continue;
                    String key = line.substring(0, eq).trim();
                    String val = line.substring(eq + 1).trim();
                    if ((val.startsWith("\"") && val.endsWith("\"")) || (val.startsWith("'") && val.endsWith("'"))) {
                        val = val.substring(1, val.length() - 1);
                    }
                    map.putIfAbsent(key, val);
                }
                break;
            } catch (IOException ignored) {}
        }
        return map;
    }

    private static String cfg(String key, Map<String, String> dotEnv, String fallback) {
        String env = System.getenv(key);
        if (env != null && !env.isBlank()) return env.trim();
        String fileVal = dotEnv.get(key);
        if (fileVal != null && !fileVal.isBlank()) return fileVal.trim();
        return fallback;
    }
}
