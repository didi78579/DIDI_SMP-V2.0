package cjs.DIDI_SMP.utils;

import org.bukkit.Material;
import org.bukkit.block.ShulkerBox;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.BlockStateMeta;

public class InventoryUtil {

    /**
     * 플레이어의 인벤토리(셜커 상자 포함)에 있는 특정 아이템의 총 개수를 계산합니다.
     * @param player 확인할 플레이어
     * @param material 개수를 셀 아이템의 종류
     * @return 아이템의 총 개수
     */
    public static int countItems(Player player, Material material) {
        int count = 0;
        // 메인 인벤토리 확인
        for (ItemStack item : player.getInventory().getStorageContents()) {
            if (item == null) continue;

            if (item.getType() == material && !CoinUtil.isCoin(item)) {
                count += item.getAmount();
            } else if (item.getItemMeta() instanceof BlockStateMeta bsm && bsm.getBlockState() instanceof ShulkerBox shulker) {
                // 셜커 상자 내부 확인
                for (ItemStack shulkerItem : shulker.getInventory().getContents()) {
                    if (shulkerItem != null && shulkerItem.getType() == material && !CoinUtil.isCoin(shulkerItem)) {
                        count += shulkerItem.getAmount();
                    }
                }
            }
        }
        return count;
    }

    /**
     * 플레이어의 인벤토리(셜커 상자 포함)에서 특정 아이템을 지정된 양만큼 제거합니다.
     * @param player 대상 플레이어
     * @param material 제거할 아이템 종류
     * @param amountToRemove 제거할 총 개수
     */
    public static void removeItems(Player player, Material material, int amountToRemove) {
        int remainingToRemove = amountToRemove;

        // 1. 메인 인벤토리에서 아이템 제거
        remainingToRemove = consumeFromInventory(player.getInventory(), remainingToRemove, material);
        if (remainingToRemove <= 0) return;

        // 2. 셜커 상자에서 아이템 제거
        for (ItemStack item : player.getInventory().getStorageContents()) {
            if (item != null && item.getItemMeta() instanceof BlockStateMeta bsm && bsm.getBlockState() instanceof ShulkerBox shulker) {
                remainingToRemove = consumeFromInventory(shulker.getInventory(), remainingToRemove, material);
                // 셜커 상자 메타데이터 업데이트
                bsm.setBlockState(shulker);
                item.setItemMeta(bsm);

                if (remainingToRemove <= 0) return;
            }
        }
    }

    /**
     * 특정 인벤토리에서 아이템을 제거하는 헬퍼 메소드
     */
    private static int consumeFromInventory(Inventory inventory, int remainingToRemove, Material material) {
        ItemStack[] contents = inventory.getContents();
        for (int i = 0; i < contents.length; i++) {
            ItemStack item = contents[i];
            if (item == null || item.getType() != material || CoinUtil.isCoin(item)) continue;

            int stackAmount = item.getAmount();
            if (stackAmount <= remainingToRemove) {
                // 스택 전체를 제거
                inventory.setItem(i, null);
                remainingToRemove -= stackAmount;
            } else {
                // 스택 일부만 제거
                item.setAmount(stackAmount - remainingToRemove);
                remainingToRemove = 0;
            }

            if (remainingToRemove <= 0) {
                return 0;
            }
        }
        return remainingToRemove;
    }
}