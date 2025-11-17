package cjs.DIDI_SMP.managers;

import cjs.DIDI_SMP.DIDI_SMP;
import cjs.DIDI_SMP.utils.ItemBuilder;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Color;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.block.ShulkerBox;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.BlockStateMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class ShopManager {

    private final DIDI_SMP plugin;
    // GUI 제목을 상수로 관리하여 오류를 방지합니다.
    public static final Component MAIN_SHOP_TITLE = Component.text("§x§0§0§b§c§f§f상점");
    public static final Component SALES_SHOP_TITLE = Component.text("§x§0§0§b§c§f§f상점 - 판매");
    public static final Component ENCHANT_SHOP_TITLE = Component.text("§x§0§0§b§c§f§f상점 - 마법부여");
    public static final Component PACKAGE_SHOP_TITLE = Component.text("§x§0§0§b§c§f§f상점 - 패키지");
    public static final Component CPVP_SHOP_TITLE = Component.text("§x§0§0§b§c§f§f상점 - cPvP");
    public static final Component KITS_SHOP_TITLE = Component.text("§x§0§0§b§c§f§f상점 - 킷");

    // 아이템에 고유 ID를 저장하기 위한 키
    public static final NamespacedKey SHOP_ITEM_ID_KEY = new NamespacedKey("didi_smp", "shop_item_id");

    private final Inventory mainShopInventory;
    private final Inventory salesShopInventory;
    private final Inventory enchantShopInventory;
    private final Inventory packageShopInventory;
    private final Inventory cpvpShopInventory;
    private final Inventory kitsShopInventory;

    // 아이템 판매 정보를 담을 내부 데이터 클래스(Record)
    public record ShopItemData(String displayName, int sellAmount, int rewardAmount) {}
    // 아이템 구매 정보를 담을 포괄적인 데이터 클래스
    public record PurchaseItemData(String configKey, String displayName, int price, int amount, Material material, Map<Enchantment, Integer> enchantments, List<PotionEffect> potionEffects, Color potionColor, String lore) {}

    // 킷 구매 정보를 담을 데이터 클래스
    public record KitItemData(String configKey, String displayName, int price, Material guiItem, List<ItemStack> items) {}

    // 판매 아이템 정보를 저장할 Map
    private final Map<Material, ShopItemData> salesItemInfo = new HashMap<>();
    // 구매 아이템 정보를 저장할 Map (Key: shop.yml의 키값)
    private final Map<String, PurchaseItemData> purchaseInfo = new HashMap<>();
    // 킷 아이템 정보를 저장할 Map
    private final Map<String, KitItemData> kitInfo = new HashMap<>();
    // 동적 가격 변동을 위한 판매량 데이터
    private final Map<Material, Long> previousSalesVolume = new HashMap<>();
    private final Map<Material, Long> currentSalesVolume = new HashMap<>();
    private final File salesDataFile;
    private final FileConfiguration salesDataConfig;


    public ShopManager(DIDI_SMP plugin) {
        this.plugin = plugin;

        // 각 상점 GUI 생성
        mainShopInventory = Bukkit.createInventory(null, 27, MAIN_SHOP_TITLE);
        salesShopInventory = Bukkit.createInventory(null, 27, SALES_SHOP_TITLE);
        enchantShopInventory = Bukkit.createInventory(null, 54, ENCHANT_SHOP_TITLE);
        packageShopInventory = Bukkit.createInventory(null, 27, PACKAGE_SHOP_TITLE);
        cpvpShopInventory = Bukkit.createInventory(null, 54, CPVP_SHOP_TITLE);
        kitsShopInventory = Bukkit.createInventory(null, 27, KITS_SHOP_TITLE);

        // 판매량 데이터 파일 로드
        if (!plugin.getDataFolder().exists()) plugin.getDataFolder().mkdirs();
        this.salesDataFile = new File(plugin.getDataFolder(), "sales_data.yml");
        if (!salesDataFile.exists()) {
            try {
                salesDataFile.createNewFile();
            } catch (IOException e) {
                plugin.getLogger().severe("sales_data.yml 파일을 생성할 수 없습니다.");
            }
        }
        this.salesDataConfig = YamlConfiguration.loadConfiguration(salesDataFile);

        loadShopConfig();

        initializeMainShopItems();
        initializeEnchantShopItems();
        initializePackageShopItems();
        initializeCpvpShopItems();
        initializeKitsShopItems();
    }

    /**
     * 메인 상점 GUI에 카테고리 아이템들을 배치합니다.
     */
    private void initializeMainShopItems() {
        // 11 ~ 16 슬롯에 판매, 인챈트, cPvP, 킷, 패키지 순서로 정렬
        mainShopInventory.setItem(11, new ItemBuilder(Material.DIAMOND) // 판매
                .withName("§b판매")
                .withLore("§7광물, 전리품 등을 판매하는 곳입니다.", "§e클릭하여 이동")
                .build());

        mainShopInventory.setItem(12, new ItemBuilder(Material.ENCHANTING_TABLE) // 마법부여
                .withName("§d마법부여")
                .withLore("§7인챈트 아이템을 구매하는 곳입니다.", "§e클릭하여 이동")
                .build());

        mainShopInventory.setItem(13, new ItemBuilder(Material.END_CRYSTAL) // cPvP
                .withName("§5cPvP")
                .withLore("§7크리스탈 PvP 아이템을 구매하는 곳입니다.", "§e클릭하여 이동")
                .build());

        mainShopInventory.setItem(14, new ItemBuilder(Material.NETHER_STAR) // 킷 상점
                .withName("§6킷 상점")
                .withLore("§7특별한 아이템 묶음을 구매하는 곳입니다.", "§e클릭하여 이동")
                .build());

        mainShopInventory.setItem(15, new ItemBuilder(Material.BUNDLE) // 패키지
                .withName("§a패키지")
                .withLore("§7특별 구성된 패키지 상품을 구매하는 곳입니다.", "§e클릭하여 이동")
                .withFlags(ItemFlag.HIDE_ADDITIONAL_TOOLTIP) // 꾸러미의 기본 설명을 숨깁니다.
                .build());
    }

    /**
     * '마법부여' 카테고리 상점의 아이템들을 설정합니다.
     */
    private void initializeEnchantShopItems() {
        int slot = 0;
        for (PurchaseItemData data : purchaseInfo.values()) {
            if (data.material() != Material.ENCHANTED_BOOK) continue; // 마법부여 책만 필터링

            ItemBuilder builder = new ItemBuilder(data.material())
                    .withName("§b마법이 부여된 책") // 이름을 "마법이 부여된 책"으로 고정
                    .withPersistentData(SHOP_ITEM_ID_KEY, data.configKey()) // 고유 ID 저장
                    .withLore("§7클릭하여 마법 부여 책을 구매합니다.")
                    .withPrice(data.price());

            for (Map.Entry<Enchantment, Integer> enchantEntry : data.enchantments().entrySet()) {
                builder.withEnchantment(enchantEntry.getKey(), enchantEntry.getValue());
            }
            enchantShopInventory.setItem(slot++, builder.build());
        }
        addBackButton(enchantShopInventory);
    }

    /**
     * '패키지' 카테고리 상점의 아이템들을 설정합니다.
     */
    private void initializePackageShopItems() {
        // 레드스톤 패키지를 12번 슬롯에 배치
        PurchaseItemData redstoneData = purchaseInfo.get("packages.REDSTONE_PACKAGE");
        if (redstoneData != null) {
            packageShopInventory.setItem(12, new ItemBuilder(redstoneData.material())
                    .withName(redstoneData.displayName())
                    .withPersistentData(SHOP_ITEM_ID_KEY, redstoneData.configKey())
                    .withLore(redstoneData.lore())
                    .withPrice(redstoneData.price())
                    .build());
        }

        // 나무 패키지를 13번 슬롯에 배치
        PurchaseItemData woodData = purchaseInfo.get("packages.WOOD_PACKAGE");
        if (woodData != null) {
            packageShopInventory.setItem(13, new ItemBuilder(woodData.material())
                    .withName(woodData.displayName())
                    .withPersistentData(SHOP_ITEM_ID_KEY, woodData.configKey())
                    .withLore(woodData.lore())
                    .withPrice(woodData.price())
                    .build());
        }

        // 화살 패키지를 14번 슬롯에 배치
        PurchaseItemData arrowData = purchaseInfo.get("packages.ARROW_PACKAGE");
        if (arrowData != null) {
            packageShopInventory.setItem(14, new ItemBuilder(arrowData.material())
                    .withName(arrowData.displayName())
                    .withPersistentData(SHOP_ITEM_ID_KEY, arrowData.configKey())
                    .withLore(arrowData.lore())
                    .withPrice(arrowData.price())
                    .build());
        }

        // 남은 칸을 장식 아이템으로 채웁니다.
        ItemStack decoration = new ItemBuilder(Material.GRAY_STAINED_GLASS_PANE).withName(" ").build();
        for (int i = 0; i < packageShopInventory.getSize(); i++) {
            if (packageShopInventory.getItem(i) == null) {
                packageShopInventory.setItem(i, decoration);
            }
        }
        addBackButton(packageShopInventory);
    }

    /**
     * 'cPvP' 카테고리 상점의 아이템들을 설정합니다.
     */
    private void initializeCpvpShopItems() {
        int slot = 0;
        for (PurchaseItemData data : purchaseInfo.values()) {
            if (!isInCategory(data.configKey(), "cpvp")) continue;

            ItemBuilder builder = new ItemBuilder(data.material())
                    .withName(data.displayName())
                    .withPersistentData(SHOP_ITEM_ID_KEY, data.configKey()) // 고유 ID 저장
                    .withLore("§7클릭하여 아이템을 구매합니다.")
                    .withPrice(data.price())
                    .withAmount(data.amount());

            cpvpShopInventory.setItem(slot++, builder.build());
        }
        addBackButton(cpvpShopInventory);
    }

    /**
     * '킷' 카테고리 상점의 아이템들을 설정합니다.
     */
    private void initializeKitsShopItems() {
        // 다이아 킷을 12번 슬롯에 배치
        KitItemData diamondKitData = kitInfo.get("DIAMOND_KIT");
        if (diamondKitData != null) {
            kitsShopInventory.setItem(12, buildKitDisplayItem(diamondKitData));
        }

        // 네더라이트 킷을 14번 슬롯에 배치
        KitItemData netheriteKitData = kitInfo.get("NETHERITE_KIT");
        if (netheriteKitData != null) {
            kitsShopInventory.setItem(14, buildKitDisplayItem(netheriteKitData));
        }

        // 남은 칸을 장식 아이템으로 채웁니다.
        ItemStack decoration = new ItemBuilder(Material.GRAY_STAINED_GLASS_PANE).withName(" ").build();
        for (int i = 0; i < kitsShopInventory.getSize(); i++) {
            if (kitsShopInventory.getItem(i) == null) {
                kitsShopInventory.setItem(i, decoration);
            }
        }
        addBackButton(kitsShopInventory);
    }

    /**
     * 킷 아이템의 이름, 설명(구성품 포함), 가격 등을 설정하는 헬퍼 메소드입니다.
     * @param builder 대상 아이템의 ItemBuilder
     * @param data 킷 데이터
     */
    private ItemStack buildKitDisplayItem(KitItemData data) {
        ItemStack shulkerBox = new ItemStack(data.guiItem());
        BlockStateMeta bsm = (BlockStateMeta) shulkerBox.getItemMeta();
        if (bsm != null) {
            ShulkerBox shulker = (ShulkerBox) bsm.getBlockState();
            shulker.getInventory().setContents(data.items().toArray(new ItemStack[0]));
            bsm.setBlockState(shulker);
            shulkerBox.setItemMeta(bsm);
        }

        // 내용물이 담긴 셜커 상자 ItemStack을 직접 사용하여 ItemBuilder를 생성합니다.
        return new ItemBuilder(shulkerBox)
                .withName(data.displayName())
                .withLore("§7클릭하여 킷을 구매합니다.")
                .withPrice(data.price())
                .withPersistentData(SHOP_ITEM_ID_KEY, data.configKey())
                .build();
    }

    private void loadShopConfig() {
        File shopFile = new File(plugin.getDataFolder(), "shop.yml");
        if (!shopFile.exists()) {
            plugin.saveResource("shop.yml", false);
        }
        FileConfiguration shopConfig = YamlConfiguration.loadConfiguration(shopFile);

        ConfigurationSection salesSection = shopConfig.getConfigurationSection("sales");
        if (salesSection != null) {
            for (String key : salesSection.getKeys(false)) {
                try {
                    Material material = Material.valueOf(key.toUpperCase());
                    String displayName = salesSection.getString(key + ".display-name", key); // 한글 이름이 없으면 기본 이름 사용
                    int sellAmount = salesSection.getInt(key + ".sell-amount");
                    int rewardAmount = salesSection.getInt(key + ".reward-amount");
                    salesItemInfo.put(material, new ShopItemData(displayName, sellAmount, rewardAmount));
                } catch (IllegalArgumentException e) {
                    plugin.getLogger().warning("shop.yml 파일에 잘못된 아이템 이름이 있습니다: " + key);
                }
            }
        }

        // 판매량 데이터 로드
        ConfigurationSection salesVolumeSection = salesDataConfig.getConfigurationSection("previous-sales-volume");
        if (salesVolumeSection != null) {
            for (String key : salesVolumeSection.getKeys(false)) {
                previousSalesVolume.put(Material.valueOf(key), salesVolumeSection.getLong(key));
            }
        }

        // 모든 판매 아이템에 대해 초기 판매량 1000개를 보장하여 급격한 가격 변동을 방지합니다.
        for (Material material : salesItemInfo.keySet()) {
            // yml 파일에 데이터가 없는 새로운 아이템일 경우에만 1000으로 설정합니다.
            previousSalesVolume.putIfAbsent(material, 1000L);
        }

        // 모든 구매 카테고리 로드
        ConfigurationSection purchasesRoot = shopConfig.getConfigurationSection("purchases");
        if (purchasesRoot == null) return;

        for (String category : purchasesRoot.getKeys(false)) { // enchantments, utility, cpvp, kits
            ConfigurationSection categorySection = purchasesRoot.getConfigurationSection(category);
            if (categorySection == null) continue;

            if (category.equals("kits")) {
                for (String key : categorySection.getKeys(false)) { // DIAMOND_KIT, NETHERITE_KIT
                    loadKitItem(categorySection, key);
                }
            } else {
                for (String key : categorySection.getKeys(false)) { // SHARPNESS_5, ENDER_PEARL 등
                    loadPurchaseItem(categorySection, key, category);
                }
            }
        }
    }

    private void loadKitItem(ConfigurationSection section, String key) {
        try {
            String path = key + ".";
            String displayName = section.getString(path + "display-name", "§c이름 없는 킷");
            int price = section.getInt(path + "price");
            Material guiItem = Material.valueOf(section.getString(path + "gui-item", "CHEST").toUpperCase());

            List<ItemStack> items = new ArrayList<>();
            for (String itemString : section.getStringList(path + "items")) {
                // "DIAMOND_HELMET:1:{enchants:[PROTECTION:4, UNBREAKING:3]}" 형식 파싱
                String[] mainParts = itemString.split(":", 2);
                Material itemMat = Material.valueOf(mainParts[0].toUpperCase());

                String[] amountAndNbt = mainParts[1].split(":", 2);
                int amount = Integer.parseInt(amountAndNbt[0]);

                ItemBuilder itemBuilder = new ItemBuilder(itemMat).withAmount(amount);

                if (amountAndNbt.length > 1 && amountAndNbt[1].contains("enchants")) {
                    String enchantsString = amountAndNbt[1].substring(amountAndNbt[1].indexOf('[') + 1, amountAndNbt[1].indexOf(']'));
                    String[] enchantParts = enchantsString.split(",");
                    for (String enchant : enchantParts) {
                        String[] enchantDetails = enchant.trim().split(":");
                        Enchantment enchantment = Enchantment.getByKey(NamespacedKey.minecraft(enchantDetails[0].toLowerCase()));
                        int level = Integer.parseInt(enchantDetails[1]);
                        if (enchantment != null) {
                            itemBuilder.withEnchantment(enchantment, level);
                        }
                    }
                }
                items.add(itemBuilder.build());
            }
            kitInfo.put(key, new KitItemData(key, displayName, price, guiItem, items));

        } catch (Exception e) {
            plugin.getLogger().warning("shop.yml 파일의 purchases.kits 섹션에서 '" + key + "' 항목을 불러오는 중 오류가 발생했습니다.");
            e.printStackTrace();
        }
    }

    private void loadPurchaseItem(ConfigurationSection section, String key, String category) {
        try {
            String path = key + ".";
            String displayName = section.getString(path + "display-name", "§c이름 없음");
            int price = section.getInt(path + "price");
            int amount = section.getInt(path + "amount", 1);
            String lore = section.getString(path + "lore");
            Material material;
            // enchantments 카테고리의 아이템은 항상 ENCHANTED_BOOK으로 고정합니다.
            if (category.equals("enchantments")) {
                material = Material.ENCHANTED_BOOK;
            } else if (category.equals("packages")) {
                material = Material.valueOf(section.getString(path + "gui-item", "BARRIER").toUpperCase());
            } else {
                material = Material.valueOf(section.getString(path + "material", key).toUpperCase());
            }

            // 마법 부여 정보 로드
            Map<Enchantment, Integer> enchantments = new HashMap<>();
            for (String enchantString : section.getStringList(path + "enchantments")) {
                String[] parts = enchantString.split(":");
                Enchantment enchant = Enchantment.getByKey(NamespacedKey.minecraft(parts[0].toLowerCase()));
                int level = Integer.parseInt(parts[1]);
                if (enchant != null) {
                    enchantments.put(enchant, level);
                }
            }

            // 포션 정보 로드
            List<PotionEffect> potionEffects = new ArrayList<>();
            for (String effectString : section.getStringList(path + "potion-effects")) {
                String[] parts = effectString.split(":"); // 종류:지속시간(틱):증폭
                PotionEffectType type = PotionEffectType.getByName(parts[0]);
                int duration = Integer.parseInt(parts[1]);
                int amplifier = Integer.parseInt(parts[2]);
                if (type != null) {
                    potionEffects.add(new PotionEffect(type, duration, amplifier));
                }
            }
            Color potionColor = null;
            String colorString = section.getString(path + "potion-color");
            if (colorString != null) {
                potionColor = Color.fromRGB(Integer.parseInt(colorString, 16));
            }

            // 카테고리 정보를 포함한 키 생성 (예: utility.ENDER_PEARL)
            String fullKey = category + "." + key;
            purchaseInfo.put(fullKey, new PurchaseItemData(fullKey, displayName, price, amount, material, enchantments, potionEffects, potionColor, lore));

        } catch (Exception e) {
            plugin.getLogger().warning("shop.yml 파일의 purchases 섹션에서 '" + key + "' 항목을 불러오는 중 오류가 발생했습니다.");
            e.printStackTrace();
        }
    }

    // 각 상점 인벤토리를 가져올 수 있는 getter 메소드들
    public Inventory getMainShopInventory() {
        return mainShopInventory;
    }

    public Inventory getSalesShopInventory() {
        // 상점을 열 때마다 새로운 인벤토리를 생성하여 최신 가격을 반영합니다.
        Inventory freshSalesInventory = Bukkit.createInventory(null, 27, SALES_SHOP_TITLE);

        int slot = 9; // 9번 슬롯부터 배치 시작
        for (Map.Entry<Material, ShopItemData> entry : salesItemInfo.entrySet()) {
            if (slot > 17) break; // 17번 슬롯까지만 아이템 배치

            Material material = entry.getKey();
            ShopItemData data = entry.getValue();

            int requiredAmount = calculateRequiredAmount(material, data.sellAmount());

            freshSalesInventory.setItem(slot, new ItemBuilder(material)
                    .withPersistentData(SHOP_ITEM_ID_KEY, material.name()) // 판매 아이템은 Material 이름으로 ID 부여
                    .withName("§f" + data.displayName())
                    .withLore(
                            "§7클릭하여 아이템을 판매합니다.",
                            "§7 ",
                            "§f현재 교환 비율: §e" + requiredAmount + "개",
                            "§f보상: §b다이아몬드 " + data.rewardAmount() + "개"
                    ).build());
            slot++;
        }

        // 남은 칸을 장식 아이템으로 채웁니다.
        ItemStack decoration = new ItemBuilder(Material.GRAY_STAINED_GLASS_PANE).withName(" ").build();
        for (int i = 0; i < freshSalesInventory.getSize(); i++) {
            if (freshSalesInventory.getItem(i) == null) {
                freshSalesInventory.setItem(i, decoration);
            }
        }
        addBackButton(freshSalesInventory);
        return freshSalesInventory;
    }

    public Inventory getEnchantShopInventory() {
        return enchantShopInventory;
    }

    public Inventory getPackageShopInventory() {
        return packageShopInventory;
    }

    public Inventory getCpvpShopInventory() {
        return cpvpShopInventory;
    }

    public Inventory getKitsShopInventory() {
        return kitsShopInventory;
    }

    public ShopItemData getSalesItemInfo(Material material) {
        return salesItemInfo.get(material);
    }

    public PurchaseItemData getPurchaseItemInfo(ItemStack item) {
        if (item == null || !item.hasItemMeta()) return null;
        String id = item.getItemMeta().getPersistentDataContainer().get(SHOP_ITEM_ID_KEY, PersistentDataType.STRING);
        if (id == null) return null;
        return purchaseInfo.get(id);
    }

    public KitItemData getKitItemInfo(ItemStack item) {
        if (item == null || !item.hasItemMeta()) return null;
        String id = item.getItemMeta().getPersistentDataContainer().get(SHOP_ITEM_ID_KEY, PersistentDataType.STRING);
        if (id == null) return null;
        return kitInfo.get(id);
    }

    /**
     * 판매량을 기반으로 현재 필요한 아이템 개수를 계산합니다.
     * @param material 계산할 아이템
     * @param baseAmount `shop.yml`에 설정된 기본 요구량
     * @return 다이아 1개당 필요한 현재 아이템 개수
     */
    public int calculateRequiredAmount(Material material, int baseAmount) {
        // 1. 모든 작물의 총 판매량 계산
        long totalMarketVolume = 0;
        for (Material itemMaterial : salesItemInfo.keySet()) {
            totalMarketVolume += previousSalesVolume.getOrDefault(itemMaterial, 0L);
            totalMarketVolume += currentSalesVolume.getOrDefault(itemMaterial, 0L);
        }

        if (totalMarketVolume == 0) {
            return baseAmount; // 아직 아무것도 팔리지 않았다면 기본값 반환
        }

        // 2. 해당 작물의 총 판매량 계산
        long itemSalesVolume = previousSalesVolume.getOrDefault(material, 0L) + currentSalesVolume.getOrDefault(material, 0L);

        // 3. 해당 작물의 판매율(점유율) 계산
        double salesRate = (double) itemSalesVolume / totalMarketVolume;

        // 4. 판매율에 따라 요구량 조정
        // 판매율이 높을수록(인기 작물일수록) 요구량이 완만하게 증가합니다.
        int requiredAmount = (int) Math.round(baseAmount * (1.0 + salesRate));

        // 안전장치: 요구량은 최소 1, 최대 64개로 제한
        return Math.max(1, Math.min(64, requiredAmount));
    }

    /**
     * 아이템 판매 시 현재 판매량을 기록합니다.
     * @param material 판매된 아이템
     * @param amount 판매된 개수
     */
    public void recordSale(Material material, int amount) {
        currentSalesVolume.put(material, currentSalesVolume.getOrDefault(material, 0L) + amount);
    }

    /**
     * 플러그인 비활성화 시, 누적된 판매량을 파일에 저장합니다.
     */
    public void saveSalesData() {
        for (Map.Entry<Material, Long> entry : currentSalesVolume.entrySet()) {
            long total = previousSalesVolume.getOrDefault(entry.getKey(), 0L) + entry.getValue();
            salesDataConfig.set("previous-sales-volume." + entry.getKey().name(), total);
        }
        // currentSalesVolume에 없는 항목도 previous에서 가져와서 저장해야 함
        for (Map.Entry<Material, Long> entry : previousSalesVolume.entrySet()) {
            if (!currentSalesVolume.containsKey(entry.getKey())) {
                salesDataConfig.set("previous-sales-volume." + entry.getKey().name(), entry.getValue());
            }
        }
        try {
            salesDataConfig.save(salesDataFile);
        } catch (IOException e) {
            plugin.getLogger().severe("판매량 데이터를 저장할 수 없습니다.");
        }
    }

    /**
     * 인벤토리 우측 하단에 '뒤로 가기' 버튼을 추가합니다.
     */
    private void addBackButton(Inventory inventory) {
        ItemStack backButton = new ItemBuilder(Material.BARRIER)
                .withName("§c뒤로 가기")
                .withLore("§7클릭하여 이전 메뉴로 돌아갑니다.")
                .build();
        inventory.setItem(inventory.getSize() - 1, backButton);
    }

    private boolean isInCategory(String configKey, String category) {
        return configKey != null && configKey.startsWith(category + ".");
    }
}