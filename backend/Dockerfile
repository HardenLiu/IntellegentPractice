# 构建阶段
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /app
COPY pom.xml .
RUN mvn -q -B dependency:go-offline || true
COPY src ./src
RUN mvn -q -B clean package -DskipTests

# 运行阶段
FROM eclipse-temurin:21-jre
WORKDIR /app
RUN useradd -r -u 1000 medops || true
COPY --from=build /app/target/*.jar app.jar
USER medops
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
