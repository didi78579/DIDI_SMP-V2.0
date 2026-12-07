package cjs.DIDI_SMP.gui;

import cjs.DIDI_SMP.DIDI_SMP;
import io.papermc.paper.event.player.AsyncChatEvent;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

/**
 * 관리자 GUI 에서 이름 등을 채팅으로 입력받기 위한 도우미.
 * 입력값은 메인 스레드에서 콜백으로 전달되며, '취소' 를 입력하면 null 이 전달됩니다.
 */
public class ChatInput implements Listener {

    private static final Map<UUID, Consumer<String>> pending = new ConcurrentHashMap<>();

    public static void ask(Player player, String prompt, Consumer<String> callback) {
        pending.put(player.getUniqueId(), callback);
        player.closeInventory();
        player.sendMessage(prompt);
        player.sendMessage("§7('취소' 를 입력하면 취소됩니다.)");
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onChat(AsyncChatEvent event) {
        Consumer<String> callback = pending.remove(event.getPlayer().getUniqueId());
        if (callback == null) return;

        event.setCancelled(true);
        String text = PlainTextComponentSerializer.plainText().serialize(event.message()).trim();
        String result = (text.isEmpty() || text.equalsIgnoreCase("취소") || text.equalsIgnoreCase("cancel")) ? null : text;
        Bukkit.getScheduler().runTask(DIDI_SMP.getInstance(), () -> {
            if (result == null) event.getPlayer().sendMessage("§7입력을 취소했습니다.");
            callback.accept(result);
        });
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        pending.remove(event.getPlayer().getUniqueId());
    }
}
