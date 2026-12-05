package com.monsterra.ui.navigation;

import com.monsterra.ui.controller.MainMenuController;
import com.monsterra.common.settings.GameSettings;
import com.monsterra.application.session.ApplicationState;
import com.monsterra.application.session.GameSessionUseCase;
import com.monsterra.ui.component.MenuMotion;
import com.monsterra.ui.component.UiComponents;
import com.monsterra.ui.overworld.OverworldEvents;
import com.monsterra.ui.screen.BattleScreen;
import com.monsterra.ui.screen.OverworldScreen;
import com.monsterra.ui.screen.SecondaryScreens;
import javafx.animation.FadeTransition;
import javafx.animation.Interpolator;
import javafx.application.Platform;
import javafx.fxml.FXMLLoader;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.util.Duration;

import java.io.IOException;
import java.net.URL;

/**
 * Single-shell desktop navigator providing calm, purposeful transitions (150ms fade),
 * centralized modal dialog hosting, and synchronized audio/accessibility preferences.
 */
public class SceneNavigator {

    private final StackPane shellRoot = new StackPane();
    private final StackPane contentHost = new StackPane();
    private final Region transitionVeil = new Region();
    private final StackPane modalHost = new StackPane();
    private final GameSettings settings;
    private final GameSessionUseCase sessionService;

    private boolean reducedMotion = false;
    private boolean transitioning = false;
    private double lastMusicVolume = 0.8;
    private double lastSfxVolume = 0.8;
    private OverworldEvents overworldEvents;

    public SceneNavigator(GameSettings settings) {
        this(settings, null);
    }

    public SceneNavigator(GameSettings settings, GameSessionUseCase sessionService) {
        this.settings = settings;
        this.sessionService = sessionService;
        this.overworldEvents = sessionService != null ? createSessionOverworldBridge(sessionService) : OverworldEvents.NONE;
        shellRoot.getStyleClass().add("app-shell");

        transitionVeil.getStyleClass().add("transition-veil");
        transitionVeil.setMouseTransparent(true);
        transitionVeil.setOpacity(0.0);

        modalHost.setVisible(false);
        modalHost.setManaged(false);

        shellRoot.getChildren().addAll(contentHost, transitionVeil, modalHost);

        // Global Escape to close active modal dialog
        shellRoot.addEventFilter(KeyEvent.KEY_PRESSED, event -> {
            if (modalHost.isVisible() && event.getCode() == KeyCode.ESCAPE) {
                closeModal();
                event.consume();
            }
        });
    }

    public Parent getRoot() {
        return shellRoot;
    }

    public GameSettings getSettings() {
        return settings;
    }

    public GameSessionUseCase getSessionService() {
        return sessionService;
    }

    private static OverworldEvents createSessionOverworldBridge(GameSessionUseCase sessionService) {
        return new OverworldEvents() {
            @Override
            public void onHeal() {
                if (sessionService.getApplicationState() == ApplicationState.EXPLORATION) {
                    sessionService.healTeam();
                    sessionService.saveCurrentGame();
                }
            }

            @Override
            public void onItemObtained(String itemId, int quantity) {
                if (sessionService.getApplicationState() == ApplicationState.EXPLORATION) {
                    sessionService.addItemToInventory(itemId, quantity);
                }
            }
        };
    }

    /** Gameplay hooks for the overworld (wild encounters, items, healing, shop, locations). */
    public OverworldEvents getOverworldEvents() {
        return overworldEvents;
    }

    public void setOverworldEvents(OverworldEvents events) {
        this.overworldEvents = events == null ? OverworldEvents.NONE : events;
    }

    public boolean isReducedMotion() {
        return reducedMotion;
    }

    public void setReducedMotion(boolean reducedMotion) {
        this.reducedMotion = reducedMotion;
    }

    public boolean isAudioMuted() {
        return settings.getMusicVolume() <= 0.001 && settings.getSfxVolume() <= 0.001;
    }

