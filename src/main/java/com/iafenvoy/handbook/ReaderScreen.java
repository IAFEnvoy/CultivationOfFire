package com.iafenvoy.handbook;

import com.mojang.logging.LogUtils;
import com.sighs.apricityui.dom.TextNode;
import com.sighs.apricityui.init.Document;
import com.sighs.apricityui.init.Element;
import com.sighs.apricityui.init.Node;
import com.sighs.apricityui.screen.ApricityScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.NonNull;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * AUI host for any resource-pack book. Item recognition stays with the caller.
 */
public final class ReaderScreen extends ApricityScreen {
    private record Page(String title, String html, int chapter, List<Integer> links) {
    }

    private record Mark(int chapter, int offset) {
    }

    private record Turn(int from, int to, long start, boolean cover) {
    }

    private static final Map<Identifier, Mark> MARKS = new HashMap<>();
    private final int theme;
    private final boolean soft;
    private final MarkdownBook book;
    private final BookMarkup markup;
    private final List<Page> pages = new ArrayList<>();
    private final Map<Integer, Integer> starts = new HashMap<>();
    private Document bound;
    private int spread, layoutWidth, layoutHeight;
    private Turn turn;
    private boolean failed;
    private Mark restore;

    public ReaderScreen(MarkdownBook book) {
        this(book, new BookMarkup());
    }

    public ReaderScreen(MarkdownBook book, BookMarkup markup) {
        this(book, markup, 0, false);
    }

    public ReaderScreen(MarkdownBook book, BookMarkup markup, int theme, boolean soft) {
        super("handbook/reader.html");
        this.theme = Math.clamp(theme, 0, 3);
        this.soft = soft;
        this.setShowDefaultBackground(true);
        this.book = book;
        this.markup = markup;
        this.restore = MARKS.get(book.root());
    }

    private Element el(String id) {
        Element node = this.bound.getElementById(id);
        if (node == null) throw new IllegalStateException("Missing reader element " + id);
        return node;
    }

    private static String label(String key) {
        return I18n.get("handbook.reader." + key);
    }

    @Override
    protected void init() {
        try {
            super.init();
            this.bind();
        } catch (RuntimeException | LinkageError ex) {
            this.fail(ex);
        }
    }

