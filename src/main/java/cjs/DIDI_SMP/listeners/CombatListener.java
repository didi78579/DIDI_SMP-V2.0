package cjs.DIDI_SMP.listeners;

import cjs.DIDI_SMP.managers.CombatManager;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.player.PlayerQuitEvent;

public class CombatListener implements Listener {

    private final CombatManager combatManager;

    public CombatListener(CombatManager combatManager) {
        this.combatManager = combatManager;
    }

    /**
     * 플레이어가 다른 엔티티에 의해 피해를 입는 이벤트를 처리합니다.
     */
    @EventHandler(priority = EventPriority.NORMAL, ignoreCancelled = true)
    public void onPlayerDamage(EntityDamageByEntityEvent event) {
        // 공격자와 피격자가 모두 플레이어인 경우에만 로직 실행
        if (event.getDamager() instanceof Player attacker && event.getEntity() instanceof Player victim) {

            // 팀원 간의 공격인지 확인
            if (combatManager.getTeamManager().areInSameTeam(attacker, victim)) {
                attacker.sendMessage("§c같은 팀원은 공격할 수 없습니다.");
                event.setCancelled(true); // 데미지 이벤트 취소
                return;
            }

            // 공격자와 피격자 모두 컴뱃 상태로 설정
            combatManager.setCombat(attacker);
            combatManager.setCombat(victim);
        }
    }

    /**
     * 플레이어가 서버에서 나가는 이벤트를 처리합니다.
     */
    @EventHandler
    public void onPlayerQuit(PlayerQuitEvent event) {
        Player player = event.getPlayer();
        // 플레이어가 컴뱃 상태 중에 접속을 종료했는지 확인
        if (combatManager.isCombat(player)) {
            player.setHealth(0.0); // 컴뱃 로깅 시 사망 처리
            combatManager.removeCombat(player); // 접속 종료 시 맵에서 제거
        }
    }
}