package cjs.DIDI_SMP.utils;

import cjs.DIDI_SMP.DIDI_SMP;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 서버 화폐 관련 유틸리티.
 *
 * 화폐는 두 가지 방식 중 하나로 동작합니다.
 *  1) 사용자 지정 아이템 (currency.custom-item) : 게임 안에서 /admin → 화폐 설정 으로 손에 든 아이템을 그대로 화폐로 등록.
 *     다른 플러그인이 지급하는 화폐 아이템을 이 플러그인에서도 돈으로 쓰고 싶을 때 사용합니다.
 *  2) 기본 아이템 (currency.material + require-tag ...) : custom-item 이 비어 있을 때 사용.
 */
public class CoinUtil {

    public static final NamespacedKey COIN_KEY = new NamespacedKey(DIDI_SMP.getInstance(), "didi_coin");

    private static String currencyName = "디디코인";
    private static Material material = Material.SUNFLOWER;
    private static boolean requireTag = true;
    private static String itemName = "§e디디 코인";
    private static List<String> itemLore = List.of("§7서버의 공식 화폐입니다.");
    private static int customModelData = 0;
    /** 게임 안에서 등록한 화폐 아이템 (없으면 null) */
    private static ItemStack customItem = null;

    /**
     * config.yml 에서 화폐 설정을 (다시) 읽어옵니다.
     */
    public static void load(DIDI_SMP plugin) {
        FileConfiguration config = plugin.getConfig();

        currencyName = config.getString("currency.name", "디디코인");

        String materialName = config.getString("currency.material", "SUNFLOWER");
        Material parsed = Material.matchMaterial(materialName);
        if (parsed == null || !parsed.isItem() || parsed.isAir()) {
            plugin.getLogger().warning("config.yml 의 currency.material '" + materialName + "' 이(가) 올바른 아이템이 아닙니다. SUNFLOWER 로 대체합니다.");
            parsed = Material.SUNFLOWER;
        }
        material = parsed;

        requireTag = config.getBoolean("currency.require-tag", true);
        itemName = color(config.getString("currency.item-name", "&e디디 코인"));
        List<String> lore = new ArrayList<>();
        for (String line : config.getStringList("currency.item-lore")) {
            lore.add(color(line));
        }
        itemLore = lore;
        customModelData = config.getInt("currency.custom-model-data", 0);

        ItemStack stored = config.getItemStack("currency.custom-item");
        if (stored != null && !stored.getType().isAir()) {
            customItem = stored.clone();
            customItem.setAmount(1);
        } else {
            customItem = null;
        }

        plugin.getLogger().info("화폐 설정: " + currencyName + " (" + describe() + ")");
    }

    /**
     * 손에 든 아이템을 화폐로 등록하고 config.yml 에 저장합니다.
     */
    public static void setCustomItem(DIDI_SMP plugin, ItemStack item) {
        ItemStack copy = item.clone();
        copy.setAmount(1);
        plugin.getConfig().set("currency.custom-item", copy);
        plugin.saveConfig();
        load(plugin);
    }

    /**
     * 사용자 지정 화폐를 해제하고 기본 아이템(currency.material) 방식으로 되돌립니다.
     */
    public static void clearCustomItem(DIDI_SMP plugin) {
        plugin.getConfig().set("currency.custom-item", null);
        plugin.saveConfig();
        load(plugin);
    }

    /**
     * 화폐 이름을 바꾸고 config.yml 에 저장합니다.
     */
    public static void setName(DIDI_SMP plugin, String name) {
        plugin.getConfig().set("currency.name", name);
        plugin.saveConfig();
        load(plugin);
    }

    private static String color(String text) {
        return text == null ? "" : text.replace('&', '§');
    }

    /** 현재 화폐 설정 요약 (로그/명령어 출력용) */
    public static String describe() {
        if (customItem != null) {
            return "사용자 지정 아이템: " + customItem.getType();
        }
        return material + ", 전용 아이템 " + (requireTag ? "사용" : "미사용");
    }

    /** 사용자 지정 화폐 아이템을 쓰고 있는지 여부 */
    public static boolean isCustomItem() {
        return customItem != null;
    }

    /** 화폐 이름 (예: "디디코인") */
    public static String name() {
        return currencyName;
    }

    /** 화폐로 사용하는 아이템 종류 */
    public static Material material() {
        return customItem != null ? customItem.getType() : material;
    }

    /** "100 디디코인" 형태의 문자열 */
    public static String format(long amount) {
        return amount + " " + currencyName;
    }

    /**
     * 화폐 아이템을 생성합니다.
     * @param amount 생성할 개수
     */
    public static ItemStack createCoin(int amount) {
        if (customItem != null) {
            ItemStack item = customItem.clone();
            item.setAmount(amount);
            return item;
        }
        ItemStack item = new ItemStack(material, amount);
        if (!requireTag) {
            return item;
        }
        ItemMeta meta = item.getItemMeta();
        meta.displayName(LegacyComponentSerializer.legacySection().deserialize(itemName).decoration(TextDecoration.ITALIC, false));
        List<Component> lore = new ArrayList<>();
        for (String line : itemLore) {
            lore.add(LegacyComponentSerializer.legacySection().deserialize(line).decoration(TextDecoration.ITALIC, false));
        }
        meta.lore(lore);
        if (customModelData > 0) {
            meta.setCustomModelData(customModelData);
        }
        meta.getPersistentDataContainer().set(COIN_KEY, PersistentDataType.STRING, "true");
        item.setItemMeta(meta);
        return item;
    }

    /**
     * GUI 아이콘용 화폐 모양 아이템. 화폐로 인식되지 않도록 표식을 제거한 복사본입니다.
     * (이름/설명은 호출한 쪽에서 덮어쓰므로 사용자 지정 아이템과도 '같은 아이템'이 되지 않습니다.)
     */
    public static ItemStack createIcon() {
        ItemStack icon = createCoin(1);
        ItemMeta meta = icon.getItemMeta();
        if (meta != null) {
            meta.getPersistentDataContainer().remove(COIN_KEY);
            icon.setItemMeta(meta);
        }
        return icon;
    }

    /**
     * 주어진 아이템이 화폐인지 확인합니다.
     */
    public static boolean isCoin(ItemStack item) {
        if (item == null || item.getType().isAir()) {
            return false;
        }
        if (customItem != null) {
            return item.isSimilar(customItem);
        }
        if (item.getType() != material) {
            return false;
        }
        if (!requireTag) {
            return true;
        }
        if (!item.hasItemMeta()) {
            return false;
        }
        return "true".equals(item.getItemMeta().getPersistentDataContainer().get(COIN_KEY, PersistentDataType.STRING));
    }

    /**
     * 플레이어에게 화폐를 지급합니다. 최대 스택 단위로 나누어 지급하고,
     * 인벤토리가 가득 차면 남는 양은 발밑에 떨어뜨립니다.
     */
    public static void giveCoins(Player player, long amount) {
        int maxStack = Math.max(1, createCoin(1).getMaxStackSize());
        long remaining = amount;
        while (remaining > 0) {
            int stack = (int) Math.min(remaining, maxStack);
            remaining -= stack;
            Map<Integer, ItemStack> leftover = player.getInventory().addItem(createCoin(stack));
            for (ItemStack drop : leftover.values()) {
                player.getWorld().dropItemNaturally(player.getLocation(), drop);
            }
        }
    }
}
