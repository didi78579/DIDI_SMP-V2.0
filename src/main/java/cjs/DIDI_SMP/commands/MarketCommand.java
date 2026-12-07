package cjs.DIDI_SMP.commands;

import cjs.DIDI_SMP.managers.ShopManager;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * /market (별칭 /m) : 판매 · 구매 · 경매장을 하나로 묶은 마켓.
 *
 *  /m                         : 마켓 메인 화면 (판매 / 구매 / 경매장)
 *  /m auction [페이지]        : 경매장 바로 열기
 *  /m auction sell <가격>     : 손에 든 아이템을 경매장에 등록
 *  /m auction listings|history|buy|cancel|claim|price ... : 경매장 기능
 */
public class MarketCommand implements CommandExecutor, TabCompleter {

    private static final List<String> AUCTION_SUBS = List.of("sell", "buy", "listings", "history", "cancel", "claim", "price");

    private final ShopManager shopManager;
    private final AuctionCommands auctionCommands;

    public MarketCommand(ShopManager shopManager, AuctionCommands auctionCommands) {
        this.shopManager = shopManager;
        this.auctionCommands = auctionCommands;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("§c플레이어만 사용할 수 있는 명령어입니다.");
            return true;
        }

        if (args.length == 0) {
            player.openInventory(shopManager.getMainShopInventory());
            return true;
        }

        switch (args[0].toLowerCase()) {
            case "auction", "a" -> auctionCommands.onCommand(sender, command, label, Arrays.copyOfRange(args, 1, args.length));
            case "sales", "sell-shop" -> player.openInventory(shopManager.getSalesShopInventory());
            case "buy-shop", "shop" -> player.openInventory(shopManager.getMarketShopInventory());
            default -> player.sendMessage("§c사용법: /m §7(마켓 열기)§c, /m auction §7(경매장)§c, /m auction sell <가격> §7(경매 등록)");
        }
        return true;
    }

    @Override
    public List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String alias, @NotNull String[] args) {
        List<String> result = new ArrayList<>();
        if (args.length == 1) {
            if ("auction".startsWith(args[0].toLowerCase())) result.add("auction");
        } else if (args.length == 2 && args[0].equalsIgnoreCase("auction")) {
            for (String sub : AUCTION_SUBS) {
                if (sub.startsWith(args[1].toLowerCase())) result.add(sub);
            }
        }
        return result;
    }
}
