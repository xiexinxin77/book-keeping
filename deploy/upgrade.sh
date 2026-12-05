#!/usr/bin/env bash
set -euo pipefail

cd "$(dirname "$0")"

if [ ! -f ".env" ]; then
  echo "[ERROR] 缺少 .env 文件，请先在服务器执行: cp .env.example .env 并填写配置"
  exit 1
fi

rollback() {
  echo "[ROLLBACK] 正在回滚到上一版本镜像..."
  if docker image inspect sugarjar-server:prev >/dev/null 2>&1; then
    docker tag sugarjar-server:prev sugarjar-server:latest
  else
    echo "[ROLLBACK] 未找到 sugarjar-server:prev，无法自动回滚后端"
    return 1
  fi
  if docker image inspect sugarjar-web:prev >/dev/null 2>&1; then
    docker tag sugarjar-web:prev sugarjar-web:latest
  fi
  docker compose up -d --no-build --remove-orphans
  echo "[ROLLBACK] 回滚完成"
}

if [ "${1:-}" = "--rollback" ]; then
  rollback
  exit 0
fi

# 1. 备份当前运行镜像标签，供异常时自动回滚
if docker image inspect sugarjar-server:latest >/dev/null 2>&1; then
  docker tag sugarjar-server:latest sugarjar-server:prev
fi
if docker image inspect sugarjar-web:latest >/dev/null 2>&1; then
  docker tag sugarjar-web:latest sugarjar-web:prev
fi

# 2. 构建新镜像并启动（docker compose 会等待 server healthcheck 通过后再启动 web）
echo "[DEPLOY] 构建镜像..."
docker compose build

echo "[DEPLOY] 启动并验证健康检查..."
if ! docker compose up -d --remove-orphans; then
  echo "[ERROR] 容器启动或健康检查失败，最近日志："
  docker compose logs --tail=80 server || true
  rollback || true
  exit 1
fi

# 3. 额外校验 /api/ping 返回（确认 MySQL 与 Redis 连接状态）
PING_OUT="$(docker compose exec -T server curl -fsS http://127.0.0.1:8083/api/ping || true)"
echo "[DEPLOY] 健康检查返回: ${PING_OUT}"
if [[ "${PING_OUT}" != *'"code":0'* ]]; then
  echo "[ERROR] /api/ping 返回异常，触发自动回滚..."
  docker compose logs --tail=80 server || true
  rollback || true
  exit 1
fi

# 4. 清理无用悬空镜像，避免磁盘占满
docker image prune -f >/dev/null 2>&1 || true
echo "[DEPLOY] 升级成功！"
