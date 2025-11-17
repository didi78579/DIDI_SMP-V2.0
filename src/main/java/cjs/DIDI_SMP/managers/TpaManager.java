package cjs.DIDI_SMP.managers;

import cjs.DIDI_SMP.DIDI_SMP;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class TpaManager {

    private final DIDI_SMP plugin;
    // Key: 요청받은 사람(Target), Value: 요청한 사람(Requester)
    private final Map<UUID, UUID> tpaRequests = new HashMap<>();

    public TpaManager(DIDI_SMP plugin) {
        this.plugin = plugin;
    }

    public void addRequest(Player requester, Player target) {
        tpaRequests.put(target.getUniqueId(), requester.getUniqueId());

        // 60초 후에 요청 자동 만료
        Bukkit.getScheduler().runTaskLater(plugin, () -> tpaRequests.remove(target.getUniqueId()), 20L * 60);
    }

    public UUID getRequest(UUID targetUUID) {
        return tpaRequests.remove(targetUUID);
    }
}