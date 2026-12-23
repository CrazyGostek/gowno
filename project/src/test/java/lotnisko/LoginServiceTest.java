package lotnisko;

import lotnisko.auth.LoginException;
import lotnisko.auth.LoginService;
import lotnisko.auth.Role;
import lotnisko.auth.User;
import org.junit.Test;

import static org.junit.Assert.*;

public class LoginServiceTest {
    private final LoginService service = new LoginService();

    @Test
    public void everyRoleHasAnAccount() throws LoginException {
        for (Role role : Role.values()) {
            User user = service.getUsers().stream().filter(u -> u.role() == role).findFirst().orElseThrow();
            assertEquals(role, service.login(user.login(), user.password()).role());
        }
    }

    @Test
    public void wrongPasswordIsRejected() {
        assertThrows(LoginException.class, () -> service.login("koordynator", "zle"));
    }

    @Test
    public void sameAccountCannotLogInTwice() throws LoginException {
        User user = service.getUsers().get(0);
        service.login(user.login(), user.password());
        assertThrows(LoginException.class, () -> service.login(user.login(), user.password()));
        service.logout(user);
        service.login(user.login(), user.password());
    }
}
