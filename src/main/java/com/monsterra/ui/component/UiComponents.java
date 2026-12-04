package com.monsterra.ui.component;

import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

/**
 * Reusable "1996 x Modern Precision" desktop UI component library.
 * Centralizes buttons, section headers, status pills, dialogs, chrome bars,
 * and explicit Loading / Empty / Error / Unavailable state views.
 */
public final class UiComponents {

    public enum StateKind {
        LOADING,
        EMPTY,
        ERROR,
        UNAVAILABLE
    }

    private UiComponents() {
    }

    /**
     * Persistent top desktop utility bar shared across all screens.
     */
    public static HBox createTopBar(
            String breadcrumb,
            boolean muted,
            Runnable onToggleAudio,
            Runnable onOpenHelp,
            Button outAudioButtonRef
    ) {
        Label brand = new Label("MONSTERRA");
        brand.getStyleClass().add("brand-mark");

        Label sep = new Label("/");
        sep.getStyleClass().add("brand-divider");

        Label crumb = new Label(breadcrumb.toUpperCase());
        crumb.getStyleClass().add("breadcrumb-label");

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        Button audioBtn = outAudioButtonRef != null ? outAudioButtonRef : new Button();
        audioBtn.getStyleClass().setAll("btn-utility");
        configureAudioButton(audioBtn, muted);
        audioBtn.setOnAction(e -> onToggleAudio.run());

        Button helpBtn = new Button("HƯỚNG DẪN [H]", IconFactory.createHelpIcon());
        helpBtn.setGraphicTextGap(6);
        helpBtn.getStyleClass().add("btn-utility");
        helpBtn.setTooltip(new Tooltip("Mở hướng dẫn phím tắt (H / F1)"));
        helpBtn.setOnAction(e -> onOpenHelp.run());

        HBox bar = new HBox(10, brand, sep, crumb, spacer, audioBtn, helpBtn);
        bar.setAlignment(Pos.CENTER_LEFT);
        bar.getStyleClass().add("top-bar");
        return bar;
    }

    public static void configureAudioButton(Button button, boolean muted) {
        button.setText(muted ? "ÂM THANH: TẮT [M]" : "ÂM THANH: BẬT [M]");
        button.setGraphic(muted ? IconFactory.createVolumeMutedIcon() : IconFactory.createVolumeOnIcon());
        button.setGraphicTextGap(6);
        button.setTooltip(new Tooltip("Bật / Tắt nhanh âm thanh (Phím M)"));
        button.getStyleClass().remove("active-muted");
        if (muted) {
            button.getStyleClass().add("active-muted");
        }
    }

    /**
     * Persistent bottom desktop status bar displaying contextual keyboard hints & version metadata.
     */
    public static HBox createStatusBar(String hintText, String rightMeta) {
        Label hint = new Label(hintText);
        hint.getStyleClass().add("status-text");

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        Label meta = new Label(rightMeta);
        meta.getStyleClass().add("status-meta");

        HBox bar = new HBox(12, hint, spacer, meta);
        bar.setAlignment(Pos.CENTER_LEFT);
        bar.getStyleClass().add("status-bar");
        return bar;
    }

    /**
     * Full-width disciplined desktop menu action button with right-aligned keyboard shortcut pill.
     */
    public static Button createMenuActionButton(
            String title,
            String shortcutKey,
            boolean primary,
            Runnable onAction
    ) {
        Label textLabel = new Label(title);
        textLabel.setStyle(primary ? "-fx-text-fill: -text-on-primary;" : "-fx-text-fill: -text-primary;");

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        Label kbd = new Label(shortcutKey);
        kbd.getStyleClass().add("kbd-badge");
        if (primary) {
            kbd.getStyleClass().add("kbd-badge-on-primary");
        }

        HBox content = new HBox(12, textLabel, spacer, kbd);
        content.setAlignment(Pos.CENTER_LEFT);
        content.setMaxWidth(Double.MAX_VALUE);

        Button btn = new Button();
        btn.setGraphic(content);
        btn.setAccessibleText(title + " (" + shortcutKey + ")");
        btn.setMaxWidth(Double.MAX_VALUE);
        btn.getStyleClass().addAll("btn", primary ? "btn-primary" : "btn-secondary");
        btn.setOnAction(e -> onAction.run());
        return btn;
    }

