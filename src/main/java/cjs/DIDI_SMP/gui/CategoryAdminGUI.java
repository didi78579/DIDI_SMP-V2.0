package cjs.DIDI_SMP.gui;

import cjs.DIDI_SMP.managers.ShopManager;
import cjs.DIDI_SMP.managers.ShopManager.Category;
import cjs.DIDI_SMP.utils.ItemBuilder;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;

/**
 * 관리자용 '카테고리 관리' GUI. 판매 / 구매 카테고리를 만들고, 이름·아이콘·순서를 바꾸고, 삭제합니다.
 * 카테고리를 좌클릭하면 그 카테고리의 물품 관리 화면으로 넘어갑니다.
 */
public class CategoryAdminGUI implements Listener {

    private static final int SLOT_BACK = 45, SLOT_NEW = 49, SLOT_INFO = 53;
    private static final int MAX_SHOWN = 45;

    private static CategoryAdminGUI instance;

    public static class Holder implements InventoryHolder {
        final String type;
        final List<String> slotKeys = new ArrayList<>();
        private Inventory inventory;
        Holder(String type) { this.type = type; }
        @Override public @NotNull Inventory getInventory() { return inventory; }
    }

    private final ShopManager shopManager;
    private SalesAdminGUI salesAdminGUI;
    private PurchaseAdminGUI purchaseAdminGUI;

    public CategoryAdminGUI(ShopManager shopManager) {
        this.shopManager = shopManager;
        instance = this;
    }

    public void setTargets(SalesAdminGUI salesAdminGUI, PurchaseAdminGUI purchaseAdminGUI) {
        this.salesAdminGUI = salesAdminGUI;
        this.purchaseAdminGUI = purchaseAdminGUI;
    }

    /** 다른 관리 화면에서 카테고리 화면으로 돌아올 때 사용합니다. */
    public static void openCategories(Player player, String type) {
        if (instance != null) instance.open(player, type);
    }

    private static String typeName(String type) {
        return ShopManager.SELL.equals(type) ? "판매" : "구매";
    }

    public void open(Player player, String type) {
        Holder holder = new Holder(type);
        Inventory inv = Bukkit.createInventory(holder, 54, Component.text("§8" + typeName(type) + " 카테고리 관리"));
        holder.inventory = inv;

        List<Category> categories = shopManager.getCategories(type);
        for (int i = 0; i < categories.size() && i < MAX_SHOWN; i++) {
            Category c = categories.get(i);
            int count = shopManager.getCategoryItemCount(type, c.key());
            inv.setItem(i, new ItemBuilder(c.icon())
                    .withName("§e" + c.name())
                    .withLore(
                            "§7물품: §f" + count + "개" + (ShopManager.SELL.equals(type) && count == 0 ? " §8(비어 있어 플레이어에게 안 보임)" : ""),
                            " ",
                            "§a좌클릭 §7- 물품 관리",
                            "§e우클릭 §7- 이름 변경 (채팅)",
                            "§e쉬프트+좌클릭 §7- 손에 든 아이템으로 아이콘 변경",
                            "§eQ §7- 앞으로 이동  §eCtrl+Q §7- 뒤로 이동",
                            "§c쉬프트+우클릭 §7- 삭제 (비어 있을 때만)")
                    .withFlags(ItemFlag.HIDE_ADDITIONAL_TOOLTIP)
                    .build());
            holder.slotKeys.add(c.key());
        }

        GuiUtil.fill(inv, Material.GRAY_STAINED_GLASS_PANE, 45, 54);
        inv.setItem(SLOT_BACK, GuiUtil.button(Material.BARRIER, "§c← 관리 메뉴로"));
        int max = ShopManager.SELL.equals(type) ? ShopManager.MAX_SELL_CATEGORIES : ShopManager.MAX_BUY_CATEGORIES;
        inv.setItem(SLOT_NEW, GuiUtil.button(Material.NETHER_STAR, "§a§l새 " + typeName(type) + " 카테고리 만들기",
                "§7클릭 후 채팅으로 이름을 입력합니다.",
                "§7아이콘은 손에 든 아이템으로 정해집니다. (빈 손이면 상자)",
                " ", "§7카테고리: §e" + categories.size() + " / " + max));
        inv.setItem(SLOT_INFO, GuiUtil.button(Material.BOOK, "§6안내",
                ShopManager.SELL.equals(type)
                        ? "§7판매 카테고리는 '마켓 → 판매' 화면에 표시됩니다."
                        : "§7구매 카테고리는 '마켓 → 구매' 화면에 표시됩니다.",
                "§7카테고리 순서대로 배치됩니다."));
        player.openInventory(inv);
    }

