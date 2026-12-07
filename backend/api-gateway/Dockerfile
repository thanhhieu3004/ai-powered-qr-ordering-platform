# Build context = backend/ (cần parent pom). Ví dụ (chạy từ backend/):
#   docker build -f api-gateway/Dockerfile -t api-gateway .
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /build
# Copy toàn bộ backend (đã lọc bởi .dockerignore) để Maven đọc được mọi module trong pom gốc.
COPY . .
RUN mvn -q -B -pl api-gateway -am -DskipTests clean package

# ---------- runtime stage ----------
FROM eclipse-temurin:21-jre-alpine
WORKDIR /app
RUN addgroup -S app && adduser -S app -G app
COPY --from=build /build/api-gateway/target/*.jar app.jar
USER app
EXPOSE 8087
ENTRYPOINT ["java", "-jar", "app.jar"]
