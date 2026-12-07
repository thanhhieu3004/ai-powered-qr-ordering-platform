# Build context = backend/ (cần shared modules). Ví dụ (chạy từ backend/):
#   docker build -f booking-order-service/Dockerfile -t booking-order-service .
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /build
# Copy toàn bộ repo (đã lọc bởi .dockerignore) để Maven đọc được mọi module trong pom gốc.
COPY . .
RUN mvn -q -B -pl booking-order-service -am -DskipTests clean package

FROM eclipse-temurin:21-jre-alpine
WORKDIR /app
RUN addgroup -S app && adduser -S app -G app
COPY --from=build /build/booking-order-service/target/*.jar app.jar
USER app
EXPOSE 8081
ENTRYPOINT ["java", "-jar", "app.jar"]
