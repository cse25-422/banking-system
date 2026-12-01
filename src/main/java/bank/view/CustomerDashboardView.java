package bank.view;

import bank.controller.AccountController;
import bank.controller.AuthController;
import bank.controller.Result;
import bank.model.Account;
import bank.model.AccountRequest;
import bank.util.Money;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.function.Function;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Dialog;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

/** Boundary class: the customer dashboard. Shows data from AccountController and forwards clicks to it. */
public class CustomerDashboardView {
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd MMM yyyy");

    private final AuthController auth;
    private final AccountController accounts;
    private final ViewNavigator nav;

    private final TableView<Account> accountTable = new TableView<>();
    private final TableView<AccountRequest> requestTable = new TableView<>();
    private final Label total = new Label();
    private final Label count = new Label();
    private final Label status = new Label();

    public CustomerDashboardView(AuthController auth, AccountController accounts, ViewNavigator nav) {
        this.auth = auth;
        this.accounts = accounts;
        this.nav = nav;
    }

    public Parent build() {
        Label brand = new Label("Bank");
        brand.getStyleClass().add("brand");
        Label welcome = new Label("Welcome, " + auth.getCurrentUser().getDisplayName());
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        Button logout = new Button("Log out");
        logout.getStyleClass().add("secondary");
        logout.setOnAction(e -> {
            auth.logout();
            nav.showLogin();
        });
        HBox top = new HBox(16, brand, spacer, welcome, logout);
        top.setAlignment(Pos.CENTER_LEFT);
        top.getStyleClass().add("topbar");

        total.getStyleClass().add("big-number");
        count.getStyleClass().add("big-number");
        VBox totalCard = summary("Total balance", total);
        VBox countCard = summary("Accounts held", count);

        accountTable.getColumns().add(col("Account no.", 130, Account::getAccountNumber));
        accountTable.getColumns().add(col("Type", 110, a -> a.getType().toString()));
        accountTable.getColumns().add(col("Branch", 190, Account::getBranch));
        accountTable.getColumns().add(col("Opened", 110, a -> a.getDateOpened().format(DATE)));
        accountTable.getColumns().add(col("Balance", 150, a -> Money.format(a.getBalance())));
        accountTable.setPlaceholder(new Label("You have no accounts yet. Request one below."));
        accountTable.setPrefHeight(220);

        Button deposit = new Button("Deposit");
        deposit.setOnAction(e -> doDeposit());
        Button withdraw = new Button("Withdraw");
        withdraw.setOnAction(e -> doWithdraw());
        Button history = new Button("View history");
        history.getStyleClass().add("secondary");
        history.setOnAction(e -> showHistory());
        Button request = new Button("Request new account");
        request.getStyleClass().add("secondary");
        request.setOnAction(e -> requestAccount());
        for (Button b : new Button[] {deposit, withdraw, history}) {
            b.disableProperty().bind(accountTable.getSelectionModel().selectedItemProperty().isNull());
        }

        requestTable.getColumns().add(reqCol("Account type", 120, r -> r.getAccountType().toString()));
        requestTable.getColumns().add(reqCol("Initial deposit", 130, r -> Money.format(r.getInitialDeposit())));
        requestTable.getColumns().add(reqCol("Requested", 130, r -> r.getRequestedAt().format(DATE)));
        requestTable.getColumns().add(reqCol("Status", 100, r -> r.getStatus().name()));
        requestTable.getColumns().add(reqCol("Reason", 260, AccountRequest::getReason));
        requestTable.setPlaceholder(new Label("No account requests"));
        requestTable.setPrefHeight(150);

        status.setWrapText(true);

        Label accountsHeader = new Label("My accounts");
        accountsHeader.getStyleClass().add("section");
        Label requestsHeader = new Label("My account requests");
        requestsHeader.getStyleClass().add("section");

        VBox body = new VBox(14, new HBox(14, totalCard, countCard), accountsHeader, accountTable,
                new HBox(10, deposit, withdraw, history, request), status, requestsHeader, requestTable);
        body.setPadding(new Insets(20));

        BorderPane root = new BorderPane();
        root.setTop(top);
        root.setCenter(body);
        refresh();
        return root;
    }

