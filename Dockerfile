# =====================================================================
# SmartTicket 应用镜像（多阶段构建）
#
#   阶段 1（build）  ：Maven + JDK 17 编译打包 smart-ticket.war，
#                      并下载 PostgreSQL JDBC 驱动 jar；
#   阶段 2（运行时） ：WildFly 31.0.1.Final，部署 WAR 到根上下文 /，
#                      注册 PostgreSQL JDBC 驱动模块，启动时由
#                      entrypoint.sh 配置 JTA 数据源 SmartTicketDS。
#
# 本地构建：docker build -t smart-ticket:local .
# 一键运行：docker compose up --build（见 compose.yaml 与 README）
# =====================================================================

# ---------- 阶段 1：构建 WAR ----------
FROM maven:3.9-eclipse-temurin-17 AS build

WORKDIR /workspace

# 先只复制 pom.xml 预热 Maven 依赖缓存：
# 源码改动不会触发重新下载全部依赖，加快重复构建。
COPY pom.xml ./
# dependency:go-offline 无法覆盖全部 test 依赖，失败不影响后续构建（容忍）。
RUN mvn -B -ntp dependency:go-offline || true

# 再复制源码并打包。
# 单元测试在 CI 中执行；镜像构建只负责产出 WAR，跳过测试缩短构建时间。
COPY src ./src
RUN mvn -B -ntp clean package -DskipTests

# 下载 PostgreSQL JDBC 驱动（42.7.4 支持 PostgreSQL 16 + Java 17），
# 供运行阶段注册为 WildFly 模块 com.postgresql。
RUN mvn -B -ntp dependency:copy \
      -Dartifact=org.postgresql:postgresql:42.7.4 \
      -DoutputDirectory=/tmp/drivers

# ---------- 阶段 2：WildFly 31 运行时 ----------
# quay.io/wildfly/wildfly 的版本 tag 带 JDK 后缀（如 31.0.1.Final-jdk17），
# 这里固定 jdk17 版本，与项目的 Java 17 基线一致。
# 该镜像（CentOS 7 基座）已自带 curl，HEALTHCHECK 直接使用，无需额外安装。
FROM quay.io/wildfly/wildfly:31.0.1.Final-jdk17

# 注册 PostgreSQL JDBC 驱动模块。
# 该步骤不依赖任何环境变量，可以在构建期固化进镜像：
#   module add 是 jboss-cli 的离线命令，不需要先启动服务器。
COPY --from=build /tmp/drivers/postgresql-42.7.4.jar /tmp/postgresql-jdbc.jar
# module add 会把驱动复制进模块目录；源 jar 因属主为 root 无法被 jboss 用户
# 从 /tmp 删除，但留在镜像里无害（约 1MB），故不执行 rm。
RUN /opt/jboss/wildfly/bin/jboss-cli.sh \
      --command="module add --name=com.postgresql --resources=/tmp/postgresql-jdbc.jar --dependencies=javax.api,javax.transaction.api"

# 部署应用 WAR（jboss-web.xml 声明根上下文 /，访问 http://localhost:8080/）。
# WAR 放到 extra 目录（构建时 root 写入，运行时只读）；
# entrypoint 会在数据源就绪后以 jboss 用户 cp 进 deployments。
# 不能直接 COPY 进 deployments：root 属主的 WAR 会导致运行时
# 部署扫描器（jboss 用户）无法创建/清理旁边的标记文件。
COPY --from=build /workspace/target/smart-ticket.war \
     /opt/jboss/wildfly/extra/smart-ticket.war

# 数据源配置资产：
#   - CLI 模板：含 @@JDBC_URL@@ / @@DB_USER@@ / @@DB_PASS@@ 占位符，
#     启动时由 entrypoint.sh 用环境变量渲染后写入 standalone.xml；
#   - entrypoint.sh：容器启动入口，先配数据源、后启动服务。
COPY docker/configure-datasource-postgres.cli.template \
     /opt/jboss/wildfly/extra/configure-datasource.cli.template
COPY --chmod=0755 docker/entrypoint.sh \
     /opt/jboss/wildfly/extra/entrypoint.sh

EXPOSE 8080

# 应用健康检查：WildFly 启动 + JPA 建表需要时间，
# start_period 放宽到 120s，之后每 15s 检查一次 /api/health。
HEALTHCHECK --interval=15s --timeout=5s --start-period=120s --retries=10 \
  CMD curl -fsS http://localhost:8080/api/health || exit 1

# 启动顺序（见 docker/entrypoint.sh）：
#   校验环境变量 → 后台启动 WildFly → --connect 配置数据源 → 部署 WAR → 前台等待。
ENTRYPOINT ["/opt/jboss/wildfly/extra/entrypoint.sh"]
