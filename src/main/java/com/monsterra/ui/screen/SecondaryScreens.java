package com.monsterra.ui.screen;

import com.monsterra.domain.state.GameState;
import com.monsterra.domain.model.monster.Monster;
import com.monsterra.domain.model.monster.Type;
import com.monsterra.common.settings.GameSettings;
import com.monsterra.domain.mechanic.progression.AscensionResult;
import com.monsterra.application.session.GameSessionUseCase;
import com.monsterra.application.usecase.GymProgressionUseCase;
import com.monsterra.application.port.SavePort;
import com.monsterra.ui.component.IconFactory;
import com.monsterra.ui.component.ControlsBarText;
import com.monsterra.ui.component.MenuMotion;
import com.monsterra.ui.component.UiComponents;
import com.monsterra.ui.component.UiComponents.StateKind;
import com.monsterra.ui.navigation.SceneNavigator;
import javafx.animation.Interpolator;
import javafx.animation.ParallelTransition;
import javafx.animation.ScaleTransition;
import javafx.animation.TranslateTransition;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.Slider;
import javafx.scene.control.TextField;
import javafx.scene.image.ImageView;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.util.Duration;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Rich 16-bit Pixel RPG subscreen panels floating cleanly over the full-bleed
 * Sunset Valley Main Menu backdrop (zero top/bottom window bars) using 9-sliced
 * parchment windows, red RPG ribbon headers, and carved wood/stone sprite buttons.
 */
public final class SecondaryScreens {

    private static final Interpolator EASE_OUT = Interpolator.SPLINE(0.22, 1.0, 0.36, 1.0);

    /**
     * UI-only mock state for the 3 Save Slots (teammates can bind real SavePort later).
     */
    private static final class SaveSlotViewModel {
        final String slotId;
        final String slotLabel;
        boolean occupied;
        String trainerName;
        String starterName;
        String starterElement;
        String starterSpritePath;
        String summaryMeta;

        SaveSlotViewModel(String slotId, String slotLabel) {
            this.slotId = slotId;
            this.slotLabel = slotLabel;
            clear();
        }

        void populate(String trainerName, String starterName, String starterElement, String starterSpritePath, String meta) {
            this.occupied = true;
            this.trainerName = trainerName;
            this.starterName = starterName;
            this.starterElement = starterElement;
            this.starterSpritePath = starterSpritePath;
            this.summaryMeta = meta;
        }

        void clear() {
            this.occupied = false;
            this.trainerName = null;
            this.starterName = null;
            this.starterElement = null;
            this.starterSpritePath = null;
            this.summaryMeta = "Chưa có dữ liệu lưu • Sẵn sàng khởi tạo hành trình mới tại MONSTERRA";
        }

        String displayTitle() {
            return occupied
                    ? slotLabel + " — " + trainerName + " (" + starterName + ")"
                    : slotLabel + " — Trống";
        }
    }

    private static final class StarterOption {
        final String speciesId;
        final String name;
        final String element;
        final String pillClass;
        final String spritePath;
        final int hp;
        final int atk;
        final int def;
        final int spd;
        final String desc;

        StarterOption(
                String speciesId,
                String name,
                String element,
                String pillClass,
                String spritePath,
                int hp,
                int atk,
                int def,
                int spd,
                String desc
        ) {
            this.speciesId = speciesId;
            this.name = name;
            this.element = element;
            this.pillClass = pillClass;
            this.spritePath = spritePath;
            this.hp = hp;
            this.atk = atk;
            this.def = def;
            this.spd = spd;
            this.desc = desc;
        }
    }

    private static final List<SaveSlotViewModel> SAVE_SLOTS = createInitialSlots();

    private static List<SaveSlotViewModel> createInitialSlots() {
        List<SaveSlotViewModel> list = new ArrayList<>();
        list.add(new SaveSlotViewModel("slot-1", "Ô LƯU 01"));
        list.add(new SaveSlotViewModel("slot-2", "Ô LƯU 02"));
        list.add(new SaveSlotViewModel("slot-3", "Ô LƯU 03"));
        return list;
    }

    private static void syncSlotsFromSession(SceneNavigator navigator) {
        GameSessionUseCase sessionService = navigator.getSessionService();
        if (sessionService == null) {
            return;
        }
        for (SaveSlotViewModel slot : SAVE_SLOTS) {
            SavePort.SaveSummary summary = sessionService.getSaveSummary(slot.slotId).orElse(null);
            if (summary == null) {
                slot.clear();
            } else {
                String elementLabel = elementLabelForSpecies(summary.leadSpeciesId());
                String spritePath = spritePathForSpecies(summary.leadSpeciesId());
                String starterDisplay = summary.leadMonsterName() != null ? summary.leadMonsterName() : "MONSTER";
                String meta = String.format(
                        "%s • Cấp độ %d • %d Huy hiệu",
                        summary.currentAreaId(),
                        summary.leadLevel(),
                        summary.badgeCount()
                );
                slot.populate(summary.trainerName(), starterDisplay, elementLabel, spritePath, meta);
            }
        }
    }

    static String spritePathForSpecies(String speciesId) {
        if (speciesId == null) {
            return "/media/image/monsters/leafelin/front.png";
        }
        String lower = speciesId.toLowerCase();
        String own = "/media/image/monsters/" + (lower.startsWith("sp_") ? lower.substring(3) : lower) + "/front.png";
        if (SecondaryScreens.class.getResource(own) != null) return own;
        if (lower.contains("aquafin") || lower.contains("tidalon")) return "/media/image/monsters/aquafin/front.png";
        if (lower.contains("pyrodillo") || lower.contains("ignisaur")) return "/media/image/monsters/pyrodillo/front.png";
        if (lower.contains("leafelin") || lower.contains("thornex")) return "/media/image/monsters/leafelin/front.png";
        if (lower.contains("crowkin")) return "/media/image/monsters/crowkin/front.png";
        if (lower.contains("noctraven")) return "/media/image/monsters/noctraven/front.png";
        if (lower.contains("gloomlet")) return "/media/image/monsters/gloomlet/front.png";
        if (lower.contains("lunarach")) return "/media/image/monsters/lunarach/front.png";
        if (lower.contains("nyxkit")) return "/media/image/monsters/nyxkit/front.png";
        if (lower.contains("spindusk")) return "/media/image/monsters/spindusk/front.png";
        if (lower.contains("umbralynx")) return "/media/image/monsters/umbralynx/front.png";
        if (lower.contains("wraithlux")) return "/media/image/monsters/wraithlux/front.png";
        return "/media/image/monsters/leafelin/front.png";
    }

