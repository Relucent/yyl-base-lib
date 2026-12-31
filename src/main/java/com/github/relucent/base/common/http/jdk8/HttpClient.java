package com.github.relucent.base.common.http.jdk8;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.Proxy;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

import javax.net.ssl.HttpsURLConnection;

import com.github.relucent.base.common.concurrent.NamedThreadFactory;
import com.github.relucent.base.common.http.HttpMethod;
import com.github.relucent.base.common.http.jdk8.HttpRequest.BodyPublisher;
import com.github.relucent.base.common.http.jdk8.HttpResponse.BodyHandler;
import com.github.relucent.base.common.http.jdk8.HttpResponse.BodySubscriber;
import com.github.relucent.base.common.http.jdk8.HttpResponse.ResponseInfo;
import com.github.relucent.base.common.http.jdk8.internal.HttpResponseImpl;
import com.github.relucent.base.common.http.jdk8.internal.HttpResponseInfoImpl;
import com.github.relucent.base.common.io.IoUtil;
import com.github.relucent.base.common.lang.StringUtil;
import com.github.relucent.base.common.net.SslUtil;

/**
 * HTTP 客户端（JDK8 版实现，基于 {@link HttpURLConnection}）。<br>
 * API 风格参考 JDK21 的 {@code java.net.http.HttpClient}，但只实现常用子集，主要限制如下：<br>
 * 1. 仅支持 HTTP/1.1，不支持 HTTP/2、Cookie、鉴权、自定义 SSLContext（只提供全局跳过校验）；<br>
 * 2. 不支持 PATCH 方法（JDK8 的 HttpURLConnection 不支持），发送时抛 {@link UnsupportedOperationException}；<br>
 * 3. 默认不跟随重定向（与 JDK21 的 {@code Redirect.NEVER} 对齐），可通过 {@code followRedirects(true)} 开启；开启后仅对无请求体的请求生效，<br>
 *    带请求体时受流式模式限制无法重放请求体，3xx 响应原样返回，由调用方按 Location 自行处理；<br>
 * 4. 异步请求基于线程池阻塞 IO 实现，取消返回的 Future 不会中断正在进行的 IO。<br>
 */
public class HttpClient implements AutoCloseable {

    /** 默认 User-Agent，请求未显式设置时自动补上 */
    private static final String DEFAULT_USER_AGENT = "Mozilla/5.0";
    /** 默认异步执行线程池核心线程数下限 */
    private static final int DEFAULT_CORE_POOL_SIZE = Math.max(4, Runtime.getRuntime().availableProcessors() * 2);
    /** 默认异步执行线程池最大线程数 */
    private static final int MAX_POOL_SIZE = 200;
    /** 默认异步执行线程池任务队列容量 */
    private static final int QUEUE_CAPACITY = 1024;

    private final ExecutorService executor;
    /** 线程池是否由客户端自行创建（为 true 时由 {@link #close()} 负责关闭） */
    private final boolean ownsExecutor;
    private final Proxy proxy;
    private final int connectTimeoutMillis;
    private final int readTimeoutMillis;
    private final boolean ignoreSslVerification;
    private final boolean followRedirects;
    private final String userAgent;
    /** 客户端是否已关闭 */
    private volatile boolean closed;

    private HttpClient(Builder builder) {
        if (builder.executor != null) {
            // 调用方传入的线程池由调用方负责关闭，close() 不关闭它，避免影响共享同一线程池的其他调用方
            this.executor = builder.executor;
            this.ownsExecutor = false;
        } else {
            this.executor = createDefaultExecutor();
            this.ownsExecutor = true;
        }
        this.proxy = builder.proxy;
        this.connectTimeoutMillis = builder.connectTimeoutMillis;
        this.readTimeoutMillis = builder.readTimeoutMillis;
        this.ignoreSslVerification = builder.ignoreSslVerification;
        this.followRedirects = builder.followRedirects;
        this.userAgent = builder.userAgent;
    }

