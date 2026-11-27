FROM eclipse-temurin:21-jdk AS build
WORKDIR /src
COPY . .
RUN ./gradlew --no-daemon :server:shadowJar

FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=build /src/server/build/libs/server-all.jar server.jar
USER 10001
ENTRYPOINT ["java", "-jar", "server.jar"]
