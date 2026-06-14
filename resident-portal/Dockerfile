FROM eclipse-temurin:25-jre-jammy

WORKDIR /app

COPY pom.xml ./
COPY src ./src

RUN ./mvnw -q -DskipTests package

EXPOSE 8443

ENTRYPOINT ["java", "-jar", "target/resident-portal-0.0.1-SNAPSHOT.jar"]
