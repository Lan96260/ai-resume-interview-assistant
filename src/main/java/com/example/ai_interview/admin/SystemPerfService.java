package com.example.ai_interview.admin;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 本机系统运行指标采集（仅 Windows 开发/部署机）：
 * 通过 PowerShell 性能计数器读取真实 CPU / GPU / 内存 / 磁盘 I/O，
 * 并基于 site_visit 记录统计近 10 分钟"在线连接数"。结果做短 TTL 缓存，
 * 避免性能看板每 5 秒轮询时重复拉起 Powershell 进程。
 * <p>
 * 采样历史：后台定时每 5s 采样一次并写入内存环形缓冲（保留最近 10 分钟=120 点），
 * 前端进入性能看板时先拉取 history 初始化曲线，离开页面再进入不再从零开始。
 */
@Service
public class SystemPerfService {

    /** 采样结果缓存时长 ms：性能看板 5s 轮询一次，这里缓存 2.5s 防重复采样 */
    private static final long SAMPLE_TTL_MS = 2500;
    /** 硬件信息基本不变，缓存 1 天 */
    private static final long HW_TTL_MS = 24L * 3600 * 1000;
    /** 采样历史保留点数：5s 一点，保留约 10 分钟 */
    private static final int HISTORY_CAP = 120;

    private final SiteVisitLogMapper siteVisitLogMapper;

    private volatile Map<String, Object> cachedSample = null;
    private volatile long sampleAt = 0L;
    private volatile Map<String, Object> cachedHw = null;
    private volatile long hwAt = 0L;
    private final Object lock = new Object();

    /** 单个采样点（时间毫秒 + 各项指标） */
    public record PerfPoint(long t, double cpu, double gpu, double mem, double disk, long online) {
    }

    /** 采样历史环形缓冲，最多 HISTORY_CAP 个点 */
    private final Deque<PerfPoint> history = new ArrayDeque<>(HISTORY_CAP);
    private final Object historyLock = new Object();

    public SystemPerfService(SiteVisitLogMapper siteVisitLogMapper) {
        this.siteVisitLogMapper = siteVisitLogMapper;
    }

    /** 当前系统指标：cpu / gpu / mem / disk / online / hw{...}，全部为本机真实数据。 */
    public Map<String, Object> snapshot() {
        Map<String, Object> body = new LinkedHashMap<>();
        body.putAll(sample());
        body.put("online", onlineCount());
        body.put("hw", hardwareInfo());
        return body;
    }

    /** 后台定时采样（无论是否有人打开看板都在记录），采样点进入历史缓冲。 */
    @Scheduled(fixedDelay = 5000)
    public void collectPoint() {
        try {
            Map<String, Object> s = sample(true);
            PerfPoint p = new PerfPoint(System.currentTimeMillis(),
                    ((Number) s.getOrDefault("cpu", 0)).doubleValue(),
                    ((Number) s.getOrDefault("gpu", 0)).doubleValue(),
                    ((Number) s.getOrDefault("mem", 0)).doubleValue(),
                    ((Number) s.getOrDefault("disk", 0)).doubleValue(),
                    onlineCount());
            synchronized (historyLock) {
                history.addLast(p);
                if (history.size() > HISTORY_CAP) {
                    history.removeFirst();
                }
            }
        } catch (Exception ignored) {
            // 采样/入库失败不影响看板进程
        }
    }

    /** 最近的历史采样点（正序），供前端初始化曲线。 */
    public List<Map<String, Object>> history() {
        synchronized (historyLock) {
            List<Map<String, Object>> out = new ArrayList<>(history.size());
            for (PerfPoint p : history) {
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("t", p.t());
                m.put("cpu", p.cpu());
                m.put("gpu", p.gpu());
                m.put("mem", p.mem());
                m.put("disk", p.disk());
                m.put("online", p.online());
                out.add(m);
            }
            return out;
        }
    }

    /** CPU / GPU / 内存 / 磁盘采样（短 TTL 缓存；force=true 时绕过缓存强制刷新）。 */
    private Map<String, Object> sample() {
        return sample(false);
    }

    private Map<String, Object> sample(boolean force) {
        long now = System.currentTimeMillis();
        Map<String, Object> cached = cachedSample;
        if (!force && cached != null && now - sampleAt < SAMPLE_TTL_MS) {
            return cached;
        }
        synchronized (lock) {
            now = System.currentTimeMillis();
            if (!force && cachedSample != null && now - sampleAt < SAMPLE_TTL_MS) {
                return cachedSample;
            }
            Map<String, Object> out = new LinkedHashMap<>();
            Map<String, String> raw = runScript(PERF_SCRIPT);
            out.put("cpu", num(raw, "CPU", -1));
            out.put("gpu", num(raw, "GPU", 0));
            out.put("mem", num(raw, "MEM", -1));
            out.put("disk", num(raw, "DISK", 0));
            cachedSample = out;
            sampleAt = System.currentTimeMillis();
            return out;
        }
    }

