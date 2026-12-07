package cjs.DIDI_SMP.gui;

import cjs.DIDI_SMP.managers.ShopManager;
import cjs.DIDI_SMP.utils.CoinUtil;
import cjs.DIDI_SMP.utils.ItemBuilder;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 관리자용 '판매 물품 관리' GUI.
 *  - 목록 화면 : 등록된 판매 물품을 보여주고, 내 인벤토리 아이템을 클릭하면 새로 등록합니다.
 *  - 편집 화면 : 판매 개수 / 보상 / 카테고리 / 표시 이름을 설정하고 저장·삭제합니다.
 */
public class SalesAdminGUI {

    public static final int PAGE_SIZE = 45;

    // 목록 화면 슬롯
    public static final int LIST_PREV = 45;
    public static final int LIST_INFO = 49;
    public static final int LIST_HUB = 48;
    public static final int LIST_NEXT = 53;

    // 편집 화면 슬롯
    public static final int EDIT_PREVIEW = 4;
    public static final int SELL_MINUS_10 = 10, SELL_MINUS_1 = 11, SELL_DISPLAY = 13, SELL_PLUS_1 = 15, SELL_PLUS_10 = 16;
    public static final int REWARD_MINUS_10 = 19, REWARD_MINUS_1 = 20, REWARD_DISPLAY = 22, REWARD_PLUS_1 = 24, REWARD_PLUS_10 = 25;
    public static final int EDIT_CATEGORY = 29, EDIT_NAME = 33;
    public static final int EDIT_BACK = 36, EDIT_SAVE = 40, EDIT_DELETE = 44;

    public static final int MAX_SELL_AMOUNT = 64;
    public static final int MAX_REWARD_AMOUNT = 1_000_000;

    /** 목록 화면 홀더 */
    public static class ListHolder implements InventoryHolder {
        public final String category;
        public final int page;
        public final List<Material> slotMaterials = new ArrayList<>();
        private Inventory inventory;

        public ListHolder(String category, int page) {
            this.category = category;
            this.page = page;
        }

        @Override
        public @NotNull Inventory getInventory() {
            return inventory;
        }
    }

    /** 편집 화면 홀더 (편집 중인 값을 들고 있습니다) */
    public static class EditHolder implements InventoryHolder {
        public final Material material;
        public final boolean existing;
        public final int returnPage;
        public final String returnCategory;
        public String displayName;
        public int sellAmount;
        public int rewardAmount;
        public String category;
        private Inventory inventory;

        public EditHolder(Material material, boolean existing, String returnCategory, int returnPage, String displayName, int sellAmount, int rewardAmount, String category) {
            this.material = material;
            this.existing = existing;
            this.returnCategory = returnCategory;
            this.returnPage = returnPage;
            this.displayName = displayName;
            this.sellAmount = sellAmount;
            this.rewardAmount = rewardAmount;
            this.category = category;
        }

        @Override
        public @NotNull Inventory getInventory() {
            return inventory;
        }
    }

    private final ShopManager shopManager;

    public SalesAdminGUI(ShopManager shopManager) {
        this.shopManager = shopManager;
    }

    public ShopManager getShopManager() {
        return shopManager;
    }

    // ----------------------------------------------------------------------
    // 목록 화면
    // ----------------------------------------------------------------------

