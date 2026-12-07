package cjs.DIDI_SMP.commands;

import cjs.DIDI_SMP.utils.CoinUtil;
import cjs.DIDI_SMP.utils.PaymentUtil;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/**
 * /account : 현재 가진 돈(인벤토리 + 셜커 상자 안의 화폐)을 확인합니다.
 */
public class AccountCommand implements CommandExecutor {

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage(Component.text("플레이어만 사용할 수 있는 명령어입니다.", NamedTextColor.RED));
            return true;
        }

        long total = PaymentUtil.getTotalCoinValue(player);
        player.sendMessage(Component.text("현재 보유 중인 " + CoinUtil.name() + ": ", NamedTextColor.GREEN)
                .append(Component.text(total + "개", NamedTextColor.AQUA)));
        return true;
    }
}
