# 构建阶段
# 复用宿主机 Maven 本地仓库（通过 docker-compose 的 additional_contexts 注入 m2repo）
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /app
COPY pom.xml .
RUN --mount=type=bind,from=m2repo,target=/root/.m2/repository mvn -q -B dependency:go-offline || true
COPY src ./src
RUN --mount=type=bind,from=m2repo,target=/root/.m2/repository mvn -q -B clean package -DskipTests

# 运行阶段
FROM eclipse-temurin:21-jre
WORKDIR /app
# eclipse-temurin 精简镜像不含 useradd，需显式安装 passwd 再创建非 root 用户
RUN apt-get update \
    && apt-get install -y --no-install-recommends passwd \
    && rm -rf /var/lib/apt/lists/* \
    && groupadd -g 1000 medops \
    && useradd -u 1000 -g medops -s /bin/sh medops
COPY --from=build /app/target/*.jar app.jar
USER medops
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
