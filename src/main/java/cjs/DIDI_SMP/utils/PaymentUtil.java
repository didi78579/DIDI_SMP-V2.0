package cjs.DIDI_SMP.utils;

import org.bukkit.Material;
import org.bukkit.block.ShulkerBox;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.BlockStateMeta;

import java.util.ArrayList;
import java.util.List;

public class PaymentUtil {

    private static final int DIAMOND_BLOCK_VALUE = 9;

    /**
     * 플레이어가 가진 총 다이아몬드 가치를 계산합니다. (인벤토리 + 셜커 상자)
     * @param player 확인할 플레이어
     * @return 총 다이아몬드 가치
     */
    public static long getTotalDiamondValue(Player player) {
        long totalValue = 0;
        for (ItemStack item : player.getInventory().getContents()) {
            if (item == null) continue;

            if (item.getType() == Material.DIAMOND) {
                totalValue += item.getAmount();
            } else if (item.getType() == Material.DIAMOND_BLOCK) {
                totalValue += (long) item.getAmount() * DIAMOND_BLOCK_VALUE;
            } else if (item.getItemMeta() instanceof BlockStateMeta bsm && bsm.getBlockState() instanceof ShulkerBox shulker) {
                for (ItemStack shulkerItem : shulker.getInventory().getContents()) {
                    if (shulkerItem == null) continue;
                    if (shulkerItem.getType() == Material.DIAMOND) {
                        totalValue += shulkerItem.getAmount();
                    } else if (shulkerItem.getType() == Material.DIAMOND_BLOCK) {
                        totalValue += (long) shulkerItem.getAmount() * DIAMOND_BLOCK_VALUE;
                    }
                }
            }
        }
        return totalValue;
    }

    /**
     * 플레이어의 인벤토리에서 지정된 가격만큼 다이아몬드 가치를 차감합니다.
     * @param player 대상 플레이어
     * @param price 차감할 다이아몬드 가치
     */
    public static void consumeDiamonds(Player player, long price) {
        long remainingPrice = price;

        // 1. 인벤토리의 일반 다이아몬드부터 차감
        remainingPrice = consumeFromInventory(player.getInventory(), remainingPrice, Material.DIAMOND, 1);
        if (remainingPrice <= 0) return;

        // 2. 셜커 상자 내부의 다이아몬드 차감
        List<ItemStack> shulkerBoxes = new ArrayList<>();
        for (ItemStack item : player.getInventory().getContents()) {
            if (item != null && item.getItemMeta() instanceof BlockStateMeta) {
                shulkerBoxes.add(item);
            }
        }

        for (ItemStack shulkerItem : shulkerBoxes) {
            BlockStateMeta bsm = (BlockStateMeta) shulkerItem.getItemMeta();
            if (bsm.getBlockState() instanceof ShulkerBox shulker) {
                remainingPrice = consumeFromInventory(shulker.getInventory(), remainingPrice, Material.DIAMOND, 1);
                // 셜커 상자의 변경된 상태를 메타데이터에 저장하고, 아이템에 다시 적용합니다.
                bsm.setBlockState(shulker);
                shulkerItem.setItemMeta(bsm);
                if (remainingPrice <= 0) return;
            }
        }

        // 3. 인벤토리의 다이아몬드 블록 차감
        remainingPrice = consumeFromInventory(player.getInventory(), remainingPrice, Material.DIAMOND_BLOCK, DIAMOND_BLOCK_VALUE);
        if (remainingPrice <= 0) return;

        // 4. 셜커 상자 내부의 다이아몬드 블록 차감
        for (ItemStack shulkerItem : shulkerBoxes) {
            BlockStateMeta bsm = (BlockStateMeta) shulkerItem.getItemMeta();
            if (bsm.getBlockState() instanceof ShulkerBox shulker) {
                remainingPrice = consumeFromInventory(shulker.getInventory(), remainingPrice, Material.DIAMOND_BLOCK, DIAMOND_BLOCK_VALUE);
                // 셜커 상자의 변경된 상태를 메타데이터에 저장하고, 아이템에 다시 적용합니다.
                bsm.setBlockState(shulker);
                shulkerItem.setItemMeta(bsm);
                if (remainingPrice <= 0) return;
            }
        }
    }

    /**
     * 특정 인벤토리에서 특정 아이템을 지정된 가치만큼 차감하는 헬퍼 메소드
     */
    private static long consumeFromInventory(Inventory inventory, long remainingPrice, Material material, int valuePerItem) {
        ItemStack[] contents = inventory.getContents();
        for (int i = 0; i < contents.length; i++) {
            ItemStack item = contents[i];
            if (item == null || item.getType() != material) continue;

            long totalValueInStack = (long) item.getAmount() * valuePerItem;
            long valueToConsume = Math.min(remainingPrice, totalValueInStack);

            if (valueToConsume == totalValueInStack) {
                // 스택 전체를 소모
                inventory.setItem(i, null);
                remainingPrice -= totalValueInStack;
            } else {
                // 스택 일부를 소모
                long itemsToConsume = (valueToConsume + valuePerItem - 1) / valuePerItem; // 올림 계산
                long consumedValue = itemsToConsume * valuePerItem;

                item.setAmount(item.getAmount() - (int) itemsToConsume);
                remainingPrice -= consumedValue;

                // 거스름돈(다이아몬드) 반환
                long change = consumedValue - valueToConsume;
                if (change > 0) {
                    inventory.addItem(new ItemStack(Material.DIAMOND, (int) change));
                }
            }

            if (remainingPrice <= 0) {
                // 거스름돈(다이아몬드 블록) 반환
                if (remainingPrice < 0) {
                    long change = -remainingPrice;
                    long changeBlocks = change / DIAMOND_BLOCK_VALUE;
                    long changeDiamonds = change % DIAMOND_BLOCK_VALUE;
                    if (changeBlocks > 0) inventory.addItem(new ItemStack(Material.DIAMOND_BLOCK, (int) changeBlocks));
                    if (changeDiamonds > 0) inventory.addItem(new ItemStack(Material.DIAMOND, (int) changeDiamonds));
                }
                return 0;
            }
        }
        return remainingPrice;
    }
}