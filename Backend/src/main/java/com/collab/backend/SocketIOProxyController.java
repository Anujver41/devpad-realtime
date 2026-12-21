package com.collab.backend;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.Enumeration;
import java.util.Set;

/**
 * Proxies Engine.IO / Socket.IO HTTP polling requests on port 3000 to the Netty-SocketIO server.
 */
@RestController
public class SocketIOProxyController {

    private static final Set<String> HOP_BY_HOP_HEADERS = Set.of(
            "connection", "keep-alive", "proxy-authenticate", "proxy-authorization",
            "te", "trailers", "transfer-encoding", "upgrade", "host", "content-length"
    );

    private final HttpClient httpClient = HttpClient.newHttpClient();

    @Value("${socketio.port:3001}")
    private int socketIoPort;

    @RequestMapping(value = "/socket.io/**", headers = "!Upgrade")
    public ResponseEntity<byte[]> proxySocketIO(
            HttpServletRequest request,
            @RequestBody(required = false) byte[] body
    ) throws IOException, InterruptedException {
        String query = request.getQueryString();
        String targetUrl = "http://127.0.0.1:" + socketIoPort + request.getRequestURI()
                + (query != null ? "?" + query : "");

        HttpRequest.BodyPublisher publisher = (body != null && body.length > 0)
                ? HttpRequest.BodyPublishers.ofByteArray(body)
                : HttpRequest.BodyPublishers.noBody();

        HttpRequest.Builder builder = HttpRequest.newBuilder()
                .uri(URI.create(targetUrl))
                .method(request.getMethod(), publisher);

        Enumeration<String> headerNames = request.getHeaderNames();
        while (headerNames.hasMoreElements()) {
            String name = headerNames.nextElement();
            if (!HOP_BY_HOP_HEADERS.contains(name.toLowerCase())) {
                Enumeration<String> values = request.getHeaders(name);
                while (values.hasMoreElements()) {
                    builder.header(name, values.nextElement());
                }
            }
        }

        HttpResponse<byte[]> upstreamResponse = httpClient.send(
                builder.build(),
                HttpResponse.BodyHandlers.ofByteArray()
        );

        HttpHeaders responseHeaders = new HttpHeaders();
        upstreamResponse.headers().map().forEach((name, values) -> {
            if (!HOP_BY_HOP_HEADERS.contains(name.toLowerCase())) {
                responseHeaders.addAll(name, values);
            }
        });

        return new ResponseEntity<>(
                upstreamResponse.body(),
                responseHeaders,
                HttpStatusCode.valueOf(upstreamResponse.statusCode())
        );
    }
}

