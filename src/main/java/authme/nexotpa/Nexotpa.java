package authme.nexotpa;

import java.io.File;
import java.io.IOException;
import java.io.PrintWriter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Scanner;
import java.util.Set;
import java.util.UUID;
import java.util.Map.Entry;
import net.md_5.bungee.api.chat.BaseComponent;
import net.md_5.bungee.api.chat.ClickEvent;
import net.md_5.bungee.api.chat.TextComponent;
import net.md_5.bungee.api.chat.ClickEvent.Action;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.entity.Player.Spigot;
import org.bukkit.plugin.java.JavaPlugin;
import org.geysermc.cumulus.form.ModalForm;
import org.geysermc.cumulus.form.ModalForm.Builder;
import org.geysermc.floodgate.api.FloodgateApi;
import org.geysermc.floodgate.api.player.FloodgatePlayer;

public class Nexotpa extends JavaPlugin implements CommandExecutor {
    private final Map<UUID, UUID> tpaRequests = new HashMap();
    private final Map<UUID, Long> tpaRequestExpiry = new HashMap();
    private final Set<UUID> tpaToggles = new HashSet();

    public void onEnable() {
        this.saveDefaultConfig();
        this.getCommand("tpa").setExecutor(this);
        this.getCommand("tpaccept").setExecutor(this);
        this.getCommand("tpadeny").setExecutor(this);
        this.getCommand("tpatoggle").setExecutor(this);
        this.loadTpaToggles();
        Bukkit.getScheduler().runTaskTimer(this, this::checkExpiredRequests, 20L, 20L);
    }

