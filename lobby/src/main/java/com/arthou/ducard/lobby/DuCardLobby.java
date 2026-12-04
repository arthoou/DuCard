package com.arthou.ducard.lobby;

import com.arthou.ducard.data.*;
import com.google.gson.JsonNull;
import fr.xephi.authme.api.v3.AuthMeApi;
import fr.xephi.authme.events.LoginEvent;
import fr.xephi.authme.events.LogoutEvent;
import java.io.IOException;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRegisterChannelEvent;
import org.bukkit.event.player.PlayerUnregisterChannelEvent;
import org.bukkit.plugin.java.JavaPlugin;

public final class DuCardLobby extends JavaPlugin implements Listener {
    private static final int MAX_PENDING = 8;
    private final Map<UUID, Session> sessions = new HashMap<>();
    private AuthMeApi auth;
    private DuCardService profiles;

    private static final class Session {
        final Player player;
        final ArrayDeque<LobbyWire.Frame> pending = new ArrayDeque<>();
        DuCardService.Record saved;
        boolean editing;
        boolean saving;
        long requestWindow;
        int requests;

        Session(Player player) { this.player = player; }
    }

    @Override public void onEnable() {
        if (!"1.21.1".equals(getServer().getMinecraftVersion()))
            throw new IllegalStateException("DuCard Lobby requires Paper for Minecraft 1.21.1");
        auth = AuthMeApi.getInstance();
        if (auth == null) throw new IllegalStateException("DuCard requires the AuthMe API");
        try {
            profiles = new DuCardService(getDataFolder().toPath().resolve("service.properties"));
        } catch (IOException | IllegalArgumentException failure) {
            throw new IllegalStateException("Configure DuCard-Lobby/service.properties", failure);
        }
        getServer().getMessenger().registerIncomingPluginChannel(this, LobbyWire.CHANNEL, this::receive);
        getServer().getMessenger().registerOutgoingPluginChannel(this, LobbyWire.CHANNEL);
        getServer().getPluginManager().registerEvents(this, this);
    }

    @Override public void onDisable() { sessions.clear(); }

    @EventHandler public void login(LoginEvent event) { onMain(() -> openSession(event.getPlayer())); }

    @EventHandler public void channelRegistered(PlayerRegisterChannelEvent event) {
        if (event.getChannel().equals(LobbyWire.CHANNEL)) onMain(() -> openSession(event.getPlayer()));
    }

    @EventHandler public void channelUnregistered(PlayerUnregisterChannelEvent event) {
        if (event.getChannel().equals(LobbyWire.CHANNEL)) forget(event.getPlayer());
    }

    @EventHandler public void logout(LogoutEvent event) { onMain(() -> forget(event.getPlayer())); }
    @EventHandler public void quit(PlayerQuitEvent event) { forget(event.getPlayer()); }

    private void forget(Player player) {
        sessions.computeIfPresent(player.getUniqueId(), (id, session) -> session.player == player ? null : session);
    }

    private boolean ready(Player player) {
        return isEnabled() && player.isOnline() && auth.isAuthenticated(player)
            && player.getListeningPluginChannels().contains(LobbyWire.CHANNEL);
    }

    private void openSession(Player player) {
        UUID id = player.getUniqueId();
        if (!ready(player) || sessions.containsKey(id)) return;
        var session = new Session(player);
        sessions.put(id,session);
        profiles.read(id).whenComplete((saved,failure) -> onMain(() -> {
            if (!active(session)) return;
            if (failure != null) {
                forget(player);
                return;
            }
            Profile profile = saved.profile();
            if (profile == null) {
                profile = new Profile();
                profile.uuid = id.toString();
            }
            if (profile.complete && profile.stage == Profile.COMPLETE_STAGE) profile.stage = Profile.REVIEW_STAGE;
            session.saved = new DuCardService.Record(saved.revision(),profile);
            if (!profile.complete) setup(session);
        }));
    }

    private boolean active(Session session) {
        return sessions.get(session.player.getUniqueId()) == session && ready(session.player);
    }

