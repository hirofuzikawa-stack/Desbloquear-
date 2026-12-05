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
    fun execute(command: String, mode: ShellMode): ShellResult {
        val process = when (mode) {
            ShellMode.SHIZUKU -> {
                if (!Shizuku.pingBinder()) {
                    throw IllegalStateException("Shizuku não está ativo. Abra o Shizuku e inicie o serviço.")
                }
                if (Shizuku.checkSelfPermission() != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                    throw SecurityException("Permissão do Shizuku ainda não concedida. Toque em Autorizar Shizuku.")
                }
                Shizuku.newProcess(arrayOf("sh", "-c", command), null, null)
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
