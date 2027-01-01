package com.iafenvoy.handbook;

import com.sighs.apricityui.init.Element;

import java.util.ArrayList;
import java.util.List;

/**
 * Project the prototype's cylindrical mesh into AUI GUI coordinates.
 */
final class PageCurl {
    private record Strip(Element clip, Element front, Element back, Element shade) {
    }

    private record Sheet(Element layer, List<Strip> strips) {
    }

    private final List<Sheet> sheets = new ArrayList<>();
    private final int direction;
    private final double step, focal;
    private final boolean rigid;
    private final boolean[][] reversed;
    private int lastHalf = -1;

    PageCurl(Element root, Element front, Element back, int width, int height, boolean forward, int count, boolean rigid) {
        this.rigid = rigid;
        this.direction = forward ? 1 : -1;
        // Each strip holds two complete AUI page trees. A hard cover stays planar.
        int columns = rigid ? 1 : 4;
        this.reversed = new boolean[count][columns];
        this.step = (double) width / columns;
        this.focal = width * 4.5;
        String strip = "<div class='strip'><div class='shade'></div></div>";
        root.setInnerHTML(("<div class='sheet'>" + strip.repeat(columns) + "</div>").repeat(count));
        for (int n = 0; n < count; n++) {
            Sheet sheet = new Sheet(root.getChildren().get(n), new ArrayList<>());
            sheet.layer.setInlineStyleProperty("width", (width * 2) + "px");
            sheet.layer.setInlineStyleProperty("height", height + "px");
            this.sheets.add(sheet);
            for (int i = 0; i < columns; i++) {
                Element clip = sheet.layer.getChildren().get(i);
                clip.setInlineStyleProperty("height", height + "px");
                clip.setInlineStyleProperty("width", (this.step + .55) + "px");
                Element shade = clip.getFirstElementChild();
                shade.setInlineStyleProperty("z-index", "2");
                Element a = n == 0 ? this.print(clip, front, width, forward ? i : columns - 1 - i) : null;
                Element b = n == count - 1 ? this.print(clip, back, width, forward ? columns - 1 - i : i) : null;
                if (b != null) b.setInlineStyleProperty("display", "none");
                sheet.strips.add(new Strip(clip, a, b, shade));
            }
        }
    }

    private Element print(Element clip, Element source, int width, int column) {
        Element content = source.cloneNode(true);
        content.setInlineStyleProperty("width", width + "px");
        content.setInlineStyleProperty("left", (-column * this.step) + "px");
        clip.appendChild(content);
        return content;
    }

    double leftEdge, rightEdge;

    void pose(double p) {
        this.leftEdge = this.rightEdge = 0;
        double lift = Math.sin(Math.PI * p);
        int half = p < .5 ? 0 : 1;
        for (int n = 0; n < this.sheets.size(); n++) {
            Sheet sheet = this.sheets.get(n);
            if (half != this.lastHalf)
                sheet.layer.setInlineStyleProperty("z-index", Integer.toString(3 + (half == 0 ? this.sheets.size() - n : n)));
            double phase = Math.max(0, p - n * .018 * lift);
            double bend = this.rigid ? 0 : Math.sin(Math.PI * phase) * 1.75;
            double x = 0, z = n * .8 * lift;
            for (int i = 0; i < sheet.strips.size(); i++) {
                Strip strip = sheet.strips.get(i);
                double angle = Math.PI * phase + bend * ((i + .5) / sheet.strips.size() - .43);
                double start = this.direction * x * this.focal / (this.focal - z);
                double depth = z;
                x += this.step * Math.cos(angle);
                z += this.step * Math.sin(angle);
                double end = this.direction * x * this.focal / (this.focal - z);
                this.leftEdge = Math.min(this.leftEdge, end);
                this.rightEdge = Math.max(this.rightEdge, end);
                boolean reverse = this.direction * (end - start) < 0;
                if (reverse != this.reversed[n][i]) {
                    this.reversed[n][i] = reverse;
                    if (strip.front != null) strip.front.setInlineStyleProperty("display", reverse ? "none" : "block");
                    if (strip.back != null) strip.back.setInlineStyleProperty("display", reverse ? "block" : "none");
                }
                double sx = Math.max(.01, Math.abs(end - start) / this.step);
                double sy = this.focal / (this.focal - (depth + z) * .5);
                strip.clip.setInlineStyleProperty("transform", "translateX(" + Math.min(start, end) + "px) scale(" + sx + "," + sy + ")");
                strip.shade.setInlineStyleProperty("opacity", Double.toString(.26 * lift * Math.pow(Math.abs(Math.sin(angle)), 1.4)));
            }
        }
        this.lastHalf = half;
    }
}
