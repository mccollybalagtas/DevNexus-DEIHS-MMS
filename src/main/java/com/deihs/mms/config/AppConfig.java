package com.deihs.mms.config;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Properties;

/**
 * Reads db.properties from the classpath, then applies an optional
 * db.local.properties (working directory, then ~/.deihs-mms/), then any
 * -Dkey=value launch overrides. The committed file therefore ships the
 * XAMPP defaults (port 3306) while a developer or a client PC can point at
 * another server without editing tracked files:
 *
 *   java -Ddb.host=192.168.1.10 -jar deihs-mms.jar
 */
public final class AppConfig {

    private static final Properties PROPS = new Properties();
    private static String localOverride;

    static {
        loadClasspathDefaults();
        loadLocalOverride();
        applySystemOverrides();
    }

    private AppConfig() {
    }

    private static void loadClasspathDefaults() {
        try (InputStream in = AppConfig.class.getResourceAsStream("/db.properties")) {
            if (in == null) {
                throw new IllegalStateException("db.properties is missing from the classpath");
            }
            PROPS.load(in);
        } catch (IOException e) {
            throw new ExceptionInInitializerError(e);
        }
    }

    /**
     * Optional, untracked file. Keeping it out of the repo means the shipped
     * defaults stay on XAMPP's port 3306 while this machine can still use a
     * different instance.
     */
    private static void loadLocalOverride() {
        Path[] candidates = {
                Paths.get("db.local.properties"),
                Paths.get(System.getProperty("user.home"), ".deihs-mms", "db.local.properties")
        };
        for (Path candidate : candidates) {
            if (!Files.isReadable(candidate)) {
                continue;
            }
            try (InputStream in = Files.newInputStream(candidate)) {
                PROPS.load(in);
                localOverride = candidate.toAbsolutePath().toString();
            } catch (IOException e) {
                throw new ExceptionInInitializerError(e);
            }
            return;
        }
    }

    private static void applySystemOverrides() {
        for (String key : PROPS.stringPropertyNames()) {
            String override = System.getProperty(key);
            if (override != null) {
                PROPS.setProperty(key, override);
            }
        }
    }

    /** Path of the local override file in use, or null when there is none. */
    public static String localOverride() {
        return localOverride;
    }

    public static String get(String key) {
        String sys = System.getProperty(key);
        return sys != null ? sys : PROPS.getProperty(key);
    }

    public static String get(String key, String fallback) {
        String sys = System.getProperty(key);
        if (sys != null) return sys;
        return PROPS.getProperty(key, fallback);
    }

    public static int getInt(String key, int fallback) {
        String sys = System.getProperty(key);
        String raw = sys != null ? sys : PROPS.getProperty(key);
        if (raw == null) return fallback;
        try {
            return Integer.parseInt(raw.trim());
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    public static boolean getBoolean(String key, boolean fallback) {
        String sys = System.getProperty(key);
        String v = sys != null ? sys : PROPS.getProperty(key);
        if (v == null) return fallback;
        v = v.trim().toLowerCase();
        return "1".equals(v) || "true".equals(v) || "yes".equals(v) || "on".equals(v);
    }

    public static boolean isDevMode() {
        return getBoolean("app.devMode", false);
    }

    public static String jdbcUrl() {
        String host = get("db.host", "localhost");
        int port = getInt("db.port", 3306);
        String name = get("db.name", "deihs_mms");
        boolean ssl = getBoolean("db.ssl", false);
        return "jdbc:mysql://" + host + ":" + port + "/" + name
                + "?useSSL=" + ssl
                + "&requireSSL=" + ssl
                + "&allowPublicKeyRetrieval=true"
                + "&serverTimezone=Asia/Manila"
                + "&characterEncoding=UTF-8"
                + "&connectTimeout=5000";
    }

    /**
     * Base directory for attachment storage. Defaults to user-home/DEIHS-MMS/attachments.
     * Set attachments.dir to a shared LAN path for multi-PC access.
     */
    public static java.nio.file.Path attachmentDir() {
        String configured = get("attachments.dir", "").trim();
        if (!configured.isEmpty()) {
            return java.nio.file.Path.of(configured);
        }
        return java.nio.file.Path.of(System.getProperty("user.home"), "DEIHS-MMS", "attachments");
    }
}
