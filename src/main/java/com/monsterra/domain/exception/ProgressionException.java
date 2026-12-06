package com.monsterra.domain.exception;

/**
 * Thrown when an illegal progression or ascension operation is attempted.
 */
public class ProgressionException extends GameException {
    public ProgressionException(String message) {
        super(message);
    }

    public ProgressionException(String message, Throwable cause) {
        super(message, cause);
    }
}
