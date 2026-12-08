package com.monsterra.ui.session;

import com.monsterra.domain.model.item.Item;
import com.monsterra.domain.model.item.ItemType;
import com.monsterra.domain.model.monster.Monster;
import com.monsterra.domain.model.monster.StatusEffect;
import com.monsterra.domain.mechanic.progression.LevelUpResult;

import java.util.List;

/** Using a bag item on a monster outside of battle (inside a battle the engine does it). */
public final class ItemEffects {
    /** Result of using an item. */
    public record Outcome(boolean used, String message, List<LevelUpResult> levels) {
        static Outcome no(String message) {
            return new Outcome(false, message, List.of());
        }
    }

    private ItemEffects() {
    }

    /** Whether the item makes sense on this monster, or the reason it does not (null = fine). */
    public static String blockReason(Item item, Monster m) {
        String name = m.getNickname().toUpperCase();
        return switch (item.getType()) {
            case POTION -> m.isFainted() ? name + " đã ngất, không thể dùng bình hồi phục."
                    : m.getCurrentHp() >= m.getMaxHp() ? "HP của " + name + " đã đầy." : null;
            case STATUS_CURE -> m.getStatusEffect() == StatusEffect.NONE ? name + " đang khỏe mạnh." : null;
            case STAT_BOOST -> "Chỉ dùng được trong trận đấu.";
            case EXP_CANDY -> m.getLevel() >= m.getLevelCap() ? name + " đã đạt cấp tối đa." : null;
            default -> "Không thể dùng vật phẩm này lên quái thú.";
        };
    }

    /** Applies the item and takes one from the bag. */
    public static Outcome use(Item item, Monster m, PlayerSession session) {
        String block = blockReason(item, m);
        if (block != null) {
            return Outcome.no(block);
        }
        String name = m.getNickname().toUpperCase();
        if (item.getType() == ItemType.EXP_CANDY) {
            if (session.bag().getItemCount(item.getId()) <= 0) {
                return Outcome.no("Bạn không còn " + item.getName() + ".");
            }
            var levels = session.service().useExperienceCandy(m.getId(), item.getEffectValue());
            return new Outcome(true, name + " nhận " + item.getEffectValue() + " EXP.", levels);
        }
        if (!session.bag().removeItem(item.getId(), 1)) {
            return Outcome.no("Bạn không còn " + item.getName() + ".");
        }
        if (item.getType() == ItemType.POTION) {
            int healed = m.heal(item.getEffectValue());
            return new Outcome(true, name + " hồi " + healed + " HP.", List.of());
        }
        if (item.getType() == ItemType.STATUS_CURE) {
            m.setStatusEffect(StatusEffect.NONE);
            return new Outcome(true, name + " đã khỏe lại.", List.of());
        }
        return Outcome.no("Không thể dùng vật phẩm này lên quái thú.");
    }
}
