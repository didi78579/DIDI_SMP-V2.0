package cjs.DIDI_SMP.managers;

import cjs.DIDI_SMP.DIDI_SMP;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.Component;

import java.io.File;
import java.io.IOException;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.Optional;
import java.util.UUID;

public class TeamManager {

    // 팀 이름, 팀원 UUID 목록
    private final Map<String, Set<UUID>> teams = new HashMap<>();
    // 플레이어 UUID, 속한 팀 이름
    private final Map<UUID, String> playerTeams = new HashMap<>();
    // 팀 이름, 리더 UUID
    private final Map<String, UUID> teamLeaders = new HashMap<>();
    // 초대받은 플레이어 UUID, 초대받은 팀 이름
    private final Map<UUID, String> teamInvites = new HashMap<>();
    // 팀 이름, 팀 색상
    private final Map<String, TextColor> teamColors = new HashMap<>();
    // 팀 이름, 팀 창고 인벤토리
    private final Map<String, Inventory> teamWarehouses = new HashMap<>();

    private final File warehouseFolder;

    public TeamManager() {
        this.warehouseFolder = new File(DIDI_SMP.getInstance().getDataFolder(), "warehouses");
        if (!warehouseFolder.exists()) warehouseFolder.mkdirs();
    }

    /**
     * 새로운 팀을 생성합니다.
     * @param leader 팀 리더
     * @param teamName 팀 이름
     * @return 생성 성공 시 true, 실패 시 false
     */
    public boolean createTeam(Player leader, String teamName, TextColor color) {
        // 이미 존재하는 팀 이름이거나 플레이어가 이미 다른 팀에 속해 있으면 생성 불가
        if (teams.containsKey(teamName) || playerTeams.containsKey(leader.getUniqueId())) {
            return false;
        }
        Set<UUID> members = new HashSet<>();
        members.add(leader.getUniqueId());
        teams.put(teamName, members);
        teamColors.put(teamName, color);
        playerTeams.put(leader.getUniqueId(), teamName);
        teamLeaders.put(teamName, leader.getUniqueId());

        // 팀 생성 시 새로운 창고 인벤토리 생성 또는 로드
        loadWarehouse(teamName);
        if (!teamWarehouses.containsKey(teamName)) {
            Inventory warehouse = Bukkit.createInventory(null, 54, Component.text("팀 스토리지 - " + teamName));
            teamWarehouses.put(teamName, warehouse);
        }
        return true;
    }

    /**
     * 팀을 해체합니다.
     * @param teamName 해체할 팀 이름
     * @param dropLocation 아이템을 드랍할 위치
     */
    public void disbandTeam(String teamName, Location dropLocation) {
        Set<UUID> members = teams.get(teamName);

        // 팀 해체 알림
        if (members != null) {
            Component disbandMessage = Component.text("[팀] ", NamedTextColor.AQUA).append(Component.text("당신이 속한 '" + teamName + "' 팀이 해체되었습니다.", NamedTextColor.RED));
            members.forEach(memberId -> Optional.ofNullable(Bukkit.getPlayer(memberId)).ifPresent(p -> p.sendMessage(disbandMessage)));
        }

        // 창고 아이템 드랍
        Inventory warehouse = teamWarehouses.get(teamName);
        if (warehouse != null && dropLocation != null) {
            for (ItemStack item : warehouse.getContents()) {
                if (item != null && item.getType() != Material.AIR) {
                    dropLocation.getWorld().dropItemNaturally(dropLocation, item);
                }
            }
        }

        teams.remove(teamName);
        teamLeaders.remove(teamName);
        teamColors.remove(teamName);
        teamWarehouses.remove(teamName);
        if (members != null) {
            for (UUID memberId : members) {
                resetPlayerDisplayName(memberId);
                playerTeams.remove(memberId);
            }
        }

        // 창고 데이터 파일 삭제
        File warehouseFile = new File(warehouseFolder, teamName + ".yml");
        if (warehouseFile.exists()) {
            warehouseFile.delete();
        }
    }

    /**
     * 플레이어를 팀에 추가합니다.
     * @param player 추가할 플레이어
     * @param teamName 대상 팀 이름
     */
    public void addPlayerToTeam(Player player, String teamName) {
        teams.get(teamName).add(player.getUniqueId());
        playerTeams.put(player.getUniqueId(), teamName);
        updatePlayerDisplayName(player);
    }

    /**
     * 플레이어를 현재 속한 팀에서 제거(탈퇴)합니다.
     * @param player 팀을 나갈 플레이어
     */
    public void removePlayerFromTeam(Player player) {
        resetPlayerDisplayName(player.getUniqueId());
        String teamName = playerTeams.remove(player.getUniqueId());
        if (teamName != null) {
            Set<UUID> members = teams.get(teamName);
            if (members != null) {
                members.remove(player.getUniqueId());
                // 만약 리더가 팀을 나가면 팀은 자동으로 해체됩니다.
                if (isLeader(player, teamName) && player.isOnline()) {
                    disbandTeam(teamName, player.getLocation());
                }
                // 마지막 팀원이 나가면 팀 해체
                else if (members.isEmpty()) {
                    disbandTeam(teamName, null); // 마지막 팀원이 오프라인일 수 있으므로 위치 없이 호출
                }
            }
        }
    }

