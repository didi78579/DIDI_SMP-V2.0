package cjs.DIDI_SMP.managers;

import cjs.DIDI_SMP.DIDI_SMP;
import org.bukkit.Location;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;

import java.io.File;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class BaseManager {

    private final DIDI_SMP plugin;
    private final Map<String, Location> teamBases = new HashMap<>();
    private final File basesFile;
    private final FileConfiguration basesConfig;

    public BaseManager(DIDI_SMP plugin) {
        this.plugin = plugin;
        // 플러그인 데이터 폴더에 bases.yml 파일 생성 및 로드
        if (!plugin.getDataFolder().exists()) plugin.getDataFolder().mkdirs();
        this.basesFile = new File(plugin.getDataFolder(), "bases.yml");
        if (!basesFile.exists()) {
            try {
                basesFile.createNewFile();
            } catch (IOException e) {
                plugin.getLogger().severe("bases.yml 파일을 생성할 수 없습니다.");
            }
        }
        this.basesConfig = YamlConfiguration.loadConfiguration(basesFile);
        loadBases(); // 플러그인 활성화 시 파일에서 베이스 정보 불러오기
    }

    /**
     * 플레이어의 베이스를 설정하거나 업데이트합니다.
     */
    public void setBase(String teamName, Location location) {
        teamBases.put(teamName, location);
        saveBases(); // 변경사항을 파일에 저장
    }

    /**
     * 플레이어의 특정 이름의 베이스 위치를 가져옵니다.
     * @return Location 객체, 없으면 null
     */
    public Location getBase(String teamName) {
        return teamBases.get(teamName);
    }

    /**
     * 플레이어의 특정 베이스를 삭제합니다.
     * @return 삭제 성공 시 true, 실패 시 false
     */
    public boolean removeBase(String teamName) {
        if (teamBases.remove(teamName) != null) {
            saveBases();
            return true;
        }
        return false;
    }

    /**
     * 메모리에 있는 모든 베이스 정보를 bases.yml 파일에 저장합니다.
     */
    public void saveBases() {
        // 새로운 데이터 구조에 맞게 저장 로직을 단순화합니다.
        // 이전 데이터를 유지하고 싶지 않다면, 먼저 clear 해야 합니다.
        basesConfig.set("bases", null);
        teamBases.forEach((teamName, location) -> basesConfig.set("bases." + teamName, location));
        try {
            basesConfig.save(basesFile);
        } catch (IOException e) {
            plugin.getLogger().severe("베이스 정보를 " + basesFile + " 파일에 저장할 수 없습니다.");
        }
    }

    /**
     * bases.yml 파일에서 모든 베이스 정보를 불러와 메모리에 로드합니다.
     */
    public void loadBases() {
        ConfigurationSection basesSection = basesConfig.getConfigurationSection("bases");
        if (basesSection == null) return;

        for (String teamName : basesSection.getKeys(false)) {
            Location loc = basesSection.getLocation(teamName);
            if (loc != null) {
                teamBases.put(teamName, loc);
            }
        }
    }
}