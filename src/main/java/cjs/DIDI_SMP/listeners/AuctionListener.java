package cjs.DIDI_SMP.listeners;

import cjs.DIDI_SMP.managers.AuctionManager;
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

        // 각 경매장 GUI에 맞는 핸들러를 호출합니다.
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

    /**
     * 메인 경매장 GUI의 클릭 이벤트를 처리합니다.
     */
    private void handleMainAuctionClick(InventoryClickEvent event, Player player) {
        ItemStack clickedItem = event.getCurrentItem();
        if (clickedItem == null || clickedItem.getType() == Material.AIR) return;

        // '뒤로 가기' 버튼은 메인 GUI에 없으므로 별도 처리가 필요 없습니다.

        // 페이지 정보 파싱
        ItemStack pageItem = event.getInventory().getItem(49);
        int currentPage = 1;
        if (pageItem != null && pageItem.getType() == Material.PAPER) {
            try {
                String pageStr = PlainTextComponentSerializer.plainText().serialize(pageItem.displayName()).replaceAll("[^0-9]", "");
                currentPage = Integer.parseInt(pageStr);
            } catch (NumberFormatException ignored) {
                // 페이지 파싱 실패 시 기본값 1 사용
            }
        }

        // 컨트롤 버튼 처리
        switch (clickedItem.getType()) {
            case OAK_SIGN: // 판매하기
                player.closeInventory();
                player.sendMessage(
                        Component.text("§e[경매장] §f손에 든 아이템을 판매하려면 아래 텍스트를 클릭한 후, 채팅창에 가격을 입력하세요.")
                                .append(Component.newline())
                                .append(Component.text("§a§l[ /auction sell <가격> ]")
                                        .hoverEvent(HoverEvent.showText(Component.text("클릭하여 명령어 자동 완성")))
                                        .clickEvent(ClickEvent.suggestCommand("/auction sell ")))
                );
                break;
            case ARROW: // 페이지 넘기기
                String buttonName = PlainTextComponentSerializer.plainText().serialize(clickedItem.displayName());
                if (buttonName.contains("이전")) {
                    player.performCommand("auction " + (currentPage - 1));
                } else if (buttonName.contains("다음")) {
                    player.performCommand("auction " + (currentPage + 1));
                }
                break;
            case ENDER_CHEST: // 내 판매 물품
                player.performCommand("auction listings");
                break;
            default:
                // 일반 아이템 좌클릭 시 구매 정보 표시
                if (event.isLeftClick()) {
                    handleItemInfo(player, clickedItem);
                }
                break;
        }
    }

    /**
     * '내 판매 물품' GUI의 클릭 이벤트를 처리합니다.
     */
    private void handleMyItemsClick(InventoryClickEvent event, Player player) {
        ItemStack clickedItem = event.getCurrentItem();
        if (clickedItem == null || clickedItem.getType() == Material.AIR) return;

        // 페이지 정보 파싱
        ItemStack pageItem = event.getInventory().getItem(49);
        int currentPage = 1;
        if (pageItem != null && pageItem.getType() == Material.PAPER) {
            try {
                String pageStr = PlainTextComponentSerializer.plainText().serialize(pageItem.displayName()).replaceAll("[^0-9]", "");
                currentPage = Integer.parseInt(pageStr);
            } catch (NumberFormatException ignored) {}
        }

        // 페이지 넘기기 버튼
        if (clickedItem.getType() == Material.ARROW) {
            String buttonName = PlainTextComponentSerializer.plainText().serialize(clickedItem.displayName());
            if (buttonName.contains("이전")) {
                player.performCommand("auction listings " + (currentPage - 1));
            } else if (buttonName.contains("다음")) {
                player.performCommand("auction listings " + (currentPage + 1));
            }
            return;
        }

        // 컨트롤 버튼 처리
        if (clickedItem.getType() == Material.BOOK) {
            player.performCommand("auction history");
            return;
        }
        if (clickedItem.getType() == Material.BARRIER) {
            player.performCommand("auction");
            return;
        }

        String listingIdStr = clickedItem.getItemMeta().getPersistentDataContainer().get(AuctionManager.AUCTION_ITEM_ID_KEY, PersistentDataType.STRING);
        if (listingIdStr == null) return;

        String shortId = listingIdStr.substring(0, 8);

        if (event.getClick() == ClickType.RIGHT) { // 우클릭: 회수
            player.performCommand("auction cancel " + shortId);
            // 명령어 실행 후 GUI를 자동으로 갱신하려면 AuctionCommands에서 처리해야 합니다.
        } else if (event.getClick() == ClickType.LEFT) { // 좌클릭: 가격 변경
            player.closeInventory();
            player.sendMessage(
                    Component.text("§e[경매장] §f물품의 새 가격을 설정하려면 아래 텍스트를 클릭한 후, 채팅창에 가격을 입력하세요.")
                            .append(Component.newline())
                            .append(Component.text("§a§l[ /auction price " + shortId + " <가격> ]")
                                    .hoverEvent(HoverEvent.showText(Component.text("클릭하여 명령어 자동 완성")))
                                    .clickEvent(ClickEvent.suggestCommand("/auction price " + shortId + " ")))
            );
        }
    }

    /**
     * '판매 내역' GUI의 클릭 이벤트를 처리합니다.
     */
    private void handleSalesHistoryClick(InventoryClickEvent event, Player player) {
        ItemStack clickedItem = event.getCurrentItem();
        if (clickedItem == null || clickedItem.getType() == Material.AIR) return;

        // 페이지 정보 파싱
        ItemStack pageItem = event.getInventory().getItem(49);
        int currentPage = 1;
        if (pageItem != null && pageItem.getType() == Material.PAPER) {
            try {
                String pageStr = PlainTextComponentSerializer.plainText().serialize(pageItem.displayName()).replaceAll("[^0-9]", "");
                currentPage = Integer.parseInt(pageStr);
            } catch (NumberFormatException ignored) {}
        }

        switch (clickedItem.getType()) {
            case ARROW: // 페이지 넘기기
                String buttonName = PlainTextComponentSerializer.plainText().serialize(clickedItem.displayName());
                if (buttonName.contains("이전")) {
                    player.performCommand("auction history " + (currentPage - 1));
                } else if (buttonName.contains("다음")) {
                    player.performCommand("auction history " + (currentPage + 1));
                }
                break;
            case BARRIER: // 뒤로가기 -> '내 판매 물품'으로
                player.performCommand("auction listings");
                break;
            case DIAMOND: // 정산 아이템
                String saleIdStr = clickedItem.getItemMeta().getPersistentDataContainer().get(AuctionManager.AUCTION_ITEM_ID_KEY, PersistentDataType.STRING);
                if (saleIdStr != null) {
                    player.performCommand("auction claim " + saleIdStr.substring(0, 8));
                }
                break;
        }
    }

    /**
     * 경매장 아이템 클릭 시 채팅창에 구매 확인 메시지를 보냅니다.
     */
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
                .append(Component.text("  §f가격: §b" + auctionItem.price() + " 다이아"))
                .append(Component.newline())
                .append(Component.text("  §a§l[구매하기]")
                        .hoverEvent(HoverEvent.showText(Component.text("클릭하여 구매를 확정합니다.")))
                        .clickEvent(ClickEvent.runCommand("/auction buy " + listingIdStr.substring(0, 8))))
        );
    }
}