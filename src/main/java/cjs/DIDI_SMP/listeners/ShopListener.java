package cjs.DIDI_SMP.listeners;

import cjs.DIDI_SMP.managers.ShopManager;
import cjs.DIDI_SMP.managers.PackageManager;
import cjs.DIDI_SMP.utils.ItemBuilder;
import cjs.DIDI_SMP.utils.InventoryUtil;
import cjs.DIDI_SMP.utils.PaymentUtil;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Material;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;

import java.util.List;
import java.util.Map;

public class ShopListener implements Listener {

    private final ShopManager shopManager;
    private final PackageManager packageManager;

    public ShopListener(ShopManager shopManager, PackageManager packageManager) {
        this.shopManager = shopManager;
        this.packageManager = packageManager;
    }

    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        // 클릭한 GUI의 제목을 가져옵니다.
        Component viewTitle = event.getView().title();
        Player player = (Player) event.getWhoClicked();

        // 메인 상점 GUI에서의 동작
        if (viewTitle.equals(ShopManager.MAIN_SHOP_TITLE)) {
            handleMainShopClick(event, player);
        }
        // 판매 상점 GUI에서의 동작
        else if (viewTitle.equals(ShopManager.SALES_SHOP_TITLE)) {
            handleSalesShopClick(event, player);
        }
        // 마법부여 상점 GUI에서의 동작
        else if (viewTitle.equals(ShopManager.ENCHANT_SHOP_TITLE)) {
            handlePurchaseClick(event, player);
        }
        // cPvP 상점 GUI에서의 동작
        else if (viewTitle.equals(ShopManager.CPVP_SHOP_TITLE)) {
            handlePurchaseClick(event, player);
        }
        // 킷 상점 GUI에서의 동작
        else if (viewTitle.equals(ShopManager.KITS_SHOP_TITLE)) {
            handleKitPurchaseClick(event, player);
        }
        // 패키지 상점 GUI에서의 동작
        else if (viewTitle.equals(ShopManager.PACKAGE_SHOP_TITLE)) {
            handlePackageShopClick(event, player);
        }
        // 다른 상점들에 대한 핸들러도 여기에 추가할 수 있습니다.
    }

    /**
     * 메인 상점(카테고리 선택) GUI 클릭 이벤트를 처리합니다.
     */
    private void handleMainShopClick(InventoryClickEvent event, Player player) {
        event.setCancelled(true); // 아이템을 가져가지 못하게 막습니다.

        ItemStack clickedItem = event.getCurrentItem();

        if (clickedItem == null || clickedItem.getType() == Material.AIR) {
            return;
        }

        // 클릭한 아이템의 종류에 따라 다른 상점을 열어줍니다.
        switch (clickedItem.getType()) {
            case DIAMOND:
                player.openInventory(shopManager.getSalesShopInventory());
                break;
            case ENCHANTING_TABLE:
                player.openInventory(shopManager.getEnchantShopInventory());
                break;
            case BUNDLE: // 패키지
                player.openInventory(shopManager.getPackageShopInventory());
                break;
            case END_CRYSTAL:
                player.openInventory(shopManager.getCpvpShopInventory());
                break;
            case NETHER_STAR:
                player.openInventory(shopManager.getKitsShopInventory());
                break;
            default:
                break;
        }
    }

    /**
     * 판매 상점 GUI 클릭 이벤트를 처리합니다. (아이템 판매 로직)
     */
    private void handleSalesShopClick(InventoryClickEvent event, Player player) {
        ItemStack clickedItem = event.getCurrentItem();
        if (handleBackButton(event, player, clickedItem)) return;

        event.setCancelled(true); // 아이템을 가져가지 못하게 막습니다.

        if (clickedItem == null || clickedItem.getType() == Material.AIR || !clickedItem.hasItemMeta()) {
            return;
        }

        // NBT 태그에서 아이템 ID를 읽어옴
        String itemId = clickedItem.getItemMeta().getPersistentDataContainer().get(ShopManager.SHOP_ITEM_ID_KEY, PersistentDataType.STRING);
        if (itemId == null) return;

        Material material = Material.getMaterial(itemId);
        if (material == null) return;

        final ShopManager.ShopItemData itemInfo = shopManager.getSalesItemInfo(material);

        if (itemInfo == null) {
            player.sendMessage("§c판매할 수 없는 아이템입니다.");
            return;
        }

        // 실시간으로 변동되는 요구량 계산
        final int requiredAmount = shopManager.calculateRequiredAmount(material, itemInfo.sellAmount());
        final int rewardUnit = itemInfo.rewardAmount();

        if (event.isShiftClick()) {
            // 쉬프트 클릭: 전부 판매
            int totalCount = InventoryUtil.countItems(player, material);
            if (totalCount < requiredAmount) {
                player.sendMessage("§c아이템이 부족합니다. §7(" + itemInfo.displayName() + " " + requiredAmount + "개 필요)");
                return;
            }

            int setsToSell = totalCount / requiredAmount;
            int totalSellAmount = setsToSell * requiredAmount;
            int totalRewardAmount = setsToSell * rewardUnit;

            InventoryUtil.removeItems(player, material, totalSellAmount);
            shopManager.recordSale(material, totalSellAmount); // 판매량 기록
            player.getInventory().addItem(new ItemStack(Material.DIAMOND, totalRewardAmount));

            player.sendMessage(Component.text()
                    .append(Component.text(itemInfo.displayName() + " " + totalSellAmount + "개", NamedTextColor.YELLOW))
                    .append(Component.text("를 전부 판매하고 ", NamedTextColor.GREEN))
                    .append(Component.text("다이아몬드 " + totalRewardAmount + "개", NamedTextColor.AQUA))
                    .append(Component.text("를 얻었습니다.", NamedTextColor.GREEN))
                    .build());

        } else {
            // 일반 클릭: 한 묶음 판매
            if (InventoryUtil.countItems(player, material) < requiredAmount) {
                player.sendMessage("§c아이템이 부족합니다. §7(" + itemInfo.displayName() + " " + requiredAmount + "개 필요)");
                return;
            }

            InventoryUtil.removeItems(player, material, requiredAmount);
            player.getInventory().addItem(new ItemStack(Material.DIAMOND, rewardUnit));
            shopManager.recordSale(material, requiredAmount); // 판매량 기록

            player.sendMessage(Component.text()
                    .append(Component.text(itemInfo.displayName() + " " + requiredAmount + "개", NamedTextColor.YELLOW))
                    .append(Component.text("를 판매하고 ", NamedTextColor.GREEN))
                    .append(Component.text("다이아몬드 " + rewardUnit + "개", NamedTextColor.AQUA))
                    .append(Component.text("를 얻었습니다.", NamedTextColor.GREEN))
                    .build());
        }
    }

    /**
     * 모든 구매 상점(마법부여, 유틸, cPvP)의 클릭 이벤트를 처리합니다.
     */
    private void handlePurchaseClick(InventoryClickEvent event, Player player) {
        ItemStack clickedItem = event.getCurrentItem();
        if (handleBackButton(event, player, clickedItem)) return;

        event.setCancelled(true); // 아이템을 가져가지 못하게 막습니다.

        if (clickedItem == null || clickedItem.getType() == Material.AIR || !clickedItem.hasItemMeta()) {
            return;
        }

        ShopManager.PurchaseItemData itemInfo = shopManager.getPurchaseItemInfo(clickedItem);

        if (itemInfo == null) {
            player.sendMessage("§c구매할 수 없는 아이템입니다.");
            return;
        }

        int price = itemInfo.price() * (clickedItem.getAmount() / itemInfo.amount()); // 64개 묶음 판매 등 수량에 따른 가격 계산

        // 플레이어가 가진 총 다이아몬드 가치가 가격보다 적은지 확인
        if (PaymentUtil.getTotalDiamondValue(player) < price) {
            player.sendMessage("§c다이아몬드가 부족합니다. §7(" + price + "개 필요)");
            return;
        }

        // 다이아몬드 제거 및 아이템 지급
        PaymentUtil.consumeDiamonds(player, price);

        // 가격표가 없는 새로운 아이템을 생성하여 지급
        ItemBuilder purchasedItemBuilder = new ItemBuilder(itemInfo.material());

        // 마법이 부여된 책일 경우, 이름을 고정하고 나머지는 설정 파일의 이름을 따릅니다.
        if (itemInfo.material() == Material.ENCHANTED_BOOK) {
            purchasedItemBuilder.withName("§b마법이 부여된 책");
        } else {
            purchasedItemBuilder.withName(itemInfo.displayName());
        }
        purchasedItemBuilder.withAmount(itemInfo.amount());

        // 인챈트 적용
        if (itemInfo.enchantments() != null) {
            for (Map.Entry<Enchantment, Integer> enchant : itemInfo.enchantments().entrySet()) {
                purchasedItemBuilder.withEnchantment(enchant.getKey(), enchant.getValue());
            }
        }
        // 포션 효과 적용
        if (itemInfo.potionEffects() != null && !itemInfo.potionEffects().isEmpty()) {
            itemInfo.potionEffects().forEach(purchasedItemBuilder::withPotionEffect);
            purchasedItemBuilder.withColor(itemInfo.potionColor());
        }

        player.getInventory().addItem(purchasedItemBuilder.build());

        player.sendMessage(Component.text()
                .append(Component.text(itemInfo.displayName(), NamedTextColor.YELLOW))
                .append(Component.text("을(를) ", NamedTextColor.GREEN))
                .append(Component.text("다이아몬드 " + price + "개", NamedTextColor.AQUA))
                .append(Component.text("로 구매했습니다.", NamedTextColor.GREEN))
                .build());
    }

    /**
     * 킷 상점의 클릭 이벤트를 처리합니다.
     */
    private void handleKitPurchaseClick(InventoryClickEvent event, Player player) {
        ItemStack clickedItem = event.getCurrentItem();
        if (handleBackButton(event, player, clickedItem)) return;

        event.setCancelled(true);

        if (clickedItem == null || clickedItem.getType() == Material.AIR || !clickedItem.hasItemMeta()) {
            return;
        }

        ShopManager.KitItemData kitInfo = shopManager.getKitItemInfo(clickedItem);
        if (kitInfo == null) {
            player.sendMessage("§c구매할 수 없는 킷입니다.");
            return;
        }

        int price = kitInfo.price();
        if (PaymentUtil.getTotalDiamondValue(player) < price) {
            player.sendMessage("§c다이아몬드가 부족합니다. §7(" + price + "개 필요)");
            return;
        }

        PaymentUtil.consumeDiamonds(player, price);
        player.getInventory().addItem(clickedItem.clone());

        player.sendMessage(Component.text()
                .append(Component.text(kitInfo.displayName(), NamedTextColor.YELLOW))
                .append(Component.text("을(를) 구매했습니다!", NamedTextColor.GREEN))
                .build());
    }

    private void handlePackageShopClick(InventoryClickEvent event, Player player) {
        event.setCancelled(true);
        ItemStack clickedItem = event.getCurrentItem();
        if (handleBackButton(event, player, clickedItem)) return;

        if (clickedItem == null || clickedItem.getType() == Material.AIR) return;

        ShopManager.PurchaseItemData itemInfo = shopManager.getPurchaseItemInfo(clickedItem);
        if (itemInfo == null) return;

        // 패키지 상품 구매 시작
        packageManager.startPackageSelection(player, itemInfo);
    }

    /**
     * '뒤로 가기' 버튼 클릭을 처리합니다.
     * @return 뒤로 가기 버튼이 클릭되었으면 true를 반환합니다.
     */
    private boolean handleBackButton(InventoryClickEvent event, Player player, ItemStack clickedItem) {
        if (clickedItem != null && clickedItem.getType() == Material.BARRIER) {
            event.setCancelled(true);
            player.openInventory(shopManager.getMainShopInventory());
            return true;
        }
        return false;
    }
}