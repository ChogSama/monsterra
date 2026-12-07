package com.monsterra.ui.board;

import com.monsterra.domain.model.monster.StatusEffect;
import com.monsterra.domain.model.monster.Type;
import com.monsterra.ui.component.IconFactory;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.geometry.Rectangle2D;
import javafx.scene.image.ImageView;
import javafx.util.Duration;

/** Sprite paths, Vietnamese labels and small sprite widgets shared by all the pixel screens. */
public final class Sprites {
    public static final String BATTLE_DIR = "/media/image/ui/battle/";

    private Sprites() {
    }

    /** Sprite folder of a species: the id without its {@code sp_} prefix. */
    public static String key(String speciesId) {
        return speciesId != null && speciesId.startsWith("sp_") ? speciesId.substring(3) : speciesId;
    }

    public static String monster(String speciesId, String view) {
        return "/media/image/monsters/" + key(speciesId) + "/" + view + ".png";
    }

    /** Battle-size (96x96) art when it exists, otherwise the 64x64 sprite. */
    public static String battle(String speciesId, String view) {
        String hd = "/media/image/monsters/" + key(speciesId) + "/" + view + "_hd.png";
        return Sprites.class.getResource(hd) != null ? hd : monster(speciesId, view);
    }

    public static String typeName(Type type) {
        return switch (type) {
            case NORMAL -> "THƯỜNG";
            case FIRE -> "LỬA";
            case WATER -> "NƯỚC";
            case GRASS -> "CỎ";
            case ELECTRIC -> "ĐIỆN";
            case EARTH -> "ĐẤT";
            case AIR -> "GIÓ";
            case LIGHT -> "SÁNG";
            case DARK -> "TỐI";
        };
    }

    public static String statusName(StatusEffect status) {
        return switch (status) {
            case NONE -> "";
            case BURN -> "BỎNG";
            case POISON -> "ĐỘC";
            case PARALYSIS -> "TÊ";
            case SLEEP -> "NGỦ";
            case FREEZE -> "ĐÓNG";
            case STUN -> "CHOÁNG";
            case SILENCE -> "CÂM";
            case REGENERATION -> "HỒI";
            case PROTECTION -> "GIÁP";
            case IMMUNITY -> "MIỄN";
            case EVASION -> "NÉ";
        };
    }

    public static String typeBadgePath(Type type) {
        return BATTLE_DIR + "type_" + type.name().toLowerCase() + ".png";
    }

    /** Badge sprite for a status, or null for {@link StatusEffect#NONE}. */
    public static String statusBadgePath(StatusEffect status) {
        return status == StatusEffect.NONE ? null : BATTLE_DIR + "status_" + status.name().toLowerCase() + ".png";
    }

    public static ImageView typeBadge(LogicalBoard board, Type type) {
        return board.sprite(typeBadgePath(type));
    }

    public static ImageView statusBadge(LogicalBoard board, StatusEffect status) {
        String path = statusBadgePath(status);
        return path == null ? null : board.sprite(path);
    }

    /** A 32x32 icon frame that can bob between its two frames (ART_SPEC 2.3). */
    public static final class MonsterIcon extends ImageView {
        private Timeline bob;
        private boolean second;

        public MonsterIcon(LogicalBoard board, String speciesId) {
            super(IconFactory.load(monster(speciesId, "icon")));
            setSmooth(false);
            setViewport(new Rectangle2D(0, 0, 32, 32));
            fitWidthProperty().bind(board.scale().multiply(32));
            fitHeightProperty().bind(board.scale().multiply(32));
            sceneProperty().addListener((o, a, scene) -> {
                if (scene == null) {
                    stopBobbing();
                }
            });
        }

        public void setSpecies(String speciesId) {
            setImage(IconFactory.load(monster(speciesId, "icon")));
        }

        public void setBobbing(boolean on) {
            if (!on) {
                stopBobbing();
                setViewport(new Rectangle2D(0, 0, 32, 32));
                return;
            }
            if (bob != null) {
                return;
            }
            bob = new Timeline(new KeyFrame(Duration.millis(330), e -> {
                second = !second;
                setViewport(new Rectangle2D(0, second ? 32 : 0, 32, 32));
            }));
            bob.setCycleCount(Timeline.INDEFINITE);
            bob.play();
        }

        private void stopBobbing() {
            if (bob != null) {
                bob.stop();
                bob = null;
            }
        }
    }
}
