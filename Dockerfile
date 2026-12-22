# Uygulamanın sunucu paketi: arayüz + backend tek konteynerde. Bilgisayardaki KPSS-Baslat bunu kullanmaz.
# Veritabanı pakette değildir; adresi çalışırken CLOUD_DB_URL, CLOUD_DB_USER, CLOUD_DB_PASSWORD ile verilir.

# 1) Arayüzü derle
FROM node:22-alpine AS arayuz
WORKDIR /app/frontend
COPY frontend/package.json frontend/package-lock.json ./
RUN npm ci --no-audit --no-fund
COPY frontend/ ./
RUN npm run build:app

# 2) Backend'i derle. Testler burada çalışmaz: gerçek veritabanı isterler, commit'ten önce çalıştırılırlar.
FROM eclipse-temurin:21-jdk AS backend
WORKDIR /app/backend
COPY backend/.mvn .mvn
COPY backend/mvnw backend/pom.xml ./
RUN sh mvnw -q dependency:go-offline
COPY backend/src src
COPY --from=arayuz /app/backend/src/main/resources/static src/main/resources/static
RUN sh mvnw -q package -DskipTests \
    && java -Djarmode=tools -jar target/*.jar extract --destination /cikti \
    && mv /cikti/kpss-prep-backend-*.jar /cikti/uygulama.jar

# 3) Çalışacak paket: yalnızca Java ve uygulama (derleme araçları ve kaynak kod girmez)
FROM eclipse-temurin:21-jre
RUN useradd --system --create-home kpss
WORKDIR /uygulama
COPY --from=backend /cikti/ ./
# 512 MB bellek ve yavaş işlemci için: küçük heap, tek iş parçacıklı çöp toplayıcı, hızlı (hafif) derleyici.
ENV SPRING_PROFILES_ACTIVE=server \
    JAVA_OPTS="-Xmx192m -Xss512k -XX:+UseSerialGC -XX:TieredStopAtLevel=1 -XX:ReservedCodeCacheSize=64m"
# Deneme açılışı: yüklenen sınıflar hazır bir dosyaya (CDS arşivi) yazılır, gerçek açılış kısalır.
# Veritabanına bağlanmaz; uygulama ayağa kalkmadan hemen önce kapanır.
RUN java $JAVA_OPTS -XX:ArchiveClassesAtExit=uygulama.jsa -Dspring.context.exit=onRefresh \
    -Dspring.flyway.enabled=false -Dspring.jpa.hibernate.ddl-auto=none \
    -Dspring.jpa.properties.hibernate.boot.allow_jdbc_metadata_access=false \
    -Dspring.jpa.database-platform=org.hibernate.dialect.PostgreSQLDialect \
    -jar uygulama.jar
USER kpss
EXPOSE 8080
# exec: durdurma sinyali doğrudan Java'ya gider, uygulama düzgün kapanır.
CMD ["sh", "-c", "exec java $JAVA_OPTS -XX:SharedArchiveFile=uygulama.jsa -jar uygulama.jar"]
