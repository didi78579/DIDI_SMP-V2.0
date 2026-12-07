package cjs.DIDI_SMP.gui;

import cjs.DIDI_SMP.managers.PackageManager;
import cjs.DIDI_SMP.managers.ShopManager;
import cjs.DIDI_SMP.managers.ShopManager.PurchaseItemData;
import cjs.DIDI_SMP.utils.CoinUtil;
import cjs.DIDI_SMP.utils.ItemBuilder;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * 관리자용 '패키지 관리' GUI.
 *  패키지 목록 → 패키지 편집 (고를 수 있는 아이템 45칸 / 가격 / 최대 개수 / 이름 / 설명 / 아이콘 / 상자 색)
 *
 * 플레이어는 패키지를 사면 '고를 수 있는 아이템' 중에서 원하는 것을 최대 개수까지 골라 셜커 상자로 받습니다.
 */
public class PackageAdminGUI implements Listener {

    private static final int PAGE_SIZE = 45;
    private static final int LIST_PREV = 45, LIST_BACK = 48, LIST_NEW = 49, LIST_NEXT = 53;

    private static final int CHOICE_SIZE = ShopManager.MAX_PACKAGE_CHOICES; // 0 ~ 44
    private static final int E_BACK = 45, E_NAME = 46, E_LORE = 47, E_PRICE = 48, E_SAVE = 49,
            E_MAX = 50, E_COLOR = 51, E_INFO = 52, E_DELETE = 53;

    private static final int MAX_PRICE = 10_000_000;
    private static final int MAX_ITEMS_LIMIT = 27 * 64; // 셜커 상자 27칸 x 64개

    private static final List<Material> SHULKERS = Arrays.asList(
            Material.SHULKER_BOX, Material.WHITE_SHULKER_BOX, Material.LIGHT_GRAY_SHULKER_BOX, Material.GRAY_SHULKER_BOX,
            Material.BLACK_SHULKER_BOX, Material.BROWN_SHULKER_BOX, Material.RED_SHULKER_BOX, Material.ORANGE_SHULKER_BOX,
            Material.YELLOW_SHULKER_BOX, Material.LIME_SHULKER_BOX, Material.GREEN_SHULKER_BOX, Material.CYAN_SHULKER_BOX,
            Material.LIGHT_BLUE_SHULKER_BOX, Material.BLUE_SHULKER_BOX, Material.PURPLE_SHULKER_BOX, Material.MAGENTA_SHULKER_BOX,
            Material.PINK_SHULKER_BOX);

    public static class ListHolder implements InventoryHolder {
        final int page;
        final List<String> slotKeys = new ArrayList<>();
        private Inventory inventory;
        ListHolder(int page) { this.page = page; }
        @Override public @NotNull Inventory getInventory() { return inventory; }
    }

    public static class EditHolder implements InventoryHolder {
        final String originalKey; // 새 패키지면 null
        final int returnPage;
        String displayName;
        String lore;
        int price;
        int maxItems;
        Material icon;
        Material shulker;
        final ItemStack[] choices = new ItemStack[CHOICE_SIZE];
        private Inventory inventory;

        EditHolder(String originalKey, int returnPage) {
            this.originalKey = originalKey;
            this.returnPage = returnPage;
        }
        @Override public @NotNull Inventory getInventory() { return inventory; }
    }

    private final ShopManager shopManager;
    private final PackageManager packageManager;

    public PackageAdminGUI(ShopManager shopManager, PackageManager packageManager) {
        this.shopManager = shopManager;
        this.packageManager = packageManager;
    }

    // ---------------- 목록 ----------------