    static String elementLabelForSpecies(String speciesId) {
        if (speciesId == null) return "HỆ CỎ";
        String lower = speciesId.toLowerCase();
        if (lower.contains("aquafin") || lower.contains("tidalon")) return "HỆ NƯỚC";
        if (lower.contains("pyrodillo") || lower.contains("ignisaur")) return "HỆ LỬA";
        return "HỆ CỎ";
    }

    private static SaveSlotViewModel findSlot(String slotId) {
        for (SaveSlotViewModel slot : SAVE_SLOTS) {
            if (slot.slotId.equals(slotId)) {
                return slot;
            }
        }
        return SAVE_SLOTS.get(0);
    }

    private SecondaryScreens() {
    }

    /* ======================================================================
       1. NEW GAME — Save Slot Selection (Empty -> Onboarding, Occupied -> RPG Modal)
       ====================================================================== */
    public static Node createNewGameScreen(SceneNavigator navigator) {
        syncSlotsFromSession(navigator);
        Label subtitle = new Label("Chọn một ô lưu trữ rồi bấm Xác nhận. Ô trống sẽ tạo hành trình mới; ô đã có dữ liệu sẽ mở tùy chọn.");
        subtitle.setWrapText(true);
        subtitle.getStyleClass().add("body-text");

        Label feedbackBanner = new Label("Nhấp chọn một ô lưu bên dưới để kích hoạt nút Xác nhận.");
        feedbackBanner.setWrapText(true);
        feedbackBanner.getStyleClass().addAll("inline-banner", "banner-info");
        feedbackBanner.setMaxWidth(Double.MAX_VALUE);

        AtomicReference<SaveSlotViewModel> selectedSlotRef = new AtomicReference<>();
        AtomicReference<VBox> selectedCardRef = new AtomicReference<>();
        VBox slotList = new VBox(12);
        slotList.setFillWidth(true);

        Button confirmBtn = createPlaqueActionButton(
                "XÁC NHẬN",
                "/media/image/ui/btn_play_wood.png",
                216, 62,
                18.0,
                navigator,
                () -> {
                    SaveSlotViewModel slot = selectedSlotRef.get();
                    if (slot == null) {
                        return;
                    }
                    if (!slot.occupied) {
                        navigator.navigateToCharacterSetup(slot.slotId, slot.slotLabel, false);
                    } else {
                        openOccupiedSlotModal(navigator, slot, () -> {
                            slot.clear();
                            selectedSlotRef.set(null);
                            selectedCardRef.set(null);
                            rebuildSaveSlotCards(slotList, selectedCardRef, selectedSlotRef, null, feedbackBanner);
                            feedbackBanner.getStyleClass().setAll("inline-banner", "banner-success");
                            feedbackBanner.setText("Đã xóa dữ liệu tại " + slot.slotLabel + ". Ô này hiện đã trống!");
                        });
                    }
                }
        );
        confirmBtn.setDisable(true);

        // Wire confirmBtn reference cleanly for delete refresh
        confirmBtn.setOnAction(e -> {
            SaveSlotViewModel slot = selectedSlotRef.get();
            if (slot == null) {
                return;
            }
            if (!slot.occupied) {
                navigator.navigateToCharacterSetup(slot.slotId, slot.slotLabel, false);
            } else {
                openOccupiedSlotModal(navigator, slot, () -> {
                    if (navigator.getSessionService() != null) {
                        navigator.getSessionService().deleteSaveSlot(slot.slotId);
                    }
                    slot.clear();
                    selectedSlotRef.set(null);
                    selectedCardRef.set(null);
                    confirmBtn.setDisable(true);
                    rebuildSaveSlotCards(slotList, selectedCardRef, selectedSlotRef, confirmBtn, feedbackBanner);
                    feedbackBanner.getStyleClass().setAll("inline-banner", "banner-success");
                    feedbackBanner.setText("Đã xóa dữ liệu tại " + slot.slotLabel + ". Ô lưu này hiện đã trống!");
                });
            }
        });

        rebuildSaveSlotCards(slotList, selectedCardRef, selectedSlotRef, confirmBtn, feedbackBanner);

        Button backBtn = createBackPlaqueButton(navigator);
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox actionBar = new HBox(12, backBtn, spacer, confirmBtn);
        actionBar.setAlignment(Pos.CENTER);

        VBox inner = new VBox(15,
                IconFactory.createRibbonBanner("CHỌN Ô LƯU", 270),
                subtitle,
                slotList,
                feedbackBanner,
                actionBar
        );
        inner.setAlignment(Pos.CENTER);
        inner.setPadding(new Insets(26, 30, 26, 30));

        return wrapInRpgWindow(inner, 840, navigator,
                "↑↓ Chọn ô lưu  ·  Enter Xác nhận  ·  Esc Quay lại  ·  F1 Trợ giúp");
    }

    private static void rebuildSaveSlotCards(
            VBox slotList,
            AtomicReference<VBox> selectedCardRef,
            AtomicReference<SaveSlotViewModel> selectedSlotRef,
            Button confirmBtn,
            Label feedbackBanner
    ) {
        slotList.getChildren().clear();
        for (SaveSlotViewModel slot : SAVE_SLOTS) {
            slotList.getChildren().add(createSaveSlotCard(slot, selectedCardRef, selectedSlotRef, confirmBtn, feedbackBanner));
        }
    }

