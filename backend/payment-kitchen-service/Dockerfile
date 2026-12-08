# syntax=docker/dockerfile:1

# Build context = backend/ (cần shared modules). Ví dụ (chạy từ backend/):
#   docker build -f payment-kitchen-service/Dockerfile -t payment-kitchen-service .
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /build

# 1) Copy pom trước để cache layer tải dependency (đổi source không invalidate layer này).
COPY pom.xml ./
COPY shared/pom.xml shared/
COPY shared/shared-common/pom.xml shared/shared-common/
COPY shared/shared-proto/pom.xml shared/shared-proto/
COPY eureka-server/pom.xml eureka-server/
COPY api-gateway/pom.xml api-gateway/
COPY booking-order-service/pom.xml booking-order-service/
COPY menu-review-service/pom.xml menu-review-service/
COPY payment-kitchen-service/pom.xml payment-kitchen-service/
COPY mcp-server-service/pom.xml mcp-server-service/
COPY ai-assistant-service/pom.xml ai-assistant-service/
RUN --mount=type=cache,target=/root/.m2 \
    mvn -q -B -pl payment-kitchen-service -am -DskipTests dependency:go-offline || true

# 2) Copy source (đã lọc bởi .dockerignore) rồi build.
COPY . .
RUN --mount=type=cache,target=/root/.m2 \
    mvn -q -B -pl payment-kitchen-service -am -DskipTests clean package

FROM eclipse-temurin:21-jre-alpine
WORKDIR /app
RUN addgroup -S app && adduser -S app -G app
COPY --from=build /build/payment-kitchen-service/target/*.jar app.jar
USER app
EXPOSE 8083
ENTRYPOINT ["java", "-jar", "app.jar"]