    public void openList(Player player, int page) {
        List<PurchaseItemData> packages = shopManager.getPurchaseItems("packages");
        int maxPage = Math.max(1, (packages.size() + PAGE_SIZE - 1) / PAGE_SIZE);
        page = GuiUtil.clamp(page, 1, maxPage);

        ListHolder holder = new ListHolder(page);
        Inventory inv = Bukkit.createInventory(holder, 54, Component.text("§8패키지 관리 §7(" + page + "/" + maxPage + ")"));
        holder.inventory = inv;

        for (int i = 0; i < PAGE_SIZE; i++) {
            int index = (page - 1) * PAGE_SIZE + i;
            if (index >= packages.size()) break;
            PurchaseItemData data = packages.get(index);
            String key = data.configKey();
            inv.setItem(i, new ItemBuilder(data.material())
                    .withName(data.displayName())
                    .withLore(
                            data.lore(),
                            " ",
                            "§7가격: §e" + CoinUtil.format(data.price()),
                            "§7고를 수 있는 아이템: §e" + packageManager.getChoices(key).size() + "종",
                            "§7최대 개수: §e" + packageManager.getMaxItems(key) + "개",
                            " ",
                            "§a좌클릭 §7- 수정",
                            "§c쉬프트+우클릭 §7- 삭제")
                    .withFlags(ItemFlag.HIDE_ADDITIONAL_TOOLTIP)
                    .build());
            holder.slotKeys.add(key);
        }

        GuiUtil.fill(inv, Material.GRAY_STAINED_GLASS_PANE, 45, 54);
        if (page > 1) inv.setItem(LIST_PREV, GuiUtil.button(Material.ARROW, "§e이전 페이지"));
        if (page < maxPage) inv.setItem(LIST_NEXT, GuiUtil.button(Material.ARROW, "§e다음 페이지"));
        inv.setItem(LIST_BACK, GuiUtil.button(Material.BARRIER, "§c← 관리 메뉴로"));
        inv.setItem(LIST_NEW, GuiUtil.button(Material.NETHER_STAR, "§a§l새 패키지 만들기",
                "§7빈 패키지를 만들고 고를 수 있는 아이템을 채웁니다.", " ",
                "§7등록된 패키지: §e" + packages.size() + "개",
                "§8※ 패키지 상점에는 최대 26개까지 표시됩니다."));
        player.openInventory(inv);
    }

    // ---------------- 편집 ----------------

    private void openNewEditor(Player player, int returnPage) {
        EditHolder h = new EditHolder(null, returnPage);
        h.displayName = "§a새 패키지";
        h.lore = "§7원하는 아이템을 골라 담으세요!";
        h.price = 100;
        h.maxItems = PackageManager.DEFAULT_MAX_PICK_COUNT;
        h.icon = Material.BUNDLE;
        h.shulker = Material.SHULKER_BOX;
        openEditor(player, h);
    }

    private void openExistingEditor(Player player, String fullKey, int returnPage) {
        PurchaseItemData data = shopManager.getPurchaseItem(fullKey);
        if (data == null) {
            player.sendMessage("§c이미 삭제된 패키지입니다.");
            return;
        }
        EditHolder h = new EditHolder(fullKey, returnPage);
        h.displayName = data.displayName();
        h.lore = data.lore() == null ? "" : data.lore();
        h.price = data.price();
        h.maxItems = packageManager.getMaxItems(fullKey);
        h.icon = data.material();
        h.shulker = packageManager.getShulker(fullKey);
        List<ItemStack> choices = packageManager.getChoices(fullKey);
        for (int i = 0; i < choices.size() && i < CHOICE_SIZE; i++) {
            ItemStack c = choices.get(i).clone();
            c.setAmount(1);
            h.choices[i] = c;
        }
        openEditor(player, h);
    }

    private void openEditor(Player player, EditHolder h) {
        Inventory inv = Bukkit.createInventory(h, 54, Component.text("§8패키지 설정"));
        h.inventory = inv;
        render(h);
        player.openInventory(inv);
    }