    private void refresh() {
        Result<List<Account>> result = accounts.getMyAccounts();
        if (result.isSuccess()) {
            accountTable.setItems(FXCollections.observableArrayList(result.getData()));
            total.setText(Money.format(accounts.totalBalance(result.getData())));
            count.setText(String.valueOf(result.getData().size()));
        } else {
            say(result.getMessage(), false);
        }
        Result<List<AccountRequest>> requests = accounts.getMyRequests();
        if (requests.isSuccess()) {
            requestTable.setItems(FXCollections.observableArrayList(requests.getData()));
        }
    }

    private void doDeposit() {
        Account selected = accountTable.getSelectionModel().getSelectedItem();
        Dialogs.askAmount("Deposit", "Deposit into " + selected.getType() + " account " + selected.getAccountNumber(), true)
                .ifPresent(in -> report(accounts.deposit(selected.getAccountNumber(), in.amount(), in.note())));
    }

    private void doWithdraw() {
        Account selected = accountTable.getSelectionModel().getSelectedItem();
        Dialogs.askAmount("Withdraw", "Withdraw from " + selected.getType() + " account " + selected.getAccountNumber(), false)
                .ifPresent(in -> report(accounts.withdraw(selected.getAccountNumber(), in.amount())));
    }

    private void report(Result<?> result) {
        say(result.getMessage(), result.isSuccess());
        refresh();
    }

    private void showHistory() {
        Account selected = accountTable.getSelectionModel().getSelectedItem();
        new TransactionHistoryView(selected.getAccountNumber(),
                filter -> accounts.getHistory(selected.getAccountNumber(), filter)).show();
    }

    private void requestAccount() {
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle("Request a new account");
        dialog.setHeaderText("An administrator must approve the request before the account opens.");
        dialog.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);

        ComboBox<String> type = new ComboBox<>();
        type.getItems().addAll("Savings", "Investment", "Cheque");
        type.setValue("Savings");
        TextField deposit = new TextField();
        deposit.setPromptText("Investment needs at least 500.00");
        TextField employer = new TextField();
        employer.setPromptText("Cheque accounts only");
        TextField employerAddress = new TextField();
        employerAddress.setPromptText("Cheque accounts only");

        GridPane grid = new GridPane();
        grid.setHgap(10);
        grid.setVgap(10);
        grid.setPadding(new Insets(16));
        grid.addRow(0, new Label("Account type"), type);
        grid.addRow(1, new Label("Initial deposit (BWP)"), deposit);
        grid.addRow(2, new Label("Employer name"), employer);
        grid.addRow(3, new Label("Employer address"), employerAddress);
        dialog.getDialogPane().setContent(grid);

        dialog.showAndWait().filter(b -> b == ButtonType.OK).ifPresent(b ->
                report(accounts.requestAccount(type.getValue(), deposit.getText(),
                        employer.getText(), employerAddress.getText())));
    }

    private void say(String message, boolean ok) {
        status.getStyleClass().removeAll("error", "success");
        status.getStyleClass().add(ok ? "success" : "error");
        status.setText(message);
    }

    private static VBox summary(String caption, Label value) {
        Label c = new Label(caption);
        c.getStyleClass().add("subtitle");
        VBox card = new VBox(4, c, value);
        card.getStyleClass().add("card");
        card.setMinWidth(230);
        return card;
    }

    private static TableColumn<Account, String> col(String name, double w, Function<Account, String> f) {
        TableColumn<Account, String> c = new TableColumn<>(name);
        c.setPrefWidth(w);
        c.setCellValueFactory(cell -> new SimpleStringProperty(f.apply(cell.getValue())));
        return c;
    }

    private static TableColumn<AccountRequest, String> reqCol(String name, double w, Function<AccountRequest, String> f) {
        TableColumn<AccountRequest, String> c = new TableColumn<>(name);
        c.setPrefWidth(w);
        c.setCellValueFactory(cell -> new SimpleStringProperty(f.apply(cell.getValue())));
        return c;
    }
}