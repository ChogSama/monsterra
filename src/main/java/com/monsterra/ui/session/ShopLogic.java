package com.monsterra.ui.session;

import com.monsterra.domain.model.item.Item;
import com.monsterra.domain.model.item.ItemType;
import com.monsterra.domain.model.player.Trainer;

/** Buy / sell rules for the shop screen: stock is unlimited, selling pays half the price. */
public final class ShopLogic {
    public static final int MAX_STACK = 99;

    private ShopLogic() {
    }

    public static int sellPrice(Item item) {
        return item.getType() == ItemType.KEY_ITEM ? 0 : item.getPrice() / 2;
    }

    public static boolean canSell(Item item) {
        return item.getType() != ItemType.KEY_ITEM && sellPrice(item) > 0;
    }

    /** Most the player can still buy right now (money and the 99 stack limit). */
    public static int maxBuy(Trainer t, Item item) {
        if (item.getPrice() <= 0) {
            return 0;
        }
        int room = MAX_STACK - t.getInventory().getItemCount(item.getId());
        return Math.max(0, Math.min(room, t.getMoney() / item.getPrice()));
    }

    /** @return null on success, otherwise the reason it failed. */
    public static String buy(Trainer t, Item item, int qty) {
        if (qty <= 0) {
            return "Số lượng không hợp lệ.";
        }
        if (qty > MAX_STACK - t.getInventory().getItemCount(item.getId())) {
            return "Bạn không thể mang thêm " + item.getName() + ".";
        }
        if (!t.spendMoney(item.getPrice() * qty)) {
            return "Bạn không đủ vàng.";
        }
        t.getInventory().addItem(item.getId(), qty);
        return null;
    }

    /** @return null on success, otherwise the reason it failed. */
    public static String sell(Trainer t, Item item, int qty) {
        if (!canSell(item)) {
            return "Vật phẩm này không thể bán.";
        }
        if (qty <= 0 || !t.getInventory().removeItem(item.getId(), qty)) {
            return "Bạn không có đủ vật phẩm để bán.";
        }
        t.addMoney(sellPrice(item) * qty);
        return null;
    }
}
