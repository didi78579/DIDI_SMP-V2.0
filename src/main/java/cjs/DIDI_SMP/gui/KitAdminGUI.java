package cjs.DIDI_SMP.gui;

import cjs.DIDI_SMP.managers.ShopManager;
import cjs.DIDI_SMP.managers.ShopManager.KitItemData;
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
import java.util.Arrays;
import java.util.List;

/**
 * 관리자용 '킷 관리' GUI.
 *  킷 목록 → 킷 편집 (내용물 27칸 / 가격 / 이름 / 셜커 상자 색)
 *
 * 내용물은 관리자 인벤토리에서 아이템을 클릭해 '복사'해 넣습니다. (내 아이템은 사라지지 않습니다)
 */
public class KitAdminGUI implements Listener {

    private static final int PAGE_SIZE = 45;
    private static final int LIST_PREV = 45, LIST_BACK = 48, LIST_NEW = 49, LIST_NEXT = 53;

    private static final int CONTENT_SIZE = ShopManager.MAX_KIT_SLOTS; // 0 ~ 26
    private static final int E_INFO = 31;
    private static final int PRICE_M100 = 37, PRICE_M10 = 38, PRICE_M1 = 39, PRICE_SHOW = 40, PRICE_P1 = 41, PRICE_P10 = 42, PRICE_P100 = 43;
    private static final int E_BACK = 45, E_NAME = 47, E_SAVE = 49, E_COLOR = 51, E_DELETE = 53;

    private static final int MAX_PRICE = 10_000_000;

    /** 킷 상자로 고를 수 있는 셜커 상자 색 */
    private static final List<Material> SHULKERS = Arrays.asList(
            Material.SHULKER_BOX, Material.WHITE_SHULKER_BOX, Material.LIGHT_GRAY_SHULKER_BOX, Material.GRAY_SHULKER_BOX,
            Material.BLACK_SHULKER_BOX, Material.BROWN_SHULKER_BOX, Material.RED_SHULKER_BOX, Material.ORANGE_SHULKER_BOX,
            Material.YELLOW_SHULKER_BOX, Material.LIME_SHULKER_BOX, Material.GREEN_SHULKER_BOX, Material.CYAN_SHULKER_BOX,
            Material.LIGHT_BLUE_SHULKER_BOX, Material.BLUE_SHULKER_BOX, Material.PURPLE_SHULKER_BOX, Material.MAGENTA_SHULKER_BOX,
            Material.PINK_SHULKER_BOX);

    // ---------------- 홀더 ----------------

    public static class ListHolder implements InventoryHolder {
        final int page;
        final List<String> slotKeys = new ArrayList<>();
        private Inventory inventory;
        ListHolder(int page) { this.page = page; }
        @Override public @NotNull Inventory getInventory() { return inventory; }
    }

    public static class EditHolder implements InventoryHolder {
        final String key;
        final boolean isNew;
        final int returnPage;
        String displayName;
        int price;
        Material guiItem;
        final ItemStack[] contents = new ItemStack[CONTENT_SIZE];
        private Inventory inventory;

        EditHolder(String key, boolean isNew, int returnPage, String displayName, int price, Material guiItem) {
            this.key = key;
            this.isNew = isNew;
            this.returnPage = returnPage;
            this.displayName = displayName;
            this.price = price;
            this.guiItem = guiItem;
        }
        @Override public @NotNull Inventory getInventory() { return inventory; }
    }

    private final ShopManager shopManager;

    public KitAdminGUI(ShopManager shopManager) {
        this.shopManager = shopManager;
    }

    // ---------------- 목록 ----------------

