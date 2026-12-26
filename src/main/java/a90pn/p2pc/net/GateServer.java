package a90pn.p2pc.net;

import a90pn.p2pc.client.HostSettings;
import a90pn.p2pc.client.Lang;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;

import java.util.*;

/**
 * 房主侧的加入验证闸门。
 *
 * <p>开启后，玩家进入世界会先被放进「待审核」状态：加失明、缓慢、隐身，并把请求交给房主在社交界面里
 * 允许或拒绝。没有回应握手（没装 P2PC 或版本过低）的玩家、队列超过上限的玩家都会被直接踢出。</p>
 *
 * <p>所有方法都必须在服务端主线程调用。</p>
 */
public final class GateServer {
    private GateServer() {
    }

    /** 队列里最多几个人；超出的直接拒绝。 */
    public static final int MAX_PENDING = 3;
    /** 登录后等待客户端握手的时长。 */
    private static final long HANDSHAKE_TIMEOUT_MS = 3000L;
    /** 拒绝后等客户端自行退出的时长，超时强踢。 */
    private static final long DENY_KICK_MS = 2000L;

    private record Pending(UUID id, String name, long since) {
    }

    /** 已通过审核的玩家。 */
    private static final Set<UUID> approved = new HashSet<>();
    /** 已发送待审核消息、等待房主决定的队列（按到达顺序）。 */
    private static final List<Pending> queue = new ArrayList<>();
    /** 已加入世界但还没完成握手的玩家 → 截止时间。 */
    private static final Map<UUID, Long> handshakes = new HashMap<>();
    /** 已拒绝但还没断开的玩家 → 强制踢出时间。 */
    private static final Map<UUID, Long> kicking = new HashMap<>();

    /** 新玩家登录：开启加入验证时进入待审核流程。 */
    public static void onPlayerJoin(MinecraftServer server, ServerPlayer player) {
        if (!HostSettings.gateEnabled()) {
            return;
        }
        // 本地玩家（单人存档的主人 / 房主本人）不经过加入验证，否则进自己存档也会被当成申请者。
        // 1.21.11 起 isSingleplayerOwner 的参数从 GameProfile 换成了 NameAndId。
        //? if <1.21.11 {
        if (server.isSingleplayerOwner(player.getGameProfile())) {
            return;
        }
        //?} else {
        /*if (server.isSingleplayerOwner(player.nameAndId())) {
            return;
        }
        *///?}
        UUID id = player.getUUID();
        approved.remove(id);
        queue.removeIf(entry -> entry.id.equals(id));
        handshakes.put(id, System.currentTimeMillis() + HANDSHAKE_TIMEOUT_MS);
        // 先通知对端「这里是 P2PC 房主，需要审核」，等它回 C2S_JOIN 再施加限制，
        // 这样原版客户端（不回包）只会被握手超时踢出，不会先闪一堆效果。
        GateNet.sendToPlayer(player, GateProtocol.pack(GateProtocol.S2C_HELLO));
    }

    /** 客户端回报「我是 P2PC，请求审核」。 */
    public static void onClientMessage(ServerPlayer player, String body) {
        if (player == null || body == null || GateProtocol.version(body) != GateProtocol.VERSION) {
            return;
        }
        String action = GateProtocol.action(body);
        UUID id = player.getUUID();
        if (GateProtocol.C2S_JOIN.equals(action)) {
            handshakes.remove(id);
            if (approved.contains(id)) {
                GateNet.sendToPlayer(player, GateProtocol.pack(GateProtocol.S2C_ACCEPT));
                return;
            }
            // 队列最多 3 个元素，普通循环比 stream 少一次每次握手都会发生的分配。
            for (Pending entry : queue) {
                if (entry.id.equals(id)) {
                    return;
                }
            }
            if (queue.size() >= MAX_PENDING) {
                GateNet.sendToPlayer(player, GateProtocol.pack(GateProtocol.S2C_BUSY));
                scheduleKick(player, Lang.s("p2pc.gate.busy"));
                return;
            }
            queue.add(new Pending(id, player.getName().getString(), System.currentTimeMillis()));
            applyRestrictions(player);
            GateClient.notifyHostRequest(player.getName().getString());
            return;
        }
        if (GateProtocol.C2S_CANCEL.equals(action)) {
            queue.removeIf(entry -> entry.id.equals(id));
            approved.remove(id);
            handshakes.remove(id);
        }
    }

