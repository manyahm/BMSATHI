package in.ac.bmsce.bmsathi.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public final class AuthDtos {

    private AuthDtos() {}

    public record RegisterRequest(
            String name,
            @NotBlank(message = "Email is required.")
            @Email(message = "Please enter a valid email address.")
            String email,
            @NotBlank(message = "Password is required.")
            @Size(min = 6, message = "Password must be at least 6 characters.")
            String password,
            String role,
            String adminCode,
            String department,
            Integer semester,
            String usn
    ) {}

    public record LoginRequest(
            @NotBlank(message = "Email is required.")
            String email,
            @NotBlank(message = "Password is required.")
            String password
    ) {}

    public record UpdateProfileRequest(
            String name,
            String department,
            @Min(value = 1, message = "Semester must be between 1 and 8.")
            @Max(value = 8, message = "Semester must be between 1 and 8.")
            Integer semester,
            String usn,
            String bio
    ) {}

    public record UpdateRoleRequest(
            @NotBlank(message = "Role is required.")
            String role
    ) {}
}
