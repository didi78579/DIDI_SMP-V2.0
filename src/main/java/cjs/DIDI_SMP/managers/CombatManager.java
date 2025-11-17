package cjs.DIDI_SMP.managers;

import cjs.DIDI_SMP.DIDI_SMP;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.boss.BarColor;
import org.bukkit.boss.BarStyle;
import org.bukkit.boss.BossBar;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class CombatManager {

    private final DIDI_SMP plugin;
    private final TeamManager teamManager;
    private final Map<UUID, BukkitTask> combatTasks = new HashMap<>();
    private final Map<UUID, BossBar> combatBossBars = new HashMap<>();
    private static final long COMBAT_TIME_SECONDS = 60L; // 컴뱃 시간 1분 (60초)

    public CombatManager(DIDI_SMP plugin, TeamManager teamManager) {
        this.plugin = plugin;
        this.teamManager = teamManager;
    }

    /**
     * 플레이어를 컴뱃 상태로 만듭니다.
     * 이미 컴뱃 상태라면 타이머를 초기화합니다.
     * @param player 컴뱃 상태로 만들 플레이어
     */
    public void setCombat(Player player) {
        UUID playerUUID = player.getUniqueId();

        // 이미 컴뱃 상태이면 기존 타이머 작업을 취소합니다.
        if (combatTasks.containsKey(playerUUID)) {
            combatTasks.get(playerUUID).cancel();
        }

        BossBar bossBar = combatBossBars.get(playerUUID);
        // 컴뱃 상태가 아니었다면, 새로운 보스바를 생성하고 시작 메시지를 보냅니다.
        if (bossBar == null) {
            bossBar = Bukkit.createBossBar(
                    "§c§l전투중",
                    BarColor.RED,
                    BarStyle.SOLID
            );
            bossBar.addPlayer(player);
            combatBossBars.put(playerUUID, bossBar);
            // 전투 상태에 처음 돌입할 때, 폭죽에 1분의 쿨타임을 적용합니다.
            player.setCooldown(Material.FIREWORK_ROCKET, (int) (COMBAT_TIME_SECONDS * 20));
            player.sendMessage("§c컴뱃 상태가 되었습니다! " + COMBAT_TIME_SECONDS + "초간 지속됩니다.");
        }

        final BossBar finalBossBar = bossBar;
        final long combatEndTime = System.currentTimeMillis() + (COMBAT_TIME_SECONDS * 1000);

        // 1초마다 보스바를 갱신하는 새로운 타이머 작업을 시작합니다.
        BukkitTask task = new BukkitRunnable() {
            @Override
            public void run() {
                long remainingMillis = combatEndTime - System.currentTimeMillis();
                if (remainingMillis <= 0 || !player.isOnline()) {
                    // 시간이 다 되거나 플레이어가 오프라인이면 컴뱃 해제
                    removeCombat(player);
                    if (player.isOnline()) {
                        player.sendMessage("§a컴뱃 상태가 해제되었습니다.");
                    }
                    this.cancel();
                    return;
                }

                double progress = (double) remainingMillis / (COMBAT_TIME_SECONDS * 1000);
                finalBossBar.setProgress(Math.max(0.0, Math.min(1.0, progress)));

                double remainingSeconds = remainingMillis / 1000.0;
                String formattedTime = String.format("%04.1f", remainingSeconds); // 59.9, 09.9, 01.0 형식으로 포맷
                finalBossBar.setTitle("§c§l전투중 §f- §e" + formattedTime + "초");
            }
        }.runTaskTimer(plugin, 0L, 2L); // 0.1초(2틱) 간격으로 반복하여 부드러운 업데이트

        combatTasks.put(playerUUID, task);
    }

    /**
     * 플레이어의 컴뱃 상태를 해제합니다.
     * @param player 컴뱃 상태를 해제할 플레이어
     */
    public void removeCombat(Player player) {
        UUID playerUUID = player.getUniqueId();
        if (combatTasks.containsKey(playerUUID)) {
            combatTasks.get(playerUUID).cancel();
            combatTasks.remove(playerUUID);
        }
        if (combatBossBars.containsKey(playerUUID)) {
            combatBossBars.get(playerUUID).removeAll();
            combatBossBars.remove(playerUUID);
        }
    }

    /**
     * 플레이어가 현재 컴뱃 상태인지 확인합니다.
     * @param player 확인할 플레이어
     * @return 컴뱃 상태이면 true, 아니면 false
     */
    public boolean isCombat(Player player) {
        return combatTasks.containsKey(player.getUniqueId());
    }

    /**
     * 팀 관리를 위한 TeamManager 객체를 반환합니다.
     * @return TeamManager 인스턴스
     */
    public TeamManager getTeamManager() {
        return teamManager;
    }
}