    /** 카테고리 하나의 판매 물품 목록을 엽니다. */
    public void openList(Player player, String category, int page) {
        List<Material> materials = shopManager.getSalesItemsIn(category);
        int maxPage = Math.max(1, (materials.size() + PAGE_SIZE - 1) / PAGE_SIZE);
        page = Math.max(1, Math.min(page, maxPage));

        ShopManager.Category def = shopManager.getCategory(ShopManager.SELL, category);
        String categoryName = def != null ? def.name() : category;
        ListHolder holder = new ListHolder(category, page);
        Inventory inv = Bukkit.createInventory(holder, 54, Component.text("§8판매 - " + categoryName + " §7(" + page + "/" + maxPage + ")"));
        holder.inventory = inv;

        for (int i = 0; i < PAGE_SIZE; i++) {
            int index = (page - 1) * PAGE_SIZE + i;
            if (index >= materials.size()) break;
            Material material = materials.get(index);
            ShopManager.ShopItemData data = shopManager.getSalesItemInfo(material);
            if (data == null) continue;
            inv.setItem(holder.slotMaterials.size(), new ItemBuilder(material)
                    .withName("§f" + data.displayName())
                    .withLore(
                            "§7판매 개수: §e" + data.sellAmount() + "개",
                            "§7보상: §b" + CoinUtil.format(data.rewardAmount()),
                            " ",
                            "§a좌클릭 §7- 수정",
                            "§c쉬프트+우클릭 §7- 삭제")
                    .build());
            holder.slotMaterials.add(material);
        }

        for (int i = 45; i < 54; i++) {
            inv.setItem(i, new ItemBuilder(Material.GRAY_STAINED_GLASS_PANE).withName(" ").build());
        }
        if (page > 1) {
            inv.setItem(LIST_PREV, new ItemBuilder(Material.ARROW).withName("§e이전 페이지").build());
        }
        if (page < maxPage) {
            inv.setItem(LIST_NEXT, new ItemBuilder(Material.ARROW).withName("§e다음 페이지").build());
        }
        inv.setItem(LIST_HUB, new ItemBuilder(Material.BARRIER).withName("§c← 판매 카테고리 목록으로").build());
        inv.setItem(LIST_INFO, new ItemBuilder(Material.BOOK)
                .withName("§6판매 물품 등록 방법")
                .withLore(
                        "§f내 인벤토리§7에서 아이템을 클릭하면",
                        "§7그 아이템을 이 카테고리(§e" + categoryName + "§7)에 등록합니다.",
                        " ",
                        "§7이 카테고리의 물품: §e" + materials.size() + "종",
                        "§8※ 판매는 아이템 '종류' 기준으로 처리됩니다.")
                .build());

        player.openInventory(inv);
    }

    // ----------------------------------------------------------------------
    // 편집 화면
    // ----------------------------------------------------------------------

    /** 인벤토리에서 고른 아이템으로 편집 화면을 엽니다. 이미 등록된 종류면 기존 값을 불러옵니다. */
    public void openEditorFor(Player player, ItemStack picked, String returnCategory, int returnPage) {
        Material material = picked.getType();
        ShopManager.ShopItemData data = shopManager.getSalesItemInfo(material);
        EditHolder holder;
        if (data != null) {
            holder = new EditHolder(material, true, returnCategory, returnPage, data.displayName(), data.sellAmount(), data.rewardAmount(), data.category());
        } else {
            String name = defaultName(picked);
            holder = new EditHolder(material, false, returnCategory, returnPage, name, 1, 1, returnCategory);
        }
        openEditor(player, holder);
    }

    private String defaultName(ItemStack item) {
        if (item.hasItemMeta() && item.getItemMeta().hasDisplayName()) {
            return net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText()
                    .serialize(item.getItemMeta().displayName());
        }
        // 예: IRON_INGOT -> Iron Ingot (이름 변경 버튼으로 한국어 이름을 지정하세요)
        String[] parts = item.getType().name().toLowerCase().split("_");
        StringBuilder sb = new StringBuilder();
        for (String part : parts) {
            if (part.isEmpty()) continue;
            if (!sb.isEmpty()) sb.append(' ');
            sb.append(Character.toUpperCase(part.charAt(0))).append(part.substring(1));
        }
        return sb.toString();
    }

    /** 편집 화면을 (다시) 엽니다. */
    public void openEditor(Player player, EditHolder holder) {
        Inventory inv = Bukkit.createInventory(holder, 45, Component.text("§8판매 물품 설정"));
        holder.inventory = inv;
        render(holder);
        player.openInventory(inv);
    }

