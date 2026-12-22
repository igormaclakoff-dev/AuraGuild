package ru.auracode.auraguild.resourcepack;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import ru.auracode.auraguild.AuraGuild;
import ru.auracode.auraguild.generator.ResourcePackGenerator;
import ru.auracode.auraguild.util.Text;

import java.io.File;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.logging.Level;

/**
 * Генерирует ресурспак AuraGuild при старте сервера, раздаёт его по встроенному HTTP-серверу
 * и отправляет игрокам по команде /guild pack или автоматически при входе.
 */
public class ResourcePackService implements Listener {
    private static final UUID PACK_ID = UUID.nameUUIDFromBytes("auraguild:resourcepack".getBytes(StandardCharsets.UTF_8));

    private final AuraGuild plugin;
    private final Set<UUID> autoLoad = new LinkedHashSet<>();

    private File packDir;
    private File zipFile;
    private File playersFile;
    private volatile byte[] zipBytes = new byte[0];
    private volatile byte[] sha1 = new byte[0];
    private volatile String url = "";
    private volatile boolean ready;
    private HttpServer httpServer;
    private ExecutorService httpExecutor;

    public ResourcePackService(AuraGuild plugin) {
        this.plugin = plugin;
    }

    public void enable() {
        this.packDir = new File(this.plugin.getDataFolder(), "resourcepack");
        this.zipFile = new File(this.plugin.getDataFolder(), "AuraGuild-ResourcePack.zip");
        this.playersFile = new File(this.plugin.getDataFolder(), "resourcepack-players.yml");
        this.loadPlayers();
        if (this.plugin.getConfig().getBoolean("resource-pack.enabled", true)) {
            this.regenerate();
        } else {
            this.plugin.getLogger().info("Генерация ресурспака отключена (resource-pack.enabled: false).");
        }
    }

    public void disable() {
        this.stopHttp();
        this.ready = false;
        this.savePlayers();
    }

    public void reload() {
        this.loadPlayers();
        if (this.plugin.getConfig().getBoolean("resource-pack.enabled", true)) {
            this.regenerate();
        } else {
            this.stopHttp();
            this.ready = false;
        }
    }

    public boolean regenerate() {
        this.stopHttp();
        long start = System.currentTimeMillis();
        try {
            System.setProperty("java.awt.headless", "true");
            ResourcePackGenerator.generatePack(this.packDir, this.zipFile,
                    this.plugin.getRankRegistry(), this.plugin.getMobRegistry().all());
            byte[] bytes = Files.readAllBytes(this.zipFile.toPath());
            this.zipBytes = bytes;
            this.sha1 = MessageDigest.getInstance("SHA-1").digest(bytes);
            this.ready = true;
        } catch (Exception e) {
            this.ready = false;
            this.zipBytes = new byte[0];
            this.sha1 = new byte[0];
            this.plugin.getLogger().log(Level.SEVERE, "Не удалось сгенерировать ресурспак AuraGuild", e);
            return false;
        }
        this.startHttp();
        long ms = System.currentTimeMillis() - start;
        this.plugin.getLogger().info("Ресурспак сгенерирован за " + ms + " мс: " + this.zipFile.getName()
                + " (" + this.zipFile.length() + " Б, SHA-1 " + hex(this.sha1) + ")");
        if (this.ready) {
            this.plugin.getLogger().info("Ресурспак доступен игрокам по адресу: " + this.url);
        } else {
            this.plugin.getLogger().warning("Ресурспак не раздаётся: проверьте resource-pack.http.port и resource-pack.url.");
        }
        return this.ready;
    }

    private void startHttp() {
        String custom = this.plugin.getConfig().getString("resource-pack.url", "");
        custom = custom == null ? "" : custom.trim();
        if (!custom.isEmpty()) {
            this.url = custom;
            return;
        }
        String host = this.plugin.getConfig().getString("resource-pack.http.host", "0.0.0.0");
        int port = this.plugin.getConfig().getInt("resource-pack.http.port", 8124);
        String path = normalizePath(this.plugin.getConfig().getString("resource-pack.http.path", "/auraguild/pack.zip"));
        String publicHost = this.plugin.getConfig().getString("resource-pack.public-host", "");
        if (publicHost == null || publicHost.isBlank()) {
            publicHost = detectHost();
        }
        this.url = "http://" + publicHost + ":" + port + path;
        if (isPrivateHost(publicHost)) {
            this.plugin.getLogger().warning("resource-pack.public-host не задан или указывает на локальный/приватный адрес " + publicHost
                    + ". Игроки с других компьютеров не смогут скачать пак: укажите внешний IP или домен сервера.");
        }
        try {
            this.httpServer = HttpServer.create(new InetSocketAddress(host, port), 0);
            this.httpServer.createContext(path, this::handleHttp);
            this.httpExecutor = Executors.newVirtualThreadPerTaskExecutor();
            this.httpServer.setExecutor(this.httpExecutor);
            this.httpServer.start();
        } catch (Exception e) {
            this.httpServer = null;
            this.ready = false;
            this.url = "";
            this.plugin.getLogger().log(Level.WARNING, "Не удалось запустить HTTP-сервер ресурспака на " + host + ":" + port
                    + " — проверьте resource-pack.http.port и resource-pack.url", e);
        }
    }

