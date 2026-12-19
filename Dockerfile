FROM maven:3.9-eclipse-temurin-25 AS build

WORKDIR /workspace
COPY pom.xml .
COPY src ./src
RUN mvn --batch-mode --no-transfer-progress package

FROM eclipse-temurin:25-jre

WORKDIR /app
COPY --from=build /workspace/target/showtime-0.0.1-SNAPSHOT.jar /app/showtime.jar

ENV PORT=80
ENV SPRING_PROFILES_ACTIVE=vercel

EXPOSE 80
ENTRYPOINT ["java", "-jar", "/app/showtime.jar"]
