#!/bin/bash
# =====================================================================
# SmartTicket 容器启动脚本
#
# 目标：保证 WildFly 在“数据源已就绪”之后才部署应用 WAR。
# 原因：JPA 在部署阶段就要连接数据源执行 schema update；如果先部署 WAR、
#       后配数据源，首次部署会失败并留下 .failed 标记，之后不会自动重试。
#
# 流程：
#   1. 校验必需环境变量，缺失立即失败（快速暴露配置问题）；
#   2. 把 WAR 移出 deployments 目录，避免 embed-server 预启动时误部署；
#   3. 若 SmartTicketDS 尚未配置（首次启动），渲染 CLI 模板并通过
#      jboss-cli --embed-server 写入 standalone.xml；容器重启时配置
#      已持久化在容器文件系统中，自动跳过这一步；
#   4. 把 WAR 移回 deployments，exec 启动 WildFly（前台运行，接收信号）。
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

# ---- 2. WAR 暂移出部署目录 ----
if [ -f "$DEPLOY_DIR/$WAR" ]; then
  echo "[entrypoint] Stash $WAR so it is not deployed before the datasource exists."
  mv "$DEPLOY_DIR/$WAR" "/tmp/$WAR"
fi
# 清理上次异常退出留下的部署标记，避免应用被扫描器跳过
rm -f "$DEPLOY_DIR/$WAR.failed" "$DEPLOY_DIR/$WAR.isdeploying" 2>/dev/null || true

# ---- 3. 配置数据源（幂等） ----
# 先探测 SmartTicketDS 是否已存在：存在说明容器是重启而非重建，
# standalone.xml 里已带配置，直接复用；不存在则渲染模板并写入。
if "$WF_HOME/bin/jboss-cli.sh" --embed-server \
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
  # embed-server 会在本进程内启动一个用于配置的服务器实例，
  # 执行完模板命令后自动关闭，修改持久化到 standalone/configuration/standalone.xml。
  "$WF_HOME/bin/jboss-cli.sh" --embed-server --file="$CLI_FILE"
fi

# ---- 4. 放回 WAR 并启动 WildFly ----
if [ -f "/tmp/$WAR" ]; then
  mv "/tmp/$WAR" "$DEPLOY_DIR/$WAR"
fi

echo "[entrypoint] Starting WildFly. App will be at http://localhost:8080/"
exec "$WF_HOME/bin/standalone.sh" -b 0.0.0.0
