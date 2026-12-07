package cjs.DIDI_SMP;

import cjs.DIDI_SMP.commands.BaseCommands;
import cjs.DIDI_SMP.commands.AuctionCommands;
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

        // 화폐 설정(config.yml) 로드 - 상점/경매장보다 먼저 로드되어야 합니다.
        saveDefaultConfig();
        cjs.DIDI_SMP.utils.CoinUtil.load(this);

        // 관리자(Manager) 클래스 초기화
        // 기능 간 의존성이 있다면 순서가 중요합니다. (예: TeamManager가 먼저 로드되어야 함)
        this.teamManager = new TeamManager();
        this.tpaManager = new TpaManager(this);
        this.baseManager = new BaseManager(this);
        this.combatManager = new CombatManager(this, teamManager);
        this.shopManager = new ShopManager(this);
        this.auctionManager = new AuctionManager(this);
        this.packageManager = new PackageManager(this, shopManager);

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

        // 관리자 메뉴 GUI (/admin)
        cjs.DIDI_SMP.gui.SalesAdminGUI salesAdminGUI = new cjs.DIDI_SMP.gui.SalesAdminGUI(shopManager);
        cjs.DIDI_SMP.gui.PurchaseAdminGUI purchaseAdminGUI = new cjs.DIDI_SMP.gui.PurchaseAdminGUI(shopManager);
        cjs.DIDI_SMP.gui.KitAdminGUI kitAdminGUI = new cjs.DIDI_SMP.gui.KitAdminGUI(shopManager);
        cjs.DIDI_SMP.gui.CategoryAdminGUI categoryAdminGUI = new cjs.DIDI_SMP.gui.CategoryAdminGUI(shopManager);
        categoryAdminGUI.setTargets(salesAdminGUI, purchaseAdminGUI);
        cjs.DIDI_SMP.gui.PackageAdminGUI packageAdminGUI = new cjs.DIDI_SMP.gui.PackageAdminGUI(shopManager, packageManager);
        cjs.DIDI_SMP.gui.AdminHubGUI adminHubGUI = new cjs.DIDI_SMP.gui.AdminHubGUI(shopManager, salesAdminGUI, purchaseAdminGUI, kitAdminGUI, packageAdminGUI);
        cjs.DIDI_SMP.commands.AdminCommands adminCommands = new cjs.DIDI_SMP.commands.AdminCommands(adminHubGUI, shopManager);
        getCommand("admin").setExecutor(adminCommands);
        getCommand("admin").setTabCompleter(adminCommands);
        // 마켓: 판매 · 구매 · 경매장 통합 (/market, /m)
        cjs.DIDI_SMP.commands.MarketCommand marketCommand = new cjs.DIDI_SMP.commands.MarketCommand(shopManager, new AuctionCommands(auctionManager));
        getCommand("market").setExecutor(marketCommand);
        getCommand("market").setTabCompleter(marketCommand);
        getCommand("account").setExecutor(new cjs.DIDI_SMP.commands.AccountCommand());

        // 이벤트 리스너 등록
        getServer().getPluginManager().registerEvents(new CombatListener(combatManager), this);
        getServer().getPluginManager().registerEvents(new ShopListener(shopManager, packageManager), this);
        getServer().getPluginManager().registerEvents(new TeamListener(teamManager), this);
        getServer().getPluginManager().registerEvents(new AuctionListener(auctionManager), this);
        getServer().getPluginManager().registerEvents(new PackageListener(packageManager), this);
        getServer().getPluginManager().registerEvents(new cjs.DIDI_SMP.listeners.SalesAdminListener(salesAdminGUI), this);
        getServer().getPluginManager().registerEvents(purchaseAdminGUI, this);
        getServer().getPluginManager().registerEvents(kitAdminGUI, this);
        getServer().getPluginManager().registerEvents(packageAdminGUI, this);
        getServer().getPluginManager().registerEvents(categoryAdminGUI, this);
        getServer().getPluginManager().registerEvents(adminHubGUI, this);
        getServer().getPluginManager().registerEvents(new cjs.DIDI_SMP.gui.ChatInput(), this);

        getLogger().info("DIDI_SMP 플러그인이 성공적으로 활성화되었습니다.");
    }

    @Override
    public void onDisable() {
        // 패키지를 고르던 플레이어의 인벤토리를 원래대로 되돌리고 환불 (종료 시 아이템 손실 방지)
        if (packageManager != null) packageManager.cancelAll();
        // 서버 종료 시 모든 데이터를 파일에 저장합니다.
        if (teamManager != null) {
            teamManager.saveTeams();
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
