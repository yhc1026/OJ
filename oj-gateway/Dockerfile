# oj-gateway 网关镜像（JRE 即可，平台服务不参与编译）
FROM eclipse-temurin:17-jre-alpine
WORKDIR /app
COPY target/oj-gateway-1.0-SNAPSHOT.jar app.jar
# -Dfile.encoding=UTF-8：避免 Nacos 中文配置解析失败
ENTRYPOINT ["java", "-Dfile.encoding=UTF-8", "-jar", "app.jar"]