    private void render(EditHolder h) {
        Inventory inv = h.inventory;
        inv.clear();
        for (int i = 0; i < CHOICE_SIZE; i++) inv.setItem(i, h.choices[i]);
        GuiUtil.fill(inv, Material.BLACK_STAINED_GLASS_PANE, CHOICE_SIZE, 54);

        inv.setItem(E_BACK, GuiUtil.button(Material.ARROW, "§7← 목록으로 (저장 안 함)"));
        inv.setItem(E_NAME, GuiUtil.button(Material.NAME_TAG, "§6이름: §f" + h.displayName, "§e클릭 §7- 채팅으로 입력 (& 색코드 가능)"));
        inv.setItem(E_LORE, GuiUtil.button(Material.WRITABLE_BOOK, "§6설명", h.lore, " ", "§e클릭 §7- 채팅으로 입력 (& 색코드 가능)"));
        inv.setItem(E_PRICE, new ItemBuilder(CoinUtil.createIcon()).withName("§6가격: §e" + CoinUtil.format(h.price))
                .withLore("§e좌클릭 §7+10  §e우클릭 §7-10", "§e쉬프트+좌클릭 §7+100  §e쉬프트+우클릭 §7-100").build());
        inv.setItem(E_SAVE, GuiUtil.button(Material.EMERALD_BLOCK, "§a§l저장", "§7shop.yml 에 저장하고 패키지 상점에 즉시 적용합니다."));
        inv.setItem(E_MAX, GuiUtil.button(Material.HOPPER, "§6최대 개수: §e" + h.maxItems + "개",
                "§7플레이어가 담을 수 있는 아이템 총 개수",
                "§e좌클릭 §7+64  §e우클릭 §7-64", "§e쉬프트+좌클릭 §7+1  §e쉬프트+우클릭 §7-1",
                "§7(1 ~ " + MAX_ITEMS_LIMIT + ")"));
        inv.setItem(E_COLOR, GuiUtil.button(h.shulker, "§6받는 상자 색", "§e좌클릭 §7- 다음 / §e우클릭 §7- 이전"));
        inv.setItem(E_INFO, new ItemBuilder(h.icon)
                .withName("§6상점 아이콘 / 편집 방법")
                .withLore(
                        "§f내 인벤토리§7의 아이템 클릭 → 고를 수 있는 아이템에 추가",
                        "§7위 칸의 아이템:",
                        "§7  §e좌클릭 §7- 목록에서 빼기",
                        "§7  §e우클릭 §7- 이 아이템을 상점 아이콘으로",
                        "§8※ 내 아이템은 사라지지 않습니다.")
                .withFlags(ItemFlag.HIDE_ADDITIONAL_TOOLTIP)
                .build());
        if (h.originalKey != null) {
            inv.setItem(E_DELETE, GuiUtil.button(Material.TNT, "§c§l패키지 삭제", "§7쉬프트 클릭으로 삭제합니다."));
        }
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
        if (holder instanceof ListHolder || holder instanceof EditHolder) event.setCancelled(true);
    }

    private void handleList(InventoryClickEvent event, Player player, ListHolder list, boolean top) {
        if (!top) return;
        int slot = event.getRawSlot();
        ItemStack clicked = event.getCurrentItem();
        switch (slot) {
            case LIST_PREV -> { if (list.page > 1) openList(player, list.page - 1); return; }
            case LIST_NEXT -> { if (clicked != null && clicked.getType() == Material.ARROW) openList(player, list.page + 1); return; }
            case LIST_BACK -> { AdminHubGUI.openHub(player); return; }
            case LIST_NEW -> { openNewEditor(player, list.page); return; }
            default -> { }
        }
        if (slot < 0 || slot >= list.slotKeys.size()) return;

        String key = list.slotKeys.get(slot);
        if (event.isShiftClick() && event.isRightClick()) {
            PurchaseItemData data = shopManager.getPurchaseItem(key);
            if (shopManager.removePackage(key)) {
                player.sendMessage("§c[패키지 관리] §f" + (data != null ? data.displayName() : key) + "§c 패키지를 삭제했습니다.");
            }
            openList(player, list.page);
            return;
        }
        openExistingEditor(player, key, list.page);
    }

