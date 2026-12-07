package cjs.DIDI_SMP.listeners;

import cjs.DIDI_SMP.managers.TeamManager;
import io.papermc.paper.event.player.AsyncChatEvent;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.event.player.PlayerJoinEvent;

public class TeamListener implements Listener {

    private final TeamManager teamManager;

    public TeamListener(TeamManager teamManager) {
        this.teamManager = teamManager;
    }

    @EventHandler
    public void onInventoryOpen(InventoryOpenEvent event) {
        if (!(event.getPlayer() instanceof Player player)) {
            return;
        }

        Component viewTitle = event.getView().title();
        String plainTitle = PlainTextComponentSerializer.plainText().serialize(viewTitle);

        if (plainTitle.startsWith("팀 스토리지 - ")) {
            String inventoryTeamName = plainTitle.substring("팀 스토리지 - ".length());
            String playerTeamName = teamManager.getTeam(player);

            if (playerTeamName == null || !playerTeamName.equals(inventoryTeamName)) {
                event.setCancelled(true);
                player.sendMessage(Component.text("자신이 속한 팀의 스토리지만 열 수 있습니다.", NamedTextColor.RED));
            }
        }
    }

    @EventHandler
    public void onPlayerJoin(PlayerJoinEvent event) {
        teamManager.updatePlayerDisplayName(event.getPlayer());
    }

    @EventHandler
    public void onPlayerChat(AsyncChatEvent event) {
        Player player = event.getPlayer();
        event.renderer((source, sourceDisplayName, message, viewer) ->
                sourceDisplayName.append(Component.text(": ").append(message))
        );
    }
}
