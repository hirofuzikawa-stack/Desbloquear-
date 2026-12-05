package com.hiro.shellconsole

import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import rikka.shizuku.Shizuku

private val HiroBlue = Color(0xFF3E91FF)
private val Panel = Color(0xFF121216)
private val Border = Color(0xFF23232A)
private val Muted = Color(0xFF9A9AA5)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme(
                primary = HiroBlue,
                background = Color.Black,
                surface = Panel,
                onPrimary = Color.White,
                onBackground = Color.White,
                onSurface = Color.White
            )) {
                Surface(modifier = Modifier.fillMaxSize(), color = Color.Black) {
                    HiroShellScreen()
                }
            }
        }
    }
}

@Composable
private fun HiroShellScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var command by remember { mutableStateOf("id") }
    var mode by remember { mutableStateOf(ShellMode.SHIZUKU) }
    var output by remember { mutableStateOf("HIRO Shell Console\nPronto para executar comandos.") }
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("Verifique o Shizuku") }
    var battery by remember { mutableStateOf("--") }
    var temperature by remember { mutableStateOf("--") }
    var refreshRate by remember { mutableStateOf("--") }
    var animationScale by remember { mutableStateOf("--") }
    val history = remember { mutableStateListOf<String>() }

    fun refreshInfo() {
        val batteryIntent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val temp = batteryIntent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, -1) ?: -1
        battery = if (level >= 0 && scale > 0) "${(level * 100) / scale}%" else "--"
        temperature = if (temp >= 0) String.format("%.1f°C", temp / 10f) else "--"
        refreshRate = try {
            val wm = context.getSystemService(android.content.Context.WINDOW_SERVICE) as android.view.WindowManager
            String.format("%.0f Hz", wm.defaultDisplay.refreshRate)
        } catch (_: Exception) { "--" }
        animationScale = try {
            String.format("%.1fx", Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f))
        } catch (_: Exception) { "--" }
        status = try {
            when {
                !Shizuku.pingBinder() -> "Shizuku offline"
                Shizuku.checkSelfPermission() == android.content.pm.PackageManager.PERMISSION_GRANTED -> "Shizuku autorizado"
                else -> "Shizuku aguardando autorização"
            }
        } catch (_: Exception) { "Shizuku indisponível" }
    }

    fun runShell(raw: String) {
        val cmd = raw.trim()
        if (cmd.isEmpty() || busy) return
        busy = true
        output = "$ $cmd\nExecutando..."
        history.add(0, cmd)
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                try {
                    ShellExecutor.execute(cmd, mode).let {
                        "Modo: ${it.mode}\nCódigo: ${it.exitCode}\n\n${it.output}"
                    }
                } catch (e: Exception) {
                    "Falha: ${e.message ?: e.javaClass.simpleName}"
                }
            }
            output = "$ $cmd\n$result"
            busy = false
            refreshInfo()
        }
    }

    fun applyProfile(name: String, commands: String) {
        runShell(commands)
        output = "Perfil solicitado: $name\n$commands\n\nAguarde a execução..."
    }

    androidx.compose.runtime.LaunchedEffect(Unit) { refreshInfo() }

    Column(
        modifier = Modifier.fillMaxSize().background(Color.Black).verticalScroll(rememberScrollState()).padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Column {
            Text("HIRO", color = HiroBlue, fontSize = 13.sp, fontWeight = FontWeight.Bold, letterSpacing = 3.sp)
            Text("Shell Console", color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Bold)
            Text("Controle avançado • Android", color = Muted, fontSize = 13.sp)
        }

        Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(24.dp), modifier = Modifier.fillMaxWidth().border(1.dp, Border, RoundedCornerShape(24.dp))) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("MONITORAMENTO", color = Muted, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Metric("Bateria", battery)
                    Metric("Temperatura", temperature)
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Metric("Tela", refreshRate)
                    Metric("Animação", animationScale)
                }
                Text(status, color = if (status.contains("autorizado")) HiroBlue else Muted, fontSize = 12.sp)
                OutlinedButton(onClick = { refreshInfo() }, modifier = Modifier.fillMaxWidth()) { Text("Atualizar diagnóstico") }
            }
        }

        Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(24.dp), modifier = Modifier.fillMaxWidth().border(1.dp, Border, RoundedCornerShape(24.dp))) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("MODO DE EXECUÇÃO", color = Muted, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    ModeButton("Shizuku", mode == ShellMode.SHIZUKU) { mode = ShellMode.SHIZUKU }
                    ModeButton("Root", mode == ShellMode.ROOT) { mode = ShellMode.ROOT }
                    ModeButton("Local", mode == ShellMode.LOCAL) { mode = ShellMode.LOCAL }
                }
                Button(
                    onClick = {
                        try {
                            if (!Shizuku.pingBinder()) {
                                output = "Abra o aplicativo Shizuku e inicie o serviço antes de autorizar."
                            } else if (Shizuku.checkSelfPermission() != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                                Shizuku.requestPermission(73)
                                output = "Solicitação de permissão enviada. Confirme a autorização na janela do Shizuku."
                            } else {
                                output = "Shizuku já está autorizado."
                            }
                            refreshInfo()
                        } catch (e: Exception) {
                            output = "Não foi possível solicitar autorização: ${e.message}"
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = HiroBlue)
                ) { Text("Autorizar / verificar Shizuku") }
            }
        }

        Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(24.dp), modifier = Modifier.fillMaxWidth().border(1.dp, Border, RoundedCornerShape(24.dp))) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("PERFIS DO DISPOSITIVO", color = Muted, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
                Button(onClick = { applyProfile("Máximo desempenho", "settings put global low_power 0; settings put system peak_refresh_rate 120.0; settings put system min_refresh_rate 60.0; settings put global animator_duration_scale 0.5; settings put global transition_animation_scale 0.5; settings put global window_animation_scale 0.5") }, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = HiroBlue)) { Text("Máximo desempenho • 120 Hz") }
                OutlinedButton(onClick = { applyProfile("Bateria e térmico", "settings put system peak_refresh_rate 60.0; settings put system min_refresh_rate 60.0; settings put global low_power 1") }, modifier = Modifier.fillMaxWidth()) { Text("Bateria e térmico • 60 Hz") }
                OutlinedButton(onClick = { applyProfile("Equilíbrio diário", "settings put global low_power 0; settings put system peak_refresh_rate 120.0; settings put system min_refresh_rate 60.0") }, modifier = Modifier.fillMaxWidth()) { Text("Equilíbrio diário") }
                OutlinedButton(onClick = { applyProfile("Restaurar animações", "settings put global low_power 0; settings put global animator_duration_scale 1.0; settings put global transition_animation_scale 1.0; settings put global window_animation_scale 1.0") }, modifier = Modifier.fillMaxWidth()) { Text("Restaurar configurações básicas") }
                Text("Alguns ajustes dependem da versão do Android e podem ser ignorados pelo fabricante.", color = Muted, fontSize = 11.sp)
            }
        }

        Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(24.dp), modifier = Modifier.fillMaxWidth().border(1.dp, Border, RoundedCornerShape(24.dp))) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("TERMINAL", color = Muted, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
                OutlinedTextField(
                    value = command,
                    onValueChange = { command = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Digite um comando") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp)
                )
                Button(onClick = { runShell(command) }, enabled = !busy, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = HiroBlue)) {
                    Text(if (busy) "Executando..." else "Executar comando")
                }
                Text("Sugestões rápidas", color = Muted, fontSize = 12.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { command = "id" }) { Text("ID") }
                    OutlinedButton(onClick = { command = "getprop ro.build.version.release" }) { Text("Android") }
                    OutlinedButton(onClick = { command = "dumpsys battery" }) { Text("Bateria") }
                }
                Text("SAÍDA", color = Muted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Text(output, color = Color(0xFFD7D7DF), fontSize = 12.sp, lineHeight = 18.sp)
                if (history.isNotEmpty()) {
                    Text("Histórico", color = Muted, fontSize = 11.sp)
                    history.take(5).forEach { item ->
                        OutlinedButton(onClick = { command = item }, modifier = Modifier.fillMaxWidth()) {
                            Text(item, maxLines = 1)
                        }
                    }
                }
            }
        }
        Text("HIRO Shell Console • versão 1.0.0", color = Muted, fontSize = 11.sp, modifier = Modifier.align(Alignment.CenterHorizontally))
        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun Metric(label: String, value: String) {
    Column {
        Text(label, color = Muted, fontSize = 11.sp)
        Text(value, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun ModeButton(label: String, selected: Boolean, onClick: () -> Unit) {
    if (selected) {
        Button(onClick = onClick, colors = ButtonDefaults.buttonColors(containerColor = HiroBlue), modifier = Modifier.weight(1f)) { Text(label) }
    } else {
        OutlinedButton(onClick = onClick, modifier = Modifier.weight(1f)) { Text(label) }
    }
}
