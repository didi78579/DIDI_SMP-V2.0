package cjs.DIDI_SMP.managers;

import cjs.DIDI_SMP.DIDI_SMP;
import cjs.DIDI_SMP.utils.ItemBuilder;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.io.File;
import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.*;
import java.util.stream.Collectors;

public class AuctionManager {

    public static final Component AUCTION_MAIN_TITLE = Component.text("§x§4§E§0§0§8§A경매장");
    public static final Component AUCTION_MY_ITEMS_TITLE = Component.text("§x§4§E§0§0§8§A내 판매 물품");
    public static final Component AUCTION_SALES_HISTORY_TITLE = Component.text("§x§4§E§0§0§8§A판매 내역");
    public static final NamespacedKey AUCTION_ITEM_ID_KEY = new NamespacedKey("didi_smp", "auction_item_id");

    private final DIDI_SMP plugin;
    private final File auctionDataFile;
    private final FileConfiguration auctionDataConfig;

    // 현재 경매에 등록된 아이템 정보
    public record AuctionItem(UUID listingId, UUID seller, String sellerName, ItemStack item, long price, long timestamp) {}
    // 판매 완료 후 정산 대기중인 내역 정보
    public record CompletedSale(UUID saleId, String itemName, int amount, String buyerName, long price, long timestamp) {}

    // 모든 경매 아이템을 저장하는 Map (Key: 리스팅 ID)
    private final Map<UUID, AuctionItem> listings = new LinkedHashMap<>();
    // 플레이어별 판매 완료 내역을 저장하는 Map (Key: 판매자 UUID)
    private final Map<UUID, List<CompletedSale>> completedSales = new HashMap<>();

    public AuctionManager(DIDI_SMP plugin) {
        this.plugin = plugin;
        if (!plugin.getDataFolder().exists()) plugin.getDataFolder().mkdirs();
        this.auctionDataFile = new File(plugin.getDataFolder(), "auction_data.yml");
        if (!auctionDataFile.exists()) {
            try {
                auctionDataFile.createNewFile();
            } catch (IOException e) {
                plugin.getLogger().severe("auction_data.yml 파일을 생성할 수 없습니다.");
            }
        }
        this.auctionDataConfig = YamlConfiguration.loadConfiguration(auctionDataFile);
        loadListings();
    }

    public void addListing(Player seller, ItemStack item, long price) {
        UUID listingId = UUID.randomUUID();
        long timestamp = System.currentTimeMillis();
        AuctionItem auctionItem = new AuctionItem(listingId, seller.getUniqueId(), seller.getName(), item, price, timestamp);
        listings.put(listingId, auctionItem);
        saveListings();
    }

    public AuctionItem removeListing(UUID listingId) {
        AuctionItem removed = listings.remove(listingId);
        saveListings();
        return removed;
    }

    public void addCompletedSale(UUID sellerUuid, String buyerName, ItemStack soldItem, long price) {
        UUID saleId = UUID.randomUUID();
        String itemName = soldItem.hasItemMeta() && soldItem.getItemMeta().hasDisplayName() ?
                PlainTextComponentSerializer.plainText().serialize(soldItem.displayName()) : soldItem.getType().name();

        CompletedSale sale = new CompletedSale(saleId, itemName, soldItem.getAmount(), buyerName, price, System.currentTimeMillis());
        completedSales.computeIfAbsent(sellerUuid, k -> new ArrayList<>()).add(sale);
        saveListings(); // 판매 내역도 같은 파일에 저장
    }

    public boolean claimSale(UUID sellerUuid, UUID saleId) {
        List<CompletedSale> sales = completedSales.get(sellerUuid);
        boolean removed = sales != null && sales.removeIf(sale -> sale.saleId().equals(saleId));
        if (removed) saveListings();
        return removed;
    }

    public void updatePrice(UUID listingId, long newPrice) {
        AuctionItem oldItem = listings.get(listingId);
        if (oldItem != null) {
            AuctionItem newItem = new AuctionItem(oldItem.listingId(), oldItem.seller(), oldItem.sellerName(), oldItem.item(), newPrice, oldItem.timestamp());
            listings.put(listingId, newItem);
            saveListings();
        }
    }

    public AuctionItem getListing(UUID listingId) {
        return listings.get(listingId);
    }

    public List<AuctionItem> getPlayerListings(UUID playerUuid) {
        return listings.values().stream()
                .filter(item -> item.seller().equals(playerUuid))
                .sorted(Comparator.comparingLong(AuctionItem::timestamp).reversed())
                .collect(Collectors.toList());
    }

    public List<CompletedSale> getPlayerSales(UUID playerUuid) {
        return completedSales.getOrDefault(playerUuid, new ArrayList<>());
    }

    public List<AuctionItem> getAllListings() {
        return listings.values().stream()
                .sorted(Comparator.comparingLong(AuctionItem::timestamp).reversed())
                .collect(Collectors.toList());
    }

