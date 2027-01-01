package com.iafenvoy.handbook;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

/**
 * Splits rendered Markdown blocks against a caller-supplied page budget.
 */
final class PageLayout {
    private PageLayout() {
    }

    static List<String> split(List<String> blocks, Predicate<String> fits) {
        ArrayList<String> pages = new ArrayList<>();
        StringBuilder page = new StringBuilder();
        for (String block : blocks) {
            if (block.isBlank()) continue;
            if (!page.isEmpty() && !fits.test(page + block)) {
                pages.add(page.toString());
                page.setLength(0);
            }
            page.append(block);
        }
        if (!page.isEmpty()) pages.add(page.toString());
        return pages;
    }
}