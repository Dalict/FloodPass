package com.dalict.floodpass;

import org.bukkit.plugin.java.JavaPlugin;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Self-healing for language files: the bundled file is the template, the disk
 * file is the owner's data. On every enable and reload the key sets are
 * compared and missing keys (with their template comments) are appended.
 *
 * <p>Design goal: when an update ships new message keys, owners receive them
 * without touching anything, while their own translations survive untouched.
 * The pass is append-only - existing values, comments, order and blank lines
 * are never rewritten - so no backup is made, and even if a write failed
 * mid-way, the runtime fallback chain (disk file, bundled same language,
 * bundled English) keeps every message working.</p>
 *
 * <p>Counterpart of {@link ConfigSelfHealer}, which covers config.yml with a
 * full structure check plus value migration. Language files carry nothing to
 * migrate - their values ARE the user data - so this pass only appends
 * missing structure. Custom languages (not among the bundled ones) have no
 * template to diff against and are never touched; they work through the
 * fallback chain.</p>
 */
final class LanguageSelfHealer {

    /**
     * Matches a key line ("key:" or "key: value"). Language files are flat.
     * The optional value part is part of the pattern because {@code matches()}
     * requires the whole line to match.
     */
    private static final Pattern KEY_LINE = Pattern.compile("^\\s*([A-Za-z0-9_-]+)\\s*:(?:[ \\t]+.*)?$");

    private LanguageSelfHealer() {
    }

    /**
     * Checks and, if needed, completes a single language file.
     *
     * <p>Idempotent: when the key sets match, the method returns without any
     * disk access.</p>
     *
     * @param plugin the owning plugin
     * @param lang   the language code whose disk file should be refreshed
     */
    static void refresh(JavaPlugin plugin, String lang) {
        File file = languageFile(plugin, lang);
        if (!file.exists()) {
            // Missing file: just extracted in full from the jar, already complete
            return;
        }
        String template = readBundledText(plugin, lang);
        if (template == null) {
            // Template unreadable (resource missing): skip the pass; the
            // runtime fallback chain keeps every message working
            return;
        }
        String disk = readText(file);
        if (disk == null) {
            plugin.getLogger().warning("Could not read lang/" + file.getName() + "; refresh skipped.");
            return;
        }

        // Step 1: parse the template - one insert chunk per key (the comment
        // lines directly above the key, plus the key line itself)
        Map<String, List<String>> chunks = new LinkedHashMap<String, List<String>>();
        parseChunks(template, chunks);
        if (chunks.isEmpty()) {
            return; // Broken template without any keys: give up
        }

        // Step 2: collect the keys present on disk (comment lines skipped)
        Set<String> present = collectKeys(disk);

        // Step 3: find missing keys in template order
        List<String> missing = new ArrayList<String>();
        for (String key : chunks.keySet()) {
            if (!present.contains(key)) {
                missing.add(key);
            }
        }
        if (missing.isEmpty()) {
            return; // Key sets match: nothing to do
        }

        // Step 4: merge and write. Append-only merge: the original lines are
        // never rewritten, so the worst case of a failed write is a garbled
        // disk file - which the fallback chain renders harmless.
        String merged = insertMissing(disk, chunks, missing);
        try {
            Files.write(file.toPath(), merged.getBytes(StandardCharsets.UTF_8));
        } catch (IOException error) {
            plugin.getLogger().warning("Could not write lang/" + file.getName() + ": " + error);
            return;
        }
        plugin.getLogger().info("Language file lang/" + file.getName() + " updated: added "
                + missing.size() + " missing key(s) from the bundled template.");
    }

    /**
     * Parses the template: records an insert chunk for every key. A chunk is
     * the contiguous comment block directly above the key plus the key line.
     * Blank lines cut the block off, so file-header comments are never
     * attached to the first key.
     */
    private static void parseChunks(String template, Map<String, List<String>> chunks) {
        List<String> pendingComments = new ArrayList<String>();
        for (String line : template.replace("\r\n", "\n").split("\n", -1)) {
            String trimmed = line.trim();
            if (trimmed.startsWith("#")) {
                pendingComments.add(line);
                continue;
            }
            Matcher matcher = KEY_LINE.matcher(line);
            if (matcher.matches()) {
                List<String> chunk = new ArrayList<String>(pendingComments);
                chunk.add(line);
                chunks.put(matcher.group(1), chunk);
            }
            // Key lines, blank lines and anything else end the pending block
            pendingComments.clear();
        }
    }

