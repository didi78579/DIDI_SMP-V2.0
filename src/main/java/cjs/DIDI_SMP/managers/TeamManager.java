package cjs.DIDI_SMP.managers;

import cjs.DIDI_SMP.DIDI_SMP;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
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
import java.util.*;
import java.util.stream.Collectors;

public class TeamManager {

    private final Map<String, Set<UUID>> teams = new HashMap<>();
    private final Map<UUID, String> playerTeams = new HashMap<>();
    private final Map<String, UUID> teamLeaders = new HashMap<>();
    private final Map<UUID, String> teamInvites = new HashMap<>();
    private final Map<String, TextColor> teamColors = new HashMap<>();
    private final Map<String, Inventory> teamWarehouses = new HashMap<>();

    private final File warehouseFolder;
    private final File teamsFile;
    private final FileConfiguration teamsConfig;

    public TeamManager() {
        File dataFolder = DIDI_SMP.getInstance().getDataFolder();
        if (!dataFolder.exists()) {
            dataFolder.mkdirs();
        }

        this.warehouseFolder = new File(dataFolder, "warehouses");
        if (!warehouseFolder.exists()) warehouseFolder.mkdirs();

        this.teamsFile = new File(dataFolder, "teams.yml");
        if (!teamsFile.exists()) {
            try {
                teamsFile.createNewFile();
            } catch (IOException e) {
                DIDI_SMP.getInstance().getLogger().severe("Could not create teams.yml!");
            }
        }
        this.teamsConfig = YamlConfiguration.loadConfiguration(teamsFile);
        loadTeams();

        // 플러그인 로드/리로드 시 온라인 상태인 모든 플레이어의 이름을 업데이트합니다.
        for (Player player : Bukkit.getOnlinePlayers()) {
            updatePlayerDisplayName(player);
        }
    }

    public boolean createTeam(Player leader, String teamName, TextColor color) {
        if (teams.containsKey(teamName) || playerTeams.containsKey(leader.getUniqueId())) {
            return false;
        }
        Set<UUID> members = new HashSet<>();
        members.add(leader.getUniqueId());
        teams.put(teamName, members);
        teamColors.put(teamName, color);
        playerTeams.put(leader.getUniqueId(), teamName);
        teamLeaders.put(teamName, leader.getUniqueId());

        loadWarehouse(teamName);
        if (!teamWarehouses.containsKey(teamName)) {
            Inventory warehouse = Bukkit.createInventory(null, 54, Component.text("팀 스토리지 - " + teamName));
            teamWarehouses.put(teamName, warehouse);
        }
        updatePlayerDisplayName(leader);
        saveTeams();
        return true;
    }

    public void disbandTeam(String teamName, Location dropLocation) {
        Set<UUID> members = teams.get(teamName);

        if (members != null) {
            Component disbandMessage = Component.text("[팀] ", NamedTextColor.AQUA).append(Component.text("당신이 속한 '" + teamName + "' 팀이 해체되었습니다.", NamedTextColor.RED));
            members.forEach(memberId -> Optional.ofNullable(Bukkit.getPlayer(memberId)).ifPresent(p -> p.sendMessage(disbandMessage)));
        }

        Inventory warehouse = teamWarehouses.get(teamName);
        if (warehouse != null && dropLocation != null) {
            for (ItemStack item : warehouse.getContents()) {
                if (item != null && item.getType() != Material.AIR) {
                    dropLocation.getWorld().dropItemNaturally(dropLocation, item);
                }
            }
        }

        if (members != null) {
            for (UUID memberId : members) {
                playerTeams.remove(memberId);
                resetPlayerDisplayName(memberId);
            }
        }
        teams.remove(teamName);
        teamLeaders.remove(teamName);
        teamColors.remove(teamName);
        teamWarehouses.remove(teamName);

        File warehouseFile = new File(warehouseFolder, teamName + ".yml");
        if (warehouseFile.exists()) {
            warehouseFile.delete();
        }
        saveTeams();
    }

    public void addPlayerToTeam(Player player, String teamName) {
        teams.get(teamName).add(player.getUniqueId());
        playerTeams.put(player.getUniqueId(), teamName);
        updatePlayerDisplayName(player);
        saveTeams();
    }

    public void removePlayerFromTeam(Player player) {
        String teamName = playerTeams.get(player.getUniqueId());
        if (teamName == null) return;

        playerTeams.remove(player.getUniqueId());
        resetPlayerDisplayName(player.getUniqueId());

        Set<UUID> members = teams.get(teamName);
        if (members != null) {
            members.remove(player.getUniqueId());
            if (isLeader(player, teamName) && player.isOnline()) {
                disbandTeam(teamName, player.getLocation());
            } else if (members.isEmpty()) {
                disbandTeam(teamName, null);
            }
        }
        saveTeams();
    }

    public boolean areInSameTeam(Player p1, Player p2) {
        String team1 = getTeam(p1);
        String team2 = getTeam(p2);
        return team1 != null && team1.equals(team2);
    }

