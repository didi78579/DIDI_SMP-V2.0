package cjs.DIDI_SMP.managers;

import cjs.DIDI_SMP.DIDI_SMP;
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
    // 패키지 선택 중인 플레이어와 그 상태를 저장합니다.
    private final Map<UUID, PackageSelectionState> selectingPlayers = new HashMap<>();
    // 패키지 종류별 아이템 목록 GUI를 저장합니다.
    private final Map<String, Inventory> packageSourceGUIs = new HashMap<>();

    private static final int MAX_PICK_COUNT = 256;
    public static final String PACKAGE_SELECT_TITLE_PREFIX = "§c레드스톤 패키지";

    // 플레이어의 패키지 선택 상태를 저장하는 클래스
    public static class PackageSelectionState {
        final ItemStack[] savedStorage; // 핫바를 포함한 36칸 인벤토리
        int currentItemCount = 0;
        final BukkitTask timeoutTask;
        final int price;
        final String packageId;
        final String displayName;

        PackageSelectionState(ItemStack[] savedStorage, BukkitTask timeoutTask, int price, String packageId, String displayName) {
            this.savedStorage = savedStorage;
            this.timeoutTask = timeoutTask;
            this.price = price;
            this.packageId = packageId;
            this.displayName = displayName;
        }

        public int getCurrentItemCount() {
            return currentItemCount;
        }
    } // PackageSelectionState 클래스 종료

    public void startPackageSelection(Player player, ShopManager.PurchaseItemData packageData) {
        if (isPlayerSelecting(player)) {
            player.sendMessage("§c이미 패키지 상품을 선택하고 있습니다.");
            return;
        }

        // 0. 선불 결제
        int price = packageData.price();
        if (PaymentUtil.getTotalDiamondValue(player) < price) {
            player.sendMessage("§c다이아몬드가 부족하여 패키지를 구매할 수 없습니다. (§b" + price + "개§c 필요)");
            player.closeInventory();
            return;
        }
        PaymentUtil.consumeDiamonds(player, price);
        player.sendMessage("§a" + price + " 다이아를 지불하고 " + packageData.displayName() + " 선택을 시작합니다. (5분 제한)");

        // 1. 인벤토리 전체(36칸) 저장
        ItemStack[] savedStorage = player.getInventory().getStorageContents().clone();

        // 2. 타임아웃 설정 (예: 5분)
        BukkitTask timeoutTask = Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (isPlayerSelecting(player)) {
                cancelSelection(player, "§c시간이 초과되어 패키지 선택이 취소되었습니다.", true);
            }
        }, 20L * 60 * 5);

        // 3. 플레이어 상태 저장 및 인벤토리 비우기
        PackageSelectionState state = new PackageSelectionState(savedStorage, timeoutTask, price, packageData.configKey(), packageData.displayName());
        selectingPlayers.put(player.getUniqueId(), state);
        
        // 4. 아이템 선택 GUI를 먼저 엽니다.
        Inventory sourceGUI = packageSourceGUIs.get(packageData.configKey());
        if (sourceGUI == null) {
            player.sendMessage("§c해당 패키지의 아이템 목록을 불러올 수 없습니다.");
            cancelSelection(player, "§c패키지 선택이 오류로 취소되었습니다.", true);
            return;
        }
        player.openInventory(sourceGUI);

        // 5. 1틱 후에 인벤토리를 비우고 핫바를 채워 시각적 문제를 해결합니다.
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            player.getInventory().clear();
            ItemStack grayGlass = new ItemBuilder(Material.GRAY_STAINED_GLASS_PANE).withName(" ").build();
            for (int i = 0; i < 9; i++) {
                player.getInventory().setItem(i, grayGlass);
            }
        }, 1L);
    }

    public void cancelSelection(Player player, String message, boolean refund) {
        PackageSelectionState state = selectingPlayers.remove(player.getUniqueId());
        if (state != null) {
            state.timeoutTask.cancel();
            restoreInventory(player, state);
            player.closeInventory();
            player.sendMessage(message);
            // 환불 처리
            if (refund) {
                player.getInventory().addItem(new ItemStack(Material.DIAMOND, state.price));
                player.sendMessage("§e[패키지] §7구매가 취소되어 " + state.price + " 다이아를 환불받았습니다.");
            }
        }
    }

    public void completeSelection(Player player) {
        PackageSelectionState state = selectingPlayers.get(player.getUniqueId());
        if (state == null) return;

        // 2. 셜커 상자 생성 및 아이템 담기
        Material shulkerMaterial;
        switch (state.packageId) {
            case "packages.WOOD_PACKAGE":
                shulkerMaterial = Material.BROWN_SHULKER_BOX;
                break;
            case "packages.ARROW_PACKAGE":
                shulkerMaterial = Material.WHITE_SHULKER_BOX;
                break;
            case "packages.REDSTONE_PACKAGE":
                shulkerMaterial = Material.RED_SHULKER_BOX;
                break;
            default:
                shulkerMaterial = Material.SHULKER_BOX;
                break;
        }
        ItemStack shulkerBox = new ItemStack(shulkerMaterial);
        BlockStateMeta bsm = (BlockStateMeta) shulkerBox.getItemMeta();
        if (bsm == null) return;
        ShulkerBox shulker = (ShulkerBox) bsm.getBlockState();
        Inventory shulkerInventory = shulker.getInventory();

        // 선택 GUI 하단부의 아이템들을 셜커에 담기
        // 플레이어 인벤토리 상단 27칸의 아이템을 셜커에 담습니다.
        for (int i = 9; i < 36; i++) {
            ItemStack item = player.getInventory().getItem(i);
            if (item != null && item.getType() != Material.GRAY_STAINED_GLASS_PANE) { // 장식용 유리는 제외
                shulkerInventory.addItem(item);
            }
        }
        bsm.setBlockState(shulker);
        shulkerBox.setItemMeta(bsm);

        // 3. 인벤토리 복원 및 셜커 상자 지급
        // 셜커 상자에 패키지 이름 설정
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
        // 핫바를 제외한 인벤토리의 아이템 개수를 셉니다.
        for (int i = 9; i < 36; i++) {
            ItemStack item = player.getInventory().getItem(i);
            if (item != null) {
                count += item.getAmount();
            }
        }
        state.currentItemCount = count;

        // 플레이어에게 현재 개수 알림 (예: 액션바)
        player.sendActionBar(Component.text("§c아이템 개수: " + count + " / " + MAX_PICK_COUNT + " (4세트)"));
    }

    private void restoreInventory(Player player, PackageSelectionState state) {
        // 인벤토리를 완전히 비운 후, 저장된 원래 인벤토리 상태로 덮어씁니다.
        player.getInventory().clear();
        player.getInventory().setStorageContents(state.savedStorage);
    }
    
    // ... (PackageManager 생성자 및 getPlugin 메소드는 이전과 동일)
    public PackageManager(DIDI_SMP plugin) {
        this.plugin = plugin;
        this.packageSourceGUIs.put("packages.REDSTONE_PACKAGE", createRedstoneSourceGUI());
        this.packageSourceGUIs.put("packages.WOOD_PACKAGE", createWoodSourceGUI());
        this.packageSourceGUIs.put("packages.ARROW_PACKAGE", createArrowSourceGUI());
    }

    public DIDI_SMP getPlugin() {
        return plugin;
    }

    private Inventory createRedstoneSourceGUI() {
        Inventory gui = Bukkit.createInventory(null, 54, Component.text("§c아이템 목록 (클릭하여 가져오기)"));
        // 레드스톤 관련 아이템 목록
        List<Material> redstoneItems = new ArrayList<>(Arrays.asList(
                // 신호 전달
                Material.REDSTONE, Material.REDSTONE_TORCH, Material.REDSTONE_BLOCK, Material.REPEATER,
                Material.COMPARATOR, Material.COPPER_BULB,
                // 신호 발생
                Material.TARGET, Material.LEVER, Material.OAK_BUTTON, Material.STONE_BUTTON,
                Material.OAK_PRESSURE_PLATE, Material.STONE_PRESSURE_PLATE,
                Material.LIGHT_WEIGHTED_PRESSURE_PLATE, Material.HEAVY_WEIGHTED_PRESSURE_PLATE,
                Material.SCULK_SENSOR, Material.TRIPWIRE_HOOK, Material.STRING, Material.LECTERN,
                Material.DAYLIGHT_DETECTOR, Material.LIGHTNING_ROD, Material.OBSERVER, Material.TRAPPED_CHEST,
                // 블록 이동
                Material.PISTON, Material.STICKY_PISTON, Material.SLIME_BLOCK, Material.HONEY_BLOCK,
                // 수송
                Material.DISPENSER, Material.DROPPER, Material.HOPPER,
                Material.RAIL, Material.POWERED_RAIL, Material.DETECTOR_RAIL, Material.ACTIVATOR_RAIL,
                Material.MINECART, Material.CHEST_MINECART, Material.HOPPER_MINECART,
                // 기타
                Material.NOTE_BLOCK, Material.IRON_DOOR, Material.IRON_TRAPDOOR, Material.TNT,
                Material.REDSTONE_LAMP, Material.CRAFTER
        ));

        for (int i = 0; i < redstoneItems.size(); i++) {
            if (i >= 45) break; // 마지막 줄은 컨트롤 버튼용
            gui.setItem(i, new ItemStack(redstoneItems.get(i), 64));
        }

        // 마지막 슬롯: 수취 확인 버튼
        gui.setItem(53, new ItemBuilder(Material.GREEN_WOOL).withName("§a수취 확인").build());

        return gui;
    }

    private Inventory createWoodSourceGUI() {
        Inventory gui = Bukkit.createInventory(null, 54, Component.text("§6나무 패키지 (아이템 선택)"));
        List<Material> woodItems = new ArrayList<>(Arrays.asList(
                // 원목
                Material.OAK_LOG, Material.SPRUCE_LOG, Material.BIRCH_LOG, Material.JUNGLE_LOG, Material.ACACIA_LOG,
                Material.DARK_OAK_LOG, Material.MANGROVE_LOG, Material.CHERRY_LOG, Material.CRIMSON_STEM, Material.WARPED_STEM
        ));

        for (int i = 0; i < woodItems.size(); i++) {
            if (i >= 45) break;
            gui.setItem(i, new ItemStack(woodItems.get(i), 64));
        }
        gui.setItem(53, new ItemBuilder(Material.GREEN_WOOL).withName("§a수취 확인").build());
        return gui;
    }

    private Inventory createArrowSourceGUI() {
        Inventory gui = Bukkit.createInventory(null, 54, Component.text("§e화살 패키지 (아이템 선택)"));
        List<ItemStack> arrowItems = new ArrayList<>();

        // 모든 PotionType에 대해 TIPPED_ARROW 생성
        for (org.bukkit.potion.PotionType type : org.bukkit.potion.PotionType.values()) {
            // 제작 불가능한 기본 물약(물, 평범한, 진한)은 제외합니다.
            if (type == org.bukkit.potion.PotionType.WATER || type == org.bukkit.potion.PotionType.MUNDANE || type == org.bukkit.potion.PotionType.THICK) {
                continue;
            }

            ItemStack arrow = new ItemStack(Material.TIPPED_ARROW);
            org.bukkit.inventory.meta.PotionMeta meta = (org.bukkit.inventory.meta.PotionMeta) arrow.getItemMeta();
            if (meta != null) {
                // 일반적으로 가장 유용한 연장(extended) 버전으로 설정
                meta.setBasePotionType(type);
                arrow.setItemMeta(meta);
                arrowItems.add(arrow);
            }
        }

        for (int i = 0; i < arrowItems.size(); i++) {
            if (i >= 45) break;
            ItemStack item = arrowItems.get(i);
            item.setAmount(64); // GUI에는 64개로 표시
            gui.setItem(i, item);
        }
        gui.setItem(53, new ItemBuilder(Material.GREEN_WOOL).withName("§a수취 확인").build());
        return gui;
    }
}