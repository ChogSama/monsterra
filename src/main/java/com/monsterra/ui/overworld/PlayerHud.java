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
import javafx.scene.layout.Pane;
import javafx.scene.text.Font;

/** Overworld trainer card (top-left): avatar, name, lead monster, live HP bar and gold. */
public final class PlayerHud extends Pane {
    private static final String PLATE = "/media/image/ui/hud_plate_lv.png";
    private static final double W = 136;
    private static final double H = 44;

    private final IntegerProperty scale = new SimpleIntegerProperty(2);
    private final Label name = label();
    private final Label level = label();
    private final Label gold = label();
    private String lastKey = "";

    public PlayerHud(String trainerName, Image head) {
        int k = scale.get();
        setPrefSize(W * k, H * k);
        setMinSize(W * k, H * k);
        setMaxSize(W * k, H * k);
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
        place(gold, 104, 1);
        getChildren().addAll(plate, face, name, level, gold);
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
        gold.setText(money + "G");
        level.setText("Lv " + lv);
    }
}
