package com.arthou.ducard.server;

import com.arthou.ducard.*;
import com.arthou.ducard.data.Profile;
import com.arthou.ducard.data.DuCardService;
import com.arthou.ducard.data.SetupFlow;
import com.arthou.ducard.api.NationalityChangedEvent;
import com.google.gson.JsonObject;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.*;
import net.neoforged.neoforge.event.entity.player.*;
import net.neoforged.neoforge.event.entity.item.ItemTossEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.fml.loading.FMLPaths;
import java.nio.file.Files;
import java.util.*;

public final class SetupServer {
    private static ProfileStore store;
    private static ServerConfig config;
    private static DuCardService reader;
    private static final Map<UUID, Profile> documents = new HashMap<>();
    private record Lock(Vec3 at, ServerLevel level, boolean gravity, boolean physics) {}
    private static final Map<UUID,Lock> locks = new HashMap<>();
    private static final Set<UUID> editing = new HashSet<>();
    private record Rate(long since, int count) {}
    private static final Map<UUID,Rate> rates = new HashMap<>();
    private static final Map<UUID,Integer> finishDeadline = new HashMap<>();
    private static final Map<UUID,Integer> grace = new HashMap<>();

    @SubscribeEvent public static void start(ServerAboutToStartEvent e) {
        config=ServerConfig.load();
        var configDir = FMLPaths.CONFIGDIR.get();
        var duCardSettings = configDir.resolve("ducard-service.properties");
        var networkSettings = configDir.resolve("dusmp-network-service.properties");
        boolean usesNetworkService = e.getServer().isDedicatedServer() && Files.exists(networkSettings);
        if (config.profileReader || usesNetworkService) {
            try {
                reader = usesNetworkService && !Files.exists(duCardSettings)
                    ? DuCardService.fromNetworkService(networkSettings)
                    : new DuCardService(duCardSettings);
            } catch (Exception failure) {
                throw new IllegalStateException("Cannot configure the DuCard profile reader", failure);
            }
        } else {
            store=new ProfileStore(e.getServer().getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT).resolve("ducard"));
            store.loadAll();
        }
    }
    @SubscribeEvent public static void stop(ServerStoppingEvent e) {
        if (reader != null) {
            reader = null;
            documents.clear();
            return;
        }
        if (store == null) return;
        for (var p:e.getServer().getPlayerList().getPlayers()) unlock(p,false);
        store.close();store=null;locks.clear();editing.clear();rates.clear();grace.clear();finishDeadline.clear();
    }
    @SubscribeEvent public static void started(ServerStartedEvent e) {
        if(Boolean.getBoolean("ducard.smokeServer")) {
            DuCard.LOG.info("DuCard dedicated-server startup smoke check passed");
            e.getServer().execute(()->e.getServer().halt(false));
        }
    }
    @SubscribeEvent public static void join(PlayerEvent.PlayerLoggedInEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        if (reader != null) {
            var service = reader;
            var server = p.server;
            var id = p.getUUID();
            service.read(id).thenAccept(row -> server.execute(() -> {
                if (reader == service && row.profile() != null && server.getPlayerList().getPlayer(id) == p)
                    documents.put(id, row.profile());
            }));
            return;
        }
        var data=store.get(p.getUUID());
        if (data.originalNoGravity != null) p.setNoGravity(data.originalNoGravity);
        if (data.originalNoPhysics != null) p.noPhysics = data.originalNoPhysics;
        data.originalNoGravity = null; data.originalNoPhysics = null;
        boolean dedicated = p.server.isDedicatedServer();
        if (data.complete && data.stage == Profile.COMPLETE_STAGE) {
            if (dedicated) teleport(p,level(p),spawn(level(p)));
            data.stage=Profile.REVIEW_STAGE;store.save(data);
        }
        if (dedicated && config.onboarding && !data.complete) begin(p);
    }
    @SubscribeEvent public static void leave(PlayerEvent.PlayerLoggedOutEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) {
            if (reader != null) {
                documents.remove(p.getUUID());
                return;
            }
            unlock(p,store.get(p.getUUID()).complete); store.save(store.get(p.getUUID()));editing.remove(p.getUUID());rates.remove(p.getUUID());grace.remove(p.getUUID());
            if(Boolean.getBoolean("ducard.integrationServer"))p.level().getServer().execute(()->p.level().getServer().halt(false));
        }
    }
    public static boolean locked(UUID id) { return locks.containsKey(id); }
    public static Optional<Profile> ownDocument(ServerPlayer player) {
        if (!player.server.isSameThread()) throw new IllegalStateException("DuCard documents require the server thread");
        if (reader != null) return Optional.ofNullable(documents.get(player.getUUID())).map(profile -> profile.copy(false));
        if (store == null) return Optional.empty();
        var profile=store.get(player.getUUID());
        return profile.complete ? Optional.of(profile.copy(false)) : Optional.empty();
    }
    public static Optional<String> nationality(UUID id) {
        if (reader != null) return Optional.ofNullable(documents.get(id)).map(profile -> profile.fields.get("nationality"));
        if(store==null)return Optional.empty();
        var p=store.get(id);return p.complete?Optional.ofNullable(p.published.get("nationality")):Optional.empty();
    }
    private static ServerLevel level(ServerPlayer p) {
        var level=p.level().getServer().getLevel(ResourceKey.create(Registries.DIMENSION,ResourceLocation.parse(config.dimension)));
        return level==null?p.level().getServer().overworld():level;
    }
    private static Vec3 spawn(ServerLevel level) {
        var pos=level.getSharedSpawnPos();
        return new Vec3(config.spawnX==null?pos.getX()+0.5:config.spawnX,
            config.spawnY==null?pos.getY()+1:config.spawnY,config.spawnZ==null?pos.getZ()+0.5:config.spawnZ);
    }
    public static void begin(ServerPlayer p) {
        if (reader != null) return;
        if (!locked(p.getUUID())) {
            var l=level(p);var s=spawn(l);
            double x=config.stagingX==null?s.x:config.stagingX, z=config.stagingZ==null?s.z:config.stagingZ;
            double y=config.stagingY==null?Math.min(l.getMaxBuildHeight()-8,s.y+config.stagingOffsetY):config.stagingY;
            var at=new Vec3(x,y,z);
            var data=store.get(p.getUUID());data.originalNoGravity=p.isNoGravity();data.originalNoPhysics=p.noPhysics;store.save(data);
            locks.put(p.getUUID(),new Lock(at,l,p.isNoGravity(),p.noPhysics));
            p.stopRiding();p.setNoGravity(true);p.noPhysics=true;teleport(p,l,at);
        }
        editing.add(p.getUUID());sendSetup(p);
    }
    private static void teleport(ServerPlayer p,ServerLevel l,Vec3 v) {
        p.fallDistance=0;p.setDeltaMovement(Vec3.ZERO);
        p.teleportTo(l,v.x,v.y,v.z,p.getYRot(),p.getXRot());
    }
    private static void unlock(ServerPlayer p,boolean toSpawn) {
        Lock l=locks.remove(p.getUUID());
        if(l!=null) {p.setNoGravity(l.gravity);p.noPhysics=l.physics;finishDeadline.remove(p.getUUID());var data=store.get(p.getUUID());data.originalNoGravity=null;data.originalNoPhysics=null;store.save(data);if(toSpawn)teleport(p,level(p),spawn(level(p)));p.fallDistance=0;grace.put(p.getUUID(),100);}
    }
    @SubscribeEvent public static void tick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p)||store==null)return;
        var l=locks.get(p.getUUID());
        if(l!=null) {
            p.fallDistance=0;p.setDeltaMovement(Vec3.ZERO);p.setNoGravity(true);p.noPhysics=true;p.stopRiding();
            if(p.level()!=l.level||p.position().distanceToSqr(l.at)>0.001)teleport(p,l.level,l.at);
            if(store.get(p.getUUID()).complete && store.get(p.getUUID()).stage==Profile.COMPLETE_STAGE && p.level().getServer().getTickCount()>=finishDeadline.getOrDefault(p.getUUID(),Integer.MAX_VALUE)) {
                unlock(p,true);Network.send(p,"released",true);
            }
        }
        grace.computeIfPresent(p.getUUID(),(k,v)->v<=1?null:v-1);
    }
    @SubscribeEvent public static void damage(LivingIncomingDamageEvent e) {
        if (locked(e.getEntity().getUUID()) || (grace.containsKey(e.getEntity().getUUID()) && e.getSource().is(net.minecraft.tags.DamageTypeTags.IS_FALL)))e.setCanceled(true);
        if(e.getSource().getEntity()!=null && locked(e.getSource().getEntity().getUUID()))e.setCanceled(true);
    }
    @SubscribeEvent public static void block(PlayerInteractEvent.RightClickBlock e) { if(locked(e.getEntity().getUUID()))e.setCanceled(true); }
    @SubscribeEvent public static void left(PlayerInteractEvent.LeftClickBlock e) { if(locked(e.getEntity().getUUID()))e.setCanceled(true); }
    @SubscribeEvent public static void item(PlayerInteractEvent.RightClickItem e) { if(locked(e.getEntity().getUUID()))e.setCanceled(true); }
    @SubscribeEvent public static void interact(PlayerInteractEvent.EntityInteract e) { if(locked(e.getEntity().getUUID())||locked(e.getTarget().getUUID()))e.setCanceled(true); }
    @SubscribeEvent public static void attack(AttackEntityEvent e) { if(locked(e.getEntity().getUUID())||locked(e.getTarget().getUUID()))e.setCanceled(true); }
    @SubscribeEvent public static void drop(ItemTossEvent e) { if(locked(e.getPlayer().getUUID()))e.setCanceled(true); }

    public static void request(ServerPlayer player,Network.Request packet) {
        if (reader != null) return;
        UUID id=player.getUUID();long now=System.nanoTime();
        var rate=rates.get(id);
        if(rate==null||now-rate.since>1_000_000_000L)rate=new Rate(now,0);
        if(rate.count>=20){return;}
        rates.put(id,new Rate(rate.since,rate.count+1));
        try {
            var p=store.get(id);
            if(packet.body().getBytes(java.nio.charset.StandardCharsets.UTF_8).length>30000)throw new IllegalArgumentException("Profile packet too large");
            switch(packet.action()) {
                case "open" -> {if(locked(id))sendSetup(player);else Network.send(player,"card",p.copy(false));return;}
                case "setup" -> {if(p.complete)p.stage=0;begin(player);return;}
                case "resume" -> {begin(player);return;}
                case "edit" -> {editing.add(id);p.stage=3;sendSetup(player);return;}
                case "settings" -> {editing.add(id);Network.send(player,"settings",p.copy(false));return;}
                case "release" -> {
                    if(!p.complete||p.stage!=Profile.COMPLETE_STAGE)throw new IllegalArgumentException("Finish the setup first");
                    unlock(player,true);p.stage=Profile.REVIEW_STAGE;store.save(p);editing.remove(id);Network.send(player,"released",true);return;
                }
            }
            if(!editing.contains(id))throw new IllegalArgumentException("Open your profile before editing");
            String oldCountry=p.published.getOrDefault("nationality","");
            var body=DuCard.JSON.fromJson(packet.body(),JsonObject.class);
            var next=SetupFlow.update(p,packet.action(),body);
            p.fields=next.fields;p.visible=next.visible;p.spoken=next.spoken;p.subtitles=next.subtitles;
            p.stage=next.stage;p.complete=next.complete;p.published=next.published;p.publishedVisible=next.publishedVisible;
            if(packet.action().equals("finish")) {
                if(locked(id))finishDeadline.put(id,player.level().getServer().getTickCount()+900);
            }
            store.save(p);
            if(packet.action().equals("finish")&&!oldCountry.equals(p.fields.getOrDefault("nationality","")))
                NeoForge.EVENT_BUS.post(new NationalityChangedEvent(id,p.fields.getOrDefault("nationality","")));
            if(packet.action().equals("draft")||packet.action().equals("privacy"))Network.send(player,"saved",true);
            else sendSetup(player);
        }catch(Exception ex) { Network.send(player,"error",ex.getMessage()==null?"Invalid profile":ex.getMessage()); }
    }
    private static void sendSetup(ServerPlayer player) {
        var data=store.get(player.getUUID()).copy(false);data.setupLocked=locked(player.getUUID());
        Network.send(player,"setup",data);
    }
    @SubscribeEvent public static void commands(RegisterCommandsEvent e) {
        var root=Commands.literal("ducard").requires(source -> reader == null)
            .executes(c->{var p=c.getSource().getPlayerOrException();if(locked(p.getUUID()))sendSetup(p);else Network.send(p,"card",store.get(p.getUUID()).copy(false));return 1;});
        root.then(Commands.literal("setup").executes(c->{var p=c.getSource().getPlayerOrException();if(store.get(p.getUUID()).complete)store.get(p.getUUID()).stage=0;begin(p);return 1;}));
        root.then(Commands.literal("edit").executes(c->{request(c.getSource().getPlayerOrException(),new Network.Request("edit","{}"));return 1;}));
        root.then(Commands.literal("settings").executes(c->{request(c.getSource().getPlayerOrException(),new Network.Request("settings","{}"));return 1;}));
        root.then(Commands.literal("view").then(Commands.argument("player",EntityArgument.player()).executes(c->{
            var target=EntityArgument.getPlayer(c,"player");var profile=store.get(target.getUUID());
            if(!profile.complete)c.getSource().sendFailure(Component.literal("Character is not ready"));
            else Network.send(c.getSource().getPlayerOrException(),"public",profile.copy(true));return 1;
        })));
        root.then(Commands.literal("admin").requires(s->s.hasPermission(2))
            .then(Commands.literal("reload").executes(c->{
                var next = ServerConfig.load();
                if (next.profileReader != config.profileReader) {
                    c.getSource().sendFailure(Component.literal("Changing DuCard server mode requires a restart"));
                    return 0;
                }
                config=next;c.getSource().sendSuccess(()->Component.literal("DuCard reloaded"),true);return 1;
            }))
            .then(Commands.literal("reset").then(Commands.argument("player",EntityArgument.player()).executes(c->{
                var target=EntityArgument.getPlayer(c,"player");var p=store.get(target.getUUID());p.complete=false;p.stage=0;p.fields.clear();p.published.clear();p.publishedVisible.clear();p.visible=new LinkedHashSet<>(Set.of("name","nationality","photo"));p.spoken="en_us";p.subtitles="en_us";store.save(p);begin(target);return 1;
            }))));
        e.getDispatcher().register(root);
    }
}
