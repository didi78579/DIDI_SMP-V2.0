package cjs.DIDI_SMP.commands;

import cjs.DIDI_SMP.DIDI_SMP;
import cjs.DIDI_SMP.gui.AdminHubGUI;
import cjs.DIDI_SMP.gui.GuiUtil;
import cjs.DIDI_SMP.managers.ShopManager;
import cjs.DIDI_SMP.utils.CoinUtil;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.List;

/**
 * /admin         : 관리자 메뉴(판매 물품 / 구매 상품 / 킷 / 패키지 / 화폐 설정)를 엽니다.
 * /admin reload  : config.yml(화폐 설정)을 다시 불러옵니다. (콘솔에서도 사용 가능)
 */
public class AdminCommands implements CommandExecutor, TabCompleter {

    private final AdminHubGUI adminHubGUI;
    private final ShopManager shopManager;

    public AdminCommands(AdminHubGUI adminHubGUI, ShopManager shopManager) {
        this.adminHubGUI = adminHubGUI;
        this.shopManager = shopManager;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (!sender.hasPermission(GuiUtil.ADMIN_PERMISSION)) {
            sender.sendMessage("§c권한이 없습니다.");
            return true;
        }

        if (args.length > 0 && args[0].equalsIgnoreCase("reload")) {
            DIDI_SMP plugin = DIDI_SMP.getInstance();
            plugin.reloadConfig();
            CoinUtil.load(plugin);
            shopManager.rebuildInventories();
            sender.sendMessage("§aconfig.yml 을 다시 불러왔습니다. 현재 화폐: §f" + CoinUtil.name() + " §7(" + CoinUtil.describe() + ")");
            return true;
        }

        if (!(sender instanceof Player player)) {
            sender.sendMessage("§c관리자 메뉴는 게임 안에서만 열 수 있습니다. (콘솔: /admin reload)");
            return true;
        }
        adminHubGUI.open(player);
        return true;
    }

    @Override
    public List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String alias, @NotNull String[] args) {
        if (args.length == 1 && sender.hasPermission(GuiUtil.ADMIN_PERMISSION) && "reload".startsWith(args[0].toLowerCase())) {
            return List.of("reload");
        }
        return List.of();
    }
}
