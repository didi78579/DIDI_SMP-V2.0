package cjs.DIDI_SMP.commands;

import cjs.DIDI_SMP.managers.TpaManager;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.command.*;
import org.bukkit.command.CommandExecutor;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

public class TpaCommands implements CommandExecutor, TabCompleter {

    private final TpaManager tpaManager;

    public TpaCommands(TpaManager tpaManager) {
        this.tpaManager = tpaManager;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage(Component.text("플레이어만 사용할 수 있는 명령어입니다.", NamedTextColor.RED));
            return true;
        }

        switch (command.getName().toLowerCase()) {
            case "tpa" -> handleTpa(player, args);
            case "tpaccept" -> handleTpAccept(player);
            case "tpdeny" -> handleTpDeny(player);
        }

        return true;
    }

    private void handleTpa(Player requester, String[] args) {
        if (args.length == 0) {
            requester.sendMessage(Component.text("사용법: /tpa <플레이어>", NamedTextColor.RED));
            return;
        }

        Player target = Bukkit.getPlayer(args[0]);
        if (target == null || !target.isOnline()) {
            requester.sendMessage(Component.text("플레이어를 찾을 수 없거나 온라인 상태가 아닙니다.", NamedTextColor.RED));
            return;
        }

        if (requester.equals(target)) {
            requester.sendMessage(Component.text("자기 자신에게 요청을 보낼 수 없습니다.", NamedTextColor.RED));
            return;
        }

        tpaManager.addRequest(requester, target);
        requester.sendMessage(Component.text(target.getName() + "님에게 이동 요청을 보냈습니다.", NamedTextColor.GREEN));

        Component acceptComponent = Component.text("[수락]")
                .color(NamedTextColor.GREEN)
                .decorate(TextDecoration.BOLD)
                .clickEvent(ClickEvent.runCommand("/tpaccept"));

        Component denyComponent = Component.text("[거절]")
                .color(NamedTextColor.RED)
                .decorate(TextDecoration.BOLD)
                .clickEvent(ClickEvent.runCommand("/tpdeny"));

        target.sendMessage(Component.text(requester.getName() + "님이 당신에게 이동 요청을 보냈습니다.", NamedTextColor.YELLOW)
                .append(Component.text(" "))
                .append(acceptComponent)
                .append(Component.text(" "))
                .append(denyComponent));
    }

    private void handleTpAccept(Player target) {
        UUID requesterUUID = tpaManager.getRequest(target.getUniqueId());
        if (requesterUUID == null) {
            target.sendMessage(Component.text("수락할 이동 요청이 없습니다.", NamedTextColor.RED));
            return;
        }

        Player requester = Bukkit.getPlayer(requesterUUID);
        if (requester != null && requester.isOnline()) {
            requester.teleport(target.getLocation());
            requester.sendMessage(Component.text(target.getName() + "님이 요청을 수락했습니다.", NamedTextColor.GREEN));
            target.sendMessage(Component.text(requester.getName() + "님의 요청을 수락했습니다.", NamedTextColor.GREEN));
        } else {
            target.sendMessage(Component.text("요청한 플레이어가 오프라인 상태입니다.", NamedTextColor.RED));
        }
    }

    private void handleTpDeny(Player target) {
        // TpaManager.getRequest()는 요청을 제거하므로, 거절 시에도 호출해야 합니다.
        UUID requesterUUID = tpaManager.getRequest(target.getUniqueId());
        if (requesterUUID == null) {
            target.sendMessage(Component.text("거절할 이동 요청이 없습니다.", NamedTextColor.RED));
            return;
        }

        Player requester = Bukkit.getPlayer(requesterUUID);
        if (requester != null && requester.isOnline()) {
            requester.sendMessage(Component.text(target.getName() + "님이 요청을 거절했습니다.", NamedTextColor.RED));
        }
        target.sendMessage(Component.text("요청을 거절했습니다.", NamedTextColor.YELLOW));
    }

    @Override
    public @Nullable List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (command.getName().equalsIgnoreCase("tpa") && args.length == 1) {
            if (sender instanceof Player player) {
                // 온라인 플레이어 목록을 가져와서, 자기 자신을 제외하고, 현재 입력값으로 시작하는 닉네임만 필터링
                return Bukkit.getOnlinePlayers().stream()
                        .map(Player::getName)
                        .filter(name -> !name.equals(player.getName()))
                        .filter(name -> name.toLowerCase().startsWith(args[0].toLowerCase()))
                        .collect(Collectors.toList());
            }
        }
        // 그 외의 경우 (tpaccept, tpdeny 또는 /tpa 이후의 인자)에는 자동완성 목록을 보여주지 않음
        return new ArrayList<>();
    }
}