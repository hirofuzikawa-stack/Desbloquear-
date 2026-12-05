package com.hiro.shellconsole

import rikka.shizuku.Shizuku

enum class ShellMode { SHIZUKU, ROOT, LOCAL }

data class ShellResult(
    val command: String,
    val output: String,
    val exitCode: Int,
    val mode: ShellMode
)

object ShellExecutor {
    private fun shizukuProcess(command: String): Process {
        // Shizuku API 13 keeps newProcess non-public; invoke its supported
        // implementation after checking that the caller has been authorized.
        val method = Shizuku::class.java.getDeclaredMethod(
            "newProcess",
            Array<String>::class.java,
            Array<String>::class.java,
            String::class.java
        )
        method.isAccessible = true
        return method.invoke(null, arrayOf("sh", "-c", command), null, null) as Process
    }

    fun execute(command: String, mode: ShellMode): ShellResult {
        val process = when (mode) {
            ShellMode.SHIZUKU -> {
                if (!Shizuku.pingBinder()) {
                    throw IllegalStateException("Shizuku não está ativo. Abra o Shizuku e inicie o serviço.")
                }
                if (Shizuku.checkSelfPermission() != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                    throw SecurityException("Permissão do Shizuku ainda não concedida. Toque em Autorizar Shizuku.")
                }
                shizukuProcess(command)
            }
            ShellMode.ROOT -> Runtime.getRuntime().exec(arrayOf("su", "-c", command))
            ShellMode.LOCAL -> Runtime.getRuntime().exec(arrayOf("sh", "-c", command))
        }

        val stdout = process.inputStream.bufferedReader().use { it.readText() }
        val stderr = process.errorStream.bufferedReader().use { it.readText() }
        val code = process.waitFor()
        val combined = buildString {
            if (stdout.isNotBlank()) append(stdout.trimEnd())
            if (stderr.isNotBlank()) {
                if (isNotEmpty()) append("\n")
                append(stderr.trimEnd())
            }
            if (isEmpty()) append(if (code == 0) "Comando concluído sem saída." else "Comando terminou com código $code.")
        }
        return ShellResult(command, combined, code, mode)
    }
}