    /**
     * 创建默认客户端，等价于 {@code newBuilder().build()}。<br>
     * @return HTTP 客户端
     */
    public static HttpClient newHttpClient() {
        return newBuilder().build();
    }

    /**
     * 创建客户端构造器。<br>
     * @return 客户端构造器
     */
    public static Builder newBuilder() {
        return new Builder();
    }

    /**
     * 同步请求
     * @param <T>     响应体类型
     * @param request 请求对象
     * @param handler 响应内容处理
     * @return 响应对象
     * @throws IOException                   网络异常、文件流读写异常，或客户端已关闭
     * @throws UnsupportedOperationException 请求方法不受支持（如 PATCH）
     */
    public <T> HttpResponse<T> send(HttpRequest request, BodyHandler<T> handler) throws IOException {
        return sendInternal(request, handler);
    }

    /**
     * 异步请求。<br>
     * 客户端已关闭时返回的 Future 以 IOException 异常完成；线程池拒绝任务时以 {@link RejectedExecutionException} 异常完成；<br>
     * 取消 Future 只会让结果作废，不会中断正在进行的阻塞 IO。<br>
     * @param <T>     响应体类型
     * @param request 请求对象
     * @param handler 响应内容处理
     * @return 异步计算的结果
     */
    public <T> CompletableFuture<HttpResponse<T>> sendAsync(HttpRequest request, BodyHandler<T> handler) {
        final CompletableFuture<HttpResponse<T>> future = new CompletableFuture<>();
        if (closed) {
            future.completeExceptionally(new IOException("HttpClient is closed"));
            return future;
        }
        try {
            executor.execute(() -> {
                try {
                    future.complete(sendInternal(request, handler));
                } catch (Throwable e) {
                    future.completeExceptionally(e);
                }
            });
        } catch (RejectedExecutionException e) {
            // 线程池已满或已关闭：让 Future 异常完成，而不是把异常从 sendAsync 同步抛出
            future.completeExceptionally(e);
        }
        return future;
    }

    /**
     * 关闭客户端。<br>
     * 关闭后不再接受新请求：同步请求抛 IOException，异步请求的 Future 以 IOException 异常完成。<br>
     * 仅当线程池由客户端自行创建时才在此关闭，并最多等待 30 秒让进行中的异步任务完成；<br>
     * 调用方传入的线程池由调用方自行管理，不会被关闭。<br>
     */
    @Override
    public void close() {
        closed = true;
        if (!ownsExecutor) {
            return;
        }
        executor.shutdown();
        try {
            if (!executor.awaitTermination(30, TimeUnit.SECONDS)) {
                executor.shutdownNow();
            }
        } catch (InterruptedException e) {
            executor.shutdownNow();
            Thread.currentThread().interrupt();
        }
    }

    /**
     * 创建客户端自有的异步执行线程池。<br>
     * 线程按需创建，使用有界队列与线程数上限，空闲线程 60 秒后回收；<br>
     * 池满时以 AbortPolicy 拒绝任务，而不使用 CallerRunsPolicy，避免异步请求退化为在调用线程同步执行。<br>
     * @return 异步执行线程池
     */
    private static ExecutorService createDefaultExecutor() {
        ThreadPoolExecutor pool = new ThreadPoolExecutor(//
                DEFAULT_CORE_POOL_SIZE, MAX_POOL_SIZE, //
                60L, TimeUnit.SECONDS, //
                new LinkedBlockingQueue<Runnable>(QUEUE_CAPACITY), //
                new NamedThreadFactory("http-client", true), //
                new ThreadPoolExecutor.AbortPolicy()//
        );
        pool.allowCoreThreadTimeOut(true);
        return pool;
    }

