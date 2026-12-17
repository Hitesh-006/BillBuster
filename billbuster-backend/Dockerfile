# Builds and runs BillBuster on any Docker host (Render uses this file).

# 1. Build the jar with Maven
FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /app
COPY pom.xml .
RUN mvn -q -B dependency:go-offline
COPY src ./src
RUN mvn -q -B -DskipTests package

# 2. Run it on a small Java image, with Tesseract installed for reading bill photos
FROM eclipse-temurin:17-jre-noble
RUN apt-get update \
 && apt-get install -y --no-install-recommends tesseract-ocr tesseract-ocr-eng libtesseract-dev \
 && rm -rf /var/lib/apt/lists/*
WORKDIR /app
COPY --from=build /app/target/billbuster-backend-1.0.0.jar app.jar
ENV SPRING_PROFILES_ACTIVE=prod
EXPOSE 8080
# Free hosting has little memory, so Java may use at most 70% of it
CMD ["java", "-XX:MaxRAMPercentage=70", "-jar", "app.jar"]
