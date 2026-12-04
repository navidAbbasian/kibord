package com.navidabbasian.kibord.server

/** تنظیمات سرور — همه از متغیرهای محیطی می‌آیند تا رمز و کلیدی در کد یا گیت نماند. */
data class ServerConfig(
    val port: Int,
    val dbUrl: String,
    val dbUser: String,
    val dbPassword: String,
    val jwtSecret: String,
    val jwtIssuer: String = "kibord",
    val tokenDays: Long = 30,
) {
    companion object {
        private const val DEV_SECRET = "dev-only-secret-change-me-please-32chars"

        fun fromEnv(env: Map<String, String> = System.getenv()): ServerConfig {
            val dev = env["APP_ENV"] == "dev"
            val secret = env["JWT_SECRET"] ?: if (dev) DEV_SECRET else error("JWT_SECRET تنظیم نشده است")
            require(secret.length >= 32) { "JWT_SECRET باید دست‌کم ۳۲ نویسه باشد" }
            require(dev || secret != DEV_SECRET) { "کلید پیش‌فرض توسعه در محیط عملیاتی مجاز نیست" }
            return ServerConfig(
                port = env["PORT"]?.toIntOrNull() ?: 8080,
                dbUrl = env["DB_URL"] ?: error("DB_URL تنظیم نشده است (مثلاً jdbc:postgresql://host:5432/kibord)"),
                dbUser = env["DB_USER"] ?: error("DB_USER تنظیم نشده است"),
                dbPassword = env["DB_PASSWORD"] ?: error("DB_PASSWORD تنظیم نشده است"),
                jwtSecret = secret,
                tokenDays = env["TOKEN_DAYS"]?.toLongOrNull() ?: 30,
            )
        }
    }
}
