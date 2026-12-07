package cjs.DIDI_SMP.gui;

import cjs.DIDI_SMP.managers.ShopManager;
import cjs.DIDI_SMP.managers.ShopManager.PurchaseItemData;
import cjs.DIDI_SMP.utils.CoinUtil;
import cjs.DIDI_SMP.utils.ItemBuilder;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 관리자용 '구매 상품 관리' GUI.
 *  카테고리 선택 → 상품 목록 → 상품 편집 (가격 / 구매 단위 / 이름 / 카테고리 / 아이템 교체)
 *
 * 상품은 '아이템 그대로' 저장되므로 인챈트·물약 효과·이름·설명이 붙은 아이템도 그대로 판매할 수 있습니다.
 * 관리자 인벤토리의 아이템은 복사만 되고 사라지지 않습니다.
 */
public class PurchaseAdminGUI implements Listener {

    private static final int PAGE_SIZE = 45;
    private static final int LIST_PREV = 45, LIST_BACK = 48, LIST_INFO = 49, LIST_NEXT = 53;

    private static final int E_PREVIEW = 4;
    private static final int PRICE_M100 = 9, PRICE_M10 = 10, PRICE_M1 = 11, PRICE_SHOW = 13, PRICE_P1 = 15, PRICE_P10 = 16, PRICE_P100 = 17;
    private static final int AMOUNT_M10 = 19, AMOUNT_M1 = 20, AMOUNT_SHOW = 22, AMOUNT_P1 = 24, AMOUNT_P10 = 25;
    private static final int E_CATEGORY = 29, E_REPLACE = 31, E_NAME = 33;
    private static final int E_BACK = 36, E_SAVE = 40, E_DELETE = 44;

    private static final int MAX_PRICE = 10_000_000;


    // ---------------- 홀더 ----------------

    public static class ListHolder implements InventoryHolder {
        final String category;
        final int page;
        final List<String> slotKeys = new ArrayList<>();
        private Inventory inventory;
        ListHolder(String category, int page) { this.category = category; this.page = page; }
        @Override public @NotNull Inventory getInventory() { return inventory; }
    }

    public static class EditHolder implements InventoryHolder {
        final String originalKey; // 새 상품이면 null
        final int returnPage;
        String category;
        ItemStack item;
        String displayName;
        int price;
        int amount;
        private Inventory inventory;

        EditHolder(String originalKey, int returnPage, String category, ItemStack item, String displayName, int price, int amount) {
            this.originalKey = originalKey;
            this.returnPage = returnPage;
            this.category = category;
            this.item = item;
            this.displayName = displayName;
            this.price = price;
            this.amount = amount;
        }
        @Override public @NotNull Inventory getInventory() { return inventory; }
    }

    private final ShopManager shopManager;

    public PurchaseAdminGUI(ShopManager shopManager) {
        this.shopManager = shopManager;
    }

    // ---------------- 화면 열기 ----------------

    /** 구매 카테고리 목록 (카테고리 관리 화면) */
    public void openCategories(Player player) {
        CategoryAdminGUI.openCategories(player, ShopManager.BUY);
    }

    private String categoryName(String key) {
        ShopManager.Category c = shopManager.getCategory(ShopManager.BUY, key);
        return c != null ? c.name() : key;
    }

    public void openList(Player player, String category, int page) {
        List<PurchaseItemData> items = shopManager.getPurchaseItems(category);
        int maxPage = Math.max(1, (items.size() + PAGE_SIZE - 1) / PAGE_SIZE);
        page = GuiUtil.clamp(page, 1, maxPage);

        ListHolder holder = new ListHolder(category, page);
        String categoryName = categoryName(category);
        Inventory inv = Bukkit.createInventory(holder, 54, Component.text("§8구매 상품 - " + categoryName + " §7(" + page + "/" + maxPage + ")"));
        holder.inventory = inv;

        for (int i = 0; i < PAGE_SIZE; i++) {
            int index = (page - 1) * PAGE_SIZE + i;
            if (index >= items.size()) break;
            PurchaseItemData data = items.get(index);
            ItemStack icon = previewOf(data);
            appendLore(icon,
                    " ",
                    "§7가격: §e" + CoinUtil.format(data.price()),
                    "§7구매 단위: §e" + data.amount() + "개",
                    data.item() == null ? "§8(shop.yml 기존 형식 상품)" : "§8(GUI 등록 상품)",
                    " ",
                    "§a좌클릭 §7- 수정",
                    "§c쉬프트+우클릭 §7- 삭제");
            inv.setItem(i, icon);
            holder.slotKeys.add(data.configKey());
        }

        GuiUtil.fill(inv, Material.GRAY_STAINED_GLASS_PANE, 45, 54);
        if (page > 1) inv.setItem(LIST_PREV, GuiUtil.button(Material.ARROW, "§e이전 페이지"));
        if (page < maxPage) inv.setItem(LIST_NEXT, GuiUtil.button(Material.ARROW, "§e다음 페이지"));
        inv.setItem(LIST_BACK, GuiUtil.button(Material.BARRIER, "§c← 구매 카테고리 목록으로"));
        inv.setItem(LIST_INFO, GuiUtil.button(Material.BOOK, "§6상품 등록 방법",
                "§f내 인벤토리§7에서 아이템을 클릭하면",
                "§7그 아이템(인챈트·이름 포함)을 상품으로 등록합니다.",
                "§7클릭한 아이템의 개수가 구매 단위가 됩니다.",
                "§8※ 내 아이템은 복사만 되고 사라지지 않습니다.",
                " ",
                "§7등록된 상품: §e" + items.size() + "개"));
        player.openInventory(inv);
    }

