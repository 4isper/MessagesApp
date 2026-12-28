import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.StringReader
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Duration
import java.util.Locale
import java.util.Properties
import java.util.UUID

val telegramLocalPropertiesFile = rootProject.layout.projectDirectory.file("local.properties")
val telegramLocalPropertiesText =
    if (telegramLocalPropertiesFile.asFile.isFile) {
        providers.fileContents(telegramLocalPropertiesFile).asText.get()
    } else {
        ""
    }
val telegramLocalProperties =
    Properties().apply { load(StringReader(telegramLocalPropertiesText)) }

val hasTelegramTarget =
    telegramLocalProperties
        .getProperty("telegram.bot.token")
        ?.trim()
        ?.isNotEmpty() == true &&
        telegramLocalProperties
            .getProperty("telegram.chat.id")
            ?.trim()
            ?.isNotEmpty() == true

val sendReleaseToTelegram =
    tasks.register("sendReleaseToTelegram") {
        group = "distribution"
        description = "Отправляет собранный подписанный release APK в Telegram."
        val localPropertiesPath = telegramLocalPropertiesFile.asFile.absolutePath
        val apkDirPath = layout.buildDirectory.dir("outputs/apk/release").get().asFile.absolutePath
        doLast {
            val props = Properties()
            val propsFile = File(localPropertiesPath)
            if (!propsFile.isFile) {
                throw GradleException("Не найден local.properties с параметрами Telegram")
            }
            FileInputStream(propsFile).use { stream -> props.load(stream) }
            val token = props.getProperty("telegram.bot.token")?.trim().orEmpty()
            val chatId = props.getProperty("telegram.chat.id")?.trim().orEmpty()
            if (token.isEmpty() || chatId.isEmpty()) {
                throw GradleException(
                    "В local.properties не заданы telegram.bot.token и/или telegram.chat.id",
                )
            }

            val dir = File(apkDirPath)
            val apk =
                dir
                    .listFiles { file -> file.isFile && file.name.endsWith(".apk") }
                    ?.maxByOrNull { it.lastModified() }
                    ?: throw GradleException(
                        "Release APK не найден в ${dir.absolutePath}: сначала выполните assembleRelease",
                    )

            val boundary = "----MessagesAppBoundary" + UUID.randomUUID().toString().replace("-", "")
            val body = ByteArrayOutputStream()
            fun writeText(text: String) {
                body.write(text.toByteArray(Charsets.UTF_8))
            }
            fun writeField(name: String, value: String) {
                writeText("--$boundary\r\n")
                writeText("Content-Disposition: form-data; name=\"$name\"\r\n\r\n")
                writeText(value)
                writeText("\r\n")
            }
            writeField("chat_id", chatId)
            writeField("caption", "Release APK: ${apk.name}")
            writeText("--$boundary\r\n")
            writeText("Content-Disposition: form-data; name=\"document\"; filename=\"${apk.name}\"\r\n")
            writeText("Content-Type: application/vnd.android.package-archive\r\n\r\n")
            body.write(apk.readBytes())
            writeText("\r\n--$boundary--\r\n")

            val request =
                HttpRequest.newBuilder()
                    .uri(URI.create("https://api.telegram.org/bot$token/sendDocument"))
                    .timeout(Duration.ofMinutes(3))
                    .header("Content-Type", "multipart/form-data; boundary=$boundary")
                    .POST(HttpRequest.BodyPublishers.ofByteArray(body.toByteArray()))
                    .build()
            val response =
                try {
                    HttpClient.newBuilder()
                        .connectTimeout(Duration.ofSeconds(20))
                        .build()
                        .send(request, HttpResponse.BodyHandlers.ofString())
                } catch (e: Exception) {
                    val reason = (e.message ?: e.javaClass.simpleName).replace(token, "***")
                    throw GradleException("Не удалось отправить APK в Telegram: $reason")
                }
            val responseText = response.body().orEmpty()
            if (response.statusCode() != 200 || !Regex("\"ok\"\\s*:\\s*true").containsMatchIn(responseText)) {
                val safeBody = responseText.replace(token, "***").take(800)
                throw GradleException(
                    "Telegram отклонил отправку (HTTP ${response.statusCode()}): $safeBody",
                )
            }
            val sizeMb = String.format(Locale.ROOT, "%.1f", apk.length() / 1048576.0)
            println("APK отправлен в Telegram: ${apk.name} ($sizeMb МБ)")
        }
    }

if (hasTelegramTarget) {
    tasks.matching { it.name == "assembleRelease" }.configureEach {
        finalizedBy(sendReleaseToTelegram)
    }
}
