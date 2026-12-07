package cjs.DIDI_SMP.listeners;

import cjs.DIDI_SMP.managers.PackageManager;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

import java.util.HashMap;

public class PackageListener implements Listener {

    private final PackageManager packageManager;

    public PackageListener(PackageManager packageManager) {
        this.packageManager = packageManager;
    }

    @EventHandler
    public void onPackageSelection(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) return;
        if (!packageManager.isPlayerSelecting(player)) return;

        Inventory clickedInventory = event.getClickedInventory();
        if (clickedInventory == null) return;

        ItemStack clickedItem = event.getCurrentItem();

        // 아이템 선택 GUI(상단)에서의 클릭
        if (event.getView().getTopInventory().equals(clickedInventory)) {
            event.setCancelled(true);
            if (clickedItem == null || clickedItem.getType() == Material.AIR) return;

            // 수취 확인 버튼
            if (clickedItem.getType() == Material.GREEN_WOOL && event.getSlot() == PackageManager.CONFIRM_SLOT) {
            packageManager.completeSelection(player);
            return;
        }

        // 상단: 아이템 목록 -> 하단: 선택 공간으로 아이템 복사
        if (event.getRawSlot() < 45) { // 1~5번째 줄(0-44)의 아이템을 선택할 수 있도록 수정
            int amountToAdd = event.isShiftClick() ? clickedItem.getMaxStackSize() : 1;
            PackageManager.PackageSelectionState state = packageManager.getPlayerState(player); // PlayerPackageState -> PackageSelectionState
            if (state == null) return;

            // 담을 수 있는 최대 개수 제한 (패키지마다 설정 가능)
            int maxItems = state.getMaxItems();
            int currentCount = state.getCurrentItemCount();
            if (currentCount + amountToAdd > maxItems) {
                amountToAdd = maxItems - currentCount;
                player.sendMessage("§e[패키지] §7최대 " + maxItems + "개까지만 담을 수 있습니다.");
            }
            if (amountToAdd <= 0) return;

            ItemStack toAdd = clickedItem.clone();
            toAdd.setAmount(amountToAdd);

            // 플레이어 인벤토리로 아이템 추가
            HashMap<Integer, ItemStack> notFit = player.getInventory().addItem(toAdd);
            // 공간이 부족하여 넣지 못한 아이템이 있다면 메시지 표시
            if (!notFit.isEmpty()) {
                player.sendMessage("§c[패키지] §7인벤토리에 공간이 부족합니다.");
            }

            // 약간의 딜레이 후 카운트 업데이트
            Bukkit.getScheduler().runTaskLater(packageManager.getPlugin(), () -> packageManager.updateCount(player), 1L);
        }
        }
        // 플레이어 인벤토리(하단)에서의 클릭
        else {
            ItemStack currentItem = event.getCurrentItem();
            // 핫바의 장식용 유리나 빈 슬롯 클릭은 무시
            if (currentItem == null || currentItem.getType() == Material.AIR || currentItem.getType() == Material.GRAY_STAINED_GLASS_PANE) {
                event.setCancelled(true); // 장식용 유리는 움직일 수 없음
                return;
            }

            event.setCancelled(true); // 기본 동작(아이템 이동) 방지

            if (event.isShiftClick()) {
                // 쉬프트 클릭: 스택 전체 반환(제거)
                event.setCurrentItem(null);
            } else {
                // 일반 클릭: 1개씩 반환(감소)
                currentItem.setAmount(currentItem.getAmount() - 1);
            }

            Bukkit.getScheduler().runTaskLater(packageManager.getPlugin(), () -> packageManager.updateCount(player), 1L);
        }
    }

    @EventHandler
    public void onSelectionGUIClose(InventoryCloseEvent event) {
        if (!(event.getPlayer() instanceof Player player)) return;
        // 플레이어가 패키지 선택 중에 GUI를 닫았다면, 선택을 취소하고 인벤토리를 복원합니다.
        // 단, 아이템 선택 GUI를 닫았을 경우에만 해당됩니다.
        // 단, completeSelection 이나 cancelSelection 에 의해 정상적으로 닫히는 경우는 제외해야 합니다.
        // (예전에는 레드스톤 패키지 창만 확인해서, 다른 패키지는 창을 닫아도 취소되지 않는 문제가 있었습니다)
        if (packageManager.isPlayerSelecting(player) && event.getInventory().getHolder(false) instanceof PackageManager.SourceHolder) {
            // 약간의 딜레이를 주어 정상적인 종료인지 확인
            Bukkit.getScheduler().runTaskLater(packageManager.getPlugin(), () -> {
                if (packageManager.isPlayerSelecting(player)) {
                    packageManager.cancelSelection(player, "§c패키지 선택이 취소되었습니다.", true);
                }
            }, 1L);
        }
    }

    @EventHandler
    public void onPlayerQuitDuringSelection(PlayerQuitEvent event) {
        Player player = event.getPlayer();
        // 플레이어가 패키지 선택 중에 서버를 나가면, 선택을 취소하고 인벤토리를 복원합니다.
        if (packageManager.isPlayerSelecting(player)) {
            packageManager.cancelSelection(player, "로그아웃하여 패키지 선택이 취소되었습니다.", true);
        }
    }
}