    public void saveListings() {
        auctionDataConfig.set("listings", null); // Clear old data
        for (Map.Entry<UUID, AuctionItem> entry : listings.entrySet()) {
            String path = "listings." + entry.getKey().toString();
            AuctionItem item = entry.getValue();
            auctionDataConfig.set(path + ".seller", item.seller().toString());
            auctionDataConfig.set(path + ".sellerName", item.sellerName());
            auctionDataConfig.set(path + ".item", item.item());
            auctionDataConfig.set(path + ".price", item.price());
            auctionDataConfig.set(path + ".timestamp", item.timestamp());
        }

        auctionDataConfig.set("completed-sales", null);
        for (Map.Entry<UUID, List<CompletedSale>> playerEntry : completedSales.entrySet()) {
            String playerPath = "completed-sales." + playerEntry.getKey().toString();
            List<Map<String, Object>> salesMaps = new ArrayList<>();
            for (CompletedSale sale : playerEntry.getValue()) {
                Map<String, Object> saleMap = new HashMap<>();
                saleMap.put("saleId", sale.saleId().toString());
                saleMap.put("itemName", sale.itemName());
                saleMap.put("amount", sale.amount());
                saleMap.put("buyerName", sale.buyerName());
                saleMap.put("price", sale.price());
                saleMap.put("timestamp", sale.timestamp());
                salesMaps.add(saleMap);
            }
            auctionDataConfig.set(playerPath, salesMaps);
        }

        try {
            auctionDataConfig.save(auctionDataFile);
        } catch (IOException e) {
            plugin.getLogger().severe("경매장 데이터를 저장할 수 없습니다.");
        }
    }

    private void loadListings() {
        ConfigurationSection section = auctionDataConfig.getConfigurationSection("listings");
        if (section != null) {
            for (String key : section.getKeys(false)) {
                try {
                    UUID listingId = UUID.fromString(key);
                    UUID seller = UUID.fromString(section.getString(key + ".seller"));
                    String sellerName = section.getString(key + ".sellerName");
                    ItemStack item = section.getItemStack(key + ".item");
                    long price = section.getLong(key + ".price");
                    long timestamp = section.getLong(key + ".timestamp");

                    if (item != null) {
                        listings.put(listingId, new AuctionItem(listingId, seller, sellerName, item, price, timestamp));
                    }
                } catch (Exception e) {
                    plugin.getLogger().warning("경매장 데이터를 불러오는 중 오류가 발생했습니다: " + key);
                }
            }
        }

        ConfigurationSection salesSection = auctionDataConfig.getConfigurationSection("completed-sales");
        if (salesSection == null) return;

        for (String playerUuidStr : salesSection.getKeys(false)) {
            UUID playerUuid = UUID.fromString(playerUuidStr);
            List<Map<?, ?>> salesMaps = salesSection.getMapList(playerUuidStr);
            List<CompletedSale> playerSales = new ArrayList<>();
            for (Map<?, ?> map : salesMaps) {
                playerSales.add(new CompletedSale(
                        UUID.fromString((String) map.get("saleId")),
                        (String) map.get("itemName"),
                        (Integer) map.get("amount"),
                        (String) map.get("buyerName"),
                        ((Number) map.get("price")).longValue(),
                        ((Number) map.get("timestamp")).longValue()
                ));
            }
            completedSales.put(playerUuid, playerSales);
        }
    }

    public Inventory getAuctionGUI(int page) {
        Inventory gui = Bukkit.createInventory(null, 54, AUCTION_MAIN_TITLE);
        List<AuctionItem> allListings = getAllListings();
        int itemsPerPage = 45; // 5줄 * 9칸

        // 아이템 배치
        for (int i = 0; i < itemsPerPage; i++) {
            int index = (page - 1) * itemsPerPage + i;
            if (index >= allListings.size()) break;

            AuctionItem auctionItem = allListings.get(index);

            // 원본 아이템을 복사하여 GUI용 아이템 생성
            ItemStack displayItem = auctionItem.item().clone();
            ItemMeta meta = displayItem.getItemMeta();
            List<Component> lore = meta.hasLore() ? meta.lore() : new ArrayList<>();
            lore.add(Component.text(" "));
            lore.add(Component.text("§7ID: §8" + auctionItem.listingId().toString().substring(0, 8)));
            lore.add(Component.text("§7판매자: §e" + auctionItem.sellerName()));
            lore.add(Component.text("§7가격: §b" + auctionItem.price() + " 다이아"));
            lore.add(Component.text(" "));
            lore.add(Component.text("§a좌클릭하여 구매 정보 확인"));
            meta.lore(lore);
            meta.getPersistentDataContainer().set(AUCTION_ITEM_ID_KEY, PersistentDataType.STRING, auctionItem.listingId().toString());
            displayItem.setItemMeta(meta);

            gui.setItem(i, displayItem);
        }

        // 컨트롤 버튼 배치
        gui.setItem(45, new ItemBuilder(Material.OAK_SIGN).withName("§a아이템 판매하기").withLore("§7손에 든 아이템을 판매 등록합니다.").build());
        if (page > 1) {
            gui.setItem(48, new ItemBuilder(Material.ARROW).withName("§7이전 페이지").withLore("§e클릭하여 이전 페이지로 이동합니다.").build());
        }
        gui.setItem(49, new ItemBuilder(Material.PAPER).withName("§f" + page + " 페이지").build());
        if (allListings.size() > page * itemsPerPage) {
            gui.setItem(50, new ItemBuilder(Material.ARROW).withName("§7다음 페이지").withLore("§e클릭하여 다음 페이지로 이동합니다.").build());
        }
        gui.setItem(53, new ItemBuilder(Material.ENDER_CHEST).withName("§d내 판매 물품").withLore("§e클릭하여 내가 등록한 물품을 봅니다.").build());

        return gui;
    }