    private static VBox createSaveSlotCard(
            SaveSlotViewModel slot,
            AtomicReference<VBox> selectedCardRef,
            AtomicReference<SaveSlotViewModel> selectedSlotRef,
            Button confirmBtn,
            Label feedbackBanner
    ) {
        Label titleLabel = new Label(slot.displayTitle());
        titleLabel.getStyleClass().add("rpg-card-title");

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        Label badge = UiComponents.createStatusPill(
                slot.occupied ? "ĐÃ CÓ DỮ LIỆU" : "Ô TRỐNG",
                slot.occupied ? "pill-warning" : "pill-success"
        );
        HBox topRow = new HBox(10, titleLabel, spacer, badge);
        topRow.setAlignment(Pos.CENTER_LEFT);

        Label metaLabel = new Label(slot.summaryMeta);
        metaLabel.setWrapText(true);
        metaLabel.getStyleClass().add("meta-text");

        VBox textCol = new VBox(5, topRow, metaLabel);
        HBox.setHgrow(textCol, Priority.ALWAYS);

        VBox card = new VBox();
        if (slot.occupied && slot.starterSpritePath != null) {
            ImageView miniSprite = IconFactory.createMonsterIcon(slot.starterSpritePath, 2);
            HBox row = new HBox(14, miniSprite, textCol);
            row.setAlignment(Pos.CENTER_LEFT);
            card.getChildren().add(row);
        } else {
            card.getChildren().add(textCol);
        }
        card.setFocusTraversable(true);
        card.getStyleClass().add("selectable-card");

        Runnable selectAction = () -> {
            VBox prev = selectedCardRef.get();
            if (prev != null) {
                prev.getStyleClass().remove("selected");
            }
            card.getStyleClass().add("selected");
            selectedCardRef.set(card);
            selectedSlotRef.set(slot);
            if (confirmBtn != null) {
                confirmBtn.setDisable(false);
            }
            if (slot.occupied) {
                feedbackBanner.getStyleClass().setAll("inline-banner", "banner-info");
                feedbackBanner.setText("Đã chọn " + slot.slotLabel + " (đã có dữ liệu). Bấm [XÁC NHẬN] để chọn Tiếp tục, Ghi đè hoặc Xóa ô lưu.");
            } else {
                feedbackBanner.getStyleClass().setAll("inline-banner", "banner-success");
                feedbackBanner.setText("Đã chọn " + slot.slotLabel + " (ô trống). Bấm [XÁC NHẬN] để nhập tên và chọn quái thú khởi đầu!");
            }
        };

        card.setOnMouseClicked(e -> selectAction.run());
        card.setOnKeyPressed(e -> {
            if (e.getCode() == KeyCode.ENTER || e.getCode() == KeyCode.SPACE) {
                selectAction.run();
                e.consume();
            }
        });
        return card;
    }

    /* ======================================================================
       1A. RPG PARCHMENT MODAL — Occupied Save Slot (Tiếp tục / Ghi đè / Xóa ô lưu)
       ====================================================================== */
    private static void openOccupiedSlotModal(
            SceneNavigator navigator,
            SaveSlotViewModel slot,
            Runnable onDeleteSlot
    ) {
        ImageView previewSprite = IconFactory.createPixelSprite(slot.starterSpritePath, 64, 64);

        Label slotHeading = new Label(slot.displayTitle());
        slotHeading.getStyleClass().add("rpg-card-title");

        Label slotDesc = new Label(slot.summaryMeta + "\nBạn muốn xử lý ô lưu trữ này như thế nào?");
        slotDesc.setWrapText(true);
        slotDesc.getStyleClass().add("body-text");

        VBox textCol = new VBox(6, slotHeading, slotDesc);
        HBox.setHgrow(textCol, Priority.ALWAYS);

        HBox summaryBox = new HBox(14, previewSprite, textCol);
        summaryBox.setAlignment(Pos.CENTER_LEFT);
        summaryBox.getStyleClass().add("selectable-card");

        Button continueBtn = createPlaqueActionButton(
                "TIẾP TỤC",
                "/media/image/ui/btn_play_wood.png",
                172, 54,
                15.0,
                navigator,
                () -> {
                    navigator.closeModal();
                    if (navigator.getSessionService() != null) {
                        navigator.getSessionService().continueGame(slot.slotId);
                    }
                    navigator.navigateToGameWorld(
                            slot.slotId,
                            slot.displayTitle(),
                            slot.trainerName,
                            slot.starterName,
                            slot.starterElement,
                            slot.starterSpritePath
                    );
                }
        );

        Button overwriteBtn = createPlaqueActionButton(
                "GHI ĐÈ",
                "/media/image/ui/btn_stone_wide.png",
                154, 52,
                15.0,
                navigator,
                () -> {
                    navigator.closeModal();
                    navigator.navigateToCharacterSetup(slot.slotId, slot.slotLabel, true);
                }
        );

        Button deleteBtn = createPlaqueActionButton(
                "XÓA Ô LƯU",
                "/media/image/ui/btn_danger.png",
                164, 52,
                14.5,
                navigator,
                () -> {
                    navigator.closeModal();
                    onDeleteSlot.run();
                }
        );

        HBox mainActions = new HBox(10, continueBtn, overwriteBtn, deleteBtn);
        mainActions.setAlignment(Pos.CENTER);

        Button cancelBtn = UiComponents.createButton("HỦY [ESC]", "btn-utility", navigator::closeModal);

        VBox modalInner = new VBox(16,
                IconFactory.createRibbonBanner("XÁC NHẬN Ô LƯU", 260),
                summaryBox,
                mainActions,
                cancelBtn
        );
        modalInner.setAlignment(Pos.CENTER);
        modalInner.setPadding(new Insets(24, 28, 22, 28));

        StackPane modalWindow = IconFactory.createNineSlicePanel(
                "/media/image/ui/panel_parchment.png", modalInner, 10, 2);
        modalWindow.setMaxWidth(620);
        modalWindow.setMaxHeight(Region.USE_PREF_SIZE);

        navigator.showModal(modalWindow, continueBtn);
    }

