package com.rakku.zombieapocalypseutilities.core;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.BiPredicate;
import java.util.function.Function;
import java.util.regex.Pattern;

/**
 * Matches entity types against a list of text patterns. One syntax for every module:
 * <ul>
 *   <li>{@code minecraft:zombie} - one id; {@code *} matches any run of characters, so {@code iceandfire:*} is a whole
 *       namespace and {@code *} alone is everything;</li>
 *   <li>{@code @monster} - a mob category (the names of {@code MobCategory}: monster, creature, ...);</li>
 *   <li>{@code #namespace:tag} - an entity type tag;</li>
 *   <li>{@code !pattern} - exclusion; it beats every inclusion, whatever the order.</li>
 * </ul>
 * Pure Java (no Minecraft types) so JUnit can test it. A bad entry never throws: it is reported in
 * {@link #invalidEntries()} and ignored, so one typo cannot disable the rest of the list.
 */
public final class MobFilter {
    private enum Kind { ID, CATEGORY, TAG }

    private record Rule(String raw, boolean exclude, Kind kind, String arg, Pattern idPattern) {
        <T> boolean matches(T candidate, Function<T, String> id, Function<T, String> category, BiPredicate<T, String> inTag) {
            return switch (kind) {
                case ID -> idPattern.matcher(id.apply(candidate)).matches();
                case CATEGORY -> arg.equals(category.apply(candidate));
                case TAG -> inTag.test(candidate, arg);
            };
        }
    }

    /** The outcome of {@link #resolve}: the chosen items plus the entries that deserve a warning. */
    public record Result<T>(Set<T> selected, List<String> unmatchedEntries) {}

    private static final Pattern ID_TEXT = Pattern.compile("[a-z0-9_.\\-/:*]+");
    private static final Pattern CATEGORY_TEXT = Pattern.compile("[a-z_]+");
    private static final Pattern TAG_TEXT = Pattern.compile("[a-z0-9_.\\-/]+:[a-z0-9_.\\-/]+");

    private final List<Rule> rules;
    private final List<String> invalid;

    private MobFilter(List<Rule> rules, List<String> invalid) {
        this.rules = rules;
        this.invalid = invalid;
    }

    /** Parses the raw config entries (anything that is not a String is invalid). */
    public static MobFilter parse(List<?> entries) {
        List<Rule> rules = new ArrayList<>();
        List<String> invalid = new ArrayList<>();
        for (Object o : entries) {
            String raw = String.valueOf(o);
            if (!(o instanceof String text)) {
                invalid.add(raw + " (not text)");
                continue;
            }
            String s = text.trim();
            boolean exclude = s.startsWith("!");
            String body = exclude ? s.substring(1).trim() : s;
            if (body.startsWith("@") && CATEGORY_TEXT.matcher(body.substring(1)).matches()) {
                rules.add(new Rule(raw, exclude, Kind.CATEGORY, body.substring(1), null));
            } else if (body.startsWith("#") && TAG_TEXT.matcher(body.substring(1)).matches()) {
                rules.add(new Rule(raw, exclude, Kind.TAG, body.substring(1), null));
            } else if (ID_TEXT.matcher(body).matches() && (body.equals("*") || body.contains(":"))) {
                rules.add(new Rule(raw, exclude, Kind.ID, body, glob(body)));
            } else {
                invalid.add(raw + " (expected namespace:path, with optional *, or @category, or #namespace:tag, optionally after !)");
            }
        }
        return new MobFilter(List.copyOf(rules), List.copyOf(invalid));
    }

    private static Pattern glob(String text) {
        StringBuilder sb = new StringBuilder();
        for (String part : text.split("\\*", -1)) {
            if (sb.length() > 0 || text.startsWith("*")) {
                sb.append(".*");
            }
            sb.append(Pattern.quote(part));
        }
        return Pattern.compile(sb.toString());
    }

    /** Entries that were ignored because they could not be understood, each with the reason. */
    public List<String> invalidEntries() {
        return invalid;
    }

    /**
     * Picks the candidates that match at least one inclusion and no exclusion.
     * {@code unmatchedEntries} lists entries, inclusions and exclusions, that match no candidate at all (usually a typo or a
     * mod that is not installed).
     */
    public <T> Result<T> resolve(Iterable<T> candidates, Function<T, String> id, Function<T, String> category,
                                 BiPredicate<T, String> inTag) {
        Set<T> selected = new LinkedHashSet<>();
        boolean[] ruleMatched = new boolean[rules.size()];
        for (T c : candidates) {
            boolean included = false;
            boolean excluded = false;
            for (int i = 0; i < rules.size(); i++) {
                Rule r = rules.get(i);
                if (r.matches(c, id, category, inTag)) {
                    ruleMatched[i] = true;
                    if (r.exclude) {
                        excluded = true;
                    } else {
                        included = true;
                    }
                }
            }
            if (included && !excluded) {
                selected.add(c);
            }
        }
        List<String> unmatched = new ArrayList<>();
        for (int i = 0; i < rules.size(); i++) {
            if (!ruleMatched[i]) {
                unmatched.add(rules.get(i).raw);
            }
        }
        return new Result<>(Set.copyOf(selected), List.copyOf(unmatched));
    }
}