    public void openList(Player player, int page) {
        List<KitItemData> kits = shopManager.getAllKits();
        int maxPage = Math.max(1, (kits.size() + PAGE_SIZE - 1) / PAGE_SIZE);
        page = GuiUtil.clamp(page, 1, maxPage);

        ListHolder holder = new ListHolder(page);
        Inventory inv = Bukkit.createInventory(holder, 54, Component.text("§8킷 관리 §7(" + page + "/" + maxPage + ")"));
        holder.inventory = inv;

        for (int i = 0; i < PAGE_SIZE; i++) {
            int index = (page - 1) * PAGE_SIZE + i;
            if (index >= kits.size()) break;
            KitItemData kit = kits.get(index);
            ItemStack icon = shopManager.createKitItem(kit);
            appendLore(icon,
                    " ",
                    "§7가격: §e" + CoinUtil.format(kit.price()),
                    "§7내용물: §e" + kit.items().size() + "칸",
                    " ",
                    "§a좌클릭 §7- 수정",
                    "§c쉬프트+우클릭 §7- 삭제");
            inv.setItem(i, icon);
            holder.slotKeys.add(kit.configKey());
        }

        GuiUtil.fill(inv, Material.GRAY_STAINED_GLASS_PANE, 45, 54);
        if (page > 1) inv.setItem(LIST_PREV, GuiUtil.button(Material.ARROW, "§e이전 페이지"));
        if (page < maxPage) inv.setItem(LIST_NEXT, GuiUtil.button(Material.ARROW, "§e다음 페이지"));
        inv.setItem(LIST_BACK, GuiUtil.button(Material.BARRIER, "§c← 관리 메뉴로"));
        inv.setItem(LIST_NEW, GuiUtil.button(Material.NETHER_STAR, "§a§l새 킷 만들기",
                "§7빈 킷을 만들고 내용물을 채웁니다.", " ", "§7등록된 킷: §e" + kits.size() + "개",
                "§8※ 킷 상점에는 최대 26개까지 표시됩니다."));
        player.openInventory(inv);
    }

    // ---------------- 편집 ----------------

    private void openNewEditor(Player player, int returnPage) {
        String key = shopManager.newKitKey();
        openEditor(player, new EditHolder(key, true, returnPage, "§e새 킷", 1000, Material.SHULKER_BOX));
    }

    private void openExistingEditor(Player player, String key, int returnPage) {
        KitItemData kit = shopManager.getKit(key);
        if (kit == null) {
            player.sendMessage("§c이미 삭제된 킷입니다.");
            return;
        }
        EditHolder h = new EditHolder(key, false, returnPage, kit.displayName(), kit.price(), kit.guiItem());
        List<ItemStack> items = kit.items();
        for (int i = 0; i < items.size() && i < CONTENT_SIZE; i++) {
            h.contents[i] = items.get(i) == null ? null : items.get(i).clone();
        }
        if (items.size() > CONTENT_SIZE) {
            player.sendMessage("§e[킷 관리] 이 킷은 " + items.size() + "칸이라 앞의 " + CONTENT_SIZE + "칸만 불러왔습니다. (셜커 상자 크기 제한)");
        }
        openEditor(player, h);
    }

    private void openEditor(Player player, EditHolder h) {
        Inventory inv = Bukkit.createInventory(h, 54, Component.text("§8킷 설정 - " + h.key));
        h.inventory = inv;
        render(h);
        player.openInventory(inv);
    }

    private void render(EditHolder h) {
        Inventory inv = h.inventory;
        inv.clear();
        for (int i = 0; i < CONTENT_SIZE; i++) inv.setItem(i, h.contents[i]);
        GuiUtil.fill(inv, Material.BLACK_STAINED_GLASS_PANE, CONTENT_SIZE, 54);

        inv.setItem(E_INFO, GuiUtil.button(Material.BOOK, "§6킷 내용물 편집 방법",
                "§f내 인벤토리§7의 아이템 클릭 → 위 칸에 복사해 넣기",
                "§7위 칸의 아이템:",
                "§7  §e좌클릭 §7- 빼기",
                "§7  §e우클릭 §7- 1개 줄이기",
                "§7  §e쉬프트+좌클릭 §7- 1개 늘리기",
                "§8※ 내 아이템은 사라지지 않습니다."));

        inv.setItem(PRICE_M100, GuiUtil.button(Material.RED_STAINED_GLASS_PANE, "§c가격 -100", "§7쉬프트 클릭: -1000"));
        inv.setItem(PRICE_M10, GuiUtil.button(Material.RED_STAINED_GLASS_PANE, "§c가격 -10"));
        inv.setItem(PRICE_M1, GuiUtil.button(Material.PINK_STAINED_GLASS_PANE, "§c가격 -1"));
        inv.setItem(PRICE_SHOW, new ItemBuilder(CoinUtil.createIcon()).withName("§f가격: §e" + CoinUtil.format(h.price)).build());
        inv.setItem(PRICE_P1, GuiUtil.button(Material.LIME_STAINED_GLASS_PANE, "§a가격 +1"));
        inv.setItem(PRICE_P10, GuiUtil.button(Material.GREEN_STAINED_GLASS_PANE, "§a가격 +10"));
        inv.setItem(PRICE_P100, GuiUtil.button(Material.GREEN_STAINED_GLASS_PANE, "§a가격 +100", "§7쉬프트 클릭: +1000"));

        inv.setItem(E_BACK, GuiUtil.button(Material.ARROW, "§7← 목록으로 (저장 안 함)"));
        inv.setItem(E_NAME, GuiUtil.button(Material.NAME_TAG, "§6킷 이름: §f" + h.displayName, "§e클릭 §7- 채팅으로 입력 (& 색코드 가능)"));
        inv.setItem(E_SAVE, GuiUtil.button(Material.EMERALD_BLOCK, "§a§l저장", "§7shop.yml 에 저장하고 킷 상점에 즉시 적용합니다."));
        inv.setItem(E_COLOR, GuiUtil.button(h.guiItem, "§6킷 상자 색 변경", "§e좌클릭 §7- 다음 / §e우클릭 §7- 이전"));
        if (!h.isNew) {
            inv.setItem(E_DELETE, GuiUtil.button(Material.TNT, "§c§l킷 삭제", "§7쉬프트 클릭으로 삭제합니다."));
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
            KitItemData kit = shopManager.getKit(key);
            if (shopManager.removeKit(key)) {
                player.sendMessage("§c[킷 관리] §f" + (kit != null ? kit.displayName() : key) + "§c 킷을 삭제했습니다.");
            }
            openList(player, list.page);
            return;
        }
        openExistingEditor(player, key, list.page);
    }

