package lotnisko.auth;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Konta z pliku konta.csv oraz lista zalogowanych osób. */
public class LoginService {
    private static final String FILE = "/lotnisko/konta.csv";

    private final List<User> users = new ArrayList<>();
    private final Set<String> loggedIn = new HashSet<>();

    public LoginService() {
        try (InputStream input = LoginService.class.getResourceAsStream(FILE);
             BufferedReader reader = new BufferedReader(new InputStreamReader(input, StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                if (line.isBlank() || line.startsWith("#")) {
                    continue;
                }
                String[] parts = line.split(";");
                users.add(new User(parts[0].trim(), parts[1].trim(), Role.valueOf(parts[2].trim()), parts[3].trim()));
            }
        } catch (IOException e) {
            throw new UncheckedIOException("Nie można wczytać kont użytkowników", e);
        }
    }

    public User login(String login, String password) throws LoginException {
        for (User user : users) {
            if (user.login().equalsIgnoreCase(login.trim()) && user.password().equals(password)) {
                if (!loggedIn.add(user.login())) {
                    throw new LoginException("To konto jest już zalogowane w innym oknie.");
                }
                return user;
            }
        }
        throw new LoginException("Nieprawidłowy login lub hasło.");
    }

    public void logout(User user) {
        loggedIn.remove(user.login());
    }

    public List<User> getUsers() {
        return Collections.unmodifiableList(users);
    }
}
