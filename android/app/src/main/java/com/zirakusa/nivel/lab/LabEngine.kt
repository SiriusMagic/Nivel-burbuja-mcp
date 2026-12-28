package com.zirakusa.nivel.lab

import android.os.Build

/** «Laboratorio»'s engine (laboratorio.aar, written in Rust): where it can run. Its library loads the first time a tool opens. */
object LabEngine {
    /**
     * It is built for ARM only. The first of the list decides: a PC or Chromebook may add ARM through a translator, but
     * there Android installs ARCore's x86 library and this one would be missing.
     */
    val offered: Boolean get() = Build.SUPPORTED_ABIS.firstOrNull() in setOf("arm64-v8a", "armeabi-v7a")
    /** «Ver el aire» needs camera controls that came with Android 9. */
    val airOffered: Boolean get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.P
}
