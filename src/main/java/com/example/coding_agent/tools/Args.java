package com.example.coding_agent.tools;

import java.util.Map;

/** Reads tool arguments. Claude may send numbers as 5, 5.0 or "5": accept all. */
final class Args {

    private Args() {}

    static String str(Map<String, Object> args, String key, String defaultValue) {
        Object v = (args == null) ? null : args.get(key);
        return (v == null) ? defaultValue : v.toString();
    }

    static String required(Map<String, Object> args, String key) {
        String v = str(args, key, null);
        if (v == null || v.isBlank()) {
            throw new IllegalArgumentException("Missing required argument: " + key);
        }
        return v;
    }

    static int integer(Map<String, Object> args, String key, int defaultValue) {
        Object v = (args == null) ? null : args.get(key);
        if (v == null) return defaultValue;
        if (v instanceof Number n) return n.intValue();
        try {
            return (int) Double.parseDouble(v.toString().trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Argument '" + key + "' must be a number, got: " + v);
        }
    }

    static boolean bool(Map<String, Object> args, String key, boolean defaultValue) {
        Object v = (args == null) ? null : args.get(key);
        if (v == null) return defaultValue;
        if (v instanceof Boolean b) return b;
        return Boolean.parseBoolean(v.toString().trim());
    }
}