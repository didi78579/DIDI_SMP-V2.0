package cjs.DIDI_SMP.utils;

import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.BlockStateMeta;
import org.bukkit.block.ShulkerBox;

import java.util.ArrayList;
import java.util.List;

public class PaymentUtil {

    /**
     * 플레이어가 가진 총 디디코인 개수를 계산합니다. (인벤토리 + 셜커 상자)
     * @param player 확인할 플레이어
     * @return 총 디디코인 개수
     */
    public static long getTotalCoinValue(Player player) {
        long totalValue = 0;
        for (ItemStack item : player.getInventory().getContents()) {
            if (CoinUtil.isCoin(item)) {
                totalValue += item.getAmount();
            } else if (item != null && item.getItemMeta() instanceof BlockStateMeta bsm && bsm.getBlockState() instanceof ShulkerBox shulker) {
                for (ItemStack shulkerItem : shulker.getInventory().getContents()) {
                    if (CoinUtil.isCoin(shulkerItem)) {
                        totalValue += shulkerItem.getAmount();
                    }
                }
            }
        }
        return totalValue;
    }

    /**
     * 플레이어의 인벤토리에서 지정된 가격만큼 디디코인을 차감합니다.
     * @param player 대상 플레이어
     * @param price 차감할 디디코인 개수
     */
    public static void consumeCoins(Player player, long price) {
        long remainingPrice = price;

        // 1. 인벤토리의 디디코인부터 차감
        remainingPrice = consumeFromInventory(player.getInventory(), remainingPrice);
        if (remainingPrice <= 0) return;

        // 2. 셜커 상자 내부의 디디코인 차감
        List<ItemStack> shulkerBoxes = new ArrayList<>();
        for (ItemStack item : player.getInventory().getContents()) {
            if (item != null && item.getItemMeta() instanceof BlockStateMeta) {
                shulkerBoxes.add(item);
            }
        }

        for (ItemStack shulkerItem : shulkerBoxes) {
            BlockStateMeta bsm = (BlockStateMeta) shulkerItem.getItemMeta();
            if (bsm.getBlockState() instanceof ShulkerBox shulker) {
                remainingPrice = consumeFromInventory(shulker.getInventory(), remainingPrice);
                bsm.setBlockState(shulker);
                shulkerItem.setItemMeta(bsm);
                if (remainingPrice <= 0) return;
            }
        }
    }

    /**
     * 특정 인벤토리에서 디디코인을 지정된 개수만큼 차감하는 헬퍼 메소드
     */
    private static long consumeFromInventory(Inventory inventory, long priceToConsume) {
        long remainingPrice = priceToConsume;
        ItemStack[] contents = inventory.getContents();
        for (int i = 0; i < contents.length; i++) {
            ItemStack item = contents[i];
            if (!CoinUtil.isCoin(item)) continue;

            int stackAmount = item.getAmount();
            if (remainingPrice >= stackAmount) {
                remainingPrice -= stackAmount;
                inventory.setItem(i, null);
            } else {
                item.setAmount(stackAmount - (int)remainingPrice);
                remainingPrice = 0;
            }

            if (remainingPrice == 0) {
                return 0;
            }
        }
        return remainingPrice;
    }
}
