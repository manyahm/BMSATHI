package in.ac.bmsce.bmsathi.security;

public record AuthenticatedUser(
        long id,
        String email,
        String name,
        String role
) {
    public boolean isAdmin() {
        return "admin".equalsIgnoreCase(role);
    }
}
