# Build context = repo root (cần shared modules). Ví dụ:
#   docker build -f mcp-server-service/Dockerfile -t mcp-server-service .
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /build
COPY pom.xml .
COPY shared ./shared
COPY mcp-server-service ./mcp-server-service
RUN mvn -q -B -pl mcp-server-service -am -DskipTests clean package

FROM eclipse-temurin:21-jre-alpine
WORKDIR /app
RUN addgroup -S app && adduser -S app -G app
COPY --from=build /build/mcp-server-service/target/*.jar app.jar
USER app
EXPOSE 8084
ENTRYPOINT ["java", "-jar", "app.jar"]
