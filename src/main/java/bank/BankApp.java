package bank;

import bank.dao.Database;
import bank.view.ViewNavigator;
import javafx.application.Application;
import javafx.stage.Stage;

/** JavaFX entry point: opens the database, loads sample data on first run, shows the login screen. */
public class BankApp extends Application {
    @Override
    public void start(Stage stage) {
        String path = System.getProperty("bank.db", "./data/bankdb");
        AppContext ctx = new AppContext(Database.file(path));
        if (SeedData.seedIfEmpty(ctx)) {
            System.out.println("Sample data loaded (see README for the demo logins).");
        }
        new ViewNavigator(stage, ctx).showLogin();
    }
}