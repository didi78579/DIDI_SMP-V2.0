package cjs.DIDI_SMP.gui;

import cjs.DIDI_SMP.utils.ItemBuilder;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Material;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

/**
 * 관리자 GUI 공용 도우미.
 */
public final class GuiUtil {

    public static final String ADMIN_PERMISSION = "didismp.admin";

    private GuiUtil() {}

    public static ItemStack button(Material material, String name, String... lore) {
        return new ItemBuilder(material).withName(name).withLore(lore).build();
    }

    public static void fill(Inventory inv, Material material, int from, int toExclusive) {
        ItemStack filler = new ItemBuilder(material).withName(" ").build();
        for (int i = from; i < toExclusive && i < inv.getSize(); i++) inv.setItem(i, filler);
    }

    public static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    /** 아이템의 기본 표시 이름 (사용자 지정 이름이 있으면 그것, 없으면 IRON_INGOT → Iron Ingot) */
    public static String defaultName(ItemStack item) {
        if (item.hasItemMeta() && item.getItemMeta().hasDisplayName()) {
            return PlainTextComponentSerializer.plainText().serialize(item.getItemMeta().displayName());
        }
        String[] parts = item.getType().name().toLowerCase().split("_");
        StringBuilder sb = new StringBuilder();
        for (String part : parts) {
            if (part.isEmpty()) continue;
            if (!sb.isEmpty()) sb.append(' ');
            sb.append(Character.toUpperCase(part.charAt(0))).append(part.substring(1));
        }
        return sb.toString();
    }

    /** 채팅 입력의 & 색코드를 § 로 바꿉니다. */
    public static String color(String text) {
        return text.replace('&', '§');
    }
}