    /**
     * Compact centered desktop button (primary, secondary, or danger).
     */
    public static Button createButton(String label, String variantClass, Runnable onAction) {
        Button btn = new Button(label);
        btn.getStyleClass().addAll("btn", "btn-centered", variantClass);
        btn.setOnAction(e -> onAction.run());
        return btn;
    }

    public static VBox createSectionHeader(String title) {
        Label heading = new Label(title.toUpperCase());
        heading.getStyleClass().add("section-heading");
        Region rule = new Region();
        rule.getStyleClass().add("hairline-rule");
        return new VBox(6, heading, rule);
    }

    public static Label createStatusPill(String text, String pillStyleClass) {
        Label pill = new Label(text);
        pill.getStyleClass().addAll("status-pill", pillStyleClass);
        return pill;
    }

    /**
     * Reusable Loading / Empty / Error / Unavailable state container with clear hierarchy.
     */
    public static VBox createStateView(
            StateKind kind,
            String title,
            String detail,
            String actionLabel,
            Runnable onAction
    ) {
        String badgeText = switch (kind) {
            case LOADING -> "ĐANG TẢI";
            case EMPTY -> "TRỐNG";
            case ERROR -> "LỖI DỮ LIỆU";
            case UNAVAILABLE -> "CHƯA KHẢ DỤNG";
        };
        String pillClass = switch (kind) {
            case LOADING -> "pill-neutral";
            case EMPTY -> "pill-warning";
            case ERROR -> "pill-error";
            case UNAVAILABLE -> "pill-neutral";
        };

        Label pill = createStatusPill(badgeText, pillClass);
        Label heading = new Label(title);
        heading.getStyleClass().add("label-strong");

        Label body = new Label(detail);
        body.setWrapText(true);
        body.getStyleClass().add("body-text");

        VBox box = new VBox(10, pill, heading, body);
        box.setAlignment(Pos.CENTER_LEFT);
        box.getStyleClass().add("surface-recessed");

        if (kind == StateKind.LOADING) {
            ProgressBar bar = new ProgressBar();
            bar.setMaxWidth(Double.MAX_VALUE);
            bar.setPrefHeight(10);
            box.getChildren().add(bar);
        }

        if (actionLabel != null && onAction != null) {
            Button retry = createButton(actionLabel, "btn-secondary", onAction);
            box.getChildren().add(retry);
        }
        return box;
    }

    /**
     * Restrained 1996 desktop modal dialog with clear header strip, body, and footer actions.
     */
    public static VBox createDialog(String title, String shortcutHint, Node bodyContent, Node... footerActions) {
        Label titleLabel = new Label(title.toUpperCase());
        titleLabel.getStyleClass().add("label-strong");

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        Label hint = new Label(shortcutHint);
        hint.getStyleClass().add("kbd-badge");

        HBox header = new HBox(10, titleLabel, spacer, hint);
        header.setAlignment(Pos.CENTER_LEFT);
        header.getStyleClass().add("dialog-header");

        VBox body = new VBox(bodyContent);
        body.getStyleClass().add("dialog-body");

        HBox footer = new HBox(10, footerActions);
        footer.setAlignment(Pos.CENTER_RIGHT);
        footer.getStyleClass().add("dialog-footer");

        VBox dialog = new VBox(header, body, footer);
        dialog.getStyleClass().add("dialog-box");
        dialog.setMaxWidth(480);
        dialog.setMaxHeight(VBox.USE_PREF_SIZE);
        return dialog;
    }
}
