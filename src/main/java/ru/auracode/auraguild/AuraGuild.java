package ru.auracode.auraguild;

import org.bukkit.command.PluginCommand;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;
import ru.auracode.auraguild.command.GuildAdminCommand;
import ru.auracode.auraguild.command.GuildCommand;
import ru.auracode.auraguild.core.CardService;
import ru.auracode.auraguild.core.QuestService;
import ru.auracode.auraguild.data.MobRegistry;
import ru.auracode.auraguild.data.PlayerDataStore;
import ru.auracode.auraguild.data.QuestRegistry;
import ru.auracode.auraguild.data.RankRegistry;
import ru.auracode.auraguild.dialog.DialogService;
import ru.auracode.auraguild.gui.CardScreenService;
import ru.auracode.auraguild.gui.GuildGui;
import ru.auracode.auraguild.listeners.CombatListener;
import ru.auracode.auraguild.listeners.PlayerListener;
import ru.auracode.auraguild.mob.MobService;
import ru.auracode.auraguild.npc.NpcService;
import ru.auracode.auraguild.resourcepack.ResourcePackService;
import ru.auracode.auraguild.util.Messages;

import java.io.File;

public final class AuraGuild extends JavaPlugin {
    private Messages messages;
    private RankRegistry rankRegistry;
    private QuestRegistry questRegistry;
    private MobRegistry mobRegistry;
    private PlayerDataStore playerDataStore;
    private CardService cardService;
    private QuestService questService;
    private ResourcePackService resourcePack;
    private NpcService npcService;
    private MobService mobService;
    private DialogService dialogService;
    private CardScreenService cardScreen;
    private GuildGui guildGui;

    @Override
    public void onEnable() {
        this.saveDefaultConfig();
        this.messages = new Messages(this);
        this.rankRegistry = new RankRegistry();
        this.questRegistry = new QuestRegistry();
        this.mobRegistry = new MobRegistry();
        this.playerDataStore = new PlayerDataStore(this);
        this.cardService = new CardService(this);
        this.questService = new QuestService(this);
        this.resourcePack = new ResourcePackService(this);
        this.npcService = new NpcService(this);
        this.mobService = new MobService(this);
        this.dialogService = new DialogService(this);
        this.cardScreen = new CardScreenService(this);
        this.guildGui = new GuildGui(this);

        this.loadContent();
        this.playerDataStore.load();
        this.registerCommands();
        this.registerListeners();
        this.resourcePack.enable();
        this.npcService.load();
        this.mobService.start();
        this.questService.startHudTask();
        this.dialogService.start();
        this.cardScreen.start();
        this.getLogger().info("AuraGuild включён: рангов " + this.rankRegistry.all().size()
                + ", квестов " + this.questRegistry.all().size()
                + ", мобов " + this.mobRegistry.all().size() + ".");
    }

    @Override
    public void onDisable() {
        if (this.cardScreen != null) {
            this.cardScreen.stop();
        }
        if (this.dialogService != null) {
            this.dialogService.stop();
        }
        if (this.questService != null) {
            this.questService.stopHudTask();
        }
        if (this.mobService != null) {
            this.mobService.shutdown();
        }
        if (this.npcService != null) {
            this.npcService.despawn();
        }
        if (this.resourcePack != null) {
            this.resourcePack.disable();
        }
        if (this.playerDataStore != null) {
            this.playerDataStore.save();
        }
        this.getLogger().info("AuraGuild выключен.");
    }

    private void loadContent() {
        this.rankRegistry.load(this.content("cards.yml"));
        this.questRegistry.load(this.content("quests.yml"));
        this.mobRegistry.load(this.content("mobs.yml"));
    }

    private YamlConfiguration content(String name) {
        File file = new File(this.getDataFolder(), name);
        if (!file.exists()) {
            try {
                this.saveResource(name, false);
            } catch (IllegalArgumentException e) {
                this.getLogger().warning("Ресурс " + name + " отсутствует в jar.");
            }
        }
        return YamlConfiguration.loadConfiguration(file);
    }

    private void registerCommands() {
        GuildCommand guild = new GuildCommand(this);
        PluginCommand guildCmd = this.getCommand("guild");
        if (guildCmd != null) {
            guildCmd.setExecutor(guild);
            guildCmd.setTabCompleter(guild);
        }
        GuildAdminCommand admin = new GuildAdminCommand(this);
        PluginCommand adminCmd = this.getCommand("guildadmin");
        if (adminCmd != null) {
            adminCmd.setExecutor(admin);
            adminCmd.setTabCompleter(admin);
        }
    }

    private void registerListeners() {
        this.getServer().getPluginManager().registerEvents(new PlayerListener(this), this);
        this.getServer().getPluginManager().registerEvents(new CombatListener(this), this);
        this.getServer().getPluginManager().registerEvents(this.resourcePack, this);
    }

    public void reloadPlugin() {
        this.reloadConfig();
        this.loadContent();
        this.playerDataStore.save();
        this.playerDataStore.load();
        if (this.questService != null) {
            this.questService.stopHudTask();
            this.questService.startHudTask();
        }
        this.resourcePack.reload();
        this.npcService.load();
    }

    public Messages getMessages() {
        return this.messages;
    }

    public RankRegistry getRankRegistry() {
        return this.rankRegistry;
    }

    public QuestRegistry getQuestRegistry() {
        return this.questRegistry;
    }

    public MobRegistry getMobRegistry() {
        return this.mobRegistry;
    }

    public PlayerDataStore getPlayerDataStore() {
        return this.playerDataStore;
    }

    public CardService getCardService() {
        return this.cardService;
    }

    public QuestService getQuestService() {
        return this.questService;
    }

    public ResourcePackService getResourcePack() {
        return this.resourcePack;
    }

    public NpcService getNpcService() {
        return this.npcService;
    }

    public MobService getMobService() {
        return this.mobService;
    }

    public DialogService getDialogService() {
        return this.dialogService;
    }

    public GuildGui getGuildGui() {
        return this.guildGui;
    }

    public CardScreenService getCardScreen() {
        return this.cardScreen;
    }
}
