package lotnisko.auth;

public record User(String login, String password, Role role, String displayName) {
}
