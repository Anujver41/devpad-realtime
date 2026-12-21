package com.collab.backend;

import com.corundumstudio.socketio.SocketIOClient;
import com.corundumstudio.socketio.SocketIONamespace;
import com.corundumstudio.socketio.SocketIOServer;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Hosts the Yjs-compatible Socket.IO namespace (/yjs|monaco) for collaborative editing.
 */
@Service
public class YSocketIOService {

    private static final byte[] EMPTY_STATE_VECTOR = new byte[]{0};

    private final SocketIOServer server;
    private final Map<String, List<byte[]>> roomUpdates = new ConcurrentHashMap<>();
    private final Map<String, Map<UUID, byte[]>> roomAwareness = new ConcurrentHashMap<>();

    public YSocketIOService(SocketIOServer server) {
        this.server = server;
    }

    @PostConstruct
    public void start() {
        registerRoomNamespace("/yjs|monaco");
        server.start();
    }

    @PreDestroy
    public void stop() {
        server.stop();
    }

    private void registerRoomNamespace(String namespaceName) {
        SocketIONamespace namespace = server.addNamespace(namespaceName);
        List<byte[]> updates = roomUpdates.computeIfAbsent(namespaceName, k -> new CopyOnWriteArrayList<>());
        Map<UUID, byte[]> awarenessByClient = roomAwareness.computeIfAbsent(namespaceName, k -> new ConcurrentHashMap<>());

        namespace.addConnectListener(client -> {
            // Replay stored updates and active awareness states to newly joined clients
            for (byte[] update : updates) {
                client.sendEvent("sync-step-2", (Object) update);
            }
            for (byte[] awareness : awarenessByClient.values()) {
                client.sendEvent("awareness-update", (Object) awareness);
            }
            client.sendEvent("sync-step-1", (Object) EMPTY_STATE_VECTOR);
        });

        namespace.addDisconnectListener(client -> awarenessByClient.remove(client.getSessionId()));

        namespace.addEventListener("sync-step-1", byte[].class, (client, data, ackSender) -> {
            broadcastToOthers(namespace, client, "sync-step-1", data);
            for (byte[] update : updates) {
                client.sendEvent("sync-step-2", (Object) update);
            }
        });

        namespace.addEventListener("sync-step-2", byte[].class, (client, data, ackSender) -> {
            if (data != null && data.length > 0) {
                updates.add(data);
                broadcastToOthers(namespace, client, "sync-step-2", data);
            }
        });

        namespace.addEventListener("sync-update", byte[].class, (client, data, ackSender) -> {
            if (data != null && data.length > 0) {
                updates.add(data);
                broadcastToOthers(namespace, client, "sync-update", data);
            }
        });

        namespace.addEventListener("awareness-update", byte[].class, (client, data, ackSender) -> {
            if (data != null) {
                awarenessByClient.put(client.getSessionId(), data);
                broadcastToOthers(namespace, client, "awareness-update", data);
            }
        });
    }

    private void broadcastToOthers(SocketIONamespace namespace, SocketIOClient sender, String event, byte[] payload) {
        for (SocketIOClient other : namespace.getAllClients()) {
            if (!other.getSessionId().equals(sender.getSessionId())) {
                other.sendEvent(event, (Object) payload);
            }
        }
    }
}

