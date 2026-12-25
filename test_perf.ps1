[Console]::OutputEncoding = [System.Text.Encoding]::UTF8;
$ErrorActionPreference = 'SilentlyContinue';
# 1) 任务管理器风格：物理内存使用率 = (总-可用)/总
$os = Get-CimInstance Win32_OperatingSystem;
$totalKb = [double]$os.TotalVisibleMemorySize;
$freeKb  = [double]$os.FreePhysicalMemory;
$physUsed = if ($totalKb -gt 0) { (($totalKb - $freeKb) / $totalKb) * 100 } else { -1 };
Write-Output ('PHYS_MEM=' + [Math]::Round($physUsed, 1));
# 2) 旧计数器 committed bytes in use
$comm = (Get-Counter '\Memory\% Committed Bytes In Use' -ErrorAction Stop).CounterSamples[0].CookedValue;
Write-Output ('COMMITTED=' + [Math]::Round($comm, 1));
# 3) 磁盘活动率：用 Idle Time 反算，对比 % Disk Time
$idle = (Get-Counter '\PhysicalDisk(_Total)\% Idle Time' -MaxSamples 2 -ErrorAction Stop).CounterSamples;
$idleV = $idle[($idle.Count - 1)].CookedValue;
Write-Output ('DISK_ACTIVE=' + [Math]::Round((100 - $idleV), 1));
# 4) CPU 单核/总核
$cpu = (Get-Counter '\Processor(_Total)\% Processor Time' -MaxSamples 2 -ErrorAction Stop).CounterSamples;
Write-Output ('CPU=' + [Math]::Round($cpu[($cpu.Count - 1)].CookedValue, 1));