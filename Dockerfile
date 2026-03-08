# ============================================================
# ModelGate 多阶段构建 — JDK 17
# ============================================================

# ---- 阶段 1: 构建 ----
FROM maven:3.9-eclipse-temurin-17 AS builder

WORKDIR /build

# 先复制 pom.xml 利用 Docker 缓存加速依赖下载
COPY pom.xml ./
COPY modelgate-server/pom.xml ./modelgate-server/

RUN mvn dependency:go-offline -pl modelgate-server -am -B -q

# 复制源码并打包
COPY modelgate-server/src ./modelgate-server/src

RUN mvn package -pl modelgate-server -am -DskipTests -B -q

# ---- 阶段 2: 运行 ----
FROM eclipse-temurin:17-jre-alpine

LABEL maintainer="ModelGate Team"
LABEL description="ModelGate - AI Model Unified API Gateway"

# 安全：创建非 root 用户
RUN addgroup -S modelgate && adduser -S modelgate -G modelgate

WORKDIR /app

# 从构建阶段复制 JAR
COPY --from=builder /build/modelgate-server/target/modelgate-server-*.jar app.jar

# 复制 SQL 初始化脚本（供 docker-compose 挂载使用）
COPY sql/ /app/sql/

RUN chown -R modelgate:modelgate /app

USER modelgate

# JVM 参数：容器友好配置
ENV JAVA_OPTS="-XX:+UseContainerSupport \
  -XX:MaxRAMPercentage=75.0 \
  -XX:InitialRAMPercentage=50.0 \
  -XX:+UseG1GC \
  -XX:+HeapDumpOnOutOfMemoryError \
  -Djava.security.egd=file:/dev/./urandom"

EXPOSE 8080

HEALTHCHECK --interval=30s --timeout=5s --retries=3 \
  CMD wget -qO- http://localhost:8080/actuator/health || exit 1

ENTRYPOINT ["sh", "-c", "java $JAVA_OPTS -jar app.jar $0 $@"]
CMD ["--spring.profiles.active=docker"]