    /* ======================================================================
       1B. CHARACTER SETUP — Trainer Name + 3 Starters (Water / Fire / Leaf)
       ====================================================================== */
    public static Node createCharacterSetupScreen(
            SceneNavigator navigator,
            String slotId,
            String slotLabel,
            boolean overwrite
    ) {
        Label subtitle = new Label(overwrite
                ? "Tạo hồ sơ mới để ghi đè " + slotLabel + ": nhập tên Huấn luyện viên. Quái thú đầu tiên sẽ do Giáo sư trao cho bạn trong game."
                : "Khởi tạo hành trình tại " + slotLabel + ": nhập tên Huấn luyện viên. Bạn sẽ gặp Giáo sư để chọn quái thú đồng hành trong game.");
        subtitle.setWrapText(true);
        subtitle.getStyleClass().add("body-text");

        Label namePrompt = new Label("TÊN HUẤN LUYỆN VIÊN:");
        namePrompt.getStyleClass().add("rpg-card-title");

        TextField nameField = new TextField();
        nameField.setPromptText("Nhập tên của bạn (tối đa 16 ký tự)...");
        nameField.getStyleClass().add("rpg-text-field");
        nameField.setPrefWidth(320);
        HBox.setHgrow(nameField, Priority.ALWAYS);
        nameField.textProperty().addListener((obs, oldVal, newVal) -> {
            if (newVal != null && newVal.length() > 16) {
                nameField.setText(newVal.substring(0, 16));
            }
        });

        HBox nameRow = new HBox(12, namePrompt, nameField);
        nameRow.setAlignment(Pos.CENTER_LEFT);
        nameRow.getStyleClass().add("selectable-card");

        Label feedbackBanner = new Label("Hãy nhập tên Huấn luyện viên. Giáo sư đang chờ bạn ở Viện Nghiên Cứu để trao quái thú đầu tiên.");
        feedbackBanner.setWrapText(true);
        feedbackBanner.getStyleClass().addAll("inline-banner", "banner-info");
        feedbackBanner.setMaxWidth(Double.MAX_VALUE);

        // the real choice happens in the game, talking to the professor; this is only a placeholder
        AtomicReference<StarterOption> selectedStarterRef = new AtomicReference<>(new StarterOption(
                "sp_lototter", "LOTOTTER", "HỆ NƯỚC", "pill-water",
                "/media/image/monsters/lototter/front.png", 46, 66, 71, 71, ""));
        AtomicReference<VBox> selectedCardRef = new AtomicReference<>();

        Button enterGameBtn = createPlaqueActionButton(
                "VÀO GAME",
                "/media/image/ui/btn_play_wood.png",
                216, 62,
                18.0,
                navigator,
                () -> {
                    String trainerName = nameField.getText() == null ? "" : nameField.getText().trim();
                    StarterOption starter = selectedStarterRef.get();
                    if (trainerName.isEmpty() || starter == null) {
                        return;
                    }
                    if (navigator.getSessionService() != null) {
                        try {
                            navigator.getSessionService().startNewGame(slotId, trainerName, starter.speciesId);
                        } catch (RuntimeException ex) {
                            feedbackBanner.getStyleClass().setAll("inline-banner", "banner-error");
                            feedbackBanner.setText(ex.getMessage());
                            return;
                        }
                    }
                    SaveSlotViewModel slot = findSlot(slotId);
                    slot.populate(
                            trainerName,
                            starter.name,
                            starter.element,
                            starter.spritePath,
                            "Thung Lũng Hoàng Hôn • Cấp độ 5 • 0 Huy hiệu • Mới tạo"
                    );
                    navigator.navigateToGameWorld(
                            slot.slotId,
                            slot.displayTitle(),
                            trainerName,
                            starter.name,
                            starter.element,
                            starter.spritePath
                    );
                }
        );
        enterGameBtn.setDisable(true);

        Runnable updateReadiness = () -> {
            String trainerName = nameField.getText() == null ? "" : nameField.getText().trim();
            StarterOption starter = selectedStarterRef.get();
            boolean ready = !trainerName.isEmpty() && starter != null;
            enterGameBtn.setDisable(!ready);
            if (ready) {
                feedbackBanner.getStyleClass().setAll("inline-banner", "banner-success");
                feedbackBanner.setText("Sẵn sàng! Huấn luyện viên " + trainerName + ", bấm [VÀO GAME] và đến gặp Giáo sư!");
            } else if (starter != null) {
                feedbackBanner.getStyleClass().setAll("inline-banner", "banner-info");
                feedbackBanner.setText("Đã chọn " + starter.name + " (" + starter.element
                        + "). Hãy nhập tên Huấn luyện viên ở phía trên để vào game.");
            }
        };

        nameField.textProperty().addListener((obs, o, n) -> updateReadiness.run());



        Button backBtn = createPlaqueActionButton(
                "QUAY LẠI",
                "/media/image/ui/btn_stone_wide.png",
                172, 52,
                15.0,
                navigator,
                navigator::navigateToNewGame
        );
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox actionBar = new HBox(12, backBtn, spacer, enterGameBtn);
        actionBar.setAlignment(Pos.CENTER);

        VBox inner = new VBox(14,
                IconFactory.createRibbonBanner(overwrite ? "GHI ĐÈ Ô LƯU" : "KHỞI TẠO HÀNH TRÌNH", 300),
                subtitle,
                nameRow,
                feedbackBanner,
                actionBar
        );
        inner.setAlignment(Pos.CENTER);
        inner.setPadding(new Insets(24, 30, 24, 30));

        return wrapInRpgWindow(inner, 900, navigator,
                "Tab Chuyển mục  ·  Enter Xác nhận  ·  Esc Quay lại  ·  F1 Trợ giúp");
    }

    private static VBox createStarterMonsterCard(
            StarterOption option,
            AtomicReference<VBox> selectedCardRef,
            AtomicReference<StarterOption> selectedStarterRef,
            Runnable onSelectionChanged,
            SceneNavigator navigator
    ) {
        Label nameLabel = new Label(option.name);
        nameLabel.getStyleClass().add("rpg-card-title");

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        Label badge = UiComponents.createStatusPill(option.element, option.pillClass);
        HBox topRow = new HBox(8, nameLabel, spacer, badge);
        topRow.setAlignment(Pos.CENTER_LEFT);

        // Render at exact 1:1 native pixel size (0, 0) to prevent fractional-scale pixel tearing
        ImageView spriteView = IconFactory.createPixelSprite(option.spritePath, 0, 0);
        StackPane spriteStage = new StackPane(spriteView);
        spriteStage.setAlignment(Pos.CENTER);
        spriteStage.setMinHeight(106);
        spriteStage.setPrefHeight(106);
        spriteStage.getStyleClass().add("monster-stage-box");

        VBox statBarsBox = new VBox(5,
                createStatBarRow("HP", option.hp, "stat-hp"),
                createStatBarRow("ATK", option.atk, "stat-atk"),
                createStatBarRow("DEF", option.def, "stat-def"),
                createStatBarRow("SPD", option.spd, "stat-spd")
        );
        statBarsBox.setFillWidth(true);

        Label descLabel = new Label(option.desc);
        descLabel.setWrapText(true);
        descLabel.getStyleClass().add("body-text");

        VBox card = new VBox(8, topRow, spriteStage, statBarsBox, descLabel);
        card.setFocusTraversable(true);
        card.getStyleClass().add("selectable-card");

        Runnable selectAction = () -> {
            VBox prev = selectedCardRef.get();
            if (prev != null) {
                prev.getStyleClass().remove("selected");
            }
            card.getStyleClass().add("selected");
            selectedCardRef.set(card);
            selectedStarterRef.set(option);
            if (!navigator.isReducedMotion()) {
                ScaleTransition pop = new ScaleTransition(Duration.millis(140), spriteView);
                pop.setFromX(1.0);
                pop.setFromY(1.0);
                pop.setToX(1.12);
                pop.setToY(1.12);
                pop.setAutoReverse(true);
                pop.setCycleCount(2);
                pop.play();
            }
            onSelectionChanged.run();
        };

        card.setOnMouseClicked(e -> selectAction.run());
        card.setOnKeyPressed(e -> {
            if (e.getCode() == KeyCode.ENTER || e.getCode() == KeyCode.SPACE) {
                selectAction.run();
                e.consume();
            }
        });
        return card;
    }