    public static void reportFailure() {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player != null) player.sendSystemMessage(Component.translatable("handbook.reader.failed"));
    }

    private void fail(Throwable ex) {
        if (this.failed) return;
        this.failed = true;
        reportFailure();
        LogUtils.getLogger().warn("Markdown reader unavailable", ex);
    }

    private void bind() {
        Document doc = this.getLinkedDocument();
        if (doc == null) throw new IllegalStateException("AUI document unavailable");
        if (this.bound == doc) return;
        if (this.bound != null) this.restore = this.mark();
        this.bound = doc;
        this.layoutWidth = this.layoutHeight = 0;
        this.turn = null;
        this.action("contents", label("bookmark"), () -> this.go(2));
        this.el("contents").setAttribute("title", label("contents"));
        this.action("prev", "‹", () -> this.go(this.spread - 1));
        this.action("next", "›", () -> this.go(this.spread + 1));
        this.action("cover", this.book.title(), () -> this.go(1));
        Element emboss = this.bound.createElement("img");
        emboss.setAttribute("src", "flame.png");
        emboss.setClassName("cover-emboss");
        this.el("cover").appendChild(emboss);
        this.el("reader").setClassName("theme" + this.theme);
        this.draw();
    }

    private void action(String id, String title, Runnable action) {
        Element element = this.el(id);
        element.setTextContent(title);
        element.addEventListener("click", e -> {
            try {
                action.run();
            } catch (RuntimeException | LinkageError ex) {
                this.fail(ex);
            }
        });
    }

    private void html(Element target, String html) {
        target.setInnerHTML(html);
        this.markup.decorate(this.bound, target);
    }

    private List<String> blocks(String markdown) {
        Element parsed = this.markup.parse(this.bound, markdown);
        ArrayList<String> blocks = new ArrayList<>();
        for (Node node : parsed.getChildNodes()) {
            if (node instanceof Element e) {
                if (e.tagName.equalsIgnoreCase("ol") || e.tagName.equalsIgnoreCase("ul")) {
                    boolean ordered = e.tagName.equalsIgnoreCase("ol");
                    int ordinal = 1;
                    try {
                        ordinal = Integer.parseInt(e.getAttribute("start"));
                    } catch (NumberFormatException ignored) {
                    }
                    for (Element li : e.getChildren()) {
                        String open = ordered ? "<ol start='" + ordinal++ + "'>" : "<ul>";
                        blocks.add(open + li.getOuterHTML() + (ordered ? "</ol>" : "</ul>"));
                    }
                } else blocks.add(e.getOuterHTML());
            }
        }
        return blocks;
    }

    private static String escape(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    private record Fragment(String open, String close, String text, List<Fragment> children) {
        int length() {
            if (this.text != null) return this.text.codePointCount(0, this.text.length());
            if (this.children.isEmpty()) return 1;
            return this.children.stream().mapToInt(Fragment::length).sum();
        }

        String slice(int start, int end) {
            if (start >= end) return "";
            if (this.text != null)
                return escape(this.text.substring(this.text.offsetByCodePoints(0, start), this.text.offsetByCodePoints(0, end)));
            if (this.children.isEmpty()) return this.open;
            StringBuilder result = new StringBuilder(this.open);
            int pos = 0;
            for (Fragment child : this.children) {
                int span = child.length();
                if (end > pos && start < pos + span)
                    result.append(child.slice(Math.max(0, start - pos), Math.min(span, end - pos)));
                pos += span;
            }
            return result.append(this.close).toString();
        }
    }

    private Fragment fragment(Node node) {
        if (!(node instanceof Element element)) return new Fragment("", "", node.getTextContent(), List.of());
        String outer = element.getOuterHTML();
        int end = outer.lastIndexOf("</");
        int tag = outer.indexOf('>');
        if (element.getChildNodes().isEmpty() || tag < 0 || end <= tag)
            return new Fragment(outer, "", null, List.of());
        // A registered inline token occupies one position, so an item is never split.
        ArrayList<Fragment> children = new ArrayList<>();
        for (Node child : element.getChildNodes()) {
            if (child instanceof TextNode text) {
                for (String part : text.getTextContent().split("(?=\\{\\{)|(?<=}})")) {
                    if (part.matches("\\{\\{[a-z][a-z0-9_-]*:[^{}]+}}"))
                        children.add(new Fragment(escape(part), "", null, List.of()));
                    else children.add(new Fragment("", "", part, List.of()));
                }
            } else children.add(this.fragment(child));
        }
        return new Fragment(outer.substring(0, tag + 1), outer.substring(end), null, children);
    }

    private List<String> splitOversize(String block, int budget) {
        if (this.fits(block, budget)) return List.of(block);
        Element container = this.bound.createElement("div");
        container.setInnerHTML(block);
        Element element = container.getFirstElementChild();
        if (element == null) return List.of(block);
        Fragment fragment = this.fragment(element);
        ArrayList<String> slices = new ArrayList<>();
        int length = fragment.length();
        for (int start = 0; start < length; ) {
            int low = start + 1, high = length;
            while (low < high) {
                int mid = (low + high + 1) >>> 1;
                if (this.fits(fragment.slice(start, mid), budget)) low = mid;
                else high = mid - 1;
            }
            slices.add(fragment.slice(start, low));
            start = low;
        }
        return slices.isEmpty() ? List.of(block) : slices;
    }

    private boolean fits(String probe, int height) {
        Element box = this.el("measureBody");
        this.html(box, probe);
        return box.getOffsetHeight() <= height;
    }

    private void paginate(int w, int h) {
        this.turn = null;
        this.el("leaf").setInlineStyleProperty("display", "none");
        if (this.restore == null && this.layoutWidth != 0) this.restore = this.mark();
        this.layoutWidth = w;
        this.layoutHeight = h;
        this.pages.clear();
        this.starts.clear();
        this.pages.add(null);
        this.pages.add(null);
        this.pages.add(new Page("", "", -1, List.of()));
        this.pages.add(new Page(this.book.title(), "", -1, List.of()));
        ArrayList<Integer> matching = new ArrayList<>();
        for (int i = 0; i < this.book.chapters().size(); i++)
            if (!this.book.chapters().get(i).sections().isEmpty()) matching.add(i);
        // Reserve contents spreads before laying out chapter pages.
        int contentsPerPage = Math.max(1, (h - 32) / 15);
        for (int i = 0; i < Math.max(1, matching.size()); i += contentsPerPage) {
            this.pages.add(new Page(label("contents"), "", -1,
                    List.copyOf(matching.subList(i, Math.min(i + contentsPerPage, matching.size())))));
        }
        if (this.pages.size() % 2 != 0) this.pages.add(new Page("", "", -1, List.of()));
        // Reserve one spread per unread chapter. Links resolve starts at click time.
        for (int chapter : matching) {
            this.starts.put(chapter, this.pages.size() / 2);
            Page pending = new Page("", null, chapter, List.of());
            this.pages.add(pending);
            this.pages.add(pending);
        }
        if (this.restore != null) {
            Integer start = this.starts.get(this.restore.chapter());
            if (start != null) {
                this.expandChapter(start);
                int end = start;
                while (end + 1 < this.pages.size() / 2 && this.pages.get((end + 1) * 2).chapter() == this.restore.chapter())
                    end++;
                this.spread = Math.min(end, start + this.restore.offset());
            }
            this.restore = null;
        }
        this.spread = Math.clamp(this.spread, 0, this.pages.size() / 2 - 1);
        this.draw();
    }

    /**
     * Returns the number of extra spreads inserted before subsequent chapters.
     */
    private int expandChapter(int start) {
        Page pending = this.pages.get(start * 2);
        if (pending == null || pending.html() != null) return 0;
        int chapter = pending.chapter();
        ArrayList<Page> fittedPages = new ArrayList<>();
        Element probe = this.el("measure");
        probe.setInlineStyleProperty("width", this.layoutWidth + "px");
        probe.setInlineStyleProperty("display", "block");
        int budget = Math.max(12, this.layoutHeight - 43);
        try {

            MarkdownBook.Chapter volume = this.book.chapters().get(chapter);
            for (String section : volume.sections()) {
                List<String> source = this.blocks(section).stream().flatMap(block -> this.splitOversize(block, budget).stream()).toList();
                List<String> fitted = PageLayout.split(source, candidate -> this.fits(candidate, budget));
                for (String body : fitted) fittedPages.add(new Page(volume.title(), body, chapter, List.of()));
            }
            if (fittedPages.isEmpty()) fittedPages.add(new Page(volume.title(), "", chapter, List.of()));
            if (fittedPages.size() % 2 != 0) fittedPages.add(new Page("", "", chapter, List.of()));
        } finally {
            this.el("measureBody").setInnerHTML("");
            probe.setInlineStyleProperty("display", "none");
        }
        int extra = fittedPages.size() / 2 - 1;
        this.pages.subList(start * 2, start * 2 + 2).clear();
        this.pages.addAll(start * 2, fittedPages);
        this.starts.replaceAll((key, pos) -> pos > start ? pos + extra : pos);
        return extra;
    }

    private void fill(String side, int index) {
        Element host = this.el(side);
        Element head = this.el(side + "Title");
        Element body = this.el(side + "Body");
        Page page = index < this.pages.size() ? this.pages.get(index) : null;
        host.setClassName("page" + (index == 2 ? " lining" : "") + (index == 3 ? " title-page" : ""));
        head.setTextContent(page == null ? "" : page.title());
        body.setInnerHTML("");
        body.setScrollTop(0);
        if (page == null) return;
        if (index == 3) {
            Element link = this.bound.createElement("div");
            link.setClassName("contents-link");
            link.setTextContent(label("contents") + " ›");
            link.addEventListener("click", e -> this.go(2));
            body.appendChild(link);
        } else if (!page.links().isEmpty()) {
            for (int chapter : page.links()) {
                Element link = this.bound.createElement("div");
                link.setClassName("contents-link");
                link.setTextContent((chapter + 1) + "  " + this.book.chapters().get(chapter).title());
                link.addEventListener("click", e -> this.go(this.starts.getOrDefault(chapter, 2)));
                body.appendChild(link);
            }
        } else this.html(body, page.html());
    }

    private void draw() {
        this.draw(true);
    }

    private void draw(boolean refreshPages) {
        this.el("left").setInlineStyleProperty("visibility", this.spread == 0 ? "hidden" : "visible");
        if (this.mesh != null) {
            for (String side : List.of("left", "right", "rest")) {
                this.el(side + "Clip").setInlineStyleProperty("width", "100%");
                this.el(side + "Body").setInlineStyleProperty("width", "100%");
            }
            this.el("stack").replaceChildren();
            this.mesh = null;
        }
        this.el("right").setInlineStyleProperty("visibility", this.spread == 0 ? "hidden" : "visible");
        this.el("prev").setInlineStyleProperty("color", "var(--ink)");
        this.el("next").setInlineStyleProperty("color", "var(--ink)");
        this.el("book").setInlineStyleProperty("transform", "none");
        this.el("book").setClassName(this.spread == 0 ? "closed" : "opened");
        this.el("contents").setInlineStyleProperty("visibility", "visible");
        this.el("contents").setClassName(this.spread == 0 ? "closed" : "");
        if (refreshPages) {
            this.fill("left", this.spread * 2);
            this.fill("right", this.spread * 2 + 1);
        }
        this.el("prev").setInlineStyleProperty("visibility", this.spread == 0 ? "hidden" : "visible");
        this.el("next").setInlineStyleProperty("visibility", this.spread >= this.pages.size() / 2 - 1 ? "hidden" : "visible");
    }

    private void go(int target) {
        if (target < 0 || target >= this.pages.size() / 2 || target == this.spread) return;
        int extra = this.expandChapter(target);
        if (target < this.spread) {
            // Turning back into an unread chapter lands on its last spread.
            if (target == this.spread - 1) target += extra;
            this.spread += extra;
        }
        int from = this.spread;
        this.spread = target;
        this.draw();
        boolean forward = target > from;
        boolean cover = from == 0 || target == 0;
        this.el("book").setClassName(cover ? "opening" : "opened");
        this.el("left").setInlineStyleProperty("visibility", cover || forward ? "hidden" : "visible");
        this.el("right").setInlineStyleProperty("visibility", cover || forward ? "visible" : "hidden");
        this.el("prev").setInlineStyleProperty("color", "transparent");
        this.el("next").setInlineStyleProperty("color", "transparent");
        this.el("leaf").setInlineStyleProperty("display", "block");
        this.el("contents").setInlineStyleProperty("visibility", cover ? "hidden" : "visible");
        // The receiving page stays visible underneath the moving sheet.
        Element rest = this.el("rest");
        rest.setInlineStyleProperty("display", cover ? "none" : "block");
        rest.setInlineStyleProperty("left", forward ? "0%" : "50%");
        if (!cover) this.fill("rest", from * 2 + (forward ? 0 : 1));
        else if (!forward) this.fill("right", 3);
        int sheets = cover ? 1 : Math.min(3, Math.abs(target - from));
        Element front = this.printedFace(from * 2 + (forward ? 1 : 0), forward, cover);
        Element reverse = this.printedFace(target * 2 + (forward ? 0 : 1), !forward, cover);
        this.mesh = new PageCurl(this.el("stack"), front, reverse, this.layoutWidth, this.layoutHeight, forward, sheets, cover && !this.soft);
        this.turn = new Turn(from, target, System.nanoTime(), cover);
        if (!cover) {
            this.alignClip(forward ? "rest" : "left", true);
            this.alignClip(forward ? "right" : "rest", false);
        }
        this.pose(0);
    }

    private PageCurl mesh;

    private Element printedFace(int index, boolean right, boolean cover) {
        Element face = this.el("face");
        face.setInnerHTML("<div id='faceTitle' class='page-title'></div><div id='faceBody' class='page-body'></div>");
        if (cover && right) {
            face.setClassName("jacket");
            face.setTextContent(this.book.title());
        } else {
            this.fill("face", index);
            if (!cover) {
                Element tip = this.bound.createElement("div");
                tip.setClassName("tip");
                tip.setTextContent(right ? "›" : "‹");
                tip.setInlineStyleProperty(right ? "right" : "left", "0px");
                face.appendChild(tip);
            }
        }
        Element copy = face.cloneNode(true);
        copy.removeAttribute("id");
        for (Element child : copy.querySelectorAll("[id]")) child.removeAttribute("id");
        return copy;
    }

    // Clip the text and item layers before AUI submits them to Minecraft.
    private void alignClip(String side, boolean left) {
        Element clip = this.el(side + "Clip");
        Element body = this.el(side + "Body");
        clip.setInlineStyleProperty("left", left ? "0px" : "auto");
        clip.setInlineStyleProperty("right", left ? "auto" : "0px");
        body.setInlineStyleProperty("left", left ? "0px" : "auto");
        body.setInlineStyleProperty("right", left ? "auto" : "0px");
        body.setInlineStyleProperty("width", (this.layoutWidth - 2) + "px");
    }

    private void expose(String side, double covered) {
        this.el(side + "Clip").setInlineStyleProperty("width", Math.max(0, this.layoutWidth - 2 - covered) + "px");
    }

    private void pose(double p) {
        this.mesh.pose(p);
        boolean forward = this.turn.to() > this.turn.from();
        if (!this.turn.cover()) {
            this.expose(forward ? "rest" : "left", -this.mesh.leftEdge);
            this.expose(forward ? "right" : "rest", this.mesh.rightEdge);
        }
        this.el("cast").setInlineStyleProperty("opacity", String.valueOf(.23 * Math.sin(Math.PI * p)));
        if (this.turn.cover()) {
            double offset = (this.turn.to() > this.turn.from() ? 1 - p : p) * this.layoutWidth / 2;
            this.el("book").setInlineStyleProperty("transform", "translateX(" + (-offset) + "px)");
        }
    }

    @Override
    public void extractRenderState(@NonNull GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        if (!this.failed && this.turn != null) {
            try {
                double u = Math.min(1, (System.nanoTime() - this.turn.start()) / (this.turn.cover() ? 520e6 : Math.abs(this.turn.to() - this.turn.from()) > 1 ? 560e6 : 460e6));
                if (u >= 1) {
                    this.turn = null;
                    this.el("leaf").setInlineStyleProperty("display", "none");
                    // go() already populated the destination before animating.
                    this.draw(false);
                } else this.pose(u * u * (3 - 2 * u));
            } catch (RuntimeException | LinkageError ex) {
                this.fail(ex);
            }
        }
        super.extractRenderState(graphics, mouseX, mouseY, delta);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (this.bound != null && !this.failed) {
            if (event.key() == GLFW.GLFW_KEY_LEFT) {
                this.go(this.spread - 1);
                return true;
            }
            if (event.key() == GLFW.GLFW_KEY_RIGHT) {
                this.go(this.spread + 1);
                return true;
            }
        }
        return super.keyPressed(event);
    }

    @Override
    public void tick() {
        super.tick();
        if (this.failed) {
            if (Minecraft.getInstance().screen == this) this.onClose();
            return;
        }
        try {
            this.bind();
            int w = (int) this.el("right").getOffsetWidth(), h = (int) this.el("right").getOffsetHeight();
            if (w > 0 && h > 0 && (w != this.layoutWidth || h != this.layoutHeight)) this.paginate(w, h);
        } catch (RuntimeException | LinkageError ex) {
            this.fail(ex);
        }
    }

    private Mark mark() {
        if (this.spread < 3 || this.spread * 2 >= this.pages.size()) return null;
        int chapter = this.pages.get(this.spread * 2).chapter();
        Integer start = this.starts.get(chapter);
        return start == null ? null : new Mark(chapter, this.spread - start);
    }

    @Override
    public void removed() {
        if (!this.failed) {
            Mark mark = this.mark();
            if (mark == null) MARKS.remove(this.book.root());
            else MARKS.put(this.book.root(), mark);
        }
        super.removed();
    }
}
