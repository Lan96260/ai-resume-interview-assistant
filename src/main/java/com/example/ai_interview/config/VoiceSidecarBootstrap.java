package com.example.ai_interview.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import java.io.File;
import java.net.Socket;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.concurrent.TimeUnit;

/**
 * 应用启动时自动拉起语音侧车（幂等：仅当 base-url 端口不可达时启动）。
 * <p>
 * 启动步骤：
 * 1. 健康探测 base-url（TCP 握手即可，等价 /health）；
 * 2. 已就绪 → 跳过；未就绪 → 查找项目根目录的 start-voice-service.bat 并执行；
 * 3. 后台轮询等待侧车就绪（最长约 15s），期间不阻塞 Web 服务对外提供服务。
 */
@Component
public class VoiceSidecarBootstrap implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(VoiceSidecarBootstrap.class);

    private final VoiceProperties props;

    public VoiceSidecarBootstrap(VoiceProperties props) {
        this.props = props;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (!props.isAutoStart()) {
            log.info("voice.auto-start=false，跳过语音侧车自动拉起");
            return;
        }
        String baseUrl = props.getBaseUrl();
        try {
            java.net.URI uri = java.net.URI.create(baseUrl);
            String host = uri.getHost();
            int port = uri.getPort() > 0 ? uri.getPort() : 8001;
            if (isUp(host, port)) {
                log.info("[voice] 语音侧车已就绪: {}", baseUrl);
                return;
            }
            log.warn("[voice] 语音侧车 {} 未就绪，尝试自动启动…", baseUrl);
            Path bat = findBatch();
            if (bat == null) {
                log.warn("[voice] 未找到 start-voice-service.bat（{} 下的 voice-service 目录）",
                        Paths.get(".").toAbsolutePath().normalize());
                return;
            }
            ProcessBuilder pb = new ProcessBuilder("cmd.exe", "/c", bat.toAbsolutePath().toString());
            pb.directory(bat.getParent().toFile());
            pb.redirectErrorStream(true);
            Path logFile = bat.getParent().resolve("voice-service").resolve("voice-boot.log");
            if (logFile.getParent() != null) {
                Files.createDirectories(logFile.getParent());
            }
            pb.redirectOutput(logFile.toFile());
            Process p = pb.start();
            // 后台轮询等待就绪，不阻塞 Web 服务启动
            Thread waiter = new Thread(() -> {
                try {
                    long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(15);
                    while (System.nanoTime() < deadline) {
                        if (isUp(host, port)) {
                            log.info("[voice] 语音侧车自动启动成功: {}", baseUrl);
                            return;
                        }
                        Thread.sleep(500);
                    }
                    log.warn("[voice] 语音侧车 15s 内未就绪，请查看 voice-service/voice-boot.log");
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            }, "voice-sidecar-waiter");
            waiter.setDaemon(true);
            waiter.start();
            p.getInputStream(); // 引用流，防止启动时输出堆积
        } catch (Exception e) {
            log.warn("[voice] 自动拉起语音侧车失败: {}", e.getMessage());
        }
    }

    private boolean isUp(String host, int port) {
        try (Socket s = new Socket()) {
            s.connect(new java.net.InetSocketAddress(host, port), 800);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    private Path findBatch() {
        Path userDir = Paths.get(System.getProperty("user.dir", ".")).toAbsolutePath().normalize();
        Path[] candidates = {
                userDir.resolve("start-voice-service.bat"),
                userDir.resolve("..").resolve("start-voice-service.bat")
        };
        for (Path c : candidates) {
            if (Files.isRegularFile(c)) {
                return c;
            }
        }
        return null;
    }
}