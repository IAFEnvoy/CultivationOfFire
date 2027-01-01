package com.iafenvoy.handbook;

import com.sighs.apricityui.dom.TextNode;
import com.sighs.apricityui.element.AUIItem;
import com.sighs.apricityui.init.Document;
import com.sighs.apricityui.init.Element;
import com.sighs.apricityui.init.Node;
import com.sighs.apricityui.util.Markdown;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Per-reader extension registry. Handlers receive data, never raw HTML from a resource pack.
 */
public final class BookMarkup {
    @FunctionalInterface
    public interface Renderer {
        Element create(Document document, String argument);
    }

    private static final Pattern TOKEN = Pattern.compile("\\{\\{([a-z][a-z0-9_-]*):([^{}\\r\\n]+)}}");
    private final Map<String, Renderer> renderers = new HashMap<>();

    public BookMarkup() {
        this.register("item", (doc, arg) -> {
            Identifier id = Identifier.tryParse(arg);
            if (id == null) return null;
            Optional<Item> item = BuiltInRegistries.ITEM.getOptional(id);
            if (item.isEmpty()) return null;
            AUIItem node = new AUIItem(doc);
            node.setClassName("book-item");
            node.setAttribute("interactive", "tooltip");
            node.setIngredientStack(item.get().getDefaultInstance());
            return node;
        });
    }

    public BookMarkup register(String name, Renderer renderer) {
        if (!name.matches("[a-z][a-z0-9_-]*")) throw new IllegalArgumentException(name);
        this.renderers.put(name, Objects.requireNonNull(renderer));
        return this;
    }

    Element parse(Document doc, String markdown) {
        Element container = doc.createElement("div");
        container.setInnerHTML(Markdown.renderSafe(markdown));
        return container;
    }

    void decorate(Document doc, Element root) {
        if (root.tagName.equalsIgnoreCase("code") || root.tagName.equalsIgnoreCase("pre")) return;
        for (Node node : root.getChildNodes()) {
            if (node instanceof Element child) {
                this.decorate(doc, child);
            } else if (node instanceof TextNode text) {
                String raw = text.getTextContent();
                Matcher match = TOKEN.matcher(raw);
                // AUI insertBefore accepts elements, so replace this text with one inline wrapper.
                Element wrapper = null;
                int end = 0;
                while (match.find()) {
                    Renderer handler = this.renderers.get(match.group(1));
                    if (handler == null) continue;
                    Element rendered = handler.create(doc, match.group(2).strip());
                    if (rendered == null) continue;
                    if (wrapper == null) wrapper = doc.createElement("span");
                    wrapper.appendChild(doc.createTextNode(raw.substring(end, match.start())));
                    wrapper.appendChild(rendered);
                    end = match.end();
                }
                if (wrapper != null) {
                    wrapper.appendChild(doc.createTextNode(raw.substring(end)));
                    doc.getTree().replaceChild(root, wrapper, text);
                }
            }
        }
    }
}