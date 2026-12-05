# syntax=docker/dockerfile:1
# Build: imagem oficial do Gradle (já vem com o Gradle; não baixa a distribuição do wrapper).
# Runtime: só o JRE (sem ORM, sem ferramentas de build).
FROM gradle:8.14-jdk17-alpine AS build
WORKDIR /app
COPY settings.gradle.kts build.gradle.kts ./
# cache das dependências do Maven entre builds (BuildKit)
RUN --mount=type=cache,target=/home/gradle/.gradle gradle --no-daemon dependencies -q > /dev/null 2>&1 || true
COPY src src
RUN --mount=type=cache,target=/home/gradle/.gradle gradle --no-daemon bootJar -x test

FROM eclipse-temurin:21-jre-alpine
ENV TZ=America/Sao_Paulo
RUN addgroup -S app && adduser -S app -G app
WORKDIR /app
COPY --from=build /app/build/libs/*-SNAPSHOT.jar app.jar
# fotos e logotipo: a pasta precisa ser do usuário "app" (sem isso todo envio de imagem dava erro 500)
ENV ARQUIVOS_PASTA=/app/dados/arquivos
RUN mkdir -p /app/dados/arquivos && chown -R app:app /app/dados
USER app
EXPOSE 8080
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "app.jar"]
