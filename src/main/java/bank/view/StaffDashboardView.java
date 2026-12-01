package bank.view;

import bank.controller.AuthController;
import bank.controller.Result;
import bank.controller.StaffController;
import bank.model.Account;
import bank.model.AccountRequest;
import bank.model.InterestRunResult;
import bank.util.Money;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.function.Function;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.control.TextInputDialog;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

/** Boundary class: staff screens. Tellers see Search; admins also see Requests and Interest. */
public class StaffDashboardView {
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd MMM yyyy HH:mm");

    private final AuthController auth;
    private final StaffController staff;
    private final ViewNavigator nav;

    private final TableView<Account> results = new TableView<>();
    private final TableView<AccountRequest> pending = new TableView<>();
    private final Label searchStatus = new Label();
    private final Label requestStatus = new Label();

    public StaffDashboardView(AuthController auth, StaffController staff, ViewNavigator nav) {
        this.auth = auth;
        this.staff = staff;
        this.nav = nav;
    }

    public Parent build() {
        Label brand = new Label("Bank - Staff");
        brand.getStyleClass().add("brand");
        Label who = new Label(auth.getCurrentUser().getDisplayName() + " (" + auth.getCurrentUser().getRole() + ")");
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        Button logout = new Button("Log out");
        logout.getStyleClass().add("secondary");
        logout.setOnAction(e -> {
            auth.logout();
            nav.showLogin();
        });
        HBox top = new HBox(16, brand, spacer, who, logout);
        top.setAlignment(Pos.CENTER_LEFT);
        top.getStyleClass().add("topbar");

        TabPane tabs = new TabPane(searchTab());
        tabs.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);
        if (staff.isAdmin()) {
            tabs.getTabs().add(requestsTab());
            tabs.getTabs().add(interestTab());
        }

        BorderPane root = new BorderPane();
        root.setTop(top);
        BorderPane.setMargin(tabs, new Insets(16));
        root.setCenter(tabs);
        return root;
    }

    // ---- Search (teller + admin) ----

    private Tab searchTab() {
        TextField query = new TextField();
        query.setPromptText("ID number, account number or customer name");
        query.setPrefWidth(380);
        Button search = new Button("Search");
        search.setDefaultButton(true);
        search.setOnAction(e -> {
            Result<List<Account>> r = staff.searchAccounts(query.getText());
            results.setItems(FXCollections.observableArrayList(r.isSuccess() ? r.getData() : List.of()));
            say(searchStatus, r.getMessage(), r.isSuccess());
        });

        results.getColumns().add(col("Account no.", 130, Account::getAccountNumber));
        results.getColumns().add(col("Holder", 200, Account::getOwnerName));
        results.getColumns().add(col("Type", 110, a -> a.getType().toString()));
        results.getColumns().add(col("Branch", 180, Account::getBranch));
        results.getColumns().add(col("Balance", 150, a -> Money.format(a.getBalance())));
        results.setPlaceholder(new Label("Search for an account"));
        VBox.setVgrow(results, Priority.ALWAYS);

        Button history = new Button("View transaction history");
        history.disableProperty().bind(results.getSelectionModel().selectedItemProperty().isNull());
        history.setOnAction(e -> {
            Account a = results.getSelectionModel().getSelectedItem();
            new TransactionHistoryView(a.getAccountNumber(), f -> staff.getHistory(a.getAccountNumber(), f)).show();
        });

        VBox box = new VBox(12, new HBox(10, query, search), results, new HBox(10, history), searchStatus);
        box.setPadding(new Insets(16));
        Tab tab = new Tab("Search accounts", box);
        return tab;
    }

    // ---- Account requests (admin) ----

    private Tab requestsTab() {
        pending.getColumns().add(reqCol("Req #", 60, r -> String.valueOf(r.getRequestId())));
        pending.getColumns().add(reqCol("Customer", 170, AccountRequest::getCustomerName));
        pending.getColumns().add(reqCol("Type", 100, r -> r.getAccountType().toString()));
        pending.getColumns().add(reqCol("Initial deposit", 120, r -> Money.format(r.getInitialDeposit())));
        pending.getColumns().add(reqCol("Employer", 200, AccountRequest::getEmployerName));
        pending.getColumns().add(reqCol("Requested", 150, r -> r.getRequestedAt().format(DATE)));
        pending.setPlaceholder(new Label("No pending requests"));
        VBox.setVgrow(pending, Priority.ALWAYS);

        Button approve = new Button("Approve");
        approve.setOnAction(e -> {
            AccountRequest r = pending.getSelectionModel().getSelectedItem();
            Result<Account> res = staff.approveRequest(r.getRequestId());
            say(requestStatus, res.getMessage(), res.isSuccess());
            loadPending();
        });
        Button reject = new Button("Reject");
        reject.getStyleClass().add("danger");
        reject.setOnAction(e -> {
            AccountRequest r = pending.getSelectionModel().getSelectedItem();
            TextInputDialog d = new TextInputDialog();
            d.setTitle("Reject request");
            d.setHeaderText("Why is request #" + r.getRequestId() + " being rejected?");
            d.showAndWait().ifPresent(reason -> {
                Result<AccountRequest> res = staff.rejectRequest(r.getRequestId(), reason);
                say(requestStatus, res.getMessage(), res.isSuccess());
                loadPending();
            });
        });
        Button reload = new Button("Refresh");
        reload.getStyleClass().add("secondary");
        reload.setOnAction(e -> loadPending());
        approve.disableProperty().bind(pending.getSelectionModel().selectedItemProperty().isNull());
        reject.disableProperty().bind(pending.getSelectionModel().selectedItemProperty().isNull());

        VBox box = new VBox(12, pending, new HBox(10, approve, reject, reload), requestStatus);
        box.setPadding(new Insets(16));
        loadPending();
        return new Tab("Account requests", box);
    }

    private void loadPending() {
        Result<List<AccountRequest>> r = staff.getPendingRequests();
        pending.setItems(FXCollections.observableArrayList(r.isSuccess() ? r.getData() : List.of()));
    }

    // ---- Interest (admin) ----

    private Tab interestTab() {
        Label info = new Label("Pays this month's interest: Investment 5%, Savings 0.05% of the balance. "
                + "An account is never paid twice for the same month.");
        info.setWrapText(true);
        TextArea output = new TextArea();
        output.setEditable(false);
        output.setPrefRowCount(10);
        Button run = new Button("Run interest for " + YearMonth.now());
        run.setOnAction(e -> {
            Result<InterestRunResult> r = staff.payInterest();
            StringBuilder sb = new StringBuilder(r.getMessage()).append("\n\n");
            if (r.isSuccess()) {
                for (Account a : r.getData().credited()) {
                    sb.append(String.format("%s  %-10s %-20s +%s%n", a.getAccountNumber(), a.getType(),
                            a.getOwnerName(), Money.format(a.getLastTransaction().getAmount())));
                }
            }
            output.setText(sb.toString());
        });
        VBox box = new VBox(12, info, run, output);
        box.setPadding(new Insets(16));
        return new Tab("Pay interest", box);
    }

    private static void say(Label label, String message, boolean ok) {
        label.getStyleClass().removeAll("error", "success");
        label.getStyleClass().add(ok ? "success" : "error");
        label.setText(message);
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