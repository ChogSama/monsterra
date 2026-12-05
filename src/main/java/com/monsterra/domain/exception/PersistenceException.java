package com.monsterra.domain.exception;

/**
 * Exception thrown when saving, loading, or validating persistent game data fails.
 */
public class PersistenceException extends GameException {
    public PersistenceException(String message) {
        super(message);
    }

    public PersistenceException(String message, Throwable cause) {
        super(message, cause);
    }
}