    public String getTeam(Player player) {
        return playerTeams.get(player.getUniqueId());
    }

    public boolean isLeader(Player player, String teamName) {
        if (teamName == null) return false;
        return player.getUniqueId().equals(teamLeaders.get(teamName));
    }

    public void addInvite(Player target, String teamName) {
        teamInvites.put(target.getUniqueId(), teamName);
        Bukkit.getScheduler().runTaskLater(DIDI_SMP.getInstance(), () -> teamInvites.remove(target.getUniqueId()), 20L * 60);
    }

    public String acceptInvite(Player target) {
        return teamInvites.remove(target.getUniqueId());
    }

    public boolean isTeamExists(String teamName) {
        return teams.containsKey(teamName);
    }

    public TextColor getTeamColor(String teamName) {
        return teamColors.getOrDefault(teamName, NamedTextColor.GRAY);
    }

    public void updatePlayerDisplayName(Player player) {
        String teamName = getTeam(player);
        if (teamName == null) {
            resetPlayerDisplayName(player.getUniqueId());
            return;
        }
        TextColor color = getTeamColor(teamName);
        Component teamPrefix = Component.text("[", NamedTextColor.GRAY)
                .append(Component.text(teamName, color))
                .append(Component.text("] ", NamedTextColor.GRAY));

        player.displayName(teamPrefix.append(Component.text(player.getName())));
        player.playerListName(teamPrefix.append(Component.text(player.getName())));
    }

    private void resetPlayerDisplayName(UUID playerUuid) {
        Player player = Bukkit.getPlayer(playerUuid);
        if (player != null) {
            player.displayName(Component.text(player.getName()));
            player.playerListName(Component.text(player.getName()));
        }
    }

    public Inventory getWarehouse(String teamName) {
        if (!teamWarehouses.containsKey(teamName)) {
            loadWarehouse(teamName);
        }
        return teamWarehouses.get(teamName);
    }

    public void saveAllWarehouses() {
        for (String teamName : teamWarehouses.keySet()) {
            saveWarehouse(teamName);
        }
    }

    public void saveWarehouse(String teamName) {
        Inventory warehouse = teamWarehouses.get(teamName);
        if (warehouse == null) return;

        File warehouseFile = new File(warehouseFolder, teamName + ".yml");
        FileConfiguration config = YamlConfiguration.loadConfiguration(warehouseFile);
        config.set("inventory.contents", warehouse.getContents());
        try {
            config.save(warehouseFile);
        } catch (IOException e) {
            DIDI_SMP.getInstance().getLogger().severe("Could not save warehouse for team: " + teamName);
        }
    }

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

    public void saveTeams() {
        teamsConfig.set("teams", null);
        for (String teamName : teams.keySet()) {
            String path = "teams." + teamName;
            teamsConfig.set(path + ".leader", teamLeaders.get(teamName).toString());
            List<String> memberUuids = teams.get(teamName).stream().map(UUID::toString).collect(Collectors.toList());
            teamsConfig.set(path + ".members", memberUuids);
            teamsConfig.set(path + ".color", teamColors.get(teamName).asHexString());
        }
        try {
            teamsConfig.save(teamsFile);
        } catch (IOException e) {
            DIDI_SMP.getInstance().getLogger().severe("Could not save teams.yml!");
        }
    }

    private void loadTeams() {
        ConfigurationSection teamsSection = teamsConfig.getConfigurationSection("teams");
        if (teamsSection == null) return;

        for (String teamName : teamsSection.getKeys(false)) {
            try {
                UUID leaderUuid = UUID.fromString(Objects.requireNonNull(teamsSection.getString(teamName + ".leader"), "Leader UUID cannot be null"));
                List<String> memberUuidsAsStrings = teamsSection.getStringList(teamName + ".members");
                TextColor color = TextColor.fromHexString(Objects.requireNonNull(teamsSection.getString(teamName + ".color"), "Color cannot be null"));

                Set<UUID> members = new HashSet<>();
                for (String uuidString : memberUuidsAsStrings) {
                    UUID memberUuid = UUID.fromString(uuidString);
                    members.add(memberUuid);
                    playerTeams.put(memberUuid, teamName);
                }

                teams.put(teamName, members);
                teamLeaders.put(teamName, leaderUuid);
                teamColors.put(teamName, color);
                loadWarehouse(teamName);
            } catch (Exception e) {
                DIDI_SMP.getInstance().getLogger().warning("Failed to load team: " + teamName + ". Error: " + e.getMessage());
            }
        }
    }

    public void broadcastToTeam(String teamName, Component message) {
        Set<UUID> members = teams.get(teamName);
        if (members == null) return;

        for (UUID memberId : members) {
            Optional.ofNullable(Bukkit.getPlayer(memberId)).ifPresent(p -> p.sendMessage(message));
        }
    }
}