    /** 玩家断开：清掉所有状态。 */
    public static void onPlayerLeave(ServerPlayer player) {
        UUID id = player.getUUID();
        queue.removeIf(entry -> entry.id.equals(id));
        handshakes.remove(id);
        kicking.remove(id);
        approved.remove(id);
    }

    /** 房主点了「允许」。 */
    public static void approve(ServerPlayer player) {
        if (player == null) {
            return;
        }
        UUID id = player.getUUID();
        queue.removeIf(entry -> entry.id.equals(id));
        approved.add(id);
        clearRestrictions(player);
        GateNet.sendToPlayer(player, GateProtocol.pack(GateProtocol.S2C_ACCEPT));
    }

    /** 房主点了「拒绝」：先让客户端自己退，2 秒后仍未退就强踢。 */
    public static void deny(ServerPlayer player) {
        if (player == null) {
            return;
        }
        UUID id = player.getUUID();
        queue.removeIf(entry -> entry.id.equals(id));
        approved.remove(id);
        clearRestrictions(player);
        GateNet.sendToPlayer(player, GateProtocol.pack(GateProtocol.S2C_DENY, Lang.s("p2pc.gate.denied")));
        scheduleKick(player, Lang.s("p2pc.gate.denied"));
    }

    /** 队列里的请求（按到达顺序）；只应该展示第一个，其余用于计数。 */
    public static List<ServerPlayer> pendingPlayers(MinecraftServer server) {
        List<ServerPlayer> players = new ArrayList<>();
        for (Pending entry : queue) {
            ServerPlayer player = server.getPlayerList().getPlayer(entry.id);
            if (player != null) {
                players.add(player);
            }
        }
        return players;
    }

    /** 房主端每 tick 调用：处理握手超时与延迟踢人。 */
    public static void tick(MinecraftServer server) {
        // 绝大多数时候两个表都是空的（没开加入验证/没人申请），直接跳过本轮 tick。
        if (handshakes.isEmpty() && kicking.isEmpty()) {
            return;
        }
        long now = System.currentTimeMillis();
        handshakes.entrySet().removeIf(entry -> {
            if (now < entry.getValue()) {
                return false;
            }
            ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());
            if (player != null) {
                player.connection.disconnect(Lang.c("p2pc.gate.need_mod"));
            }
            return true;
        });
        kicking.entrySet().removeIf(entry -> {
            if (now < entry.getValue()) {
                return false;
            }
            ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());
            if (player != null) {
                player.connection.disconnect(Lang.c("p2pc.gate.denied"));
            }
            return true;
        });
    }

    private static void scheduleKick(ServerPlayer player, String reason) {
        kicking.put(player.getUUID(), System.currentTimeMillis() + DENY_KICK_MS);
    }

    private static void applyRestrictions(ServerPlayer player) {
        // 失明 + 不能走 + 别人看不见：足够应付「先别乱跑」的需求，且不需要每 tick 干预。
        player.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, Integer.MAX_VALUE, 1, false, false, false));
        //? if <1.21.11 {
        player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, Integer.MAX_VALUE, 250, false, false, false));
        player.addEffect(new MobEffectInstance(MobEffects.JUMP, Integer.MAX_VALUE, 128, false, false, false));
        //?} else {
        /*player.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, Integer.MAX_VALUE, 250, false, false, false));
        player.addEffect(new MobEffectInstance(MobEffects.JUMP_BOOST, Integer.MAX_VALUE, 128, false, false, false));
        *///?}
        player.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, Integer.MAX_VALUE, 1, false, false, false));
    }

    private static void clearRestrictions(ServerPlayer player) {
        player.removeEffect(MobEffects.BLINDNESS);
        //? if <1.21.11 {
        player.removeEffect(MobEffects.MOVEMENT_SLOWDOWN);
        player.removeEffect(MobEffects.JUMP);
        //?} else {
        /*player.removeEffect(MobEffects.SLOWNESS);
        player.removeEffect(MobEffects.JUMP_BOOST);
        *///?}
        player.removeEffect(MobEffects.INVISIBILITY);
    }

}
