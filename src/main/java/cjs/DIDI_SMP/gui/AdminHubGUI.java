package cjs.DIDI_SMP.gui;

import cjs.DIDI_SMP.DIDI_SMP;
import cjs.DIDI_SMP.managers.ShopManager;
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

/**
 * /admin 으로 여는 관리자 메인 메뉴.
 *  - 판매 물품 관리 (플레이어 → 서버)
 *  - 구매 상품 관리 (cPvP / 광물 / 마법부여 / 유틸리티)
 *  - 킷 관리
 *  - 패키지 관리
 *  - 화폐 설정
 */
public class AdminHubGUI implements Listener {

    private static final int SLOT_SALES = 10, SLOT_PURCHASE = 12, SLOT_KITS = 14, SLOT_PACKAGES = 16, SLOT_CURRENCY = 22;

    private static AdminHubGUI instance;

    private final ShopManager shopManager;
    private final SalesAdminGUI salesAdminGUI;
    private final PurchaseAdminGUI purchaseAdminGUI;
    private final KitAdminGUI kitAdminGUI;
    private final PackageAdminGUI packageAdminGUI;

    public static class Holder implements InventoryHolder {
        private Inventory inventory;

        @Override
        public @NotNull Inventory getInventory() {
            return inventory;
        }
    }

    public AdminHubGUI(ShopManager shopManager, SalesAdminGUI salesAdminGUI, PurchaseAdminGUI purchaseAdminGUI,
                       KitAdminGUI kitAdminGUI, PackageAdminGUI packageAdminGUI) {
        this.shopManager = shopManager;
        this.salesAdminGUI = salesAdminGUI;
        this.purchaseAdminGUI = purchaseAdminGUI;
        this.kitAdminGUI = kitAdminGUI;
        this.packageAdminGUI = packageAdminGUI;
        instance = this;
    }

    /** 어느 관리 화면에서든 메인 메뉴로 돌아갈 때 사용합니다. */
    public static void openHub(Player player) {
        if (instance != null) instance.open(player);
    }

    public void open(Player player) {
        Holder holder = new Holder();
        Inventory inv = Bukkit.createInventory(holder, 27, Component.text("§8관리자 메뉴"));
        holder.inventory = inv;
        GuiUtil.fill(inv, Material.GRAY_STAINED_GLASS_PANE, 0, 27);

        inv.setItem(SLOT_SALES, GuiUtil.button(Material.EMERALD, "§a§l판매 물품 관리",
                "§7판매 카테고리를 만들고, 카테고리별로", "§7팔 수 있는 물품과 보상(" + CoinUtil.name() + ")을 설정합니다.", " ", "§e클릭하여 열기"));
        inv.setItem(SLOT_PURCHASE, GuiUtil.button(Material.CHEST, "§b§l구매 상품 관리",
                "§7구매 카테고리를 만들고, 카테고리별로", "§7상점에서 파는 상품을 등록·수정합니다.", " ", "§e클릭하여 열기"));
        inv.setItem(SLOT_KITS, GuiUtil.button(Material.SHULKER_BOX, "§6§l킷 관리",
                "§7킷 상점의 킷을 만들고", "§7내용물과 가격을 설정합니다.", " ", "§e클릭하여 열기"));
        inv.setItem(SLOT_PACKAGES, new ItemBuilder(Material.BUNDLE).withName("§d§l패키지 관리")
                .withLore("§7골라 담는 패키지를 만들고", "§7고를 수 있는 아이템·가격·개수를 설정합니다.", " ", "§e클릭하여 열기")
                .withFlags(ItemFlag.HIDE_ADDITIONAL_TOOLTIP).build());

        ItemStack currency = new ItemBuilder(CoinUtil.createIcon())
                .withName("§e§l화폐 설정")
                .withLore(
                        "§7이름: §f" + CoinUtil.name(),
                        "§7방식: §f" + CoinUtil.describe(),
                        " ",
                        "§e좌클릭 §7- 지금 손에 든 아이템을 화폐로 등록",
                        "§e쉬프트+우클릭 §7- 등록 해제 (config.yml 기본값으로)",
                        "§e우클릭 §7- 화폐 이름 변경 (채팅)")
                .build();
        currency.setAmount(1);
        inv.setItem(SLOT_CURRENCY, currency);

        player.openInventory(inv);
    }

    @EventHandler
    public void onClick(InventoryClickEvent event) {
        if (!(event.getView().getTopInventory().getHolder(false) instanceof Holder)) return;
        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player player)) return;
        if (!player.hasPermission(GuiUtil.ADMIN_PERMISSION)) {
            player.closeInventory();
            return;
        }
        if (event.getRawSlot() < 0 || event.getRawSlot() >= event.getView().getTopInventory().getSize()) return;

        switch (event.getRawSlot()) {
            case SLOT_SALES -> CategoryAdminGUI.openCategories(player, ShopManager.SELL);
            case SLOT_PURCHASE -> CategoryAdminGUI.openCategories(player, ShopManager.BUY);
            case SLOT_KITS -> kitAdminGUI.openList(player, 1);
            case SLOT_PACKAGES -> packageAdminGUI.openList(player, 1);
            case SLOT_CURRENCY -> handleCurrency(event, player);
            default -> { }
        }
    }

    private void handleCurrency(InventoryClickEvent event, Player player) {
        DIDI_SMP plugin = DIDI_SMP.getInstance();
        if (event.isShiftClick() && event.isRightClick()) {
            CoinUtil.clearCustomItem(plugin);
            shopManager.rebuildInventories();
            player.sendMessage("§a사용자 지정 화폐를 해제했습니다. §7(" + CoinUtil.describe() + ")");
            open(player);
        } else if (event.isRightClick()) {
            ChatInput.ask(player, "§e[화폐 설정] §f새 화폐 이름을 채팅으로 입력하세요.", text -> {
                if (text != null) {
                    CoinUtil.setName(plugin, text);
                    shopManager.rebuildInventories();
                    player.sendMessage("§a화폐 이름을 §f" + text + "§a(으)로 변경했습니다.");
                }
                open(player);
            });
        } else if (event.isLeftClick()) {
            ItemStack hand = player.getInventory().getItemInMainHand();
            if (hand.getType().isAir()) {
                player.sendMessage("§c화폐로 쓸 아이템을 손(선택한 핫바 칸)에 든 상태에서 클릭하세요.");
                return;
            }
            CoinUtil.setCustomItem(plugin, hand);
            shopManager.rebuildInventories();
            player.sendMessage(Component.text("§a화폐로 등록했습니다: ").append(hand.displayName()));
            open(player);
        }
    }

    @EventHandler
    public void onDrag(InventoryDragEvent event) {
        if (event.getView().getTopInventory().getHolder(false) instanceof Holder) event.setCancelled(true);
    }
}
