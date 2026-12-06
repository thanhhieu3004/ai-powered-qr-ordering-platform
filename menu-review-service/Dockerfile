# Build context = repo root (cần shared modules). Ví dụ:
#   docker build -f menu-review-service/Dockerfile -t menu-review-service .
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /build
COPY pom.xml .
COPY shared ./shared
COPY menu-review-service ./menu-review-service
RUN mvn -q -B -pl menu-review-service -am -DskipTests clean package

FROM eclipse-temurin:21-jre-alpine
WORKDIR /app
RUN addgroup -S app && adduser -S app -G app
COPY --from=build /build/menu-review-service/target/*.jar app.jar
USER app
# 8082 REST | 9082 gRPC
EXPOSE 8082 9082
ENTRYPOINT ["java", "-jar", "app.jar"]