    private void openNewEditor(Player player, String category, ItemStack picked, int returnPage) {
        ItemStack item = picked.clone();
        int amount = item.getAmount();
        item.setAmount(1);
        openEditor(player, new EditHolder(null, returnPage, category, item, GuiUtil.defaultName(item), 10, amount));
    }

    private void openExistingEditor(Player player, String fullKey, int returnPage) {
        PurchaseItemData data = shopManager.getPurchaseItem(fullKey);
        if (data == null) {
            player.sendMessage("§c이미 삭제된 상품입니다.");
            return;
        }
        ItemStack item = shopManager.createPurchaseResult(data);
        item.setAmount(1);
        String category = fullKey.substring(0, fullKey.indexOf('.'));
        openEditor(player, new EditHolder(fullKey, returnPage, category, item, data.displayName(), data.price(), data.amount()));
    }

    private void openEditor(Player player, EditHolder holder) {
        Inventory inv = Bukkit.createInventory(holder, 45, Component.text("§8구매 상품 설정"));
        holder.inventory = inv;
        render(holder);
        player.openInventory(inv);
    }

    private void render(EditHolder h) {
        Inventory inv = h.inventory;
        inv.clear();
        GuiUtil.fill(inv, Material.BLACK_STAINED_GLASS_PANE, 0, inv.getSize());

        ItemStack preview = h.item.clone();
        preview.setAmount(GuiUtil.clamp(h.amount, 1, preview.getMaxStackSize()));
        setName(preview, h.displayName);
        appendLore(preview,
                " ",
                h.originalKey == null ? "§a(새 상품 등록 중)" : "§e(기존 상품 수정 중)",
                "§7카테고리: §e" + categoryName(h.category),
                "§7가격: §e" + CoinUtil.format(h.price),
                "§7구매 단위: §e" + h.amount + "개",
                "§8↑ 구매 시 이 아이템이 지급됩니다.");
        inv.setItem(E_PREVIEW, preview);

        inv.setItem(PRICE_M100, GuiUtil.button(Material.RED_STAINED_GLASS_PANE, "§c가격 -100", "§7쉬프트 클릭: -1000"));
        inv.setItem(PRICE_M10, GuiUtil.button(Material.RED_STAINED_GLASS_PANE, "§c가격 -10"));
        inv.setItem(PRICE_M1, GuiUtil.button(Material.PINK_STAINED_GLASS_PANE, "§c가격 -1"));
        inv.setItem(PRICE_SHOW, new ItemBuilder(CoinUtil.createIcon()).withName("§f가격: §e" + CoinUtil.format(h.price))
                .withLore("§7(0 ~ " + MAX_PRICE + ")").build());
        inv.setItem(PRICE_P1, GuiUtil.button(Material.LIME_STAINED_GLASS_PANE, "§a가격 +1"));
        inv.setItem(PRICE_P10, GuiUtil.button(Material.GREEN_STAINED_GLASS_PANE, "§a가격 +10"));
        inv.setItem(PRICE_P100, GuiUtil.button(Material.GREEN_STAINED_GLASS_PANE, "§a가격 +100", "§7쉬프트 클릭: +1000"));

        int maxAmount = maxAmount(h);
        inv.setItem(AMOUNT_M10, GuiUtil.button(Material.RED_STAINED_GLASS_PANE, "§c구매 단위 -10"));
        inv.setItem(AMOUNT_M1, GuiUtil.button(Material.PINK_STAINED_GLASS_PANE, "§c구매 단위 -1"));
        inv.setItem(AMOUNT_SHOW, GuiUtil.button(Material.HOPPER, "§f구매 단위: §e" + h.amount + "개",
                "§7한 번 구매할 때 지급되는 개수입니다.", "§7(1 ~ " + maxAmount + ")"));
        inv.setItem(AMOUNT_P1, GuiUtil.button(Material.LIME_STAINED_GLASS_PANE, "§a구매 단위 +1"));
        inv.setItem(AMOUNT_P10, GuiUtil.button(Material.GREEN_STAINED_GLASS_PANE, "§a구매 단위 +10"));

        List<String> catLore = new ArrayList<>();
        for (ShopManager.Category c : shopManager.getCategories(ShopManager.BUY)) {
            catLore.add((c.key().equals(h.category) ? "§a▶ " : "§7  ") + c.name());
        }
        catLore.add(" ");
        catLore.add("§e좌클릭 §7- 다음 / §e우클릭 §7- 이전");
        inv.setItem(E_CATEGORY, new ItemBuilder((shopManager.getCategory(ShopManager.BUY, h.category) != null ? shopManager.getCategory(ShopManager.BUY, h.category).icon() : Material.CHEST))
                .withName("§6카테고리: §e" + categoryName(h.category))
                .withLore(catLore).build());
        inv.setItem(E_REPLACE, GuiUtil.button(Material.HOPPER_MINECART, "§6아이템 교체",
                "§f내 인벤토리§7의 아이템을 클릭하면", "§7상품 아이템이 그 아이템으로 바뀝니다."));
        inv.setItem(E_NAME, GuiUtil.button(Material.NAME_TAG, "§6표시 이름: §f" + h.displayName, "§e클릭 §7- 채팅으로 입력 (& 색코드 가능)"));

        inv.setItem(E_BACK, GuiUtil.button(Material.ARROW, "§7← 목록으로 (저장 안 함)"));
        inv.setItem(E_SAVE, GuiUtil.button(Material.EMERALD_BLOCK, "§a§l저장", "§7shop.yml 에 저장하고 상점에 즉시 적용합니다."));
        if (h.originalKey != null) {
            inv.setItem(E_DELETE, GuiUtil.button(Material.TNT, "§c§l상품 삭제", "§7쉬프트 클릭으로 삭제합니다."));
        }
    }

