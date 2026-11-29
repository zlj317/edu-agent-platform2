# 单体版后端镜像（构建上下文：仓库根目录）
# -------------------------------------------------------------
# 第一阶段：构建镜像，使用 Maven + JDK21 打包全部单体模块
FROM maven:3.9-eclipse-temurin-21 AS build
# 容器内源码工作目录
WORKDIR /src
# 复制单体工程
COPY monolith/ ./monolith/
# 打包（跳过测试），产物为 edu-agent-boot 可执行 jar
RUN cd monolith && mvn -B -DskipTests package

# -------------------------------------------------------------
# 第二阶段：运行镜像，仅保留 JRE 以减小体积
FROM eclipse-temurin:21-jre
# 时区与 JVM 参数：最大堆占用容器内存的 75%
ENV TZ=Asia/Shanghai \
    JAVA_OPTS="-XX:MaxRAMPercentage=75"
# 运行目录；H2 数据落在 /app/data，由命名卷持久化
WORKDIR /app
# 复制可执行 jar
COPY --from=build /src/monolith/edu-agent-boot/target/edu-agent-boot-1.0.0.jar app.jar
# 声明服务端口，与 application.yml 中的 8088 一致
EXPOSE 8088
# 以 shell 形式启动，便于 $JAVA_OPTS 展开
ENTRYPOINT ["sh", "-c", "java $JAVA_OPTS -jar app.jar"]
