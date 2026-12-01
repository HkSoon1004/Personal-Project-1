package com.careerfit.global.http;

import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * JDK 내장 HttpServer를 감싼다. 요청 하나마다 가상 스레드 하나로 처리한다.
 * port를 0으로 주면 비어 있는 포트를 자동으로 잡는다 (테스트용).
 */
public class ApiServer {

    private final HttpServer server;
    private final ExecutorService executor;
    private final List<Runnable> stopActions = new ArrayList<>();

    public ApiServer(int port, HttpHandler handler) throws IOException {
        this.server = HttpServer.create(new InetSocketAddress(port), 0);
        this.executor = Executors.newVirtualThreadPerTaskExecutor();
        server.setExecutor(executor);
        server.createContext("/", handler);
    }

    public void start() {
        server.start();
    }

    public int port() {
        return server.getAddress().getPort();
    }

    /** 서버를 멈출 때 함께 정리할 작업 (스케줄러 종료 등) */
    public void onStop(Runnable action) {
        stopActions.add(action);
    }

    public void stop() {
        server.stop(0);
        executor.shutdown();
        stopActions.forEach(Runnable::run);
    }
}