    private static HBox createStatBarRow(String statName, int value, String colorClass) {
        Label lbl = new Label(statName);
        lbl.getStyleClass().add("stat-row-label");
        lbl.setMinWidth(32);
        lbl.setPrefWidth(32);

        ProgressBar bar = new ProgressBar(Math.min(1.0, value / 70.0));
        bar.getStyleClass().addAll("rpg-stat-bar", colorClass);
        bar.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(bar, Priority.ALWAYS);

        Label val = new Label(String.valueOf(value));
        val.getStyleClass().add("stat-row-val");
        val.setMinWidth(24);
        val.setPrefWidth(24);
        val.setAlignment(Pos.CENTER_RIGHT);

        HBox row = new HBox(6, lbl, bar, val);
        row.setAlignment(Pos.CENTER_LEFT);
        return row;
    }

    /* ======================================================================
       1C. GAME WORLD ENTRY — Active Save Slot Session Screen
       ====================================================================== */
    public static Node createGameWorldScreen(
            SceneNavigator navigator,
            String slotId,
            String slotTitle,
            String trainerName,
            String starterName,
            String starterElement,
            String starterSpritePath
    ) {
        Label slotPill = UiComponents.createStatusPill("ĐANG CHƠI • " + slotId.toUpperCase(), "pill-success");

        Label welcomeTitle = new Label("CHÀO MỪNG " + trainerName.toUpperCase() + " ĐẾN VỚI MONSTERRA");
        welcomeTitle.getStyleClass().add("rpg-card-title");
        welcomeTitle.setWrapText(true);

        Label slotDetail = new Label("Hồ sơ hoạt động: " + slotTitle
                + "\nQuái thú đồng hành: " + starterName + " (" + starterElement + ") — Đã sẵn sàng khám phá bản đồ và chiến đấu!");
        slotDetail.setWrapText(true);
        slotDetail.getStyleClass().add("body-text");

        VBox infoCol = new VBox(8, slotPill, welcomeTitle, slotDetail);
        infoCol.setAlignment(Pos.CENTER_LEFT);
        HBox.setHgrow(infoCol, Priority.ALWAYS);

        Node companionSprite = IconFactory.createPixelSprite(starterSpritePath, 0, 0);
        HBox heroCard = new HBox(18, companionSprite, infoCol);
        heroCard.setAlignment(Pos.CENTER_LEFT);
        heroCard.getStyleClass().add("selectable-card");

        Label statusBanner = new Label("Tiến trình của " + trainerName + " đang được gắn với " + slotTitle + ".");
        statusBanner.setWrapText(true);
        statusBanner.getStyleClass().addAll("inline-banner", "banner-success");
        statusBanner.setMaxWidth(Double.MAX_VALUE);

        Button collectionBtn = createPlaqueActionButton(
                "BỘ SƯU TẬP",
                "/media/image/ui/btn_stone_wide.png",
                190, 52,
                15.0,
                navigator,
                navigator::navigateToCollection
        );
        Button settingsBtn = createPlaqueActionButton(
                "CÀI ĐẶT",
                "/media/image/ui/btn_stone_wide.png",
                160, 52,
                15.0,
                navigator,
                navigator::navigateToSettings
        );
        Button menuBtn = createPlaqueActionButton(
                "VỀ MENU",
                "/media/image/ui/btn_play_wood.png",
                180, 56,
                16.0,
                navigator,
                navigator::navigateToMainMenu
        );

        HBox actionBar = new HBox(12, collectionBtn, settingsBtn, menuBtn);
        actionBar.setAlignment(Pos.CENTER);

        VBox inner = new VBox(16,
                IconFactory.createRibbonBanner("VÀO GAME", 270),
                heroCard,
                statusBanner,
                actionBar
        );
        inner.setAlignment(Pos.CENTER);
        inner.setPadding(new Insets(26, 30, 26, 30));

        return wrapInRpgWindow(inner, 840, navigator,
                "Chuột Chọn mục  ·  Esc Quay lại  ·  M Âm thanh  ·  F1 Trợ giúp");
    }

    /* ======================================================================
       2. CONTINUE / BAG — Save Slots RPG Window
       ====================================================================== */
    public static Node createContinueScreen(SceneNavigator navigator) {
        syncSlotsFromSession(navigator);
        Label feedback = new Label("Chọn một ô lưu hợp lệ để tiếp tục chuyến thám hiểm.");
        feedback.getStyleClass().addAll("inline-banner", "banner-info");
        feedback.setMaxWidth(Double.MAX_VALUE);

        StackPane slotListHost = new StackPane();

        Runnable showDefaultSlots = () -> {
            VBox slotsBox = new VBox(12);
            for (SaveSlotViewModel slot : SAVE_SLOTS) {
                if (slot.occupied) {
                    slotsBox.getChildren().add(createInteractiveEntry(
                            slot.displayTitle(),
                            slot.summaryMeta,
                            "HỢP LỆ",
                            "pill-success",
                            () -> {
                                try {
                                    if (navigator.getSessionService() != null) {
                                        navigator.getSessionService().continueGame(slot.slotId);
                                    }
                                    navigator.navigateToGameWorld(
                                            slot.slotId,
                                            slot.displayTitle(),
                                            slot.trainerName,
                                            slot.starterName,
                                            slot.starterElement,
                                            slot.starterSpritePath
                                    );
                                } catch (RuntimeException ex) {
                                    feedback.getStyleClass().setAll("inline-banner", "banner-error");
                                    feedback.setText("Lỗi tải dữ liệu: " + ex.getMessage());
                                }
                            }
                    ));
                } else {
                    slotsBox.getChildren().add(UiComponents.createStateView(
                            StateKind.EMPTY,
                            slot.slotLabel + " — CHƯA CÓ DỮ LIỆU",
                            "Ô lưu trữ này hiện đang trống. Bạn có thể khởi tạo hành trình mới từ màn hình Chơi Ngay.",
                            "TẠO HÀNH TRÌNH MỚI",
                            () -> navigator.navigateToCharacterSetup(slot.slotId, slot.slotLabel, false)
                    ));
                }
            }
            slotListHost.getChildren().setAll(slotsBox);
        };
        showDefaultSlots.run();

        Button normalBtn = UiComponents.createButton("HỒ SƠ LƯU", "btn-utility", showDefaultSlots);
        Button loadingBtn = UiComponents.createButton("TRẠNG THÁI TẢI", "btn-utility", () ->
                slotListHost.getChildren().setAll(UiComponents.createStateView(
                        StateKind.LOADING,
                        "ĐANG ĐỌC DỮ LIỆU LƯU TRỮ...",
                        "Đang kiểm tra tính toàn vẹn của các tệp lưu cục bộ.",
                        null, null
                ))
        );
        Button errorBtn = UiComponents.createButton("TRẠNG THÁI LỖI", "btn-utility", () ->
                slotListHost.getChildren().setAll(UiComponents.createStateView(
                        StateKind.ERROR,
                        "KHÔNG THỂ ĐỌC TỆP LƯU",
                        "Tệp lưu trữ bị gián đoạn hoặc không truy cập được. Hãy thử tải lại.",
                        "THỬ LẠI",
                        showDefaultSlots
                ))
        );
        HBox stateToolbar = new HBox(8, normalBtn, loadingBtn, errorBtn);
        stateToolbar.setAlignment(Pos.CENTER);

        VBox inner = new VBox(15,
                IconFactory.createRibbonBanner("HÀNH TRANG", 270),
                stateToolbar,
                slotListHost,
                feedback,
                createBackPlaqueButton(navigator)
        );
        inner.setAlignment(Pos.CENTER);
        inner.setPadding(new Insets(26, 30, 26, 30));

        return wrapInRpgWindow(inner, 780, navigator,
                "↑↓ Chọn hồ sơ  ·  Enter Mở  ·  Esc Quay lại  ·  F1 Trợ giúp");
    }

