package lotnisko.gui;

import lotnisko.auth.LoginException;
import lotnisko.auth.LoginService;
import lotnisko.auth.User;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

/** Ekran logowania. Login decyduje o tym, którą wersję programu zobaczy użytkownik. */
class LoginWindow {
    private final AirportApp app;
    private final LoginService loginService;
    private final Stage stage = new Stage();
    private final TextField loginField = new TextField();
    private final PasswordField passwordField = new PasswordField();
    private final Label error = new Label();

    LoginWindow(AirportApp app, LoginService loginService) {
        this.app = app;
        this.loginService = loginService;

        Label title = new Label("Operacje płytowe");
        title.getStyleClass().add("login-title");
        Label subtitle = Ui.secondary("Zaloguj się, aby otworzyć widok swojej roli.");

        loginField.setPromptText("Login");
        passwordField.setPromptText("Hasło");
        Button loginButton = new Button("Zaloguj");
        loginButton.getStyleClass().add("primary");
        loginButton.setDefaultButton(true);
        loginButton.setMaxWidth(Double.MAX_VALUE);
        loginButton.setOnAction(e -> login());
        error.getStyleClass().add("error");
        error.setWrapText(true);

        VBox accounts = new VBox(6);
        for (User user : loginService.getUsers()) {
            Button account = new Button(user.login() + "  -  " + user.role());
            account.getStyleClass().add("account");
            account.setMaxWidth(Double.MAX_VALUE);
            account.setAlignment(Pos.CENTER_LEFT);
            account.setOnAction(e -> {
                loginField.setText(user.login());
                passwordField.setText(user.password());
                error.setText("");
            });
            accounts.getChildren().add(account);
        }

        VBox root = new VBox(12, title, subtitle, loginField, passwordField, loginButton, error,
                Ui.secondary("Konta demonstracyjne (kliknij, aby wypełnić pola):"), accounts);
        root.getStyleClass().add("login");
        Scene scene = new Scene(root, 420, 560);
        Ui.applyStyle(scene);
        stage.setTitle("Lotnisko - logowanie");
        stage.setScene(scene);
        stage.setResizable(false);
    }

    private void login() {
        try {
            User user = loginService.login(loginField.getText(), passwordField.getText());
            app.openDashboard(user);
            stage.hide();
        } catch (LoginException e) {
            error.setText(e.getMessage());
        }
    }

    void show() {
        loginField.clear();
        passwordField.clear();
        error.setText("");
        stage.show();
        stage.toFront();
        loginField.requestFocus();
    }

    Stage getStage() {
        return stage;
    }
}
