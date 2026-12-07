package cjs.DIDI_SMP.listeners;

import cjs.DIDI_SMP.managers.AuctionManager;
import cjs.DIDI_SMP.utils.CoinUtil;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;

import java.util.UUID;

public class AuctionListener implements Listener {

    private final AuctionManager auctionManager;

    public AuctionListener(AuctionManager auctionManager) {
        this.auctionManager = auctionManager;
    }

    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) return;

        Component viewTitle = event.getView().title();

        if (viewTitle.equals(AuctionManager.AUCTION_MAIN_TITLE)) {
            event.setCancelled(true);
            handleMainAuctionClick(event, player);
        } else if (viewTitle.equals(AuctionManager.AUCTION_MY_ITEMS_TITLE)) {
            event.setCancelled(true);
            handleMyItemsClick(event, player);
        } else if (viewTitle.equals(AuctionManager.AUCTION_SALES_HISTORY_TITLE)) {
            event.setCancelled(true);
            handleSalesHistoryClick(event, player);
        }
    }

    private void handleMainAuctionClick(InventoryClickEvent event, Player player) {
        ItemStack clickedItem = event.getCurrentItem();
        if (clickedItem == null || clickedItem.getType() == Material.AIR) return;

        ItemStack pageItem = event.getInventory().getItem(49);
        int currentPage = 1;
        if (pageItem != null && pageItem.getType() == Material.PAPER) {
            try {
                String pageStr = PlainTextComponentSerializer.plainText().serialize(pageItem.displayName()).replaceAll("[^0-9]", "");
                currentPage = Integer.parseInt(pageStr);
            } catch (NumberFormatException ignored) {}
        }

        // 0~44 칸은 등록된 물품입니다. (물품이 표지판/화살 등이어도 버튼으로 오작동하지 않도록)
        if (event.getRawSlot() < 45) {
            if (event.isLeftClick()) handleItemInfo(player, clickedItem);
            return;
        }
        if (event.getRawSlot() >= event.getView().getTopInventory().getSize()) return;
        if (event.getRawSlot() == AuctionManager.MAIN_BACK_SLOT) {
            player.performCommand("market");
            return;
        }

        switch (clickedItem.getType()) {
            case OAK_SIGN:
                player.closeInventory();
                player.sendMessage(
                        Component.text("§e[경매장] §f손에 든 아이템을 판매하려면 아래 텍스트를 클릭한 후, 채팅창에 가격을 입력하세요.")
                                .append(Component.newline())
                                .append(Component.text("§a§l[ /m auction sell <가격> ]")
                                        .hoverEvent(HoverEvent.showText(Component.text("클릭하여 명령어 자동 완성")))
                                        .clickEvent(ClickEvent.suggestCommand("/m auction sell ")))
                );
                break;
            case ARROW:
                String buttonName = PlainTextComponentSerializer.plainText().serialize(clickedItem.displayName());
                if (buttonName.contains("이전")) {
                    player.performCommand("market auction " + (currentPage - 1));
                } else if (buttonName.contains("다음")) {
                    player.performCommand("market auction " + (currentPage + 1));
                }
                break;
            case ENDER_CHEST:
                player.performCommand("market auction listings");
                break;
            default:
                if (event.isLeftClick()) {
                    handleItemInfo(player, clickedItem);
                }
                break;
        }
    }

    private void handleMyItemsClick(InventoryClickEvent event, Player player) {
        ItemStack clickedItem = event.getCurrentItem();
        if (clickedItem == null || clickedItem.getType() == Material.AIR) return;

        ItemStack pageItem = event.getInventory().getItem(49);
        int currentPage = 1;
        if (pageItem != null && pageItem.getType() == Material.PAPER) {
            try {
                String pageStr = PlainTextComponentSerializer.plainText().serialize(pageItem.displayName()).replaceAll("[^0-9]", "");
                currentPage = Integer.parseInt(pageStr);
            } catch (NumberFormatException ignored) {}
        }

        if (clickedItem.getType() == Material.ARROW) {
            String buttonName = PlainTextComponentSerializer.plainText().serialize(clickedItem.displayName());
            if (buttonName.contains("이전")) {
                player.performCommand("market auction listings " + (currentPage - 1));
            } else if (buttonName.contains("다음")) {
                player.performCommand("market auction listings " + (currentPage + 1));
            }
            return;
        }

        if (clickedItem.getType() == Material.BOOK) {
            player.performCommand("market auction history");
            return;
        }
        if (clickedItem.getType() == Material.BARRIER) {
            player.performCommand("market auction");
            return;
        }

        String listingIdStr = clickedItem.getItemMeta().getPersistentDataContainer().get(AuctionManager.AUCTION_ITEM_ID_KEY, PersistentDataType.STRING);
        if (listingIdStr == null) return;

        String shortId = listingIdStr.substring(0, 8);

        if (event.getClick() == ClickType.RIGHT) {
            player.performCommand("market auction cancel " + shortId);
        } else if (event.getClick() == ClickType.LEFT) {
            player.closeInventory();
            player.sendMessage(
                    Component.text("§e[경매장] §f물품의 새 가격을 설정하려면 아래 텍스트를 클릭한 후, 채팅창에 가격을 입력하세요.")
                            .append(Component.newline())
                            .append(Component.text("§a§l[ /m auction price " + shortId + " <가격> ]")
                                    .hoverEvent(HoverEvent.showText(Component.text("클릭하여 명령어 자동 완성")))
                                    .clickEvent(ClickEvent.suggestCommand("/m auction price " + shortId + " ")))
            );
        }
    }

    private void handleSalesHistoryClick(InventoryClickEvent event, Player player) {
        ItemStack clickedItem = event.getCurrentItem();
        if (clickedItem == null || clickedItem.getType() == Material.AIR) return;

        ItemStack pageItem = event.getInventory().getItem(49);
        int currentPage = 1;
        if (pageItem != null && pageItem.getType() == Material.PAPER) {
            try {
                String pageStr = PlainTextComponentSerializer.plainText().serialize(pageItem.displayName()).replaceAll("[^0-9]", "");
                currentPage = Integer.parseInt(pageStr);
            } catch (NumberFormatException ignored) {}
        }

        if (clickedItem.getType() == Material.ARROW) {
            String buttonName = PlainTextComponentSerializer.plainText().serialize(clickedItem.displayName());
            if (buttonName.contains("이전")) {
                player.performCommand("market auction history " + (currentPage - 1));
            } else if (buttonName.contains("다음")) {
                player.performCommand("market auction history " + (currentPage + 1));
            }
        } else if (clickedItem.getType() == Material.BARRIER) {
            player.performCommand("market auction listings");
        } else if (clickedItem.hasItemMeta()) {
            String saleIdStr = clickedItem.getItemMeta().getPersistentDataContainer().get(AuctionManager.AUCTION_ITEM_ID_KEY, PersistentDataType.STRING);
            if (saleIdStr != null) {
                player.performCommand("market auction claim " + saleIdStr.substring(0, 8));
            }
        }
    }

    private void handleItemInfo(Player player, ItemStack clickedItem) {
        String listingIdStr = clickedItem.getItemMeta().getPersistentDataContainer().get(AuctionManager.AUCTION_ITEM_ID_KEY, PersistentDataType.STRING);
        if (listingIdStr == null) return;

        AuctionManager.AuctionItem auctionItem = auctionManager.getListing(UUID.fromString(listingIdStr));
        if (auctionItem == null) {
            player.sendMessage("§c만료되었거나 존재하지 않는 물품입니다. (새로고침 권장)");
            return;
        }

        player.closeInventory();
        player.sendMessage(Component.text("§e[경매장 구매 확인]", NamedTextColor.YELLOW)
                .append(Component.newline())
                .append(Component.text("  §f아이템: ").append(clickedItem.displayName().hoverEvent(clickedItem.asHoverEvent())))
                .append(Component.newline())
                .append(Component.text("  §f가격: §b" + CoinUtil.format(auctionItem.price())))
                .append(Component.newline())
                .append(Component.text("  §a§l[구매하기]")
                        .hoverEvent(HoverEvent.showText(Component.text("클릭하여 구매를 확정합니다.")))
                        .clickEvent(ClickEvent.runCommand("/m auction buy " + listingIdStr.substring(0, 8))))
        );
    }
}
