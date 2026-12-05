FROM eclipse-temurin:8-jre

ENV TZ=Asia/Shanghai \
    JAVA_OPTS="-Xms256m -Xmx512m"

RUN ln -snf /usr/share/zoneinfo/$TZ /etc/localtime && echo $TZ > /etc/timezone \
    && groupadd -r sugarjar && useradd -r -g sugarjar sugarjar

WORKDIR /app
COPY --chown=sugarjar:sugarjar artifacts/sugarjar-server.jar /app/app.jar

USER sugarjar
EXPOSE 8083

HEALTHCHECK --interval=15s --timeout=5s --start-period=40s --retries=4 \
    CMD curl -fsS http://127.0.0.1:8083/api/ping >/dev/null || exit 1

ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -Djava.security.egd=file:/dev/./urandom -Duser.timezone=Asia/Shanghai -jar /app/app.jar"]
