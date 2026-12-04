package com.arthou.ducard;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.network.PacketDistributor;
import net.minecraft.server.level.ServerPlayer;
import com.arthou.ducard.server.SetupServer;
import com.arthou.ducard.data.LobbyWire;
import net.minecraft.resources.ResourceLocation;
import java.util.function.Consumer;

/** Bounded payloads. No client classes are linked by the common bootstrap. */
public final class Network {
    public static Consumer<Reply> client = ignored -> {};
    public static Consumer<LobbyPayload> lobbyClient = ignored -> {};
    public record LobbyPayload(byte[] data) implements CustomPacketPayload {
        public static final Type<LobbyPayload> TYPE = new Type<>(ResourceLocation.parse(LobbyWire.CHANNEL));
        public static final StreamCodec<FriendlyByteBuf,LobbyPayload> CODEC = StreamCodec.of(
            (buffer,payload) -> buffer.writeBytes(payload.data()),
            buffer -> {
                if (buffer.readableBytes() > LobbyWire.MAX_FRAME) throw new IllegalArgumentException("DuCard frame too large");
                var bytes = new byte[buffer.readableBytes()];
                buffer.readBytes(bytes);
                return new LobbyPayload(bytes);
            });
        @Override public Type<LobbyPayload> type() { return TYPE; }
    }
    public record Request(String action, String body) implements CustomPacketPayload {
        public static final Type<Request> TYPE = new Type<>(DuCard.id("request"));
        public static final StreamCodec<FriendlyByteBuf, Request> CODEC = StreamCodec.of(
            (b,p) -> { b.writeUtf(p.action, 16); b.writeUtf(p.body, 30000); },
            b -> new Request(b.readUtf(16), b.readUtf(30000)));
        public Type<Request> type() { return TYPE; }
    }
    public record Reply(String action, String body) implements CustomPacketPayload {
        public static final Type<Reply> TYPE = new Type<>(DuCard.id("reply"));
        public static final StreamCodec<FriendlyByteBuf, Reply> CODEC = StreamCodec.of(
            (b,p) -> { b.writeUtf(p.action,16); b.writeUtf(p.body,100000); },
            b -> new Reply(b.readUtf(16), b.readUtf(100000)));
        public Type<Reply> type() { return TYPE; }
    }
    public static void register(RegisterPayloadHandlersEvent e) {
        var r = e.registrar("1");
        if (FMLEnvironment.dist.isClient()) r = r.optional();
        r.playToServer(Request.TYPE, Request.CODEC, (p,c) -> {
            if (c.player() instanceof ServerPlayer player) SetupServer.request(player,p);
        });
        r.playToClient(Reply.TYPE, Reply.CODEC, (p,c) -> client.accept(p));
        r.optional().playBidirectional(LobbyPayload.TYPE, LobbyPayload.CODEC, (p,c) -> {
            if (c.flow().isClientbound()) lobbyClient.accept(p);
        });
    }
    public static void send(ServerPlayer p, String action, Object body) {
        PacketDistributor.sendToPlayer(p, new Reply(action, DuCard.JSON.toJson(body)));
    }
}
