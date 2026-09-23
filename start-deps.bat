@echo off
chcp 65001 >nul
setlocal

echo ============================================
echo   my-agent 依赖一键启动
echo ============================================
echo.

REM --- [1/4] 启动 Docker Desktop（如果没在跑）---
echo [1/4] 检查 Docker Desktop...
tasklist /FI "IMAGENAME eq Docker Desktop.exe" | find /I "Docker Desktop.exe" >nul
if errorlevel 1 (
    echo       Docker Desktop 未运行，正在启动...
    start "" "C:\Program Files\Docker\Docker\Docker Desktop.exe"
) else (
    echo       Docker Desktop 已在运行。
)

REM --- [2/4] 等待 Docker 引擎就绪 ---
echo [2/4] 等待 Docker 引擎就绪（首次启动约需 30 秒）...
:waitdocker
docker info >nul 2>&1
if errorlevel 1 (
    timeout /t 2 /nobreak >nul
    goto waitdocker
)
echo       Docker 引擎已就绪。

REM --- [3/4] 启动 Qdrant 容器 ---
echo [3/4] 启动 Qdrant 容器...
docker start my-agent-qdrant >nul
if errorlevel 1 (
    echo       [警告] Qdrant 容器启动失败，请检查 docker。
) else (
    echo       Qdrant 已启动（6333 / 6334）。
)

REM --- [4/4] 启动 Redis（如果没在跑）---
echo [4/4] 检查 Redis...
netstat -ano | findstr ":6379" | findstr "LISTENING" >nul
if errorlevel 1 (
    echo       Redis 未运行，正在启动...
    start "Redis" /min "D:\Redis\redis-server.exe"
    timeout /t 1 /nobreak >nul
) else (
    echo       Redis 已在运行。
)

echo.
echo ============================================
echo   依赖就绪：Redis(6379) + Qdrant(6334)
echo   现在可以在 IDEA 中启动 MyAgentDesktopApplication 了
echo ============================================
echo.
pause
