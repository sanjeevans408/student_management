package com.edusphere.sms.util;

import com.edusphere.sms.service.exception.ValidationException;

import java.util.regex.Pattern;

/**
 * Input validation and safe regex-escaping utilities.
 */
public final class ValidationUtil {

    private static final Pattern EMAIL_PATTERN =
            Pattern.compile("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");
    private static final Pattern PHONE_PATTERN =
            Pattern.compile("^[+0-9\\-()\\s]{7,20}$");
    private static final Pattern USERNAME_PATTERN =
            Pattern.compile("^[A-Za-z0-9._-]{3,40}$");
    private static final Pattern TIME_HHMM_PATTERN =
            Pattern.compile("^([01]\\d|2[0-3]):[0-5]\\d$");

    private ValidationUtil() {
    }

    public static String requireNonBlank(String value, String fieldName) {
        if (value == null || value.isBlank()) {
            throw new ValidationException(fieldName + " is required.");
        }
        return value.trim();
    }

    public static String requireValidEmail(String email, String fieldName) {
        String trimmed = requireNonBlank(email, fieldName);
        if (!EMAIL_PATTERN.matcher(trimmed).matches()) {
            throw new ValidationException(fieldName + " must be a valid email address.");
        }
        return trimmed.toLowerCase();
    }

    public static String validateOptionalPhone(String phone, String fieldName) {
        if (phone == null || phone.isBlank()) {
            return "";
        }
        String trimmed = phone.trim();
        if (!PHONE_PATTERN.matcher(trimmed).matches()) {
            throw new ValidationException(fieldName + " contains invalid characters or length.");
        }
        return trimmed;
    }

    /**
     * Validates and normalizes a required phone number.
     */
    public static String requireValidPhone(String phone, String fieldName) {
        String trimmed = requireNonBlank(phone, fieldName);
        if (!PHONE_PATTERN.matcher(trimmed).matches()) {
            throw new ValidationException(fieldName + " contains invalid characters or length.");
        }
        return trimmed;
    }

    public static String requireValidUsername(String username) {
        String trimmed = requireNonBlank(username, "Username");
        if (!USERNAME_PATTERN.matcher(trimmed).matches()) {
            throw new ValidationException("Username must be 3-40 characters (letters, digits, '.', '_', '-').");
        }
        return trimmed;
    }

    public static void requireStrongPassword(String password) {
        if (password == null || password.length() < 8) {
            throw new ValidationException("Password must be at least 8 characters long.");
        }
        boolean hasUpper = password.chars().anyMatch(Character::isUpperCase);
        boolean hasLower = password.chars().anyMatch(Character::isLowerCase);
        boolean hasDigit = password.chars().anyMatch(Character::isDigit);
        if (!hasUpper || !hasLower || !hasDigit) {
            throw new ValidationException("Password must include uppercase, lowercase, and numeric characters.");
        }
    }

    public static void requireRange(double value, double min, double max, String fieldName) {
        if (value < min || value > max) {
            throw new ValidationException(fieldName + " must be between " + min + " and " + max + ".");
        }
    }

    public static void requireValidTimeRange(String startTime, String endTime) {
        String s = requireNonBlank(startTime, "Start time");
        String e = requireNonBlank(endTime, "End time");
        if (!TIME_HHMM_PATTERN.matcher(s).matches() || !TIME_HHMM_PATTERN.matcher(e).matches()) {
            throw new ValidationException("Time must be in HH:mm (24-hour) format.");
        }
        if (s.compareTo(e) >= 0) {
            throw new ValidationException("End time must be after start time.");
        }
    }

    /**
     * Escapes user-supplied text before constructing a MongoDB regex filter
     * so special regex characters cannot cause injection or ReDoS.
     */
    public static Pattern safeCaseInsensitiveContains(String rawSearch) {
        String safe = Pattern.quote(rawSearch == null ? "" : rawSearch.trim());
        return Pattern.compile(safe, Pattern.CASE_INSENSITIVE);
    }
}
