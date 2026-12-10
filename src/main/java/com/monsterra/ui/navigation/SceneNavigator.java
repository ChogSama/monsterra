package com.monsterra.ui.navigation;

import com.monsterra.ui.controller.MainMenuController;
import com.monsterra.common.settings.GameSettings;
import com.monsterra.application.session.ApplicationState;
import com.monsterra.application.session.GameSessionUseCase;
import com.monsterra.application.usecase.GymProgressionUseCase;
import com.monsterra.domain.exception.GameException;
import com.monsterra.domain.model.monster.Monster;
import com.monsterra.domain.state.GameState;
import com.monsterra.ui.component.MenuMotion;
import com.monsterra.ui.component.UiComponents;
import com.monsterra.ui.overworld.OverworldEvents;
import com.monsterra.ui.screen.PartyScreen;
import com.monsterra.ui.screen.BagScreen;
import com.monsterra.ui.screen.ShopScreen;
import com.monsterra.ui.screen.CollectionScreen;
import com.monsterra.ui.screen.OwnedMonsterScreen;
import com.monsterra.ui.screen.SummaryScreen;
import com.monsterra.ui.screen.EvolutionScreen;
import com.monsterra.ui.session.PlayerSession;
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
    private WorldContext activeWorldContext;

    private record WorldContext(String slotId, String slotTitle) {
    }

    public SceneNavigator(GameSettings settings) {
        this(settings, null);
    }

    public SceneNavigator(GameSettings settings, GameSessionUseCase sessionService) {
        this.settings = settings;
        this.sessionService = sessionService;
        com.monsterra.ui.audio.BgmPlayer.start(settings);
        if (sessionService != null) {
            com.monsterra.ui.session.PlayerSession.bind(sessionService);
        }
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

    private OverworldEvents createSessionOverworldBridge(GameSessionUseCase sessionService) {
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

            @Override
            public void onOpenShop() {
                if (sessionService.getApplicationState() == ApplicationState.EXPLORATION) {
                    navigateToShop();
                }
            }

            @Override
            public void onLocationTriggered(String locationId) {
                if (sessionService.getApplicationState() != ApplicationState.EXPLORATION
                        || locationId == null || locationId.isBlank()) {
                    return;
                }
                if (locationId.startsWith("gym:")) {
                    navigateToGymChallenge(locationId.substring("gym:".length()));
                } else if (locationId.startsWith("boss:")) {
                    navigateToBossChallenge(locationId.substring("boss:".length()));
                } else if ("cave_boss".equals(locationId)) {
                    navigateToBossChallenge("boss_valley_warden");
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
        com.monsterra.ui.audio.BgmPlayer.updateVolume();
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
        navigateToGameWorld(slotId, slotTitle, "Huấn luyện viên", "CHAMELEAF", "HỆ CỎ",
                "/media/image/monsters/chameleaf/front.png");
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
        this.activeWorldContext = new WorldContext(slotId, slotTitle);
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
        Runnable returnToOverworld = () -> {
            String resolvedTrainer = trainerName;
            String resolvedLeadName = starterName;
            String resolvedElement = starterElement;
            String resolvedSprite = starterSpritePath;
            if (sessionService != null && sessionService.getCurrentGameState() != null) {
                GameState gs = sessionService.getCurrentGameState();
                resolvedTrainer = gs.getTrainer().getName();
                Monster lead = sessionService.getLeadMonster();
                if (lead != null) {
                    resolvedLeadName = lead.getNickname();
                    resolvedElement = BattleScreen.elementLabelFor(lead.getTypes());
                    resolvedSprite = "/media/image/monsters/" + BattleScreen.speciesKeyForMonster(lead) + "/front.png";
                }
            }
            navigateToGameWorld(
                    slotId, slotTitle, resolvedTrainer, resolvedLeadName, resolvedElement, resolvedSprite);
        };
        if (sessionService != null && sessionService.getCurrentGameState() != null
                && sessionService.getApplicationState() == ApplicationState.EXPLORATION) {
            try {
                sessionService.startWildBattleForOverworldArea(areaId);
            } catch (GameException ex) {
                showChallengeInfo("KHÔNG THỂ VÀO TRẬN", wildBattleStartFailureMessage(ex));
                return;
            }
            transitionTo(com.monsterra.ui.battle.PixelBattleScreen.create(this, sessionService, returnToOverworld));
            return;
        }
        transitionTo(BattleScreen.createWildBattle(
                this, trainerName, starterName, starterElement, areaId, returnToOverworld));
    }

    static String wildBattleStartFailureMessage(GameException exception) {
        if ("All monsters in your team have fainted. Heal your team first.".equals(exception.getMessage())) {
            return "Cả đội quái thú đã ngất. Hãy hồi phục tại điểm nghỉ trước khi tiếp tục chiến đấu.";
        }
        return exception.getMessage();
    }

    /**
     * Starts a Gym challenge when the session reports it as eligible; otherwise shows why not.
     */
    public void navigateToGymChallenge(String gymId) {
        if (sessionService == null || sessionService.getCurrentGameState() == null) {
            return;
        }
        GymProgressionUseCase.GymStatus status;
        try {
            status = sessionService.getGymStatus(gymId);
        } catch (GameException ex) {
            showChallengeInfo("GYM CHALLENGE", ex.getMessage());
            return;
        }
        if (!status.eligible()) {
            showChallengeInfo(status.gym().getName(), status.reason());
            return;
        }
        try {
            sessionService.challengeGym(gymId);
        } catch (GameException ex) {
            showChallengeInfo(status.gym().getName(), ex.getMessage());
            return;
        }
        transitionTo(com.monsterra.ui.battle.PixelBattleScreen.create(this, sessionService, this::returnToActiveOverworld));
    }

    /**
     * Starts a Boss challenge when the session reports it as eligible; otherwise shows why not.
     */
    public void navigateToBossChallenge(String bossId) {
        if (sessionService == null || sessionService.getCurrentGameState() == null) {
            return;
        }
        GymProgressionUseCase.BossStatus status;
        try {
            status = sessionService.getBossStatus(bossId);
        } catch (GameException ex) {
            showChallengeInfo("BOSS CHALLENGE", ex.getMessage());
            return;
        }
        if (!status.eligible()) {
            showChallengeInfo(status.boss().getName(), status.reason());
            return;
        }
        try {
            sessionService.challengeBoss(bossId);
        } catch (GameException ex) {
            showChallengeInfo(status.boss().getName(), ex.getMessage());
            return;
        }
        transitionTo(com.monsterra.ui.battle.PixelBattleScreen.create(this, sessionService, this::returnToActiveOverworld));
    }

    private void returnToActiveOverworld() {
        String slotId = activeWorldContext != null
                ? activeWorldContext.slotId()
                : (sessionService != null ? sessionService.getActiveSaveSlotId() : "default");
        String slotTitle = activeWorldContext != null ? activeWorldContext.slotTitle() : "MONSTERRA";
        String trainerName = "Huấn luyện viên";
        String leadName = "CHAMELEAF";
        String element = "HỆ CỎ";
        String sprite = "/media/image/monsters/chameleaf/front.png";
        if (sessionService != null && sessionService.getCurrentGameState() != null) {
            GameState gameState = sessionService.getCurrentGameState();
            trainerName = gameState.getTrainer().getName();
            Monster lead = sessionService.getLeadMonster();
            if (lead != null) {
                leadName = lead.getNickname();
                element = BattleScreen.elementLabelFor(lead.getTypes());
                sprite = "/media/image/monsters/" + BattleScreen.speciesKeyForMonster(lead) + "/front.png";
            }
        }
        navigateToGameWorld(slotId, slotTitle, trainerName, leadName, element, sprite);
    }

    private void showChallengeInfo(String title, String message) {
        Label body = new Label(message == null || message.isBlank()
                ? "Không thể bắt đầu thử thách lúc này."
                : message);
        body.setWrapText(true);
        body.getStyleClass().add("body-text");
        Button closeBtn = UiComponents.createButton("ĐÓNG [ESC]", "btn-primary", this::closeModal);
        VBox dialog = UiComponents.createDialog(title.toUpperCase(), "ESC", body, closeBtn);
        showModal(dialog, closeBtn);
    }

    public void navigateToContinue() {
        closeModal();
        transitionTo(SecondaryScreens.createContinueScreen(this));
    }

    public void navigateToSettings() {
        navigateToSettings(this::navigateToMainMenu);
    }

    public void navigateToSettingsFromOverworld() {
        navigateToSettings(this::exitSubScreen);
    }

    private void navigateToSettings(Runnable onBack) {
        closeModal();
        transitionTo(SecondaryScreens.createSettingsScreen(this, settings, onBack));
    }

    public void navigateToCollection() {
        if (!PlayerSession.isReady()) {
            closeModal();
            transitionTo(SecondaryScreens.createCollectionScreen(this));
            return;
        }
        closeModal();
        transitionTo(CollectionScreen.create(PlayerSession.current(), this::exitSubScreen));
    }

    public void navigateToOwnedMonsters() {
        if (!PlayerSession.isReady()) {
            return;
        }
        closeModal();
        transitionTo(OwnedMonsterScreen.create(PlayerSession.current(), this::exitSubScreen));
    }

    public void navigateToShop() {
        if (!com.monsterra.ui.session.PlayerSession.isReady()) {
            closeModal();
            transitionTo(SecondaryScreens.createShopScreen(this));
            return;
        }
        closeModal();
        transitionTo(ShopScreen.create(PlayerSession.current(), this::exitSubScreen));
    }

    public void navigateToBag() {
        closeModal();
        transitionTo(BagScreen.create(new BagScreen.Config(BagScreen.Mode.FIELD, PlayerSession.current(),
                null, m -> {}, this::exitSubScreen)));
    }

    public void navigateToParty() {
        closeModal();
        PlayerSession s = PlayerSession.current();
        transitionTo(PartyScreen.create(new PartyScreen.Config(PartyScreen.Mode.BROWSE, s.team(), null, null,
                m -> transitionTo(SummaryScreen.create(new java.util.ArrayList<>(s.team().getMembers()), Math.max(0, s.team().getMembers().indexOf(m)), this::navigateToParty)), this::exitSubScreen)));
    }

    /** Ascension flow for a monster, then back to the party. */
    public void navigateToAscension(Monster monster) {
        closeModal();
        transitionTo(EvolutionScreen.create(monster, sessionService, this::navigateToParty));
    }

    /** Leaves a sub-screen: back into the overworld. */
    public void exitSubScreen() {
        returnToActiveOverworld();
    }

    public void openHelpDialog() {
        Label body = new Label(
                "PHÍM TẮT ĐIỀU HƯỚNG:\n" +
                "  [1] - [4]      Chọn nhanh mục tại Menu chính\n" +
                "  [↑] / [↓]      Di chuyển giữa các điều khiển\n" +
                "  [Enter]        Xác nhận lựa chọn đang tập trung\n" +
                "  [M]            Bật / tắt nhanh toàn bộ âm thanh\n" +
                "  [H] / [F1]     Mở hộp thoại hướng dẫn này\n" +
                "  [Esc]          Đóng hộp thoại hoặc quay lại Menu\n\n" +
                "MONSTERRA hỗ trợ đầy đủ thao tác chuột và bàn phím theo chuẩn desktop."
        );
        body.setWrapText(true);
        body.getStyleClass().add("body-text");

        Button closeBtn = UiComponents.createButton("ĐÓNG [ESC]", "btn-primary", this::closeModal);
        VBox dialog = UiComponents.createDialog("HƯỚNG DẪN & PHÍM TẮT", "ESC", body, closeBtn);
        showModal(dialog, closeBtn);
    }

    public void openExitConfirmationDialog() {
        Label body = new Label(
                "Bạn có chắc chắn muốn đóng ứng dụng MONSTERRA?\n" +
                "Mọi thay đổi chưa được lưu sẽ không được giữ lại."
        );
        body.setWrapText(true);
        body.getStyleClass().add("body-text");

        Button stayBtn = UiComponents.createButton("Ở LẠI [ESC]", "btn-secondary", this::closeModal);
        Button quitBtn = UiComponents.createButton("THOÁT ỨNG DỤNG", "btn-danger", Platform::exit);

        VBox dialog = UiComponents.createDialog("XÁC NHẬN THOÁT", "ESC", body, stayBtn, quitBtn);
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
