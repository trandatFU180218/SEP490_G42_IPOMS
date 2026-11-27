# Stage 1: Build application with Maven
FROM maven:3.9-eclipse-temurin-21-alpine AS builder

WORKDIR /app

# Cache dependencies
COPY pom.xml .
RUN mvn dependency:go-offline -B

# Copy source code and build jar
COPY src ./src
RUN mvn clean package -DskipTests -B

# Stage 2: Minimal runtime image
FROM eclipse-temurin:21-jre-alpine

WORKDIR /app

# Create a non-root system user for security
RUN addgroup -S ipomsgroup && adduser -S ipomsuser -G ipomsgroup     && mkdir -p /app/uploads && chown -R ipomsuser:ipomsgroup /app
USER ipomsuser

# Copy jar from builder
COPY --from=builder /app/target/*.jar app.jar

EXPOSE 8080

# LocalDateTime.now() and LocalDate.now() follow the JVM zone; containers default to UTC.
ENTRYPOINT ["java", "-Duser.timezone=Asia/Ho_Chi_Minh", "-Djava.security.egd=file:/dev/./urandom", "-jar", "app.jar"]