    /**
     * 두 플레이어가 같은 팀인지 확인합니다.
     * @return 같은 팀이면 true
     */
    public boolean areInSameTeam(Player p1, Player p2) {
        String team1 = getTeam(p1);
        String team2 = getTeam(p2);
        return team1 != null && team1.equals(team2);
    }

    /**
     * 플레이어가 속한 팀의 이름을 가져옵니다.
     * @return 팀 이름, 없으면 null
     */
    public String getTeam(Player player) {
        return playerTeams.get(player.getUniqueId());
    }

    /**
     * 플레이어가 특정 팀의 리더인지 확인합니다.
     * @return 리더이면 true
     */
    public boolean isLeader(Player player, String teamName) {
        if (teamName == null) return false;
        return player.getUniqueId().equals(teamLeaders.get(teamName));
    }

    /**
     * 플레이어를 특정 팀에 초대합니다.
     * @param target 초대할 플레이어
     * @param teamName 초대하는 팀 이름
     */
    public void addInvite(Player target, String teamName) {
        teamInvites.put(target.getUniqueId(), teamName);
        // 60초 후에 초대 자동 만료
        Bukkit.getScheduler().runTaskLater(DIDI_SMP.getInstance(), () -> teamInvites.remove(target.getUniqueId()), 20L * 60);
    }

    /**
     * 플레이어가 받은 초대를 확인하고 사용(제거)합니다.
     * @param target 초대받은 플레이어
     * @return 초대받은 팀 이름, 없으면 null
     */
    public String acceptInvite(Player target) {
        return teamInvites.remove(target.getUniqueId());
    }

    public boolean isTeamExists(String teamName) {
        return teams.containsKey(teamName);
    }

    /**
     * 팀의 색상을 가져옵니다.
     * @param teamName 팀 이름
     * @return 팀 색상, 없으면 회색
     */
    public TextColor getTeamColor(String teamName) {
        return teamColors.getOrDefault(teamName, NamedTextColor.GRAY);
    }

    /**
     * 플레이어의 닉네임에 팀 접두사를 업데이트합니다.
     * @param player 대상 플레이어
     */
    public void updatePlayerDisplayName(Player player) {
        String teamName = getTeam(player);
        if (teamName == null) return;
        TextColor color = teamColors.getOrDefault(teamName, NamedTextColor.GRAY);
        player.displayName(Component.text("[" + teamName + "] ", color).append(player.name()));
    }

    /**
     * 플레이어의 닉네임에서 팀 접두사를 제거합니다.
     * @param playerUuid 대상 플레이어의 UUID
     */
    private void resetPlayerDisplayName(UUID playerUuid) {
        Player player = Bukkit.getPlayer(playerUuid);
        if (player != null) {
            player.displayName(Component.text(player.getName()));
        }
    }

    /**
     * 팀의 창고 인벤토리를 가져옵니다.
     * @param teamName 팀 이름
     * @return 팀 창고 인벤토리, 없으면 null
     */
    public Inventory getWarehouse(String teamName) {
        // 창고가 메모리에 없으면 파일에서 로드 시도
        if (!teamWarehouses.containsKey(teamName)) {
            loadWarehouse(teamName);
        }
        return teamWarehouses.get(teamName);
    }

    /**
     * 모든 팀 창고의 데이터를 파일에 저장합니다.
     */
    public void saveAllWarehouses() {
        for (String teamName : teamWarehouses.keySet()) {
            saveWarehouse(teamName);
        }
    }

    /**
     * 특정 팀의 창고를 파일에 저장합니다.
     * @param teamName 저장할 팀 이름
     */
    public void saveWarehouse(String teamName) {
        Inventory warehouse = teamWarehouses.get(teamName);
        if (warehouse == null) return;

        File warehouseFile = new File(warehouseFolder, teamName + ".yml");
        FileConfiguration config = YamlConfiguration.loadConfiguration(warehouseFile);
        config.set("inventory.contents", warehouse.getContents());
        try {
            config.save(warehouseFile);
        } catch (IOException e) {
            DIDI_SMP.getInstance().getLogger().severe("팀 창고를 저장할 수 없습니다: " + teamName);
        }
    }

    /**
     * 파일에서 특정 팀 창고 데이터를 불러옵니다.
     * @param teamName 불러올 팀 이름
     */
    private void loadWarehouse(String teamName) {
        File warehouseFile = new File(warehouseFolder, teamName + ".yml");
        if (!warehouseFile.exists()) return;

        FileConfiguration config = YamlConfiguration.loadConfiguration(warehouseFile);
        List<?> list = config.getList("inventory.contents");

        if (list != null) {
            Inventory warehouse = Bukkit.createInventory(null, 54, Component.text("팀 스토리지 - " + teamName));
            warehouse.setContents(list.toArray(new ItemStack[0]));
            teamWarehouses.put(teamName, warehouse);
        }
    }

    /**
     * 특정 팀의 모든 온라인 멤버에게 메시지를 보냅니다.
     * @param teamName 대상 팀
     * @param message 보낼 메시지
     */
    public void broadcastToTeam(String teamName, Component message) {
        Set<UUID> members = teams.get(teamName);
        if (members == null) return;

        for (UUID memberId : members) {
            Optional.ofNullable(Bukkit.getPlayer(memberId)).ifPresent(p -> p.sendMessage(message));
        }
    }
}