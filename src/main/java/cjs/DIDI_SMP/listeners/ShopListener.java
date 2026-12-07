package cjs.DIDI_SMP.listeners;

import cjs.DIDI_SMP.managers.ShopManager;
import cjs.DIDI_SMP.managers.PackageManager;
import cjs.DIDI_SMP.utils.CoinUtil;
import cjs.DIDI_SMP.utils.ItemBuilder;
import cjs.DIDI_SMP.utils.InventoryUtil;
import cjs.DIDI_SMP.utils.PaymentUtil;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Material;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;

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
        Component viewTitle = event.getView().title();
        Player player = (Player) event.getWhoClicked();

        if (viewTitle.equals(ShopManager.MAIN_SHOP_TITLE)) {
            handleMainShopClick(event, player);
        } else if (viewTitle.equals(ShopManager.SALES_MAIN_TITLE)) {
            handleSalesShopClick(event, player);
        } else if (viewTitle.equals(ShopManager.KITS_SHOP_TITLE)) {
            handleKitPurchaseClick(event, player);
        } else if (viewTitle.equals(ShopManager.PACKAGE_SHOP_TITLE)) {
            handlePackageShopClick(event, player);
        } else if (viewTitle.equals(ShopManager.MARKET_SHOP_TITLE)) {
            handleMarketShopClick(event, player);
        } else if (event.getView().getTopInventory().getHolder(false) instanceof ShopManager.PurchaseCategoryHolder) { // 구매 카테고리 상품 화면
            handlePurchaseClick(event, player);
        } else if (PlainTextComponentSerializer.plainText().serialize(viewTitle).startsWith(PlainTextComponentSerializer.plainText().serialize(ShopManager.SALES_CATEGORY_TITLE))) {
            handleSalesCategoryClick(event, player);
        }
    }

    private void handleMainShopClick(InventoryClickEvent event, Player player) {
        event.setCancelled(true);
        ItemStack clickedItem = event.getCurrentItem();

        if (clickedItem == null || clickedItem.getType() == Material.AIR) {
            return;
        }

        // 아이템 종류가 아닌 슬롯 번호로 구분합니다. (화폐 아이콘은 설정에 따라 바뀜)
        switch (event.getRawSlot()) {
            case ShopManager.MAIN_SLOT_SALES -> player.openInventory(shopManager.getSalesShopInventory());
            case ShopManager.MAIN_SLOT_BUY -> player.openInventory(shopManager.getMarketShopInventory());
            case ShopManager.MAIN_SLOT_AUCTION -> player.performCommand("market auction");
            default -> { }
        }
    }

    private void handleSalesShopClick(InventoryClickEvent event, Player player) {
        ItemStack clickedItem = event.getCurrentItem();
        if (handleBackButton(event, player, clickedItem)) return;

        event.setCancelled(true);

        if (clickedItem == null || clickedItem.getType() == Material.AIR || !clickedItem.hasItemMeta()) {
            return;
        }

        String category = clickedItem.getItemMeta().getPersistentDataContainer().get(ShopManager.SHOP_CATEGORY_KEY, PersistentDataType.STRING);
        if (category != null) {
            Inventory categoryInventory = shopManager.getSalesCategoryInventory(category);
            if (categoryInventory != null) {
                player.openInventory(categoryInventory);
            }
        }
    }

    private void handleMarketShopClick(InventoryClickEvent event, Player player) {
        event.setCancelled(true);
        ItemStack clickedItem = event.getCurrentItem();
        if (handleBackButton(event, player, clickedItem)) return;
        if (clickedItem == null || clickedItem.getType() == Material.AIR) return;

        if (event.getRawSlot() >= event.getView().getTopInventory().getSize() || !clickedItem.hasItemMeta()) return;
        String target = clickedItem.getItemMeta().getPersistentDataContainer().get(ShopManager.SHOP_CATEGORY_KEY, PersistentDataType.STRING);
        if (target == null) return;
        if (target.equals(ShopManager.TARGET_KITS)) {
            player.openInventory(shopManager.getKitsShopInventory());
        } else if (target.equals(ShopManager.TARGET_PACKAGES)) {
            player.openInventory(shopManager.getPackageShopInventory());
        } else if (target.startsWith(ShopManager.TARGET_BUY_PREFIX)) {
            Inventory inv = shopManager.getPurchaseCategoryInventory(target.substring(ShopManager.TARGET_BUY_PREFIX.length()));
            if (inv != null) player.openInventory(inv);
        }
    }

    private void handleSalesCategoryClick(InventoryClickEvent event, Player player) {
        ItemStack clickedItem = event.getCurrentItem();
        if (handleBackButton(event, player, clickedItem)) return;
        event.setCancelled(true);
        if (clickedItem == null || clickedItem.getType() == Material.AIR || !clickedItem.hasItemMeta()) return;

        String itemId = clickedItem.getItemMeta().getPersistentDataContainer().get(ShopManager.SHOP_ITEM_ID_KEY, PersistentDataType.STRING);
        if (itemId == null) return;

        Material material = Material.getMaterial(itemId);
        if (material == null) return;

        final ShopManager.ShopItemData itemInfo = shopManager.getSalesItemInfo(material);

        if (itemInfo == null) {
            player.sendMessage("§c판매할 수 없는 아이템입니다.");
            return;
        }

        final int requiredAmount = shopManager.calculateRequiredAmount(material, itemInfo.sellAmount());
        final int rewardUnit = itemInfo.rewardAmount();

        if (event.isShiftClick()) {
            int totalCount = InventoryUtil.countItems(player, material);
            if (totalCount < requiredAmount) {
                player.sendMessage("§c아이템이 부족합니다. §7(" + itemInfo.displayName() + " " + requiredAmount + "개 필요)");
                return;
            }

            int setsToSell = totalCount / requiredAmount;
            int totalSellAmount = setsToSell * requiredAmount;
            int totalRewardAmount = setsToSell * rewardUnit;

            InventoryUtil.removeItems(player, material, totalSellAmount);
            shopManager.recordSale(material, totalSellAmount);
            CoinUtil.giveCoins(player, totalRewardAmount);

            player.sendMessage(Component.text()
                    .append(Component.text(itemInfo.displayName() + " " + totalSellAmount + "개", NamedTextColor.YELLOW))
                    .append(Component.text("를 전부 판매하고 ", NamedTextColor.GREEN))
                    .append(Component.text(CoinUtil.name() + " " + totalRewardAmount + "개", NamedTextColor.AQUA))
                    .append(Component.text("를 얻었습니다.", NamedTextColor.GREEN))
                    .build());

        } else {
            if (InventoryUtil.countItems(player, material) < requiredAmount) {
                player.sendMessage("§c아이템이 부족합니다. §7(" + itemInfo.displayName() + " " + requiredAmount + "개 필요)");
                return;
            }

            InventoryUtil.removeItems(player, material, requiredAmount);
            CoinUtil.giveCoins(player, rewardUnit);
            shopManager.recordSale(material, requiredAmount);

            player.sendMessage(Component.text()
                    .append(Component.text(itemInfo.displayName() + " " + requiredAmount + "개", NamedTextColor.YELLOW))
                    .append(Component.text("를 판매하고 ", NamedTextColor.GREEN))
                    .append(Component.text(CoinUtil.name() + " " + rewardUnit + "개", NamedTextColor.AQUA))
                    .append(Component.text("를 얻었습니다.", NamedTextColor.GREEN))
                    .build());
        }
    }

    private void handlePurchaseClick(InventoryClickEvent event, Player player) {
        ItemStack clickedItem = event.getCurrentItem();
        if (handleBackButton(event, player, clickedItem)) return;

        event.setCancelled(true);

        if (clickedItem == null || clickedItem.getType() == Material.AIR || !clickedItem.hasItemMeta()) {
            return;
        }

        ShopManager.PurchaseItemData itemInfo = shopManager.getPurchaseItemInfo(clickedItem);

        if (itemInfo == null) {
            player.sendMessage("§c구매할 수 없는 아이템입니다.");
            return;
        }

        int price = itemInfo.price(); // 아이템 가격을 yml에 정의된 값으로 바로 사용

        if (PaymentUtil.getTotalCoinValue(player) < price) {
            player.sendMessage("§c" + CoinUtil.name() + "이(가) 부족합니다. §7(" + price + "개 필요)");
            return;
        }

        PaymentUtil.consumeCoins(player, price);

        giveOrDrop(player, shopManager.createPurchaseResult(itemInfo));

        player.sendMessage(Component.text()
                .append(Component.text(itemInfo.displayName(), NamedTextColor.YELLOW))
                .append(Component.text("을(를) ", NamedTextColor.GREEN))
                .append(Component.text(CoinUtil.name() + " " + price + "개", NamedTextColor.AQUA))
                .append(Component.text("로 구매했습니다.", NamedTextColor.GREEN))
                .build());
    }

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
        if (PaymentUtil.getTotalCoinValue(player) < price) {
            player.sendMessage("§c" + CoinUtil.name() + "이(가) 부족합니다. §7(" + price + "개 필요)");
            return;
        }

        PaymentUtil.consumeCoins(player, price);
        giveOrDrop(player, shopManager.createKitItem(kitInfo));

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

        packageManager.startPackageSelection(player, itemInfo);
    }

    /** 인벤토리에 넣고, 자리가 없으면 발밑에 떨어뜨립니다. */
    private void giveOrDrop(Player player, ItemStack item) {
        for (ItemStack leftover : player.getInventory().addItem(item).values()) {
            player.getWorld().dropItemNaturally(player.getLocation(), leftover);
        }
    }

    private boolean handleBackButton(InventoryClickEvent event, Player player, ItemStack clickedItem) {
        // 뒤로 가기 버튼은 항상 각 화면의 마지막 칸에 있습니다. (상품이 BARRIER 여도 오작동하지 않도록 슬롯도 확인)
        if (clickedItem != null && clickedItem.getType() == Material.BARRIER
                && event.getRawSlot() == event.getView().getTopInventory().getSize() - 1) {
            event.setCancelled(true);
            Component title = event.getView().title();
            String plainTitle = PlainTextComponentSerializer.plainText().serialize(title);
            if (event.getView().getTopInventory().getHolder(false) instanceof ShopManager.PurchaseCategoryHolder
                    || title.equals(ShopManager.KITS_SHOP_TITLE)
                    || title.equals(ShopManager.PACKAGE_SHOP_TITLE)) {
                player.openInventory(shopManager.getMarketShopInventory());      // 구매 하위 → 구매
            } else if (plainTitle.startsWith(PlainTextComponentSerializer.plainText().serialize(ShopManager.SALES_CATEGORY_TITLE))) {
                player.openInventory(shopManager.getSalesShopInventory());       // 판매 카테고리 → 판매
            } else {
                player.openInventory(shopManager.getMainShopInventory());        // 그 외 → 마켓 메인
            }
            return true;
        }
        return false;
    }
}