    @EventHandler
    public void onClick(InventoryClickEvent event) {
        if (!(event.getView().getTopInventory().getHolder(false) instanceof Holder holder)) return;
        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player player)) return;
        if (!player.hasPermission(GuiUtil.ADMIN_PERMISSION)) {
            player.closeInventory();
            return;
        }
        int slot = event.getRawSlot();
        if (slot < 0 || slot >= event.getView().getTopInventory().getSize()) return;
        String type = holder.type;

        if (slot == SLOT_BACK) {
            AdminHubGUI.openHub(player);
            return;
        }
        if (slot == SLOT_NEW) {
            ItemStack hand = player.getInventory().getItemInMainHand();
            Material icon = hand.getType().isAir() ? Material.CHEST : hand.getType();
            ChatInput.ask(player, "§e[카테고리] §f새 " + typeName(type) + " 카테고리 이름을 채팅으로 입력하세요. §7(& 색코드 사용 가능)", text -> {
                if (text != null) {
                    Category created = shopManager.createCategory(type, GuiUtil.color(text), icon);
                    if (created == null) {
                        player.sendMessage("§c카테고리를 만들 수 없습니다. (이름이 비었거나 최대 개수를 넘었습니다)");
                    } else {
                        player.sendMessage("§a[카테고리] §f" + created.name() + "§a 카테고리를 만들었습니다.");
                    }
                }
                open(player, type);
            });
            return;
        }
        if (slot >= holder.slotKeys.size()) return;

        String key = holder.slotKeys.get(slot);
        Category category = shopManager.getCategory(type, key);
        if (category == null) return;
        ClickType click = event.getClick();

        if (click == ClickType.DROP) {
            shopManager.moveCategory(type, key, -1);
            open(player, type);
        } else if (click == ClickType.CONTROL_DROP) {
            shopManager.moveCategory(type, key, 1);
            open(player, type);
        } else if (event.isShiftClick() && event.isRightClick()) {
            if (shopManager.deleteCategory(type, key)) {
                player.sendMessage("§c[카테고리] §f" + category.name() + "§c 카테고리를 삭제했습니다.");
            } else {
                player.sendMessage("§c물품이 남아 있는 카테고리는 삭제할 수 없습니다. 물품을 먼저 옮기거나 삭제하세요.");
            }
            open(player, type);
        } else if (event.isShiftClick() && event.isLeftClick()) {
            ItemStack hand = player.getInventory().getItemInMainHand();
            if (hand.getType().isAir()) {
                player.sendMessage("§c아이콘으로 쓸 아이템을 손에 든 상태에서 쉬프트+좌클릭하세요.");
                return;
            }
            shopManager.setCategoryIcon(type, key, hand.getType());
            open(player, type);
        } else if (event.isRightClick()) {
            ChatInput.ask(player, "§e[카테고리] §f'" + category.name() + "§f' 의 새 이름을 채팅으로 입력하세요.", text -> {
                if (text != null) {
                    shopManager.renameCategory(type, key, GuiUtil.color(text));
                    player.sendMessage("§a[카테고리] 이름을 §f" + GuiUtil.color(text) + "§a(으)로 바꿨습니다.");
                }
                open(player, type);
            });
        } else if (event.isLeftClick()) {
            if (ShopManager.SELL.equals(type)) {
                salesAdminGUI.openList(player, key, 1);
            } else {
                purchaseAdminGUI.openList(player, key, 1);
            }
        }
    }

    @EventHandler
    public void onDrag(InventoryDragEvent event) {
        if (event.getView().getTopInventory().getHolder(false) instanceof Holder) event.setCancelled(true);
    }
}
