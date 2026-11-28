package com.cafesmart.app.data.seed

import android.content.Context

// Versión de release: no hace nada. Los datos de ejemplo viven solo en app/src/debug
// (mismo nombre de archivo y de función), así la app publicada no los trae ni los carga,
// aunque se compile con -PcafeSmartDemo=true (en release BuildConfig.DATOS_DEMO es siempre false).
@Suppress("UNUSED_PARAMETER")
suspend fun cargarDemoSiCorresponde(context: Context, uid: String) = Unit