    /* ======================================================================
       3. SETTINGS — RPG Preferences Window
       ====================================================================== */
    public static Node createSettingsScreen(SceneNavigator navigator, GameSettings settings) {
        return createSettingsScreen(navigator, settings, navigator::navigateToMainMenu);
    }

    public static Node createSettingsScreen(SceneNavigator navigator, GameSettings settings, Runnable onBack) {
        Label statusBanner = new Label("Mọi thay đổi được áp dụng tức thì cho phiên hiện tại.");
        statusBanner.getStyleClass().addAll("inline-banner", "banner-info");
        statusBanner.setMaxWidth(Double.MAX_VALUE);

        Runnable markSaved = () -> {
            statusBanner.getStyleClass().setAll("inline-banner", "banner-success");
            statusBanner.setText("Đã cập nhật cài đặt thành công.");
        };

        Label musicValue = new Label(formatPercent(settings.getMusicVolume()));
        musicValue.getStyleClass().add("numeric-value");
        Slider musicSlider = createPercentSlider(settings.getMusicVolume());
        musicSlider.valueProperty().addListener((obs, oldV, newV) -> {
            settings.setMusicVolume(newV.doubleValue());
            musicValue.setText(formatPercent(newV.doubleValue()));
            com.monsterra.ui.audio.BgmPlayer.updateVolume();
            markSaved.run();
        });

        Label sfxValue = new Label(formatPercent(settings.getSfxVolume()));
        sfxValue.getStyleClass().add("numeric-value");
        Slider sfxSlider = createPercentSlider(settings.getSfxVolume());
        sfxSlider.valueProperty().addListener((obs, oldV, newV) -> {
            settings.setSfxVolume(newV.doubleValue());
            sfxValue.setText(formatPercent(newV.doubleValue()));
            markSaved.run();
        });

        VBox audioCol = new VBox(14,
                UiComponents.createSectionHeader("ÂM THANH"),
                createSliderRow("Nhạc nền (BGM)", musicValue, musicSlider),
                createSliderRow("Hiệu ứng (SFX)", sfxValue, sfxSlider)
        );
        audioCol.getStyleClass().add("surface-recessed");

        CheckBox autoSaveCheck = new CheckBox("Tự động lưu sau mỗi trận đấu");
        autoSaveCheck.getStyleClass().add("retro-checkbox");
        autoSaveCheck.setSelected(settings.isAutoSaveEnabled());
        autoSaveCheck.selectedProperty().addListener((obs, oldV, newV) -> {
            settings.setAutoSaveEnabled(newV);
            markSaved.run();
        });

        CheckBox reducedMotionCheck = new CheckBox("Giảm chuyển động (Reduced Motion)");
        reducedMotionCheck.getStyleClass().add("retro-checkbox");
        reducedMotionCheck.setSelected(navigator.isReducedMotion());
        reducedMotionCheck.selectedProperty().addListener((obs, oldV, newV) -> {
            navigator.setReducedMotion(newV);
            markSaved.run();
        });

        Button resetBtn = UiComponents.createButton("KHÔI PHỤC MẶC ĐỊNH", "btn-secondary", () -> {
            musicSlider.setValue(0.8);
            sfxSlider.setValue(0.8);
            autoSaveCheck.setSelected(true);
            reducedMotionCheck.setSelected(false);
            statusBanner.getStyleClass().setAll("inline-banner", "banner-info");
            statusBanner.setText("Đã khôi phục cấu hình mặc định (BGM 80%, SFX 80%).");
        });

        VBox systemCol = new VBox(14,
                UiComponents.createSectionHeader("HỆ THỐNG"),
                autoSaveCheck,
                reducedMotionCheck,
                resetBtn
        );
        systemCol.getStyleClass().add("surface-recessed");

        GridPane formGrid = new GridPane();
        formGrid.setHgap(16);
        formGrid.setVgap(14);
        for (int i = 0; i < 2; i++) {
            ColumnConstraints col = new ColumnConstraints();
            col.setPercentWidth(50);
            col.setHgrow(Priority.ALWAYS);
            formGrid.getColumnConstraints().add(col);
        }
        formGrid.add(audioCol, 0, 0);
        formGrid.add(systemCol, 1, 0);

        VBox inner = new VBox(16,
                IconFactory.createRibbonBanner("CÀI ĐẶT", 250),
                formGrid,
                statusBanner,
                createBackPlaqueButton(navigator, onBack)
        );
        inner.setAlignment(Pos.CENTER);
        inner.setPadding(new Insets(26, 30, 26, 30));

        return wrapInRpgWindow(inner, 820, navigator, onBack,
                "Tab Chuyển mục  ·  ←→ Điều chỉnh  ·  Esc Quay lại  ·  M Âm thanh");
    }

