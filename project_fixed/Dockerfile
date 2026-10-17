# Stage 1: Build
FROM maven:3.9.9-eclipse-temurin-21 AS build
WORKDIR /app

# Pehle sirf pom copy karo (dependencies cache hongi, build tez hoga)
COPY pom.xml .
RUN mvn dependency:go-offline -B

COPY src ./src
RUN mvn clean package -DskipTests -B

# Stage 2: Run
FROM eclipse-temurin:21-jre-alpine
WORKDIR /app

COPY --from=build /app/target/*.jar app.jar

EXPOSE 8080

# Render free plan me RAM kam hoti hai (512 MB), isliye limit lagayi hai
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "app.jar"]