    /** Collects the key names present in a text (comment and blank lines skipped). */
    private static Set<String> collectKeys(String text) {
        Set<String> keys = new LinkedHashSet<String>();
        for (String line : text.replace("\r\n", "\n").split("\n", -1)) {
            String trimmed = line.trim();
            if (trimmed.isEmpty() || trimmed.startsWith("#")) {
                continue;
            }
            Matcher matcher = KEY_LINE.matcher(line);
            if (matcher.matches()) {
                keys.add(matcher.group(1));
            }
        }
        return keys;
    }

    /**
     * Inserts the missing keys into the disk text. Each key is placed after
     * the nearest preceding template key that exists on disk (the anchor), so
     * groups keep their template-relative order; when no anchor exists the
     * chunk is appended at the end. Existing lines are never modified.
     */
    private static String insertMissing(String disk, Map<String, List<String>> chunks,
                                        List<String> missing) {
        List<String> lines = new ArrayList<String>(
                Arrays.asList(disk.replace("\r\n", "\n").split("\n", -1)));

        // Key name -> line index; every insertion shifts later lines, so the
        // map is rebuilt after each insert (files are tiny, this is free)
        Map<String, Integer> lineOfKey = scanKeyLines(lines);
        Set<String> present = new LinkedHashSet<String>(lineOfKey.keySet());
        List<String> templateOrder = new ArrayList<String>(chunks.keySet());

        for (String key : missing) {
            // Anchor: the nearest preceding template key already on disk.
            // Previously missing keys are inserted first (template order) and
            // added to the set, so a valid anchor is always found or the
            // chunk falls through to the end-of-file fallback below
            String anchor = null;
            for (int i = templateOrder.indexOf(key) - 1; i >= 0; i--) {
                String candidate = templateOrder.get(i);
                if (present.contains(candidate)) {
                    anchor = candidate;
                    break;
                }
            }

            List<String> chunk = chunks.get(key);
            if (anchor == null) {
                lines.addAll(chunk);
            } else {
                int index = lineOfKey.get(anchor);
                List<String> insert = new ArrayList<String>(chunk);
                // A comment-led chunk gets a blank line in front so the new
                // group keeps the spacing of the template
                if (!insert.isEmpty() && insert.get(0).trim().startsWith("#")) {
                    insert.add(0, "");
                }
                lines.addAll(index + 1, insert);
            }
            present.add(key);
            lineOfKey = scanKeyLines(lines);
        }

        StringBuilder builder = new StringBuilder();
        for (String line : lines) {
            builder.append(line).append('\n');
        }
        String joined = builder.toString();
        while (joined.length() > 1 && joined.endsWith("\n\n")) {
            joined = joined.substring(0, joined.length() - 1);
        }
        return joined;
    }

    /** Maps key names to line indexes (comment and blank lines skipped). */
    private static Map<String, Integer> scanKeyLines(List<String> lines) {
        Map<String, Integer> map = new HashMap<String, Integer>();
        for (int i = 0; i < lines.size(); i++) {
            String trimmed = lines.get(i).trim();
            if (trimmed.isEmpty() || trimmed.startsWith("#")) {
                continue;
            }
            Matcher matcher = KEY_LINE.matcher(lines.get(i));
            if (matcher.matches()) {
                map.put(matcher.group(1), i);
            }
        }
        return map;
    }

    /** Reads a bundled language template as UTF-8 text; null when absent. */
    private static String readBundledText(JavaPlugin plugin, String lang) {
        InputStream stream = plugin.getResource("lang/messages_" + lang + ".yml");
        if (stream == null) {
            return null;
        }
        try {
            ByteArrayOutputStream buffer = new ByteArrayOutputStream();
            byte[] chunk = new byte[4096];
            int read;
            while ((read = stream.read(chunk)) != -1) {
                buffer.write(chunk, 0, read);
            }
            return new String(buffer.toByteArray(), StandardCharsets.UTF_8);
        } catch (IOException error) {
            return null;
        } finally {
            try {
                stream.close();
            } catch (IOException ignored) {
                // Closing a resource stream is best-effort only
            }
        }
    }

    private static String readText(File file) {
        try {
            return new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8);
        } catch (IOException error) {
            return null;
        }
    }

    /** Language file path, same rule as {@link Messages#fileFor}. */
    private static File languageFile(JavaPlugin plugin, String lang) {
        return new File(new File(plugin.getDataFolder(), "lang"), "messages_" + lang + ".yml");
    }
}
