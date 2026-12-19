package me.rexsystems.rexMinions.logic;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Set;

/** Upgrade ids a minion owns, stored as a comma separated list. */
public final class UpgradeSet {

    private UpgradeSet() {
    }

    public static Set<String> parse(String raw) {
        Set<String> out = new LinkedHashSet<>();
        if (raw == null || raw.isBlank()) {
            return out;
        }
        for (String part : raw.split(",")) {
            String id = clean(part);
            if (!id.isEmpty()) {
                out.add(id);
            }
        }
        return out;
    }

    public static String write(Collection<String> ids) {
        if (ids == null || ids.isEmpty()) {
            return "";
        }
        StringBuilder out = new StringBuilder();
        for (String id : ids) {
            String clean = clean(id);
            if (clean.isEmpty()) {
                continue;
            }
            if (!out.isEmpty()) {
                out.append(',');
            }
            out.append(clean);
        }
        return out.toString();
    }

    public static String clean(String id) {
        if (id == null) {
            return "";
        }
        String value = id.trim().toLowerCase(Locale.ROOT);
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if ((c >= 'a' && c <= 'z') || (c >= '0' && c <= '9') || c == '-' || c == '_') {
                out.append(c);
            }
        }
        return out.toString();
    }
}
