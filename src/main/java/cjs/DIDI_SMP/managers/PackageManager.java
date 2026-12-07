package cjs.DIDI_SMP.managers;

import cjs.DIDI_SMP.DIDI_SMP;
import cjs.DIDI_SMP.utils.CoinUtil;
import cjs.DIDI_SMP.utils.ItemBuilder;
import cjs.DIDI_SMP.utils.PaymentUtil;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.block.ShulkerBox;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.BlockStateMeta;
import org.bukkit.scheduler.BukkitTask;

import java.util.*;

public class PackageManager {

    private final DIDI_SMP plugin;
    private final Map<UUID, PackageSelectionState> selectingPlayers = new HashMap<>();
    private final ShopManager shopManager;

    public static final int DEFAULT_MAX_PICK_COUNT = 256;
    public static final int CONFIRM_SLOT = 53;

    /** 패키지 아이템 선택 창 (어떤 패키지든 이 홀더로 구분합니다) */
    public static class SourceHolder implements org.bukkit.inventory.InventoryHolder {
        private Inventory inventory;
        @Override
        public @org.jetbrains.annotations.NotNull Inventory getInventory() {
            return inventory;
        }
    }

    public static class PackageSelectionState {
        final ItemStack[] savedStorage;
        int currentItemCount = 0;
        final BukkitTask timeoutTask;
        final int price;
        final String packageId;
        final String displayName;
        final int maxItems;
        final Material shulker;

        PackageSelectionState(ItemStack[] savedStorage, BukkitTask timeoutTask, int price, String packageId, String displayName, int maxItems, Material shulker) {
            this.savedStorage = savedStorage;
            this.timeoutTask = timeoutTask;
            this.price = price;
            this.packageId = packageId;
            this.displayName = displayName;
            this.maxItems = maxItems;
            this.shulker = shulker;
        }

        public int getCurrentItemCount() {
            return currentItemCount;
        }

        public int getMaxItems() {
            return maxItems;
        }
    }