    public Inventory getMyItemsGUI(Player player, int page) {
        Inventory gui = Bukkit.createInventory(null, 54, AUCTION_MY_ITEMS_TITLE);
        List<AuctionItem> playerListings = getPlayerListings(player.getUniqueId());
        int itemsPerPage = 45;

        for (int i = 0; i < itemsPerPage; i++) {
            int index = (page - 1) * itemsPerPage + i;
            if (index >= playerListings.size()) break;

            AuctionItem auctionItem = playerListings.get(index);

            ItemStack displayItem = auctionItem.item().clone();
            ItemMeta meta = displayItem.getItemMeta();
            List<Component> lore = meta.hasLore() ? meta.lore() : new ArrayList<>();
            lore.add(Component.text(" "));
            lore.add(Component.text("§7ID: §8" + auctionItem.listingId().toString().substring(0, 8)));
            lore.add(Component.text("§7가격: §b" + auctionItem.price() + " 다이아"));
            lore.add(Component.text(" "));
            lore.add(Component.text("§e좌클릭: 가격 변경"));
            lore.add(Component.text("§c우클릭: 판매 취소"));
            meta.lore(lore);
            meta.getPersistentDataContainer().set(AUCTION_ITEM_ID_KEY, PersistentDataType.STRING, auctionItem.listingId().toString());
            displayItem.setItemMeta(meta);

            gui.setItem(i, displayItem);
        }

        // 컨트롤 버튼
        gui.setItem(45, new ItemBuilder(Material.BOOK).withName("§a판매 내역 보기").withLore("§e클릭하여 판매 완료 내역을 봅니다.").build());

        // 페이지 버튼
        if (page > 1) {
            gui.setItem(48, new ItemBuilder(Material.ARROW).withName("§7이전 페이지").build());
        }
        gui.setItem(49, new ItemBuilder(Material.PAPER).withName("§f" + page + " 페이지").build());
        if (playerListings.size() > page * itemsPerPage) {
            gui.setItem(50, new ItemBuilder(Material.ARROW).withName("§7다음 페이지").build());
        }

        addBackButton(gui);

        return gui;
    }

    public Inventory getSalesHistoryGUI(Player player, int page) {
        Inventory gui = Bukkit.createInventory(null, 54, AUCTION_SALES_HISTORY_TITLE);
        List<CompletedSale> sales = getPlayerSales(player.getUniqueId());
        SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd HH:mm");
        int itemsPerPage = 45;

        for (int i = 0; i < itemsPerPage; i++) {
            int index = (page - 1) * itemsPerPage + i;
            if (index >= sales.size()) break;

            CompletedSale sale = sales.get(index);
            ItemStack displayItem = new ItemBuilder(Material.DIAMOND)
                    .withName("§b" + sale.itemName() + " §f(x" + sale.amount() + ")")
                    .withLore(
                            " ",
                            "§7ID: §8" + sale.saleId().toString().substring(0, 8),
                            "§7구매자: §e" + sale.buyerName(),
                            "§7판매 가격: §b" + sale.price() + " 다이아",
                            "§7판매 일시: §8" + sdf.format(new Date(sale.timestamp())),
                            " ",
                            "§a/auction claim <ID>§a로 정산받기"
                    )
                    .withPersistentData(AUCTION_ITEM_ID_KEY, sale.saleId().toString())
                    .build();
            gui.setItem(i, displayItem);
        }

        // 페이지 및 뒤로가기 버튼 추가
        if (page > 1) {
            gui.setItem(48, new ItemBuilder(Material.ARROW).withName("§7이전 페이지").build());
        }
        gui.setItem(49, new ItemBuilder(Material.PAPER).withName("§f" + page + " 페이지").build());
        if (sales.size() > page * itemsPerPage) {
            gui.setItem(50, new ItemBuilder(Material.ARROW).withName("§7다음 페이지").build());
        }
        // 이 뒤로가기 버튼은 '내 판매 물품' GUI로 돌아갑니다.
        addBackButton(gui);

        return gui;
    }

    private void addBackButton(Inventory inventory) {
        ItemStack backButton = new ItemBuilder(Material.BARRIER)
                .withName("§c뒤로 가기")
                .withLore("§7클릭하여 이전 메뉴로 돌아갑니다.")
                .build();
        inventory.setItem(inventory.getSize() - 1, backButton);
    }
}