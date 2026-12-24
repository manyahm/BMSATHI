package in.ac.bmsce.bmsathi.service;

import in.ac.bmsce.bmsathi.config.AppProperties;
import in.ac.bmsce.bmsathi.dto.ChatDtos.ImportReport;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Automatically imports verified Excel/JSON/PJ-Block data into empty MySQL tables on startup.
 * Never crashes the server if MySQL is temporarily unavailable; errors are logged cleanly.
 */
@Component
public class StartupDataInitializer implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(StartupDataInitializer.class);

    private final AppProperties props;
    private final DataImportService importService;

    public StartupDataInitializer(AppProperties props, DataImportService importService) {
        this.props = props;
        this.importService = importService;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (!props.isAutoImport()) {
            log.info("Auto-import disabled (bmsathi.data.auto-import=false).");
            return;
        }
        try {
            List<ImportReport> reports = importService.importAllFromDataDir(true, "startup-auto-import");
            for (ImportReport r : reports) {
                log.info("Startup import [{}] ({}): found={}, imported={}, duplicates={}, invalid={}, review={}, errors={}",
                        r.fileName(), r.fileType(), r.recordsFound(), r.recordsImported(),
                        r.duplicatesSkipped(), r.invalidRecords(), r.needsReview(), r.errors().size());
                if (!r.errors().isEmpty()) {
                    for (String err : r.errors()) {
                        log.error("Startup import error [{}]: {}", r.fileName(), err);
                    }
                }
            }
        } catch (Exception e) {
            log.warn("Startup auto-import skipped (verify MySQL is running & schema loaded): {}", e.getMessage());
        }
    }
}
