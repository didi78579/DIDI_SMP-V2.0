package cjs.DIDI_SMP.listeners;

import cjs.DIDI_SMP.gui.SalesAdminGUI;
import cjs.DIDI_SMP.gui.SalesAdminGUI.EditHolder;
import cjs.DIDI_SMP.gui.SalesAdminGUI.ListHolder;
import cjs.DIDI_SMP.managers.ShopManager;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;

import java.util.List;

/**
 * 관리자용 '판매 물품 관리' GUI 의 클릭 / 채팅 입력을 처리합니다.
 */
public class SalesAdminListener implements Listener {

    private final SalesAdminGUI gui;

    public SalesAdminListener(SalesAdminGUI gui) {
        this.gui = gui;
    }

    @EventHandler
    public void onClick(InventoryClickEvent event) {
        InventoryHolder holder = event.getView().getTopInventory().getHolder(false);
        if (!(holder instanceof ListHolder) && !(holder instanceof EditHolder)) return;

        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player player)) return;
        if (!player.hasPermission("didismp.admin")) {
            player.closeInventory();
            return;
        }

        boolean clickedTop = event.getRawSlot() >= 0 && event.getRawSlot() < event.getView().getTopInventory().getSize();

        if (holder instanceof ListHolder list) {
            handleListClick(event, player, list, clickedTop);
        } else {
            handleEditClick(event, player, (EditHolder) holder, clickedTop);
        }
    }

    @EventHandler
    public void onDrag(InventoryDragEvent event) {
        InventoryHolder holder = event.getView().getTopInventory().getHolder(false);
        if (holder instanceof ListHolder || holder instanceof EditHolder) {
            event.setCancelled(true);
        }
    }

    private void handleListClick(InventoryClickEvent event, Player player, ListHolder list, boolean clickedTop) {
        ItemStack clicked = event.getCurrentItem();

        // 내 인벤토리의 아이템 클릭 → 새 판매 물품 등록(또는 기존 물품 수정)
        if (!clickedTop) {
            if (clicked == null || clicked.getType().isAir()) return;
            gui.openEditorFor(player, clicked, list.category, list.page);
            return;
        }

        int slot = event.getRawSlot();
        if (slot == SalesAdminGUI.LIST_HUB) {
            cjs.DIDI_SMP.gui.CategoryAdminGUI.openCategories(player, ShopManager.SELL);
            return;
        }
        if (slot == SalesAdminGUI.LIST_PREV && clicked != null && clicked.getType() == Material.ARROW) {
            gui.openList(player, list.category, list.page - 1);
            return;
        }
        if (slot == SalesAdminGUI.LIST_NEXT && clicked != null && clicked.getType() == Material.ARROW) {
            gui.openList(player, list.category, list.page + 1);
            return;
        }
        if (slot >= list.slotMaterials.size()) return;

        Material material = list.slotMaterials.get(slot);
        ShopManager shopManager = gui.getShopManager();

        if (event.isShiftClick() && event.isRightClick()) {
            ShopManager.ShopItemData data = shopManager.getSalesItemInfo(material);
            if (shopManager.removeSaleItem(material)) {
                player.sendMessage("§c[판매 관리] §f" + (data != null ? data.displayName() : material.name()) + "§c 을(를) 판매 물품에서 삭제했습니다.");
            }
            gui.openList(player, list.category, list.page);
            return;
        }

        gui.openEditorFor(player, new ItemStack(material), list.category, list.page);
    }

    private void handleEditClick(InventoryClickEvent event, Player player, EditHolder h, boolean clickedTop) {
        if (!clickedTop) return;
        int slot = event.getRawSlot();
        boolean shift = event.isShiftClick();

        switch (slot) {
            case SalesAdminGUI.SELL_MINUS_10 -> h.sellAmount -= 10;
            case SalesAdminGUI.SELL_MINUS_1 -> h.sellAmount -= 1;
            case SalesAdminGUI.SELL_PLUS_1 -> h.sellAmount += 1;
            case SalesAdminGUI.SELL_PLUS_10 -> h.sellAmount += 10;
            case SalesAdminGUI.REWARD_MINUS_10 -> h.rewardAmount -= shift ? 100 : 10;
            case SalesAdminGUI.REWARD_MINUS_1 -> h.rewardAmount -= 1;
            case SalesAdminGUI.REWARD_PLUS_1 -> h.rewardAmount += 1;
            case SalesAdminGUI.REWARD_PLUS_10 -> h.rewardAmount += shift ? 100 : 10;
            case SalesAdminGUI.EDIT_CATEGORY -> {
                if (shift) {
                    cjs.DIDI_SMP.gui.ChatInput.ask(player, "§e[판매 관리] §f새 카테고리 이름을 채팅으로 입력하세요.", text -> {
                        if (text != null) {
                            ShopManager.Category created = gui.getShopManager().createCategory(ShopManager.SELL, text.replace('&', '§'), h.material);
                            if (created == null) player.sendMessage("§c[판매 관리] 카테고리를 만들 수 없습니다. (이름이 비었거나 최대 개수 초과)");
                            else h.category = created.key();
                        }
                        gui.openEditor(player, h);
                    });
                    return;
                }
                List<String> categories = new java.util.ArrayList<>();
                for (ShopManager.Category c : gui.getShopManager().getCategories(ShopManager.SELL)) categories.add(c.key());
                if (!categories.contains(h.category)) categories.add(h.category);
                int index = categories.indexOf(h.category);
                int next = event.isRightClick() ? index - 1 : index + 1;
                next = (next % categories.size() + categories.size()) % categories.size();
                h.category = categories.get(next);
            }
            case SalesAdminGUI.EDIT_NAME -> {
                cjs.DIDI_SMP.gui.ChatInput.ask(player, "§e[판매 관리] §f새 표시 이름을 채팅으로 입력하세요. §7(& 색코드 사용 가능)", text -> {
                    if (text != null) h.displayName = text.replace('&', '§');
                    gui.openEditor(player, h);
                });
                return;
            }
            case SalesAdminGUI.EDIT_BACK -> {
                gui.openList(player, h.returnCategory, h.returnPage);
                return;
            }
            case SalesAdminGUI.EDIT_SAVE -> {
                gui.getShopManager().registerSaleItem(h.material,
                        new ShopManager.ShopItemData(h.displayName, h.sellAmount, h.rewardAmount, h.category));
                player.sendMessage("§a[판매 관리] §f" + h.displayName + "§a 을(를) 저장했습니다. §7(" + gui.categoryName(h.category) + " / "
                        + h.sellAmount + "개 → " + cjs.DIDI_SMP.utils.CoinUtil.format(h.rewardAmount) + ")");
                gui.openList(player, h.returnCategory, h.returnPage);
                return;
            }
            case SalesAdminGUI.EDIT_DELETE -> {
                if (!h.existing || !shift) return;
                gui.getShopManager().removeSaleItem(h.material);
                player.sendMessage("§c[판매 관리] §f" + h.displayName + "§c 을(를) 판매 물품에서 삭제했습니다.");
                gui.openList(player, h.returnCategory, h.returnPage);
                return;
            }
            default -> {
                return;
            }
        }

        h.sellAmount = Math.max(1, Math.min(SalesAdminGUI.MAX_SELL_AMOUNT, h.sellAmount));
        h.rewardAmount = Math.max(1, Math.min(SalesAdminGUI.MAX_REWARD_AMOUNT, h.rewardAmount));
        gui.render(h);
    }
}