    private void onMain(Runnable operation) {
        if (isEnabled()) getServer().getScheduler().runTask(this,operation);
    }

    private void receive(String channel, Player player, byte[] bytes) {
        var session = sessions.get(player.getUniqueId());
        if (session == null || session.player != player || session.saved == null || !active(session)
                || session.pending.size() >= MAX_PENDING) return;
        long now = System.nanoTime();
        if (now - session.requestWindow >= 1_000_000_000L) {
            session.requestWindow = now;
            session.requests = 0;
        }
        if (session.requests++ >= 20) return;
        try {
            session.pending.addLast(LobbyWire.decode(bytes));
        } catch (IOException | RuntimeException malformed) {
            return;
        }
        process(session);
    }

    private void process(Session session) {
        while (!session.saving && !session.pending.isEmpty() && active(session)) {
            var message = session.pending.removeFirst();
            var profile = session.saved.profile();
            try {
                switch (message.action()) {
                    case "open" -> openCard(session);
                    case "edit" -> {
                        var next = profile.copy(false);
                        next.published = profile.published;
                        next.publishedVisible = profile.publishedVisible;
                        next.stage = 3;
                        save(session,next,"setup");
                    }
                    case "settings" -> {
                        if (!profile.complete) continue;
                        session.editing = true;
                        send(session,"settings",profile.copy(false));
                    }
                    case "release" -> {
                        if (profile.complete && profile.stage == Profile.COMPLETE_STAGE) {
                            profile.stage = Profile.REVIEW_STAGE;
                            session.editing = false;
                            send(session,"released",true);
                        }
                    }
                    default -> {
                        if (!session.editing) continue;
                        var next = SetupFlow.update(profile,message.action(),message.body().getAsJsonObject());
                        String reply = switch (message.action()) {
                            case "draft", "privacy" -> "saved";
                            default -> "setup";
                        };
                        save(session,next,reply);
                    }
                }
            } catch (Exception failure) {
                send(session,"error",failure instanceof IllegalArgumentException && failure.getMessage() != null
                    ? failure.getMessage() : "Invalid profile");
            }
        }
    }

    private void save(Session session, Profile profile, String reply) {
        var update = profiles.save(session.saved.revision(),profile);
        session.saving = true;
        update.whenComplete((saved,failure) -> onMain(() -> {
            if (!active(session)) return;
            session.saving = false;
            if (failure != null) {
                forget(session.player);
                send(session,"error","Could not save your profile");
                return;
            }
            session.saved = saved;
            if (reply.equals("setup")) setup(session);
            else send(session,reply,true);
            process(session);
        }));
    }

    private void setup(Session session) {
        session.editing = true;
        send(session,"setup",session.saved.profile().copy(false));
    }

    private void openCard(Session session) {
        if (session.saved.profile().complete) send(session,"card",session.saved.profile().copy(false));
        else setup(session);
    }

    private void send(Session session, String action, Object body) {
        try {
            session.player.sendPluginMessage(this,LobbyWire.CHANNEL,
                LobbyWire.encode(action,JsonData.JSON.toJsonTree(body)));
        } catch (IOException failure) {
            getLogger().warning("DuCard could not encode a lobby message");
        }
    }

    @Override public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player) || !ready(player)) return true;
        var session = sessions.get(player.getUniqueId());
        if (session == null || session.saved == null) return true;
        if (args.length == 0) openCard(session);
        if (args.length == 1 && (args[0].equalsIgnoreCase("edit") || args[0].equalsIgnoreCase("settings"))
                && session.pending.size() < MAX_PENDING) {
            session.pending.addLast(new LobbyWire.Frame(args[0].toLowerCase(Locale.ROOT),JsonNull.INSTANCE));
            process(session);
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("view")) {
            var target = getServer().getPlayerExact(args[1]);
            var other = target == null ? null : sessions.get(target.getUniqueId());
            if (other != null && other.saved != null && active(other) && other.saved.profile().complete)
                send(session,"public",other.saved.profile().copy(true));
        }
        return true;
    }
}
