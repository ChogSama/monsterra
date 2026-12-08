package com.monsterra.ui.overworld;

import com.monsterra.domain.model.monster.Monster;
import com.monsterra.ui.board.PixelBar;
import com.monsterra.ui.component.IconFactory;
import com.monsterra.ui.session.PlayerSession;
import javafx.beans.property.IntegerProperty;
import javafx.beans.property.SimpleIntegerProperty;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.control.Label;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.StackPane;
import javafx.scene.text.Font;

import java.text.NumberFormat;
import java.util.Locale;

/** Overworld trainer card and separate gold counter (top-left). */
public final class PlayerHud extends Pane {
    private static final String PLATE = "/media/image/ui/hud_plate_lv.png";
    private static final double W = 136;
    private static final double H = 44;
    private static final double GOLD_W = 112;
    private static final double GAP = 8;

    private final IntegerProperty scale = new SimpleIntegerProperty(2);
    private final Label name = label();
    private final Label level = label();
    private final Label gold = label();
    private String lastKey = "";

    public PlayerHud(String trainerName, Image head) {
        int k = scale.get();
        double totalWidth = (W + GAP + GOLD_W) * k;
        setPrefSize(totalWidth, H * k);
        setMinSize(totalWidth, H * k);
        setMaxSize(totalWidth, H * k);
        setMouseTransparent(true);

        ImageView plate = new ImageView(IconFactory.load(PLATE));
        plate.setSmooth(false);
        plate.setFitWidth(W * k);
        plate.setFitHeight(H * k);
        ImageView face = new ImageView(head);
        face.setSmooth(false);
        face.setFitWidth(32 * k);
        face.setFitHeight(32 * k);
        place(face, 6, 6);

        name.setText(trainerName == null ? "" : trainerName.toUpperCase());
        place(name, 46, 1);
        place(level, 46, 17);

        ImageView goldSprite = IconFactory.createPixelSprite("/media/image/ui/btn_gold.png", 16 * k, 16 * k);
        goldSprite.setAccessibleText("Vàng");
        Label goldMark = label();
        goldMark.setText("G");
        goldMark.setFont(Font.font("VT323", 10 * k));
        StackPane goldBadge = new StackPane(goldSprite, goldMark);
        goldBadge.setMinSize(16 * k, 16 * k);
        goldBadge.setPrefSize(16 * k, 16 * k);
        goldBadge.setMaxSize(16 * k, 16 * k);

        gold.setFont(Font.font("VT323", 12.5 * k));
        gold.setStyle("-fx-text-fill: #FFF1A8; -fx-effect: dropshadow(gaussian, #1C2438, 1, 1, 0, 1);");
        HBox goldContent = new HBox(5 * k, goldBadge, gold);
        goldContent.setAlignment(Pos.CENTER_LEFT);
        goldContent.setPadding(new Insets(0, 5 * k, 0, 5 * k));
        goldContent.setLayoutX((W + GAP) * k);
        goldContent.setLayoutY(0);

        getChildren().addAll(plate, face, name, level, goldContent);
        refresh();
    }

    private void place(javafx.scene.Node n, double x, double y) {
        n.setLayoutX(x * scale.get());
        n.setLayoutY(y * scale.get());
    }

    private Label label() {
        Label l = new Label();
        l.setFont(Font.font("VT323", 12.5 * scale.get()));
        l.setStyle("-fx-text-fill: #1C2438;");
        l.setMouseTransparent(true);
        return l;
    }

    /** Re-reads the trainer level (highest monster level owned) and gold from the live session. */
    public void refresh() {
        PlayerSession session;
        try {
            session = PlayerSession.current();
        } catch (RuntimeException e) {
            return;
        }
        if (session == null) {
            return;
        }
        int money = session.trainer().getMoney();
        int lv = 1;
        for (Monster m : session.team().getMembers()) {
            lv = Math.max(lv, m.getLevel());
        }
        for (Monster m : session.trainer().getCollection()) {
            lv = Math.max(lv, m.getLevel());
        }
        String key = lv + "|" + money;
        if (key.equals(lastKey)) {
            return;
        }
        lastKey = key;
        gold.setText(formatGold(money));
        gold.setAccessibleText("Số vàng: " + formatGold(money));
        level.setText("Lv " + lv);
    }

    static String formatGold(int money) {
        return NumberFormat.getIntegerInstance(Locale.forLanguageTag("vi-VN")).format(money);
    }
}
