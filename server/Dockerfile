# ساخت سرور بخش آنلاین «کی برد؟». زمینه‌ی ساخت (context) باید ریشه‌ی مخزن باشد:
#   docker build -f server/Dockerfile .
FROM eclipse-temurin:17-jdk AS build
WORKDIR /src

# فقط آنچه سرور لازم دارد: ماژول‌های :engine و :server. اپ اندروید (و SDK آن) در این تصویر نیست،
# پس settings و ریشه‌ی Gradle را سبک می‌کنیم.
COPY gradlew gradle.properties ./
COPY gradle ./gradle
COPY settings.gradle.kts build.gradle.kts ./
COPY engine ./engine
COPY server ./server
RUN sed -i '/include(":app")/d' settings.gradle.kts \
 && printf 'plugins {\n    alias(libs.plugins.kotlin.jvm) apply false\n    alias(libs.plugins.kotlin.serialization) apply false\n}\n' > build.gradle.kts \
 && chmod +x gradlew \
 && ./gradlew :server:installDist --no-daemon -x test

FROM eclipse-temurin:17-jre
RUN apt-get update && apt-get install -y --no-install-recommends curl && rm -rf /var/lib/apt/lists/* \
 && useradd --system --uid 10001 --create-home kibord
WORKDIR /app
COPY --from=build /src/server/build/install/server /app
USER kibord

# سرور با سایت دیگری رم مشترک دارد؛ هیپ را محدود نگه می‌داریم
ENV JAVA_OPTS="-Xms64m -Xmx384m -XX:+UseSerialGC -XX:MaxMetaspaceSize=128m"
ENV PORT=8080
EXPOSE 8080
HEALTHCHECK --interval=30s --timeout=5s --start-period=40s --retries=3 CMD curl -fs http://localhost:8080/health || exit 1
ENTRYPOINT ["/app/bin/server"]
