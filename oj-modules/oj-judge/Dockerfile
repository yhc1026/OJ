# oj-judge 判题服务镜像（JRE 即可，仅消费结果队列落库，不参与编译）
FROM eclipse-temurin:17-jre-alpine
WORKDIR /app
COPY target/oj-judge-1.0-SNAPSHOT.jar app.jar
# -Dfile.encoding=UTF-8：避免 Nacos 中文配置解析失败
ENTRYPOINT ["java", "-Dfile.encoding=UTF-8", "-jar", "app.jar"]
