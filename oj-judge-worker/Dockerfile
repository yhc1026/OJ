# judge-worker 判题执行器镜像
# 基于 JDK 镜像（含 javac/java），判题在容器内直接编译运行，无需嵌套 docker
FROM eclipse-temurin:17-jdk-alpine

LABEL maintainer="oj" \
      description="OJ judge worker - runs code compile/run/compare in isolated pod"

WORKDIR /app

# 需先在本地执行：mvn -pl oj-judge-worker -am package -DskipTests
COPY target/oj-judge-worker-1.0-SNAPSHOT.jar app.jar

# 普通用户运行，降低逃逸风险
RUN addgroup -S oj && adduser -S oj -G oj && chown -R oj:oj /app
USER oj

ENTRYPOINT ["java", "-jar", "app.jar"]
