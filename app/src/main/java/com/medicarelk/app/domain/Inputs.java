package com.medicarelk.app.domain;

import java.util.Locale;
import java.util.regex.Pattern;

public final class Inputs {
    private static final Pattern EMAIL = Pattern.compile("[a-z0-9.!#$%&'*+/=?^_`{|}~-]+@[a-z0-9](?:[a-z0-9-]*[a-z0-9])?(?:\\.[a-z0-9](?:[a-z0-9-]*[a-z0-9])?)+");
    private Inputs() {}

    public static String email(String raw) {
        String value = raw.trim().toLowerCase(Locale.ROOT);
        if (value.isEmpty()) return null;
        if (value.length() > 254 || !EMAIL.matcher(value).matches()) throw new Invalid("Enter a valid email address.");
        return value;
    }

    public static String phone(String raw) {
        String value = raw.trim().replaceAll("[\\s()\\-]", "");
        if (value.isEmpty()) return null;
        if (value.startsWith("0094")) value = value.substring(4);
        else if (value.startsWith("+94")) value = value.substring(3);
        else if (value.length() == 11 && value.startsWith("94")) value = value.substring(2);
        else if (value.startsWith("0")) value = value.substring(1);
        if (!value.matches("[1-9][0-9]{8}")) throw new Invalid("Enter a valid Sri Lankan phone number.");
        return "+94" + value;
    }

    public static String identifier(String value) {
        return value.contains("@") ? email(value) : phone(value);
    }

    public static String required(String raw, String label, int max) {
        String value = raw.trim();
        if (value.isEmpty()) throw new Invalid("Enter " + label + ".");
        if (value.length() > max) throw new Invalid("Use at most " + max + " characters for " + label + ".");
        return value;
    }

    public static void password(String value, String confirm) {
        if (value.length() < 8 || value.length() > 128 || value.chars().noneMatch(Character::isLetter)
                || value.chars().noneMatch(Character::isDigit)) {
            throw new Invalid("Use 8–128 characters with a letter and a number.");
        }
        if (!value.equals(confirm)) throw new Invalid("Your passwords do not match.");
    }

    public static class Invalid extends RuntimeException {
        public Invalid(String message) { super(message); }
    }
}