    /**
     * 请求处理
     * @param <T>     响应体类型
     * @param request 请求对象
     * @param handler 响应内容处理
     * @return 响应对象
     * @throws IOException 网络异常，或者文件流读写异常
     */
    private <T> HttpResponse<T> sendInternal(HttpRequest request, BodyHandler<T> handler) throws IOException {
        if (closed) {
            throw new IOException("HttpClient is closed");
        }
        String method = request.method();
        if (HttpMethod.PATCH.matches(method)) {
            // JDK8 的 HttpURLConnection 只允许 GET/POST/HEAD/OPTIONS/PUT/DELETE/TRACE，PATCH 会触发 ProtocolException
            throw new UnsupportedOperationException("PATCH is not supported by HttpURLConnection on JDK8");
        }

        HttpURLConnection conn;
        if (proxy != null) {
            conn = (HttpURLConnection) request.uri().toURL().openConnection(proxy);
        } else {
            conn = (HttpURLConnection) request.uri().toURL().openConnection();
        }

        InputStream responseStream = null;
        try {
            if (conn instanceof HttpsURLConnection && ignoreSslVerification) {
                ((HttpsURLConnection) conn).setSSLSocketFactory(SslUtil.SKIP_SSL_SOCKET_FACTORY);
                ((HttpsURLConnection) conn).setHostnameVerifier(SslUtil.SKIP_HOSTNAME_VERIFIER);
            }

            conn.setConnectTimeout(connectTimeoutMillis);
            conn.setReadTimeout(readTimeoutMillis);
            conn.setRequestMethod(method);
            conn.setDoInput(true);

            HttpHeaders requestHeaders = request.headers();
            // 设置请求头
            for (Map.Entry<String, List<String>> e : requestHeaders.map().entrySet()) {
                String key = e.getKey();

                // 跳过，Content-Length 由 HttpURLConnection 自动管理
                if ("Content-Length".equalsIgnoreCase(key)) {
                    continue;
                }

                for (String val : e.getValue()) {
                    conn.addRequestProperty(key, val);
                }
            }

            // 默认 User-Agent：请求未显式设置时补上，便于服务端识别/统计
            if (StringUtil.isEmpty(requestHeaders.firstValue("User-Agent"))) {
                conn.setRequestProperty("User-Agent", userAgent);
            }

            BodyPublisher bodyPublisher = request.bodyPublisher();
            long contentLength = bodyPublisher == null ? 0 : bodyPublisher.contentLength();
            if (StringUtil.isEmpty(requestHeaders.firstValue("Content-Type")) && bodyPublisher != null
                    && StringUtil.isNotBlank(bodyPublisher.contentType())) {
                conn.setRequestProperty("Content-Type", bodyPublisher.contentType());
            }

            // 流式请求体模式下 HttpURLConnection 无法重放请求体，开启自动重定向会在遇到 3xx 时抛
            // HttpRetryException；此时禁用自动重定向，让 3xx 响应原样返回，由调用方按 Location 自行处理。
            boolean streaming = contentLength != 0;
            conn.setInstanceFollowRedirects(followRedirects && !streaming);

            if (contentLength != 0) {
                // > 0：已知长度，用定长模式；< 0：长度未知（如 multipart），走分块模式
                if (contentLength > 0) {
                    conn.setFixedLengthStreamingMode(contentLength);
                } else {
                    conn.setChunkedStreamingMode(8192);// (8KB)
                }
                conn.setDoOutput(true);
                // try-with-resources 保证输出流被关闭
                try (OutputStream os = conn.getOutputStream()) {
                    bodyPublisher.writeTo(os);
                }
            } else if (bodyPublisher != null && (HttpMethod.POST.matches(method) || HttpMethod.PUT.matches(method))) {
                // POST/PUT 空请求体：不写输出流时 HttpURLConnection 不会发送 Content-Length，严格服务端可能返回 411；
                // 写一个空输出流，使其发出 Content-Length: 0（非流式模式，不禁止自动重定向）
                conn.setDoOutput(true);
                try (OutputStream os = conn.getOutputStream()) {
                    // 空请求体，无需写入
                }
            }

            int status = conn.getResponseCode();
            if (status >= 400) {
                responseStream = conn.getErrorStream();
                if (responseStream == null) {
                    responseStream = new ByteArrayInputStream(new byte[0]);
                }
            } else {
                responseStream = conn.getInputStream();
            }
            ResponseInfo info = new HttpResponseInfoImpl(status, conn);
            BodySubscriber<T> subscriber = handler.apply(info);

            try (InputStream input = responseStream) {
                responseStream = null;
                T body = subscriber.getBody(input);
                return new HttpResponseImpl<>(status, info.headers(), body);
            }
            // 注：正常路径不再调用 disconnect()，以便 JVM 的 keep-alive 连接池复用连接，降低同主机高频请求开销。
            // 响应流已在上面的 try-with-resources 中关闭，连接已处于可复用状态。
        } catch (IOException | RuntimeException | Error e) {
            // 异常路径必须主动关闭流并断开连接，否则底层 socket 会一直占用到被回收
            IoUtil.closeQuietly(responseStream);
            conn.disconnect();
            throw e;
        }
    }

