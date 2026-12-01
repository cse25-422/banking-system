package bank.dao;

/** Unchecked wrapper for SQL failures so higher layers do not depend on java.sql. */
public class DataAccessException extends RuntimeException {
    public DataAccessException(String message, Throwable cause) {
        super(message, cause);
    }

    public DataAccessException(String message) {
        super(message);
    }
}
