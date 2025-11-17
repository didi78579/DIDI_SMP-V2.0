package cjs.DIDI_SMP.commands;

import cjs.DIDI_SMP.managers.ShopManager;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

public class ShopCommands implements CommandExecutor {

    private final ShopManager shopManager;

    public ShopCommands(ShopManager shopManager) {
        this.shopManager = shopManager;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (sender instanceof Player player) {
            player.openInventory(shopManager.getMainShopInventory());
        }
        return true;
    }
}