package in.ac.bmsce.bmsathi.controller;

import in.ac.bmsce.bmsathi.dto.AuthDtos;
import in.ac.bmsce.bmsathi.exception.ApiException;
import in.ac.bmsce.bmsathi.repository.UserRepository;
import in.ac.bmsce.bmsathi.security.AuthenticatedUser;
import in.ac.bmsce.bmsathi.service.AuthService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;
    private final UserRepository userRepo;

    public AuthController(AuthService authService, UserRepository userRepo) {
        this.authService = authService;
        this.userRepo = userRepo;
    }

    @PostMapping("/register")
    public ResponseEntity<Map<String, Object>> register(@Valid @RequestBody AuthDtos.RegisterRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(authService.register(req));
    }

    @PostMapping("/login")
    public Map<String, Object> login(@Valid @RequestBody AuthDtos.LoginRequest req) {
        return authService.login(req);
    }

    @GetMapping("/me")
    public Map<String, Object> me(@AuthenticationPrincipal AuthenticatedUser auth) {
        Map<String, Object> user = userRepo.findById(auth.id())
                .orElseThrow(() -> ApiException.notFound("User not found."));
        return Map.of("success", true, "user", user);
    }

    @PatchMapping("/me")
    public Map<String, Object> updateMe(@AuthenticationPrincipal AuthenticatedUser auth,
                                        @Valid @RequestBody AuthDtos.UpdateProfileRequest req) {
        userRepo.updateProfile(auth.id(), req.name(), req.department(), req.semester(), req.usn(), req.bio());
        Map<String, Object> user = userRepo.findById(auth.id())
                .orElseThrow(() -> ApiException.notFound("User not found."));
        return Map.of("success", true, "user", user);
    }

    @GetMapping("/users")
    public Map<String, Object> listUsers() {
        List<Map<String, Object>> users = userRepo.findAllSafe();
        return Map.of("success", true, "count", users.size(), "data", users);
    }

    @PatchMapping("/users/{id}/role")
    public Map<String, Object> updateRole(@PathVariable long id,
                                          @Valid @RequestBody AuthDtos.UpdateRoleRequest req) {
        String role = req.role().trim().toUpperCase();
        if (!role.equals("STUDENT") && !role.equals("ADMIN")) {
            throw ApiException.badRequest("Role must be student or admin.");
        }
        int updated = userRepo.updateRole(id, role);
        if (updated == 0) throw ApiException.notFound("User not found.");
        Map<String, Object> user = userRepo.findById(id).orElseThrow();
        return Map.of("success", true, "user", user);
    }

    @DeleteMapping("/users/{id}")
    public Map<String, Object> deleteUser(@PathVariable long id,
                                          @AuthenticationPrincipal AuthenticatedUser auth) {
        if (auth.id() == id) {
            throw ApiException.badRequest("You cannot delete your own admin account.");
        }
        int removed = userRepo.deleteUser(id);
        if (removed == 0) throw ApiException.notFound("User not found.");
        return Map.of("success", true);
    }
}
