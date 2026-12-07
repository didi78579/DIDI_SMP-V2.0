package cjs.DIDI_SMP.managers;

import cjs.DIDI_SMP.DIDI_SMP;
import cjs.DIDI_SMP.utils.CoinUtil;
import cjs.DIDI_SMP.utils.ItemBuilder;
import net.kyori.adventure.text.Component;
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
import org.bukkit.inventory.meta.ItemMeta;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class ShopManager {

    private final DIDI_SMP plugin;
    public static final Component MAIN_SHOP_TITLE = Component.text("§x§0§0§b§c§f§f마켓");
    public static final Component MARKET_SHOP_TITLE = Component.text("§x§0§0§b§c§f§f마켓 - 구매");
    public static final Component SALES_MAIN_TITLE = Component.text("§x§0§0§b§c§f§f마켓 - 판매");
    public static final Component SALES_CATEGORY_TITLE = Component.text("§x§0§0§b§c§f§f판매 - "); // 뒤에 카테고리 이름 추가
    public static final Component PACKAGE_SHOP_TITLE = Component.text("§x§0§0§b§c§f§f마켓 - 패키지");
    public static final Component KITS_SHOP_TITLE = Component.text("§x§0§0§b§c§f§f마켓 - 킷");

    /** 카테고리 종류: 판매(플레이어 → 서버) / 구매(서버 → 플레이어) */
    public static final String SELL = "sell", BUY = "buy";

    /**
     * 판매/구매 카테고리. key 는 shop.yml 에 저장되는 이름, name 은 화면에 보이는 이름입니다.
     * (판매 카테고리는 예전 shop.yml 과의 호환을 위해 key 와 name 이 처음엔 같습니다)
     */
    public record Category(String key, String name, Material icon) {}

    /** 구매 카테고리 상품 화면 (어떤 카테고리인지 들고 있습니다) */
    public static class PurchaseCategoryHolder implements org.bukkit.inventory.InventoryHolder {
        public final String categoryKey;
        private Inventory inventory;
        PurchaseCategoryHolder(String categoryKey) { this.categoryKey = categoryKey; }
        @Override
        public @org.jetbrains.annotations.NotNull Inventory getInventory() { return inventory; }
    }

    public static final NamespacedKey SHOP_ITEM_ID_KEY = new NamespacedKey("didi_smp", "shop_item_id");
    public static final NamespacedKey SHOP_CATEGORY_KEY = new NamespacedKey("didi_smp", "shop_category");

    private final Inventory mainShopInventory;
    private final Inventory salesShopInventory;
    private final Inventory packageShopInventory;
    private final Inventory kitsShopInventory;
    private final Inventory marketShopInventory;

    public record ShopItemData(String displayName, int sellAmount, int rewardAmount, String category) {}
    /**
     * 구매 상품 정보. item 이 있으면(관리자 GUI 로 등록한 상품) 그 아이템을 그대로 지급하고,
     * 없으면 material / enchantments / potion-effects 로 아이템을 만들어 지급합니다.
     */
    public record PurchaseItemData(String configKey, String displayName, int price, int amount, Material material, Map<Enchantment, Integer> enchantments, List<PotionEffect> potionEffects, Color potionColor, String lore, ItemStack item) {}

    private final Map<String, Category> sellCategories = new LinkedHashMap<>();
    private final Map<String, Category> buyCategories = new LinkedHashMap<>();
    /** 구매 화면에 넣을 수 있는 카테고리 최대 개수 (킷·패키지 2칸과 뒤로가기 1칸 제외) */
    public static final int MAX_BUY_CATEGORIES = 24;
    /** 판매 화면에 넣을 수 있는 카테고리 최대 개수 (뒤로가기 1칸 제외) */
    public static final int MAX_SELL_CATEGORIES = 26;
    /** 카테고리별 GUI 에 들어갈 수 있는 최대 상품 수 (마지막 칸은 뒤로가기 버튼) */
    public static final int MAX_PURCHASE_ITEMS_PER_CATEGORY = 53;
    /**
     * 패키지 추가 정보. 플레이어는 choices 중에서 골라 최대 maxItems 개까지 담고, shulker 색 상자로 받습니다.
     * choices 가 비어 있으면 (예전 shop.yml 의 기본 패키지) PackageManager 의 기본 목록을 사용합니다.
     */
    public record PackageData(String configKey, List<ItemStack> choices, Material shulker, int maxItems) {}
    public static final int MAX_PACKAGE_CHOICES = 45;
    private final Map<String, PackageData> packageInfo = new LinkedHashMap<>();

    /** 킷 하나에 담을 수 있는 최대 칸 수 (셜커 상자 크기) */
    public static final int MAX_KIT_SLOTS = 27;
    public record KitItemData(String configKey, String displayName, int price, Material guiItem, List<ItemStack> items) {}

    // 판매 아이템을 카테고리별로 관리
    private final Map<String, List<Material>> salesCategories = new LinkedHashMap<>();
    private File shopFile;
    private FileConfiguration shopConfig;
    private final Map<Material, ShopItemData> salesItemInfo = new HashMap<>();
    private final Map<String, PurchaseItemData> purchaseInfo = new LinkedHashMap<>();
    private final Map<String, KitItemData> kitInfo = new LinkedHashMap<>();
    private final Map<Material, Long> previousSalesVolume = new HashMap<>();
    private final Map<Material, Long> currentSalesVolume = new HashMap<>();
    private final File salesDataFile;
    private final FileConfiguration salesDataConfig;


    public ShopManager(DIDI_SMP plugin) {
        this.plugin = plugin;

        mainShopInventory = Bukkit.createInventory(null, 27, MAIN_SHOP_TITLE);
        salesShopInventory = Bukkit.createInventory(null, 27, SALES_MAIN_TITLE);
        packageShopInventory = Bukkit.createInventory(null, 27, PACKAGE_SHOP_TITLE);
        kitsShopInventory = Bukkit.createInventory(null, 27, KITS_SHOP_TITLE);
        marketShopInventory = Bukkit.createInventory(null, 27, MARKET_SHOP_TITLE);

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

        rebuildInventories();
    }

    /** 마켓 메인 화면 슬롯 (ShopListener 와 맞춰야 합니다) */
    public static final int MAIN_SLOT_SALES = 11, MAIN_SLOT_BUY = 13, MAIN_SLOT_AUCTION = 15;
    /** 마켓 - 구매 화면 아이콘에 붙는 이동 대상 (SHOP_CATEGORY_KEY 값) */
    public static final String TARGET_KITS = "kits", TARGET_PACKAGES = "packages", TARGET_BUY_PREFIX = "buy:";

    private void initializeMainShopItems() {
        ItemStack filler = new ItemBuilder(Material.GRAY_STAINED_GLASS_PANE).withName(" ").build();
        for (int i = 0; i < mainShopInventory.getSize(); i++) mainShopInventory.setItem(i, filler);

        mainShopInventory.setItem(MAIN_SLOT_SALES, new ItemBuilder(CoinUtil.createIcon())
                .withName("§a§l판매")
                .withLore("§7아이템을 서버에 팔아 " + CoinUtil.name() + "을(를) 얻습니다.", " ", "§e클릭하여 이동")
                .build());
        mainShopInventory.setItem(MAIN_SLOT_BUY, new ItemBuilder(Material.DIAMOND)
                .withName("§b§l구매")
                .withLore("§7상점 상품과 킷 · 패키지를 구매합니다.", " ", "§e클릭하여 이동")
                .build());
        mainShopInventory.setItem(MAIN_SLOT_AUCTION, new ItemBuilder(Material.GOLD_BLOCK)
                .withName("§6§l경매장")
                .withLore("§7다른 플레이어와 아이템을 사고팝니다.", " ", "§e클릭하여 이동")
                .build());
    }

    /** 카테고리가 적으면 가운데 줄에 모아서, 많으면 앞에서부터 배치할 칸 번호 */
    private static int[] layoutSlots(int count, int inventorySize) {
        int[] slots = new int[count];
        if (count <= 7) {
            int start = 10 + (7 - count) / 2;
            for (int i = 0; i < count; i++) slots[i] = start + i;
        } else {
            for (int i = 0; i < count; i++) slots[i] = Math.min(i, inventorySize - 2);
        }
        return slots;
    }

    private void initializeMarketShopItems() {
        marketShopInventory.clear();
        List<ItemStack> icons = new ArrayList<>();
        for (Category category : buyCategories.values()) {
            icons.add(new ItemBuilder(category.icon()).withName("§b" + category.name())
                    .withLore("§7상품 " + getPurchaseItems(category.key()).size() + "개", "§e클릭하여 이동")
                    .withPersistentData(SHOP_CATEGORY_KEY, TARGET_BUY_PREFIX + category.key())
                    .withFlags(ItemFlag.HIDE_ADDITIONAL_TOOLTIP).build());
        }
        icons.add(new ItemBuilder(Material.SHULKER_BOX).withName("§6킷").withLore("§7특별한 아이템 묶음을 구매합니다.")
                .withPersistentData(SHOP_CATEGORY_KEY, TARGET_KITS).build());
        icons.add(new ItemBuilder(Material.BUNDLE).withName("§a패키지").withLore("§7원하는 아이템을 골라 담는 패키지를 구매합니다.")
                .withPersistentData(SHOP_CATEGORY_KEY, TARGET_PACKAGES).withFlags(ItemFlag.HIDE_ADDITIONAL_TOOLTIP).build());

        int[] slots = layoutSlots(icons.size(), marketShopInventory.getSize());
        for (int i = 0; i < icons.size(); i++) marketShopInventory.setItem(slots[i], icons.get(i));
        addBackButton(marketShopInventory);
    }

    private void initializeSalesShopItems() {
        salesShopInventory.clear();
        // 판매 물품이 있는 카테고리만 플레이어에게 보여줍니다.
        List<Category> visible = new ArrayList<>();
        for (Category category : sellCategories.values()) {
            List<Material> items = salesCategories.get(category.key());
            if (items != null && !items.isEmpty()) visible.add(category);
        }
        int[] slots = visible.size() <= 3 ? new int[]{11, 13, 15} : layoutSlots(visible.size(), salesShopInventory.getSize());
        for (int i = 0; i < visible.size() && i < slots.length; i++) {
            Category category = visible.get(i);
            salesShopInventory.setItem(slots[i], new ItemBuilder(category.icon())
                    .withName("§a" + category.name())
                    .withLore("§7판매 가능 물품 " + salesCategories.get(category.key()).size() + "종", "§e클릭하여 이동")
                    .withPersistentData(SHOP_CATEGORY_KEY, category.key())
                    .withFlags(ItemFlag.HIDE_ADDITIONAL_TOOLTIP)
                    .build());
        }
        addBackButton(salesShopInventory);
    }

    /**
     * 구매 카테고리의 상품 화면을 만듭니다. (열 때마다 최신 상품으로 만듭니다)
     */
    public Inventory getPurchaseCategoryInventory(String categoryKey) {
        Category category = buyCategories.get(categoryKey);
        if (category == null) return null;
        PurchaseCategoryHolder holder = new PurchaseCategoryHolder(categoryKey);
        Inventory inv = Bukkit.createInventory(holder, 54, Component.text("§x§0§0§b§c§f§f마켓 - " + category.name()));
        holder.inventory = inv;
        int slot = 0;
        for (PurchaseItemData data : getPurchaseItems(categoryKey)) {
            if (slot >= inv.getSize() - 1) break;
            inv.setItem(slot++, createPurchaseDisplayItem(data));
        }
        addBackButton(inv);
        return inv;
    }

    private void initializePackageShopItems() {
        // 패키지가 3개 이하면 기존처럼 12, 14, 16 에, 그보다 많으면 앞에서부터 채웁니다.
        List<PurchaseItemData> packages = getPurchaseItems("packages");
        for (int i = 0; i < packages.size(); i++) {
            int slot = packages.size() <= 3 ? 12 + i * 2 : i;
            if (slot >= packageShopInventory.getSize() - 1) break;
            PurchaseItemData data = packages.get(i);
            packageShopInventory.setItem(slot, new ItemBuilder(data.material()).withName(data.displayName())
                    .withPersistentData(SHOP_ITEM_ID_KEY, data.configKey()).withLore(data.lore()).withPrice(data.price())
                    .withFlags(ItemFlag.HIDE_ADDITIONAL_TOOLTIP).build());
        }
        addBackButton(packageShopInventory);
    }

    private void initializeKitsShopItems() {
        // 킷이 3개 이하면 기존처럼 12, 14, 16 에, 그보다 많으면 앞에서부터 채웁니다.
        List<KitItemData> kits = new ArrayList<>(kitInfo.values());
        for (int i = 0; i < kits.size(); i++) {
            int slot = kits.size() <= 3 ? 12 + i * 2 : i;
            if (slot >= kitsShopInventory.getSize() - 1) break;
            kitsShopInventory.setItem(slot, buildKitDisplayItem(kits.get(i)));
        }
        addBackButton(kitsShopInventory);
    }

    private ItemStack createPurchaseDisplayItem(PurchaseItemData data) {
        if (data.item() != null) {
            // GUI 로 등록한 상품: 실제 아이템 모양(인챈트, 물약 등)을 그대로 보여주고 아래에 가격을 덧붙입니다.
            ItemStack display = data.item().clone();
            display.setAmount(1);
            ItemMeta meta = display.getItemMeta();
            if (meta != null) {
                meta.displayName(Component.text(data.displayName()).decoration(TextDecoration.ITALIC, false));
                List<Component> lore = meta.hasLore() && meta.lore() != null ? new ArrayList<>(meta.lore()) : new ArrayList<>();
                lore.add(Component.text("§7클릭하여 아이템을 구매합니다.").decoration(TextDecoration.ITALIC, false));
                if (data.amount() > 1) {
                    lore.add(Component.text("§f구매 단위: §e" + data.amount() + "개").decoration(TextDecoration.ITALIC, false));
                }
                lore.add(Component.empty());
                lore.add(Component.text("§f가격: §e" + CoinUtil.format(data.price())).decoration(TextDecoration.ITALIC, false));
                meta.lore(lore);
                meta.getPersistentDataContainer().set(SHOP_ITEM_ID_KEY, PersistentDataType.STRING, data.configKey());
                display.setItemMeta(meta);
            }
            return display;
        }
        if (data.material() == Material.ENCHANTED_BOOK && data.enchantments() != null && !data.enchantments().isEmpty()) {
            // 예전 형식의 마법부여 책
            ItemBuilder book = new ItemBuilder(data.material())
                    .withName("§b마법이 부여된 책")
                    .withPersistentData(SHOP_ITEM_ID_KEY, data.configKey())
                    .withLore("§7클릭하여 마법 부여 책을 구매합니다.")
                    .withPrice(data.price());
            for (Map.Entry<Enchantment, Integer> enchantEntry : data.enchantments().entrySet()) {
                book.withEnchantment(enchantEntry.getKey(), enchantEntry.getValue());
            }
            return book.build();
        }
        ItemBuilder builder = new ItemBuilder(data.material())
                .withName(data.displayName())
                .withPersistentData(SHOP_ITEM_ID_KEY, data.configKey())
                .withPrice(data.price())
                .withAmount(1); // 항상 1개로 표시

        List<String> lore = new ArrayList<>();
        lore.add("§7클릭하여 아이템을 구매합니다.");
        if (data.amount() > 1) {
            lore.add("§7"); // 구분선
            lore.add("§f구매 단위: §e" + data.amount() + "개");
        }
        builder.withLore(lore);

        return builder.build();
    }

    /**
     * 플레이어에게 지급할 킷(내용물이 담긴 셜커 상자)을 만듭니다.
     */
    public ItemStack createKitItem(KitItemData data) {
        ItemStack shulkerBox = new ItemStack(data.guiItem());
        if (shulkerBox.getItemMeta() instanceof BlockStateMeta bsm && bsm.getBlockState() instanceof ShulkerBox shulker) {
            List<ItemStack> itemsToPut = data.items();
            if (itemsToPut.size() > shulker.getInventory().getSize()) {
                itemsToPut = itemsToPut.subList(0, shulker.getInventory().getSize());
            }
            ItemStack[] contents = new ItemStack[itemsToPut.size()];
            for (int i = 0; i < contents.length; i++) {
                contents[i] = itemsToPut.get(i) == null ? null : itemsToPut.get(i).clone();
            }
            shulker.getInventory().setContents(contents);
            bsm.setBlockState(shulker);
            bsm.displayName(Component.text(data.displayName()).decoration(TextDecoration.ITALIC, false));
            shulkerBox.setItemMeta(bsm);
        }
        return shulkerBox;
    }

    /**
     * 구매한 상품으로 지급할 아이템을 만듭니다.
     */
    public ItemStack createPurchaseResult(PurchaseItemData itemInfo) {
        if (itemInfo.item() != null) {
            ItemStack result = itemInfo.item().clone();
            result.setAmount(Math.max(1, itemInfo.amount()));
            return result;
        }
        ItemBuilder builder = new ItemBuilder(itemInfo.material());
        if (itemInfo.material() == Material.ENCHANTED_BOOK) {
            builder.withName("§b마법이 부여된 책");
        } else {
            builder.withName(itemInfo.displayName());
        }
        builder.withAmount(itemInfo.amount());
        if (itemInfo.enchantments() != null) {
            for (Map.Entry<Enchantment, Integer> enchant : itemInfo.enchantments().entrySet()) {
                builder.withEnchantment(enchant.getKey(), enchant.getValue());
            }
        }
        if (itemInfo.potionEffects() != null && !itemInfo.potionEffects().isEmpty()) {
            itemInfo.potionEffects().forEach(builder::withPotionEffect);
            builder.withColor(itemInfo.potionColor());
        }
        return builder.build();
    }

    private ItemStack buildKitDisplayItem(KitItemData data) {
        return new ItemBuilder(createKitItem(data))
                .withName(data.displayName())
                .withLore("§7클릭하여 킷을 구매합니다.")
                .withPrice(data.price())
                .withPersistentData(SHOP_ITEM_ID_KEY, data.configKey())
                .build();
    }

    private void loadShopConfig() {
        shopFile = new File(plugin.getDataFolder(), "shop.yml");
        if (!shopFile.exists()) {
            plugin.saveResource("shop.yml", false);
        }
        shopConfig = YamlConfiguration.loadConfiguration(shopFile);

        loadCategories();

        ConfigurationSection salesSection = shopConfig.getConfigurationSection("sales");
        if (salesSection != null) {
            for (String key : salesSection.getKeys(false)) {
                try {
                    Material material = Material.valueOf(key.toUpperCase());
                    String displayName = salesSection.getString(key + ".display-name", key);
                    int sellAmount = salesSection.getInt(key + ".sell-amount");
                    int rewardAmount = salesSection.getInt(key + ".reward-amount");
                    String category = salesSection.getString(key + ".category", "기타");
                    salesItemInfo.put(material, new ShopItemData(displayName, sellAmount, rewardAmount, category));
                    salesCategories.computeIfAbsent(category, k -> new ArrayList<>()).add(material);
                    sellCategories.putIfAbsent(category, new Category(category, category, material));
                } catch (IllegalArgumentException e) {
                    plugin.getLogger().warning("shop.yml 파일에 잘못된 아이템 이름이 있습니다: " + key);
                }
            }
        }

        ConfigurationSection salesVolumeSection = salesDataConfig.getConfigurationSection("previous-sales-volume");
        if (salesVolumeSection != null) {
            for (String key : salesVolumeSection.getKeys(false)) {
                previousSalesVolume.put(Material.valueOf(key), salesVolumeSection.getLong(key));
            }
        }

        for (Material material : salesItemInfo.keySet()) {
            previousSalesVolume.putIfAbsent(material, 1000L);
        }

        ConfigurationSection purchasesRoot = shopConfig.getConfigurationSection("purchases");
        if (purchasesRoot == null) return;

        for (String category : purchasesRoot.getKeys(false)) {
            ConfigurationSection categorySection = purchasesRoot.getConfigurationSection(category);
            if (categorySection == null) continue;

            if (category.equals("kits")) {
                for (String key : categorySection.getKeys(false)) {
                    loadKitItem(categorySection, key);
                }
            } else {
                if (!category.equals("packages")) {
                    buyCategories.putIfAbsent(category, new Category(category, category, Material.CHEST));
                }
                for (String key : categorySection.getKeys(false)) {
                    loadPurchaseItem(categorySection, key, category);
                    if (category.equals("packages")) loadPackageData(categorySection, key);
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
            // 관리자 GUI 로 저장한 킷: 아이템 그대로 저장된 contents 목록을 사용
            List<?> storedContents = section.getList(path + "contents");
            if (storedContents != null) {
                for (Object obj : storedContents) {
                    if (obj instanceof ItemStack stack && !stack.getType().isAir()) items.add(stack);
                }
                kitInfo.put(key, new KitItemData(key, displayName, price, guiItem, items));
                return;
            }
            for (String itemString : section.getStringList(path + "items")) {
                String[] mainParts = itemString.split(":", 2);
                Material itemMat = Material.valueOf(mainParts[0].toUpperCase());

                String[] amountAndNbt = mainParts[1].split(":", 2);
                int amount = Integer.parseInt(amountAndNbt[0]);

                int maxStackSize = itemMat.getMaxStackSize();
                int fullStacks = amount / maxStackSize;
                int remainingAmount = amount % maxStackSize;

                for (int i = 0; i < fullStacks; i++) {
                    ItemBuilder itemBuilder = new ItemBuilder(itemMat).withAmount(maxStackSize);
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

                if (remainingAmount > 0) {
                    ItemBuilder itemBuilder = new ItemBuilder(itemMat).withAmount(remainingAmount);
                    items.add(itemBuilder.build());
                }
            }
            kitInfo.put(key, new KitItemData(key, displayName, price, guiItem, items));

        } catch (Exception e) {
            plugin.getLogger().warning("shop.yml 파일의 purchases.kits 섹션에서 '" + key + "' 항목을 불러오는 중 오류가 발생했습니다.");
            e.printStackTrace();
        }
    }

    /**
     * shop.yml 의 categories 섹션을 읽습니다. 없으면 기본 카테고리를 사용합니다.
     */
    private void loadCategories() {
        ConfigurationSection sell = shopConfig.getConfigurationSection("categories." + SELL);
        if (sell != null) {
            for (String key : sell.getKeys(false)) {
                sellCategories.put(key, new Category(key, sell.getString(key + ".name", key), parseIcon(sell.getString(key + ".icon"), Material.CHEST)));
            }
        } else {
            sellCategories.put("농작물", new Category("농작물", "농작물", Material.WHEAT));
            sellCategories.put("광물", new Category("광물", "광물", Material.DIAMOND));
            sellCategories.put("어획물", new Category("어획물", "어획물", Material.SALMON));
        }

        ConfigurationSection buy = shopConfig.getConfigurationSection("categories." + BUY);
        if (buy != null) {
            for (String key : buy.getKeys(false)) {
                buyCategories.put(key, new Category(key, buy.getString(key + ".name", key), parseIcon(buy.getString(key + ".icon"), Material.CHEST)));
            }
        } else {
            buyCategories.put("cpvp", new Category("cpvp", "cPvP", Material.END_CRYSTAL));
            buyCategories.put("minerals", new Category("minerals", "광물", Material.DIAMOND_ORE));
            buyCategories.put("enchantments", new Category("enchantments", "마법부여", Material.ENCHANTING_TABLE));
            buyCategories.put("utility", new Category("utility", "유틸리티", Material.ELYTRA));
        }
    }

    private static Material parseIcon(String name, Material fallback) {
        if (name == null) return fallback;
        Material m = Material.matchMaterial(name);
        return m != null && m.isItem() && !m.isAir() ? m : fallback;
    }

    private void loadPackageData(ConfigurationSection section, String key) {
        String path = key + ".";
        List<ItemStack> choices = new ArrayList<>();
        List<?> stored = section.getList(path + "choices");
        if (stored != null) {
            for (Object obj : stored) {
                if (obj instanceof ItemStack stack && !stack.getType().isAir()) choices.add(stack);
            }
        }
        Material shulker = Material.matchMaterial(section.getString(path + "shulker", "SHULKER_BOX"));
        if (shulker == null) shulker = Material.SHULKER_BOX;
        int maxItems = section.getInt(path + "max-items", 256);
        String fullKey = "packages." + key;
        packageInfo.put(fullKey, new PackageData(fullKey, choices, shulker, maxItems));
    }

    private void loadPurchaseItem(ConfigurationSection section, String key, String category) {
        try {
            String path = key + ".";
            String displayName = section.getString(path + "display-name", "§c이름 없음");
            int price = section.getInt(path + "price");
            int amount = section.getInt(path + "amount", 1);
            String lore = section.getString(path + "lore", "");
            ItemStack storedItem = section.getItemStack(path + "item");
            Material material = storedItem != null ? storedItem.getType() : Material.valueOf(section.getString(path + "material", key).toUpperCase());

            Map<Enchantment, Integer> enchantments = new HashMap<>();
            for (String enchantString : section.getStringList(path + "enchantments")) {
                String[] parts = enchantString.split(":");
                Enchantment enchant = Enchantment.getByKey(NamespacedKey.minecraft(parts[0].toLowerCase()));
                int level = Integer.parseInt(parts[1]);
                if (enchant != null) {
                    enchantments.put(enchant, level);
                }
            }

            List<PotionEffect> potionEffects = new ArrayList<>();
            for (String effectString : section.getStringList(path + "potion-effects")) {
                String[] parts = effectString.split(":");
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

            String fullKey = category + "." + key;
            purchaseInfo.put(fullKey, new PurchaseItemData(fullKey, displayName, price, amount, material, enchantments, potionEffects, potionColor, lore, storedItem));

        } catch (Exception e) {
            plugin.getLogger().warning("shop.yml 파일의 purchases 섹션에서 '" + key + "' 항목을 불러오는 중 오류가 발생했습니다.");
            e.printStackTrace();
        }
    }

    public Inventory getMainShopInventory() {
        return mainShopInventory;
    }

    public Inventory getSalesShopInventory() {
        return salesShopInventory;
    }

    public Inventory getSalesCategoryInventory(String category) {
        List<Material> items = salesCategories.get(category);
        if (items == null) return null;

        Category def = sellCategories.get(category);
        Inventory inv = Bukkit.createInventory(null, 54, SALES_CATEGORY_TITLE.append(Component.text(def != null ? def.name() : category)));
        int slot = 0;
        for (Material material : items) {
            ShopItemData data = salesItemInfo.get(material);
            if (data == null) continue;
            int requiredAmount = calculateRequiredAmount(material, data.sellAmount());

            inv.setItem(slot, new ItemBuilder(material)
                    .withPersistentData(SHOP_ITEM_ID_KEY, material.name())
                    .withName("§f" + data.displayName())
                    .withLore("§7클릭하여 아이템을 판매합니다.", "§7 ", "§f교환: §e" + data.displayName() + " " + requiredAmount + "개", "§f보상: §b" + CoinUtil.name() + " " + data.rewardAmount() + "개").build());
            slot++;
        }
        addBackButton(inv);
        return inv;
    }

    public Inventory getPackageShopInventory() {
        return packageShopInventory;
    }

    public Inventory getKitsShopInventory() {
        return kitsShopInventory;
    }

    public Inventory getMarketShopInventory() {
        return marketShopInventory;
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

    public int calculateRequiredAmount(Material material, int baseAmount) {
        long totalMarketVolume = 0;
        for (Material itemMaterial : salesItemInfo.keySet()) {
            totalMarketVolume += previousSalesVolume.getOrDefault(itemMaterial, 0L);
            totalMarketVolume += currentSalesVolume.getOrDefault(itemMaterial, 0L);
        }

        if (totalMarketVolume == 0) {
            return baseAmount;
        }

        long itemSalesVolume = previousSalesVolume.getOrDefault(material, 0L) + currentSalesVolume.getOrDefault(material, 0L);
        double salesRate = (double) itemSalesVolume / totalMarketVolume;
        int requiredAmount = (int) Math.round(baseAmount * (1.0 + salesRate));
        return Math.max(1, Math.min(64, requiredAmount));
    }

    public void recordSale(Material material, int amount) {
        currentSalesVolume.put(material, currentSalesVolume.getOrDefault(material, 0L) + amount);
    }

    public void saveSalesData() {
        for (Map.Entry<Material, Long> entry : currentSalesVolume.entrySet()) {
            long total = previousSalesVolume.getOrDefault(entry.getKey(), 0L) + entry.getValue();
            salesDataConfig.set("previous-sales-volume." + entry.getKey().name(), total);
        }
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
     * 화폐 설정 변경 등으로 표시 문구가 바뀌었을 때 모든 상점 GUI 를 다시 만듭니다.
     */
    public void rebuildInventories() {
        for (Inventory inv : List.of(mainShopInventory, marketShopInventory, packageShopInventory, kitsShopInventory)) {
            inv.clear();
        }
        initializeMainShopItems();
        initializeMarketShopItems();
        initializePackageShopItems();
        initializeKitsShopItems();
        initializeSalesShopItems();
    }

    // ===================== 판매 물품 관리 (관리자 GUI 용) =====================

    /** 등록된 모든 판매 물품 (카테고리 순서대로) */
    public Map<Material, ShopItemData> getAllSalesItems() {
        Map<Material, ShopItemData> result = new LinkedHashMap<>();
        for (List<Material> list : salesCategories.values()) {
            for (Material material : list) {
                ShopItemData data = salesItemInfo.get(material);
                if (data != null) result.put(material, data);
            }
        }
        return result;
    }

    /** 판매 카테고리에 속한 판매 물품 */
    public List<Material> getSalesItemsIn(String categoryKey) {
        List<Material> list = salesCategories.get(categoryKey);
        return list == null ? new ArrayList<>() : new ArrayList<>(list);
    }

    // ===================== 카테고리 관리 (관리자 GUI 용) =====================

    private Map<String, Category> categoryMap(String type) {
        return SELL.equals(type) ? sellCategories : buyCategories;
    }

    /** 카테고리 목록 (type: SELL 또는 BUY) */
    public List<Category> getCategories(String type) {
        return new ArrayList<>(categoryMap(type).values());
    }

    public Category getCategory(String type, String key) {
        return categoryMap(type).get(key);
    }

    /** 카테고리에 들어 있는 물품 수 */
    public int getCategoryItemCount(String type, String key) {
        return SELL.equals(type) ? getSalesItemsIn(key).size() : getPurchaseItems(key).size();
    }

    /**
     * 새 카테고리를 만듭니다.
     * @return 만들어진 카테고리 (이름이 잘못됐거나 개수 제한을 넘으면 null)
     */
    public Category createCategory(String type, String name, Material icon) {
        Map<String, Category> map = categoryMap(type);
        int max = SELL.equals(type) ? MAX_SELL_CATEGORIES : MAX_BUY_CATEGORIES;
        if (map.size() >= max) return null;

        String key;
        if (SELL.equals(type)) {
            // 판매 카테고리는 이름을 그대로 키로 사용 (예전 shop.yml 호환)
            String base = name.replaceAll("§.", "").replace(".", "").trim();
            if (base.isEmpty()) return null;
            key = base;
            int n = 2;
            while (map.containsKey(key)) key = base + "_" + n++;
        } else {
            int n = 1;
            while (map.containsKey("custom_" + n) || purchaseCategoryKeyInUse("custom_" + n)) n++;
            key = "custom_" + n;
        }
        Category category = new Category(key, name, icon);
        map.put(key, category);
        saveCategories();
        rebuildInventories();
        return category;
    }

    private boolean purchaseCategoryKeyInUse(String key) {
        return key.equals("kits") || key.equals("packages") || shopConfig.isConfigurationSection("purchases." + key);
    }

    public void renameCategory(String type, String key, String newName) {
        Category old = categoryMap(type).get(key);
        if (old == null) return;
        categoryMap(type).put(key, new Category(key, newName, old.icon()));
        saveCategories();
        rebuildInventories();
    }

    public void setCategoryIcon(String type, String key, Material icon) {
        Category old = categoryMap(type).get(key);
        if (old == null) return;
        categoryMap(type).put(key, new Category(key, old.name(), icon));
        saveCategories();
        rebuildInventories();
    }

    /** 카테고리를 한 칸 앞(-1) 또는 뒤(+1)로 옮깁니다. */
    public void moveCategory(String type, String key, int direction) {
        Map<String, Category> map = categoryMap(type);
        List<Category> list = new ArrayList<>(map.values());
        int index = -1;
        for (int i = 0; i < list.size(); i++) if (list.get(i).key().equals(key)) index = i;
        int target = index + direction;
        if (index < 0 || target < 0 || target >= list.size()) return;
        Category moved = list.remove(index);
        list.add(target, moved);
        map.clear();
        for (Category c : list) map.put(c.key(), c);
        saveCategories();
        rebuildInventories();
    }

    /**
     * 카테고리를 삭제합니다. 물품이 남아 있으면 삭제하지 않습니다.
     */
    public boolean deleteCategory(String type, String key) {
        if (getCategoryItemCount(type, key) > 0) return false;
        if (categoryMap(type).remove(key) == null) return false;
        saveCategories();
        rebuildInventories();
        return true;
    }

    private void saveCategories() {
        for (String type : List.of(SELL, BUY)) {
            shopConfig.set("categories." + type, null);
            for (Category c : categoryMap(type).values()) {
                String path = "categories." + type + "." + c.key();
                shopConfig.set(path + ".name", c.name());
                shopConfig.set(path + ".icon", c.icon().name());
            }
        }
        saveShopConfig();
    }

    /**
     * 판매 물품을 등록하거나 수정하고 shop.yml 에 저장합니다.
     */
    public void registerSaleItem(Material material, ShopItemData data) {
        // 기존 카테고리에서 제거 후 새 카테고리에 추가
        ShopItemData old = salesItemInfo.get(material);
        if (old != null) {
            List<Material> oldList = salesCategories.get(old.category());
            if (oldList != null) {
                oldList.remove(material);
                if (oldList.isEmpty()) salesCategories.remove(old.category());
            }
        }
        salesItemInfo.put(material, data);
        salesCategories.computeIfAbsent(data.category(), k -> new ArrayList<>()).add(material);
        previousSalesVolume.putIfAbsent(material, 1000L);
        if (!sellCategories.containsKey(data.category())) {
            sellCategories.put(data.category(), new Category(data.category(), data.category(), material));
            saveCategories();
        }

        String path = "sales." + material.name();
        shopConfig.set(path + ".category", data.category());
        shopConfig.set(path + ".display-name", data.displayName());
        shopConfig.set(path + ".sell-amount", data.sellAmount());
        shopConfig.set(path + ".reward-amount", data.rewardAmount());
        saveShopConfig();
        initializeSalesShopItems();
    }

    /**
     * 판매 물품을 삭제하고 shop.yml 에 저장합니다.
     */
    public boolean removeSaleItem(Material material) {
        ShopItemData old = salesItemInfo.remove(material);
        if (old == null) return false;
        List<Material> list = salesCategories.get(old.category());
        if (list != null) {
            list.remove(material);
            if (list.isEmpty()) salesCategories.remove(old.category());
        }
        shopConfig.set("sales." + material.name(), null);
        saveShopConfig();
        initializeSalesShopItems();
        return true;
    }

    // ===================== 구매 상품 관리 (관리자 GUI 용) =====================

    /** 카테고리(shop.yml 키)에 속한 구매 상품 목록 */
    public List<PurchaseItemData> getPurchaseItems(String category) {
        List<PurchaseItemData> list = new ArrayList<>();
        for (PurchaseItemData data : purchaseInfo.values()) {
            if (isInCategory(data.configKey(), category)) list.add(data);
        }
        return list;
    }

    public PurchaseItemData getPurchaseItem(String fullKey) {
        return purchaseInfo.get(fullKey);
    }

    /**
     * 구매 상품을 저장합니다. (새 상품이면 oldFullKey 를 null 로)
     * @return 저장된 상품의 전체 키 (카테고리.키)
     */
    public String savePurchaseItem(String oldFullKey, String category, String displayName, int price, int amount, ItemStack item) {
        String key;
        if (oldFullKey != null && purchaseInfo.containsKey(oldFullKey)) {
            key = oldFullKey.substring(oldFullKey.indexOf('.') + 1);
            if (!oldFullKey.startsWith(category + ".")) {
                // 카테고리가 바뀐 경우: 기존 위치에서 삭제
                purchaseInfo.remove(oldFullKey);
                shopConfig.set("purchases." + oldFullKey, null);
                key = uniquePurchaseKey(category, key);
            }
        } else {
            key = uniquePurchaseKey(category, item.getType().name());
        }

        ItemStack stored = item.clone();
        stored.setAmount(1);
        String fullKey = category + "." + key;
        String path = "purchases." + fullKey;
        shopConfig.set(path, null); // 예전 형식(material/enchantments 등) 정리
        shopConfig.set(path + ".display-name", displayName);
        shopConfig.set(path + ".price", price);
        shopConfig.set(path + ".amount", amount);
        shopConfig.set(path + ".item", stored);
        saveShopConfig();

        PurchaseItemData data = new PurchaseItemData(fullKey, displayName, price, amount, stored.getType(),
                new HashMap<>(), new ArrayList<>(), null, "", stored);
        purchaseInfo.put(fullKey, data);
        rebuildInventories();
        return fullKey;
    }

    private String uniquePurchaseKey(String category, String base) {
        String key = base;
        int n = 2;
        while (purchaseInfo.containsKey(category + "." + key)) {
            key = base + "_" + n++;
        }
        return key;
    }

    public boolean removePurchaseItem(String fullKey) {
        if (purchaseInfo.remove(fullKey) == null) return false;
        shopConfig.set("purchases." + fullKey, null);
        saveShopConfig();
        rebuildInventories();
        return true;
    }

    // ===================== 패키지 관리 (관리자 GUI 용) =====================

    public PackageData getPackageData(String fullKey) {
        return packageInfo.get(fullKey);
    }

    /**
     * 패키지를 저장합니다. (새 패키지면 oldFullKey 를 null 로)
     * @return 저장된 패키지의 전체 키 (packages.키)
     */
    public String savePackage(String oldFullKey, String displayName, String lore, int price, Material icon,
                              Material shulker, int maxItems, List<ItemStack> choices) {
        String key = (oldFullKey != null && purchaseInfo.containsKey(oldFullKey))
                ? oldFullKey.substring(oldFullKey.indexOf('.') + 1)
                : uniquePurchaseKey("packages", "PACKAGE");
        String fullKey = "packages." + key;

        List<ItemStack> copy = new ArrayList<>();
        for (ItemStack stack : choices) {
            if (stack == null || stack.getType().isAir()) continue;
            ItemStack c = stack.clone();
            c.setAmount(1);
            copy.add(c);
        }

        String path = "purchases." + fullKey;
        shopConfig.set(path, null);
        shopConfig.set(path + ".display-name", displayName);
        shopConfig.set(path + ".price", price);
        shopConfig.set(path + ".material", icon.name());
        shopConfig.set(path + ".lore", lore);
        shopConfig.set(path + ".shulker", shulker.name());
        shopConfig.set(path + ".max-items", maxItems);
        shopConfig.set(path + ".choices", copy);
        saveShopConfig();

        purchaseInfo.put(fullKey, new PurchaseItemData(fullKey, displayName, price, 1, icon,
                new HashMap<>(), new ArrayList<>(), null, lore, null));
        packageInfo.put(fullKey, new PackageData(fullKey, copy, shulker, maxItems));
        rebuildInventories();
        return fullKey;
    }

    public boolean removePackage(String fullKey) {
        packageInfo.remove(fullKey);
        return removePurchaseItem(fullKey);
    }

    // ===================== 킷 관리 (관리자 GUI 용) =====================

    public List<KitItemData> getAllKits() {
        return new ArrayList<>(kitInfo.values());
    }

    public KitItemData getKit(String key) {
        return kitInfo.get(key);
    }

    /** 새 킷에 사용할 겹치지 않는 키 */
    public String newKitKey() {
        int n = 1;
        while (kitInfo.containsKey("KIT_" + n)) n++;
        return "KIT_" + n;
    }

    /**
     * 킷을 저장합니다. 내용물은 아이템 그대로(인챈트·이름 포함) shop.yml 의 contents 에 저장됩니다.
     */
    public void saveKit(String key, String displayName, int price, Material guiItem, List<ItemStack> contents) {
        List<ItemStack> copy = new ArrayList<>();
        for (ItemStack stack : contents) {
            if (stack != null && !stack.getType().isAir()) copy.add(stack.clone());
        }
        String path = "purchases.kits." + key;
        shopConfig.set(path, null); // 예전 형식(items 문자열 목록) 정리
        shopConfig.set(path + ".display-name", displayName);
        shopConfig.set(path + ".price", price);
        shopConfig.set(path + ".gui-item", guiItem.name());
        shopConfig.set(path + ".contents", copy);
        saveShopConfig();

        kitInfo.put(key, new KitItemData(key, displayName, price, guiItem, copy));
        rebuildInventories();
    }

    public boolean removeKit(String key) {
        if (kitInfo.remove(key) == null) return false;
        shopConfig.set("purchases.kits." + key, null);
        saveShopConfig();
        rebuildInventories();
        return true;
    }

    private void saveShopConfig() {
        try {
            shopConfig.save(shopFile);
        } catch (IOException e) {
            plugin.getLogger().severe("shop.yml 파일을 저장할 수 없습니다: " + e.getMessage());
        }
    }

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
