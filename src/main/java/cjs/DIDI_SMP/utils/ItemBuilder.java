package cjs.DIDI_SMP.utils;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Color;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.NamespacedKey;
import org.bukkit.Material;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.EnchantmentStorageMeta;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.PotionMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;

import java.util.ArrayList;
import java.util.List;

/**
 * ItemStack을 쉽게 생성하기 위한 빌더 클래스입니다.
 */
public class ItemBuilder {

    private final ItemStack itemStack;
    private final ItemMeta itemMeta;
    private final List<Component> lore = new ArrayList<>();

    public ItemBuilder(Material material) {
        this.itemStack = new ItemStack(material);
        this.itemMeta = itemStack.getItemMeta();
    }

    public ItemBuilder(ItemStack itemStack) {
        this.itemStack = itemStack;
        this.itemMeta = itemStack.getItemMeta();
    }

    public ItemBuilder withName(String name) {
        itemMeta.displayName(Component.text(name).decoration(TextDecoration.ITALIC, false));
        return this;
    }

    public ItemBuilder withLore(String... lines) {
        for (String line : lines) {
            lore.add(Component.text(line).color(NamedTextColor.GRAY).decoration(TextDecoration.ITALIC, false));
        }
        return this;
    }

    public ItemBuilder withLore(List<String> lines) {
        for (String line : lines) {
            lore.add(Component.text(line).decoration(TextDecoration.ITALIC, false));
        }
        return this;
    }

    public ItemBuilder withPrice(int price) {
        lore.add(Component.text("")); // 구매 상점을 위한 공백 한 줄 추가
        lore.add(Component.text("§f가격: §e" + CoinUtil.format(price)).decoration(TextDecoration.ITALIC, false));
        return this;
    }

    public ItemBuilder withEnchantment(Enchantment enchantment, int level) {
        if (itemMeta instanceof EnchantmentStorageMeta esm) {
            esm.addStoredEnchant(enchantment, level, true);
        } else {
            itemMeta.addEnchant(enchantment, level, true);
        }
        return this;
    }

    public ItemBuilder withPotionEffect(PotionEffect effect) {
        if (itemMeta instanceof PotionMeta pm) {
            pm.addCustomEffect(effect, true);
        }
        return this;
    }

    public ItemBuilder withColor(Color color) {
        if (itemMeta instanceof PotionMeta pm) {
            pm.setColor(color);
        }
        return this;
    }

    public ItemBuilder withPersistentData(NamespacedKey key, String value) {
        if (itemMeta != null) {
            itemMeta.getPersistentDataContainer().set(key, PersistentDataType.STRING, value);
        }
        return this;
    }

    public ItemBuilder withFlags(ItemFlag... flags) {
        if (itemMeta != null) {
            itemMeta.addItemFlags(flags);
        }
        return this;
    }

    public ItemBuilder withAmount(int amount) {
        itemStack.setAmount(amount);
        return this;
    }

    public ItemStack build() {
        itemMeta.lore(lore);
        itemStack.setItemMeta(itemMeta);
        return itemStack;
    }
}