    public void onDisable() {
        this.saveTpaToggles();
    }

    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player)) {
            sender.sendMessage(String.valueOf(ChatColor.RED) + "");
            return true;
        } else {
            Player player = (Player)sender;
            String cmd = command.getName().toLowerCase();
            byte var8 = -1;
            switch(cmd.hashCode()) {
                case -1124629263:
                    if (cmd.equals("tpadeny")) {
                        var8 = 2;
                    }
                    break;
                case -504760700:
                    if (cmd.equals("tpaccept")) {
                        var8 = 1;
                    }
                    break;
                case 115045:
                    if (cmd.equals("tpa")) {
                        var8 = 0;
                    }
                    break;
                case 2030116089:
                    if (cmd.equals("tpatoggle")) {
                        var8 = 3;
                    }
            }

            switch(var8) {
                case 0:
                    this.handleTpaCommand(player, args);
                    break;
                case 1:
                    this.handleTpAcceptCommand(player);
                    break;
                case 2:
                    this.handleTpDenyCommand(player);
                    break;
                case 3:
                    this.handleTpaToggleCommand(player);
            }

            return true;
        }
    }

    private String getMessage(String key) {
        return ChatColor.translateAlternateColorCodes('&', this.getConfig().getString("messages." + key, "&cMessage not found: " + key));
    }

    private void handleTpaCommand(Player sender, String[] args) {
        if (args.length != 1) {
            sender.sendMessage(this.getMessage("usage_tpa"));
        } else {
            Player target = this.findPlayer(args[0]);
            if (target == null) {
                sender.sendMessage(this.getMessage("player_not_found"));
            } else if (this.tpaToggles.contains(target.getUniqueId())) {
                sender.sendMessage(this.getMessage("tpa_disabled"));
            } else {
                this.tpaRequests.put(target.getUniqueId(), sender.getUniqueId());
                this.tpaRequestExpiry.put(target.getUniqueId(), System.currentTimeMillis() + (long)this.getConfig().getInt("expiry_time", 30) * 1000L);
                String var5;
                if (FloodgateApi.getInstance().isFloodgatePlayer(target.getUniqueId())) {
                    FloodgatePlayer var10000 = FloodgateApi.getInstance().getPlayer(target.getUniqueId());
                    Builder var10001 = (Builder)ModalForm.builder().title("Pedido de teletransporte");
                    String var10002 = this.getMessage("color_code");
                    var10000.sendForm(var10001.content(var10002 + sender.getName() + this.getMessage("tpa_request_form")).button1("Aceitar").button2("Negar").validResultHandler((response) -> {
                        if (response.clickedButtonId() == 0) {
                            this.acceptTpaRequest(target);
                        } else {
                            this.denyTpaRequest(target);
                        }

                    }));
                    var5 = this.getMessage("color_code");
                    target.sendMessage(var5 + sender.getName() + this.getMessage("tpa_request"));
                    target.sendMessage(this.getMessage("tpa_bedrock_msg"));
                } else {
                    Spigot var4 = target.spigot();
                    BaseComponent[] var6 = new BaseComponent[3];
                    String var10006 = this.getMessage("color_code");
                    var6[0] = new TextComponent(var10006 + sender.getName() + this.getMessage("tpa_request"));
                    var6[1] = this.createChatButton(this.getMessage("accept"), "/tpaccept");
                    var6[2] = this.createChatButton(this.getMessage("deny"), "/tpadeny");
                    var4.sendMessage(var6);
                }

                var5 = this.getMessage("tpa_sent");
                sender.sendMessage(var5 + target.getName());
            }
        }
    }

    private void handleTpAcceptCommand(Player player) {
        UUID requesterUuid = (UUID)this.tpaRequests.get(player.getUniqueId());
        if (requesterUuid == null) {
            player.sendMessage(this.getMessage("no_request"));
        } else if ((Long)this.tpaRequestExpiry.get(player.getUniqueId()) < System.currentTimeMillis()) {
            player.sendMessage(this.getMessage("tpa_expire"));
            this.tpaRequests.remove(player.getUniqueId());
            this.tpaRequestExpiry.remove(player.getUniqueId());
        } else {
            this.tpaRequests.remove(player.getUniqueId());
            this.tpaRequestExpiry.remove(player.getUniqueId());
            Player requester = Bukkit.getPlayer(requesterUuid);
            if (requester != null && requester.isOnline()) {
                requester.teleport(player.getLocation());
                player.sendMessage(this.getMessage("tpa_accepted"));
                requester.sendMessage(this.getMessage("tpa_accepted_other"));
            } else {
                player.sendMessage(this.getMessage("player_offline"));
            }

        }
    }

    private void handleTpDenyCommand(Player player) {
        UUID requesterUuid = (UUID)this.tpaRequests.remove(player.getUniqueId());
        this.tpaRequestExpiry.remove(player.getUniqueId());
        if (requesterUuid == null) {
            player.sendMessage(this.getMessage("no_tpa_deny"));
        } else {
            Player requester = Bukkit.getPlayer(requesterUuid);
            if (requester != null && requester.isOnline()) {
                requester.sendMessage(this.getMessage("tpa_denied_other"));
            }

            player.sendMessage(this.getMessage("tpa_denied"));
        }
    }

    private void handleTpaToggleCommand(Player player) {
        if (this.tpaToggles.contains(player.getUniqueId())) {
            this.tpaToggles.remove(player.getUniqueId());
            player.sendMessage(this.getMessage("toggle_enabled"));
        } else {
            this.tpaToggles.add(player.getUniqueId());
            player.sendMessage(this.getMessage("toggle_disabled"));
        }

    }

    private Player findPlayer(String name) {
        List<Player> matches = new ArrayList();
        Iterator var3 = Bukkit.getOnlinePlayers().iterator();

        while(var3.hasNext()) {
            Player player = (Player)var3.next();
            if (player.getName().toLowerCase().startsWith(name.toLowerCase())) {
                matches.add(player);
            }
        }

        return matches.size() == 1 ? (Player)matches.get(0) : null;
    }

    private void acceptTpaRequest(Player target) {
        UUID requesterUuid = (UUID)this.tpaRequests.remove(target.getUniqueId());
        this.tpaRequestExpiry.remove(target.getUniqueId());
        if (requesterUuid != null) {
            Player requester = Bukkit.getPlayer(requesterUuid);
            if (requester != null && requester.isOnline()) {
                requester.teleport(target.getLocation());
                requester.sendMessage(this.getMessage("tpa_accepted"));
                target.sendMessage(this.getMessage("tpa_accepted_other"));
            }
        }

    }

    private void denyTpaRequest(Player target) {
        UUID requesterUuid = (UUID)this.tpaRequests.remove(target.getUniqueId());
        this.tpaRequestExpiry.remove(target.getUniqueId());
        if (requesterUuid != null) {
            Player requester = Bukkit.getPlayer(requesterUuid);
            if (requester != null && requester.isOnline()) {
                requester.sendMessage(this.getMessage("tpa_denied_other"));
                target.sendMessage(this.getMessage("tpa_denied"));
            }
        }

    }

    private TextComponent createChatButton(String text, String command) {
        TextComponent button = new TextComponent(text);
        button.setClickEvent(new ClickEvent(Action.RUN_COMMAND, command));
        return button;
    }

    private void loadTpaToggles() {
        File file = new File(this.getDataFolder(), "tpatoggles.dat");
        if (file.exists()) {
            try {
                Scanner scanner = new Scanner(file);

                try {
                    while(scanner.hasNextLine()) {
                        UUID uuid = UUID.fromString(scanner.nextLine());
                        this.tpaToggles.add(uuid);
                    }
                } catch (Throwable var6) {
                    try {
                        scanner.close();
                    } catch (Throwable var5) {
                        var6.addSuppressed(var5);
                    }

                    throw var6;
                }

                scanner.close();
            } catch (IOException var7) {
                var7.printStackTrace();
            }

        }
    }

    private void saveTpaToggles() {
        File file = new File(this.getDataFolder(), "tpatoggles.dat");

        try {
            if (!file.exists()) {
                file.getParentFile().mkdirs();
                file.createNewFile();
            }

            PrintWriter writer = new PrintWriter(file);

            try {
                Iterator var3 = this.tpaToggles.iterator();

                while(var3.hasNext()) {
                    UUID uuid = (UUID)var3.next();
                    writer.println(uuid.toString());
                }
            } catch (Throwable var6) {
                try {
                    writer.close();
                } catch (Throwable var5) {
                    var6.addSuppressed(var5);
                }

                throw var6;
            }

            writer.close();
        } catch (IOException var7) {
            var7.printStackTrace();
        }

    }

    private void checkExpiredRequests() {
        long currentTime = System.currentTimeMillis();
        Iterator iterator = this.tpaRequestExpiry.entrySet().iterator();

        while(iterator.hasNext()) {
            Entry<UUID, Long> entry = (Entry)iterator.next();
            if ((Long)entry.getValue() < currentTime) {
                UUID targetUuid = (UUID)entry.getKey();
                UUID requesterUuid = (UUID)this.tpaRequests.remove(targetUuid);
                iterator.remove();
                Player target = Bukkit.getPlayer(targetUuid);
                if (target != null && target.isOnline()) {
                    target.sendMessage(this.getMessage("tpa_expire"));
                }

                Player requester = Bukkit.getPlayer(requesterUuid);
                if (requester != null && requester.isOnline()) {
                    requester.sendMessage(this.getMessage("tpa_expire"));
                }
            }
        }

    }
}
