# Builds VibeCheck and runs it with application-hosted.properties. See docs/HOSTING.md.
FROM maven:3.9.16-eclipse-temurin-26 AS build
WORKDIR /app
COPY pom.xml .
COPY src src
RUN mvn -B -q package -DskipTests

FROM eclipse-temurin:26-jre
WORKDIR /app
COPY --from=build /app/target/vibecheck-0.0.1-SNAPSHOT.jar app.jar
ENV SPRING_PROFILES_ACTIVE=hosted
# Bangladesh time, so "Today" and the 3-day resale rule match the local date
CMD ["java", "-XX:MaxRAMPercentage=50", "-Duser.timezone=Asia/Dhaka", "-jar", "app.jar"]
