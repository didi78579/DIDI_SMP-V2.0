package cjs.DIDI_SMP.commands;

import cjs.DIDI_SMP.managers.AuctionManager;
import cjs.DIDI_SMP.utils.CoinUtil;
import cjs.DIDI_SMP.utils.PaymentUtil;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;

import java.util.Optional;

public class AuctionCommands implements CommandExecutor {

    private final AuctionManager auctionManager;

    public AuctionCommands(AuctionManager auctionManager) {
        this.auctionManager = auctionManager;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("§c플레이어만 사용할 수 있는 명령어입니다.");
            return true;
        }

        if (args.length == 0) {
            player.openInventory(auctionManager.getAuctionGUI(1));
            return true;
        }

        switch (args[0].toLowerCase()) {
            case "sell" -> handleSellCommand(player, args);
            case "buy" -> handleBuyCommand(player, args);
            case "listings" -> {
                int page = 1;
                if (args.length > 1) {
                    try {
                        page = Integer.parseInt(args[1]);
                    } catch (NumberFormatException ignored) {}
                }
                player.openInventory(auctionManager.getMyItemsGUI(player, page));
            }
            case "history" -> {
                int page = 1;
                if (args.length > 1) {
                    try {
                        page = Integer.parseInt(args[1]);
                    } catch (NumberFormatException ignored) {}
                }
                player.openInventory(auctionManager.getSalesHistoryGUI(player, page));
            }
            case "cancel" -> handleCancelCommand(player, args);
            case "claim" -> handleClaimCommand(player, args);
            case "price" -> handlePriceCommand(player, args);
            default -> {
                try {
                    int page = Integer.parseInt(args[0]);
                    player.openInventory(auctionManager.getAuctionGUI(page));
                } catch (NumberFormatException e) {
                    player.sendMessage("§c알 수 없는 명령어이거나 잘못된 페이지 번호입니다.");
                }
            }
        }
        return true;
    }

    private void handleSellCommand(Player player, String[] args) {
        if (args.length < 2) {
            player.sendMessage("§c사용법: /m auction sell <가격>");
            return;
        }

        ItemStack itemInHand = player.getInventory().getItemInMainHand();
        if (itemInHand.getType() == Material.AIR) {
            player.sendMessage("§c판매할 아이템을 손에 들어주세요.");
            return;
        }

        try {
            long price = Long.parseLong(args[1]);
            if (price <= 0) {
                player.sendMessage("§c가격은 0보다 커야 합니다.");
                return;
            }

            auctionManager.addListing(player, itemInHand.clone(), price);
            player.getInventory().setItemInMainHand(null);
            player.sendMessage("§a물품을 경매장에 등록했습니다. (가격: " + CoinUtil.format(price) + ")");

        } catch (NumberFormatException e) {
            player.sendMessage("§c올바른 가격(숫자)을 입력해주세요.");
        }
    }

    private void handleBuyCommand(Player player, String[] args) {
        if (args.length < 2) {
            player.sendMessage("§c사용법: /m auction buy <ID>");
            return;
        }
        String shortId = args[1];

        Optional<AuctionManager.AuctionItem> itemToBuy = auctionManager.getAllListings().stream()
                .filter(item -> item.listingId().toString().startsWith(shortId))
                .findFirst();

        if (itemToBuy.isEmpty()) {
            player.sendMessage("§c해당 ID의 물품을 찾을 수 없습니다.");
            return;
        }

        AuctionManager.AuctionItem auctionItem = itemToBuy.get();

        if (PaymentUtil.getTotalCoinValue(player) < auctionItem.price()) {
            player.sendMessage("§c" + CoinUtil.name() + "이(가) 부족합니다.");
            return;
        }

        if (auctionItem.seller().equals(player.getUniqueId())) {
            player.sendMessage("§c자신이 등록한 물품은 구매할 수 없습니다. (회수는 내 판매 물품에서)");
            return;
        }

        PaymentUtil.consumeCoins(player, auctionItem.price());
        giveOrDrop(player, auctionItem.item());
        auctionManager.removeListing(auctionItem.listingId());
        auctionManager.addCompletedSale(auctionItem.seller(), player.getName(), auctionItem.item(), auctionItem.price());

        player.sendMessage("§a물품을 성공적으로 구매했습니다.");

        Player seller = Bukkit.getPlayer(auctionItem.seller());
        if (seller != null && seller.isOnline()) {
            seller.sendMessage("§a[경매장] §f당신이 등록한 물품이 §e" + player.getName() + "§f님에게 판매되었습니다. §a/m auction history§f로 정산해주세요.");
        }
    }

    private void handleCancelCommand(Player player, String[] args) {
        if (args.length < 2) {
            player.sendMessage("§c사용법: /m auction cancel <ID>");
            return;
        }
        String shortId = args[1];

        Optional<AuctionManager.AuctionItem> itemToCancel = auctionManager.getPlayerListings(player.getUniqueId()).stream()
                .filter(item -> item.listingId().toString().startsWith(shortId))
                .findFirst();

        if (itemToCancel.isEmpty()) {
            player.sendMessage("§c해당 ID의 판매 물품을 찾을 수 없습니다.");
            return;
        }

        AuctionManager.AuctionItem removedItem = auctionManager.removeListing(itemToCancel.get().listingId());
        if (removedItem != null) {
            giveOrDrop(player, removedItem.item());
            player.sendMessage("§a물품 판매를 취소하고 회수했습니다.");
            player.openInventory(auctionManager.getMyItemsGUI(player, 1));
        }
    }

    private void handleClaimCommand(Player player, String[] args) {
        if (args.length < 2) {
            player.sendMessage("§c사용법: /m auction claim <ID>");
            return;
        }
        String shortId = args[1];

        Optional<AuctionManager.CompletedSale> saleToClaim = auctionManager.getPlayerSales(player.getUniqueId()).stream()
                .filter(sale -> sale.saleId().toString().startsWith(shortId))
                .findFirst();

        if (saleToClaim.isEmpty()) {
            player.sendMessage("§c해당 ID의 판매 내역을 찾을 수 없습니다.");
            return;
        }

        AuctionManager.CompletedSale sale = saleToClaim.get();
        if (auctionManager.claimSale(player.getUniqueId(), sale.saleId())) {
            CoinUtil.giveCoins(player, sale.price());
            player.sendMessage("§a" + CoinUtil.format(sale.price()) + "을(를) 정산받았습니다.");
            player.openInventory(auctionManager.getSalesHistoryGUI(player, 1));
        }
    }

    private void handlePriceCommand(Player player, String[] args) {
        if (args.length < 3) {
            player.sendMessage("§c사용법: /m auction price <ID> <새로운 가격>");
            return;
        }
        String shortId = args[1];
        long newPrice;
        try {
            newPrice = Long.parseLong(args[2]);
            if (newPrice <= 0) {
                player.sendMessage("§c가격은 0보다 커야 합니다.");
                return;
            }
        } catch (NumberFormatException e) {
            player.sendMessage("§c올바른 가격(숫자)을 입력해주세요.");
            return;
        }

        Optional<AuctionManager.AuctionItem> itemToUpdate = auctionManager.getPlayerListings(player.getUniqueId()).stream()
                .filter(item -> item.listingId().toString().startsWith(shortId))
                .findFirst();

        if (itemToUpdate.isEmpty()) {
            player.sendMessage("§c해당 ID의 판매 물품을 찾을 수 없습니다.");
            return;
        }

        auctionManager.updatePrice(itemToUpdate.get().listingId(), newPrice);
        player.sendMessage("§a물품의 가격을 " + CoinUtil.format(newPrice) + "(으)로 변경했습니다.");
        player.openInventory(auctionManager.getMyItemsGUI(player, 1));
    }

    /** 인벤토리가 가득 차 있으면 남는 아이템을 발밑에 떨어뜨립니다. (예전에는 그냥 사라졌습니다) */
    private void giveOrDrop(Player player, ItemStack item) {
        for (ItemStack leftover : player.getInventory().addItem(item.clone()).values()) {
            player.getWorld().dropItemNaturally(player.getLocation(), leftover);
        }
    }
}
