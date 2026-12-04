package com.monsterra.ui.overworld;

import javafx.scene.text.Font;
import javafx.scene.text.Text;

import java.util.ArrayList;
import java.util.List;

/**
 * Splits dialogue text into handheld-style pages of a fixed number of lines
 * (ART_SPEC 3.2: two lines per page), wrapping on word boundaries by measuring
 * the real font.
 */
public final class DialoguePager {

    private DialoguePager() {
    }

    public static List<String> paginate(String text, double maxLineWidth, Font font, int linesPerPage) {
        List<String> lines = wrap(text, maxLineWidth, font);
        List<String> pages = new ArrayList<>();
        for (int i = 0; i < lines.size(); i += linesPerPage) {
            pages.add(String.join("\n", lines.subList(i, Math.min(lines.size(), i + linesPerPage))));
        }
        if (pages.isEmpty()) {
            pages.add("");
        }
        return pages;
    }

    static List<String> wrap(String text, double maxLineWidth, Font font) {
        Text probe = new Text();
        probe.setFont(font);
        List<String> lines = new ArrayList<>();
        for (String paragraph : text.split("\n", -1)) {
            StringBuilder line = new StringBuilder();
            for (String word : paragraph.trim().split("\\s+")) {
                if (word.isEmpty()) {
                    continue;
                }
                String candidate = line.isEmpty() ? word : line + " " + word;
                probe.setText(candidate);
                if (probe.getLayoutBounds().getWidth() <= maxLineWidth || line.isEmpty()) {
                    line.setLength(0);
                    line.append(candidate);
                } else {
                    lines.add(line.toString());
                    line.setLength(0);
                    line.append(word);
                }
            }
            if (!line.isEmpty()) {
                lines.add(line.toString());
            }
        }
        return lines;
    }
}
