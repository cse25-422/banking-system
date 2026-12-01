package bank.model;

import java.util.List;

/**
 * Abstraction the model uses to look accounts up without knowing about the database.
 * The JDBC AccountDAO implements it (dependency inversion).
 */
public interface AccountDirectory {
    List<Account> find(String query);
}