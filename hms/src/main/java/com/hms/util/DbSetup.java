package com.hms.util;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Properties;

public class DbSetup {
    private static final Properties properties = new Properties();

    static {
        try (InputStream input = DbSetup.class.getClassLoader().getResourceAsStream("application.properties")) {
            if (input != null) {
                properties.load(input);
            } else {
                throw new IllegalStateException("application.properties not found in classpath");
            }
        } catch (IOException e) {
            throw new RuntimeException("Failed to load properties", e);
        }
    }

    public static void runSchemaAndSeed() {
        String dbUrl = properties.getProperty("db.url");
        String adminUrl = dbUrl.replace("/hms", "/");
        String user = properties.getProperty("db.user");
        String password = properties.getProperty("db.password");

        executeSqlResource(adminUrl, user, password, "schema.sql");
        executeSqlResource(dbUrl, user, password, "seed.sql");
    }

    private static void executeSqlResource(String url, String user, String password, String resourceName) {
        String sql = readResource(resourceName);
        // Split on semicolons, keep it simple (no procedure blocks in our scripts)
        String[] statements = sql.split(";\\s*\n");
        try (Connection conn = DriverManager.getConnection(url, user, password); Statement st = conn.createStatement()) {
            for (String s : statements) {
                String trimmed = s.trim();
                if (trimmed.isEmpty()) continue;
                st.execute(trimmed);
            }
        } catch (SQLException e) {
            throw new RuntimeException("Failed executing " + resourceName + ": " + e.getMessage(), e);
        }
    }

    private static String readResource(String name) {
        try (InputStream in = DbSetup.class.getClassLoader().getResourceAsStream(name)) {
            if (in == null) throw new IllegalStateException(name + " not found");
            try (BufferedReader br = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
                StringBuilder sb = new StringBuilder();
                String line;
                while ((line = br.readLine()) != null) {
                    sb.append(line).append('\n');
                }
                return sb.toString();
            }
        } catch (IOException e) {
            throw new RuntimeException("Failed reading resource " + name, e);
        }
    }
}


