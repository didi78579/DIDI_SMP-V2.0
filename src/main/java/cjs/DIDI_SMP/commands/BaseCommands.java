package cjs.DIDI_SMP.commands;

import cjs.DIDI_SMP.DIDI_SMP;
import cjs.DIDI_SMP.managers.TeamManager;
import cjs.DIDI_SMP.managers.BaseManager;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Location;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

public class BaseCommands implements CommandExecutor, TabCompleter {

    private final BaseManager baseManager;
    private final TeamManager teamManager;
    private static final int TELEPORT_DELAY_SECONDS = 3; // 베이스 이동 시 딜레이 (초)

    public BaseCommands(BaseManager baseManager, TeamManager teamManager) {
        this.baseManager = baseManager;
        this.teamManager = teamManager;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage(Component.text("플레이어만 사용할 수 있는 명령어입니다.", NamedTextColor.RED));
            return true;
        }

        // 입력된 명령어에 따라 적절한 메소드 호출
        switch (command.getName().toLowerCase()) {
            case "setbase" -> handleSetBase(player, args);
            case "base" -> handleBase(player, args);
            case "delbase" -> handleDelBase(player, args);
        }

        return true;
    }

    // /setbase <이름> 명령어 처리
    private void handleSetBase(Player player, String[] args) {
        String teamName = teamManager.getTeam(player);
        if (teamName == null) {
            player.sendMessage(Component.text("팀에 속해있지 않습니다.", NamedTextColor.RED));
            return;
        }
        if (!teamManager.isLeader(player, teamName)) {
            player.sendMessage(Component.text("팀 베이스는 팀장만 설정할 수 있습니다.", NamedTextColor.RED));
            return;
        }

        baseManager.setBase(teamName, player.getLocation());
        player.sendMessage(Component.text("현재 위치를 팀 베이스로 설정했습니다.", NamedTextColor.GREEN));
    }

    // /base [이름] 명령어 처리
    private void handleBase(Player player, String[] args) {
        String teamName = teamManager.getTeam(player);
        if (teamName == null) {
            player.sendMessage(Component.text("팀에 속해있지 않습니다.", NamedTextColor.RED));
            return;
        }
        Location baseLocation = baseManager.getBase(teamName);
        if (baseLocation == null) {
            player.sendMessage(Component.text("팀 베이스가 설정되지 않았습니다.", NamedTextColor.RED));
            return;
        }

        player.sendMessage(Component.text(TELEPORT_DELAY_SECONDS + "초 후 팀 베이스로 이동합니다. 움직이지 마세요.", NamedTextColor.YELLOW));

        // 텔레포트 딜레이 구현
        new BukkitRunnable() {
            final Location originalLocation = player.getLocation();
            int countdown = TELEPORT_DELAY_SECONDS;

            @Override
            public void run() {
                // 1블록 이상 움직이면 취소
                if (player.getLocation().distanceSquared(originalLocation) > 1) {
                    player.sendMessage(Component.text("움직여서 이동이 취소되었습니다.", NamedTextColor.RED));
                    this.cancel();
                    return;
                }
                // 카운트다운 후 텔레포트
                if (countdown-- <= 0) {
                    player.teleport(baseLocation);
                    player.sendMessage(Component.text("팀 베이스로 이동했습니다.", NamedTextColor.GREEN));
                    this.cancel();
                }
            }
        }.runTaskTimer(DIDI_SMP.getInstance(), 0L, 20L); // 0초 딜레이로 시작, 1초(20틱)마다 반복
    }

    // /delbase <이름> 명령어 처리
    private void handleDelBase(Player player, String[] args) {
        String teamName = teamManager.getTeam(player);
        if (teamName == null) {
            player.sendMessage(Component.text("팀에 속해있지 않습니다.", NamedTextColor.RED));
            return;
        }
        if (!teamManager.isLeader(player, teamName)) {
            player.sendMessage(Component.text("팀 베이스는 팀장만 삭제할 수 있습니다.", NamedTextColor.RED));
            return;
        }

        if (baseManager.removeBase(teamName)) {
            player.sendMessage(Component.text("팀 베이스를 삭제했습니다.", NamedTextColor.GREEN));
        } else {
            player.sendMessage(Component.text("설정된 팀 베이스가 없습니다.", NamedTextColor.RED));
        }
    }

    @Override
    public @Nullable List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        // 베이스 관련 명령어는 더 이상 인자를 받지 않으므로 자동완성이 필요 없습니다.
        return new ArrayList<>();
    }
}