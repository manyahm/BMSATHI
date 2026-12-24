package in.ac.bmsce.bmsathi.service;

import in.ac.bmsce.bmsathi.config.AppProperties;
import in.ac.bmsce.bmsathi.dto.AuthDtos;
import in.ac.bmsce.bmsathi.exception.ApiException;
import in.ac.bmsce.bmsathi.repository.UserRepository;
import in.ac.bmsce.bmsathi.security.JwtUtil;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@Service
public class AuthService {

    private static final Pattern BMSCE_EMAIL = Pattern.compile("^[a-zA-Z0-9._%+-]+@bmsce\\.ac\\.in$", Pattern.CASE_INSENSITIVE);

    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtil jwtUtil;
    private final AppProperties props;

    public AuthService(UserRepository users, PasswordEncoder passwordEncoder, JwtUtil jwtUtil, AppProperties props) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.jwtUtil = jwtUtil;
        this.props = props;
    }

    public Map<String, Object> register(AuthDtos.RegisterRequest req) {
        String email = req.email().trim().toLowerCase();
        validateEmailDomain(email);

        if (users.findByEmail(email).isPresent()) {
            throw ApiException.conflict("An account with this email already exists.");
        }

        String assignedRole = "STUDENT";
        boolean wantsAdmin = "admin".equalsIgnoreCase(req.role())
                || (req.adminCode() != null && !req.adminCode().isBlank());
        if (wantsAdmin) {
            String supplied = req.adminCode() == null ? "" : req.adminCode().trim();
            if (!supplied.equalsIgnoreCase(props.getAdminInviteCode().trim())) {
                throw ApiException.forbidden("Invalid Admin code. Leave it blank to register as a student.");
            }
            assignedRole = "ADMIN";
        }

        String name = (req.name() != null && req.name().trim().length() >= 2)
                ? req.name().trim()
                : deriveNameFromEmail(email);

        String hash = passwordEncoder.encode(req.password());
        long userId = users.insertUser(name, email, hash, assignedRole, req.department(), req.semester(), req.usn());
        Map<String, Object> safe = users.findById(userId)
                .orElseThrow(() -> ApiException.badRequest("Failed to load created user."));
        String token = jwtUtil.generateToken(userId, email, name, assignedRole.toLowerCase());

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("success", true);
        res.put("token", token);
        res.put("user", safe);
        return res;
    }

    public Map<String, Object> login(AuthDtos.LoginRequest req) {
        String email = req.email().trim().toLowerCase();
        validateEmailDomain(email);

        Map<String, Object> user = users.findByEmail(email)
                .orElseThrow(() -> ApiException.unauthorized("No account found for this email. Please register first."));

        String hash = String.valueOf(user.get("passwordHash"));
        if (!passwordEncoder.matches(req.password(), hash)) {
            throw ApiException.unauthorized("Incorrect password.");
        }

        long id = ((Number) user.get("id")).longValue();
        String name = String.valueOf(user.get("name"));
        String role = String.valueOf(user.get("role"));
        String token = jwtUtil.generateToken(id, email, name, role);

        Map<String, Object> safe = new LinkedHashMap<>(user);
        safe.remove("passwordHash");
        safe.put("id", String.valueOf(id));
        safe.put("_id", id);

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("success", true);
        res.put("token", token);
        res.put("user", safe);
        return res;
    }

    private void validateEmailDomain(String email) {
        if (props.isRestrictDomain() && !BMSCE_EMAIL.matcher(email).matches()) {
            throw ApiException.badRequest("Access is restricted to official @bmsce.ac.in college emails.");
        }
    }

    private String deriveNameFromEmail(String email) {
        String local = email.split("@")[0];
        String derived = Arrays.stream(local.split("[._-]+"))
                .filter(s -> !s.isBlank())
                .map(w -> Character.toUpperCase(w.charAt(0)) + w.substring(1))
                .collect(Collectors.joining(" "));
        return derived.isBlank() ? "Student" : derived;
    }
}
