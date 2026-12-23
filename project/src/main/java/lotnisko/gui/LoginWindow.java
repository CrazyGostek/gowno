package lotnisko.gui;

import lotnisko.auth.LoginException;
import lotnisko.auth.LoginService;
import lotnisko.auth.User;
import javafx.fxml.FXML;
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
    @FXML
    private TextField loginField;
    @FXML
    private PasswordField passwordField;
    @FXML
    private Label error;
    @FXML
    private VBox accounts;

    LoginWindow(AirportApp app, LoginService loginService) {
        this.app = app;
        this.loginService = loginService;

        VBox root = Ui.load("login.fxml", this);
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

        Scene scene = new Scene(root, 420, 560);
        Ui.applyStyle(scene);
        stage.setTitle("Lotnisko - logowanie");
        stage.setScene(scene);
        stage.setResizable(false);
    }

    @FXML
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
