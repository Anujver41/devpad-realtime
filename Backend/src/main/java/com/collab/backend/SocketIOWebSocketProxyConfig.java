package com.collab.backend;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.socket.BinaryMessage;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.client.standard.StandardWebSocketClient;
import org.springframework.web.socket.config.annotation.EnableWebSocket;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;
import org.springframework.web.socket.handler.AbstractWebSocketHandler;
import org.springframework.web.socket.server.standard.ServletServerContainerFactoryBean;

import java.io.IOException;
import java.net.URI;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Proxies Socket.IO WebSocket upgrade connections on port 3000 to the Netty-SocketIO server.
 */
@Configuration
@EnableWebSocket
public class SocketIOWebSocketProxyConfig implements WebSocketConfigurer {

    @Value("${socketio.port:3001}")
    private int socketIoPort;

    @Override
    public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
        registry.addHandler(new RelayWebSocketHandler(socketIoPort), "/socket.io/**")
                .setAllowedOrigins("*");
    }

    @Bean
    public ServletServerContainerFactoryBean createWebSocketContainer() {
        ServletServerContainerFactoryBean container = new ServletServerContainerFactoryBean();
        container.setMaxTextMessageBufferSize(1024 * 1024);
        container.setMaxBinaryMessageBufferSize(1024 * 1024);
        return container;
    }

    private static class RelayWebSocketHandler extends AbstractWebSocketHandler {

        private final int socketIoPort;
        private final StandardWebSocketClient client = new StandardWebSocketClient();
        private final Map<String, WebSocketSession> upstreamSessions = new ConcurrentHashMap<>();

        RelayWebSocketHandler(int socketIoPort) {
            this.socketIoPort = socketIoPort;
        }

        @Override
        public void afterConnectionEstablished(WebSocketSession clientSession) throws Exception {
            URI clientUri = clientSession.getUri();
            String path = clientUri != null ? clientUri.getRawPath() : "/socket.io/";
            String query = (clientUri != null && clientUri.getRawQuery() != null)
                    ? "?" + clientUri.getRawQuery()
                    : "";
            String targetUri = "ws://127.0.0.1:" + socketIoPort + path + query;

            WebSocketSession upstreamSession = client.execute(new AbstractWebSocketHandler() {
                @Override
                protected void handleTextMessage(WebSocketSession session, TextMessage message) throws Exception {
                    if (clientSession.isOpen()) {
                        clientSession.sendMessage(message);
                    }
                }

                @Override
                protected void handleBinaryMessage(WebSocketSession session, BinaryMessage message) throws Exception {
                    if (clientSession.isOpen()) {
                        clientSession.sendMessage(message);
                    }
                }

                @Override
                public void afterConnectionClosed(WebSocketSession session, CloseStatus status) throws Exception {
                    upstreamSessions.remove(clientSession.getId());
                    if (clientSession.isOpen()) {
                        clientSession.close(status);
                    }
                }
            }, targetUri).get();

            upstreamSessions.put(clientSession.getId(), upstreamSession);
        }

        @Override
        protected void handleTextMessage(WebSocketSession clientSession, TextMessage message) throws Exception {
            WebSocketSession upstream = upstreamSessions.get(clientSession.getId());
            if (upstream != null && upstream.isOpen()) {
                upstream.sendMessage(message);
            }
        }

        @Override
        protected void handleBinaryMessage(WebSocketSession clientSession, BinaryMessage message) throws Exception {
            WebSocketSession upstream = upstreamSessions.get(clientSession.getId());
            if (upstream != null && upstream.isOpen()) {
                upstream.sendMessage(message);
            }
        }

        @Override
        public void afterConnectionClosed(WebSocketSession clientSession, CloseStatus status) throws Exception {
            WebSocketSession upstream = upstreamSessions.remove(clientSession.getId());
            if (upstream != null && upstream.isOpen()) {
                try {
                    upstream.close(status);
                } catch (IOException ignored) {
                }
            }
        }
    }
}