    /** 硬件信息：CPU 名称/核数、GPU 名称、内存大小、操作系统（缓存 1 天）。 */
    private Map<String, Object> hardwareInfo() {
        long now = System.currentTimeMillis();
        if (cachedHw != null && now - hwAt < HW_TTL_MS) {
            return cachedHw;
        }
        synchronized (lock) {
            now = System.currentTimeMillis();
            if (cachedHw != null && now - hwAt < HW_TTL_MS) {
                return cachedHw;
            }
            Map<String, String> raw = runScript(HW_SCRIPT);
            Map<String, Object> hw = new LinkedHashMap<>();
            hw.put("cpuName", str(raw, "CPU_NAME", "未知 CPU"));
            try {
                hw.put("cores", Long.parseLong(str(raw, "CORES", "0")));
            } catch (NumberFormatException e) {
                hw.put("cores", 0);
            }
            hw.put("gpuName", str(raw, "GPU_NAME", "未知 GPU"));
            try {
                hw.put("ramGb", Long.parseLong(str(raw, "RAM_GB", "0")));
            } catch (NumberFormatException e) {
                hw.put("ramGb", 0);
            }
            hw.put("os", str(raw, "OS", "Windows"));
            cachedHw = hw;
            hwAt = System.currentTimeMillis();
            return hw;
        }
    }

    /** 近 10 分钟站点活跃连接数：以 user_id（登录用户）或 ip（游客）去重。 */
    private long onlineCount() {
        try {
            LocalDateTime since = LocalDateTime.now().minusMinutes(10);
            List<SiteVisitLog> logs = siteVisitLogMapper.selectList(
                    Wrappers.<SiteVisitLog>lambdaQuery().ge(SiteVisitLog::getCreatedAt, since));
            return logs.stream()
                    .map(l -> l.getUserId() != null ? "u" + l.getUserId() : "ip" + l.getIp())
                    .distinct().count();
        } catch (Exception e) {
            return 0;
        }
    }

    private double num(Map<String, String> raw, String key, double def) {
        String v = raw.get(key);
        if (v == null) return def;
        try {
            return Double.parseDouble(v.trim());
        } catch (NumberFormatException e) {
            return def;
        }
    }

    private String str(Map<String, String> raw, String key, String def) {
        String v = raw.get(key);
        return v == null || v.isBlank() ? def : v.trim();
    }

    private Map<String, String> runScript(String script) {
        Map<String, String> out = new LinkedHashMap<>();
        try {
            Process p = new ProcessBuilder("powershell.exe", "-NoProfile",
                    "-NonInteractive", "-ExecutionPolicy", "Bypass", "-Command", script)
                    .redirectErrorStream(true)
                    .start();
            try (BufferedReader br = new BufferedReader(new InputStreamReader(p.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = br.readLine()) != null) {
                    line = line.trim();
                    int idx = line.indexOf('=');
                    if (idx > 0) {
                        out.put(line.substring(0, idx).trim(), line.substring(idx + 1).trim());
                    }
                }
            }
            if (!p.waitFor(5, java.util.concurrent.TimeUnit.SECONDS)) {
                p.destroyForcibly();
            }
        } catch (Exception e) {
            // PowerShell 不可用时返回空 map，由业务方降级
        }
        return out;
    }

    private static final String PERF_SCRIPT = "[Console]::OutputEncoding = [System.Text.Encoding]::UTF8; "
            + "$ErrorActionPreference = 'SilentlyContinue'; "
            + "function C($path, $n) { try { $c = Get-Counter $path -MaxSamples $n -ErrorAction Stop; "
            + "return $c.CounterSamples[($c.CounterSamples.Count - 1)].CookedValue } catch { return -1 } }; "
            + "$cpu = C '\\Processor(_Total)\\% Processor Time' 2; "
            + "$osM = Get-CimInstance Win32_OperatingSystem; "
            + "$totalKb = [double]$osM.TotalVisibleMemorySize; "
            + "$freeKb = [double]$osM.FreePhysicalMemory; "
            + "$mem = if ($totalKb -gt 0) { (($totalKb - $freeKb) / $totalKb) * 100 } else { -1 }; "
            + "$idle = C '\\PhysicalDisk(_Total)\\% Idle Time' 2; "
            + "$disk = if ($idle -ge 0) { 100 - $idle } else { 0 }; "
            + "$gpu = 0; "
            + "try { $g = Get-Counter '\\GPU Engine(*)\\Utilization Percentage' -MaxSamples 2 -ErrorAction Stop; "
            + "$vals = @($g.CounterSamples | Where-Object { $_.CookedValue -ge 0 } | ForEach-Object { $_.CookedValue }); "
            + "if ($vals.Count -gt 0) { $gpu = ($vals | Measure-Object -Average).Average } } catch { $gpu = 0 }; "
            + "if ($null -eq $gpu) { $gpu = 0 }; "
            + "Write-Output ('CPU=' + [Math]::Round($cpu, 1)); "
            + "Write-Output ('GPU=' + [Math]::Round($gpu, 1)); "
            + "Write-Output ('MEM=' + [Math]::Round($mem, 1)); "
            + "Write-Output ('DISK=' + [Math]::Round($disk, 1));";

    private static final String HW_SCRIPT = "[Console]::OutputEncoding = [System.Text.Encoding]::UTF8; "
            + "$ErrorActionPreference = 'SilentlyContinue'; "
            + "$cpu = Get-CimInstance Win32_Processor | Select-Object -First 1; "
            + "$gpu = Get-CimInstance Win32_VideoController | Select-Object -First 1; "
            + "$os = Get-CimInstance Win32_OperatingSystem; "
            + "$cs = Get-CimInstance Win32_ComputerSystem; "
            + "Write-Output ('CPU_NAME=' + $cpu.Name); "
            + "Write-Output ('CORES=' + $cpu.NumberOfCores); "
            + "Write-Output ('GPU_NAME=' + $gpu.Name); "
            + "Write-Output ('RAM_GB=' + [Math]::Round($cs.TotalPhysicalMemory/1GB)); "
            + "Write-Output ('OS=' + $os.Caption);";
}