    private void handleEdit(InventoryClickEvent event, Player player, EditHolder h, boolean top) {
        ItemStack clicked = event.getCurrentItem();

        // 내 인벤토리 클릭 → 고를 수 있는 아이템에 추가
        if (!top) {
            if (clicked == null || clicked.getType().isAir()) return;
            ItemStack copy = clicked.clone();
            copy.setAmount(1);
            for (ItemStack existing : h.choices) {
                if (existing != null && existing.isSimilar(copy)) {
                    player.sendMessage("§e이미 목록에 있는 아이템입니다.");
                    return;
                }
            }
            for (int i = 0; i < CHOICE_SIZE; i++) {
                if (h.choices[i] == null) {
                    h.choices[i] = copy;
                    render(h);
                    return;
                }
            }
            player.sendMessage("§c고를 수 있는 아이템 칸(" + CHOICE_SIZE + "칸)이 가득 찼습니다.");
            return;
        }

        int slot = event.getRawSlot();
        boolean shift = event.isShiftClick();
        boolean right = event.isRightClick();

        if (slot >= 0 && slot < CHOICE_SIZE) {
            ItemStack item = h.choices[slot];
            if (item == null) return;
            if (right) {
                h.icon = item.getType();
                player.sendMessage("§a상점 아이콘을 §f" + item.getType() + "§a(으)로 바꿨습니다.");
            } else {
                h.choices[slot] = null;
                compact(h);
            }
            render(h);
            return;
        }

        switch (slot) {
            case E_PRICE -> h.price += (right ? -1 : 1) * (shift ? 100 : 10);
            case E_MAX -> h.maxItems += (right ? -1 : 1) * (shift ? 1 : 64);
            case E_COLOR -> {
                int index = SHULKERS.indexOf(h.shulker);
                int next = right ? index - 1 : index + 1;
                h.shulker = SHULKERS.get((next % SHULKERS.size() + SHULKERS.size()) % SHULKERS.size());
            }
            case E_NAME -> {
                ChatInput.ask(player, "§e[패키지 관리] §f새 패키지 이름을 채팅으로 입력하세요. §7(& 색코드 사용 가능)", text -> {
                    if (text != null) h.displayName = GuiUtil.color(text);
                    openEditor(player, h);
                });
                return;
            }
            case E_LORE -> {
                ChatInput.ask(player, "§e[패키지 관리] §f상점에 표시할 설명을 채팅으로 입력하세요. §7(& 색코드 사용 가능)", text -> {
                    if (text != null) h.lore = GuiUtil.color(text);
                    openEditor(player, h);
                });
                return;
            }
            case E_BACK -> { openList(player, h.returnPage); return; }
            case E_SAVE -> {
                List<ItemStack> choices = new ArrayList<>();
                for (ItemStack c : h.choices) if (c != null) choices.add(c);
                if (choices.isEmpty()) {
                    player.sendMessage("§c고를 수 있는 아이템이 없습니다. 내 인벤토리에서 아이템을 클릭해 추가하세요.");
                    return;
                }
                if (h.originalKey == null && shopManager.getPurchaseItems("packages").size() >= 26) {
                    player.sendMessage("§c패키지는 최대 26개까지 만들 수 있습니다.");
                    return;
                }
                shopManager.savePackage(h.originalKey, h.displayName, h.lore, h.price, h.icon, h.shulker, h.maxItems, choices);
                player.sendMessage("§a[패키지 관리] §f" + h.displayName + "§a 패키지를 저장했습니다. §7("
                        + choices.size() + "종 / 최대 " + h.maxItems + "개 / " + CoinUtil.format(h.price) + ")");
                openList(player, h.originalKey == null ? Integer.MAX_VALUE : h.returnPage);
                return;
            }
            case E_DELETE -> {
                if (h.originalKey == null || !shift) return;
                shopManager.removePackage(h.originalKey);
                player.sendMessage("§c[패키지 관리] §f" + h.displayName + "§c 패키지를 삭제했습니다.");
                openList(player, h.returnPage);
                return;
            }
            default -> { return; }
        }
        h.price = GuiUtil.clamp(h.price, 0, MAX_PRICE);
        h.maxItems = GuiUtil.clamp(h.maxItems, 1, MAX_ITEMS_LIMIT);
        render(h);
    }

    /** 빈 칸 없이 앞으로 당깁니다. */
    private void compact(EditHolder h) {
        List<ItemStack> list = new ArrayList<>();
        for (ItemStack c : h.choices) if (c != null) list.add(c);
        Arrays.fill(h.choices, null);
        for (int i = 0; i < list.size(); i++) h.choices[i] = list.get(i);
    }
}
