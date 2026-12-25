package in.ac.bmsce.bmsathi.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.List;

@Component
public class AppProperties {

    @Value("${bmsathi.jwt.secret}")
    private String jwtSecret;

    @Value("${bmsathi.jwt.expiration-ms:604800000}")
    private long jwtExpirationMs;

    @Value("${bmsathi.auth.admin-invite-code:bmsce-admin-2026}")
    private String adminInviteCode;

    @Value("${bmsathi.auth.restrict-domain:true}")
    private boolean restrictDomain;

    @Value("${bmsathi.cors.allowed-origins:http://localhost:5173,http://localhost:5174}")
    private String allowedOrigins;

    @Value("${bmsathi.data.dir:../server/data}")
    private String dataDir;

    @Value("${bmsathi.data.auto-import:true}")
    private boolean autoImport;

    @Value("${gemini.api.key:}")
    private String geminiApiKey;

    @Value("${gemini.api.model:gemini-3.5-flash-lite}")
    private String geminiModel;

    public String getJwtSecret() {
        return jwtSecret;
    }

    public long getJwtExpirationMs() {
        return jwtExpirationMs;
    }

    public String getAdminInviteCode() {
        return adminInviteCode;
    }

    public boolean isRestrictDomain() {
        return restrictDomain;
    }

    public List<String> getAllowedOriginsList() {
        return Arrays.stream(allowedOrigins.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .toList();
    }

    public String getDataDir() {
        return dataDir;
    }

    public boolean isAutoImport() {
        return autoImport;
    }

    public String getGeminiApiKey() {
        return geminiApiKey == null ? "" : geminiApiKey.trim();
    }

    public String getGeminiModel() {
        return geminiModel == null || geminiModel.isBlank() ? "gemini-3.5-flash-lite" : geminiModel.trim();
    }

    public boolean isGeminiConfigured() {
        String key = getGeminiApiKey();
        return !key.isEmpty() && !key.equalsIgnoreCase("your_gemini_api_key_here");
    }
}