    public void startPackageSelection(Player player, ShopManager.PurchaseItemData packageData) {
        if (isPlayerSelecting(player)) {
            player.sendMessage("§c이미 패키지 상품을 선택하고 있습니다.");
            return;
        }

        List<ItemStack> choices = getChoices(packageData.configKey());
        if (choices.isEmpty()) {
            player.sendMessage("§c해당 패키지에 고를 수 있는 아이템이 없습니다. 관리자에게 문의하세요.");
            return;
        }

        int price = packageData.price();
        if (PaymentUtil.getTotalCoinValue(player) < price) {
            player.sendMessage("§c" + CoinUtil.name() + "이(가) 부족하여 패키지를 구매할 수 없습니다. (§b" + price + "개§c 필요)");
            player.closeInventory();
            return;
        }
        PaymentUtil.consumeCoins(player, price);
        player.sendMessage("§a" + CoinUtil.format(price) + "을(를) 지불하고 " + packageData.displayName() + " 선택을 시작합니다. (5분 제한)");

        // 원래 인벤토리(가방 + 핫바 36칸)를 깊은 복사로 보관합니다. 갑옷 · 왼손은 건드리지 않습니다.
        ItemStack[] savedStorage = deepCopy(player.getInventory().getStorageContents());

        BukkitTask timeoutTask = Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (isPlayerSelecting(player)) {
                cancelSelection(player, "§c시간이 초과되어 패키지 선택이 취소되었습니다.", true);
            }
        }, 20L * 60 * 5);

        PackageSelectionState state = new PackageSelectionState(savedStorage, timeoutTask, price, packageData.configKey(),
                packageData.displayName(), getMaxItems(packageData.configKey()), getShulker(packageData.configKey()));
        selectingPlayers.put(player.getUniqueId(), state);

        // 보관과 같은 틱에 비웁니다. (예전에는 1틱 뒤에 비워서 그 사이에 들어온 아이템이 사라질 수 있었습니다)
        // clear() 는 갑옷 · 왼손까지 지워서 환불 / 완료 후 갑옷이 사라지는 버그가 있었으므로 가방 칸만 비웁니다.
        player.getInventory().setStorageContents(new ItemStack[player.getInventory().getStorageContents().length]);
        ItemStack grayGlass = new ItemBuilder(Material.GRAY_STAINED_GLASS_PANE).withName(" ").build();
        for (int i = 0; i < 9; i++) {
            player.getInventory().setItem(i, grayGlass.clone());
        }
        player.openInventory(createSourceGUI(packageData.displayName(), choices, state.maxItems));
    }

    private static ItemStack[] deepCopy(ItemStack[] items) {
        ItemStack[] copy = new ItemStack[items.length];
        for (int i = 0; i < items.length; i++) {
            copy[i] = items[i] == null ? null : items[i].clone();
        }
        return copy;
    }

    /**
     * 패키지를 고르는 중에 죽었을 때: 고르던 아이템(공짜)은 떨어뜨리지 않고,
     * 원래 인벤토리와 환불 화폐를 정상적인 사망처럼 처리합니다.
     */
    public void handleDeath(Player player, List<ItemStack> drops, boolean keepInventory) {
        PackageSelectionState state = selectingPlayers.remove(player.getUniqueId());
        if (state == null) return;
        state.timeoutTask.cancel();

        // 지금 인벤토리의 가방 칸에는 고르던 아이템과 유리판만 있으므로 원래 것으로 되돌립니다.
        player.getInventory().setStorageContents(deepCopy(state.savedStorage));
        if (keepInventory) {
            CoinUtil.giveCoins(player, state.price);
        } else {
            drops.clear();
            for (ItemStack item : player.getInventory().getContents()) {
                if (item != null && !item.getType().isAir()) drops.add(item.clone());
            }
            int maxStack = Math.max(1, CoinUtil.createCoin(1).getMaxStackSize());
            for (long left = state.price; left > 0; left -= maxStack) {
                drops.add(CoinUtil.createCoin((int) Math.min(left, maxStack)));
            }
            player.getInventory().clear();
        }
        player.sendMessage("§e[패키지] §7사망하여 패키지 선택이 취소되고 " + CoinUtil.format(state.price) + "이(가) 환불되었습니다.");
    }

    /** 서버 종료 · 리로드 시 고르던 중인 모든 플레이어를 원래대로 되돌리고 환불합니다. */
    public void cancelAll() {
        for (UUID uuid : new ArrayList<>(selectingPlayers.keySet())) {
            Player player = Bukkit.getPlayer(uuid);
            if (player != null) {
                cancelSelection(player, "§c서버가 종료되어 패키지 선택이 취소되었습니다.", true);
            } else {
                selectingPlayers.remove(uuid);
            }
        }
    }

    public void cancelSelection(Player player, String message, boolean refund) {
        PackageSelectionState state = selectingPlayers.remove(player.getUniqueId());
        if (state != null) {
            state.timeoutTask.cancel();
            restoreInventory(player, state);
            player.closeInventory();
            player.sendMessage(message);
            if (refund) {
                CoinUtil.giveCoins(player, state.price);
                player.sendMessage("§e[패키지] §7구매가 취소되어 " + CoinUtil.format(state.price) + "을(를) 환불받았습니다.");
            }
        }
    }

    public void completeSelection(Player player) {
        PackageSelectionState state = selectingPlayers.get(player.getUniqueId());
        if (state == null) return;

        ItemStack shulkerBox = new ItemStack(state.shulker);
        BlockStateMeta bsm = (BlockStateMeta) shulkerBox.getItemMeta();
        if (bsm == null) return;
        ShulkerBox shulker = (ShulkerBox) bsm.getBlockState();
        Inventory shulkerInventory = shulker.getInventory();

        for (int i = 9; i < 36; i++) {
            ItemStack item = player.getInventory().getItem(i);
            if (item != null && item.getType() != Material.GRAY_STAINED_GLASS_PANE) {
                shulkerInventory.addItem(item);
            }
        }
        bsm.setBlockState(shulker);
        shulkerBox.setItemMeta(bsm);

        shulkerBox.editMeta(meta -> meta.displayName(Component.text(state.displayName)));

        selectingPlayers.remove(player.getUniqueId());
        state.timeoutTask.cancel();
        restoreInventory(player, state);

        HashMap<Integer, ItemStack> notFit = player.getInventory().addItem(shulkerBox);
        notFit.values().forEach(item -> player.getWorld().dropItemNaturally(player.getLocation(), item));

        player.sendMessage("§a" + state.displayName + " 구매를 완료했습니다!");
        player.closeInventory();
    }

    public boolean isPlayerSelecting(Player player) {
        return selectingPlayers.containsKey(player.getUniqueId());
    }

    public PackageSelectionState getPlayerState(Player player) {
        return selectingPlayers.get(player.getUniqueId());
    }

    public void updateCount(Player player) {
        PackageSelectionState state = getPlayerState(player);
        if (state == null) return;

        int count = 0;
        for (int i = 9; i < 36; i++) {
            ItemStack item = player.getInventory().getItem(i);
            if (item != null) {
                count += item.getAmount();
            }
        }
        state.currentItemCount = count;

        player.sendActionBar(Component.text("§c아이템 개수: " + count + " / " + state.maxItems));
    }

    /** 가방 + 핫바 칸만 원래대로 되돌립니다. 갑옷 · 왼손은 그대로 둡니다. */
    private void restoreInventory(Player player, PackageSelectionState state) {
        player.setItemOnCursor(null);
        player.getInventory().setStorageContents(deepCopy(state.savedStorage));
    }
    
    public PackageManager(DIDI_SMP plugin, ShopManager shopManager) {
        this.plugin = plugin;
        this.shopManager = shopManager;
    }

    public DIDI_SMP getPlugin() {
        return plugin;
    }

    // ---------------------------------------------------------------------
    // 패키지 설정 조회 (shop.yml 에 없으면 예전 기본값 사용)
    // ---------------------------------------------------------------------

    /** 패키지에서 고를 수 있는 아이템 목록 */
    public List<ItemStack> getChoices(String fullKey) {
        ShopManager.PackageData data = shopManager.getPackageData(fullKey);
        if (data != null && !data.choices().isEmpty()) return data.choices();
        return getDefaultChoices(fullKey);
    }

    public int getMaxItems(String fullKey) {
        ShopManager.PackageData data = shopManager.getPackageData(fullKey);
        return data != null && data.maxItems() > 0 ? data.maxItems() : DEFAULT_MAX_PICK_COUNT;
    }

    public Material getShulker(String fullKey) {
        ShopManager.PackageData data = shopManager.getPackageData(fullKey);
        if (data != null && data.shulker() != Material.SHULKER_BOX) return data.shulker();
        return switch (fullKey) {
            case "packages.WOOD_PACKAGE" -> Material.BROWN_SHULKER_BOX;
            case "packages.ARROW_PACKAGE" -> Material.WHITE_SHULKER_BOX;
            case "packages.REDSTONE_PACKAGE" -> Material.RED_SHULKER_BOX;
            default -> data != null ? data.shulker() : Material.SHULKER_BOX;
        };
    }

    /** 예전 버전에 코드로 들어 있던 기본 패키지 목록 (관리자가 GUI 로 저장하면 그 목록이 우선합니다) */
    public List<ItemStack> getDefaultChoices(String fullKey) {
        List<ItemStack> list = new ArrayList<>();
        switch (fullKey) {
            case "packages.REDSTONE_PACKAGE" -> {
                for (Material m : Arrays.asList(
                        Material.REDSTONE, Material.REDSTONE_TORCH, Material.REDSTONE_BLOCK, Material.REPEATER,
                        Material.COMPARATOR, Material.COPPER_BULB,
                        Material.TARGET, Material.LEVER, Material.OAK_BUTTON, Material.STONE_BUTTON,
                        Material.OAK_PRESSURE_PLATE, Material.STONE_PRESSURE_PLATE,
                        Material.LIGHT_WEIGHTED_PRESSURE_PLATE, Material.HEAVY_WEIGHTED_PRESSURE_PLATE,
                        Material.SCULK_SENSOR, Material.TRIPWIRE_HOOK, Material.STRING, Material.LECTERN,
                        Material.DAYLIGHT_DETECTOR, Material.LIGHTNING_ROD, Material.OBSERVER, Material.TRAPPED_CHEST,
                        Material.PISTON, Material.STICKY_PISTON, Material.SLIME_BLOCK, Material.HONEY_BLOCK,
                        Material.DISPENSER, Material.DROPPER, Material.HOPPER,
                        Material.RAIL, Material.POWERED_RAIL, Material.DETECTOR_RAIL, Material.ACTIVATOR_RAIL,
                        Material.MINECART, Material.CHEST_MINECART, Material.HOPPER_MINECART,
                        Material.NOTE_BLOCK, Material.IRON_DOOR, Material.IRON_TRAPDOOR, Material.TNT,
                        Material.REDSTONE_LAMP, Material.CRAFTER)) {
                    list.add(new ItemStack(m));
                }
            }
            case "packages.WOOD_PACKAGE" -> {
                for (Material m : Arrays.asList(
                        Material.OAK_LOG, Material.SPRUCE_LOG, Material.BIRCH_LOG, Material.JUNGLE_LOG, Material.ACACIA_LOG,
                        Material.DARK_OAK_LOG, Material.MANGROVE_LOG, Material.CHERRY_LOG, Material.CRIMSON_STEM, Material.WARPED_STEM)) {
                    list.add(new ItemStack(m));
                }
            }
            case "packages.ARROW_PACKAGE" -> {
                for (org.bukkit.potion.PotionType type : org.bukkit.potion.PotionType.values()) {
                    if (type == org.bukkit.potion.PotionType.WATER || type == org.bukkit.potion.PotionType.MUNDANE || type == org.bukkit.potion.PotionType.THICK) {
                        continue;
                    }
                    ItemStack arrow = new ItemStack(Material.TIPPED_ARROW);
                    if (arrow.getItemMeta() instanceof org.bukkit.inventory.meta.PotionMeta meta) {
                        meta.setBasePotionType(type);
                        arrow.setItemMeta(meta);
                        list.add(arrow);
                    }
                }
            }
            default -> { }
        }
        return list;
    }

    /** 플레이어가 아이템을 고르는 창을 만듭니다. */
    private Inventory createSourceGUI(String displayName, List<ItemStack> choices, int maxItems) {
        SourceHolder holder = new SourceHolder();
        Inventory gui = Bukkit.createInventory(holder, 54, Component.text(displayName + " §8(최대 " + maxItems + "개)"));
        holder.inventory = gui;
        for (int i = 0; i < choices.size() && i < ShopManager.MAX_PACKAGE_CHOICES; i++) {
            ItemStack item = choices.get(i).clone();
            item.setAmount(item.getMaxStackSize());
            gui.setItem(i, item);
        }
        gui.setItem(CONFIRM_SLOT, new ItemBuilder(Material.GREEN_WOOL).withName("§a수취 확인")
                .withLore("§7위 아이템 클릭: 1개 / 쉬프트 클릭: 1세트", "§7내 인벤토리 아이템 클릭: 1개 빼기 / 쉬프트: 전부 빼기").build());
        return gui;
    }
}
