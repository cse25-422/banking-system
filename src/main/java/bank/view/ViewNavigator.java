package bank.view;

import bank.AppContext;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Stage;

/** Switches the screen shown in the main window. */
public class ViewNavigator {
    private final Stage stage;
    private final AppContext ctx;

    public ViewNavigator(Stage stage, AppContext ctx) {
        this.stage = stage;
        this.ctx = ctx;
    }

    public void showLogin() {
        show(new LoginView(ctx.authController, this).build(), "Banking System - Login");
    }

    public void showRegistration() {
        show(new RegistrationView(ctx.authController, this).build(), "Banking System - Register");
    }

    /** Opens the customer or staff home screen depending on who logged in. */
    public void showHome() {
        if (ctx.authController.getCurrentUser() == null) {
            showLogin();
        } else if (ctx.staffController.isStaff()) {
            show(new StaffDashboardView(ctx.authController, ctx.staffController, this).build(),
                    "Banking System - Staff");
        } else {
            show(new CustomerDashboardView(ctx.authController, ctx.accountController, this).build(),
                    "Banking System - My Accounts");
        }
    }

    private void show(Parent root, String title) {
        Scene scene = new Scene(root, 1000, 680);
        scene.getStylesheets().add(getClass().getResource("/bank.css").toExternalForm());
        stage.setTitle(title);
        stage.setScene(scene);
        stage.show();
    }
}