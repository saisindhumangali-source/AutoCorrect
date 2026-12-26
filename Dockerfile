# Stage 1: Compile Java sources
FROM eclipse-temurin:24-jdk AS build
WORKDIR /app

COPY *.java ./
RUN mkdir -p out && javac -d out \
    WordEntry.java \
    Suggestion.java \
    SearchResult.java \
    EditDistance.java \
    OptimizedEditDistance.java \
    DictionaryReader.java \
    SearchEngine.java \
    JsonUtil.java \
    ApiServer.java

# Stage 2: Minimal runtime image
FROM eclipse-temurin:24-jre
WORKDIR /app

COPY --from=build /app/out ./out
COPY dictionary.txt ./dictionary.txt
COPY web ./web
COPY benchmark_results ./benchmark_results

ENV PORT=8080
EXPOSE 8080

CMD ["java", "-cp", "out", "ApiServer"]
