package bank.view;

import bank.controller.AuthController;
import bank.controller.Result;
import bank.model.User;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

/** Boundary class: shows the login form and passes what was typed to the AuthController. */
public class LoginView {
    private final AuthController auth;
    private final ViewNavigator nav;

    public LoginView(AuthController auth, ViewNavigator nav) {
        this.auth = auth;
        this.nav = nav;
    }

    public Parent build() {
        Label title = new Label("Welcome to the Bank");
        title.getStyleClass().add("title");
        Label sub = new Label("Log in to manage your accounts");
        sub.getStyleClass().add("subtitle");

        TextField username = new TextField();
        username.setPromptText("Username");
        PasswordField password = new PasswordField();
        password.setPromptText("Password");
        Label message = new Label();
        message.getStyleClass().add("error");
        message.setWrapText(true);

        Button login = new Button("Log in");
        login.setMaxWidth(Double.MAX_VALUE);
        login.setDefaultButton(true);
        login.setOnAction(e -> {
            Result<User> result = auth.login(username.getText(), password.getText());
            if (result.isSuccess()) {
                nav.showHome();
            } else {
                message.setText(result.getMessage());
                password.clear();
            }
        });

        Button register = new Button("New customer? Register here");
        register.getStyleClass().add("link");
        register.setOnAction(e -> nav.showRegistration());

        VBox card = new VBox(12, title, sub, username, password, login, message, register);
        card.getStyleClass().add("card");
        card.setMaxWidth(380);
        card.setPadding(new Insets(28));
        card.setAlignment(Pos.CENTER_LEFT);

        StackPane root = new StackPane(card);
        root.setPadding(new Insets(30));
        return root;
    }
}