# Runtime image for Mecha Mises.
# The jar is built outside Docker, so build it first:  ./mvnw verify && docker build -t mecha-mises .

# Stage 1: split the jar into layers, so that a code change does not rebuild the layer holding the dependencies.
FROM eclipse-temurin:25-jre AS layers
WORKDIR /layers
COPY target/mecha-mises.jar application.jar
RUN java -Djarmode=tools -jar application.jar extract --layers --destination extracted

# Stage 2: the image that runs. Layers are copied from the least to the most often changed.
FROM eclipse-temurin:25-jre
# The fixed number keeps the user apart from the users of the server, which also owns the mounted files.
RUN useradd --uid 10001 --user-group --home-dir /app --create-home mecha \
    && install --directory --owner=mecha --group=mecha /data
# The database. Mount a volume here, or every new container starts with an empty one.
ENV MECHA_MISES_DATABASE=/data/mecha-mises.db
VOLUME /data
WORKDIR /app
USER mecha
COPY --from=layers /layers/extracted/dependencies/ ./
COPY --from=layers /layers/extracted/spring-boot-loader/ ./
COPY --from=layers /layers/extracted/snapshot-dependencies/ ./
COPY --from=layers /layers/extracted/application/ ./
EXPOSE 8080
# SQLite comes with a native library, which Java wants to be allowed explicitly.
ENTRYPOINT ["java", "--enable-native-access=ALL-UNNAMED", "-jar", "application.jar"]
