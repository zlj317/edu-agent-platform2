# 微服务版后端镜像（构建上下文：仓库根目录）
# 复用单体版公共模块（common/spi/kernel/store/web），再打包指定 MODULE
# -------------------------------------------------------------
# 第一阶段：构建镜像，使用 Maven + JDK21 编译
FROM maven:3.9-eclipse-temurin-21 AS build
# 容器内源码工作目录
WORKDIR /src
# 复制单体模块（提供被微服务依赖的公共 jar）
COPY monolith/ ./monolith/
# 先安装单体模块到本地仓库，供后续微服务编译引用
RUN cd monolith && mvn -B -DskipTests install
# 复制微服务源码
COPY micro/ ./micro/
# 打包全部微服务（随后按 MODULE 选取对应 jar）
RUN cd micro && mvn -B -DskipTests package

# -------------------------------------------------------------
# 第二阶段：运行镜像，仅保留 JRE 以减小体积
FROM eclipse-temurin:21-jre
# 构建参数：目标模块名，默认 gateway；由 compose 的 build.args 覆盖
ARG MODULE=gateway
# 时区与 JVM 参数：最大堆占用容器内存的 70%
ENV TZ=Asia/Shanghai \
    JAVA_OPTS="-XX:MaxRAMPercentage=70"
# 运行目录；H2 数据落在 /app/data，由命名卷持久化
WORKDIR /app
# 从构建阶段复制指定模块的可执行 jar
COPY --from=build /src/micro/edu-agent-${MODULE}/target/edu-agent-${MODULE}-1.0.0.jar app.jar
# 以 shell 形式启动，便于 $JAVA_OPTS 展开；端口由各模块 application.yml 决定
ENTRYPOINT ["sh", "-c", "java $JAVA_OPTS -jar app.jar"]
