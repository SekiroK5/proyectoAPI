# API de Pagora (Spring Boot) para Railway u otro servicio con contenedores.
# Etapa 1: compila el jar con el wrapper de Gradle (sin correr las pruebas: ya se corren antes de subir).
FROM eclipse-temurin:21-jdk AS compilacion
WORKDIR /app
COPY gradlew settings.gradle build.gradle ./
COPY gradle ./gradle
# gradlew puede venir con fin de linea de Windows (CRLF): se normaliza antes de ejecutarlo
RUN sed -i 's/\r$//' gradlew && chmod +x gradlew && ./gradlew --no-daemon dependencies > /dev/null
COPY src ./src
RUN ./gradlew --no-daemon bootJar -x test

# Etapa 2: solo el JRE y el jar.
FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=compilacion /app/build/libs/*.jar app.jar
ENV JAVA_OPTS="-Xms256m -Xmx512m"
EXPOSE 8081
# Railway asigna el puerto en PORT (application.properties: server.port=${PORT:8081})
CMD ["sh", "-c", "java $JAVA_OPTS -jar app.jar"]
