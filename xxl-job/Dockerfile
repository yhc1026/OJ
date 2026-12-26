# =============================================================================
# xxl-job-admin 的 PostgreSQL 版镜像（官方 xuxueli/xxl-job 仅支持 MySQL）
#
# 官方上游尚未合并 PG 支持（issue #3824 仍开放），这里改用社区 PG fork：
#   https://github.com/chenruoyu0319/xxl-job-postgresql-2.4.2
#   （该 fork 重写了 7 个 MyBatis mapper 为 PG 方言，内置 PG 驱动，已在 PG 17 验证；
#     备选：https://github.com/yang-jiacheng/xxl-job-postgresql 的 v2.4.1 分支）
#
# 构建：  cd OJ-Ssystem && docker compose build xxl-job-admin
# 说明：  构建阶段需联网 clone 源码并下载 Maven 依赖，首次较慢。
# 注意：  执行器侧 oj-job 使用 xxl-job-core 2.4.0，与 2.4.2 管理端协议兼容；
#         如遇注册异常，可把 oj-job/pom.xml 的 xxl-job-core 升到 2.4.2 对齐。
# =============================================================================

FROM maven:3.8-openjdk-8 AS build
RUN apt-get update && apt-get install -y --no-install-recommends git \
    && rm -rf /var/lib/apt/lists/*
RUN git clone --depth 1 https://github.com/chenruoyu0319/xxl-job-postgresql-2.4.2.git /src
WORKDIR /src
RUN mvn clean package -DskipTests -pl xxl-job-admin -am

FROM eclipse-temurin:8-jre
WORKDIR /app
COPY --from=build /src/xxl-job-admin/target/xxl-job-admin-*.jar /app/xxl-job-admin.jar
EXPOSE 8080
ENTRYPOINT ["sh", "-c", "java $JAVA_OPTS -jar /app/xxl-job-admin.jar $PARAMS"]
