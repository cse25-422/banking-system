package bank.view;

import bank.controller.AuthController;
import bank.controller.RegistrationForm;
import bank.controller.Result;
import bank.model.Customer;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

/** Boundary class: customer registration form, optionally with a first account request. */
public class RegistrationView {
    private final AuthController auth;
    private final ViewNavigator nav;

    public RegistrationView(AuthController auth, ViewNavigator nav) {
        this.auth = auth;
        this.nav = nav;
    }

    public Parent build() {
        Label title = new Label("Register as a customer");
        title.getStyleClass().add("title");

        TextField first = field("First name");
        TextField surname = field("Surname");
        TextField address = field("Address");
        TextField phone = field("Phone number");
        TextField idNumber = field("ID (Omang / passport) number");
        TextField company = field("Company name (companies only)");
        TextField companyAddress = field("Company address (companies only)");
        TextField username = field("Choose a username");
        PasswordField password = new PasswordField();
        password.setPromptText("Password (min 6 characters)");
        PasswordField confirm = new PasswordField();
        confirm.setPromptText("Confirm password");

        ComboBox<String> type = new ComboBox<>();
        type.getItems().addAll("None", "Savings", "Investment", "Cheque");
        type.setValue("None");
        TextField deposit = field("Initial deposit (BWP)");
        TextField employer = field("Employer name (Cheque account)");
        TextField employerAddress = field("Employer address (Cheque account)");
        deposit.setDisable(true);
        employer.setDisable(true);
        employerAddress.setDisable(true);
        type.setOnAction(e -> {
            String t = type.getValue();
            deposit.setDisable("None".equals(t));
            employer.setDisable(!"Cheque".equals(t));
            employerAddress.setDisable(!"Cheque".equals(t));
        });

        GridPane grid = new GridPane();
        grid.setHgap(14);
        grid.setVgap(10);
        grid.addRow(0, first, surname);
        grid.addRow(1, address, phone);
        grid.addRow(2, idNumber, username);
        grid.addRow(3, password, confirm);
        grid.addRow(4, company, companyAddress);
        for (javafx.scene.Node n : grid.getChildren()) {
            ((javafx.scene.layout.Region) n).setPrefWidth(300);
        }

        Label accountHeader = new Label("Open an account now (optional - an admin must approve it)");
        accountHeader.getStyleClass().add("section");
        HBox accountRow = new HBox(14, type, deposit);
        HBox employerRow = new HBox(14, employer, employerAddress);
        employer.setPrefWidth(300);
        employerAddress.setPrefWidth(300);
        deposit.setPrefWidth(300);

        Label message = new Label();
        message.setWrapText(true);

        Button submit = new Button("Create my profile");
        submit.setOnAction(e -> {
            Result<Customer> result = auth.register(new RegistrationForm(first.getText(), surname.getText(),
                    address.getText(), phone.getText(), idNumber.getText(), company.getText(),
                    companyAddress.getText(), username.getText(), password.getText(), confirm.getText(),
                    type.getValue(), deposit.getText(), employer.getText(), employerAddress.getText()));
            message.getStyleClass().removeAll("error", "success");
            message.getStyleClass().add(result.isSuccess() ? "success" : "error");
            message.setText(result.getMessage());
            if (result.isSuccess()) {
                submit.setDisable(true);
            }
        });
        Button back = new Button("Back to login");
        back.getStyleClass().add("secondary");
        back.setOnAction(e -> nav.showLogin());

        VBox card = new VBox(12, title, grid, accountHeader, accountRow, employerRow, message,
                new HBox(10, submit, back));
        card.getStyleClass().add("card");
        card.setPadding(new Insets(24));
        card.setMaxWidth(680);

        ScrollPane scroll = new ScrollPane(new StackPane(card));
        scroll.setFitToWidth(true);
        scroll.setStyle("-fx-background-color: transparent;");
        StackPane root = new StackPane(scroll);
        root.setAlignment(Pos.TOP_CENTER);
        root.setPadding(new Insets(20));
        return root;
    }

    private static TextField field(String prompt) {
        TextField f = new TextField();
        f.setPromptText(prompt);
        return f;
    }
}