    /** 편집 화면의 버튼/표시를 현재 값으로 다시 그립니다. */
    public void render(EditHolder h) {
        Inventory inv = h.inventory;
        inv.clear();

        ItemStack filler = new ItemBuilder(Material.BLACK_STAINED_GLASS_PANE).withName(" ").build();
        for (int i = 0; i < inv.getSize(); i++) inv.setItem(i, filler);

        inv.setItem(EDIT_PREVIEW, new ItemBuilder(h.material)
                .withName("§f" + h.displayName)
                .withLore(
                        h.existing ? "§e(이미 등록된 물품 - 수정 중)" : "§a(새 물품 등록 중)",
                        " ",
                        "§7카테고리: §e" + categoryName(h.category),
                        "§7교환: §e" + h.displayName + " " + h.sellAmount + "개",
                        "§7보상: §b" + CoinUtil.format(h.rewardAmount),
                        " ",
                        "§8※ 실제 필요 개수는 판매량에 따라 자동으로 조금 늘어날 수 있습니다.")
                .build());

        // 판매 개수
        inv.setItem(SELL_MINUS_10, button(Material.RED_STAINED_GLASS_PANE, "§c판매 개수 -10"));
        inv.setItem(SELL_MINUS_1, button(Material.PINK_STAINED_GLASS_PANE, "§c판매 개수 -1"));
        inv.setItem(SELL_DISPLAY, new ItemBuilder(h.material)
                .withAmount(Math.max(1, Math.min(h.sellAmount, h.material.getMaxStackSize())))
                .withName("§f판매에 필요한 개수: §e" + h.sellAmount + "개")
                .withLore("§7플레이어가 이만큼 팔면 보상을 받습니다.", "§7(1 ~ " + MAX_SELL_AMOUNT + ")")
                .build());
        inv.setItem(SELL_PLUS_1, button(Material.LIME_STAINED_GLASS_PANE, "§a판매 개수 +1"));
        inv.setItem(SELL_PLUS_10, button(Material.GREEN_STAINED_GLASS_PANE, "§a판매 개수 +10"));

        // 보상
        inv.setItem(REWARD_MINUS_10, button(Material.RED_STAINED_GLASS_PANE, "§c보상 -10", "§7쉬프트 클릭: -100"));
        inv.setItem(REWARD_MINUS_1, button(Material.PINK_STAINED_GLASS_PANE, "§c보상 -1"));
        inv.setItem(REWARD_DISPLAY, new ItemBuilder(CoinUtil.createIcon())
                .withAmount(1)
                .withName("§f보상: §b" + CoinUtil.format(h.rewardAmount))
                .withLore("§7판매 1회당 지급되는 화폐 개수입니다.")
                .build());
        inv.setItem(REWARD_PLUS_1, button(Material.LIME_STAINED_GLASS_PANE, "§a보상 +1"));
        inv.setItem(REWARD_PLUS_10, button(Material.GREEN_STAINED_GLASS_PANE, "§a보상 +10", "§7쉬프트 클릭: +100"));

        // 카테고리 / 이름
        List<String> categoryLore = new ArrayList<>();
        ShopManager.Category current = shopManager.getCategory(ShopManager.SELL, h.category);
        for (ShopManager.Category c : shopManager.getCategories(ShopManager.SELL)) {
            categoryLore.add((c.key().equals(h.category) ? "§a▶ " : "§7  ") + c.name());
        }
        categoryLore.add(" ");
        categoryLore.add("§e좌클릭 §7- 다음 카테고리");
        categoryLore.add("§e우클릭 §7- 이전 카테고리");
        categoryLore.add("§e쉬프트 클릭 §7- 새 카테고리 만들기 (채팅)");
        inv.setItem(EDIT_CATEGORY, new ItemBuilder(current != null ? current.icon() : Material.BOOKSHELF)
                .withName("§6카테고리: §e" + (current != null ? current.name() : h.category))
                .withLore(categoryLore)
                .build());

        inv.setItem(EDIT_NAME, new ItemBuilder(Material.NAME_TAG)
                .withName("§6표시 이름: §f" + h.displayName)
                .withLore("§e클릭 §7- 채팅으로 새 이름 입력")
                .build());

        // 하단 버튼
        inv.setItem(EDIT_BACK, button(Material.ARROW, "§7← 목록으로 (저장 안 함)"));
        inv.setItem(EDIT_SAVE, button(Material.EMERALD_BLOCK, "§a§l저장", "§7설정을 shop.yml 에 저장하고 즉시 적용합니다."));
        if (h.existing) {
            inv.setItem(EDIT_DELETE, button(Material.TNT, "§c§l판매 물품 삭제", "§7쉬프트 클릭으로 삭제합니다."));
        }
    }

    public String categoryName(String key) {
        ShopManager.Category c = shopManager.getCategory(ShopManager.SELL, key);
        return c != null ? c.name() : key;
    }

    private ItemStack button(Material material, String name, String... lore) {
        return new ItemBuilder(material).withName(name).withLore(lore).build();
    }
}