    private int maxAmount(EditHolder h) {
        // 겹쳐지지 않는 아이템(겉날개 등)은 1개, 그 외에는 최대 64개
        return Math.max(1, h.item.getMaxStackSize());
    }

    // ---------------- 이벤트 ----------------

    @EventHandler
    public void onClick(InventoryClickEvent event) {
        InventoryHolder holder = event.getView().getTopInventory().getHolder(false);
        if (!(holder instanceof ListHolder) && !(holder instanceof EditHolder)) return;

        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player player)) return;
        if (!player.hasPermission(GuiUtil.ADMIN_PERMISSION)) {
            player.closeInventory();
            return;
        }
        boolean top = event.getRawSlot() >= 0 && event.getRawSlot() < event.getView().getTopInventory().getSize();

        if (holder instanceof ListHolder list) {
            handleList(event, player, list, top);
        } else {
            handleEdit(event, player, (EditHolder) holder, top);
        }
    }

    @EventHandler
    public void onDrag(InventoryDragEvent event) {
        InventoryHolder holder = event.getView().getTopInventory().getHolder(false);
        if (holder instanceof ListHolder || holder instanceof EditHolder) {
            event.setCancelled(true);
        }
    }

    private void handleList(InventoryClickEvent event, Player player, ListHolder list, boolean top) {
        ItemStack clicked = event.getCurrentItem();
        if (!top) {
            if (clicked == null || clicked.getType().isAir()) return;
            if (shopManager.getPurchaseItems(list.category).size() >= ShopManager.MAX_PURCHASE_ITEMS_PER_CATEGORY) {
                player.sendMessage("§c이 카테고리는 상품이 가득 찼습니다. (최대 " + ShopManager.MAX_PURCHASE_ITEMS_PER_CATEGORY + "개)");
                return;
            }
            openNewEditor(player, list.category, clicked, list.page);
            return;
        }

        int slot = event.getRawSlot();
        switch (slot) {
            case LIST_PREV -> { if (list.page > 1) openList(player, list.category, list.page - 1); return; }
            case LIST_NEXT -> { if (clicked != null && clicked.getType() == Material.ARROW) openList(player, list.category, list.page + 1); return; }
            case LIST_BACK -> { openCategories(player); return; }
            default -> { }
        }
        if (slot < 0 || slot >= list.slotKeys.size()) return;

        String fullKey = list.slotKeys.get(slot);
        if (event.isShiftClick() && event.isRightClick()) {
            PurchaseItemData data = shopManager.getPurchaseItem(fullKey);
            if (shopManager.removePurchaseItem(fullKey)) {
                player.sendMessage("§c[상품 관리] §f" + (data != null ? data.displayName() : fullKey) + "§c 상품을 삭제했습니다.");
            }
            openList(player, list.category, list.page);
            return;
        }
        openExistingEditor(player, fullKey, list.page);
    }

    private void handleEdit(InventoryClickEvent event, Player player, EditHolder h, boolean top) {
        // 내 인벤토리 클릭 → 상품 아이템 교체
        if (!top) {
            ItemStack clicked = event.getCurrentItem();
            if (clicked == null || clicked.getType().isAir()) return;
            boolean nameWasDefault = h.displayName.equals(GuiUtil.defaultName(h.item));
            h.item = clicked.clone();
            h.amount = clicked.getAmount();
            h.item.setAmount(1);
            if (h.originalKey == null || nameWasDefault) h.displayName = GuiUtil.defaultName(h.item);
            h.amount = GuiUtil.clamp(h.amount, 1, maxAmount(h));
            render(h);
            return;
        }

        boolean shift = event.isShiftClick();
        switch (event.getRawSlot()) {
            case PRICE_M100 -> h.price -= shift ? 1000 : 100;
            case PRICE_M10 -> h.price -= 10;
            case PRICE_M1 -> h.price -= 1;
            case PRICE_P1 -> h.price += 1;
            case PRICE_P10 -> h.price += 10;
            case PRICE_P100 -> h.price += shift ? 1000 : 100;
            case AMOUNT_M10 -> h.amount -= 10;
            case AMOUNT_M1 -> h.amount -= 1;
            case AMOUNT_P1 -> h.amount += 1;
            case AMOUNT_P10 -> h.amount += 10;
            case E_CATEGORY -> {
                List<String> keys = new ArrayList<>();
                for (ShopManager.Category c : shopManager.getCategories(ShopManager.BUY)) keys.add(c.key());
                if (keys.isEmpty()) return;
                if (!keys.contains(h.category)) keys.add(h.category);
                int index = keys.indexOf(h.category);
                int next = event.isRightClick() ? index - 1 : index + 1;
                h.category = keys.get((next % keys.size() + keys.size()) % keys.size());
            }
            case E_NAME -> {
                ChatInput.ask(player, "§e[상품 관리] §f새 표시 이름을 채팅으로 입력하세요. §7(& 색코드 사용 가능)", text -> {
                    if (text != null) h.displayName = GuiUtil.color(text);
                    openEditor(player, h);
                });
                return;
            }
            case E_BACK -> {
                openList(player, h.originalKey == null ? h.category : h.originalKey.substring(0, h.originalKey.indexOf('.')), h.returnPage);
                return;
            }
            case E_SAVE -> {
                save(player, h);
                return;
            }
            case E_DELETE -> {
                if (h.originalKey == null || !shift) return;
                shopManager.removePurchaseItem(h.originalKey);
                player.sendMessage("§c[상품 관리] §f" + h.displayName + "§c 상품을 삭제했습니다.");
                openList(player, h.category, h.returnPage);
                return;
            }
            default -> { return; }
        }
        h.price = GuiUtil.clamp(h.price, 0, MAX_PRICE);
        h.amount = GuiUtil.clamp(h.amount, 1, maxAmount(h));
        render(h);
    }

    private void save(Player player, EditHolder h) {
        boolean movingCategory = h.originalKey == null || !h.originalKey.startsWith(h.category + ".");
        if (movingCategory && shopManager.getPurchaseItems(h.category).size() >= ShopManager.MAX_PURCHASE_ITEMS_PER_CATEGORY) {
            player.sendMessage("§c'" + categoryName(h.category) + "' 카테고리는 상품이 가득 찼습니다.");
            return;
        }
        shopManager.savePurchaseItem(h.originalKey, h.category, h.displayName, h.price, h.amount, h.item);
        player.sendMessage("§a[상품 관리] §f" + h.displayName + "§a 상품을 저장했습니다. §7("
                + categoryName(h.category) + " / " + h.amount + "개 / " + CoinUtil.format(h.price) + ")");
        openList(player, h.category, h.originalKey == null ? Integer.MAX_VALUE : h.returnPage);
    }

    // ---------------- 도우미 ----------------

    private ItemStack previewOf(PurchaseItemData data) {
        ItemStack icon = shopManager.createPurchaseResult(data);
        icon.setAmount(GuiUtil.clamp(data.amount(), 1, icon.getMaxStackSize()));
        setName(icon, data.displayName());
        return icon;
    }

    private static void setName(ItemStack item, String name) {
        ItemMeta meta = item.getItemMeta();
        if (meta == null) return;
        meta.displayName(Component.text(name).decoration(TextDecoration.ITALIC, false));
        item.setItemMeta(meta);
    }

    private static void appendLore(ItemStack item, String... lines) {
        ItemMeta meta = item.getItemMeta();
        if (meta == null) return;
        List<Component> lore = meta.lore() != null ? new ArrayList<>(meta.lore()) : new ArrayList<>();
        for (String line : lines) lore.add(Component.text(line).decoration(TextDecoration.ITALIC, false));
        meta.lore(lore);
        item.setItemMeta(meta);
    }
}
