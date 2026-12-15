# Step 1: build the AoibuCore plugin from source
FROM eclipse-temurin:21-jdk AS build
WORKDIR /src
COPY plugin/ .
RUN chmod +x gradlew && ./gradlew --no-daemon -q jar

# Step 2: the Minecraft server (Paper) with the plugin and the Geyser settings.
# Files in /plugins are copied into /data/plugins when the server starts.
FROM itzg/minecraft-server:java25
COPY plugins/ /plugins/
COPY --from=build /src/build/libs/AoibuCore.jar /plugins/AoibuCore.jar
