package com.ipn.upiicsa.splitscreen

data class SplitItem(
    val id: Int,
    val name: String,
    val targetTimeMillis: Long, // Tiempo de referencia (PB o meta) en ms
    var achievedTimeMillis: Long? = null, // Tiempo registrado al hacer split
    var deltaMillis: Long? = null, // Diferencia con el objetivo (+ más lento, - más rápido)
    var isCurrent: Boolean = false,
    var isCompleted: Boolean = false
)
