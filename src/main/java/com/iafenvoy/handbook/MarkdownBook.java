package com.iafenvoy.handbook;

import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;

import java.io.BufferedReader;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * A book is a directory containing an index and sibling Markdown files.
 */
public record MarkdownBook(Identifier root, String title, List<Chapter> chapters) {
    private static final Pattern LINK = Pattern.compile("^- \\[([^]]+)]\\(([a-z0-9_-]+\\.md)\\)$");

    public record Chapter(String title, List<String> sections) {
        public List<String> matching(String query) {
            if (query.isEmpty() || this.title.toLowerCase(Locale.ROOT).contains(query)) return this.sections;
            return this.sections.stream().filter(s -> s.toLowerCase(Locale.ROOT).contains(query)).toList();
        }
    }

    private static String read(ResourceManager resources, Identifier id) throws IOException {
        try (BufferedReader in = resources.openAsReader(id)) {
            return String.join("\n", in.lines().toList()).strip();
        }
    }

    public static MarkdownBook load(ResourceManager resources, Identifier root) throws IOException {
        String title = null;
        ArrayList<Chapter> chapters = new ArrayList<>();
        for (String line : read(resources, root.withSuffix("/index.md")).split("\n")) {
            if (line.startsWith("# ")) {
                title = line.substring(2).strip();
                continue;
            }
            if (line.isBlank()) continue;
            Matcher link = LINK.matcher(line.strip());
            if (!link.matches()) throw new IOException("Invalid chapter link: " + line);
            String md = read(resources, root.withSuffix("/" + link.group(2)));
            if (md.isBlank()) throw new IOException("Empty chapter: " + link.group(2));
            chapters.add(new Chapter(link.group(1), List.of(md.split("(?m)(?=^## )"))));
        }
        if (title == null || title.isEmpty() || chapters.isEmpty()) throw new IOException("Incomplete book: " + root);
        return new MarkdownBook(root, title, List.copyOf(chapters));
    }
}
