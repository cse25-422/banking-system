package bank.view;

import bank.controller.Result;
import bank.model.Transaction;
import bank.model.TransactionType;
import bank.util.Money;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.function.Function;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

/**
 * Boundary class: read-only list of an account's transactions with a type filter.
 * The loader is supplied by the caller (customer or staff controller), so there is no
 * edit/delete/reverse control anywhere (NFR: auditability).
 */
public class TransactionHistoryView {
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd MMM yyyy");
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm:ss");

    private final String accountNumber;
    private final Function<TransactionType, Result<List<Transaction>>> loader;

    public TransactionHistoryView(String accountNumber,
                                  Function<TransactionType, Result<List<Transaction>>> loader) {
        this.accountNumber = accountNumber;
        this.loader = loader;
    }

    public void show() {
        Label title = new Label("Transaction history - account " + accountNumber);
        title.getStyleClass().add("section");

        ComboBox<Object> filter = new ComboBox<>();
        filter.getItems().add("All types");
        filter.getItems().addAll((Object[]) TransactionType.values());
        filter.setValue("All types");

        TableView<Transaction> table = new TableView<>();
        table.getColumns().add(column("Date", 120, t -> t.getDate().format(DATE)));
        table.getColumns().add(column("Time", 90, t -> t.getTime().format(TIME)));
        table.getColumns().add(column("Type", 110, t -> t.getType().toString()));
        table.getColumns().add(column("Amount", 130, t -> Money.format(t.getAmount())));
        table.getColumns().add(column("Balance after", 140, t -> Money.format(t.getBalanceAfter())));
        table.getColumns().add(column("Note", 260, Transaction::getNote));
        table.setPlaceholder(new Label("No transactions"));
        VBox.setVgrow(table, Priority.ALWAYS);

        Label message = new Label();
        message.getStyleClass().add("error");

        Runnable reload = () -> {
            TransactionType type = filter.getValue() instanceof TransactionType t ? t : null;
            Result<List<Transaction>> result = loader.apply(type);
            if (result.isSuccess()) {
                table.setItems(FXCollections.observableArrayList(result.getData()));
                message.setText("");
            } else {
                message.setText(result.getMessage());
            }
        };
        filter.setOnAction(e -> reload.run());
        reload.run();

        VBox root = new VBox(12, title, new HBox(10, new Label("Show:"), filter), table, message);
        root.setPadding(new Insets(18));

        Stage stage = new Stage();
        stage.setTitle("Transaction history");
        Scene scene = new Scene(root, 860, 520);
        scene.getStylesheets().add(getClass().getResource("/bank.css").toExternalForm());
        stage.setScene(scene);
        stage.show();
    }

    private static TableColumn<Transaction, String> column(String name, double width,
                                                           Function<Transaction, String> value) {
        TableColumn<Transaction, String> c = new TableColumn<>(name);
        c.setPrefWidth(width);
        c.setCellValueFactory(cell -> new SimpleStringProperty(value.apply(cell.getValue())));
        return c;
    }
}