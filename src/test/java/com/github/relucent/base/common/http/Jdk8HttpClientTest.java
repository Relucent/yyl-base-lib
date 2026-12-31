package com.github.relucent.base.common.http;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import com.github.relucent.base.common.http.jdk8.HttpClient;
import com.github.relucent.base.common.http.jdk8.HttpHeaders;
import com.github.relucent.base.common.http.jdk8.HttpRequest;
import com.github.relucent.base.common.http.jdk8.HttpRequest.BodyPublishers;
import com.github.relucent.base.common.http.jdk8.HttpResponse;
import com.sun.net.httpserver.HttpServer;

/**
 * jdk8.HttpClient 回归测试（覆盖 PATCH、重定向、空请求体、响应头不可变、关闭语义等边界场景）。
 */
@SuppressWarnings("restriction")
public class Jdk8HttpClientTest {

    private HttpServer server;
    private String base;

    @Before
    public void setUp() throws IOException {
        server = HttpServer.create(new InetSocketAddress(0), 0);
        server.createContext("/echo", exchange -> {
            byte[] buf = new byte[4096];
            int n;
            ByteArrayOutputStream received = new ByteArrayOutputStream();
            try (InputStream in = exchange.getRequestBody()) {
                while ((n = in.read(buf)) != -1) {
                    received.write(buf, 0, n);
                }
            }
            exchange.getResponseHeaders().add("X-Test", "a");
            exchange.getResponseHeaders().add("X-Test", "b");
            String text = exchange.getRequestMethod() + "|"
                    + exchange.getRequestHeaders().getFirst("Content-Length") + "|"
                    + new String(received.toByteArray(), StandardCharsets.UTF_8);
            byte[] resp = text.getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(200, resp.length);
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(resp);
            }
        });
        server.createContext("/302", exchange -> {
            exchange.getResponseHeaders().add("Location", base + "/echo");
            exchange.sendResponseHeaders(302, -1);
        });
        server.createContext("/307", exchange -> {
            exchange.getResponseHeaders().add("Location", base + "/echo");
            exchange.sendResponseHeaders(307, -1);
        });
        server.start();
        base = "http://localhost:" + server.getAddress().getPort();
    }

    @After
    public void tearDown() {
        if (server != null) {
            server.stop(0);
        }
    }

    @Test
    public void testPatchThrowsUnsupportedOperationException() throws IOException {
        HttpClient client = HttpClient.newHttpClient();
        try {
            client.send(HttpRequest.newBuilder().uri(base + "/echo")
                    .method(HttpMethod.PATCH, BodyPublishers.ofString("x")).build(),
                    HttpResponse.BodyHandlers.ofString());
            fail("PATCH 应抛出 UnsupportedOperationException");
        } catch (UnsupportedOperationException expected) {
            // 期望：JDK8 的 HttpURLConnection 不支持 PATCH
        }
    }

    @Test
    public void testGetWithBodyRejected() {
        try {
            HttpRequest.newBuilder().uri(base + "/echo")
                    .method(HttpMethod.GET, BodyPublishers.ofString("x")).build();
            fail("GET 携带请求体应抛出 IllegalArgumentException");
        } catch (IllegalArgumentException expected) {
            // 期望：防止 HttpURLConnection 把 GET 静默改成 POST
        }
    }

    @Test
    public void testPostWithBodyRedirectReturnsResponseInsteadOfThrowing() throws IOException {
        HttpClient client = HttpClient.newHttpClient();
        HttpResponse<String> resp302 = client.send(HttpRequest.newBuilder().uri(base + "/302")
                .POST(BodyPublishers.ofString("payload")).build(), HttpResponse.BodyHandlers.ofString());
        assertEquals(302, resp302.statusCode());
        HttpResponse<String> resp307 = client.send(HttpRequest.newBuilder().uri(base + "/307")
                .POST(BodyPublishers.ofString("payload")).build(), HttpResponse.BodyHandlers.ofString());
        assertEquals(307, resp307.statusCode());
    }

    @Test
    public void testPostWithoutBodyStillFollowsRedirect() throws IOException {
        HttpClient client = HttpClient.newBuilder().followRedirects(true).build();
        HttpResponse<String> resp = client.send(HttpRequest.newBuilder().uri(base + "/302")
                .POST(BodyPublishers.noBody()).build(), HttpResponse.BodyHandlers.ofString());
        assertEquals(200, resp.statusCode());
    }

    @Test
    public void testPostEmptyBodySendsContentLengthZero() throws IOException {
        HttpClient client = HttpClient.newHttpClient();
        HttpResponse<String> resp = client.send(HttpRequest.newBuilder().uri(base + "/echo")
                .POST(BodyPublishers.noBody()).build(), HttpResponse.BodyHandlers.ofString());
        assertEquals("POST|0|", resp.body());
    }

    @Test
    public void testResponseHeaderValuesUnmodifiable() throws IOException {
        HttpClient client = HttpClient.newHttpClient();
        HttpResponse<String> resp = client.send(HttpRequest.newBuilder().uri(base + "/echo").GET().build(),
                HttpResponse.BodyHandlers.ofString());
        HttpHeaders headers = resp.headers();
        assertTrue(headers.allValues("X-Test").size() >= 1);
        try {
            headers.allValues("x-test").add("injected");
            fail("响应头值列表应不可修改");
        } catch (UnsupportedOperationException expected) {
            // 期望：HttpHeaders 构建后不可变
        }
    }

    @Test
    public void testCallerSuppliedExecutorNotShutDownByClose() throws Exception {
        ExecutorService pool = Executors.newSingleThreadExecutor();
        HttpClient client = HttpClient.newBuilder().executor(pool).build();
        HttpResponse<String> resp = client.sendAsync(HttpRequest.newBuilder().uri(base + "/echo").GET().build(),
                HttpResponse.BodyHandlers.ofString()).get();
        assertEquals(200, resp.statusCode());
        client.close();
        assertFalse("调用方传入的线程池不应被 close() 关闭", pool.isShutdown());
        pool.shutdownNow();
    }

    @Test
    public void testSendAfterCloseRejected() throws Exception {
        HttpClient client = HttpClient.newHttpClient();
        client.close();
        try {
            client.send(HttpRequest.newBuilder().uri(base + "/echo").GET().build(),
                    HttpResponse.BodyHandlers.ofString());
            fail("关闭后同步请求应抛出 IOException");
        } catch (IOException expected) {
            // 期望：客户端已关闭
        }
        CompletableFuture<HttpResponse<String>> future = client.sendAsync(
                HttpRequest.newBuilder().uri(base + "/echo").GET().build(), HttpResponse.BodyHandlers.ofString());
        assertTrue(future.isCompletedExceptionally());
        try {
            future.get();
            fail("关闭后异步请求应以异常完成");
        } catch (ExecutionException e) {
            assertTrue(e.getCause() instanceof IOException);
        }
    }
}
