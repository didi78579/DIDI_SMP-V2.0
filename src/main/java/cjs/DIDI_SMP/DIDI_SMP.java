package cjs.DIDI_SMP;

import cjs.DIDI_SMP.commands.BaseCommands;
import cjs.DIDI_SMP.commands.ShopCommands;
import cjs.DIDI_SMP.commands.AuctionCommands;
import cjs.DIDI_SMP.commands.MoneyCommands;
import cjs.DIDI_SMP.commands.TeamCommands;
import cjs.DIDI_SMP.commands.TpaCommands;
import cjs.DIDI_SMP.listeners.TeamListener;
import cjs.DIDI_SMP.listeners.CombatListener;
import cjs.DIDI_SMP.listeners.PackageListener;
import cjs.DIDI_SMP.listeners.AuctionListener;
import cjs.DIDI_SMP.listeners.ShopListener;
import cjs.DIDI_SMP.managers.BaseManager;
import cjs.DIDI_SMP.managers.CombatManager;
import cjs.DIDI_SMP.managers.ShopManager;
import cjs.DIDI_SMP.managers.TeamManager;
import cjs.DIDI_SMP.managers.TpaManager;
import org.bukkit.plugin.java.JavaPlugin;
import cjs.DIDI_SMP.managers.PackageManager;
import cjs.DIDI_SMP.managers.AuctionManager;

/**
 * DIDI_SMP 플러그인의 메인 클래스입니다.
 * 플러그인의 활성화, 비활성화 로직과 모든 기능의 초기화를 담당합니다.
 */
public final class DIDI_SMP extends JavaPlugin {

    private static DIDI_SMP instance;

    private TpaManager tpaManager;
    private BaseManager baseManager;
    private TeamManager teamManager;
    private CombatManager combatManager;
    private ShopManager shopManager;
    private AuctionManager auctionManager;
    private PackageManager packageManager;

    @Override
    public void onEnable() {
        instance = this;

        // 관리자(Manager) 클래스 초기화
        // 기능 간 의존성이 있다면 순서가 중요합니다. (예: CombatManager가 TeamManager를 사용)
        this.tpaManager = new TpaManager(this);
        this.baseManager = new BaseManager(this);
        this.teamManager = new TeamManager();
        this.combatManager = new CombatManager(this, teamManager);
        this.shopManager = new ShopManager(this);
        this.auctionManager = new AuctionManager(this);
        this.packageManager = new PackageManager(this);

        // 커맨드 등록
        TpaCommands tpaCommands = new TpaCommands(tpaManager);
        getCommand("tpa").setExecutor(tpaCommands);
        getCommand("tpa").setTabCompleter(tpaCommands);
        getCommand("tpaccept").setExecutor(tpaCommands);
        getCommand("tpdeny").setExecutor(tpaCommands);

        BaseCommands baseCommands = new BaseCommands(baseManager, teamManager);
        getCommand("setbase").setExecutor(baseCommands);
        getCommand("base").setExecutor(baseCommands);
        getCommand("base").setTabCompleter(baseCommands);
        getCommand("delbase").setExecutor(baseCommands);
        getCommand("delbase").setTabCompleter(baseCommands);

        TeamCommands teamCommands = new TeamCommands(teamManager);
        getCommand("team").setExecutor(teamCommands);
        getCommand("team").setTabCompleter(teamCommands);
        getCommand("ts").setExecutor(teamCommands);

        getCommand("shop").setExecutor(new ShopCommands(shopManager));
        getCommand("auction").setExecutor(new AuctionCommands(auctionManager));
        getCommand("diamonds").setExecutor(new MoneyCommands());

        // 이벤트 리스너 등록
        getServer().getPluginManager().registerEvents(new CombatListener(combatManager), this);
        getServer().getPluginManager().registerEvents(new ShopListener(shopManager, packageManager), this);
        getServer().getPluginManager().registerEvents(new TeamListener(teamManager), this);
        getServer().getPluginManager().registerEvents(new AuctionListener(auctionManager), this);
        getServer().getPluginManager().registerEvents(new PackageListener(packageManager), this);

        getLogger().info("DIDI_SMP 플러그인이 성공적으로 활성화되었습니다.");
    }

    @Override
    public void onDisable() {
        // 서버 종료 시 모든 팀 창고 데이터를 파일에 저장합니다.
        if (teamManager != null) {
            teamManager.saveAllWarehouses();
        }
        if (shopManager != null) shopManager.saveSalesData();
        if (auctionManager != null) auctionManager.saveListings();
        getLogger().info("DIDI_SMP 플러그인이 비활성화되었습니다.");
    }

    /**
     * 플러그인의 싱글톤 인스턴스를 반환합니다.
     * 다른 클래스에서 메인 클래스의 기능에 접근할 때 사용됩니다.
     * @return DIDI_SMP 플러그인 인스턴스
     */
    public static DIDI_SMP getInstance() {
        return instance;
    }
}