    /* ======================================================================
       4. COLLECTION — Monster Encyclopedia RPG Window
       ====================================================================== */
    public static Node createCollectionScreen(SceneNavigator navigator) {
        Label subtitle = new Label("Các loài quái thú và huy hiệu đã thu thập trong thung lũng MONSTERRA.");
        subtitle.setWrapText(true);
        subtitle.getStyleClass().add("body-text");

        VBox list = new VBox(12);
        GameSessionUseCase session = navigator.getSessionService();
        if (session != null && session.getCurrentGameState() != null) {
            GameState state = session.getCurrentGameState();
            for (Monster m : state.getTrainer().getCollection()) {
                String meta = String.format(
                        "Cấp đột phá A%d • Lv.%d • HP %d/%d • EXP %d • Hệ: %s",
                        m.getAscensionPhase(),
                        m.getLevel(),
                        m.getCurrentHp(),
                        m.getMaxHp(),
                        m.getExperience(),
                        m.getTypes().stream().map(Type::name).reduce((a, b) -> a + "/" + b).orElse("-")
                );
                boolean canAscend = session.canMonsterAscend(m);
                list.getChildren().add(createInteractiveEntry(
                        m.getNickname() + " (" + m.getSpecies().getName() + ")",
                        meta,
                        canAscend ? "ĐỘT PHÁ" : (state.getTrainer().getTeam().containsMonster(m) ? "ĐỘI HÌNH" : "KHO LƯU"),
                        canAscend ? "pill-warning" : "pill-success",
                        () -> {
                            if (canAscend) {
                                AscensionResult res = session.ascendMonster(m.getId());
                                if (res.isSuccess()) {
                                    session.saveCurrentGame();
                                    navigator.navigateToCollection();
                                }
                            }
                        }
                ));
            }

            list.getChildren().add(UiComponents.createSectionHeader("HUY HIỆU & VÙNG ĐẤT"));
            for (GymProgressionUseCase.GymStatus gym : session.getGymStatuses()) {
                String pill;
                String pillClass;
                if (gym.defeated()) {
                    pill = "ĐÃ CHINH PHỤC";
                    pillClass = "pill-success";
                } else if (gym.eligible()) {
                    pill = "SẴN SÀNG";
                    pillClass = "pill-warning";
                } else {
                    pill = "CHƯA MỞ KHÓA";
                    pillClass = "pill-neutral";
                }
                list.getChildren().add(createInteractiveEntry(
                        gym.gym().getName() + " — " + gym.gym().getLeaderName(),
                        "Thử thách Lv." + gym.gym().getRequiredLevel()
                                + " • Huy hiệu: " + gym.gym().getBadge().getName(),
                        pill,
                        pillClass,
                        () -> {}
                ));
            }
            for (GymProgressionUseCase.RegionStatus region : session.getRegionStatuses()) {
                String stateText = region.completed()
                        ? "HOÀN THÀNH"
                        : region.unlocked() ? region.gymsCleared() + "/" + region.gymCount() + " GYM" : "CHƯA MỞ KHÓA";
                list.getChildren().add(createInteractiveEntry(
                        region.region().getName(),
                        region.region().getDescription(),
                        stateText,
                        region.completed() ? "pill-success" : region.unlocked() ? "pill-warning" : "pill-neutral",
                        () -> {}
                ));
            }
        } else {
            list.getChildren().addAll(
                    createInteractiveEntry("#001 SPROUTLE — Hệ Cỏ", "HP 48 • ATK 46 • SPD 52 • Rừng Ngọc Lục Bảo", "ĐÃ KHÁM PHÁ", "pill-success", () -> {}),
                    createInteractiveEntry("#002 SHROOMIE — Hệ Nấm", "HP 56 • ATK 42 • SPD 38 • Thung Lũng Hoàng Hôn", "ĐÃ KHÁM PHÁ", "pill-success", () -> {}),
                    UiComponents.createStateView(StateKind.EMPTY, "CHƯA KHÁM PHÁ THÊM LOÀI MỚI",
                            "Hãy bước vào hành trình từ nút CHƠI NGAY để thu phục thêm quái thú mới.", null, null)
            );
        }

        VBox inner = new VBox(16,
                IconFactory.createRibbonBanner("BỘ SƯU TẬP", 270),
                subtitle,
                list,
                createBackPlaqueButton(navigator)
        );
        inner.setAlignment(Pos.CENTER);
        inner.setPadding(new Insets(26, 30, 26, 30));

        return wrapInRpgWindow(inner, 780, navigator,
                "Chuột Chọn mục  ·  Esc Quay lại  ·  M Âm thanh  ·  F1 Trợ giúp");
    }

    /* ======================================================================
       5. SHOP — Forest Outpost Supply Shop RPG Window
       ====================================================================== */
    public static Node createShopScreen(SceneNavigator navigator) {
        Label banner = new Label("Chọn vật phẩm để xem công dụng cho chuyến thám hiểm.");
        banner.getStyleClass().addAll("inline-banner", "banner-info");
        banner.setMaxWidth(Double.MAX_VALUE);

        VBox list = new VBox(12,
                createInteractiveEntry("BÌNH HỒI PHỤC (+30 HP)", "Hồi phục sinh lực cho quái thú trong trận chiến.", "50 VÀNG", "pill-warning", () -> {
                    banner.getStyleClass().setAll("inline-banner", "banner-success");
                    banner.setText("Đã xem: Bình Hồi Phục (+30 HP) — Giá 50 Vàng.");
                }),
                createInteractiveEntry("CẦU THU PHỤC CƠ BẢN", "Dùng để thu phục quái thú hoang dã trong rừng.", "100 VÀNG", "pill-warning", () -> {
                    banner.getStyleClass().setAll("inline-banner", "banner-success");
                    banner.setText("Đã xem: Cầu Thu Phục Cơ Bản — Giá 100 Vàng.");
                })
        );

        VBox inner = new VBox(16,
                IconFactory.createRibbonBanner("CỬA HÀNG", 260),
                list,
                banner,
                createBackPlaqueButton(navigator)
        );
        inner.setAlignment(Pos.CENTER);
        inner.setPadding(new Insets(26, 30, 26, 30));

        return wrapInRpgWindow(inner, 760, navigator,
                "Chuột Chọn vật phẩm  ·  Esc Quay lại  ·  M Âm thanh  ·  F1 Trợ giúp");
    }

