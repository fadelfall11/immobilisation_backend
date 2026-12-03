# Étape 1 : Build avec Maven
FROM maven:3.9.6-eclipse-temurin-17 AS builder

WORKDIR /build

# Copier les fichiers de configuration Maven
COPY pom.xml .

# Télécharger les dépendances (cache Docker optimisé)
RUN mvn dependency:go-offline -B

# Copier le code source
COPY src ./src

# Builder l'application (mvn est déjà dans l'image, pas besoin de mvnw/.mvn)
RUN mvn clean package -DskipTests -B

# Étape 2 : Runtime
FROM eclipse-temurin:17-jre-alpine

WORKDIR /app

# Copier le jar généré
COPY --from=builder /build/target/immobilisation_backend-*.jar app.jar

# Exécuter le processus avec un utilisateur non privilégié.
RUN addgroup -S spring && adduser -S spring -G spring \
    && chown -R spring:spring /app
USER spring:spring

# Exposer le port
EXPOSE 8080

# Lancer l'application
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75.0", "-jar", "app.jar"]
