package cjs.DIDI_SMP.commands;

import cjs.DIDI_SMP.utils.PaymentUtil;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

public class MoneyCommands implements CommandExecutor {

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage(Component.text("플레이어만 사용할 수 있는 명령어입니다.", NamedTextColor.RED));
            return true;
        }

        long totalDiamonds = PaymentUtil.getTotalDiamondValue(player);
        player.sendMessage(Component.text("현재 보유 중인 다이아몬드: ", NamedTextColor.GREEN)
                .append(Component.text(totalDiamonds + "개", NamedTextColor.AQUA)));
        return true;
    }
}