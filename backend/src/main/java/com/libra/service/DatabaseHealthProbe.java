package com.libra.service;

/**
 * Contract for checking MongoDB connectivity without exposing sensitive connection details.
 */
public interface DatabaseHealthProbe {

    DatabaseHealthResult checkDatabaseHealth();

    record DatabaseHealthResult(boolean reachable, String message) {
        public static DatabaseHealthResult up(String message) {
            return new DatabaseHealthResult(true, message);
        }

        public static DatabaseHealthResult down(String message) {
            return new DatabaseHealthResult(false, message);
        }
    }
}