    /* ======================================================================
       Shared Frameless RPG Window Wrapper (Full Sunset Backdrop, Zero Top/Bottom Bars)
       ====================================================================== */
    private static StackPane wrapInRpgWindow(Region innerContent, double maxWidth, SceneNavigator navigator) {
        return wrapInRpgWindow(innerContent, maxWidth, navigator, navigator::navigateToMainMenu,
                "Chuột Chọn  ·  Enter Xác nhận  ·  Esc Quay lại  ·  M Âm thanh  ·  F1 Trợ giúp");
    }

    private static StackPane wrapInRpgWindow(
            Region innerContent, double maxWidth, SceneNavigator navigator, Runnable onBack) {
        return wrapInRpgWindow(innerContent, maxWidth, navigator, onBack,
                "Chuột Chọn  ·  Enter Xác nhận  ·  Esc Quay lại  ·  M Âm thanh  ·  F1 Trợ giúp");
    }

    private static StackPane wrapInRpgWindow(
            Region innerContent, double maxWidth, SceneNavigator navigator, String controlsText) {
        return wrapInRpgWindow(innerContent, maxWidth, navigator, navigator::navigateToMainMenu, controlsText);
    }

    private static StackPane wrapInRpgWindow(
            Region innerContent, double maxWidth, SceneNavigator navigator, Runnable onBack, String controlsText) {
        Node sunsetBg = IconFactory.createSunsetBackdropPane();

        Region darkScrim = new Region();
        darkScrim.getStyleClass().add("subscreen-scrim");
        darkScrim.setOnMouseClicked(e -> onBack.run());

        StackPane parchmentWindow = IconFactory.createNineSlicePanel(
                "/media/image/ui/panel_parchment.png",
                innerContent,
                10,
                2
        );
        parchmentWindow.setMaxWidth(maxWidth);
        parchmentWindow.setMaxHeight(StackPane.USE_PREF_SIZE);

        StackPane centerHost = new StackPane(parchmentWindow);
        centerHost.setPadding(new Insets(28, 32, 72, 32));
        centerHost.setPickOnBounds(false);

        StackPane root = new StackPane(sunsetBg, darkScrim, centerHost);
        ControlsBarText controlsTextLabel = new ControlsBarText(controlsText);
        StackPane controlsBar = IconFactory.createControlsBar(controlsTextLabel);
        root.getChildren().add(controlsBar);
        root.addEventFilter(KeyEvent.KEY_PRESSED, e -> {
            if (e.getCode() == KeyCode.ESCAPE) {
                onBack.run();
                e.consume();
            } else if (e.getCode() == KeyCode.M) {
                navigator.toggleAudioMute();
                e.consume();
            } else if (e.getCode() == KeyCode.H || e.getCode() == KeyCode.F1) {
                navigator.openHelpDialog();
                e.consume();
            }
        });

        MenuMotion.playGentleReveal(parchmentWindow, navigator.isReducedMotion());
        return root;
    }

    private static VBox createInteractiveEntry(String heading, String meta, String badgeText, String pillStyle, Runnable onClick) {
        Label title = new Label(heading);
        title.getStyleClass().add("rpg-card-title");
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        Label pill = UiComponents.createStatusPill(badgeText, pillStyle);
        HBox top = new HBox(10, title, spacer, pill);
        top.setAlignment(Pos.CENTER_LEFT);

        Label metaLabel = new Label(meta);
        metaLabel.getStyleClass().add("body-text");

        VBox box = new VBox(5, top, metaLabel);
        box.setFocusTraversable(true);
        box.getStyleClass().add("selectable-card");
        box.setOnMouseClicked(e -> onClick.run());
        box.setOnKeyPressed(e -> {
            if (e.getCode() == KeyCode.ENTER || e.getCode() == KeyCode.SPACE) {
                onClick.run();
                e.consume();
            }
        });
        return box;
    }

    private static Button createBackPlaqueButton(SceneNavigator navigator) {
        return createBackPlaqueButton(navigator, navigator::navigateToMainMenu);
    }

    private static Button createBackPlaqueButton(SceneNavigator navigator, Runnable onBack) {
        return createPlaqueActionButton(
                "QUAY LẠI",
                "/media/image/ui/btn_stone_wide.png",
                196, 54,
                16.5,
                navigator,
                onBack
        );
    }

    private static Button createPlaqueActionButton(
            String label,
            String spritePath,
            double width,
            double height,
            double fontSize,
            SceneNavigator navigator,
            Runnable onAction
    ) {
        Button btn = new Button();
        btn.getStyleClass().add("sprite-btn");
        IconFactory.buildPlaqueButton(
                btn,
                spritePath,
                width,
                height,
                IconFactory.createSharpPixelLabel(fontSize, 2.2, label),
                label
        );
        btn.setOnAction(e -> onAction.run());

        btn.hoverProperty().addListener((obs, o, hovered) -> {
            if (navigator.isReducedMotion()) return;
            animateButton(btn, hovered ? 1.05 : 1.0, hovered ? -2.0 : 0.0, 130);
        });
        btn.armedProperty().addListener((obs, o, armed) -> {
            if (navigator.isReducedMotion()) return;
            animateButton(btn, armed ? 0.96 : (btn.isHover() ? 1.05 : 1.0), armed ? 2.0 : (btn.isHover() ? -2.0 : 0.0), 80);
        });
        return btn;
    }

    private static void animateButton(Node node, double scaleTarget, double yTarget, double millis) {
        Duration d = Duration.millis(millis);
        ScaleTransition st = new ScaleTransition(d, node);
        st.setToX(scaleTarget);
        st.setToY(scaleTarget);
        st.setInterpolator(EASE_OUT);

        TranslateTransition tt = new TranslateTransition(d, node);
        tt.setToY(yTarget);
        tt.setInterpolator(EASE_OUT);

        new ParallelTransition(st, tt).play();
    }

    private static Slider createPercentSlider(double initial) {
        Slider slider = new Slider(0.0, 1.0, initial);
        slider.getStyleClass().add("retro-slider");
        return slider;
    }

    private static VBox createSliderRow(String labelText, Label valueLabel, Slider slider) {
        Label title = new Label(labelText);
        title.getStyleClass().add("rpg-card-title");
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox header = new HBox(8, title, spacer, valueLabel);
        header.setAlignment(Pos.CENTER_LEFT);
        return new VBox(8, header, slider);
    }

    private static String formatPercent(double value) {
        return Math.round(value * 100.0) + "%";
    }
}
