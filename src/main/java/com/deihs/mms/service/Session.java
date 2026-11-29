package com.deihs.mms.service;

import com.deihs.mms.model.User;

/**
 * Holds the signed-in user for the lifetime of the desktop client.
 */
public final class Session {

    private static User current;
    private static volatile long lastActivityMs = System.currentTimeMillis();

    private Session() {
    }

    public static void set(User user) {
        current = user;
        touch();
    }

    public static User get() {
        if (current == null) {
            throw new IllegalStateException("No active session");
        }
        return current;
    }

    public static boolean isLoggedIn() {
        return current != null;
    }

    public static void touch() {
        lastActivityMs = System.currentTimeMillis();
    }

    public static long lastActivityMs() {
        return lastActivityMs;
    }

    public static void clear() {
        current = null;
        lastActivityMs = System.currentTimeMillis();
    }
}