    public boolean toggleAudioMute() {
        if (isAudioMuted()) {
            settings.setMusicVolume(lastMusicVolume > 0.01 ? lastMusicVolume : 0.8);
            settings.setSfxVolume(lastSfxVolume > 0.01 ? lastSfxVolume : 0.8);
        } else {
            lastMusicVolume = settings.getMusicVolume();
            lastSfxVolume = settings.getSfxVolume();
            settings.setMusicVolume(0.0);
            settings.setSfxVolume(0.0);
        }
        return isAudioMuted();
    }

    public void showInitialMainMenu() {
        Node menuView = loadMainMenu();
        contentHost.getChildren().setAll(menuView);
    }

    public void navigateToMainMenu() {
        closeModal();
        transitionTo(loadMainMenu());
    }

    public void navigateToNewGame() {
        closeModal();
        transitionTo(SecondaryScreens.createNewGameScreen(this));
    }

    public void navigateToCharacterSetup(String slotId, String slotLabel, boolean overwrite) {
        closeModal();
        OverworldScreen.resetSession(slotId);
        transitionTo(SecondaryScreens.createCharacterSetupScreen(this, slotId, slotLabel, overwrite));
    }

    public void navigateToGameWorld(String slotId, String slotTitle) {
        navigateToGameWorld(slotId, slotTitle, "Huáº¥n luyá»‡n viÃªn", "LEAFELIN", "Há»† Cá»Ž",
                "/media/image/monsters/leafelin/front.png");
    }

    public void navigateToGameWorld(
            String slotId,
            String slotTitle,
            String trainerName,
            String starterName,
            String starterElement,
            String starterSpritePath
    ) {
        closeModal();
        transitionTo(OverworldScreen.create(
                this, slotId, slotTitle, trainerName, starterName, starterElement, starterSpritePath));
    }

    public void navigateToWildBattle(
            String slotId,
            String slotTitle,
            String trainerName,
            String starterName,
            String starterElement,
            String starterSpritePath,
            String areaId
    ) {
        closeModal();
        Runnable returnToOverworld = () -> navigateToGameWorld(
                slotId, slotTitle, trainerName, starterName, starterElement, starterSpritePath);
        if (sessionService != null && sessionService.getCurrentGameState() != null
                && sessionService.getApplicationState() == ApplicationState.EXPLORATION) {
            sessionService.startWildBattleForOverworldArea(areaId);
            transitionTo(BattleScreen.createActiveBattle(this, sessionService, returnToOverworld));
            return;
        }
        transitionTo(BattleScreen.createWildBattle(
                this, trainerName, starterName, starterElement, areaId, returnToOverworld));
    }

    public void navigateToContinue() {
        closeModal();
        transitionTo(SecondaryScreens.createContinueScreen(this));
    }

    public void navigateToSettings() {
        closeModal();
        transitionTo(SecondaryScreens.createSettingsScreen(this, settings));
    }

    public void navigateToCollection() {
        closeModal();
        transitionTo(SecondaryScreens.createCollectionScreen(this));
    }

    public void navigateToShop() {
        closeModal();
        transitionTo(SecondaryScreens.createShopScreen(this));
    }

    public void openHelpDialog() {
        Label body = new Label(
                "PHÃM Táº®T ÄIá»€U HÆ¯á»šNG:\n" +
                "  [1] - [4]      Chá»n nhanh má»¥c táº¡i Menu chÃ­nh\n" +
                "  [â†‘] / [â†“]      Di chuyá»ƒn giá»¯a cÃ¡c Ä‘iá»u khiá»ƒn\n" +
                "  [Enter]        XÃ¡c nháº­n lá»±a chá»n Ä‘ang táº­p trung\n" +
                "  [M]            Báº­t / táº¯t nhanh toÃ n bá»™ Ã¢m thanh\n" +
                "  [H] / [F1]     Má»Ÿ há»™p thoáº¡i hÆ°á»›ng dáº«n nÃ y\n" +
                "  [Esc]          ÄÃ³ng há»™p thoáº¡i hoáº·c quay láº¡i Menu\n\n" +
                "MONSTERRA há»— trá»£ Ä‘áº§y Ä‘á»§ thao tÃ¡c chuá»™t vÃ  bÃ n phÃ­m theo chuáº©n desktop."
        );
        body.setWrapText(true);
        body.getStyleClass().add("body-text");

        Button closeBtn = UiComponents.createButton("ÄÃ“NG [ESC]", "btn-primary", this::closeModal);
        VBox dialog = UiComponents.createDialog("HÆ¯á»šNG DáºªN & PHÃM Táº®T", "ESC", body, closeBtn);
        showModal(dialog, closeBtn);
    }