    private void handleEdit(InventoryClickEvent event, Player player, EditHolder h, boolean top) {
        ItemStack clicked = event.getCurrentItem();

        // 내 인벤토리 클릭 → 내용물에 복사해 넣기
        if (!top) {
            if (clicked == null || clicked.getType().isAir()) return;
            for (int i = 0; i < CONTENT_SIZE; i++) {
                if (h.contents[i] == null) {
                    h.contents[i] = clicked.clone();
                    render(h);
                    return;
                }
            }
            player.sendMessage("§c킷 내용물 칸(" + CONTENT_SIZE + "칸)이 가득 찼습니다.");
            return;
        }

        int slot = event.getRawSlot();
        boolean shift = event.isShiftClick();

        // 내용물 칸
        if (slot >= 0 && slot < CONTENT_SIZE) {
            ItemStack item = h.contents[slot];
            if (item == null) return;
            if (shift && event.isLeftClick()) {
                if (item.getAmount() < item.getMaxStackSize()) item.setAmount(item.getAmount() + 1);
            } else if (event.isRightClick()) {
                if (item.getAmount() > 1) item.setAmount(item.getAmount() - 1);
                else h.contents[slot] = null;
            } else {
                h.contents[slot] = null;
            }
            render(h);
            return;
        }

        switch (slot) {
            case PRICE_M100 -> h.price -= shift ? 1000 : 100;
            case PRICE_M10 -> h.price -= 10;
            case PRICE_M1 -> h.price -= 1;
            case PRICE_P1 -> h.price += 1;
            case PRICE_P10 -> h.price += 10;
            case PRICE_P100 -> h.price += shift ? 1000 : 100;
            case E_COLOR -> {
                int index = SHULKERS.indexOf(h.guiItem);
                int next = event.isRightClick() ? index - 1 : index + 1;
                h.guiItem = SHULKERS.get((next % SHULKERS.size() + SHULKERS.size()) % SHULKERS.size());
            }
            case E_NAME -> {
                ChatInput.ask(player, "§e[킷 관리] §f새 킷 이름을 채팅으로 입력하세요. §7(& 색코드 사용 가능)", text -> {
                    if (text != null) h.displayName = GuiUtil.color(text);
                    openEditor(player, h);
                });
                return;
            }
            case E_BACK -> { openList(player, h.returnPage); return; }
            case E_SAVE -> {
                List<ItemStack> contents = new ArrayList<>();
                for (ItemStack item : h.contents) if (item != null) contents.add(item);
                if (contents.isEmpty()) {
                    player.sendMessage("§c킷 내용물이 비어 있습니다. 내 인벤토리에서 아이템을 클릭해 넣으세요.");
                    return;
                }
                shopManager.saveKit(h.key, h.displayName, h.price, h.guiItem, contents);
                player.sendMessage("§a[킷 관리] §f" + h.displayName + "§a 킷을 저장했습니다. §7(" + contents.size() + "칸 / " + CoinUtil.format(h.price) + ")");
                openList(player, h.isNew ? Integer.MAX_VALUE : h.returnPage);
                return;
            }
            case E_DELETE -> {
                if (h.isNew || !shift) return;
                shopManager.removeKit(h.key);
                player.sendMessage("§c[킷 관리] §f" + h.displayName + "§c 킷을 삭제했습니다.");
                openList(player, h.returnPage);
                return;
            }
            default -> { return; }
        }
        h.price = GuiUtil.clamp(h.price, 0, MAX_PRICE);
        render(h);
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
