package cjs.DIDI_SMP.commands;

import cjs.DIDI_SMP.managers.TeamManager;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

public class TeamCommands implements CommandExecutor, TabCompleter {

    private final TeamManager teamManager;

    public TeamCommands(TeamManager teamManager) {
        this.teamManager = teamManager;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage(Component.text("플레이어만 사용할 수 있는 명령어입니다.", NamedTextColor.RED));
            return true;
        }

        if (command.getName().equalsIgnoreCase("ts")) {
            handleStorage(player);
            return true;
        }

        if (args.length == 0) {
            sendHelpMessage(player);
            return true;
        }

        switch (args[0].toLowerCase()) {
            case "create" -> handleCreate(player, args);
            case "invite" -> handleInvite(player, args);
            case "join" -> handleJoin(player, args);
            case "leave" -> handleLeave(player);
            case "disband" -> handleDisband(player);
            case "storage" -> handleStorage(player);
            case "_create_confirm" -> handleCreateConfirm(player, args); // 내부 전용 명령어
            default -> sendHelpMessage(player);
        }

        return true;
    }

    private void handleCreate(Player player, String[] args) {
        if (args.length < 2) {
            player.sendMessage(Component.text("사용법: /team create <팀이름>", NamedTextColor.RED));
            return;
        }
        if (teamManager.getTeam(player) != null) {
            player.sendMessage(Component.text("이미 다른 팀에 속해 있습니다.", NamedTextColor.RED));
            return;
        }

        String teamName = args[1];
        if (teamManager.isTeamExists(teamName)) {
            player.sendMessage(Component.text("이미 존재하는 팀 이름입니다.", NamedTextColor.RED));
            return;
        }

        player.sendMessage(Component.text("§a팀 §f[" + teamName + "]§a의 색상을 선택하세요:"));
        sendColorSelectionUI(player, teamName);
    }

    private void handleInvite(Player player, String[] args) {
        if (args.length < 2) {
            player.sendMessage(Component.text("사용법: /team invite <플레이어>", NamedTextColor.RED));
            return;
        }
        String teamName = teamManager.getTeam(player);
        if (teamName == null) {
            player.sendMessage(Component.text("팀에 속해있지 않습니다.", NamedTextColor.RED));
            return;
        }
        if (!teamManager.isLeader(player, teamName)) {
            player.sendMessage(Component.text("팀 리더만 플레이어를 초대할 수 있습니다.", NamedTextColor.RED));
            return;
        }
        Player target = Bukkit.getPlayer(args[1]);
        if (target == null || !target.isOnline()) {
            player.sendMessage(Component.text("초대할 플레이어를 찾을 수 없습니다.", NamedTextColor.RED));
            return;
        }
        if (teamManager.getTeam(target) != null) {
            player.sendMessage(Component.text("해당 플레이어는 이미 다른 팀에 속해 있습니다.", NamedTextColor.RED));
            return;
        }

        teamManager.addInvite(target, teamName);
        player.sendMessage(Component.text(target.getName() + "님을 팀에 초대했습니다.", NamedTextColor.GREEN));
        target.sendMessage(Component.text()
                .append(Component.text(player.getName(), NamedTextColor.YELLOW))
                .append(Component.text("님이 당신을 '", NamedTextColor.GRAY))
                .append(Component.text(teamName, teamManager.getTeamColor(teamName)))
                .append(Component.text("' 팀에 초대했습니다. 60초 내에 수락해주세요.", NamedTextColor.GRAY))
                .append(Component.text(" [/team join " + teamName + "]", NamedTextColor.GREEN)
                        .clickEvent(ClickEvent.runCommand("/team join " + teamName)))
        );
    }

    private void handleJoin(Player player, String[] args) {
        if (args.length < 2) {
            player.sendMessage(Component.text("사용법: /team join <팀이름>", NamedTextColor.RED));
            return;
        }
        if (teamManager.getTeam(player) != null) {
            player.sendMessage(Component.text("이미 다른 팀에 속해 있습니다.", NamedTextColor.RED));
            return;
        }
        String teamName = args[1];
        String invitedTeam = teamManager.acceptInvite(player);

        if (invitedTeam != null && invitedTeam.equalsIgnoreCase(teamName)) {
            teamManager.addPlayerToTeam(player, teamName);
            player.sendMessage(Component.text("'" + teamName + "' 팀에 가입했습니다.", NamedTextColor.GREEN));
            // 팀원들에게 새로운 멤버 가입 알림
            teamManager.broadcastToTeam(teamName, Component.text()
                    .append(Component.text("[팀] ", NamedTextColor.AQUA))
                    .append(player.displayName())
                    .append(Component.text(" 님이 팀에 가입했습니다.", NamedTextColor.YELLOW))
                    .build());
        } else {
            player.sendMessage(Component.text("'" + teamName + "' 팀에 초대받지 않았습니다.", NamedTextColor.RED));
        }
    }

    private void handleLeave(Player player) {
        String teamName = teamManager.getTeam(player);
        if (teamName == null) {
            player.sendMessage(Component.text("팀에 속해있지 않습니다.", NamedTextColor.RED));
            return;
        }
        teamManager.removePlayerFromTeam(player);
        player.sendMessage(Component.text("'" + teamName + "' 팀에서 탈퇴했습니다.", NamedTextColor.YELLOW));
    }

    private void handleDisband(Player player) {
        String teamName = teamManager.getTeam(player);
        if (teamName == null) {
            player.sendMessage(Component.text("팀에 속해있지 않습니다.", NamedTextColor.RED));
            return;
        }
        if (!teamManager.isLeader(player, teamName)) {
            player.sendMessage(Component.text("팀 리더만 팀을 해체할 수 있습니다.", NamedTextColor.RED));
            return;
        }
        teamManager.disbandTeam(teamName, player.getLocation());
        player.sendMessage(Component.text("'" + teamName + "' 팀을 해체했습니다.", NamedTextColor.RED));
        // 팀 해체는 모든 팀원에게 알려야 하므로, TeamManager에서 처리하는 것이 더 적합합니다.
        // TeamManager의 disbandTeam 메소드에서 이미 팀원 목록을 가져오므로,
        // 해당 메소드 내에서 메시지를 보내는 것이 효율적입니다.
        // (TeamManager 수정 사항 참고)
    }

    private void handleStorage(Player player) {
        String teamName = teamManager.getTeam(player);
        if (teamName == null) {
            player.sendMessage(Component.text("팀에 속해있지 않습니다.", NamedTextColor.RED));
            return;
        }
        Inventory warehouse = teamManager.getWarehouse(teamName);
        player.openInventory(warehouse);
    }

    private void handleCreateConfirm(Player player, String[] args) {
        if (args.length < 3) return; // 내부 명령어이므로 오류 메시지 없이 종료

        if (teamManager.getTeam(player) != null) {
            player.sendMessage(Component.text("이미 다른 팀에 속해 있습니다.", NamedTextColor.RED));
            return;
        }

        String teamName = args[1];
        TextColor color = NamedTextColor.NAMES.value(args[2].toLowerCase());

        if (color == null) {
            player.sendMessage(Component.text("§c잘못된 색상 코드입니다."));
            return;
        }

        if (teamManager.createTeam(player, teamName, color)) {
            player.sendMessage(Component.text()
                    .append(Component.text("팀 ", NamedTextColor.GREEN))
                    .append(Component.text("[" + teamName + "]", color))
                    .append(Component.text(" 이(가) 성공적으로 생성되었습니다!", NamedTextColor.GREEN)));
            teamManager.addPlayerToTeam(player, teamName); // 생성 후 바로 가입

        } else {
            player.sendMessage(Component.text("이미 존재하는 팀 이름이거나, 알 수 없는 오류가 발생했습니다.", NamedTextColor.RED));
        }
    }

    private void sendColorSelectionUI(Player player, String teamName) {
        Component firstRow = Component.empty();
        Component secondRow = Component.empty();

        NamedTextColor[] colors1 = {
                NamedTextColor.RED, NamedTextColor.GOLD, NamedTextColor.YELLOW, NamedTextColor.GREEN, NamedTextColor.AQUA,
                NamedTextColor.BLUE, NamedTextColor.LIGHT_PURPLE, NamedTextColor.WHITE
        };
        NamedTextColor[] colors2 = {
                NamedTextColor.DARK_RED, NamedTextColor.DARK_GREEN, NamedTextColor.DARK_BLUE, NamedTextColor.DARK_AQUA,
                NamedTextColor.DARK_PURPLE, NamedTextColor.DARK_GRAY, NamedTextColor.GRAY, NamedTextColor.BLACK
        };

        for (NamedTextColor color : colors1) {
            firstRow = firstRow.append(Component.text("■")
                    .color(color)
                    .clickEvent(ClickEvent.runCommand("/team _create_confirm " + teamName + " " + color))
                    .hoverEvent(HoverEvent.showText(Component.text(color.toString(), color)))
            ).append(Component.text(" "));
        }
        for (NamedTextColor color : colors2) {
            secondRow = secondRow.append(Component.text("■")
                    .color(color)
                    .clickEvent(ClickEvent.runCommand("/team _create_confirm " + teamName + " " + color))
                    .hoverEvent(HoverEvent.showText(Component.text(color.toString(), color)))
            ).append(Component.text(" "));
        }
        player.sendMessage(firstRow);
        player.sendMessage(secondRow);
    }

    private void sendHelpMessage(Player player) {
        player.sendMessage(Component.text("--- 팀 명령어 도움말 ---", NamedTextColor.AQUA));
        player.sendMessage(Component.text("/team create <이름> - 새로운 팀을 생성합니다.", NamedTextColor.GRAY));
        player.sendMessage(Component.text("/team invite <플레이어> - 팀에 플레이어를 초대합니다. (리더 전용)", NamedTextColor.GRAY));
        player.sendMessage(Component.text("/team join <팀이름> - 초대받은 팀에 가입합니다.", NamedTextColor.GRAY));
        player.sendMessage(Component.text("/team leave - 현재 속한 팀에서 나갑니다.", NamedTextColor.GRAY));
        player.sendMessage(Component.text("/team disband - 팀을 해체합니다. (리더 전용)", NamedTextColor.GRAY));
        player.sendMessage(Component.text("/team storage - 팀 스토리지를 엽니다.", NamedTextColor.GRAY));
    }

    @Override
    public @Nullable List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        // 첫 번째 인자: 하위 명령어 목록 추천
        if (args.length == 1) {
            return Arrays.asList("create", "invite", "join", "leave", "disband", "storage").stream()
                    .filter(s -> s.toLowerCase().startsWith(args[0].toLowerCase()))
                    .collect(Collectors.toList());
        }

        // 두 번째 인자: 하위 명령어에 따라 다른 목록 추천
        if (args.length == 2) {
            // /team invite <플레이어>
            if (args[0].equalsIgnoreCase("invite")) {
                if (sender instanceof Player player) {
                    return Bukkit.getOnlinePlayers().stream()
                            .map(Player::getName)
                            .filter(name -> !name.equals(player.getName()))
                            .filter(name -> name.toLowerCase().startsWith(args[1].toLowerCase()))
                            .collect(Collectors.toList());
                }
            }
        }
        return new ArrayList<>();
    }
}