#!/bin/bash
# =====================================================================
# SmartTicket 容器启动脚本
#
# 目标：保证 WildFly 在“数据源已就绪”之后才部署应用 WAR。
# 原因：JPA 在部署阶段就要连接数据源执行 schema update；如果先部署 WAR、
#       后配数据源，首次部署会失败并留下 .failed 标记，之后不会自动重试。
#
# 说明：本镜像的 jboss-cli 不支持 --embed-server，因此采用
#       “后台启动服务 → --connect 配置 → 放回 WAR → 前台等待”的方式。
#
# 流程：
#   1. 校验必需环境变量，缺失立即失败（快速暴露配置问题）；
#   2. 把 WAR 移出 deployments 目录并后台启动 WildFly（空部署目录）；
#   3. 轮询等待管理接口就绪（最长 150 秒）；
#   4. 若 SmartTicketDS 尚未配置（首次启动），渲染 CLI 模板并通过
#      --connect 执行；容器重启时配置已持久化在 standalone.xml，自动跳过；
#   5. 把 WAR 移回 deployments，部署扫描器自动部署应用；
#   6. trap 转发信号并 wait 前台等待服务进程。
# =====================================================================
set -euo pipefail

WF_HOME=/opt/jboss/wildfly
DEPLOY_DIR="$WF_HOME/standalone/deployments"
CLI_TEMPLATE="$WF_HOME/extra/configure-datasource.cli.template"
CLI_FILE=/tmp/configure-datasource.cli
WAR=smart-ticket.war

# ---- 1. 校验必需环境变量 ----
for var in POSTGRES_HOST POSTGRES_PORT POSTGRES_DB POSTGRES_USER POSTGRES_PASSWORD; do
  if [ -z "${!var:-}" ]; then
    echo "[entrypoint] Missing required environment variable: $var" >&2
    exit 1
  fi
done

# ---- 2. 后台启动 WildFly ----
# WAR 存放在 $WF_HOME/extra（镜像内只读位置），deployments 目录启动时为空，
# 因此无需先把 WAR 暂移出去。
# 清理上次异常退出留下的部署标记，避免应用被扫描器跳过
rm -f "$DEPLOY_DIR/$WAR.failed" "$DEPLOY_DIR/$WAR.isdeploying" 2>/dev/null || true

"$WF_HOME/bin/standalone.sh" -b 0.0.0.0 &
SERVER_PID=$!
trap 'kill "$SERVER_PID" 2>/dev/null || true' TERM INT

# ---- 3. 等待管理接口就绪（最长 150 秒） ----
echo "[entrypoint] Waiting for WildFly management interface ..."
ready=0
for _ in $(seq 1 75); do
  state=$("$WF_HOME/bin/jboss-cli.sh" --connect \
            --command=':read-attribute(name=server-state)' 2>/dev/null || true)
  if echo "$state" | grep -q '"running"'; then
    ready=1
    break
  fi
  sleep 2
done
if [ "$ready" != "1" ]; then
  echo "[entrypoint] WildFly did not become ready within 150s." >&2
  exit 1
fi

# ---- 4. 配置数据源（幂等：重启时 standalone.xml 已含配置则跳过） ----
if "$WF_HOME/bin/jboss-cli.sh" --connect \
     --command='/subsystem=datasources/data-source=SmartTicketDS:read-attribute(name=enabled)' \
     >/dev/null 2>&1; then
  echo "[entrypoint] SmartTicketDS already configured; reusing it."
else
  echo "[entrypoint] Registering PostgreSQL datasource SmartTicketDS ..."
  # 渲染 CLI 模板：用环境变量替换 @@...@@ 占位符。
  # 注意：口令请使用字母数字字符，避免 sed 特殊字符（& | \）带来的替换问题。
  sed -e "s|@@JDBC_URL@@|jdbc:postgresql://${POSTGRES_HOST}:${POSTGRES_PORT}/${POSTGRES_DB}|" \
      -e "s|@@DB_USER@@|${POSTGRES_USER}|" \
      -e "s|@@DB_PASS@@|${POSTGRES_PASSWORD}|" \
      "$CLI_TEMPLATE" > "$CLI_FILE"
  "$WF_HOME/bin/jboss-cli.sh" --connect --file="$CLI_FILE"
  # 清理临时渲染文件，不留含口令的明文
  rm -f "$CLI_FILE"
fi

# ---- 5. 把 WAR 复制进部署目录，部署扫描器自动部署 ----
# cp（而非 mv）：源文件在 extra 目录归 root 所有，jboss 用户只能读不能删；
# 目标文件由 cp 以 jboss 用户创建，属主正确。
if [ ! -f "$DEPLOY_DIR/$WAR" ]; then
  cp "$WF_HOME/extra/$WAR" "$DEPLOY_DIR/$WAR"
  echo "[entrypoint] $WAR copied to deployments; scanner will deploy it."
fi

# ---- 6. 前台等待服务进程，保持容器运行 ----
echo "[entrypoint] WildFly is running. App will be at http://localhost:8080/"
wait "$SERVER_PID"