    /**
     * 构造器
     */
    public static class Builder {

        private ExecutorService executor;
        private Proxy proxy;
        private int connectTimeoutMillis = 10 * 1000;
        private int readTimeoutMillis = 10 * 1000;
        private boolean ignoreSslVerification = false;
        private boolean followRedirects = false;
        private String userAgent = DEFAULT_USER_AGENT;

        /**
         * 设置异步请求使用的线程池。<br>
         * 传入的线程池由调用方管理生命周期，客户端关闭时不会关闭它。<br>
         * @param executor 异步执行线程池
         * @return 当前建造者
         */
        public Builder executor(ExecutorService executor) {
            this.executor = executor;
            return this;
        }

        /**
         * 设置请求代理。<br>
         * @param proxy 代理
         * @return 当前建造者
         */
        public Builder proxy(Proxy proxy) {
            this.proxy = proxy;
            return this;
        }

        /**
         * 设置连接超时时间（单位：毫秒）。<br>
         * @param timeout 连接超时毫秒数
         * @return 当前建造者
         */
        public Builder connectTimeoutMillis(int timeout) {
            this.connectTimeoutMillis = timeout;
            return this;
        }

        /**
         * 设置读取超时时间（单位：毫秒），作用于单次读操作而非整个请求。<br>
         * @param timeout 读取超时毫秒数
         * @return 当前建造者
         */
        public Builder readTimeoutMillis(int timeout) {
            this.readTimeoutMillis = timeout;
            return this;
        }

        /**
         * 设置是否跳过 HTTPS 的证书与主机名校验。<br>
         * 默认 false；设为 true 存在中间人攻击风险，仅用于兼容自签名证书，生产环境慎用。<br>
         * @param ignore true 表示跳过校验
         * @return 当前建造者
         */
        public Builder ignoreSslVerification(boolean ignore) {
            this.ignoreSslVerification = ignore;
            return this;
        }

        /**
         * 配置是否自动跟随 3xx 重定向。<br>
         * 默认 false（与 JDK21 HttpClient 的 {@code Redirect.NEVER} 默认策略对齐），3xx 响应原样返回，由调用方按 Location 自行处理。<br>
         * 设为 true 时行为受 JDK8 HttpURLConnection 能力限制：仅跟随无请求体的 301/302/303（HTTP 规范会把 POST 的 302 静默转成 GET），<br>
         * 不支持 307/308；带请求体的请求（流式模式无法重放请求体）遇到 3xx 时仍原样返回 3xx 响应，不会抛异常。<br>
         * @param follow true 表示自动跟随，false 表示不跟随
         * @return 当前建造者
         */
        public Builder followRedirects(boolean follow) {
            this.followRedirects = follow;
            return this;
        }

        /**
         * 设置请求的 User-Agent。<br>
         * @param userAgent 用户代理字符串
         * @return 当前建造者
         */
        public Builder userAgent(String userAgent) {
            this.userAgent = userAgent;
            return this;
        }

        /**
         * 构建客户端。<br>
         * @return HTTP 客户端
         */
        public HttpClient build() {
            return new HttpClient(this);
        }
    }
}