    public void openExitConfirmationDialog() {
        Label body = new Label(
                "Báº¡n cÃ³ cháº¯c cháº¯n muá»‘n Ä‘Ã³ng á»©ng dá»¥ng MONSTERRA?\n" +
                "Má»i thay Ä‘á»•i chÆ°a Ä‘Æ°á»£c lÆ°u sáº½ khÃ´ng Ä‘Æ°á»£c giá»¯ láº¡i."
        );
        body.setWrapText(true);
        body.getStyleClass().add("body-text");

        Button stayBtn = UiComponents.createButton("á»ž Láº I [ESC]", "btn-secondary", this::closeModal);
        Button quitBtn = UiComponents.createButton("THOÃT á»¨NG Dá»¤NG", "btn-danger", Platform::exit);

        VBox dialog = UiComponents.createDialog("XÃC NHáº¬N THOÃT", "ESC", body, stayBtn, quitBtn);
        showModal(dialog, stayBtn);
    }

    public void showModal(Node dialogCard, Button initialFocus) {
        StackPane scrim = new StackPane(dialogCard);
        scrim.getStyleClass().add("overlay-scrim");
        scrim.setOnMouseClicked(e -> {
            if (e.getTarget() == scrim) {
                closeModal();
            }
        });

        modalHost.getChildren().setAll(scrim);
        modalHost.setVisible(true);
        modalHost.setManaged(true);

        MenuMotion.playGentleReveal(dialogCard, reducedMotion);
        if (initialFocus != null) {
            Platform.runLater(initialFocus::requestFocus);
        }
    }

    public void closeModal() {
        if (!modalHost.isVisible()) {
            return;
        }
        modalHost.setVisible(false);
        modalHost.setManaged(false);
        modalHost.getChildren().clear();
    }

    private Node loadMainMenu() {
        try {
            URL fxml = getClass().getResource("/ui/fxml/main-menu.fxml");
            if (fxml == null) {
                throw new IllegalStateException("Missing /ui/fxml/main-menu.fxml");
            }
            FXMLLoader loader = new FXMLLoader(fxml);
            Parent view = loader.load();
            MainMenuController controller = loader.getController();
            controller.init(this, settings);
            return view;
        } catch (IOException e) {
            throw new RuntimeException("Failed to load Main Menu FXML", e);
        }
    }

    private void transitionTo(Node nextView) {
        if (transitioning) {
            return;
        }
        if (reducedMotion || contentHost.getChildren().isEmpty()) {
            contentHost.getChildren().setAll(nextView);
            return;
        }

        transitioning = true;
        transitionVeil.setMouseTransparent(false);

        FadeTransition fadeOut = new FadeTransition(Duration.millis(110), transitionVeil);
        fadeOut.setFromValue(0.0);
        fadeOut.setToValue(1.0);
        fadeOut.setInterpolator(Interpolator.EASE_IN);

        fadeOut.setOnFinished(ev -> {
            contentHost.getChildren().setAll(nextView);

            FadeTransition fadeIn = new FadeTransition(Duration.millis(140), transitionVeil);
            fadeIn.setFromValue(1.0);
            fadeIn.setToValue(0.0);
            fadeIn.setInterpolator(Interpolator.EASE_OUT);
            fadeIn.setOnFinished(done -> {
                transitionVeil.setMouseTransparent(true);
                transitioning = false;
            });
            fadeIn.play();
        });

        fadeOut.play();
    }
}
