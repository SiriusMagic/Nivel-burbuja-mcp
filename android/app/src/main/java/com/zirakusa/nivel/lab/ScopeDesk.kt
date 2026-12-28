package com.zirakusa.nivel.lab

import android.annotation.SuppressLint
import android.content.Context
import com.zirakusa.stone.phys.EntradaAudio
import com.zirakusa.stone.phys.Espectro
import com.zirakusa.stone.phys.Generador
import com.zirakusa.stone.phys.MUESTREO
import com.zirakusa.stone.phys.Osciloscopio
import com.zirakusa.stone.phys.SalidaAudio

/** The oscilloscope's engine pieces while its page is open: input, scope, spectrum and signal generator. Nothing is recorded. */
class ScopeDesk(context: Context) : AutoCloseable {
    val scope = Osciloscopio(MUESTREO)
    val spectrum = Espectro(MUESTREO, 16_384)
    val generator = Generador(MUESTREO)
    private val input = EntradaAudio(context.applicationContext, scope)
    private val output = SalidaAudio(generator)

    /** False: this phone filters its microphone, so shapes and frequencies hold but heights do not. */
    val rawInput get() = input.sinProcesar
    val clipped get() = input.saturado

    /** False when the microphone does not open. The page only asks after the permission was given. */
    @SuppressLint("MissingPermission")
    fun listen(): Boolean = runCatching { input.abrir() }.isSuccess
    fun stopListening() = input.close()
    fun last(into: FloatArray) = input.ultimas(into)
    fun sound(on: Boolean): Boolean = if (on) runCatching { output.abrir() }.isSuccess else { output.close(); true }

    /** The audio threads stop first; then goes what they use. */
    override fun close() { input.close(); output.close(); scope.close(); spectrum.close(); generator.close() }
}
