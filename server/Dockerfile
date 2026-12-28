# ساخت سرور بخش آنلاین «کی برد؟». زمینه‌ی ساخت (context) باید ریشه‌ی مخزن باشد:
#   docker build -f server/Dockerfile .
# Docker Hub از ایران بسته است؛ روی سرور ایرانی با --build-arg BASE_REGISTRY=docker.arvancloud.ir/ ساخته می‌شود.
ARG BASE_REGISTRY=""

FROM ${BASE_REGISTRY}eclipse-temurin:17-jdk AS build
WORKDIR /src

# فقط آنچه سرور لازم دارد: ماژول‌های :engine، :protocol و :server. اپ اندروید (و SDK آن) در این تصویر نیست،
# پس settings و ریشه‌ی Gradle را سبک می‌کنیم.
COPY gradlew gradle.properties ./
COPY gradle ./gradle
COPY settings.gradle.kts build.gradle.kts ./
COPY app/build.gradle.kts ./app/build.gradle.kts
COPY engine ./engine
COPY protocol ./protocol
COPY server ./server
COPY app/src/main/assets/*.json ./app/src/main/assets/
COPY app/src/main/res/raw/*.wav app/src/main/res/raw/*.ogg app/src/main/res/raw/*.mp3 ./app/src/main/res/raw/
COPY app/src/main/res/drawable-nodpi/card_faces.png ./app/src/main/res/drawable-nodpi/
COPY app/src/main/res/drawable-nodpi/banner_shuffle.webp app/src/main/res/drawable-nodpi/banner_dooz.webp app/src/main/res/drawable-nodpi/banner_backgammon.webp app/src/main/res/drawable-nodpi/banner_ludo.webp app/src/main/res/drawable-nodpi/banner_dor.webp app/src/main/res/drawable-nodpi/banner_esm_famil_sorati.webp app/src/main/res/drawable-nodpi/banner_esm_ramz.webp app/src/main/res/drawable-nodpi/banner_forehead.webp app/src/main/res/drawable-nodpi/banner_gandegoo.webp app/src/main/res/drawable-nodpi/banner_kalamz.webp app/src/main/res/drawable-nodpi/banner_proverb.webp app/src/main/res/drawable-nodpi/banner_sedasazi.webp app/src/main/res/drawable-nodpi/banner_taboo.webp app/src/main/res/drawable-nodpi/banner_who_am_i.webp app/src/main/res/drawable-nodpi/banner_esm_famil.webp app/src/main/res/drawable-nodpi/banner_mafia.webp app/src/main/res/drawable-nodpi/banner_spy.webp app/src/main/res/drawable-nodpi/banner_nofoozi.webp app/src/main/res/drawable-nodpi/banner_uno.webp app/src/main/res/drawable-nodpi/banner_hokm.webp app/src/main/res/drawable-nodpi/banner_shelem.webp app/src/main/res/drawable-nodpi/banner_khaj.webp app/src/main/res/drawable-nodpi/banner_haft.webp app/src/main/res/drawable-nodpi/banner_jarime.webp app/src/main/res/drawable-nodpi/avatar_*.webp ./app/src/main/res/drawable-nodpi/
COPY app/src/main/res/font/vazirmatn_*.ttf ./app/src/main/res/font/
RUN sed -i '/include(":app")/d; /include(":online")/d' settings.gradle.kts \
 && printf 'plugins {\n    alias(libs.plugins.kotlin.jvm) apply false\n    alias(libs.plugins.kotlin.serialization) apply false\n}\n' > build.gradle.kts \
 && chmod +x gradlew \
 && ./gradlew :server:installDist --no-daemon -x test \
      -Dorg.gradle.jvmargs="-Xmx768m -Dfile.encoding=UTF-8" -Pkotlin.compiler.execution.strategy=in-process --console=plain

# همان ایمیج ساخت (JDK) برای اجرا هم استفاده می‌شود: آینه‌ی ایرانی دانلود لایه‌ی دومِ JRE را گاهی با ۵۰۲ رد می‌کند
FROM ${BASE_REGISTRY}eclipse-temurin:17-jdk
RUN useradd --system --uid 10001 --create-home kibord
WORKDIR /app
COPY --from=build /src/server/build/install/server /app
USER kibord

# سرور با سایت دیگری رم مشترک دارد؛ هیپ را محدود نگه می‌داریم
ENV JAVA_OPTS="-Xms64m -Xmx384m -XX:+UseSerialGC -XX:MaxMetaspaceSize=128m"
ENV PORT=8080
EXPOSE 8080
# بدون curl تا ساخت به مخزن بسته‌های سیستم عامل (apt) نیاز نداشته باشد
HEALTHCHECK --interval=30s --timeout=5s --start-period=40s --retries=3 \
  CMD bash -c 'exec 3<>/dev/tcp/127.0.0.1/${PORT:-8080} && printf "GET /health HTTP/1.0\r\n\r\n" >&3 && grep -q "200 OK" <&3' || exit 1
ENTRYPOINT ["/app/bin/server"]