    private void stopHttp() {
        if (this.httpServer != null) {
            try {
                this.httpServer.stop(0);
            } catch (Exception ignored) {
            }
            this.httpServer = null;
        }
        if (this.httpExecutor != null) {
            try {
                this.httpExecutor.shutdownNow();
            } catch (Exception ignored) {
            }
            this.httpExecutor = null;
        }
    }

    private void handleHttp(HttpExchange exchange) throws IOException {
        try {
            String method = exchange.getRequestMethod();
            if (!"GET".equalsIgnoreCase(method) && !"HEAD".equalsIgnoreCase(method)) {
                exchange.sendResponseHeaders(405, -1);
                return;
            }
            byte[] data = this.zipBytes;
            if (!this.ready || data.length == 0) {
                exchange.sendResponseHeaders(503, -1);
                return;
            }
            exchange.getResponseHeaders().set("Content-Type", "application/zip");
            exchange.getResponseHeaders().set("Cache-Control", "no-cache");
            if ("HEAD".equalsIgnoreCase(method)) {
                exchange.getResponseHeaders().set("Content-Length", String.valueOf(data.length));
                exchange.sendResponseHeaders(200, -1);
                return;
            }
            exchange.sendResponseHeaders(200, data.length);
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(data);
            }
        } catch (Exception e) {
            this.plugin.getLogger().log(Level.WARNING, "Ошибка HTTP-раздачи ресурспака: " + e.getMessage(), e);
        } finally {
            exchange.close();
        }
    }

    private static boolean isPrivateHost(String host) {
        if (host == null) {
            return true;
        }
        String h = host.toLowerCase();
        if (h.equals("localhost") || h.equals("127.0.0.1") || h.startsWith("127.") || h.startsWith("10.") || h.startsWith("192.168.")) {
            return true;
        }
        if (h.startsWith("172.")) {
            String[] parts = h.split("\\.");
            if (parts.length == 4) {
                try {
                    int second = Integer.parseInt(parts[1]);
                    return second >= 16 && second <= 31;
                } catch (NumberFormatException ignored) {
                }
            }
        }
        return false;
    }

    private String detectHost() {
        String ip = Bukkit.getServer().getIp();
        if (ip != null && !ip.isBlank() && !ip.equals("0.0.0.0") && !ip.equals("::")) {
            return ip;
        }
        try {
            return InetAddress.getLocalHost().getHostAddress();
        } catch (Exception e) {
            return "127.0.0.1";
        }
    }

    private static String normalizePath(String raw) {
        String path = raw == null || raw.isBlank() ? "/auraguild/pack.zip" : raw.trim();
        return path.startsWith("/") ? path : "/" + path;
    }

    public boolean isReady() {
        return this.ready;
    }

    public String getUrl() {
        return this.url;
    }

    public boolean send(Player player) {
        if (player == null || !player.isOnline() || !this.ready || this.url.isEmpty() || this.sha1.length == 0) {
            return false;
        }
        boolean required = this.plugin.getConfig().getBoolean("resource-pack.required", false);
        String promptRaw = this.plugin.getConfig().getString("resource-pack.prompt", "");
        Component prompt = promptRaw == null || promptRaw.isBlank() ? null : Text.parse(promptRaw);
        player.setResourcePack(PACK_ID, this.url, this.sha1, prompt, required);
        return true;
    }

    public boolean isAuto(Player player) {
        return player != null && this.autoLoad.contains(player.getUniqueId());
    }

    public boolean toggleAuto(Player player) {
        if (player == null) {
            return false;
        }
        if (this.autoLoad.contains(player.getUniqueId())) {
            this.autoLoad.remove(player.getUniqueId());
            this.savePlayers();
            return false;
        }
        this.autoLoad.add(player.getUniqueId());
        this.savePlayers();
        return true;
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        if (!this.ready || !this.plugin.getConfig().getBoolean("resource-pack.auto-load-on-join", true)) {
            return;
        }
        Player player = event.getPlayer();
        if (!this.autoLoad.contains(player.getUniqueId())) {
            return;
        }
        Bukkit.getScheduler().runTaskLater(this.plugin, () -> {
            if (player.isOnline()) {
                this.send(player);
            }
        }, 20L);
    }

    private void loadPlayers() {
        this.autoLoad.clear();
        if (this.playersFile == null || !this.playersFile.exists()) {
            return;
        }
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(this.playersFile);
        for (String raw : yaml.getStringList("auto-load")) {
            try {
                this.autoLoad.add(UUID.fromString(raw));
            } catch (Exception ignored) {
            }
        }
    }

    private void savePlayers() {
        if (this.playersFile == null) {
            return;
        }
        YamlConfiguration yaml = new YamlConfiguration();
        List<String> list = new ArrayList<>();
        for (UUID id : this.autoLoad) {
            list.add(id.toString());
        }
        yaml.set("auto-load", list);
        try {
            File parent = this.playersFile.getParentFile();
            if (parent != null && !parent.exists()) {
                parent.mkdirs();
            }
            yaml.save(this.playersFile);
        } catch (IOException e) {
            this.plugin.getLogger().warning("Не удалось сохранить resourcepack-players.yml: " + e.getMessage());
        }
    }

    private static String hex(byte[] bytes) {
        StringBuilder sb = new StringBuilder();
        for (byte b : bytes) {
            sb.append(String.format("%02x", b));
        }
        return sb.toString();
    }
}
