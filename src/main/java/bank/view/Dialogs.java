package bank.view;

import java.util.Optional;
import javafx.geometry.Insets;
import javafx.scene.control.Alert;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;

/** Small reusable pop-ups. Boundary code only: they collect text and show messages. */
final class Dialogs {
    private Dialogs() { }

    record AmountInput(String amount, String note) { }

    static void info(String title, String message) {
        show(Alert.AlertType.INFORMATION, title, message);
    }

    static void error(String title, String message) {
        show(Alert.AlertType.ERROR, title, message);
    }

    private static void show(Alert.AlertType type, String title, String message) {
        Alert alert = new Alert(type, message, ButtonType.OK);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.showAndWait();
    }

    /** Asks for an amount (and optionally a note) for the given account. */
    static Optional<AmountInput> askAmount(String title, String header, boolean withNote) {
        Dialog<AmountInput> dialog = new Dialog<>();
        dialog.setTitle(title);
        dialog.setHeaderText(header);
        dialog.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);

        TextField amount = new TextField();
        amount.setPromptText("e.g. 250.00");
        TextField note = new TextField();
        note.setPromptText("optional");

        GridPane grid = new GridPane();
        grid.setHgap(10);
        grid.setVgap(10);
        grid.setPadding(new Insets(16));
        grid.add(new Label("Amount (BWP)"), 0, 0);
        grid.add(amount, 1, 0);
        if (withNote) {
            grid.add(new Label("Note"), 0, 1);
            grid.add(note, 1, 1);
        }
        dialog.getDialogPane().setContent(grid);
        dialog.setResultConverter(b -> b == ButtonType.OK ? new AmountInput(amount.getText(), note.getText()) : null);
        return dialog.showAndWait();
    }
}